# Solstice

**Solstice** (`app.solstice.jellyfin`) is a lively, cinema-first Kotlin & Jetpack Compose Jellyfin client targeting **both Android TV and Android Phone/Tablet** from a single unified APK.

## Highlights
- **Afterlight-Inspired Cinema UX**: Panoramic backdrop hero stages, frosted glass floating navigation chrome, lively WCAG-verified color presets (Electric Afterlight, Coral Sunset, Aurora Cyan, Emerald Cinema, Golden Marquee), and dynamic backdrop ambient glow.
- **Dual Form Factor (`DeviceFormFactor`)**: 100% shared ViewModels and domain logic powering both 10-foot Android TV D-pad ergonomics (`androidx.tv:tv-material`) and touch-native Android Phone/Tablet adaptive layouts (floating bottom bar, swipe gestures, bottom sheets, Picture-in-Picture).
- **Complete Wholphin Feature Parity**: Multi-server & multi-user auth (LAN discovery, Quick Connect, PIN lock), customizable Home hubs, rich Library browsing/filtering/A-Z jump, full Media3 playback (Direct Play/Transcode, HDR/DV, Trickplay, MediaSegments skip, Next Up, Subtitle styling & OpenSubtitles, Stats for Nerds), Live TV & 2D EPG/DVR, Music & Synced Lyrics, Photos slideshow, Voice Search, Seerr/Jellyseerr Discover & Requests, Android TV Watch Next, and Ambient Screensaver.

## Architecture & Specifications
- [UX & Design System](docs/UX_DESIGN_SYSTEM.md)
- [Feature Parity Specification](docs/FEATURE_PARITY_SPEC.md)
- [Android Environment & Build Architecture](docs/ARCHITECTURE.md)

## Build Requirements
- **JDK 17** (`Temurin 17` or compatible)
- **Android SDK**: `platforms/android-37.1` and `build-tools/36.0.0`
- **Gradle Wrapper**: `9.9.4` with **AGP `9.5.3`**, **Kotlin `2.4.21`**, **KSP `2.3.16`**

```powershell
# Assemble unified Android TV + Phone debug APK
.\gradlew.bat :app:assembleDebug --max-workers=4

# Run JVM unit & Robolectric tests
.\gradlew.bat testDebugUnitTest --max-workers=4
```
