<div align="center">

<img src="docs/assets/sonda-logo.png" alt="SONDA Logo" width="120" height="120" />

# SONDA

**Fast, lightweight native music client for Android and Desktop with real-time synchronized karaoke lyrics.**

Built natively with **Kotlin + Jetpack Compose + Media3** on Android, and **Rust + egui + rodio** on Desktop. Zero Electron or browser-based players.

[![Release](https://img.shields.io/github/v/release/Richeledw/SONDA?style=for-the-badge&color=FF3FB5)](https://github.com/Richeledw/SONDA/releases)
[![Platforms](https://img.shields.io/badge/platform-Android%20%7C%20Windows%20%7C%20Linux%20%7C%20macOS-4A55FF?style=for-the-badge)](https://github.com/Richeledw/SONDA/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-19E6D2?style=for-the-badge)](LICENSE)
[![Obtainium](https://img.shields.io/badge/Get%20it%20on-Obtainium-8A2BE2?style=for-the-badge)](https://apps.obtainium.imdevr.com/redirect?r=obtainium://add/https://github.com/Richeledw/SONDA)

<p>
  <a href="https://richeledw.github.io/SONDA/">Website</a> ·
  <a href="#downloads">Downloads</a> ·
  <a href="#gallery">Gallery</a> ·
  <a href="#features">Features</a> ·
  <a href="#build-from-source">Build from Source</a> ·
  <a href="#installation">Installation</a> ·
  <a href="#license-and-credits">License</a>
</p>

</div>

---

<h2 id="downloads">Downloads</h2>

Official builds are published on **[GitHub Releases](https://github.com/Richeledw/SONDA/releases)** and on the **[SONDA Website](https://richeledw.github.io/SONDA/)**.

| Platform | Package | Architecture / Requirements | Link |
| :--- | :--- | :--- | :--- |
| **Android** | `SONDA-*.apk` | Android 8.0+ (arm64 / universal) | [GitHub Releases](https://github.com/Richeledw/SONDA/releases) · [Obtainium](https://apps.obtainium.imdevr.com/redirect?r=obtainium://add/https://github.com/Richeledw/SONDA) |
| **Windows** | `sonda-setup-*.exe` / `sonda-portable-*.zip` | Windows 10/11 (x64, ARM64) | [GitHub Releases](https://github.com/Richeledw/SONDA/releases) |
| **Linux** | `.AppImage` / `.deb` / `.pkg.tar.zst` / `.tar.gz` | x86_64, ARM64 | [GitHub Releases](https://github.com/Richeledw/SONDA/releases) |
| **macOS** | `sonda-*-macos-*.dmg` | Apple Silicon & Intel | [GitHub Releases](https://github.com/Richeledw/SONDA/releases) |

---

<h2 id="gallery">Gallery</h2>

### SONDA Mobile (Android)

<div align="center">
  <img src="docs/media/navigation.gif" alt="SONDA Mobile navigation demo" width="300" />
</div>

<p align="center">
  <img src="docs/media/screenshots-showcase.png" alt="SONDA Mobile Home, Explore, and Library" width="100%" />
</p>

### SONDA Desktop (Windows / Linux / macOS)

| Home & Navigation | Search & Active Playback |
| :---: | :---: |
| ![SONDA Desktop Home](docs/desktop/capturas/10_sonda_sidebar_white_logo.png) | ![SONDA Desktop Active Playback](docs/desktop/capturas/04_sonda_playing.png) |
| **Now Playing & Karaoke Lyrics** | **10-Band Equalizer** |
| ![SONDA Desktop Synchronized Lyrics](docs/desktop/capturas/13_sonda_lyrics.png) | ![SONDA Desktop 10-Band Equalizer](docs/desktop/capturas/12_sonda_eq.png) |
| **Jam (Listen Together)** | **Settings & Customization** |
| ![SONDA Desktop Jam](docs/desktop/capturas/01_sonda_jam.png) | ![SONDA Desktop Settings](docs/desktop/capturas/11_sonda_about_clean.png) |

---

<h2 id="features">Features</h2>

- **100% Native Playback:** Direct Opus/AAC streaming with parallel block buffering, `-14 LUFS` loudness normalization, anti-clipping limiter, crossfade, gapless playback, and logarithmic volume.
- **10-Band Equalizer:** 31 Hz to 16 kHz (`±12 dB`), built-in presets, and clipping protection.
- **Synchronized Karaoke Lyrics:** Word-by-word and syllable-level timing, letter-wave animations, translation, romanization, and automatic non-music intro skipping.
- **Dynamic Visual Engine:** Adaptive cover-art theming, animated GPU shaders, light/dark modes, and compact Mini Player on Desktop.
- **System Integration & Offline Support:** OS media controls (Android MediaSession / Windows SMTC / Linux MPRIS / macOS Now Playing), global hotkeys, system tray, offline audio downloads with embedded cover art and lyrics, proxy support, and playlist transfer tools.

---

<h2 id="build-from-source">Build from Source</h2>

### Android (`android/`)

Requirements: JDK 17+ and Android SDK.

```sh
cd android
./gradlew assembleDebug
```

### Desktop (`desktop/`)

Requirements: Rust (`cargo` / `rustc` edition 2024) and platform native toolchain (MSVC on Windows).

```sh
cd desktop
cargo build --release --locked
```

---

<h2 id="installation">Installation</h2>

- **Android:** Download the latest `.apk` from [GitHub Releases](https://github.com/Richeledw/SONDA/releases) or track automatic updates via **Obtainium**. On first install of a new release, Google Play Protect may show an initial unverified-developer prompt because the APK is distributed outside the Play Store—tap **More details → Install anyway** to proceed.
- **Windows:** Run `sonda-setup-*.exe` or extract the portable `.zip`.
- **Linux / macOS:** Use the `.AppImage` / `.deb` / `.dmg` package for your architecture.

---

<h2 id="license-and-credits">License &amp; Credits</h2>

- **License:** Distributed under the **GNU General Public License v3.0** ([LICENSE](LICENSE)). See [NOTICE.md](NOTICE.md) for additional third-party notices.
- **Acknowledgements:** SONDA Desktop is a modified fork of [ytm-rs](https://github.com/grapedjuice/ytm-rs) (GPL-3.0). Additional credits to [Better Lyrics](https://better-lyrics.boidu.dev/) &amp; Kawarp (MIT), [SongRec](https://github.com/marin-m/SongRec) (GPL-3.0), and the embedded open-source font families.
- **Disclaimer:** SONDA is an independent open-source project and is not affiliated with, sponsored by, or endorsed by Google LLC or YouTube.
