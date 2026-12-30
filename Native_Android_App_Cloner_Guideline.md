# Native Android App Cloner — Development Guideline

## 1. Project Vision

Build a production-quality Android application cloner with a genuinely native Android interface. The app must be fast, lightweight, responsive, secure, and transparent about Android platform limitations.

**Primary objective:** provide multiple supported ways to create and manage separate app instances without relying on a full virtual Android environment or heavyweight emulator.

Do not claim that every Android application can be cloned by every method. Detect device capabilities and explain unsupported operations clearly.

## 2. Core Cloning Modes

### Mode A — Standard Clone (same package name)

- Keep the original package name unchanged.
- Use Android-supported user/profile separation where available.
- Prefer a managed Work Profile or a separately provisioned Android user/profile.
- Explain that Android generally allows one installation of a package per user/profile, not multiple independent installs inside the same profile.
- Do not pretend that copying an APK into the same profile creates an independently installable second app.

### Mode B — Profile Identity Isolation

- Keep the package name unchanged.
- Install/run the app in a separate Android user or managed profile when supported.
- Use the identity boundaries Android actually provides, including per-user/profile app data and app-scoped identifiers.
- Do not advertise this as arbitrary device-ID changing.
- Never promise that Android ID, IMEI, serial number, MAC address, advertising ID, or every app-visible identifier can be changed.
- Do not attempt to spoof protected hardware identifiers or bypass Android security restrictions.
- Explain that identifier behavior varies by Android version, target SDK, permissions, and the app being cloned.

### Mode C — Package Name Variant

- Offer a package-name editing workflow only where legally and technically supported.
- Treat this as APK repackaging/rebuilding, not as a simple runtime setting.
- Validate the new application ID/package name.
- Update relevant manifest declarations, authorities, deep links, and package-dependent metadata where applicable.
- Re-sign the resulting APK with a new signing key.
- Warn that changing package identity can break licensing, Play Integrity, app links, OAuth redirect configuration, push notifications, signature checks, and backend allowlists.
- Do not bypass signature verification, licensing, anti-tamper, or other app protections.
- Never overwrite the original APK or original app installation.
- Clearly label the output as an independently signed variant, not an update-compatible copy of the original.

### Mode D — Android Work Profile

- Integrate with Android Enterprise managed-profile APIs using `DevicePolicyManager` and the appropriate profile provisioning flow.
- Explain that profile creation may require user confirmation and that provisioning behavior differs by Android version and device manufacturer.
- Keep personal and work-profile app data separate.
- Support install/launch/status guidance for apps in the managed profile.
- Do not silently create profiles, evade device policy, or claim that a normal app can provision every device.
- If profile provisioning is unavailable, show a clear explanation and offer supported alternatives.

## 3. Important Android Platform Reality

Before implementation, verify each feature against current Android SDK documentation.

| User expectation | Platform reality |
|---|---|
| Same package installed twice in one Android profile | Generally not supported by standard package management |
| Same package in personal and work profiles | Supported when profiles are provisioned and policy permits |
| Separate app data per profile | Supported by Android user/profile isolation |
| Arbitrary Android ID change for any app | Not supported for ordinary non-root apps |
| Change IMEI/serial/MAC from a normal app | Not supported; protected identifiers |
| Change package name of an installed app | Not a runtime operation; requires a rebuilt/repackaged APK |
| Re-sign a modified APK | Technically possible, but original signature is not preserved |
| Clone every app successfully | Not guaranteed; app protections and dependencies can prevent it |

Never use root-only techniques, hidden APIs, accessibility abuse, hooking frameworks, or security bypasses as the default implementation.

## 4. Recommended Technology Stack

### Android application

