# LiteCloner — Phase 0: Architecture & Data Model

> Status: **Phase 0 Deliverable** (No code written yet)  
> Stack locked: **Kotlin, XML Views + ViewBinding, Material Components (Material 3 theming), Coroutines + Flow, MVVM, Manual DI, Room** (`minSdk 28`, `targetSdk 35`, R8 + resource shrinking, no Compose, no WebView, no network permission).

---

## 1. Multi-Module Structure

```text
LiteCloner/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle/libs.versions.toml
├── app/                     # :app — UI layer only (Activities, Fragments, ViewModels, Adapters, resources)
├── core/                    # :core — CloneEngine, CapabilityEngine, Room DB, models, Keystore & result helpers
├── engine-workprofile/      # :engine-workprofile — Mode C (DeviceAdminReceiver, provisioning, LauncherApps)
├── engine-repackage/        # :engine-repackage — Mode B (ARSCLib, apksig, PackageInstaller sessions)
└── engine-virtual/          # :engine-virtual — Mode A (isolated; can be disabled without breaking B or C)
```

### Dependency Direction
```text
:app ──► :core
:app ──► :engine-workprofile ──► :core
:app ──► :engine-repackage   ──► :core
:app ──► :engine-virtual     ──► :core   (optional / isolated via feature toggle)
```
No engine module may depend on another engine module or on `:app`.

---

## 2. Internal Package Layout

### `:app`
```text
app/src/main/java/com/litecloner/app/
  LiteClonerApp.kt           # Manual DI container initialization
  MainActivity.kt            # Single-activity host, edge-to-edge insets, bottom navigation / fragment host
  di/AppContainer.kt         # Manual DI graph (DB, repositories, engines, dispatchers)
  navigation/                # Fragment/sheet navigation helpers
  feature/
    home/                    # Dashboard + Clone list (RecyclerView + DiffUtil + Create Clone CTA)
    apppicker/               # Installed launchable apps + search + async icon loader + memory cache
    modesheet/               # Mode selector bottom sheet (Virtual / Repackage / Work Profile + 1-line limit)
    clonecreation/           # Capability check → warnings → confirmation → progress → truthful result
    clonemanager/            # Clone detail view (launch, rename label, Regenerate ANDROID_ID, + Clone again, delete)
    workprofile/             # Provisioning status & guidance (including foreign profile owner warning)
    packagevariant/          # SAF APK picker, package suffix preview, key/signing status
    activity/                # Local activity log & device capability diagnostics
    settings/                # Theme (System/Light/Dark), dynamic color, language slot, diagnostics, privacy, about/OSS
```

### `:core`
```text
core/src/main/java/com/litecloner/core/
  common/                    # Dispatchers, coroutine helpers, ID generator (16-hex CSPRNG)
  result/                    # AppResult<T>, UserMessageError, ProgressState
  platform/                  # CapabilityEngine, CapabilityReport, DeviceEnvironmentInspector
  security/                  # KeystoreManager (AES/GCM wrapper for per-clone signing key storage)
  database/                  # LiteClonerDatabase, CloneDao, ActivityLogDao, entities
  model/                     # CloneMode, CloneRecord, CloneRequest, CloneStatus, InstalledAppInfo
  engine/                    # CloneEngine interface & stub/registry helpers
```

---

## 3. Data Model (Multi-Instance Room Schema)

Supports **multiple independent clones of the same `originalPackageName`** (Modes A & B) and accurately records Mode C's 1-per-profile limit.

### `CloneMode`
```kotlin
enum class CloneMode {
    VIRTUAL,       // Mode A: unchanged package, virtualUserId + custom 16-hex ANDROID_ID
    REPACKAGE,     // Mode B: changed package suffix, unique signing key per clone
    WORK_PROFILE   // Mode C: unchanged package, managed profile (max 1 extra clone per app)
}
```

### `CloneStatus`
```kotlin
enum class CloneStatus {
    PENDING_USER_ACTION,
    CREATING,
    INSTALLED,
    NEEDS_SETUP,
    FAILED,
    REMOVED
}
```

### `CloneRecord` (Room Entity: `clones`)
| Column | Type | Purpose |
|---|---|---|
| `cloneId` | `String` (PK, UUID) | Unique identifier for this clone instance |
| `originalPackageName` | `String` (indexed) | Source app package name |
| `originalAppName` | `String` | Original app display name |
| `instanceIndex` | `Int` | Sequential instance number per original app (`1, 2, 3...`) |
| `displayLabel` | `String` | Editable local label (e.g., `Notes #2`, `Notes #3`) |
| `mode` | `CloneMode` | `VIRTUAL`, `REPACKAGE`, or `WORK_PROFILE` |
| `status` | `CloneStatus` | Truthful lifecycle status |
| `targetPackageName` | `String?` | Mode B: e.g., `com.example.app.clone1`; null/original for A & C |
| `signingKeyAlias` | `String?` | Mode B: Android Keystore alias protecting this clone's signing key |
| `virtualUserId` | `Int?` | Mode A: isolated virtual user slot (`1, 2, 3...`) |
| `androidId` | `String?` | Mode A: random 16-hex `ANDROID_ID` (regenerable); null for B & C |
| `userProfileSerial` | `Long?` | Mode C: managed profile serial from `UserManager` |
| `lastError` | `String?` | Human-readable error message if `status == FAILED` |
| `createdAtEpochMs` | `Long` | Creation timestamp |
| `updatedAtEpochMs` | `Long` | Last update timestamp |

