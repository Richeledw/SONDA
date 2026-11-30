<div align="center">

<img src="docs/assets/sonda-logo.png" alt="Logo de SONDA" width="120" height="120" />

# SONDA

**SONDA: tu música en una app nativa rápida, ligera y con letras karaoke sincronizadas en tiempo real.**

Construida en Kotlin con Jetpack Compose y Media3 ExoPlayer. Sin WebView ni reproductor basado en navegador.

![Release](https://img.shields.io/badge/release-v0.1.0--alpha-FF3FB5?style=flat)
![Platform](https://img.shields.io/badge/platform-Android%20(Disponible)%20%C2%B7%20Windows%20(Pr%C3%B3ximamente)-4A55FF?style=flat)
![License](https://img.shields.io/badge/license-GPL--3.0-19E6D2?style=flat)

<p>
<a href="#descargar">Descargar</a> ·
<a href="#por-que-sonda">Por qué SONDA</a> ·
<a href="#caracteristicas">Características</a> ·
<a href="#uso">Uso</a> ·
<a href="#instalacion">Instalación</a> ·
<a href="#compilar-desde-el-codigo">Compilar desde el código</a> ·
<a href="#roadmap">Roadmap</a> ·
<a href="#contribuir">Contribuir</a>
</p>

<br />

<img src="docs/assets/hero-preview.png" alt="Vista previa de SONDA en Android" width="100%" />

</div>

---

<h2 id="por-que-sonda">Por qué SONDA</h2>

Muchas aplicaciones alternativas de streaming son sitios web envueltos en un WebView oculto. **SONDA** dibuja toda la interfaz de forma nativa con **Jetpack Compose** y reproduce el audio directamente con **Media3 ExoPlayer**, lo que se traduce en un arranque instantáneo, menor consumo de batería y un APK ligero.

| | SONDA (Android) | Cliente web / PWA en navegador |
| :--- | :--- | :--- |
| **Tamaño de descarga (APK)** | **~4.2 MB** | — |
| **Motor de reproducción** | **Nativo (Media3 ExoPlayer)** | WebView / Motor del navegador |
| **Ejecuta un navegador web dentro** | **No** | Sí |
| **Letras karaoke palabra por palabra** | **Sí (integradas + traducción)** | No / Depende de extensiones |

---

<h2 id="caracteristicas">Características</h2>

- **Reproducción nativa en segundo plano:** Basada en Media3 `ExoPlayer` con controles multimedia del sistema, cola persistente, precarga inteligente y soporte para descargas offline.
- **Letras karaoke sincronizadas:** Resaltado palabra por palabra y línea por línea en tiempo real (incluyendo soporte para LRCLib), con traducción integrada y ajuste de desfase.
- **Color dinámico de carátula:** Extracción automática de la paleta de colores de cada álbum para adaptar el fondo animado (`SondaAurora`) y los acentos de la interfaz.
- **Pódcasts integrados:** Exploración de programas, búsqueda separada por programas y episodios, guardado automático de posición, indicador de reproducido, saltos `-15s / +30s` y velocidad de `0.75x` a `2x`.
- **Interfaz moderna en vidrio oscuro:** Barra de navegación, mini reproductor y paneles laterales translúcidos con soporte de desenfoque nativo en Android 12+ y respaldo optimizado en Android 8–11.

---

<h2 id="capturas">Capturas</h2>

| Inicio y recomendaciones | Reproductor completo | Letras sincronizadas | Biblioteca y descargas |
| :---: | :---: | :---: | :---: |
| <img src="docs/assets/screenshots/01-home.png" alt="Inicio y recomendaciones" width="210" /> | <img src="docs/assets/screenshots/02-player.png" alt="Reproductor completo" width="210" /> | <img src="docs/assets/screenshots/03-lyrics.png" alt="Letras sincronizadas" width="210" /> | <img src="docs/assets/screenshots/04-library.png" alt="Biblioteca y descargas" width="210" /> |

---

<h2 id="uso">Uso</h2>

| Para… | Haz esto |
| :--- | :--- |
| **Iniciar sesión** | Abre el menú de **Perfil › Iniciar sesión** (o **Ajustes › Cuenta**). Desbloquea tu feed personalizado, biblioteca, canciones que te gustan e historial. La exploración y búsqueda también funcionan sin iniciar sesión. |
| **Descargar canciones** | Abre el menú `⋮` de cualquier canción y toca **Descargar**. Podrás escucharlas sin conexión desde **Biblioteca › Descargas**. |
| **Cambiar el tema y color** | Ve a **Ajustes › Apariencia**. Cambia entre modo **Oscuro**, **Claro** o **Sistema**, activa el color dinámico extraído de la carátula y ajusta el fondo animado `SondaAurora`. |
| **Sintonizar la letra** | Ve a **Ajustes › Letras** para cambiar el tamaño del texto, activar o desactivar la traducción automática y ajustar el desfase de sincronización en milisegundos. |
| **Escuchar pódcasts** | Entra en **Explorar › Pódcasts** o usa el filtro **Pódcasts** en la búsqueda. Usa los botones **`-15s` / `+30s`** en el reproductor y cambia la velocidad (**`0.75x` a `2x`**) desde el menú `⋮`. |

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
4. Inicia la app y, opcionalmente, inicia sesión con tu cuenta para acceder a tu biblioteca, historial y listas.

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
| **Android** | **Disponible (`v0.1.0-alpha`)** | Reproducción nativa, letras karaoke, biblioteca, descargas y pódcasts. |
| **Windows** | **Próximamente (Planificado)** | Versión nativa de escritorio en evaluación/planificación para acompañar el ecosistema de SONDA. |
| **Modo TV / Cast** | **En pausa / Planificado** | Modo horizontal dedicado para pantallas grandes y proyección sin errores 403. |

---

<h2 id="contribuir">Contribuir</h2>

Las contribuciones, reportes de errores y sugerencias son bienvenidos. Por favor revisa [`CONTRIBUTING.md`](CONTRIBUTING.md) antes de abrir un Pull Request, o usa las plantillas de Issues del repositorio para reportar fallos o proponer mejoras.

---

## Créditos y Licencia

- **Proyecto base:** SONDA está basado en **[ytm-rs](https://github.com/grapedjuice/ytm-rs)**, adaptado a Android manteniendo la filosofía de cliente nativo rápido y ligero.
- **Licencia:** Distribuido bajo la licencia **GNU General Public License v3.0 (GPL-3.0)**. Consulta [`LICENSE`](LICENSE) y [`NOTICE.md`](NOTICE.md) para más detalles.
- **Aviso legal:** SONDA es un proyecto independiente de código abierto sin afiliación ni respaldo de Google LLC ni de servicios de terceros.