- **Language:** Kotlin
- **UI:** Jetpack Compose with Material 3
- **Architecture:** MVVM + clean separation of data, domain, and UI layers
- **Async work:** Kotlin Coroutines + Flow
- **Dependency injection:** Hilt (only if justified by project size)
- **Persistence:** Room for structured local data; DataStore for preferences
- **Background tasks:** WorkManager where persistent scheduled work is necessary
- **Navigation:** Navigation Compose
- **Build:** Gradle Kotlin DSL
- **Minimum SDK:** propose API 26 initially, then validate requirements and device coverage before locking it
- **Target SDK:** latest stable target required by Google Play at release time

Avoid adding libraries for functionality that can be implemented reliably with AndroidX.

### Native platform APIs to investigate

- `PackageManager` for installed-app discovery and package metadata, subject to Android visibility restrictions.
- `LauncherApps` for launcher activities and profile-aware launcher operations where permitted.
- `UserManager` for user/profile capability checks.
- `DevicePolicyManager` and Android Enterprise provisioning for managed profiles.
- `PackageInstaller` for user-approved APK installation sessions.
- `FileProvider` and Storage Access Framework for safe file sharing and user-selected APK access.
- Android Keystore for protecting app-managed signing material and secrets.

Use public SDK APIs. Do not depend on hidden or non-SDK interfaces.

## 5. Product Requirements

### Dashboard

- Clean overview of available cloning methods.
- Number of managed clone records.
- Recent activity.
- Device compatibility and profile availability status.
- A clear primary action: **Create Clone**.

### App picker

- List eligible installed applications.
- Show app icon, app name, package name, and version.
- Search and filter.
- Handle package visibility restrictions correctly.
- Use Android's package visibility declarations only for justified use cases.
- Do not collect or upload the user's installed-app list.

### Clone creation flow

1. Select an app.
2. Select a supported cloning mode.
3. Run a capability check.
4. Display requirements, limitations, and possible incompatibilities.
5. Ask for confirmation.
6. Perform only supported operations.
7. Show a truthful success, pending, or failure state.
8. Provide next steps to install or open the clone where applicable.

### Clone manager

- Clone/app variant name.
- Original app name and package.
- Clone mode.
- Profile association, if applicable.
- Installation/provisioning status.
- Launch action when supported.
- Rename local display label where technically possible.
- Remove app/profile guidance with a clear warning.
- Never delete the original app or its data as part of clone cleanup.

### Settings

- Theme: System / Light / Dark.
- Dynamic color where available.
- Language selection architecture.
- Diagnostics and compatibility information.
- Privacy information.
- About, version, and open-source notices.

## 6. UI/UX Design Direction

The interface must feel like a carefully designed native Android utility, not a generic web dashboard.

### Visual principles

- Jetpack Compose + Material 3.
- Edge-to-edge layout with correct status-bar, navigation-bar, and display-cutout insets.
- Strong typography hierarchy.
- Consistent spacing and icon sizes.
- Restrained color palette and accessible contrast.
- Light and dark themes.
- Subtle, short transitions; avoid decorative animation that delays actions.
- Touch targets of at least 48dp.
- Support small screens and large font settings.
- Clear loading, empty, permission-denied, unsupported, and error states.
- Use native system dialogs and permission flows where appropriate.

### Suggested navigation

- Home
- Apps
- Clones
- Activity
- Settings

Do not overcrowd the home screen. Prioritize the app picker and create-clone workflow.

## 7. Performance and Lightweight Requirements

- Do not embed a virtual Android OS.
- Do not run a persistent background service unless a documented feature requires it.
- Do not request broad permissions without a clear user-facing need.
- Load app icons and metadata asynchronously and cache responsibly.
- Use lazy Compose lists for large app collections.
- Avoid unnecessary recomposition.
- Keep startup work minimal.
- Avoid large third-party SDKs.
- Use baseline profiles and R8 release optimization where appropriate.
- Measure cold start, memory, APK/AAB size, and scrolling performance on real devices.
- Do not claim a performance target until it has been measured.

## 8. Security, Privacy, and Responsible Behavior

