# LiteCloner — Phase 5a: Virtual Engine Research Report (No Code Written)

> Status: **Research Only — Waiting for User Decision**  
> Scope: Evaluate BlackBox forks for `:engine-virtual` (Mode A: unchanged package, isolated runtime, random 16-hex `ANDROID_ID` per virtual user).

---

## 1. Candidate Evaluation Matrix

| Criterion | `FBlackBox/BlackBox` (Original) | `ALEX5402/NewBlackbox` | `Black00Z/Blacks-BlackBox` |
|---|---|---|---|
| **License** | Apache 2.0 | Apache 2.0 | Apache 2.0 |
| **Maintenance** | Archived / inactive | Active community fork | Active community fork |
| **Android 14 / 15 / 16** | Broken on newer Android | Claims Android 5.0–16 support (`2.0-r1beta`+) | Focused on Android 14+ |
| **Build requirements** | Older SDK/NDK | Android SDK 34+, JDK 17; NDK r27+ recommended | Modern SDK/NDK |
| **16 KB page size** | **Not ready** (legacy `.so`) | **Must verify ELF `LOAD` alignment (`0x4000`)** on every bundled `.so` (`Dobby`, `xDL`, sandbox libs) before trusting | **Must verify** |
| **Bundled Xposed / hooks** | Yes (BXposed / hook engine) | Native hooks (`Dobby`, `xDL`); Xposed variants often exist — **must strip** | Includes extra features (e.g., local VPN ad-blocking, backup/restore) — **must strip** |
| **Network / VPN code** | Minimal/none in core | Must audit line-by-line before importing | **Includes local VPN ad-blocking** (conflicts with LiteCloner's zero-network design) |
| **Detection-hiding / anti-cheat** | Some forks bundle it | Must audit and **remove all** detection-hiding logic per `AGENTS.md` | Must audit and remove |

---

## 2. Critical Technical Risks for Mode A

1. **16 KB Page Size Enforcement (Android 15/16):**
   - Native `.so` libraries (`Dobby`, `xDL`, BlackBox native core) compiled with older NDK toolchains have 4 KB alignment and will crash (`SIGSEGV`) or fail installation (`INSTALL_FAILED_INVALID_APK`) on 16 KB devices.
   - Rebuilding from source with **NDK r27+** and `-Wl,-z,max-page-size=16384` is mandatory, and every `.so` must be verified with `readelf -l`.
2. **APK Size Impact (`< 8 MB` target):**
   - Bundling a full virtual engine (`BCore` + native libs for multiple ABIs) increases APK size substantially. Shipping only `arm64-v8a` or isolating Mode A in a separate build flavor (`lite` vs `full`) is needed to preserve the lightweight core target.
3. **Permission & Security Sharing:**
   - All Mode A virtual clones execute inside LiteCloner's process/UID and share LiteCloner's permissions. **Banking, payment, and sensitive accounts should never be used in Mode A.**
4. **Hidden Hooks / Xposed / Network Code:**
   - Per `AGENTS.md`, we must strip Xposed loading, detection-hiding features, VPN/ad-block code, and any network/analytics calls before integrating into `:engine-virtual`.
5. **Runtime Fragility:**
   - Virtual engines rely on undocumented internal Android framework behaviors that routinely break on OS updates and OEM skins.

---

## 3. Recommended Options (Waiting for User Decision)

- **Option A — Defer Mode A & Ship v1 with Modes B + C First *(Recommended)***
  - Keep `:engine-virtual` as an honest `"Not supported yet"` stub.
  - Test **Mode C (Work Profile)** and **Mode B (Repackage, multi-clone)** thoroughly on real Android devices first (Phase 6), keeping APK `< 8 MB` and zero native/hook risk.
- **Option B — Audit & Integrate `ALEX5402/NewBlackbox` (Minimal Hook Only)**
  - Clone `ALEX5402/NewBlackbox` into a scratch directory, audit every `.so` (16 KB alignment) and Java/Kotlin file (strip Xposed, detection hiding, network code), then integrate only the minimal `ANDROID_ID` hook inside `:engine-virtual` + add a test guest app debug screen showing `ANDROID_ID`.
- **Option C — Dual Build Flavors (`lite` without Mode A, `full` with Mode A)**
  - Keep the default `lite` APK tiny (`< 8 MB`) and strictly public-API, while allowing an optional `full` personal build with `:engine-virtual` enabled.

---

## 4. Phase 5a Gate Audit

| Requirement | Status |
|---|---|
| No code written during Phase 5a | **PASS** |
| Evaluated `ALEX5402/NewBlackbox` + alternatives (`FBlackBox/BlackBox`, `Black00Z/Blacks-BlackBox`) | **PASS** |
| Checked license (Apache 2.0), maintenance, Android 14/15/16, 16 KB page size, required SDK/NDK, hidden-hook/Xposed/network risks | **PASS** |
| Documented decision options and waited for user approval | **PASS** |
| Actual runtime compatibility on Android 14/15/16 | **UNTESTED** |
