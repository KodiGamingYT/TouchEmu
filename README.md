# TouchEmu

Run Android 2.x to Android 6 on your Phone!

TouchEmu is a lightweight legacy Android virtualization and runtime environment built with **Kotlin**, **Jetpack Compose (Material 3)**, and **QEMU ARM**, designed to boot classic OEM firmware (such as Samsung GT-I9000 TouchWiz on Android 2.3.6 Gingerbread) directly on modern Android devices.

---

## Features

- **Built-in ROM Library & Automatic Odin Unpacker:** Downloads official firmware archives, unpacks `zImage` and `factoryfs.rfs` partitions, and stores per-ROM configurations persistently in Jetpack DataStore.
- **Real QEMU ARM Engine:** Cross-compiles official `qemu-system-arm` via Android NDK in GitHub Actions and renders the live framebuffer onto a native Android `SurfaceView`.
- **Material You (Material 3) UI:** Dynamic color theming, spring-physics card animations, and per-ROM RAM/DPI/resolution settings.
- **Multi-Language Ready:** Community-driven localization workflow documented in `/docs`.

---

## Project Structure

```text
TouchEmu/
├── .github/
│   └── workflows/
│       └── build-apk.yml
├── app/
│   ├── src/
│   │   └── main/
│   │       ├── cpp/
│   │       │   ├── CMakeLists.txt
│   │       │   └── qemu_bridge.cpp
│   │       ├── java/com/codythelildev/touchemu/
│   │       │   ├── ui/theme/
│   │       │   │   └── Theme.kt
│   │       │   ├── MainActivity.kt
│   │       │   ├── QemuNativeBridge.kt
│   │       │   └── Settings.kt
│   │       ├── res/values/
│   │       │   └── strings.xml
│   │       └── AndroidManifest.xml
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── docs/
│   ├── ROM_LIBRARY.md
│   └── TRANSLATIONS.md
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
└── README.md
```text
## Author
Developed by codythelildev
