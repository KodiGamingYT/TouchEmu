# TouchEmu

Run Android 2.x to Android 6 on your Phone!

[![Build TouchEmu APK](https://github.com/KodiGamingYT/TouchEmu/actions/workflows/build-apk.yml/badge.svg)](https://github.com/KodiGamingYT/TouchEmu/actions/workflows/build-apk.yml)

TouchEmu is a lightweight legacy Android virtualization and runtime environment built with **Kotlin** and **Jetpack Compose (Material 3)**, designed to run classic OEM skins (such as TouchWiz UX on Android 2.3.6 Gingerbread) and legacy ARMv7 environments directly on modern Android devices.

---

## Features

- **Built-in ROM Library (Android 2.x – 6.x):** Curated, ready-to-boot profiles for classic devices—starting with the Samsung Galaxy S II (`GT-I9100`, Android 2.3.6 TouchWiz UX 4.0) up to Android 6.0 Marshmallow—without manual image patching.
- **Material You (Material 3) UI:** Dynamic color theming, spring-physics card animations, and a clean viewport layout with toggleable hardware key controls.
- **Multi-Language Ready:** Community-driven localization workflow documented in `/docs`.
- **Automated CI Builds:** Ready-to-use GitHub Actions workflow that compiles debug APKs directly in the cloud.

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
│   │       ├── java/com/codythelildev/touchemu/
│   │       │   ├── ui/theme/
│   │       │   │   └── Theme.kt
│   │       │   └── MainActivity.kt
│   │       ├── res/values/
│   │       │   └── strings.xml
│   │       └── AndroidManifest.xml
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── docs/
│   ├── CONTRIBUTING.md
│   ├── ROM_LIBRARY.md
│   └── TRANSLATIONS.md
├── build.gradle.kts
├── gradle.properties
├── settings.gradle.kts
└── README.md
