<div align="center">

<img src="docs/stax-icon.png" width="128" height="128" alt="Stax icon" style="border-radius: 28px;" />

# Stax

**High-refresh-rate Liquid Glass music player for Android** — crafted with smooth 90–120 fps motion, HD 3D CoverFlow, lossless FLAC support, and Metrolist-inspired focused lyrics.

[![Latest Release](https://img.shields.io/github/v/release/utkpjpt/STAX?label=release&color=00BFA5)](https://github.com/utkpjpt/STAX/releases/latest)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-34D399)](#)
[![Built with Kotlin](https://img.shields.io/badge/Kotlin-2.3%20%7C%20Compose-7F52FF)](#)

[Download Latest APK](https://github.com/utkpjpt/STAX/releases/latest)

</div>

---

## Highlights

### Visuals & Motion
- **HD Apple-style 3D CoverFlow on Home** — 1080×1080 artwork, sharp square vinyl sleeves, glossy inverted floor mirror reflections, steep inward 3D wing perspective, and **mechanical shutter click sound + `CLOCK_TICK` haptic** on every album scrolled past.
- **3D Shatter Wave Album Transition** — GPU-accelerated `Canvas.drawVertices` mesh transition (ported from Baobei and tuned to 90–120 fps) active when full-screen album cover is OFF.
- **Liquid Glass & Optical Refraction** — Translucent blurred navigation bar and **high-contrast dark-mode Liquid Glass press-and-hold song popup**.
- **Focused Synced Lyrics** — Larger, bolder active lyric line with strong visual scale (`0.86x` inactive) and dimmed depth falloff inspired by Metrolist & MELORA, plus YouTube Music instrumental note-only break detection.
- **`ui-animation-polish` v1.2.0 Motion Tokens** — Strong ease-out entrances, fast `0.8x` ease-in exits, critically damped springs, `120ms` reduced-motion opacity handoff, and global elastic rubber-band overscroll.
- **17sp Base Typography** — Crisp, balanced SF Pro Display reading scale.

### Themes & Customization
- **Curated Light (White) Modes:** **Alice Blue** *(default)*, Ivory, Ghost White, Mint Cream, Seashell, Pearl, Parchment, Bone White.
- **Curated Dark Modes:** **Panther** *(default)*, Smokey, Graphite, Midnight, Charcoal Black, Slate Grey, Raven Black, Gunmetal, Onyx.
- **Player Design Switch:** Choose between `Classic Stax` and `Baobei` style in Settings.
- **Clean Cold Start:** Zero jarring Android 12+ system splash icon.

### Audio & Lossless Pipeline
- **FLAC & Hi-Res Lossless Quality Tiers:** Hi-Res Lossless (`24-bit / 192 kHz FLAC`), Lossless CD (`16-bit / 44.1 kHz FLAC`), Dolby Atmos (`E-AC-3 JOC`), High (`AAC 320`), Low Data (`AAC 96`) with automatic fallback chains.
- **Native Lossless Session Verification:** Direct verification against `apiv2.monochrome.st/session` with browser challenge support (`monochrome.st/challenge`).
- **Smart Crossfade / Automix, Precision Audio Sink, and Offline Downloads.**

### Social & Smart Features
- **AI DJ Mix** — Liquid Glass floating button shown cleanly on **Home** and **Library** only (hidden during onboarding, detail views, and Now Playing).
- **Listen Together & Real-Time Collaborative Playlists.**
- **Rate-Limit-Free In-App Updater** — Checks GitHub Releases via API with automatic web-redirect fallback.

---

## Install

1. Open [Releases](https://github.com/utkpjpt/STAX/releases/latest) and download **`STAX-vX.X-arm64-v8a.apk`**.
2. Install on Android 8.0+ (arm64-v8a). Future updates are delivered directly inside **Settings → Updates**.

---

## Building from Source

```powershell
# Phone release APK (single-worker mode recommended on <=8 GB RAM)
.\gradlew.bat :app:assembleProdRelease --no-daemon --no-parallel --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx2304m -XX:+UseG1GC -XX:+UseCompressedOops"
```

---

<div align="center">
Made with care by <b>utkpjpt</b> · Powered by Jetpack Compose & Kotlin Multiplatform
</div>
