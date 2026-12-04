# TouchEmu ROM Library Specification

Instead of requiring manual custom firmware patching, **TouchEmu** provides a built-in **ROM Library** containing pre-configured system profiles spanning **Android 2.x (Gingerbread)** through **Android 6.x (Marshmallow)**.

---

## Supported Android Generations

| Android Version | Codename | Target ABI | Example OEM Skin / Preset |
| :--- | :--- | :--- | :--- |
| **Android 2.3.6** | Gingerbread | `armeabi-v7a` | Samsung Galaxy S II (`GT-I9100`) – TouchWiz UX 4.0 | - Most Working, Wifi bugs out
| **Android 4.0.4** | Ice Cream Sandwich | `armeabi-v7a` | Galaxy Nexus / AOSP Holo | - Not Working
| **Android 4.3** | Jelly Bean | `armeabi-v7a` | Samsung Galaxy S III (`GT-I9300`) – TouchWiz Nature UX | - Not Working
| **Android 4.4.4** | KitKat | `armeabi-v7a` | Nexus 5 (`hammerhead`) – AOSP | - Not implemented yet
| **Android 5.1.1** | Lollipop | `armeabi-v7a` | Material Design Legacy Base | - Not implemented yet
| **Android 6.0.1** | Marshmallow | `armeabi-v7a` | Stock Marshmallow Reference | - Not implemented yet

---

## Profile Metadata Structure

Each entry in the ROM Library defines:

- **Device Name:** Hardware target identifier (e.g., `Galaxy S2 GT-I9100`)
- **UI Skin:** OEM interface layer (`TouchWiz UX 4.0`, `AOSP`, etc.)
- **Android Version:** Target OS release (`2.3.6` – `6.0.1`)
- **Architecture:** Native instruction set (`armeabi-v7a`)
- **Memory & Storage Allocation:** Default RAM (`768 MB` – `2048 MB`) and virtual disk footprint
