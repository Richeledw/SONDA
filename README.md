<div align="center">

<img src="docs/assets/sonda-logo.png" alt="Logo de SONDA" width="120" height="120" />

# SONDA

**YouTube Music en una app nativa rápida, ligera y con letras karaoke sincronizadas en tiempo real.**

Construida en Kotlin con Jetpack Compose y Media3 ExoPlayer. Sin WebView ni reproductor basado en navegador.

![Release](https://img.shields.io/badge/release-v0.1.0--alpha-FF3FB5?style=flat)
![Platform](https://img.shields.io/badge/platform-Android%20(Disponible)%20%C2%B7%20Windows%20(Pr%C3%B3ximamente)-4A55FF?style=flat)
![License](https://img.shields.io/badge/license-GPL--3.0-19E6D2?style=flat)

[Descargar](#descargar) · [Características](#caracteristicas) · [Capturas](#capturas) · [Instalación](#instalacion) · [Compilar desde el código](#compilar-desde-el-codigo) · [Roadmap](#roadmap) · [Contribuir](#contribuir)

<br />

<img src="docs/assets/hero-preview.png" alt="Vista previa de SONDA en Android" width="100%" />

</div>

---

<h2 id="caracteristicas">Características</h2>

- **Reproducción nativa en segundo plano:** Basada en Media3 `ExoPlayer` con controles multimedia del sistema, cola persistente, precarga inteligente y soporte para descargas offline.
- **Letras karaoke sincronizadas:** Resaltado palabra por palabra y línea por línea en tiempo real (LRCLib y YouTube Music), con soporte de traducción integrada y ajuste de desfase.
- **Color dinámico de carátula:** Extracción automática de la paleta de colores de cada álbum para adaptar el fondo animado (`SondaAurora`) y los acentos de la interfaz.
- **Jam (Escuchar juntos):** Sesiones sincronizadas en tiempo real para escuchar música con amigos y compartir la cola, compatibles con el protocolo de [`ytm-rs`](https://github.com/grapedjuice/ytm-rs).
- **Pódcasts integrados:** Exploración de programas, búsqueda separada por programas y episodios, guardado automático de posición, indicador de reproducido, saltos `-15s / +30s` y velocidad de `0.75x` a `2x`.
- **Interfaz moderna en vidrio oscuro:** Barra de navegación, mini reproductor y paneles laterales translúcidos con soporte de desenfoque nativo en Android 12+ y respaldo optimizado en Android 8–11.

---

<h2 id="capturas">Capturas</h2>

La vista superior muestra la experiencia real en Android: **Inicio** con mezcla de recomendaciones y barra de vidrio oscuro, **Reproductor completo** con color dinámico, **Letras karaoke sincronizadas** y **Jam** para escuchar en grupo.

---

<h2 id="descargar">Descargar</h2>

Puedes obtener la última versión compilada directamente desde la sección de lanzamientos del repositorio:

- **[GitHub Releases — SONDA (`v0.1.0-alpha`)](https://github.com/Richeledw/SONDA/releases)**

---

<h2 id="instalacion">Instalación</h2>

### Android (Disponible)

1. Descarga el archivo `.apk` más reciente desde [Releases](https://github.com/Richeledw/SONDA/releases).
2. Ábrelo desde el gestor de archivos o navegador de tu teléfono (Android 8.0 / API 26 o superior).
3. Si es la primera vez que instalas una app fuera de Play Store, concede el permiso **"Instalar aplicaciones desconocidas"** cuando Android lo solicite.
4. Inicia la app y, opcionalmente, inicia sesión con tu cuenta de YouTube Music para acceder a tu biblioteca, historial y listas.

---

<h2 id="compilar-desde-el-codigo">Compilar desde el código fuente</h2>

### Requisitos

- **JDK 17**
- **Android SDK** (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)
- **Android Studio** (opcional, también puedes compilar directamente con el wrapper de Gradle incluido)

### Pasos

```bash
git clone https://github.com/Richeledw/SONDA.git
cd SONDA
```

Compilar el APK de depuración:

```bash
./gradlew assembleDebug
```

O compilar el APK de lanzamiento (con R8 / minificación activada):

```bash
./gradlew assembleRelease
```

El APK generado quedará en:
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

---

<h2 id="roadmap">Roadmap (Android y Windows)</h2>

| Plataforma | Estado | Notas |
| :--- | :--- | :--- |
| **Android** | **Disponible (`v0.1.0-alpha`)** | Reproducción nativa, letras karaoke, biblioteca, descargas, Jam y pódcasts. |
| **Windows** | **Próximamente (Planificado)** | Versión nativa de escritorio en evaluación/planificación para acompañar el ecosistema de SONDA. |
| **Modo TV / Cast** | **En pausa / Planificado** | Modo horizontal dedicado para pantallas grandes y proyección sin errores 403. |

---

<h2 id="contribuir">Contribuir</h2>

Las contribuciones, reportes de errores y sugerencias son bienvenidos. Por favor revisa [`CONTRIBUTING.md`](CONTRIBUTING.md) antes de abrir un Pull Request, o usa las plantillas de Issues del repositorio para reportar fallos o proponer mejoras.

---

## Créditos y Licencia

- **Proyecto base:** SONDA está basado en **[ytm-rs](https://github.com/grapedjuice/ytm-rs)**, adaptado a Android manteniendo la filosofía de cliente nativo rápido y compatible con su protocolo de *Jam*.
- **Licencia:** Distribuido bajo la licencia **GNU General Public License v3.0 (GPL-3.0)**. Consulta [`LICENSE`](LICENSE) y [`NOTICE.md`](NOTICE.md) para más detalles.
- **Aviso legal:** SONDA es un proyecto independiente sin afiliación ni respaldo de YouTube o Google LLC.
