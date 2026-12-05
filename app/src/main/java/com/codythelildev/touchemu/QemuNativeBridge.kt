package com.codythelildev.touchemu

import android.content.Context
import android.view.Surface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.zip.ZipInputStream

data class ExtractedOdinFirmware(
    val romDir: File,
    val kernelFile: File,
    val systemImageFile: File,
    val cacheImageFile: File?,
    val extractedFiles: List<String>
)

object QemuNativeBridge {
    init {
        System.loadLibrary("touchemu-qemu")
    }

    external fun nativeSetSurface(surface: Surface?)

    external fun nativeStartVm(
        qemuBinaryPath: String,
        nativeLibDir: String,
        kernelPath: String,
        systemImgPath: String,
        cacheImgPath: String,
        ramMb: Int,
        width: Int,
        height: Int,
        serialLogPath: String
    ): Int

    external fun nativeStopVm()

    fun findQemuBinary(context: Context): File? {
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
        val allLibs = nativeLibDir.listFiles().orEmpty()

        val preferredNames = listOf(
            "libqemu-system-arm.so",
            "libqemu-system-aarch64.so",
            "libqemu.so"
        )

        for (name in preferredNames) {
            val match = allLibs.firstOrNull { it.name.equals(name, ignoreCase = true) }
            if (match != null && match.exists()) return match
        }

        return allLibs.firstOrNull {
            it.name != "libtouchemu-qemu.so" &&
                it.name.contains("qemu", ignoreCase = true) &&
                it.exists()
        }
    }

