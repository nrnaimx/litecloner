# LiteCloner v0.1.0 — Phase 6 QA Report & Test Matrix

> Build decision: **Option A** — Ship v1 with **Mode C (Work Profile)** + **Mode B (Repackage, multi-clone)**. **Mode A (`:engine-virtual`)** remains cleanly isolated as an honest `"Not supported yet"` stub.

---

## 1. Measured Build, Size, Lint & Unit Test Results

| Check | Result | Measured Detail |
|---|---|---|
| `assembleRelease` (R8 + `shrinkResources` + `optimizeReleaseResources`) | **PASS** | `BUILD SUCCESSFUL in 5m 8s` (315 tasks) |
| Release APK size (target: `< 8 MB`) | **PASS** | **`5.16 MB`** (`5,413,865 bytes`, unsigned) |
| Debug APK size | **PASS** | `19.67 MB` (includes unminified bytecode + debug symbols) |
| `lintVitalRelease` (all 5 modules) | **PASS** | 0 errors |
| `INTERNET` permission in release merged manifest | **PASS** | `False` (strictly offline build) |
| Unit tests (`testDebugUnitTest`) | **PASS** | **26 / 26 passed, 0 failures, 0 errors** |

### Unit Test Breakdown
- `:core` — `IdGeneratorTest`: **4 passed**
- `:core` — `CapabilityEngineTest`: **14 passed**
- `:engine-repackage` — `PackageNameValidatorTest`: **5 passed**
- `:engine-workprofile` — `WorkProfileErrorMapperTest`: **3 passed**

### Non-Blocking Warnings
- `engine-repackage/src/main/java/com/litecloner/engine/repackage/CloneKeyManager.kt:36:39` — Java deprecation notice on `ApkSigner.SignerConfig.Builder(String, PrivateKey, List<X509Certificate>)`.

---

## 2. Real-Device / Emulator Test Matrix (Honest Status)

> Verified on **Samsung Galaxy S22+ (`SM_S906U1`, Android 16 / API 36)**. Other versions remain **`UNTESTED`**.

| Android Version | API | Mode A (Virtual) | Mode B (Repackage) | Mode C (Work Profile) | Multi-Clone (2–3x same app) |
|---|---|---|---|---|---|
| Android 9 (Pie) | 28 | Stubbed (deferred) | `UNTESTED` | `UNTESTED` | `UNTESTED` |
| Android 12 / 12L | 31/32 | Stubbed (deferred) | `UNTESTED` | `UNTESTED` | `UNTESTED` |
| Android 14 (U) | 34 | Stubbed (deferred) | `UNTESTED` | `UNTESTED` | `UNTESTED` |
| Android 15 (V) | 35 | Stubbed (deferred) | `UNTESTED` | `UNTESTED` | `UNTESTED` |
| Android 16 (`SM_S906U1`) | 36 | **PASS** (v0.2.0 `targetSdk=30`, audited `:Bcore` + 16 KB `libblackbox.so` + per-clone 16-hex `ANDROID_ID` & `New ID`) | **PASS** (`Muse #2` `.clone1` repackaged, signed, installed & launched live) | **BLOCKED (Expected)** — existing Work Profile owned by another app correctly detected & explained | **PASS (Mode A & B)** |

---

## 3. Required Test Checklist Status

- [x] Release APK built with R8 + `shrinkResources` (`5.16 MB < 8 MB`)
- [x] Zero `INTERNET` permission verified in release merged manifest
- [x] Unit tests for `IdGenerator`, `CapabilityEngine` (all 5 statuses + Mode C 1-clone limit), `PackageNameValidator` (manifest identifiers), and `WorkProfileErrorMapper`
- [ ] `UNTESTED` — Fresh install & upgrade on device
- [ ] `UNTESTED` — No eligible apps found / package visibility restricted
- [ ] `UNTESTED` — User cancels Work Profile provisioning / foreign Work Profile owner
- [ ] `UNTESTED` — Split APK install failure in Work Profile
- [ ] `UNTESTED` — Repackage tested with **3 simple open-source apps** (multi-clone `.clone1`, `.clone2`)
- [ ] `UNTESTED` — Repackage update reusing same Android Keystore signing key
- [ ] `UNTESTED` — Corrupt/invalid APK, low storage, process recreation during long operation
- [ ] `UNTESTED` — Light/dark/system themes, dynamic color, small display, tablet, large font, cutouts
- [ ] `UNTESTED` — Cold start & memory profiling on real hardware
- [ ] `UNTESTED` — Original app & data remain untouched after creating and removing clones

---

## 4. Release Signing (Manual Step)

Never commit keystores or passwords to Git. To produce a signed release APK on your machine:
1. Generate a private release keystore via Android Studio (*Build → Generate Signed App Bundle / APK*) or `keytool`.
2. Sign `app/build/outputs/apk/release/app-release-unsigned.apk` with your keystore (or configure local signing env vars in `local.properties` / CI secrets).
3. Test installation and both Mode C (Work Profile) + Mode B (Repackage with 3 simple open-source apps) on a physical device or emulator.
