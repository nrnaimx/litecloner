# LiteCloner — Master Unified Guideline & Development Rules

> This document merges **100% of**:
> 1. `AGENTS.md` (Project rules, module layout, stack, platform facts, working rules)
> 2. `PROMPT_GUIDE.md` (Setup, phased prompts, mode-specific risks, sideloading note, logcat prompt)
> 3. `Native_Android_App_Cloner_Guideline.md` (Product vision, capability engine, UI/UX principles, security/privacy, detailed feature specs, testing checklist, master kickoff prompt)
>
> Nothing from any source file has been dropped. Where the source files disagreed, Section 2 documents the resolved primary decision while preserving the alternative note for reference.

---

## 1. Project Vision & Goal

Build **LiteCloner**: a production-quality, native, fast, lightweight Android application cloner for personal use with a genuinely native Android interface.

- **Primary objective:** Provide multiple clear, transparent ways to create and manage **multiple independent clones — including cloning the same single app multiple times (2, 3, N instances where supported)** — without relying on a heavyweight emulator or full virtual Android OS.
- **Transparency principle:** Never claim that every Android app can be cloned by every method. Always detect device capabilities honestly, explain unsupported operations clearly, and show `"Not supported"` if a target app refuses to run as a clone.
- **Never fake success:** Do not pretend an operation succeeded when Android has not completed it.

---

## 2. Conflict Resolution & Architecture Decisions

| Topic | Primary Decision (Active) | Preserved Alternative / Reference Note |
|---|---|---|
| **UI Stack** | **Kotlin, XML Views + ViewBinding, Material Components (Material 3 theming)** — No Compose, No WebView, No cross-platform (`AGENTS.md` / `PROMPT_GUIDE.md`, `<8 MB` release APK target). | `Guideline` proposed Jetpack Compose + Material 3 + Navigation Compose. All UI/UX quality rules (edge-to-edge, 48dp touch targets, dynamic color, accessibility, states) still apply. |
| **DI & Preferences** | **Manual DI + Room** for clone records (`AGENTS.md`). | `Guideline` noted Hilt (only if justified by size), DataStore for preferences, and WorkManager (only for justified persistent scheduled tasks). |
| **Modules** | **Multi-module:** `:app`, `:core`, `:engine-repackage`, `:engine-workprofile`, `:engine-virtual` (isolated so Mode A can be disabled without breaking B & C). | `Guideline` single-module package layout (`core/`, `data/`, `domain/`, `feature/`, `navigation/`, `service/`, `worker/`, `res/`) is preserved inside `:app` and `:core` below. |
| **SDK Versions** | **`minSdk 28`**, **`compileSdk` latest stable**, **`targetSdk 35`** (revisit only for Mode A if required). | `Guideline` originally suggested proposing API 26 first before locking. API 28 is locked because `ANDROID_ID` per-signing-key-per-user scoping starts at Android 8+. |
| **Virtual Engine (Mode A)** | Supported only as isolated **`:engine-virtual`**, researched first and approved before adding any dependency. Minimal hook strictly for per-clone `ANDROID_ID`. | `Guideline` prohibits hooking/virtual engines as the *default* implementation and for security bypasses. This remains strictly true: B & C never depend on A, and A has no Xposed/detection-hiding/security-bypass features. |
| **Network / Analytics** | **No analytics, no ads, no network permission.** All data stays strictly local. | Matches `Guideline`'s privacy-by-default rule (no uploading installed-app lists or diagnostics without explicit opt-in). |

---

## 3. Cloning Modes (Unified)

### Mode Summary Table

| Mode | Package Name | Separate OS Profile | Same App Multiple Times? | `ANDROID_ID` Behavior | Module | Stability / Risk |
|---|---|---|---|---|---|---|
| **A. Virtual** | Unchanged | No | **Yes (N clones)** — separate virtual user slot per instance | Random 16-hex custom `ANDROID_ID` per virtual user (minimal virtual engine hook) | `:engine-virtual` | **Lowest stability / Most fragile** |
| **B. Repackage (Package Name Variant)** | Changed (unique suffix per clone) | No | **Yes (N clones)** — unique package name + signing key per instance | New `ANDROID_ID` via a unique signing key per clone | `:engine-repackage` | Medium (signature & service breaks possible) |
| **C. Work Profile (Standard Clone / Profile Identity Isolation)** | Unchanged | Yes (managed profile) | **No (max 1 extra clone)** — 1 in Personal + 1 in Work Profile | System gives the profile its own `ANDROID_ID` (cannot be customized) | `:engine-workprofile` | **Highest stability** |