    suspend fun downloadAndUnpackSamsungOdinZip(
        context: Context,
        romId: String,
        urlString: String,
        onProgress: (progress: Float, statusText: String) -> Unit
    ): Result<ExtractedOdinFirmware> = withContext(Dispatchers.IO) {
        runCatching {
            val romDir = File(context.filesDir, "roms/$romId").apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }
            val zipFile = File(romDir, "firmware_package.zip")

            var currentUrl = urlString
            var connection: HttpURLConnection
            var redirects = 0

            while (true) {
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "TouchEmu-Android/0.4")
                }
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: error("HTTP $code redirect without Location header")
                    connection.disconnect()
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    if (redirects > 8) error("Too many HTTP redirects")
                } else {
                    break
                }
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                connection.disconnect()
                error("Archive.org HTTP $responseCode")
            }

            val totalBytes = connection.contentLengthLong
            connection.inputStream.use { input ->
                FileOutputStream(zipFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var downloaded = 0L
                    var read: Int
                    var lastUi = 0L

                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = System.currentTimeMillis()
                        if (now - lastUi > 120L) {
                            lastUi = now
                            val mbDone = downloaded / (1024f * 1024f)
                            if (totalBytes > 0) {
                                val ratio = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.85f)
                                val mbTotal = totalBytes / (1024f * 1024f)
                                val msg = String.format(
                                    Locale.US,
                                    "Downloading ZIP: %.1f / %.1f MB (%d%%)",
                                    mbDone,
                                    mbTotal,
                                    ((downloaded.toFloat() / totalBytes.toFloat()) * 100).toInt()
                                )
                                withContext(Dispatchers.Main) { onProgress(ratio, msg) }
                            } else {
                                val msg = String.format(Locale.US, "Downloading ZIP: %.1f MB...", mbDone)
                                withContext(Dispatchers.Main) { onProgress(-1f, msg) }
                            }
                        }
                    }
                    output.flush()
                }
            }
            connection.disconnect()

            withContext(Dispatchers.Main) {
                onProgress(0.88f, "Extracting Samsung Odin ZIP...")
            }

            val extractedNames = mutableListOf<String>()
            var tarFile: File? = null

            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                val buf = ByteArray(32 * 1024)
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val cleanName = File(entry.name).name
                        val outFile = File(romDir, cleanName)
                        FileOutputStream(outFile).use { fos ->
                            var len: Int
                            while (zis.read(buf).also { len = it } != -1) {
                                fos.write(buf, 0, len)
                            }
                        }
                        extractedNames.add(cleanName)
                        if (cleanName.endsWith(".tar.md5", ignoreCase = true) ||
                            cleanName.endsWith(".tar", ignoreCase = true)
                        ) {
                            if (tarFile == null || outFile.length() > tarFile!!.length()) {
                                tarFile = outFile
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            zipFile.delete()

            val odinTar = tarFile
                ?: error("Odin .tar / .tar.md5 image not found inside archive")

            withContext(Dispatchers.Main) {
                onProgress(0.94f, "Unpacking partitions from ${odinTar.name}...")
            }

            unpackStandardTar(odinTar, romDir, extractedNames)
            odinTar.delete()

            val kernel = File(romDir, "zImage").takeIf { it.exists() }
                ?: romDir.listFiles()?.firstOrNull { it.name.contains("zImage", ignoreCase = true) }
                ?: error("zImage kernel not found in Odin firmware")

            val systemImg = File(romDir, "factoryfs.rfs").takeIf { it.exists() }
                ?: romDir.listFiles()?.firstOrNull {
                    it.name.contains("factoryfs", ignoreCase = true) ||
                        it.name.contains("system", ignoreCase = true)
                }
                ?: error("factoryfs.rfs / system image not found in Odin firmware")

            val cacheImg = File(romDir, "cache.rfs").takeIf { it.exists() }

            withContext(Dispatchers.Main) {
                onProgress(1f, "Firmware ready (${kernel.name} + ${systemImg.name})")
            }

            ExtractedOdinFirmware(
                romDir = romDir,
                kernelFile = kernel,
                systemImageFile = systemImg,
                cacheImageFile = cacheImg,
                extractedFiles = extractedNames
            )
        }
    }

    private fun unpackStandardTar(
        tarFile: File,
        destDir: File,
        extractedNames: MutableList<String>
    ) {
        FileInputStream(tarFile).use { fis ->
            val header = ByteArray(512)
            val copyBuf = ByteArray(32 * 1024)

            while (true) {
                val readHeader = readFully(fis, header)
                if (readHeader < 512) break
                if (header.all { it == 0.toByte() }) break

                val rawName = String(header, 0, 100, Charsets.US_ASCII)
                    .trim('\u0000', ' ')
                if (rawName.isBlank()) break

                val sizeOctal = String(header, 124, 12, Charsets.US_ASCII)
                    .trim('\u0000', ' ')
                val fileSize = sizeOctal.toLongOrNull(8) ?: 0L
                val typeFlag = header[156].toInt().toChar()

                val cleanName = File(rawName).name
                if (typeFlag == '0' || typeFlag == '\u0000') {
                    val outFile = File(destDir, cleanName)
                    FileOutputStream(outFile).use { fos ->
                        var remaining = fileSize
                        while (remaining > 0) {
                            val toRead = minOf(copyBuf.size.toLong(), remaining).toInt()
                            val n = fis.read(copyBuf, 0, toRead)
                            if (n <= 0) break
                            fos.write(copyBuf, 0, n)
                            remaining -= n
                        }
                    }
                    extractedNames.add(cleanName)
                } else {
                    skipFully(fis, fileSize)
                }

                val padding = ((512 - (fileSize % 512)) % 512)
                if (padding > 0) {
                    skipFully(fis, padding)
                }
            }
        }
    }

    private fun readFully(fis: FileInputStream, buffer: ByteArray): Int {
        var offset = 0
        while (offset < buffer.size) {
            val n = fis.read(buffer, offset, buffer.size - offset)
            if (n <= 0) break
            offset += n
        }
        return offset
    }

    private fun skipFully(fis: FileInputStream, bytes: Long) {
        var remaining = bytes
        while (remaining > 0) {
            val skipped = fis.skip(remaining)
            if (skipped <= 0) {
                if (fis.read() == -1) break
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }
}
