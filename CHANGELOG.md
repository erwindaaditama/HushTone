# Changelog

All notable changes to **HushTone** are documented in this file.

## [1.0.4] - 2026-12-17

### Improved
- **Volume-Styled Sleep Timer Slider & Direct Tap Editing**: Added a 13-stop stepped scrub slider (`Off` to `12h`) with a rounded track, larger resting white capsule thumb, 13 discrete tick marks, and aligned scale labels (`0`, `15m`, `1h`, `5h`, `12h`) alongside `Off | 15m | 30m | 1h | 2h` preset chips. Removed the pencil icon, pause button, and helper caption—tapping directly on hours or minutes in the timer readout focuses the matching inline input field (`Hours` or `Minutes`), while preserving zero-padded countdown digits (`1h 00m 00s`, `59m 00s`) and matching the **Sleep Timer** heading style with **Noise Type** and **Equalizer**.
- **Cleaner Tactile Controls & Drawer Header**: Applied subtle press-scale animations without rectangular ripple boxes on the Play/Stop and Volume capsules, and removed the redundant `X` close button from the Menu header while keeping the top-left **Menu** title.
- **Android TV Equalizer & PEQ Ergonomics**: Moved **HC** (High Cut) to the far right of the Parametric EQ strip (`LC | 1 | 2 | 3 | 4 | HC`), and routed D-Pad `Up` from PEQ node pills directly to the `On / Bypass` toggle.

### Fixed
- **Android TV Focus & Scrolling**: Trapped D-Pad focus inside the open right-side Menu drawer, restored focus to the collapsed Volume capsule when the Volume slider closes, fixed smooth full-page D-Pad scrolling in the **User Guide**, and tightened the Equalizer switch focus ring so it frames the switch pill cleanly without leaking.

## [1.0.3] - 2026-12-16

### Improved
- **Unified Single-Box Sleep Timer**: Replaced the separate bottom input box with direct inline Hours (`HH`) and Minutes (`MM`) editing inside the timer display (`:00` seconds locked, direct blinking cursor without extra inner boxes). Tapping `Custom` starts clean from `00:00`, tapping numbers during an active preset carries over the preset duration, the `Custom` pill smoothly morphs into `Set` once a duration is entered, duration conversion runs only upon starting, a non-shifting `X` clear button resets to `00`, and staggered rolling digit animations match preset transitions on both `Set` and `Clear`.
- **Adaptive Update Dialog & Cleaner Menu**: Rendered the update dialog inside the main window with real Liquid Glass backdrop blur on Android 12+ and 100% solid opaque surfaces on Android 7–11, and simplified the Check for Updates drawer subtitle to show only the current installed version.
- **Light UI & Theme Selector Polish**: Softened the Light mode backdrop, cards, and side drawer to a calm cool grey palette, and removed the outer card frame and border around the System/Dark/Light selector in the drawer.
- **API-Adaptive Playback Notification**: Restored `"Swipe to stop"` on Android 12+ (`API 31+`) while keeping the dedicated `"Playing"` + 1-tap `Stop` action button on Android 7–11 (`API 24–30`).

### Fixed
- **Settings Preserved Across APK Updates**: Added an automatic one-time DataStore migration from legacy `lumina_noise_preferences` to `hushtone_preferences` alongside Android backup/extraction rules so user settings survive direct over-the-top APK updates.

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
