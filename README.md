# HyperOS 120Hz Fixer

A rootless Android utility (Kotlin + Jetpack Compose) paired with ADB Python telemetry scripts designed to stabilize **120 Hz** refresh rates on Xiaomi **HyperOS** LTPO devices — with automatic foreground detection for *Clash Royale* (`com.supercell.clashroyale`).

> **Language note:** The Android app UI, notification/log strings, and diagnostic report labels are currently in **Italian**.

---

## How It Works

On several HyperOS devices with LTPO displays, `com.miui.powerkeeper` aggressively throttles refresh rates down to 60 Hz (or lower) inside supported games after brief touches or thermal checks.

**HyperOS 120Hz Fixer** uses **Shizuku** (UID 2000 shell privileges, no root required) to execute:
1. `pm clear com.miui.powerkeeper`
2. `settings put system min_refresh_rate 120.0`
3. `settings put system peak_refresh_rate 120.0`

You can trigger the fix in three ways:
- **In-app button:** tap *Applica Fix Adesso (120Hz)* inside the Material 3 dashboard.
- **Automatic launch detection:** enable `ClashDetectionService` (Android `AccessibilityService`) so the fix runs automatically when *Clash Royale* enters the foreground (debounced with a 15-second cooldown).
- **Quick Settings Tile:** add the *Fix 120Hz* tile to the HyperOS Control Center / Quick Settings shade for one-tap execution anytime.

---

## Privacy & Disclaimer

- **100% offline:** the app does **not** request the `INTERNET` permission, collects no analytics, and performs no network requests.
- **Minimal permissions:** only `moe.shizuku.manager.permission.API` plus the optional `AccessibilityService` (`TYPE_WINDOW_STATE_CHANGED`, scoped to `com.supercell.clashroyale`) and `QuickSettings` tile binding.
- **Powerkeeper reset side effect:** running `pm clear com.miui.powerkeeper` resets Xiaomi Powerkeeper's cached per-app battery/refresh-rate profiles back to defaults. Use at your own discretion.

---

## Installation & Setup (Users)

### Prerequisites
- A Xiaomi device running **HyperOS** with a 120 Hz display.
- **Shizuku** installed and running (start via Wireless Debugging or `adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh`).

### Steps
1. Download `app-debug.apk` from the latest [GitHub Release](https://github.com/passo-polimi/hyperOS-framerate-fix/releases) (or build from source below).
2. Install the APK on your device (`adb install app-debug.apk` or via your file manager).
3. Open **Shizuku** and make sure the service is running.
4. Open **HyperOS 120Hz Fixer** and tap **Concedi Permesso Shizuku**.
5. *(Optional)* Enable the **Accessibility Service** from the card inside the app if you want automatic detection whenever *Clash Royale* is launched.
6. *(Optional)* Edit your Quick Settings tiles to add the **Fix 120Hz** tile.

---

## Build from Source

### Requirements
- **JDK 17** or **JDK 21** *(JDK 24+ is not recommended with Gradle 9.7.1 / AGP 8.6.0)*
- **Android SDK** (`compileSdk 35`, `minSdk 28`, `targetSdk 35`)

### Build Debug APK
On Windows (PowerShell):
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\gradlew.bat assembleDebug --no-daemon
```

On macOS / Linux:
```bash
./gradlew assembleDebug --no-daemon
```

Output APK path:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Python ADB Telemetry & Session Analysis

The repository includes two standalone Python 3 scripts (standard library only, no third-party `pip` dependencies) to measure real frame timing, CPU frequencies, thermal throttling, and SurfaceFlinger refresh rates over ADB.

### 1. Live Telemetry Collector (`live_perf_monitor.py`)
```bash
python live_perf_monitor.py --package com.supercell.clashroyale --interval 1.0
```
Optional flags:
- `--adb`: path to `adb` binary (defaults to `ADB_PATH` env var or `adb` on `PATH`)
- `--serial`: target device serial (defaults to `ANDROID_SERIAL` env var or single connected ADB device)
- `--package`: target Android package for `dumpsys gfxinfo` (default: `com.supercell.clashroyale`)
- `--output-dir`: output directory (default: `./debug_session`)
- `--interval`: polling interval in seconds (default: `1.0`)

Press `Ctrl+C` (or create `debug_session/stop.flag`) at the end of a gaming session to capture final `gfxinfo framestats` and filtered `logcat` events.

### 2. Report Generator (`analyze_session.py`)
```bash
python analyze_session.py --device-name "Xiaomi HyperOS"
```
Optional flags:
- `--output-dir`: folder containing `samples.json` and `framestats.txt` (default: `./debug_session`)
- `--device-name`: header label written into `debug_session/session_report.md`

Extracts total/janky frames, `50th`/`90th`/`95th`/`99th` percentiles, missed vsyncs, slow UI/draw counts, frame duration buckets (`>8.33ms`, `>16.66ms`, `>33.33ms`, `>50ms`), thermal peaks, CPU frequencies, and LTPO `ddic_min_fps` behavior.

---

## Project Structure

```text
hyperOS-framerate-fix/
├── .github/workflows/android-build.yml
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/hyperos/clash120hz/
│       │   ├── HyperOSFixerApp.kt
│       │   ├── core/FixManager.kt
│       │   ├── service/
│       │   │   ├── ClashDetectionService.kt
│       │   │   └── QuickFixTileService.kt
│       │   ├── shizuku/ShizukuHelper.kt
│       │   └── ui/
│       │       ├── MainActivity.kt
│       │       └── theme/
│       └── res/
├── live_perf_monitor.py
├── analyze_session.py
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── LICENSE
```

---

## License

Released under the [MIT License](LICENSE).
