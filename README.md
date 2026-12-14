# HushTone

**Real-time offline ambient noise synthesizer & 64-bit DSP equalizer for Android & Android TV.**

HushTone generates continuous **White**, **Pink**, and **Brown** noise mathematically in real time at **44,100 Hz / 16-bit PCM** using Android's `AudioTrack` API and a 64-bit floating-point **Biquad IIR DSP** chain—with zero pre-recorded audio loops, zero tracking, and zero API keys required.

---

## Key Features

### Real-Time Audio & DSP Engine
- **Mathematical Noise Synthesis**: Generates sample-accurate White, Pink, and Brown noise on a dedicated high-priority audio thread with zero loop seams.
- **Dual-Mode 64-bit Biquad Equalizer**:
  - **11-Band Graphic EQ (`GEQ`)**: Fixed octave-spaced bands (`31 Hz`, `62 Hz`, `125 Hz`, `250 Hz`, `500 Hz`, `1 kHz`, `2 kHz`, `4 kHz`, `8 kHz`, `16 kHz`, `20 kHz`) at `Q = 1.414`.
  - **Parametric EQ (`PEQ`)**: Ordered signal chain (`Low Cut` → `High Cut` → 4 adjustable `Parametric` peaking bands) with live frequency, gain, and Q-factor tuning and interactive curve visualization.
- **Click-Free Gain & Envelope Transitions**:
  - **350 ms** smooth fade-in and fade-out on play/stop.
  - **300 ms** raised-cosine S-curve transitions on mute, unmute, and volume bar taps, paired with zipper-free real-time drag smoothing.
  - **10-second** cosine-cubed sleep timer fade-out so playback gently dissolves without abrupt silence.

### Sleep Timer & Background Playback
- **Preset & Custom Sleep Timers**: Quick presets (`15m`, `30m`, `1h`) plus custom duration input with live countdown.
- **Foreground Media Service**: Continues reliable background playback (`mediaPlayback` foreground service) with optional playback notifications and hardware media key support (`Play`, `Pause`, `Play/Pause`, `Stop`), including continued playback when returning to the Android TV Home screen.

