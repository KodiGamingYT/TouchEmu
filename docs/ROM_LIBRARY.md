# TouchEmu ROM Library Specification

**TouchEmu** provides a built-in **ROM Library** with pre-configured system profiles ready to download and boot in QEMU ARM without manual firmware patching.

---

## Available ROM Profile

| Device | UI Skin | Android Version | Build | Resolution | RAM | Target ABI |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Samsung GT-I9000** | TouchWiz | Android 2.3.6 (API 10) | `GINGERBREAD` | `480x800` | `286 MB` | `armeabi-v7a` |

---

## Profile Metadata Structure

Each entry in the ROM Library defines:

- **Device Name:** `Samsung GT-I9000 • TouchWiz`
- **UI Skin:** `TouchWiz`
- **Android Version:** `Android 2.3.6 (API 10) (Build GINGERBREAD)`
- **Resolution & Density:** `480x800` (`240 DPI`)
- **Memory Allocation:** `286 MB` RAM
- **Architecture:** `armeabi-v7a`
