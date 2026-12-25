# TapCadence

A transparent Android touch cadence and accessibility gesture automation utility built with Kotlin, Jetpack Compose, and Material 3.

TapCadence uses Android's official `AccessibilityService` gesture API (`dispatchGesture`) to perform user-configured taps with randomized timing, variable hold durations, radial touch dispersion, subtle micro-drift arcs, and customizable burst-and-rest cycles.

> **Transparency & Scope:** TapCadence does **not** read screen content (`canRetrieveWindowContent = false`), capture text or passwords, send telemetry, or include stealth / anti-detection / anti-cheat bypass features. Please respect the terms of service of any app you use.

---

## Features

- **Natural Timing Engine:** Switch between **Bell Curve (Gaussian)** and **Even Spread (Uniform)** randomization around a configurable base interval (`15 ms – 2500 ms`) with variance and variable hold durations (`10 ms – 260 ms`).
- **Organic Touch Motion:** Configurable radial dispersion around each target point plus optional quadratic Bezier micro-drift arcs during contact.
- **Burst & Rest Cycles:** Automatically pause between bursts with adjustable **Taps Per Burst** (`6–60`) and **Rest Min / Max Duration** (`0.25s – 10.0s`).
- **Multi-Point Sequences:** Add and reposition up to 6 numbered tap targets interactively.
- **Floating Overlay Controls:** Powered directly by `TYPE_ACCESSIBILITY_OVERLAY` (no extra `SYSTEM_ALERT_WINDOW` permission needed) with a draggable toolbar, live tap counter, toggleable target markers, self-tap collision protection, and callback-gated gesture dispatch so fast taps don't stall.
- **Interactive Sandbox Visualizer:** Test and tune timing directly inside the app with a smooth draw-phase Canvas showing expanding ripples, scatter heatmaps, drift vectors, live TPS, and an interval sparkline.
- **Local Presets & Session History:** Save, edit, duplicate, filter, and favorite custom presets and review past runs stored locally with Room.
- **Release Auto-Updates:** Automatically checks [`Vaelmir/TapCadence/releases`](https://github.com/Vaelmir/TapCadence/releases) on launch (including pre-releases) and shows an in-app **Update Available** banner with a direct download link for the latest `.apk`.

---

## Built-in Presets

| Preset | Category | Base Interval | Variance | Hold Range | Notes |
| --- | --- | --- | --- | --- | --- |
| **Pulse Surge** | Fast | 50 ms | ±35 ms | 12–20 ms | Random **10–30 taps/sec** bursts with random **1.0–10.0s** rest breaks |
| **God Mode** | Fast | 15 ms | ±5 ms | 10–16 ms | Maximum speed uniform burst cadence (~36 taps/sec) |
| **Ultra Fast** | Fast | 32 ms | ±10 ms | 14–24 ms | Rapid bell-curve spacing (~20 taps/sec) |
| **Super Fast** | Fast | 65 ms | ±18 ms | 20–36 ms | High-tempo cadence with light drift |
| **Brisk Cadence** | Fast | 155 ms | ±50 ms | 32–74 ms | Responsive single-point tapping with short breathers |
| **Gentle Rhythm** | Balanced | 380 ms | ±95 ms | 48–112 ms | Relaxed everyday pacing with soft touch drift |
| **Dual Alternating** | Sequence | 260 ms | ±75 ms | 45–95 ms | Alternates smoothly between two targets |
| **Reading Advance** | Slow | 1850 ms | ±340 ms | 60–125 ms | Periodic tap for hands-free page advancing |
| **Precision QA** | Testing | 250 ms | ±25 ms | 50–65 ms | Tight, repeatable timing for UI responsiveness tests |

---

## Permissions

TapCadence declares only the minimum required permissions:

- `android.permission.BIND_ACCESSIBILITY_SERVICE` — Dispatches user-started tap gestures (`canPerformGestures="true"`, `canRetrieveWindowContent="false"`).
- `android.permission.INTERNET` — Checks GitHub Releases for app updates.
- `android.permission.VIBRATE` — Optional tactile feedback.

---

## How to Install

Download the latest `.apk` from the [**Releases page**](https://github.com/Vaelmir/TapCadence/releases).

### Why Android / Play Protect May Block Installation

Because TapCadence is sideloaded outside Google Play and declares an `AccessibilityService`, **Google Play Protect's enhanced fraud protection** on Android 14+/15+ may automatically block browser/file-manager installs—sometimes with **no "Install anyway" option**. This is enforced by the OS.

### Installation Options

#### Option 1 — Install via ADB (Recommended)
Developer installs over USB aren't blocked by browser-sideload fraud protection:

1. Enable **Developer Options** and **USB Debugging** on your Android device.
2. Connect your phone to a computer with Android Platform Tools installed.
3. Run:
   ```bash
   adb install TapCadence.apk
   ```

#### Option 2 — Temporarily Pause Play Protect
If installing directly on your phone without a computer:

1. Open **Google Play Store** → tap your **profile icon** → **Play Protect** → **Settings (gear icon)**.
2. Temporarily turn off **Scan apps with Play Protect**.
3. Open the downloaded `.apk` and install it (allow **Install unknown apps** for your browser or file manager if prompted).
4. Turn **Scan apps with Play Protect** back **on** immediately afterward.

#### Updating Over an Older Build
If you see *"App not installed as package conflicts with an existing package"*, the older install was signed with a different key (for example, debug vs. release). Uninstall the older version first, then install the new APK.

### Enable Accessibility Service After Installing (Android 13+)

If Android grays out the **TapCadence Gesture Service** toggle with **"Restricted setting"**:

1. Open **Settings → Apps → TapCadence**.
2. Tap the **⋮** menu in the top-right corner and select **Allow restricted settings**.
3. Go to **Settings → Accessibility → TapCadence Gesture Service** and toggle it **On**.

---

## Quick Start

1. Open the **Studio** tab and tap **Set Up** in the top status card (or follow the steps above) to enable **TapCadence Gesture Service**.
2. Return to TapCadence and tap **Show Overlay** to display the floating control bar and numbered target markers.
3. Switch to your target app, drag the **`⋮⋮`** handle to move the bar, and drag the numbered circle(s) onto the spot(s) you want tapped.
4. Press the **teal Play (▶)** button on the floating bar to start. Press it again to pause/stop, or tap **X** to close the bar.
5. Use the **Sandbox** tab anytime to preview your cadence without enabling Accessibility settings.

---

## Auto-Updates

By default, TapCadence checks **`https://github.com/Vaelmir/TapCadence/releases`** when the app opens (configurable under the **Activity → App Updates** card).

For automatic update detection to work:
- The repository must be **Public**.
- Create a published Release (or Pre-release) tagged with a newer version than the installed build (e.g., `v1.1.0`).
- Attach the built `.apk` file as a release asset so the in-app **Direct Download** button links straight to the APK.

---

## Tech Stack

- **Kotlin** & **Jetpack Compose** (Material Design 3, adaptive NavigationBar / NavigationRail)
- **Room** (local persistence for presets and session history)
- **Coroutines & StateFlow** (MVVM architecture)
- **Android `AccessibilityService`** (`dispatchGesture` + `TYPE_ACCESSIBILITY_OVERLAY`)
- **Bundled Typography:** Space Grotesk, Inter, and JetBrains Mono

---

## Running Tests

```bash
./gradlew :app:testDebugUnitTest
```
