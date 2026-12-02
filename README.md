<div align="center">

<img src="docs/assets/sonda-logo.png" alt="SONDA Logo" width="120" height="120" />

# SONDA

**Fast, lightweight native music client for Android with real-time synchronized karaoke lyrics.**

Built with **Kotlin**, **Jetpack Compose**, and **Media3 ExoPlayer**. Zero WebView or browser-based players.

[![Release](https://img.shields.io/badge/release-v1.0.0-FF3FB5?style=for-the-badge)](https://github.com/Richeledw/SONDA/releases/tag/v1.0.0)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-4A55FF?style=for-the-badge)](https://github.com/Richeledw/SONDA/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-19E6D2?style=for-the-badge)](LICENSE)

<p>
  <a href="#download">Download</a> ·
  <a href="#gallery">Gallery</a> ·
  <a href="#features">Features</a> ·
  <a href="#installation">Installation</a> ·
  <a href="#build-from-source">Build</a> ·
  <a href="#credits-and-license">Credits &amp; License</a> ·
  <a href="https://richeledw.github.io/SONDA/">Website</a>
</p>

</div>

---

<h2 id="download">Download</h2>

You can get the latest official release directly from GitHub Releases:

- **[Download `SONDA-1.0.0.apk` (Android 8.0+, ~5.3 MB)](https://github.com/Richeledw/SONDA/releases/tag/v1.0.0)**

---

<h2 id="gallery">Gallery</h2>

### Live demo

<div align="center">
  <img src="docs/media/navigation.gif" alt="SONDA navigation demo" width="300" />
</div>

### Screenshots

<p align="center">
  <img src="docs/media/screenshots-showcase.png" alt="Home, Explore, and Library in SONDA" width="100%" />
</p>

---

<h2 id="features">Key Features</h2>

- **Native Kotlin + Media3 ExoPlayer engine:** Instant startup, low battery usage, persistent queue, smart preloading, and exact seeking (`SeekParameters.EXACT`) with end-of-track protection.
- **Fullscreen landscape mode:** Balanced edge-to-edge layout behind the camera cutout (`displayCutout`), with compact bottom controls and unobstructed lyrics.
- **Real-time karaoke lyrics:** Word-by-word and line-by-line highlighting (LRCLib and built-in sources), automatic translation, manual offset tuning, and shareable lyric cards.
- **10-band equalizer:** Configurable presets, custom profile, and anti-clipping control built directly into the audio pipeline.
- **Shared sessions (Jam):** Listen in sync and share the live queue via room code or link.
- **Library, offline downloads & podcasts:** Offline downloads, external playlist import, playback history, `-15s / +30s` skips, and adjustable speed for podcasts.
- **Dynamic color & translucent UI:** Palette extracted from album art for the animated `SondaAurora` backdrop and dark-glass panels, plus built-in update checks with a *What's New* dialog.

---

<h2 id="installation">Quick Installation Guide</h2>

1. Download **`SONDA-1.0.0.apk`** from **[GitHub Releases](https://github.com/Richeledw/SONDA/releases/tag/v1.0.0)**.
2. Open the file from your browser or file manager on your Android device (`8.0` or higher).
3. If prompted by the system, allow **"Install unknown apps"** for that source.
4. Open **SONDA** and, optionally, sign in under **Profile › Settings › Account** to access your library, history, and playlists.

---

<h2 id="build-from-source">Build from Source</h2>

### Requirements
- **JDK 17**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)

### Commands
```bash
git clone https://github.com/Richeledw/SONDA.git
cd SONDA

# Debug APK
./gradlew assembleDebug

# Release APK (R8 enabled)
./gradlew assembleRelease
```

The compiled APK is generated at `app/build/outputs/apk/release/SONDA-1.0.0.apk` (or `debug/app-debug.apk`).

---

<h2 id="credits-and-license">Credits &amp; License</h2>

- **Base attribution:** **SONDA** is based on **[ytm-rs](https://github.com/grapedjuice/ytm-rs)**, adapted natively for Android while preserving the fast, lightweight native client philosophy.
- **License:** Distributed under the **GNU General Public License v3.0 (GPL-3.0)**. See [`LICENSE`](LICENSE) and [`NOTICE.md`](NOTICE.md) for details.
- **Legal notice:** **SONDA** is an independent open-source project with no affiliation with or endorsement from Google LLC or third-party brands or services.
