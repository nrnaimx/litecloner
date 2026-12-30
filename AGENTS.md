# Project: LiteCloner (Android app cloner)

## Goal
Native, fast, lightweight app cloner for personal use. Three independent clone modes:

| Mode | Package name | Separate profile | ID behaviour |
|---|---|---|---|
| A. Virtual | unchanged | no | custom ANDROID_ID per clone (virtual engine hook) |
| B. Repackage | changed | no | new ANDROID_ID via a unique signing key per clone |
| C. Work Profile | unchanged | yes (managed profile) | system gives the profile its own ANDROID_ID |

## Stack
- Kotlin, XML Views + ViewBinding, Material components. No Compose, no WebView, no cross-platform.
- Coroutines + Flow, MVVM, manual DI. Room for clone records.
- minSdk 28, compileSdk latest stable, targetSdk 35 (revisit only for Mode A).
- R8 and resource shrinking on. No analytics, ads or network permission.

## Modules
- `:app` UI only
- `:core` models, database, `CloneEngine` interface
- `:engine-repackage`
- `:engine-workprofile`
- `:engine-virtual` (isolated, so it can be disabled without breaking B and C)

`CloneEngine`: `isSupported()`, `create(request)`, `launch(id)`, `delete(id)`, `list()`.

## Platform facts (do not contradict)
- Without root or a virtual engine, a second copy of the same package cannot be installed in the same user.
- ANDROID_ID is scoped to signing key + user + device (Android 8+). Clones sharing a key share the ID.
- A work profile owner cannot set a custom ANDROID_ID.
- Normal apps cannot read IMEI on Android 10+. Do not build IMEI features.
- Usually only one work profile can exist. Private Space cannot be created by third-party apps.

## Scope limits
Do not add bypasses for Play Integrity, signature checks, anti-cheat, licensing or payment protection,
and no root/hook hiding. If a target app refuses to run as a clone, show "Not supported".

## Working rules
- Follow `MASTER_GUIDELINE.md` as the unified source of truth (including multi-clone support for cloning the same app multiple times in Modes A & B, and honest 1-clone-per-profile limit in Mode C).
- Do one phase at a time. Show a plan first, then code.
- **Mandatory Phase Gate Audit:** After completing each phase, run a full item-by-item check to verify nothing was skipped, mocked, or dropped. If anything is missing or skipped, implement it immediately and re-verify before reporting complete or moving to the next phase.
- After each phase run `./gradlew assembleDebug` and tests; fix errors before reporting.
- Never claim a feature works unless it was run on a device or emulator. Say "untested" otherwise.
- Check library license and last activity before adding it. Ask before adding any dependency.
- Heavy work runs off the main thread, with progress and readable error messages.