- All operations must be user-initiated and transparent.
- Do not collect app usage, credentials, messages, contacts, or app-private data.
- Do not attempt to access another app's private storage.
- Do not bypass licensing, payment, account restrictions, anti-cheat, anti-tamper, or Play Integrity.
- Do not spoof protected device identifiers.
- Protect any app-generated signing key with Android Keystore where applicable.
- Never hardcode private keys, passwords, or tokens.
- Use safe APK file handling and validate input files.
- Provide clear warnings before profile removal or APK export.
- Keep diagnostics local unless the user explicitly opts in to sharing them.

## 9. Compatibility and Capability Detection

Build a capability layer before building the clone workflow.

It should inspect, using supported APIs:

- Android API level.
- Whether the device reports managed-profile support.
- Whether the app is already operating inside a managed profile.
- Whether the required provisioning flow is available.
- Whether the selected operation requires user approval.
- Whether the selected APK can be processed by the implemented package-variant workflow.
- Whether sufficient storage is available.

Return structured capability results, for example:

- `SUPPORTED`
- `SUPPORTED_WITH_USER_ACTION`
- `NOT_SUPPORTED`
- `REQUIRES_CONFIGURATION`
- `FAILED`

Do not infer capability from device brand alone. Do not silently downgrade to an unrelated cloning method.

## 10. Suggested Project Structure

```text
app/
  src/main/
    java/com/example/cloner/
      App.kt
      MainActivity.kt

      core/
        common/
        design/
        permissions/
        platform/
        result/
        security/

      data/
        local/
        repository/
        model/

      domain/
        model/
        repository/
        usecase/

      feature/
        home/
        apppicker/
        clonecreation/
        clonemanager/
        workprofile/
        packagevariant/
        activity/
        settings/

      navigation/
      service/
      worker/

    res/
      drawable/
      mipmap/
      values/
      xml/
```

Replace the example namespace with the final chosen application ID. Keep package naming consistent across Gradle, source folders, manifest, and tests.

## 11. Development Roadmap for Antigravity IDE

### Phase 0 — Research and feasibility

- Read current official Android documentation for managed profiles, package visibility, package installation, and identifier restrictions.
- Create a feature feasibility matrix.
- Identify API-level and device-specific limitations.
- Do not start with UI mock functionality that pretends unsupported features work.

**Deliverable:** `docs/FEASIBILITY.md`

### Phase 1 — Project foundation

- Create a Kotlin Android project using Gradle Kotlin DSL.
- Configure Compose, Material 3, themes, navigation, and edge-to-edge insets.
- Add lint, formatting, and unit-test configuration.
- Build and run on an emulator and a physical device.

**Deliverable:** compiling native app shell.

### Phase 2 — App discovery

- Implement installed-app discovery within Android package visibility rules.
- Build app picker with search, icons, metadata, loading and error states.
- Test on multiple Android versions.

**Deliverable:** working app picker.

### Phase 3 — Capability engine

- Implement a clean platform capability repository.
- Detect profile-related support and user-action requirements.
- Add clear unsupported states.
- Unit-test capability decisions.

**Deliverable:** reliable capability report.

### Phase 4 — Work Profile integration

- Implement the supported Android Enterprise managed-profile provisioning flow.
- Explain user/admin requirements.
- Handle cancellation, policy restrictions, and provisioning failure.
- Test profile separation and app installation behavior on compatible devices.

**Deliverable:** working, user-approved profile workflow on supported devices.

### Phase 5 — Standard clone management

- Connect the app picker to the supported profile workflow.
- Store local clone records.
- Add launch and removal guidance.
- Ensure the original app remains untouched.

**Deliverable:** usable clone manager.

### Phase 6 — Package variant workflow

- Implement only after feasibility and security review.
- Accept user-selected APKs through the Storage Access Framework.
- Validate package metadata and new application ID.
- Repackage and re-sign only where legally and technically permitted.
- Document signature and service compatibility limitations.
- Never promise universal compatibility.

