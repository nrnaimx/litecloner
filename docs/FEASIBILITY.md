# LiteCloner — Phase 0: Platform Feasibility & Reality Matrix

> Status: **Phase 0 Deliverable** (No code written yet)  
> Source of truth: [MASTER_GUIDELINE.md](../MASTER_GUIDELINE.md) & [AGENTS.md](../AGENTS.md)

---

## 1. Local Build Environment Check (Verified)

| Component | Status | Location / Note |
|---|---|---|
| Workspace | Empty (docs only) | `c:\Users\NR-NAIM\Documents\Antigravity\Naim Cloner` |
| Git repository | Not initialized yet | Initialize in Phase 1 (`git init`) |
| Android Studio JBR (JDK) | **Found** | `C:\Program Files\Android\Android Studio\jbr\bin\java.exe` (not on system `PATH`) |
| Android SDK | **Found** | `C:\Users\NR-NAIM\AppData\Local\Android\Sdk` (`ANDROID_HOME` env var not set) |
| Connected device / emulator | Not checked yet | Required before marking any runtime behavior as tested |

> **Action for Phase 1:** Run Gradle with `JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"` and `local.properties` pointing `sdk.dir` to `C:\Users\NR-NAIM\AppData\Local\Android\Sdk`.

---

## 2. Mode Feasibility & Multi-Clone Support Matrix

| Capability | Mode A — Virtual (`:engine-virtual`) | Mode B — Repackage (`:engine-repackage`) | Mode C — Work Profile (`:engine-workprofile`) |
|---|---|---|---|
| Same package name? | Yes (unchanged) | No (changed, e.g., `.clone1`, `.clone2`) | Yes (unchanged) |
| Separate OS user/profile? | No (in-process virtual runtime) | No (same user, separate APK identity) | Yes (Android managed profile) |
| **Multiple clones of the same app?** | **Yes (N instances)** via `virtualUserId` (`1, 2, 3...`) | **Yes (N instances)** via unique suffix + unique signing key | **No (max 1 extra clone per app)** — 1 Personal + 1 Work Profile |
| `ANDROID_ID` behavior | Custom random 16-hex per virtual user (minimal hook) | New system-scoped `ANDROID_ID` via unique signing key (Android 8+) | System-assigned per-profile `ANDROID_ID` (cannot be customized) |
| Separate app data? | Yes (virtualized per user slot) | Yes (separate package UID & data dir) | Yes (OS-enforced managed profile boundary) |
| Root required? | No | No | No |
| Primary stability | **Low / Fragile** | **Medium** | **High** |
| Original app modified/deleted? | Never | Never | Never |
| Play Store viability | Hard (may require lower `targetSdk`) | Limited / personal use only | Best alignment with public Android APIs |

---

## 3. Android Platform Realities (Do Not Contradict)

| User Expectation | Reality |
|---|---|
| Install the same package twice in one profile (no root/virtual engine) | **Not supported** by standard Android package management. |
| Install the same package in Personal + Work Profile | **Supported** when managed profile is provisioned and device policy permits. |
| Multiple Work Profiles on one device | Usually **only 1 managed profile** can exist per device. |
| Third-party app creates Private Space (Android 15+) | **Not supported**; Private Space cannot be created by third-party apps. |
| Work Profile owner sets custom `ANDROID_ID` | **Not supported.** `Settings.Secure.ANDROID_ID` is OS-managed. |
| Normal app reads/changes IMEI (Android 10+) | **Not supported.** Do not build IMEI features. |
| Normal app changes serial number, MAC, or protected hardware IDs | **Not supported.** Never claim or attempt. |
| `ANDROID_ID` scoping on Android 8+ (API 26+) | Scoped to **(signing key + user + device)**. Two clones sharing a key share `ANDROID_ID`. |
| Changing package name of an installed app at runtime | **Not supported.** Requires APK repackaging, manifest rewriting, re-signing, and re-installation. |
| Re-signing an APK preserves original signature | **No.** Original signature is lost; signature-checked apps/services may break. |
| Every app can be cloned | **No.** Apps with Play Integrity, signature checks, anti-tamper, licensing, or OAuth allowlists may refuse to run. |

---

## 4. API-Level & Device-Specific Limitations

| Android Version | API | Key Platform Considerations |
|---|---|---|
| Android 9 (Pie) | 28 (`minSdk`) | `ANDROID_ID` scoped by signing key + user + device. Scoped package visibility restrictions not yet enforced. |
| Android 10 (Q) | 29 | Non-resettable device IDs (IMEI/serial) blocked for normal apps. |
| Android 11 (R) | 30 | **Package visibility (`<queries>`)** enforced. App discovery requires justified manifest declarations. |
| Android 12 / 12L | 31–32 | Strict `PendingIntent` mutability, foreground service limits, `exported` required on components with intent filters. |
| Android 13 (Tiramisu) | 33 | Runtime `POST_NOTIFICATIONS` permission; stricter intent/broadcast rules. |
| Android 14 (Upside Down Cake) | 34 | Stricter dynamic code loading (read-only DEX), foreground service types, minimum targetable API restrictions. |
| Android 15 (Vanilla Ice Cream) | 35 (`targetSdk`) | Edge-to-edge enforced by default; **16 KB page size** readiness required for native `.so` libraries; Private Space is system-only. |
| Android 16 | 36 | Must be verified on real hardware/emulator during Phase 5 (Virtual) and Phase 6 (QA matrix). |

### Sideloading / Developer Verification Note
- Google's developer verification for sideloaded APKs starts in **2026** (Brazil, Indonesia, Singapore, Thailand) with global rollout expected in **2027**.
- Installing unregistered repackaged clones (Mode B) may eventually require ADB or an "advanced flow" on affected devices.

---

## 5. Key APIs to Use (Public SDK Only)

- `PackageManager` — Installed app discovery & metadata (subject to Android 11+ `<queries>` visibility rules).
- `LauncherApps` — Profile-aware launcher activities & launching Work Profile clones.
- `UserManager` — User/profile capability inspection.
- `DevicePolicyManager` & `DeviceAdminReceiver` — `ACTION_PROVISION_MANAGED_PROFILE`, `installExistingPackage`.
- `PackageInstaller` — User-approved session-based APK installation (base + split APKs).
- `FileProvider` & Storage Access Framework (SAF) — Safe APK selection and temporary sharing.
- **Android Keystore** — Protecting generated per-clone signing keys (Mode B).

---

## 6. Explicit Scope Exclusions (Will Never Be Implemented)

- Play Integrity, signature check, anti-cheat, anti-tamper, licensing, or payment bypasses
- Root requirement, root hiding, or hook detection hiding
- Xposed module loading
- IMEI / serial / MAC spoofing
- Hidden / non-SDK APIs or accessibility abuse (outside isolated, explicitly approved Mode A evaluation)
- Analytics, ads, network permission, or uploading installed-app lists
