# LiteCloner

A fast, lightweight, strictly offline, open-source Android app cloner built natively with Kotlin, XML Views, Material Components, and Room.

- **Zero ads, zero analytics, zero `INTERNET` permission.**
- **Three independent clone modes** in a clean modular architecture.
- **Multi-clone support** in Virtual and Repackage modes.

---

## Clone Modes

| Mode | Package Name | Separate Profile | `ANDROID_ID` Behaviour | Multi-Clone |
|---|---|---|---|---|
| **A. Virtual** (`:engine-virtual`) | Unchanged | No | Custom 16-hex `ANDROID_ID` per clone (virtual engine hook + regenerate ID) | Yes |
| **B. Repackage** (`:engine-repackage`) | Changed (`.clone1`, `.clone2`, ...) | No | New `ANDROID_ID` via a unique signing key per clone | Yes |
| **C. Work Profile** (`:engine-workprofile`) | Unchanged | Yes (Android Managed Profile) | System assigns the Work Profile its own `ANDROID_ID` | 1 per profile (OS limit) |

---

## Architecture & Modules

- **`:app`** — Native Android UI (XML Views + ViewBinding, Material Components, MVVM, manual DI)
- **`:core`** — Domain models, Room database, `CapabilityEngine`, `CloneEngine` interface
- **`:engine-repackage`** — APK package renaming, unique per-clone Android Keystore signing, and install flow
- **`:engine-workprofile`** — Android Managed Profile (Work Profile) provisioning and clone lifecycle
- **`:engine-virtual`** — Isolated virtual container engine (built on an audited Apache 2.0 BlackBox core with 16 KB page-size support and per-clone `ANDROID_ID`)

Additional documentation is available in [`docs/`](docs/):
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- [`docs/FEASIBILITY.md`](docs/FEASIBILITY.md)
- [`docs/IMPLEMENTATION_PLAN.md`](docs/IMPLEMENTATION_PLAN.md)
- [`docs/QA_REPORT.md`](docs/QA_REPORT.md)
- [`docs/VIRTUAL_ENGINE_RESEARCH.md`](docs/VIRTUAL_ENGINE_RESEARCH.md)

---

## Tech Stack

- **Language:** Kotlin (JVM 17)
- **UI:** Android XML Views + ViewBinding + Material Components
- **Async & Persistence:** Kotlin Coroutines, Flow, Room
- **Build:** Gradle Kotlin DSL, R8 minification + resource shrinking
- **Android SDK:** `minSdk 28`, `compileSdk 36`

---

## Building from Source

### Prerequisites
- Android Studio (or Android SDK + JDK 17 + NDK r27+ for `:engine-virtual`)
- Set your Android SDK path in `local.properties` (never committed):
  ```properties
  sdk.dir=/path/to/your/Android/Sdk
  ```

### Build & Test
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Build minified release APK (unsigned)
./gradlew assembleRelease
```

---

## Scope & Honest Limitations

- **No bypasses:** LiteCloner does **not** include Play Integrity bypasses, signature-check bypasses, anti-cheat evasion, licensing/payment bypasses, or root/hook hiding. Apps that refuse to run as clones are reported honestly as unsupported.
- **Platform constraints:**
  - Without root or a virtual engine, Android does not allow installing a second copy of the same package in the same user.
  - A Work Profile owner cannot set a custom `ANDROID_ID`, and most devices allow only one Work Profile.
  - Normal apps cannot read IMEI on Android 10+; LiteCloner does not implement IMEI features.
- **Security note for Mode A (Virtual):** Virtual clones run inside LiteCloner's sandboxed process. Avoid using banking, payment, or sensitive accounts inside virtual mode.

---

## License

Free and open source for everyone under the **Apache License 2.0**. See [LICENSE](LICENSE) for details.