**Deliverable:** clearly labelled APK variant workflow, if feasible.

### Phase 7 — QA and release

- Test on several Android versions and OEM devices.
- Test light/dark theme, large fonts, screen cutouts, and navigation modes.
- Test low storage, cancellation, permission denial, and process recreation.
- Run lint, unit tests, and UI tests.
- Inspect release size and startup performance.
- Prepare privacy policy, store listing, and release signing.

**Deliverable:** release-ready AAB/APK and QA report.

## 12. Required Testing

At minimum, test:

- Fresh install and upgrade.
- No eligible apps found.
- Package visibility denied/restricted.
- User cancels profile provisioning.
- Work Profile unsupported or blocked by administrator.
- Existing Work Profile.
- APK invalid, corrupt, or incompatible.
- New package name invalid or already installed.
- APK signing failure.
- Insufficient storage.
- Process killed during a long operation.
- Light and dark themes.
- Small display, tablet, and large font.
- Original app remains installed and its data remains unchanged.

## 13. Antigravity Master Prompt

Use the following prompt as the project kickoff instruction:

---

**PROJECT: Native Android App Cloner**

Act as a senior Android platform engineer, Kotlin architect, and product UI/UX engineer.

Build a production-quality, lightweight, native Android app cloner using Kotlin and Jetpack Compose with Material 3. The app must use supported Android platform APIs and must not rely on a virtual Android operating system or emulator.

The product must investigate and implement four clearly separated modes:

1. Standard Clone: same package identity, using Android-supported user/profile separation.
2. Profile Identity Isolation: use profile-scoped Android identity and data isolation. Do not claim arbitrary device-ID spoofing.
3. Package Name Variant: user-selected APK repackaging and re-signing, only where technically and legally supported. Explain compatibility and signature limitations.
4. Work Profile Clone: Android Enterprise managed-profile provisioning using supported public APIs and explicit user/admin approval.

Critical constraints:

- Do not claim that a normal app can change IMEI, serial number, MAC address, or globally change Android ID.
- Do not use root, hidden APIs, hooking, accessibility abuse, or security bypasses.
- Do not bypass licensing, anti-tamper, account security, Play Integrity, or signature verification.
- Never modify or remove the original application.
- Do not fake a successful clone when Android has not completed the operation.
- Use capability detection and show unsupported states honestly.
- Respect package visibility, Android permissions, and current target SDK requirements.
- Keep app data private and local by default.

Architecture:

- Kotlin
- Jetpack Compose
- Material 3
- MVVM with clear domain/data/platform boundaries
- Kotlin Coroutines and Flow
- Room and DataStore only where appropriate
- WorkManager only for justified persistent background tasks
- Gradle Kotlin DSL
- Public Android SDK APIs only

UI requirements:

- Premium native Android utility interface.
- Fast startup and smooth scrolling.
- Light, dark, and system themes.
- Correct edge-to-edge and system-bar insets.
- Dashboard, app picker, clone creation, clone manager, activity, and settings.
- Clear status, progress, error, permission, and unsupported states.
- No generic web-dashboard look, unnecessary cards, excessive empty space, or heavy animations.

Engineering workflow:

1. Inspect the existing repository before changing anything.
2. If empty, create the project foundation.
3. First write `docs/FEASIBILITY.md` and document platform limitations.
4. Create `docs/ARCHITECTURE.md` and `docs/IMPLEMENTATION_PLAN.md`.
5. Implement in small, compiling phases.
6. After each phase, run Gradle build and relevant tests.
7. Fix actual build errors before moving on.
8. Do not replace real platform integration with fake buttons or placeholder success messages.
9. Keep code modular, readable, documented, and testable.
10. At the end of each phase, report files changed, build/test results, known limitations, and the next phase.

Begin with repository inspection and feasibility research. Do not implement all features in one giant untested change. Prioritize a reliable native foundation, app discovery, capability detection, and Work Profile integration before the package-variant feature.

---