### Mode A — Virtual (Same Package, Isolated Runtime)
- Keeps the original package name unchanged without creating a separate Android user/profile.
- Runs inside the isolated `:engine-virtual` module so it can be disabled or removed without breaking Modes B or C.
- Each clone instance of the same app gets its own **unique `virtualUserId` (`1, 2, 3...`)**, separate sandboxed data directory, editable display label (e.g., `App #2`, `App #3`), and its own random **16-hex `ANDROID_ID`**, stored in Room, with a **"Regenerate"** button.
- Hook **only** what is required for per-clone `ANDROID_ID` isolation. Remove Xposed loading and any detection-hiding features.
- Before writing code: research BlackBox forks (e.g., `ALEX5402/NewBlackbox`) for **license, maintenance status, Android 14/15/16 support, 16 KB page size compatibility, required `targetSdk`, and any bundled hidden-hook or network code**. Wait for explicit approval.
- Add a debug screen in a **test guest app** that displays the `ANDROID_ID` it sees.
- **Known warnings:**
  - Most fragile mode (`vanga-proun`).
  - Clones run inside the host app and share the host app's permissions — **never recommend banking or critical accounts** inside Mode A clones.
  - Some engines require lowering `targetSdk`, making Google Play publishing difficult.

### Mode B — Repackage / Package Name Variant (Changed Package)
- Intended **only for apps the user has the legal right to copy, for personal use**, or user-selected APKs via Storage Access Framework (SAF).
- Treated as **APK repackaging/rebuilding**, never a runtime setting.
- **Multi-clone support:** The same app can be repackaged multiple times with distinct generated package names (e.g., `<orig>.clone1`, `<orig>.clone2`, ...), editable display labels (`App #2`, `App #3`), and a separate signing key per clone so every clone has isolated data and its own system-scoped `ANDROID_ID`.
- **Implementation pipeline:**
  1. Copy base and split APKs (or accept user-selected APK via SAF).
  2. Validate package metadata and the new application ID/package name.
  3. Edit binary manifest using `ARSCLib` (after license/activity check & approval): change package name, provider authorities, custom permissions, relevant deep links/package-dependent metadata, and convert relative class names to absolute.
  4. Keep native libraries properly aligned.
  5. Generate **one unique signing key per clone**, stored encrypted with **Android Keystore** (never hardcoded keys/passwords).
  6. Sign all base + split APKs with `apksig`.
  7. Install using `PackageInstaller` user-approved sessions.
  8. **Updates must reuse that clone's original signing key.**
- Never overwrite the original APK or original app installation.
- Clearly label output as an **independently signed variant**, not an update-compatible copy of the original.
- **Known warnings:** Changing package name/signature frequently breaks **Google Sign-In, push notifications, banking apps, games, licensing, Play Integrity, app links, OAuth redirects, signature checks, and backend allowlists**. Do not bypass any of those protections.
- **First test target:** Test with **3 simple open-source apps** before trying complex apps.

### Mode C — Work Profile (Standard Clone & Profile Identity Isolation)
Combines *Standard Clone*, *Profile Identity Isolation*, and *Android Work Profile* from the original guideline:
- Keeps the original package name unchanged.
- Uses Android Enterprise managed-profile APIs (`DevicePolicyManager`, `DeviceAdminReceiver`, `ACTION_PROVISION_MANAGED_PROFILE`).
- Explain clearly that Android allows **one installation of a package per user/profile** — copying an APK into the same profile does **not** create an independent second app. Therefore, Work Profile supports **at most 1 extra clone per app** (original in Personal + 1 clone in Work Profile). If the user tries to create a 2nd/3rd clone of the same app, explain this OS limit clearly and suggest **Mode B (Repackage)** or **Mode A (Virtual)** — never silently downgrade.
- Profile creation requires explicit user/admin confirmation; behavior varies by Android version and OEM. Do not silently create profiles or evade device policy.
- Flow:
  1. Detect existing work profile (including one owned by another app) and explain it to the user.
  2. Start provisioning via `ACTION_PROVISION_MANAGED_PROFILE`.
  3. Handle provisioning success, cancellation, policy restriction, and failure.
  4. Enable the profile.
  5. Clone chosen app with `DevicePolicyManager.installExistingPackage`.
  6. Launch cloned app via `LauncherApps`.
  7. Support clone removal with clear warnings (never delete the original app or its data).
  8. Handle split APK failures and unsupported devices gracefully.
