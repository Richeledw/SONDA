# Contributing to SONDA

Thank you for your interest in contributing to **SONDA**! This repository contains both the **Android** (`android/`) and **Desktop** (`desktop/`) clients under **GPL-3.0**.

## Project Structure

- `android/` — Kotlin + Jetpack Compose + Media3 Android client.
- `desktop/` — Rust + egui + rodio Desktop client (`desktop/server/` contains the Jam relay worker).
- `docs/` — Documentation and media assets.

## Building Locally

### Android
```sh
cd android
./gradlew assembleDebug
```

### Desktop
```sh
cd desktop
cargo build --release --locked
cargo test
```

## Contributing Translations

- **Android:** String resources live under `android/app/src/main/res/values*/strings.xml`. Run `python android/scripts/i18n_check.py` to verify completeness.
- **Desktop:** Fluent translation files live under `desktop/locales/<lang>/*.ftl`. Keep Fluent placeholders (such as `{ $version }`) intact.

## Pull Requests

1. Fork the repository and create a branch from `main`.
2. Keep changes focused on either `android/` or `desktop/` (or clearly state if both are touched).
3. Ensure the affected project compiles cleanly before opening a PR.
4. All contributions are licensed under **GNU GPL v3.0**.
