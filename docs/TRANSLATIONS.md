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