- **Identity isolation reality:** Provides genuine OS-enforced per-profile app data separation and a system-assigned profile-scoped `ANDROID_ID`. Do **not** advertise this as arbitrary device-ID spoofing. A work profile owner **cannot** set a custom `ANDROID_ID`.
- If profile provisioning is unavailable, show a clear explanation and offer supported alternatives.

---

## 4. Platform Facts & Reality Matrix (Do Not Contradict)

| User Expectation | Android Platform Reality |
|---|---|
| Same package installed twice in one profile (no root/virtual engine) | **Not supported** by standard package management. |
| Same package in personal and work profiles | **Supported** when profile is provisioned and policy permits. |
| Separate app data per profile | **Supported** via Android user/profile isolation. |
| `ANDROID_ID` scoping (Android 8+) | Scoped to **signing key + user + device**. Clones sharing a key share the ID. |
| Custom `ANDROID_ID` in Work Profile | **Not supported.** Profile owner cannot set a custom `ANDROID_ID`. |
| Arbitrary `ANDROID_ID` change for any app (normal app) | **Not supported** outside an isolated virtual engine hook. |
| Read/change IMEI (Android 10+) | **Not supported.** Normal apps cannot read IMEI on Android 10+. **Do not build IMEI features.** |
| Change serial number / MAC / protected identifiers | **Not supported.** Protected hardware identifiers; never promise changes. |
| Advertising ID / other app-visible IDs | Behavior varies by Android version, target SDK, permissions, and app; never promise universal changes. |
| Multiple Work Profiles / third-party Private Space | Usually **only one work profile** can exist. **Private Space cannot be created by third-party apps.** |
| Change package name of an installed app | Not a runtime operation — requires repackaging/rebuilding & re-signing. |
| Re-sign a modified APK | Possible, but original signature is **not** preserved. |
| Clone every app successfully | **Not guaranteed.** App protections and dependencies can prevent cloning. |

### Sideloading / Developer Verification Note
- Google's developer verification for sideloading begins in **2026** (Brazil, Indonesia, Singapore, Thailand) with global rollout expected in **2027**. Installing unregistered clones may eventually require ADB or an "advanced flow".

---

## 5. Technology Stack & Public Native APIs

### Core Stack
- **Language:** Kotlin
- **UI:** XML Views + ViewBinding, Material Components (Material 3 theming) — **no Compose, no WebView, no cross-platform frameworks**
- **Lists:** `RecyclerView` + `DiffUtil`, async icon loading off the main thread
- **Async:** Kotlin Coroutines + Flow
- **Architecture:** MVVM + clean separation of data, domain, and UI layers
- **DI:** Manual DI
- **Database:** Room (clone records, virtual user `ANDROID_ID`, activity records)
- **Preferences:** SharedPreferences / lightweight local storage (or AndroidX DataStore only if approved)
- **Background work:** Off main thread with progress & readable errors; WorkManager only if justified for persistent scheduled tasks
- **Build:** Gradle Kotlin DSL
- **SDK:** `minSdk 28`, `compileSdk` latest stable, `targetSdk 35` (revisit only for Mode A)
- **Optimization:** R8 + resource shrinking **enabled**. Release APK target: **under 8 MB**
- **Permissions:** No analytics, no ads, **no network permission**, minimal permissions with clear user-facing justification

### Native Android SDK APIs (Public Only — No Hidden APIs)
- `PackageManager` — installed-app discovery & metadata (respecting package visibility rules; no uploading app list)
- `LauncherApps` — profile-aware launcher activities & launching clones
- `UserManager` — user/profile capability checks
- `DevicePolicyManager` & `DeviceAdminReceiver` — managed profile provisioning & `installExistingPackage`
- `PackageInstaller` — user-approved APK install sessions
- `FileProvider` & Storage Access Framework (SAF) — safe file sharing & user-selected APK access
- Android Keystore — protecting per-clone signing keys & secrets

---

## 6. Module & Package Architecture