### Adaptive Liquid Glass UI, Android TV & In-App Updates
- **Liquid Glass Aesthetics**: Real-time GPU `RenderEffect` backdrop blur on Android 12+ (`API 31+`) with translucent frosted fallback on Android 7.0–11 (`API 24–30`).
- **Unified Landscape Controls Dock**: Bottom-right Play/Stop capsule paired with an upward-expanding Volume capsule across phones, tablets, and Android TV.
- **Dynamic Ambient Halo & Themes**: Atmospheric color wash reacting to the active noise color and playback state, with `System`, `Dark`, and `Light` theme modes persisted locally via Jetpack DataStore.
- **Right-Side Gesture Drawer & User Guide**: Swipeable settings drawer (`Theme`, `Notification`, `Ambient`, `User Guide`, `Check for Updates`) with built-in interactive guide documentation.
- **Android TV Ready**: Includes `LEANBACK_LAUNCHER` support, pure black TV banner, overscan-safe full-height 2-column landscape layout, smooth spring-sliding D-pad focus and selector animations, remote `Menu` / media button shortcuts, `Audio Only` screen blackout mode, edit-lock navigation for EQ sliders, and smooth page-level D-pad scrolling in the User Guide.
- **GitHub Releases Auto-Updater**: Checks [`erwindaaditama/HushTone`](https://github.com/erwindaaditama/HushTone) Releases on launch or manually from the side drawer, displaying release notes, streaming APK download progress, and system installer handoff via `FileProvider`.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin (`2.4.21`), Coroutines & `StateFlow` |
| **UI Toolkit** | Jetpack Compose + Material Design 3 |
| **Audio & DSP** | Android `AudioTrack` (`44.1 kHz`, 16-bit PCM), Custom 64-bit `Double` Biquad IIR Filters |
| **Persistence** | Jetpack DataStore (Preferences) |
| **Background Execution** | Android Foreground Service (`mediaPlayback`) |
| **Updates & Networking** | Retrofit, OkHttp, Moshi `JsonReader` (GitHub Releases API), `FileProvider` |
| **Build System** | Gradle Kotlin DSL (`AGP 9.1.1`), Version Catalog (`libs.versions.toml`) |
| **SDK Compatibility** | `minSdk 24` (Android 7.0) · `targetSdk 36` · `compileSdk 36` |
| **Testing** | JUnit 4, Kotlinx Coroutines Test, Robolectric |

---

## Architecture & Signal Flow

```text
┌────────────────────────────────────────────────────────────────────┐
│                    Jetpack Compose UI & Themes                     │
│  (Liquid Glass Surfaces · Noise / Timer / EQ Cards · TV Focus)     │
└─────────────────────────────────┬──────────────────────────────────┘
                                  │ StateFlow / User Actions
┌─────────────────────────────────▼──────────────────────────────────┐
│             MainViewModel & PlaybackStateCoordinator               │
│     (DataStore Settings · Sleep Timer · GitHub Release Updater)    │
└─────────────────────────────────┬──────────────────────────────────┘
                                  │ Lifecycle & Media Controls
┌─────────────────────────────────▼──────────────────────────────────┐
│               NoisePlaybackService & AudioDspEngine                │
│  44.1 kHz Generators ─▶ 64-bit Biquad EQ Chain ─▶ PCM AudioTrack   │
└────────────────────────────────────────────────────────────────────┘
```

### Project Structure

```text
app/src/main/java/com/hushtone/app/
├── audio/           # Foreground service & playback/timer coordinator
├── data/            # Jetpack DataStore preferences repository
├── dsp/             # Real-time AudioTrack engine, noise generators & biquad filters
├── model/           # Immutable UI state, EQ & timer models
├── ui/
│   ├── components/  # Modular cards, Liquid Glass surfaces, PEQ/GEQ, drawer & update dialog
│   └── theme/       # Color tokens, typography, TV focus helpers & blur layers
├── update/          # GitHub Releases API client, JsonReader parser & APK download/installer
├── LuminaNoiseApplication.kt
└── MainActivity.kt
```

---

## Getting Started

### Prerequisites
- **Android Studio** (Meerkat or newer recommended) with **JDK 17 or 21** (Java 11 bytecode target)
- **Android SDK 36** installed

### 1. Clone the Repository

```bash
git clone https://github.com/erwindaaditama/HushTone.git
cd HushTone
```

### 2. Restore or Generate `debug.keystore`

`debug.keystore` is excluded from Git tracking via `.gitignore`. Before running a debug build locally, restore it from `debug.keystore.base64` (included in the repository) or generate a standard debug keystore:

**macOS / Linux:**
```bash
base64 -d debug.keystore.base64 > debug.keystore
```

**Windows (PowerShell):**
```powershell
[IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content "debug.keystore.base64" -Raw).Trim()))
```

*(Alternatively, copy `~/.android/debug.keystore` or generate a fresh keystore with alias `androiddebugkey` and password `android`.)*

### 3. Build & Run

Using the Gradle wrapper:

```bash
# Build debug APK
./gradlew assembleDebug

# Install directly onto a connected device or emulator
./gradlew installDebug
```

Or open the project folder directly in **Android Studio**, select **JDK 21** under **Settings → Build, Execution, Deployment → Build Tools → Gradle**, and press **Run**.

### 4. Run Unit Tests

```bash
./gradlew :app:testDebugUnitTest
```

---

## Privacy & Offline Guarantee

- **100% Offline Audio & Settings**: All audio synthesis, 64-bit DSP filtering, sleep timers, and preferences stay strictly on-device with zero telemetry, analytics, or API keys.
- **Update-Only Network Access**: Network permissions (`INTERNET` / `ACCESS_NETWORK_STATE`) are used solely for checking public GitHub Releases on `erwindaaditama/HushTone` and downloading user-approved APK updates.
