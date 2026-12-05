#include <jni.h>
#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <unistd.h>
#include <sys/wait.h>
#include <sys/socket.h>
#include <netinet/in.h>
#include <arpa/inet.h>
#include <signal.h>
#include <fcntl.h>
#include <cstring>
#include <cstdlib>
#include <string>
#include <vector>
#include <atomic>
#include <thread>
#include <mutex>

#define LOG_TAG "TouchEmuQEMU"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static std::atomic<pid_t> g_qemu_pid{-1};
static std::atomic<bool> g_running{false};
static ANativeWindow* g_window = nullptr;
static std::mutex g_window_mutex;

static int connect_vnc_local(int port) {
    int sock = socket(AF_INET, SOCK_STREAM, 0);
    if (sock < 0) return -1;

    sockaddr_in addr{};
    addr.sin_family = AF_INET;
    addr.sin_port = htons(port);
    inet_pton(AF_INET, "127.0.0.1", &addr.sin_addr);

    for (int attempt = 0; attempt < 50; ++attempt) {
        if (!g_running.load()) {
            close(sock);
            return -1;
        }
        if (connect(sock, reinterpret_cast<sockaddr*>(&addr), sizeof(addr)) == 0) {
            return sock;
        }
        usleep(150000);
    }
    close(sock);
    return -1;
}

static void render_vnc_framebuffer_loop(int vnc_port, int width, int height) {
    int sock = connect_vnc_local(vnc_port);
    if (sock < 0) {
        LOGE("Failed to connect to local QEMU VNC framebuffer on port %d", vnc_port);
        return;
    }

    char proto[13] = {0};
    if (recv(sock, proto, 12, MSG_WAITALL) != 12) {
        close(sock);
        return;
    }
    send(sock, "RFB 003.008\n", 12, 0);

    uint8_t sec_count = 0;
    if (recv(sock, &sec_count, 1, MSG_WAITALL) != 1 || sec_count == 0) {
        close(sock);
        return;
    }
    std::vector<uint8_t> sec_types(sec_count);
    recv(sock, sec_types.data(), sec_count, MSG_WAITALL);
    uint8_t chosen_sec = 1;
    send(sock, &chosen_sec, 1, 0);

    uint32_t sec_result = 0;
    recv(sock, &sec_result, 4, MSG_WAITALL);

    uint8_t shared_flag = 1;
    send(sock, &shared_flag, 1, 0);

    uint8_t server_init[24] = {0};
    if (recv(sock, server_init, 24, MSG_WAITALL) != 24) {
        close(sock);
        return;
    }
    uint16_t fb_w = (static_cast<uint16_t>(server_init[0]) << 8) | server_init[1];
    uint16_t fb_h = (static_cast<uint16_t>(server_init[2]) << 8) | server_init[3];
    uint32_t name_len = (static_cast<uint32_t>(server_init[20]) << 24) |
                        (static_cast<uint32_t>(server_init[21]) << 16) |
                        (static_cast<uint32_t>(server_init[22]) << 8) |
                        static_cast<uint32_t>(server_init[23]);
    if (name_len > 0 && name_len < 4096) {
        std::vector<char> name_buf(name_len);
        recv(sock, name_buf.data(), name_len, MSG_WAITALL);
    }

    if (fb_w == 0) fb_w = static_cast<uint16_t>(width);
    if (fb_h == 0) fb_h = static_cast<uint16_t>(height);

    uint8_t set_pf[20] = {0};
    set_pf[0] = 0;
    set_pf[4] = 32;
    set_pf[5] = 24;
    set_pf[6] = 0;
    set_pf[7] = 1;
    set_pf[8] = 0; set_pf[9] = 255;
    set_pf[10] = 0; set_pf[11] = 255;
    set_pf[12] = 0; set_pf[13] = 255;
    set_pf[14] = 0;
    set_pf[15] = 8;
    set_pf[16] = 16;
    send(sock, set_pf, 20, 0);

    uint8_t set_enc[8] = {2, 0, 0, 1, 0, 0, 0, 0};
    send(sock, set_enc, 8, 0);

    std::vector<uint32_t> frame_pixels(static_cast<size_t>(fb_w) * fb_h, 0xFF000000);

    while (g_running.load()) {
        uint8_t req[10] = {
            3, 1,
            0, 0,
            0, 0,
            static_cast<uint8_t>(fb_w >> 8), static_cast<uint8_t>(fb_w & 0xFF),
            static_cast<uint8_t>(fb_h >> 8), static_cast<uint8_t>(fb_h & 0xFF)
        };
        if (send(sock, req, 10, 0) != 10) break;

        uint8_t msg_type = 0;
        if (recv(sock, &msg_type, 1, MSG_WAITALL) != 1) break;
        if (msg_type == 0) {
            uint8_t hdr[3];
            recv(sock, hdr, 3, MSG_WAITALL);
            uint16_t num_rects = (static_cast<uint16_t>(hdr[1]) << 8) | hdr[2];
            for (uint16_t r = 0; r < num_rects; ++r) {
                uint8_t rect_hdr[12];
                if (recv(sock, rect_hdr, 12, MSG_WAITALL) != 12) break;
                uint16_t rx = (static_cast<uint16_t>(rect_hdr[0]) << 8) | rect_hdr[1];
                uint16_t ry = (static_cast<uint16_t>(rect_hdr[2]) << 8) | rect_hdr[3];
                uint16_t rw = (static_cast<uint16_t>(rect_hdr[4]) << 8) | rect_hdr[5];
                uint16_t rh = (static_cast<uint16_t>(rect_hdr[6]) << 8) | rect_hdr[7];
                size_t byte_len = static_cast<size_t>(rw) * rh * 4;
                std::vector<uint32_t> rect_buf(static_cast<size_t>(rw) * rh);
                if (recv(sock, rect_buf.data(), byte_len, MSG_WAITALL) != static_cast<ssize_t>(byte_len)) {
                    break;
                }
                for (uint16_t row = 0; row < rh; ++row) {
                    if (ry + row >= fb_h) break;
                    size_t copy_w = std::min<size_t>(rw, fb_w - rx);
                    memcpy(
                        &frame_pixels[(ry + row) * fb_w + rx],
                        &rect_buf[row * rw],
                        copy_w * sizeof(uint32_t)
                    );
                }
            }

            std::lock_guard<std::mutex> lock(g_window_mutex);
            if (g_window != nullptr) {
                ANativeWindow_setBuffersGeometry(g_window, fb_w, fb_h, WINDOW_FORMAT_RGBA_8888);
                ANativeWindow_Buffer win_buf{};
                if (ANativeWindow_lock(g_window, &win_buf, nullptr) == 0) {
                    auto* dst = static_cast<uint32_t*>(win_buf.bits);
                    for (uint16_t y = 0; y < fb_h; ++y) {
                        memcpy(
                            dst + y * win_buf.stride,
                            &frame_pixels[y * fb_w],
                            fb_w * sizeof(uint32_t)
                        );
                    }
                    ANativeWindow_unlockAndPost(g_window);
                }
            }
        }
        usleep(33000);
    }

    close(sock);
}

