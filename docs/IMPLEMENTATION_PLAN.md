# LiteCloner — Phase 0: Implementation Plan & Risk Register

> Status: **Phase 0 Deliverable** — Waiting for user approval before Phase 1 coding.  
> Rule: One phase at a time. Mandatory **Phase Gate Audit** after every phase before moving on.

---

## 1. Dependencies Requiring Approval Before Use

Per `AGENTS.md` and `MASTER_GUIDELINE.md`, **no external dependency will be added without checking its license, last maintenance activity, and obtaining user approval.**

### Phase 1 Baseline (Standard AndroidX / Official Google Libraries — Apache 2.0)
- `androidx.core:core-ktx`
- `androidx.appcompat:appcompat`
- `com.google.android.material:material` (Material 3 theming for XML Views)
- `androidx.constraintlayout:constraintlayout`
- `androidx.recyclerview:recyclerview`
- `androidx.lifecycle:lifecycle-viewmodel-ktx` & `lifecycle-runtime-ktx`
- `androidx.fragment:fragment-ktx`
- `org.jetbrains.kotlinx:kotlinx-coroutines-android`
- `androidx.room:room-runtime`, `room-ktx`, `room-compiler` (via KSP)
- Test: `junit:junit`, `org.jetbrains.kotlinx:kotlinx-coroutines-test`

### Later Phases (Will Be Researched & Approved Individually Before Adding)
- **Phase 4 (`:engine-repackage`):** `ARSCLib` (binary manifest/resource rewriting) and `apksig` (APK signing).
- **Phase 5 (`:engine-virtual`):** BlackBox fork evaluation (e.g., `ALEX5402/NewBlackbox`) — research license, maintenance, Android 14/15/16, 16 KB page size, required `targetSdk`, hidden hooks, and network code *before* asking for approval.

---

## 2. Phased Roadmap

| Phase | Scope | Key Deliverables | Exit / Phase Gate |
|---|---|---|---|
| **Phase 0** *(Current)* | Feasibility, Architecture & Plan (no code) | `docs/FEASIBILITY.md`, `docs/ARCHITECTURE.md`, `docs/IMPLEMENTATION_PLAN.md` | Item-by-item audit + user approval |
| **Phase 1** | Base Gradle project (`:app`, `:core`, 3 stub engines), Room schema, Material 3 XML UI shell (Home, App Picker, Mode Sheet, Clone Detail stub, Activity stub, Settings), edge-to-edge, dark/light themes | Compiling debug & release-configured app shell with stub engines returning `"Not supported yet"` | `./gradlew assembleDebug` + unit tests + Gate Audit |
| **Phase 2** | `CapabilityEngine` in `:core` | Real checks for API level, managed profile support, existing/foreign work profile, storage, multi-clone Mode C limit; unit tests | `./gradlew assembleDebug` + unit tests + Gate Audit |
| **Phase 3** | `:engine-workprofile` (Mode C — most stable) | `DeviceAdminReceiver`, `ACTION_PROVISION_MANAGED_PROFILE`, enable profile, `installExistingPackage`, `LauncherApps` launch, clone removal guidance, foreign profile detection, split APK error handling | Build + tests + device test notes + Gate Audit |
| **Phase 4** | `:engine-repackage` (Mode B — multi-clone) | Base/split copy + SAF input, binary manifest rewrite (`ARSCLib`), unique suffix (`.clone1`, `.clone2`), native lib alignment, per-clone Keystore-encrypted signing key, `apksig`, `PackageInstaller` session, key reuse on updates, test with 3 simple open-source apps | Build + manifest/ID unit tests + Gate Audit |
| **Phase 5** | `:engine-virtual` (Mode A — multi-clone) | **5a:** Research report (no code) → user decision. **5b:** Approved integration, random 16-hex `ANDROID_ID` per `virtualUserId`, Regenerate button, no Xposed/detection hiding, test guest app debug screen | Build + ID unit tests + Gate Audit |
| **Phase 6** | QA, Profiling & Release | Android 9 / 12 / 14 / 15 / 16 test matrix, cold start / memory / APK size profiling (`< 8 MB` target), lint, privacy/OSS notices, signed release APK/AAB | Full checklist + QA report + Gate Audit |

---

## 3. Technical Risk Register (Per Mode)

### Mode A — Virtual (`:engine-virtual`)
- **Highest fragility:** Behavior breaks across Android 14/15/16 internal framework changes.
- **16 KB page size:** Native libraries in older BlackBox forks may fail on Android 15+ devices enforcing 16 KB page alignment.
- **Security/permission sharing:** Guest clones share host app permissions; banking or sensitive accounts are unsafe inside Mode A.
- **Target SDK tension:** Some virtual engines expect lower `targetSdk`, hurting Play Store eligibility and modern OS compatibility.
- **Hidden/network code:** Third-party forks may bundle analytics, hooks, or detection-hiding logic — must audit line by line before approval.

### Mode B — Repackage (`:engine-repackage`)
- **Signature loss:** Changing the signing key breaks Google Sign-In, Play Integrity, OAuth redirects, app links, push notifications (FCM), licensing, banking apps, and anti-tamper games.
- **Complex manifests/splits:** Relative class names, custom permissions, provider authorities, and split APKs can cause install/runtime failures if any reference is missed.
- **Native library alignment:** Uncompressed `.so` alignment issues (`zipalign` / 16 KB pages) cause `INSTALL_FAILED_INVALID_APK` or runtime crashes.
- **Sideloading verification (2026–2027):** Google's developer verification rollout may require ADB or advanced flow for unregistered clones.

### Mode C — Work Profile (`:engine-workprofile`)
- **1-clone-per-profile OS limit:** Cannot clone the same app 2+ times in Work Profile alone.
- **Existing profile conflict:** Devices that already have a Work Profile owned by another MDM/app block provisioning.
- **OEM variance:** Some manufacturers restrict or customize managed profile flows.
- **Split APK edge cases:** `installExistingPackage` can fail on certain split/dynamic feature packages or system restrictions.
- **No custom `ANDROID_ID`:** Profile owner cannot customize `ANDROID_ID` (system-assigned only).

---

## 4. Mandatory Phase Gate Audit Protocol

At the end of **every** phase:
1. Run an item-by-item check against that phase's deliverables and requirements.
2. Verify nothing was skipped, mocked, or silently dropped.
3. If anything is missing or broken, fix it immediately.
4. Re-run `./gradlew assembleDebug` and unit tests (from Phase 1 onward).
5. Report: Audit checklist (`PASS` / `MISSING->FIXED` / `UNTESTED`), files changed, build/test output, known limitations, and next phase.

---

## 5. Planned Real-Device Test Matrix (Phase 6)

| Android Version | API | Mode A (Virtual) | Mode B (Repackage) | Mode C (Work Profile) | Multi-Clone (2–3x same app) |
|---|---|---|---|---|---|
| Android 9 | 28 | Pending | Pending | Pending | Pending |
| Android 12 | 31/32 | Pending | Pending | Pending | Pending |
| Android 14 | 34 | Pending | Pending | Pending | Pending |
| Android 15 | 35 | Pending | Pending | Pending | Pending |
| Android 16 | 36 | Pending | Pending | Pending | Pending |

> All cells remain **untested** until actually executed on a physical device or emulator.
