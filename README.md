<div align="center">

<img src="docs/assets/sonda-logo.png" alt="Logo de SONDA" width="120" height="120" />

# SONDA

**Cliente nativo de música para Android: rápido, ligero y con letras karaoke sincronizadas en tiempo real.**

Construida en **Kotlin**, **Jetpack Compose** y **Media3 ExoPlayer**. Sin WebView ni reproductores basados en navegador.

[![Release](https://img.shields.io/badge/release-v1.0.0-FF3FB5?style=for-the-badge)](https://github.com/Richeledw/SONDA/releases/tag/v1.0.0)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-4A55FF?style=for-the-badge)](https://github.com/Richeledw/SONDA/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-19E6D2?style=for-the-badge)](LICENSE)

<p>
  <a href="#descargar">Descargar</a> ·
  <a href="#galeria">Galería</a> ·
  <a href="#caracteristicas">Características</a> ·
  <a href="#instalacion">Instalación</a> ·
  <a href="#compilar-desde-el-codigo">Compilar</a> ·
  <a href="#creditos-y-licencia">Créditos y Licencia</a>
</p>

</div>

---

<h2 id="descargar">Descargar</h2>

| Recurso | Enlace | Detalles |
| :--- | :--- | :--- |
| **APK oficial (`v1.0.0`)** | **[Descargar `SONDA-1.0.0.apk` en GitHub Releases](https://github.com/Richeledw/SONDA/releases/tag/v1.0.0)** | Android 8.0+ (API 26+) · `~5.3 MB` |
| **Web y sesiones Jam** | **[richeledw.github.io/SONDA](https://richeledw.github.io/SONDA/)** | Página oficial y salas compartidas Jam |

**Verificación `SHA-256` (`SONDA-1.0.0.apk`):**
```text
3345c040e4b18bfe7c5a5544e8522a0145b8696aec44c5a697a6e92a206ad900
```

---

<h2 id="galeria">Galería</h2>

### Demos en vivo

| Navegación fluida (Inicio, Explorar y Búsqueda) | Reproductor y letras karaoke sincronizadas |
| :---: | :---: |
| <img src="docs/media/navigation.gif" alt="Demo de navegación en SONDA" width="280" /> | <img src="docs/media/player-lyrics.gif" alt="Demo de reproductor y letras karaoke en SONDA" width="280" /> |

### Capturas de interfaz

| Inicio | Reproductor vertical | Letras karaoke |
| :---: | :---: | :---: |
| <img src="docs/media/01-home.png" alt="Pantalla de Inicio en SONDA" width="220" /> | <img src="docs/media/02-player-portrait.png" alt="Reproductor vertical en SONDA" width="220" /> | <img src="docs/media/03-lyrics-live.png" alt="Letras karaoke sincronizadas en SONDA" width="220" /> |

| Explorar | Biblioteca y descargas | Sesiones Jam |
| :---: | :---: | :---: |
| <img src="docs/media/05-explore.png" alt="Explorar en SONDA" width="220" /> | <img src="docs/media/06-library.png" alt="Biblioteca y descargas en SONDA" width="220" /> | <img src="docs/media/07-jam.png" alt="Sesiones compartidas Jam en SONDA" width="220" /> |

### Reproductor en modo horizontal

<div align="center">
  <img src="docs/media/04-player-landscape.png" alt="Reproductor en modo horizontal con soporte de recorte de cámara" width="760" />
</div>

---

<h2 id="caracteristicas">Características principales</h2>

- **Motor nativo en Kotlin + Media3 ExoPlayer:** Arranque instantáneo, bajo consumo de batería, cola persistente, precarga inteligente y búsqueda exacta (`SeekParameters.EXACT`) con protección en el tramo final de cada pista.
- **Modo horizontal a pantalla completa:** Diseño panorámico equilibrado de borde a borde detrás del recorte de cámara (`displayCutout`), con controles inferiores compactos y letras limpias sin obstrucciones.
- **Letras karaoke en tiempo real:** Resaltado palabra por palabra y línea por línea (LRCLib y fuentes integradas), traducción automática, ajuste de desfase y tarjetas visuales para compartir fragmentos.
- **Ecualizador de 10 bandas:** Presets configurables, perfil personalizado y control anti-clipping integrados en la tubería de audio.
- **Sesiones compartidas (Jam):** Escucha música en sincronía y comparte la cola en tiempo real mediante código o enlace.
- **Biblioteca, descargas offline y pódcasts:** Descargas sin conexión, importación de listas externas, historial, saltos `-15s / +30s` y velocidad ajustable en pódcasts.
- **Color dinámico e interfaz translúcida:** Paleta extraída de la carátula para el fondo animado `SondaAurora` y paneles en vidrio oscuro, además de comprobación de actualizaciones integrada con diálogo de *Novedades*.

---

<h2 id="instalacion">Guía rápida de instalación</h2>

1. Descarga **`SONDA-1.0.0.apk`** desde **[GitHub Releases](https://github.com/Richeledw/SONDA/releases/tag/v1.0.0)**.
2. Abre el archivo desde el navegador o gestor de archivos de tu dispositivo Android (`8.0` o superior).
3. Si el sistema lo solicita, habilita **"Instalar aplicaciones desconocidas"** para esa fuente.
4. Abre **SONDA** y, de forma opcional, inicia sesión desde **Perfil › Ajustes › Cuenta** para acceder a tu biblioteca, historial y listas.

---

<h2 id="compilar-desde-el-codigo">Compilar desde el código fuente</h2>

### Requisitos
- **JDK 17**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)

### Comandos
```bash
git clone https://github.com/Richeledw/SONDA.git
cd SONDA

# APK de depuración
./gradlew assembleDebug

# APK de lanzamiento (R8 habilitado)
./gradlew assembleRelease
```

El APK compilado se genera en `app/build/outputs/apk/release/SONDA-1.0.0.apk` (o `debug/app-debug.apk`).

---

<h2 id="creditos-y-licencia">Créditos y Licencia</h2>

- **Atribución base:** **SONDA** está basado en **[ytm-rs](https://github.com/grapedjuice/ytm-rs)**, adaptado a Android manteniendo la filosofía de cliente nativo rápido y ligero.
- **Licencia:** Distribuido bajo la licencia **GNU General Public License v3.0 (GPL-3.0)**. Consulta [`LICENSE`](LICENSE) y [`NOTICE.md`](NOTICE.md) para más detalles.
- **Aviso legal:** **SONDA** es un proyecto independiente de código abierto sin afiliación ni respaldo de Google LLC ni de marcas o servicios de terceros.
