# Translating TouchEmu

TouchEmu uses standard Android XML string resources so anyone can easily add or update translations.

---

## Directory Layout

Translations live inside `app/src/main/res/` using standard ISO 639-1 language qualifiers:

```text
app/src/main/res/
├── values/
│   └── strings.xml        # Default (English)
├── values-pl/
│   └── strings.xml        # Polish
├── values-de/
│   └── strings.xml        # German
└── values-es/
    └── strings.xml        # Spanish

# How to Add a New Language
1. Copy app/src/main/res/values/strings.xml into a new folder named app/src/main/res/values-<lang>/strings.xml (for example, values-fr for French).

2. Translate the values inside <string name="...">...</string> while keeping all name attributes and formatting placeholders (%1$s, %1$d) unchanged.

3. Do not translate technical identifiers such as GT-I9100, TouchWiz UX 4.0, or armeabi-v7a.

4. Submit a Pull Request with your new strings.xml file.

# Translation Guidelines
1. Keep button labels concise so they fit cleanly inside Material 3 chips and bottom docks.
2. Match standard Android terminology for hardware controls (Power, Volume, Force Stop).
