# LiteCloner: Antigravity Guide

## Setup
1. Android Studio (SDK er jonno), JDK 17 ar Antigravity IDE install korun.
2. Faka folder `LiteCloner` khulun, `AGENTS.md` file ta root e rakhun. Antigravity eta nije porbe.
3. Phone e Developer options > USB debugging on korun.
4. `git init` korun, protita phase sesh hole commit korun.

## Prompts (ekta ekta kore din)

### Phase 0: Plan
```
Read AGENTS.md. Do not write code yet. Give me the module structure, screen list,
data model, the CloneEngine interface, and the main technical risks of each mode.
Wait for my approval.
```

### Phase 1: Base app + UI
```
Create the Gradle project and modules from AGENTS.md. Build these screens:
1) Home: list of clones (icon, name, mode badge, launch, delete)
2) App picker: installed launchable apps with search
3) Mode sheet: Virtual / Repackage / Work Profile, each with a one-line limitation
4) Settings
Use RecyclerView + DiffUtil, load icons off the main thread, support dark mode.
Engines are stubs that report "Not supported yet". Release APK target: under 8 MB.
```

### Phase 2: Work Profile (shobcheye stable)
```
Implement :engine-workprofile. Add a DeviceAdminReceiver, start provisioning with
ACTION_PROVISION_MANAGED_PROFILE, handle provisioning success, enable the profile,
clone a chosen app with DevicePolicyManager.installExistingPackage, launch it via
LauncherApps, and remove clones. Detect an existing work profile owned by another
app and explain it to the user. Handle split APK failures and unsupported devices.
```

### Phase 3: Repackage
```
Implement :engine-repackage for apps I have the right to copy, for personal use.
Steps: copy base and split APKs; edit the binary manifest (ARSCLib) to change package,
provider authorities and custom permissions, and make relative class names absolute;
keep native libs aligned; generate one signing key per clone, stored encrypted with
Android Keystore; sign all splits with apksig; install with PackageInstaller sessions.
Updates must reuse that clone's key. Test with 3 simple open-source apps first.
```

### Phase 4: Virtual (shobcheye kothin)
```
Research first, no code. Evaluate BlackBox forks (e.g. ALEX5402/NewBlackbox) for
license, maintenance, Android 14/15/16 support, 16 KB page size, required targetSdk,
and any bundled hidden-hook or network code. Report and wait for my decision.
```
Approve korar por:
```
Integrate the approved engine inside :engine-virtual only. Each virtual user gets a
random 16-hex ANDROID_ID, stored in Room, with a "Regenerate" button. Hook only what
is needed for that. Remove Xposed loading and detection-hiding features.
Add a debug screen in a test guest app that shows the ANDROID_ID it sees.
```

### Phase 5: Test + release
```
Write unit tests for manifest rewriting and ID generation. Make a test matrix for
Android 9, 12, 14, 15, 16 and record real pass/fail per mode. Profile cold start and
memory, fix the biggest problems, then build a signed release APK.
```

## Error hole ei prompt
```
Here is the logcat: <paste>. Find the root cause first and explain it,
then make the smallest fix. Do not change unrelated files.
```

## Age theke jene rakhun
- **Mode A** possible, kintu shobcheye vanga-proun. Clone gulo apnar app er vitorei chole ar apnar app er permission share kore, tai banking ba important account rakhben na. Kono kono engine er jonno targetSdk komate hoy, ar Play Store e publish kora kothin hobe.
- **Mode B** te Google Sign-in, push notification, banking app, game onek shomoy kaj korbe na.
- **Mode C** te custom device ID dewa jay na, system nijei alada ID dey.
- **Sideloading:** Google er developer verification 2026 e Brazil, Indonesia, Singapore, Thailand e shuru hoyeche, 2027 e global howar kotha. Tokhon unregistered clone install korte ADB ba "advanced flow" lagte pare.
