# Changelog

All notable changes to **HushTone** are documented in this file.

## [1.0.2] - 2026-12-15

### Improved
- **Android 7–11 Solid Surface Clarity**: Switched floating control capsules and drawer on Android 7.0–11 (API 24–30) to 100% solid opaque surfaces with specular borders, preventing background cards and text from bleeding through without hardware blur.
- **Notification Playback Control**: Added a 1-tap "Stop" action button backed by a broadcast receiver to the background playback notification, ensuring audio can always be stopped reliably on Android 8+ where foreground notifications are locked.

### Fixed
- **Android < 13 Stability & RuntimeShader Isolation**: Isolated Android 13+ (API 33+) AGSL `RuntimeShader` and `RenderEffect` behind a non-inlined API 33 guard with graceful translucent fallback surfaces, eliminating `NoClassDefFoundError` crashes on Android 7.0–12 devices (including Oppo A5s / Android 9).

## [1.0.1] - 2026-12-15

### Added
- **Startup Splash Screen**: Pure black (`#000000`) launch splash screen displaying the white HushTone wave emblem centered at startup.

### Improved
- **Android TV Focus & Cross-Menu Gliding**: Fixed the collapsed Volume button focus frame and outer glow so it renders unclipped like Play/Stop, enhanced expanded slider focus visibility, and introduced a unified screen-level focus overlay that glides smoothly across all cards and menus (`Sleep Timer`, `Noise Type`, `Equalizer`, `Play/Stop`, `Volume`, top bar, side drawer, and dialogs).
- **Phone Portrait Dock Ergonomics**: Raised the floating `Play` and `Volume` capsule controls higher above the bottom navigation area for more comfortable one-handed thumb reach, with synchronized bottom scroll clearance.
- **User Guide Transitions**: Added a smooth center pop-up (`scaleIn` + `fadeIn`) transition when opening the User Guide and a full-width slide-out to the right when returning to the stationary main screen without black edge borders.
- **Android 7–11 Solid Surface Clarity**: Switched floating control capsules and drawer on Android 7.0–11 (API 24–30) to 100% solid opaque surfaces with specular borders, preventing background cards and text from bleeding through without hardware blur.
- **Notification Playback Control**: Added a 1-tap "Stop" action button backed by a broadcast receiver to the background playback notification, ensuring audio can always be stopped reliably on Android 8+ where foreground notifications are locked.

### Fixed
- **Android < 13 Stability & RuntimeShader Isolation**: Isolated Android 13+ (API 33+) AGSL `RuntimeShader` and `RenderEffect` behind a non-inlined API 33 guard with graceful translucent fallback surfaces, eliminating `NoClassDefFoundError` crashes on Android 7.0–12 devices (including Oppo A5s / Android 9).
- **GitHub Releases Update Checker**: Hardened GitHub Releases JSON parsing and added fallback handling so update checks remain reliable across network and API responses.

---

## [1.0.0] - 2026-12-14

### Initial Release
- Real-time 44.1 kHz / 16-bit PCM offline synthesizer for **White**, **Pink**, and **Brown** noise.
- Dual-mode 64-bit Biquad IIR **Equalizer** (`11-Band GEQ` and `Parametric EQ` with Low Cut, High Cut, and 4 peaking bands).
- **Sleep Timer** with presets (`15m`, `30m`, `1h`), custom duration input, and 10-second cosine-cubed fade-out.
- **Liquid Glass** adaptive UI with `System`, `Dark`, and `Light` themes, background playback service, Android TV landscape mode with `Audio Only` blackout, built-in **User Guide**, and in-app GitHub Releases updater.