extern "C" JNIEXPORT void JNICALL
Java_com_codythelildev_touchemu_QemuNativeBridge_nativeSetSurface(
    JNIEnv* env,
    jobject /* thiz */,
    jobject surface
) {
    std::lock_guard<std::mutex> lock(g_window_mutex);
    if (g_window != nullptr) {
        ANativeWindow_release(g_window);
        g_window = nullptr;
    }
    if (surface != nullptr) {
        g_window = ANativeWindow_fromSurface(env, surface);
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_codythelildev_touchemu_QemuNativeBridge_nativeStartVm(
    JNIEnv* env,
    jobject /* thiz */,
    jstring qemuBinaryPath,
    jstring nativeLibDir,
    jstring kernelPath,
    jstring systemImgPath,
    jstring cacheImgPath,
    jint ramMb,
    jint width,
    jint height,
    jstring serialLogPath
) {
    if (g_running.load()) {
        return g_qemu_pid.load();
    }

    const char* c_qemu = env->GetStringUTFChars(qemuBinaryPath, nullptr);
    const char* c_libdir = env->GetStringUTFChars(nativeLibDir, nullptr);
    const char* c_kernel = env->GetStringUTFChars(kernelPath, nullptr);
    const char* c_system = env->GetStringUTFChars(systemImgPath, nullptr);
    const char* c_cache = env->GetStringUTFChars(cacheImgPath, nullptr);
    const char* c_log = env->GetStringUTFChars(serialLogPath, nullptr);

    std::string qemu_bin(c_qemu);
    std::string lib_dir(c_libdir);
    std::string kernel_file(c_kernel);
    std::string system_file(c_system);
    std::string cache_file(c_cache);
    std::string log_file(c_log);

    env->ReleaseStringUTFChars(qemuBinaryPath, c_qemu);
    env->ReleaseStringUTFChars(nativeLibDir, c_libdir);
    env->ReleaseStringUTFChars(kernelPath, c_kernel);
    env->ReleaseStringUTFChars(systemImgPath, c_system);
    env->ReleaseStringUTFChars(cacheImgPath, c_cache);
    env->ReleaseStringUTFChars(serialLogPath, c_log);

    pid_t pid = fork();
    if (pid == 0) {
        int log_fd = open(log_file.c_str(), O_WRONLY | O_CREAT | O_TRUNC, 0644);
        if (log_fd >= 0) {
            dup2(log_fd, STDOUT_FILENO);
            dup2(log_fd, STDERR_FILENO);
            close(log_fd);
        }

        setenv("LD_LIBRARY_PATH", lib_dir.c_str(), 1);

        std::string ram_arg = std::to_string(ramMb);
        std::string append_arg = "console=ttyAMA0,115200 androidboot.hardware=goldfish root=/dev/mtdblock0 rw init=/init";
        std::string drive_sys = "file=" + system_file + ",if=mtd,format=raw";

        std::vector<std::string> args = {
            qemu_bin,
            "-M", "versatilepb",
            "-cpu", "arm1176",
            "-m", ram_arg,
            "-kernel", kernel_file,
            "-append", append_arg,
            "-drive", drive_sys,
            "-vnc", "127.0.0.1:59",
            "-serial", "stdio",
            "-no-reboot"
        };

        if (!cache_file.empty() && access(cache_file.c_str(), F_OK) == 0) {
            args.push_back("-drive");
            args.push_back("file=" + cache_file + ",if=mtd,format=raw");
        }

        std::vector<char*> argv;
        for (auto& s : args) {
            argv.push_back(const_cast<char*>(s.c_str()));
        }
        argv.push_back(nullptr);

        execv(qemu_bin.c_str(), argv.data());
        perror("execv failed");
        _exit(127);
    }

    if (pid > 0) {
        g_qemu_pid.store(pid);
        g_running.store(true);
        std::thread(render_vnc_framebuffer_loop, 5959, width, height).detach();
    }

    return pid;
}

extern "C" JNIEXPORT void JNICALL
Java_com_codythelildev_touchemu_QemuNativeBridge_nativeStopVm(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    g_running.store(false);
    pid_t pid = g_qemu_pid.exchange(-1);
    if (pid > 0) {
        kill(pid, SIGTERM);
        usleep(100000);
        kill(pid, SIGKILL);
        int status = 0;
        waitpid(pid, &status, WNOHANG);
    }
}