### Gradle Modules
- **`:app`** — UI layer only (Activities/Fragments, Adapters, ViewModels, navigation, themes, resources)
- **`:core`** — shared models, Room database, `CloneEngine` interface, capability engine, common utilities/security/result types
- **`:engine-repackage`** — Mode B implementation (manifest rewrite, signing, PackageInstaller sessions)
- **`:engine-workprofile`** — Mode C implementation (DeviceAdminReceiver, managed profile provisioning, LauncherApps)
- **`:engine-virtual`** — Mode A implementation (strictly isolated so disabling it does not break B or C)

### Suggested Internal Package Organization
```text
:app (src/main/java/<package>/)
  App.kt
  MainActivity.kt
  navigation/
  feature/
    home/             # Dashboard + Clone list
    apppicker/        # Installed launchable apps + search
    modesheet/        # Virtual / Repackage / Work Profile selector
    clonecreation/    # Step-by-step clone creation & capability check
    clonemanager/     # Clone details, launch, rename label, regenerate ID, remove
    workprofile/      # Provisioning guidance & status
    packagevariant/   # SAF APK import, package name edit, signing status
    activity/         # Local recent activity & diagnostics log
    settings/         # Theme, dynamic color, language, diagnostics, privacy, about/OSS
  res/ (layout, drawable, mipmap, values, xml)

:core
  common/
  platform/           # Capability detection engine
  result/             # Structured result/error types
  security/           # Android Keystore helpers
  database/           # Room DB, DAOs, entities
  model/              # CloneRecord, CloneRequest, CloneMode, CapabilityResult
  engine/             # CloneEngine interface
```

### `CloneEngine` Interface & Multi-Instance Data Model
Each clone record in Room must support **multiple instances of the same `originalPackageName`**:
- Unique `cloneId`, `originalPackageName`, `instanceIndex` (`1, 2, 3...`), custom `displayLabel` (e.g., `App #2`)
- Mode-specific identity: `targetPackageName` & `signingKeyAlias` (Mode B), `virtualUserId` & `androidId` (Mode A), `userProfileSerial` (Mode C)

Every engine module implements:
- `isSupported()` — returns capability check result (never fakes support)
- `create(request)` — performs cloning off main thread with progress & readable errors
- `launch(id)` — launches clone instance safely
- `delete(id)` — deletes clone record and/or guides removal **without ever deleting the original app or its data**
- `list()` — lists managed clones for this engine

---

## 7. Capability Detection Engine

Build the capability layer **before** wiring full clone workflows. Using supported public APIs, inspect:
- Android API level
- Whether the device reports managed-profile support
- Whether the app is already running inside a managed profile
- Whether an existing work profile is owned by another app
- Whether the required provisioning flow is available
- Whether the selected operation requires explicit user approval
- Whether the selected APK can be processed by the repackage workflow
- Whether sufficient storage is available

**Structured Capability Results:**
- `SUPPORTED`
- `SUPPORTED_WITH_USER_ACTION`
- `NOT_SUPPORTED`
- `REQUIRES_CONFIGURATION`
- `FAILED`

Rules:
- Never infer capability from device brand alone.
- Never silently downgrade to an unrelated cloning method.

---

## 8. Product Requirements, Screens & UI/UX Direction

### Core Screens & Navigation
1. **Home / Dashboard**
   - Clean overview of available cloning methods & device compatibility / profile availability status.
   - Number of managed clone records & recent activity preview.
   - Clear primary action: **Create Clone**.
   - List of clones (`RecyclerView` + `DiffUtil`): icon, name, mode badge, launch, delete.
2. **App Picker**
   - Eligible installed launchable applications (respecting package visibility rules; never upload app list).
   - App icon (loaded off main thread & cached responsibly), app name, package name, version.
   - Search and filter.
3. **Mode Sheet / Clone Creation Flow**
   1. Select an app.
   2. Choose mode (**Virtual** / **Repackage** / **Work Profile**), each showing a clear one-line limitation.
   3. Run capability check.
   4. Display requirements, limitations, and possible incompatibilities.
   5. Ask for explicit confirmation.
   6. Execute supported operation off the main thread with progress.
   7. Show truthful success, pending, or failure state.
   8. Provide next steps to install or open the clone.
