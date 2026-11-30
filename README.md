<div align="center">

<img src="docs/assets/sonda-logo.png" alt="Logo de SONDA" width="120" height="120" />

# SONDA

**SONDA en una app nativa rÃ¡pida, ligera y con letras karaoke sincronizadas en tiempo real.**

Construida en Kotlin con Jetpack Compose y Media3 ExoPlayer. Sin WebView ni reproductor basado en navegador.

![Release](https://img.shields.io/badge/release-v0.1.0--alpha-FF3FB5?style=flat)
![Platform](https://img.shields.io/badge/platform-Android%20(Disponible)%20%C2%B7%20Windows%20(Pr%C3%B3ximamente)-4A55FF?style=flat)
![License](https://img.shields.io/badge/license-GPL--3.0-19E6D2?style=flat)

[Descargar](#descargar) Â· [CaracterÃ­sticas](#caracteristicas) Â· [Capturas](#capturas) Â· [InstalaciÃ³n](#instalacion) Â· [Compilar desde el cÃ³digo](#compilar-desde-el-codigo) Â· [Roadmap](#roadmap) Â· [Contribuir](#contribuir)

<br />

<img src="docs/assets/hero-preview.png" alt="Vista previa de SONDA en Android" width="100%" />

</div>

---

<h2 id="caracteristicas">CaracterÃ­sticas</h2>

- **ReproducciÃ³n nativa en segundo plano:** Basada en Media3 `ExoPlayer` con controles multimedia del sistema, cola persistente, precarga inteligente y soporte para descargas offline.
- **Letras karaoke sincronizadas:** Resaltado palabra por palabra y lÃ­nea por lÃ­nea en tiempo real (incluyendo soporte para LRCLib), con soporte de traducciÃ³n integrada y ajuste de desfase.
- **Color dinÃ¡mico de carÃ¡tula:** ExtracciÃ³n automÃ¡tica de la paleta de colores de cada Ã¡lbum para adaptar el fondo animado (`SondaAurora`) y los acentos de la interfaz.
- **Jam (Escuchar juntos):** Sesiones sincronizadas en tiempo real para escuchar mÃºsica con amigos y compartir la cola, compatibles con el protocolo de [`ytm-rs`](https://github.com/grapedjuice/ytm-rs).
- **PÃ³dcasts integrados:** ExploraciÃ³n de programas, bÃºsqueda separada por programas y episodios, guardado automÃ¡tico de posiciÃ³n, indicador de reproducido, saltos `-15s / +30s` y velocidad de `0.75x` a `2x`.
- **Interfaz moderna en vidrio oscuro:** Barra de navegaciÃ³n, mini reproductor y paneles laterales translÃºcidos con soporte de desenfoque nativo en Android 12+ y respaldo optimizado en Android 8â€“11.

---

<h2 id="capturas">Capturas</h2>

La vista superior muestra la experiencia real en Android: **Inicio** con mezcla de recomendaciones y barra de vidrio oscuro, **Reproductor completo** con color dinÃ¡mico, **Letras karaoke sincronizadas** y **Jam** para escuchar en grupo.

---

<h2 id="descargar">Descargar</h2>

Puedes obtener la Ãºltima versiÃ³n compilada directamente desde la secciÃ³n de lanzamientos del repositorio:

- **[GitHub Releases â€” SONDA (`v0.1.0-alpha`)](https://github.com/Richeledw/SONDA/releases)**

---

<h2 id="instalacion">InstalaciÃ³n</h2>

### Android (Disponible)

1. Descarga el archivo `.apk` mÃ¡s reciente desde [Releases](https://github.com/Richeledw/SONDA/releases).
2. Ãbrelo desde el gestor de archivos o navegador de tu telÃ©fono (Android 8.0 / API 26 o superior).
3. Si es la primera vez que instalas una app fuera de Play Store, concede el permiso **"Instalar aplicaciones desconocidas"** cuando Android lo solicite.
4. Inicia la app y, opcionalmente, inicia sesiÃ³n con tu cuenta para acceder a tu biblioteca, historial y listas.

---

<h2 id="compilar-desde-el-codigo">Compilar desde el cÃ³digo fuente</h2>

### Requisitos

- **JDK 17**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)
- **Android Studio** (opcional, tambiÃ©n puedes compilar directamente con el wrapper de Gradle incluido)

### Pasos

```bash
git clone https://github.com/Richeledw/SONDA.git
cd SONDA
```

Compilar el APK de depuraciÃ³n:

```bash
./gradlew assembleDebug
```

O compilar el APK de lanzamiento (con R8 / minificaciÃ³n activada):

```bash
./gradlew assembleRelease
```

El APK generado quedarÃ¡ en:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

---

<h2 id="roadmap">Roadmap (Android y Windows)</h2>

| Plataforma | Estado | Notas |
| :--- | :--- | :--- |
| **Android** | **Disponible (`v0.1.0-alpha`)** | ReproducciÃ³n nativa, letras karaoke, biblioteca, descargas, Jam y pÃ³dcasts. |
| **Windows** | **PrÃ³ximamente (Planificado)** | VersiÃ³n nativa de escritorio en evaluaciÃ³n/planificaciÃ³n para acompaÃ±ar el ecosistema de SONDA. |
| **Modo TV / Cast** | **En pausa / Planificado** | Modo horizontal dedicado para pantallas grandes y proyecciÃ³n sin errores 403. |

---

<h2 id="contribuir">Contribuir</h2>

Las contribuciones, reportes de errores y sugerencias son bienvenidos. Por favor revisa [`CONTRIBUTING.md`](CONTRIBUTING.md) antes de abrir un Pull Request, o usa las plantillas de Issues del repositorio para reportar fallos o proponer mejoras.

---

## CrÃ©ditos y Licencia

- **Proyecto base:** SONDA estÃ¡ basado en **[ytm-rs](https://github.com/grapedjuice/ytm-rs)**, adaptado a Android manteniendo la filosofÃ­a de cliente nativo rÃ¡pido y compatible con su protocolo de *Jam*.
- **Licencia:** Distribuido bajo la licencia **GNU General Public License v3.0 (GPL-3.0)**. Consulta [`LICENSE`](LICENSE) y [`NOTICE.md`](NOTICE.md) para mÃ¡s detalles.
- **Aviso legal:** SONDA es un proyecto independiente sin afiliaciÃ³n ni respaldo de YouTube o Google LLC.
