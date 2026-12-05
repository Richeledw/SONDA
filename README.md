<div align="center">
  <img src="assets/icon/icon.png" alt="SONDA app icon" width="96">
  <h1>SONDA</h1>
  <p><strong>Cliente de escritorio nativo y ligero para YouTube Music.</strong></p>
  <p>Construido en Rust con <code>egui</code> y <code>rodio</code>. Sin Electron ni reproductor web embebido.</p>

  <p>
    <a href="https://github.com/Richeledw/SONDA/releases/latest"><img src="https://img.shields.io/github/v/release/Richeledw/SONDA?style=flat-square&color=00d2e1" alt="Latest release"></a>
    <img src="https://img.shields.io/badge/platform-Windows%20%7C%20macOS%20%7C%20Linux-333?style=flat-square" alt="Platforms">
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue?style=flat-square" alt="License: GPL-3.0"></a>
  </p>

  <p>
    <a href="https://github.com/Richeledw/SONDA/releases/latest">Descargar</a> ·
    <a href="#características">Características</a> ·
    <a href="#compilar-desde-el-código-fuente">Compilar</a> ·
    <a href="#licencia-y-créditos">Licencia y Créditos</a>
  </p>
</div>

---

## Características

- **Reproducción nativa:** Streaming directo Opus/AAC sin navegador oculto, normalización de volumen (`-14 LUFS`), limitador anti-clipping, crossfade, gapless y volumen logarítmico.
- **Ecualizador de 10 bandas:** 31 Hz a 16 kHz (`±12 dB`), 10 preajustes y protección anti-clipping.
- **Letras sincronizadas estilo karaoke:** Soporte palabra por palabra / sílaba, animación *letter-wave*, traducción, romanización y salto automático de intros no musicales (SponsorBlock).
- **Motor visual y 30+ temas:** Tema oficial **SONDA** + temas de la comunidad, fondo animado basado en shader (GLSL / WGSL), modo claro/oscuro y Mini Reproductor.
- **Integraciones del sistema:** Controles multimedia del SO (SMTC / MPRIS / Now Playing), bandeja del sistema, atajos globales, descargas `.m4a`/`.opus` con carátula y letras, proxy, importación desde Spotify, AirPlay, Chromecast, Discord Rich Presence, Last.fm y ListenBrainz.

## Compilar desde el código fuente

Requisitos: Rust (`cargo` / `rustc` edition 2024) y toolchain MSVC en Windows.

```sh
cargo build --release --locked
```

El binario compilado quedará en `target/release/sonda.exe` (o `sonda` en Linux/macOS).

## Licencia y Créditos

- **Licencia:** Este proyecto se distribuye bajo la licencia **GNU General Public License v3.0** ([LICENSE](LICENSE)).
- **Proyecto base:** **SONDA** es un fork modificado de [ytm-rs](https://github.com/grapedjuice/ytm-rs) (© `grapedjuice`, GPL-3.0).
- **Agradecimientos y proyectos de terceros:**
  - [Better Lyrics](https://better-lyrics.boidu.dev/) y **Kawarp** (MIT) por los proveedores de letras, motor karaoke y shader de fondo animado.
  - [SongRec](https://github.com/marin-m/SongRec) (GPL-3.0) por la base de reconocimiento de audio.
  - Fuentes tipográficas embebidas (`Inter`, `DM Sans`, `Figtree`, `Google Sans Flex`, `Instrument Sans`, `Lucide`).
- **Aviso:** SONDA es un proyecto independiente de código abierto y **no está afiliado, patrocinado ni respaldado por Google LLC ni YouTube Music**.