- **Multi-clone UX:** Allow creating another clone of an already-cloned app directly from the App Picker or Clone Manager (`+ Clone again`), auto-numbering display labels (`App #2`, `App #3`) and package suffixes (`.clone1`, `.clone2`). In Mode C, if the app is already cloned in Work Profile, clearly explain the 1-clone-per-profile OS limit and offer Mode B / Mode A options.
- **Clone Manager (Detail View)**
   - Clone/variant name, original app name & package, clone mode, profile association (if applicable), installation/provisioning status.
   - Launch action (when supported).
   - Rename local display label (where technically possible).
   - **Regenerate `ANDROID_ID`** button (Mode A only).
   - Remove clone / profile guidance with clear warning. Never touch the original app or its data.
5. **Activity & Diagnostics** *(lightweight tab/screen)*
   - Local log of recent clone actions, errors, and device capability report.
6. **Settings**
   - Theme: System / Light / Dark.
   - Dynamic color (where supported).
   - Language selection architecture.
   - Diagnostics & compatibility info (local-only).
   - Privacy information.
   - About, app version, and open-source notices.

*(Optional bottom navigation: Home, Apps, Clones, Activity, Settings — keep Home uncluttered.)*

### UI/UX Principles
- Genuinely native Android utility aesthetic (not a generic web dashboard, no unnecessary cards, no excessive empty space).
- Edge-to-edge layout with proper status-bar, navigation-bar, and display-cutout insets.
- Strong typography hierarchy, consistent spacing & icon sizes, restrained palette, accessible contrast.
- Light, dark, and system themes.
- Touch targets **≥ 48dp**; support small screens, tablets, and large font scaling.
- Subtle, short transitions; avoid heavy/decorative animations.
- Clear loading, empty, permission-denied, unsupported, and error states.
- Use native system dialogs and permission flows where appropriate.

---

## 9. Security, Privacy & Scope Limits

### Strict Prohibitions
- **No** bypasses for Play Integrity, signature verification, anti-cheat, anti-tamper, licensing, or payment protection.
- **No** root requirements or root/hook hiding features.
- **No** hidden / non-SDK APIs or accessibility abuse.
- **No** spoofing protected hardware identifiers (IMEI, serial, MAC).
- **No** collecting or uploading app usage, installed-app lists, credentials, messages, contacts, or app-private data.
- **No** accessing another app's private storage.
- **No** persistent background service unless strictly required by a documented feature.
- **No** hardcoded private keys, passwords, or tokens.

### Safety Standards
- All operations are user-initiated and transparent.
- Validate all input APKs safely; use `FileProvider`/SAF.
- Protect generated signing keys with Android Keystore.
- Provide clear warnings before profile removal or APK export.
- Keep diagnostics local unless the user explicitly opts in to share them.

---

## 10. Performance & Quality Standards

- Do not embed a virtual Android OS.
- Load icons and app metadata asynchronously with responsible caching.
- Use `RecyclerView` + `DiffUtil` for large app lists.
- Keep startup work minimal; avoid large third-party SDKs.
- Enable R8 and resource shrinking for release builds; target **< 8 MB** release APK.
- Measure cold start, memory usage, APK/AAB size, and scrolling performance on real devices.
- **Never claim a performance target or feature works until actually measured/run on a device or emulator.** Otherwise explicitly state **"untested"**.

---

## 11. Development Setup & Working Rules

### Initial Setup
1. Install Android Studio (for SDK), JDK 17, and Antigravity IDE.
2. Keep `AGENTS.md` (and/or this unified guideline) in the project root.
3. On phone: enable **Developer options → USB debugging**.
4. Run `git init` and commit after every completed phase.

### Non-Negotiable Working Rules
- **One phase at a time:** Show a plan first, wait for approval, then code.
- **Mandatory Phase Gate Audit (No Skipping):** After finishing any phase, perform a **full item-by-item check** against that phase's requirements and checklist in `MASTER_GUIDELINE.md`:
  1. Verify every single requirement, file, edge case, and UI/error state was implemented (nothing skipped, mocked, or silently dropped).
  2. If anything is missing, incomplete, or skipped, **go back and implement it immediately**.
  3. Re-run `./gradlew assembleDebug`, unit tests, and relevant verification after fixes.
  4. Only when **100% verified and complete** (with any hardware-dependent items honestly marked `"untested"`), report the audit result and move to the next phase.
