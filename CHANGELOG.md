# Changelog

All notable changes to **HushTone** are documented in this file.

## [1.0.1] - 2026-12-14

### Added
- **In-App GitHub Releases Updater**: Automatic release checks against `erwindaaditama/HushTone` on startup plus a manual "Check for Updates" option in the side drawer, with changelog preview, APK download progress, and package installer handoff.
- **Spring-Sliding TV Focus & Selector Animations**: Smooth spring-animated sliding focus rings and selection capsules across sound type, sleep timer, equalizer mode/bands, and theme selectors on Android TV.

### Changed
- **Landscape Controls Dock**: Unified Play/Stop Liquid Glass capsule with an upward-expanding Volume capsule in the bottom-right corner across phone, tablet, and Android TV landscape layouts.
- **Android TV Background Playback**: Sound playback now continues when pressing the Home button on Android TV.
- **Android TV Banner & Full-Height Columns**: Updated the Leanback TV banner to pure `#000000` with crisp white soundwave mark and wordmark, and extended both TV workspace columns cleanly down to the 27dp overscan margin with dedicated scroll clearance inside the Equalizer column.
- **TV User Guide Page Scrolling**: Replaced per-card focus jumping with smooth D-Pad Up/Down page-level scrolling and automatic focus return to the Back button at the top.

## [1.0.0] - Initial Release

- 100% offline real-time White, Pink, and Brown noise synthesis (`AudioTrack` 44.1 kHz / 16-bit PCM).
- Dual-mode 64-bit Biquad IIR Equalizer (11-band Graphic EQ and 6-node Parametric EQ).
- Sleep Timer with quick presets (`15m`, `30m`, `1h`), custom duration, and 10-second gentle fade-out.
- Adaptive Liquid Glass UI for phones, tablets, and Android TV with dark/light/system themes and Audio Only screen blackout mode.