### `ActivityLogEntry` (Room Entity: `activity_logs`)
| Column | Type | Purpose |
|---|---|---|
| `id` | `Long` (PK, auto) | Entry ID |
| `cloneId` | `String?` | Optional link to a clone record |
| `mode` | `CloneMode?` | Related clone mode |
| `action` | `String` | e.g., `CREATE_REQUESTED`, `PROVISION_STARTED`, `LAUNCH`, `DELETE`, `REGENERATE_ID` |
| `outcome` | `String` | `SUCCESS`, `PENDING`, `CANCELLED`, `FAILED`, `NOT_SUPPORTED` |
| `message` | `String` | Readable local diagnostic message |
| `timestampEpochMs` | `Long` | Event timestamp |

---

## 4. `CloneEngine` Interface Contract

```kotlin
interface CloneEngine {
    val mode: CloneMode

    /** Never fake support. Always inspect real platform capability. */
    suspend fun isSupported(targetPackageName: String? = null): CapabilityResult

    /**
     * Heavy work runs off the main thread. Emits progress updates and ends with
     * a truthful Success, PendingUserAction, or Failure state.
     */
    fun create(request: CloneRequest): Flow<CloneOperationEvent>

    /** Launches the clone instance without affecting the original app. */
    suspend fun launch(cloneId: String): AppResult<Unit>

    /**
     * Removes the clone record and/or guides OS removal.
     * MUST NEVER delete the original app or its data.
     */
    suspend fun delete(cloneId: String): AppResult<Unit>

    /** Reactive list of managed clone records for this engine mode. */
    fun list(): Flow<List<CloneRecord>>
}
```

### `CloneRequest`
```kotlin
data class CloneRequest(
    val originalPackageName: String,
    val originalAppName: String,
    val desiredDisplayLabel: String,
    val instanceIndex: Int,
    val mode: CloneMode,
    val customPackageSuffix: String? = null, // Mode B (e.g., "clone1")
    val sourceApkUri: String? = null         // Mode B SAF URI if user picked an APK file
)
```

---

## 5. `CapabilityEngine` Contract

Structured results returned before any clone operation begins:
```kotlin
enum class CapabilityStatus {
    SUPPORTED,
    SUPPORTED_WITH_USER_ACTION,
    NOT_SUPPORTED,
    REQUIRES_CONFIGURATION,
    FAILED
}

data class CapabilityResult(
    val status: CapabilityStatus,
    val mode: CloneMode,
    val summary: String,
    val details: String,
    val suggestedAlternatives: List<CloneMode> = emptyList()
)
```

Checks performed using public SDK APIs only:
1. Android API level (`Build.VERSION.SDK_INT`).
2. `PackageManager.FEATURE_MANAGED_USERS` support.
3. Whether LiteCloner itself is running inside a managed profile.
4. Whether an existing Work Profile exists and whether it is owned by another app.
5. Whether `ACTION_PROVISION_MANAGED_PROFILE` is resolvable.
6. Whether user approval is required (provisioning / `PackageInstaller` session).
7. Available internal storage (minimum buffer before APK copy/repackage).
8. Multi-clone duplicate check: if Mode C already has 1 clone of `originalPackageName`, return `NOT_SUPPORTED` with clear 1-clone-per-profile explanation and suggest `listOf(CloneMode.REPACKAGE, CloneMode.VIRTUAL)`.

Never infer capability from device brand alone. Never silently downgrade to another mode.

---

## 6. Screen List & Core UX Flows

1. **Home / Dashboard (`HomeFragment`)** — Device capability summary strip, managed clone count, quick recent activity snippet, prominent **Create Clone** button, and clone list (`RecyclerView` + `DiffUtil`: icon, editable label, mode badge, status pill, Launch, Delete).
2. **App Picker (`AppPickerFragment`)** — Launchable installed apps (`PackageManager`), search & filter, async icon loading off main thread, badge showing how many clones already exist for an app, `+ Clone again` support.
3. **Mode Selection Sheet (`ModeSheetBottomSheet`)** — Virtual / Repackage / Work Profile options, each with a concise **one-line limitation** and live capability badge.
4. **Clone Creation Flow (`CloneCreationFragment`)** — Capability check → requirements/warnings confirmation → off-main-thread progress → truthful Success / Pending / Failed result + next step.
5. **Clone Manager (`CloneDetailFragment`)** — Original app info, mode, target package (B), profile status (C), `ANDROID_ID` + **Regenerate** button (A), rename display label, `+ Clone again`, Launch, Remove with explicit warning.
6. **Activity & Diagnostics (`ActivityFragment`)** — Local action log and device capability report (local-only).
7. **Settings (`SettingsFragment`)** — Theme (System / Light / Dark), Dynamic Color (Android 12+), Language selection architecture, Diagnostics link, Privacy statement (zero network/analytics), About, Version, Open-Source notices.

**UI Craft Rules:** Edge-to-edge system bar & cutout insets, ≥ 48dp touch targets, light/dark themes, large font scaling, small screens & tablets, subtle short transitions, explicit loading/empty/permission-denied/unsupported/error states.

---

## 7. Security, Privacy & Performance Design

- **Zero network permission** (`INTERNET` is not declared in `AndroidManifest.xml`).
- **No analytics, no ads, no third-party tracking SDKs.**
- **No hardcoded keys or passwords.** Per-clone signing keys in Mode B protected via Android Keystore.
- **Release build:** R8 minify + resource shrinking enabled. Release APK size target: **< 8 MB**.
- **Async everywhere:** App icon loading, Room queries, file copies, manifest rewriting, and signing always run off the main thread.
- **No fake claims:** Every runtime metric (cold start, memory, APK size) and device feature is marked `"untested"` until actually run on a device/emulator.