- **Verify dependencies:** Check library license and last maintenance activity, and **ask before adding any dependency**.
- **After every phase:** Run `./gradlew assembleDebug` and tests; fix all errors before reporting.
- **End-of-phase report:** Audit checklist (pass/missing/fixed), files changed, build/test results, known limitations, and next phase.
- **Honesty:** Never claim a feature works unless tested on a device/emulator; otherwise write **"untested"**.
- **Main-thread safety:** All heavy work runs off the main thread with progress reporting and readable errors.

---

## 12. Unified Phased Roadmap & Antigravity Prompts

### Phase 0 — Feasibility, Architecture & Plan (No Code Yet)
- Inspect repo and research current official Android docs (managed profiles, package visibility, `PackageInstaller`, identifier restrictions).
- Produce:
  - `docs/FEASIBILITY.md` (feature feasibility matrix + API/device limitations)
  - `docs/ARCHITECTURE.md` (module structure, data model, `CloneEngine`, capability engine)
  - `docs/IMPLEMENTATION_PLAN.md`
- **Prompt:**
  ```text
  Read MASTER_GUIDELINE.md (and AGENTS.md). Do not write code yet. Give me the
  module structure, screen list, data model, the CloneEngine interface, capability
  matrix, and the main technical risks of each mode. Wait for my approval.
  ```

### Phase 1 — Base Project Foundation, App Discovery & UI Shell
- Create Gradle Kotlin DSL project with `:app`, `:core`, `:engine-repackage`, `:engine-workprofile`, `:engine-virtual`.
- Configure lint, formatting, unit tests, edge-to-edge insets, dark/light/system themes.
- Implement screens: Home (clones list), App Picker (with search & package visibility handling), Mode Sheet (one-line limitation per mode), Settings, plus basic Activity/Diagnostics placeholder.
- Use `RecyclerView` + `DiffUtil`, async icon loading, stub engines reporting `"Not supported yet"`.
- Build & run on emulator/device. Target release APK: `< 8 MB`.
- **Prompt:**
  ```text
  Create the Gradle project and modules from MASTER_GUIDELINE.md. Build these screens:
  1) Home: list of clones (icon, name, mode badge, launch, delete) + Create Clone CTA
  2) App picker: installed launchable apps with search
  3) Mode sheet: Virtual / Repackage / Work Profile, each with a one-line limitation
  4) Settings (theme, dynamic color, diagnostics, privacy, about/OSS)
  Use RecyclerView + DiffUtil, load icons off the main thread, support dark mode & edge-to-edge.
  Engines are stubs that report "Not supported yet". Release APK target: under 8 MB.
  ```

### Phase 2 — Capability Engine
- Implement structured platform capability repository (`SUPPORTED`, `SUPPORTED_WITH_USER_ACTION`, `NOT_SUPPORTED`, `REQUIRES_CONFIGURATION`, `FAILED`).
- Inspect API level, managed profile support, existing profile owner, storage, user approval requirements.
- Unit-test all capability decisions.

### Phase 3 — Work Profile Engine (`:engine-workprofile`, Most Stable)
- Add `DeviceAdminReceiver`, start provisioning with `ACTION_PROVISION_MANAGED_PROFILE`, handle success/cancel/policy errors/failure, enable profile.
- Clone chosen app with `DevicePolicyManager.installExistingPackage`, launch via `LauncherApps`, support clone removal.
- Detect existing work profile owned by another app and explain clearly.
- Handle split APK failures and unsupported devices.
- **Prompt:**
  ```text
  Implement :engine-workprofile. Add a DeviceAdminReceiver, start provisioning with
  ACTION_PROVISION_MANAGED_PROFILE, handle provisioning success, enable the profile,
  clone a chosen app with DevicePolicyManager.installExistingPackage, launch it via
  LauncherApps, and remove clones. Detect an existing work profile owned by another
  app and explain it to the user. Handle split APK failures and unsupported devices.
  ```

### Phase 4 — Repackage Engine (`:engine-repackage`, Package Name Variant)
- Only after feasibility & security review.
- Support copying base + split APKs and user-selected APKs via SAF.
- Edit binary manifest (`ARSCLib`) for package name, provider authorities, custom permissions, relative→absolute class names.
- Keep native libs aligned.
- Generate one signing key per clone stored encrypted with Android Keystore; sign all splits with `apksig`; install via `PackageInstaller` sessions.
- Reuse clone's signing key on updates.
- Test with **3 simple open-source apps** first.
- **Prompt:**
  ```text
  Implement :engine-repackage for apps I have the right to copy, for personal use.
  Steps: copy base and split APKs (or SAF input); edit the binary manifest (ARSCLib) to
  change package, provider authorities and custom permissions, and make relative class
  names absolute; keep native libs aligned; generate one signing key per clone, stored
  encrypted with Android Keystore; sign all splits with apksig; install with
  PackageInstaller sessions. Updates must reuse that clone's key. Test with 3 simple
  open-source apps first.
  ```

### Phase 5 — Virtual Engine (`:engine-virtual`, Hardest — Research First)
- **Step 5a (Research only, no code):**
  ```text
  Research first, no code. Evaluate BlackBox forks (e.g. ALEX5402/NewBlackbox) for
  license, maintenance, Android 14/15/16 support, 16 KB page size, required targetSdk,
  and any bundled hidden-hook or network code. Report and wait for my decision.
  ```
- **Step 5b (After explicit approval):**
  ```text
  Integrate the approved engine inside :engine-virtual only. Each virtual user gets a
  random 16-hex ANDROID_ID, stored in Room, with a "Regenerate" button. Hook only what
  is needed for that. Remove Xposed loading and detection-hiding features.
  Add a debug screen in a test guest app that shows the ANDROID_ID it sees.
  ```

### Phase 6 — Testing, Profiling, QA & Release
- Write unit tests for manifest rewriting, `ANDROID_ID` generation, and capability decisions.
- Create real-device test matrix for **Android 9, 12, 14, 15, 16** recording pass/fail per mode.
- Profile cold start, memory, scrolling, and APK size; fix biggest bottlenecks.
- Prepare privacy info, OSS notices, QA report, and build signed release APK/AAB.
- **Prompt:**
  ```text
  Write unit tests for manifest rewriting, ID generation, and capability decisions.
  Make a test matrix for Android 9, 12, 14, 15, 16 and record real pass/fail per mode.
  Profile cold start, memory, and APK size, fix the biggest problems, then build a
  signed release APK.
  ```

### Error Debugging Prompt
```text
Here is the logcat: <paste>. Find the root cause first and explain it,
then make the smallest fix. Do not change unrelated files.
```

---

## 13. Required Test Checklist

- [ ] Fresh install and upgrade
- [ ] No eligible apps found
- [ ] Package visibility denied / restricted
- [ ] User cancels work profile provisioning
- [ ] Work Profile unsupported or blocked by administrator
- [ ] Existing Work Profile (including owned by another app)
- [ ] Split APK install failure in Work Profile
- [ ] Repackage: APK invalid, corrupt, or incompatible
- [ ] Repackage: new package name invalid or already installed
- [ ] Repackage: APK signing failure & update reusing same clone key
- [ ] Repackage: tested with 3 simple open-source apps
- [ ] Virtual: test guest app verifies unique 16-hex `ANDROID_ID` & Regenerate button
- [ ] Insufficient storage
- [ ] Process killed / recreated during a long operation
- [ ] Light, dark, and system themes + dynamic color
- [ ] Small display, tablet, large font scaling, display cutouts, navigation modes
- [ ] Multi-clone (Mode A & Mode B): clone the **same app 2–3 times** and verify independent data, labels, package names (Mode B), and distinct `ANDROID_ID`s
- [ ] Multi-clone (Mode C): attempting a 2nd clone of the same app clearly explains the 1-clone-per-profile OS limit and suggests Mode B / Mode A
- [ ] Original app remains installed and its data remains completely unchanged
- [ ] Android version matrix recorded: **9, 12, 14, 15, 16** (pass/fail per mode)
- [ ] Lint, unit tests, UI tests, cold start, memory, and release APK size verified (`< 8 MB` target)

---

## 14. Reference: Original Master Kickoff Summary

When starting from scratch or onboarding a new session, instruct the agent to:
1. Inspect the existing repository before changing anything.
2. Read this unified guideline and verify `docs/FEASIBILITY.md`, `docs/ARCHITECTURE.md`, and `docs/IMPLEMENTATION_PLAN.md`.
3. Implement in small, compiling phases (never one giant untested change).
4. After each phase, run Gradle build + tests, fix real errors, and report: files changed, build/test results, known limitations, and next phase.
5. Never replace real platform integration with fake buttons or placeholder success messages.
6. Never contradict platform facts or bypass security protections.
