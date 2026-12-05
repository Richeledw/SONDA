# Análisis Técnico para el Fork **SONDA** (basado en `ytm-rs v0.4.1-nightly.20261202`)

**Base:** `D:\dev\ytm-rs-re` — tag `v0.4.1-nightly.20261202`, commit `ec0c237` (`GPL-3.0-only`) `[VERIFICADO EN EJECUCIÓN]`  
**Compilación release de referencia:** `D:\dev\targets\ytm-rs-re\release\ytm-rs.exe` (`45,230,080` bytes) `[VERIFICADO EN EJECUCIÓN]`  
**Nota:** Este documento complementa a [ANALISIS_YTM_RS.md](file:///D:/dev/ytm-rs-re/docs/ANALISIS_YTM_RS.md) sin repetir los benchmarks ya verificados. Toda afirmación está marcada como `[VERIFICADO EN EJECUCIÓN]` o `[SOLO LEÍDO EN CÓDIGO]`.

---

## 1. Inventario Completo de Rebrand (`ytm-rs`, `ytm_rs`, `grapedjuice`, `YT Music`, Iconos)

Escaneo automatizado sobre 587 archivos del repo (excluyendo `.git/`, `target/`, `vendor/`): **824 coincidencias** `[VERIFICADO EN EJECUCIÓN]`.

### 1.1 Identidad del Paquete, Binario y Build
- **`Cargo.toml`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `2`: `name = "ytm-rs"` -> cambiar a `"sonda"` (cambia el nombre del ejecutable a `sonda.exe` y el crate interno `ytm_rs` a `sonda` para `env_logger` y tests).
  - Línea `6`: `repository = "https://github.com/grapedjuice/ytm-rs"` -> URL de tu repo SONDA.
- **`build.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `3, 17`: `assets/icon/icon.ico` (icono embebido en `sonda.exe` para Explorer/barra de tareas).
  - Línea `14`: `/EXPORT:RTSSHooksCompatibility,DATA` (mantener igual, es de RivaTuner).
- **`src/main.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `145`: `.with_title("YT Music")` -> `"SONDA"`.
  - Línea `146`: `.with_app_id("ytm-rs")` -> `"sonda"` (Wayland/X11 `app_id`).
  - Línea `199`: `eframe::run_native("ytm-rs", ...)` -> `"sonda"`.
  - Línea `381`: `option_env!("YTM_DEFAULT_LOG").unwrap_or("warn,ytm_rs=info")` -> `"warn,sonda=info"` (si se renombra el crate en `Cargo.toml`).
  - Líneas `392-393`: `ytm-rs.log` / `ytm-rs.prev.log` -> `sonda.log` / `sonda.prev.log`.
  - Línea `545`: `directories::ProjectDirs::from("", "", "ytm-rs")` -> `"sonda"` (cambia `%APPDATA%\ytm-rs\data` a `%APPDATA%\sonda\data`).

### 1.2 Instalador Windows y Packaging
- **`installer/ytm-rs.iss`** (y `install_script.iss` extraído del `.exe`) `[VERIFICADO EN EJECUCIÓN]`:
  - Línea `8`: `#define AppName "ytm-rs"` -> `"SONDA"`.
  - Línea `13`: `#define AppExe "ytm-rs.exe"` -> `"sonda.exe"`.
  - Línea `25`: `AppId={{6E0B7C4A-2D1F-4C8E-9B3A-7F5D1E2A9C40}` -> **GENERAR NUEVO GUID** obligatorio para no sobrescribir instalaciones de `ytm-rs`.
  - Líneas `28-30`: `AppPublisher=grapedjuice`, `AppPublisherURL`, `AppSupportURL`.
  - Líneas `40, 52`: `OutputBaseFilename=ytm-rs-setup-{#AppVersion}{#Suffix}` y mensaje ARM64.
  - Línea `44`: `SetupIconFile=..\assets\icon\icon.ico`.
  - Líneas `64-66`: Accesos directos `{group}\ytm-rs`, `Uninstall ytm-rs`, `{autodesktop}\ytm-rs`.
  - Líneas `71-74`: Protocolo `Software\Classes\ytm-rs` -> `Software\Classes\sonda` (`sonda://`).
  - Línea `76`: `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` valor `"ytm-rs"` -> `"sonda"`.
  - Líneas `80-83`: `{userappdata}\ytm-rs\data\updates` y `{userprograms}\ytm-rs\ytm-rs.lnk`.
- **`.github/workflows/release.yml`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Líneas `101-135, 174-240`: Nombres de assets `ytm-rs-setup-*`, `ytm-rs-portable-*`, `.deb`, `.AppImage`, `.dmg`, `.pkg.tar.zst`, `installer\ytm-rs.iss`, `YTM_VERSION`.
- **`installer/portable.txt`** `[SOLO LEÍDO EN CÓDIGO]`: Texto explicativo mencionando `ytm-rs` (la detección en `src/update.rs:315` solo comprueba si existe el archivo `portable.txt` junto al `.exe`).
- **Linux/macOS** (si se mantienen): `linux/ytm-rs.desktop`, `linux/install.sh`, `linux/deb.sh`, `linux/arch.sh`, `linux/appimage.sh`, `macos/Info.plist`, `macos/bundle.sh`.

### 1.3 Sistema Operativo, Ventana, Bandeja, Notificaciones y SMTC
- **`src/notify.rs`** `[SOLO LEÍDO EN CÓDIGO]` + `[VERIFICADO EN EJECUCIÓN]` (en `bench.log`: `start menu id None` en portable):
  - Windows **no** usa un `AppUserModelID` fijo en código; `find()` (líneas `152-170`) busca en `FOLDERID_AppsFolder` un acceso directo del Menú Inicio cuyo destino coincida con `current_exe()`. Al cambiar el acceso directo en `.iss` a `SONDA`, Windows Toast lo detectará automáticamente.
  - Línea `200`: `launch: linked.then_some("ytm-rs://show")` -> `"sonda://show"`.
  - Líneas `251, 259` (Linux DBus): `"ytm-rs"`.
- **`src/media.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `109`: `PlatformConfig { display_name: "YT Music", dbus_name: "ytm_rs", desktop_entry: Some("ytm-rs"), hwnd }` -> `display_name: "SONDA"`, `dbus_name: "sonda"`, `desktop_entry: Some("sonda")`.
- **`src/tray.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Líneas `164-165, 224`: Tooltip `"YT Music"` / `"YT Music\n{song}"` -> `"SONDA"`.
  - Línea `385` (Linux Flatpak): `"io.github.grapedjuice.ytm-rs"`.
- **`src/autostart.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `93`: Registro Windows `NAME = "ytm-rs"` -> `"sonda"`.
  - Línea `121, 198`: `ytm-rs.desktop`, `Name=YT Music`, `Icon=ytm-rs`.
  - Línea `131, 212` (macOS): `io.github.grapedjuice.ytm-rs.plist`.
- **`src/deeplink.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Líneas `31, 48`: Esquema `"ytm-rs"` (`ytm-rs://`) y URL web `"grapedjuice.github.io/ytm-rs/jam"`.
  - Línea `110`: Named pipe Windows `r"\\.\pipe\ytm-rs-jam-{user}{}"` -> `r"\\.\pipe\sonda-{user}{}"` (crítico para instancia única sin chocar con `ytm-rs`).
  - Líneas `134, 193` (Linux): `ytm-rs-{uid}`, `ytm-rs-jam`.
  - Líneas `419-444`: Registro `HKCU\Software\Classes\ytm-rs` -> `Software\Classes\sonda`.
- **`src/ui/mini.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `144`: `RegisterWindowMessageW(w!("ytm-rs mini player restore"))` -> `"sonda mini player restore"`.
- **`src/ui/integrations.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `587`: Título de ventana por defecto `"YT Music"` -> `"SONDA"`.
- **`src/ui/mod.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `1236`: `window_title: "YT Music".to_owned()` -> `"SONDA"`.

### 1.4 Rutas de Datos, Caché, Descargas y Secretos
- **`src/downloads.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `108`: `Music\ytm-rs` (`base.join("ytm-rs")`) -> `base.join("SONDA")` (o `sonda`).
- **`src/opus.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `353`: Tag Vorbis vendor `b"ytm-rs"` -> `b"sonda"` (cosmético en archivos `.opus`).
- **`src/vault.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `12`: `const SERVICE: &str = "ytm-rs";` -> `"sonda"` (Windows Credential Manager).
  - Línea `18`: `ProjectDirs::from("", "", "ytm-rs")` -> `"sonda"`.
- **`src/theme.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `228`: Comentario de cabecera de `theme.conf` generado (`# ytm-rs colours`).

### 1.5 Iconos (`.ico`, `.png`, `.svg`) y Tamaños
- **`assets/icon/icon.ico`** (`15,974` B) y **`assets/icon/icon.png`** (`7,381` B, 256×256) `[VERIFICADO EN EJECUCIÓN]`: Icono principal embebido en el `.exe` y paquetes.
- **`assets/icon/variants/*.ico` y `*.svg`** (`duet`, `fluent`, `gear`, `kawarp`, `lyrics`, `official`, `smilering`, `vinyl`, `wave`) `[VERIFICADO EN EJECUCIÓN]`: `.ico` multi-tamaño (16 a 256 px PNGs internos).
- **`site/badge/*.png`** (10 archivos, 128×128 px) `[SOLO LEÍDO EN CÓDIGO en src/appicon.rs:24]`: Embebidos para badges.
- **`src/appicon.rs`** `[SOLO LEÍDO EN CÓDIGO]`:
  - Línea `44`: `const BADGE_BASE: &str = "https://grapedjuice.github.io/ytm-rs/badge/";`
  - Líneas `421-452`: Accesos directos Windows `ytm-rs\ytm-rs.lnk`.
  - Líneas `487-627`: `ytm-rs.desktop`, `Name=YT Music`, `Icon=ytm-rs`, `StartupWMClass=ytm-rs`.

### 1.6 Textos de UI, Idiomas (`locales/`) y "Acerca de"
- **21 idiomas en `locales/`** (`ar`, `de-DE`, `en-US`, `es-ES`, `fr-FR`, `hi-IN`, `id-ID`, `it-IT`, `ja-JP`, `ko-KR`, `nl-NL`, `pl-PL`, `pt-BR`, `pt-PT`, `ru-RU`, `th-TH`, `tr-TR`, `uk-UA`, `vi-VN`, `zh-CN`, `zh-TW`) `[VERIFICADO EN EJECUCIÓN]`:
  - Archivos con menciones: `settings.ftl` (171), `window.ftl` (99), `settings-extra.ftl` (42), `jam.ftl` (21) `[VERIFICADO EN EJECUCIÓN]`.
- **Textos hardcoded en Rust UI:**
  - `src/ui/pages.rs:3811`: `format!("ytm-rs {version}")` en *Ajustes › Acerca de*.
  - `src/ui/pages.rs:3866`: `"ytm-rs"` al pie de *Ajustes*.
  - `src/ui/notes.rs:298`: `format!("ytm-rs {}", d.version)` en el diálogo de notas de actualización.
  - `src/ui/shell.rs:793`: `format!("ytm-rs {v}")` en la barra lateral (cuando aplica).
  - `src/ui/pages.rs:1054` y `src/ui/mod.rs:556`: Tab `"YT Music"` en búsqueda (se refiere al catálogo de YouTube Music, conviene conservarlo o aclararlo).

---

## 2. Actualizador (`src/update.rs` y `.github/workflows/release.yml`) — CRÍTICO

### 2.1 Cómo funciona actualmente
- **URLs origen (`src/update.rs:62-64`):** `[SOLO LEÍDO EN CÓDIGO]`
  - `ALL_RELEASES = "https://api.github.com/repos/grapedjuice/ytm-rs/releases"`
  - `BY_TAG = "https://api.github.com/repos/grapedjuice/ytm-rs/releases/tags/v"`
  - `RELEASES = "https://github.com/grapedjuice/ytm-rs/releases"`
- **Inyección de `YTM_VERSION`:** `.github/workflows/release.yml:85` pasa `YTM_VERSION` en el entorno de compilación; `src/update.rs:114` la lee con `option_env!("YTM_VERSION")` (si falta, usa `CARGO_PKG_VERSION`). `[SOLO LEÍDO EN CÓDIGO]`
- **Comparación de versiones (`newer()` en `src/update.rs:460-485`):** `[SOLO LEÍDO EN CÓDIGO]`
  - Compara tuplas numéricas separadas por `.` (ignorando `v` inicial). Nightlies (`-nightly.YYYYMMDD`) son menores que la release base que les da nombre y mayores que versiones previas. Incluye caso legado `2.0.x -> 0.3.4.x`.
- **Validación de descarga (`src/update.rs:694-730`):** `[SOLO LEÍDO EN CÓDIGO]`
  - Comprueba tamaño exacto (`Content-Length` / `asset["size"]`) y verifica el **SHA-256** contra `asset["digest"]` (`"sha256:..."`) de la API de GitHub. **No hay firma criptográfica (Authenticode/GPG/minisign)**, solo TLS + SHA-256 de GitHub Releases.
- **Verificación en ejecución realizada (`task-281`):** `[VERIFICADO EN EJECUCIÓN]`
  - Se levantó un servidor HTTP local en Python (`127.0.0.1`) sirviendo un JSON de releases con `v0.4.2` y un payload con SHA-256 calculado.
  - Ejecutando el binario release con `YTM_UPDATE_FORCE=1`, `YTM_UPDATE_AS=0.4.0`, `YTM_UPDATE_DRYRUN=1` y `YTM_UPDATE_FEED=http://127.0.0.1:<port>/releases`:
    - El binario consultó `/releases`, comparó `0.4.0 < v0.4.2`, buscó el asset `ytm-rs-setup-0.4.2.exe`, lo descargó (`32 bytes`), validó su SHA-256 y registró en log: `update: 0.4.2 ready at D:\dev\ytm-rs-re\tmp_profile_upd\updates\ytm-rs-setup-0.4.2.exe`.

### 2.2 Qué pasa si NO se cambia y cómo migrarlo/desactivarlo
- **Riesgo crítico si no se cambia:** En cuanto `grapedjuice/ytm-rs` publique una versión superior a `0.4.0` (o `0.4.1-nightly.*`), **SONDA descargará el instalador oficial de `ytm-rs` y se sobrescribirá a sí misma**, convirtiéndose de nuevo en `ytm-rs` `[SOLO LEÍDO EN CÓDIGO + VERIFICADO EN EJECUCIÓN el flujo de descarga]`.
- **Opciones para SONDA:**
  1. **Desactivarlo en Fase 1 (recomendado inicialmente):** Hacer que `Updater::check()` / `settings_about` no consulten GitHub (o devolver `State::UpToDate` / ocultar sección de actualizaciones) hasta tener el repo público de SONDA con CI configurado. También desactivar `Updater::downloads()` en `src/ui/pages.rs:3857` (que suma descargas de `grapedjuice/ytm-rs`).
  2. **Apuntarlo a tu repo:** Cambiar `ALL_RELEASES`, `BY_TAG`, `RELEASES` en `src/update.rs:62-64` a `github.com/<tu-usuario>/sonda`, actualizar `asset_name()` (`sonda-setup-...`), `unpacked` (`sonda-{version}`), `exe` en `apply_main()` (`sonda.exe`), y el `AppId` en `all_users()` (`src/update.rs:818`).

---

## 3. Relay de Jam ("Escuchar juntos") — CRÍTICO

- **Servidor actual:** `wss://ytm-rs-jam.grapedjuice.workers.dev` (`src/jam.rs:26`), enlace web `https://grapedjuice.github.io/ytm-rs/jam/?c={code}` (`src/jam.rs:34`, `src/deeplink.rs:48`) `[SOLO LEÍDO EN CÓDIGO]`.
- **Datos que envía:** Código de sala (6 chars), nombre visible del usuario, cola de canciones (`Track` JSON), índice actual, `vid`, posición (`ms`), estado `playing`, comandos (`add`, `next`, `toggle`, `skip`, `prev`, `seek`, `jump`). No pasa audio ni cookies `[SOLO LEÍDO EN CÓDIGO]`.
- **Qué pasa si SONDA usa el relay de `ytm-rs`:**
  - Los enlaces compartidos (`https://grapedjuice.github.io/ytm-rs/jam/?c=...` y `ytm-rs://jam/...`) abrirán `ytm-rs` en lugar de SONDA.
  - Dependes de la infraestructura/cuota gratuita de Cloudflare de `grapedjuice`, y las métricas (`/stats`) de SONDA se mezclan con las de `ytm-rs`.
- **Qué hace falta para un relay propio (`server/`):**
  - Cuenta gratuita de Cloudflare Workers (plan Free soporta Durable Objects SQLite según `server/README.md:4-5`).
  - `rustup target add wasm32-unknown-unknown` + `npx wrangler deploy` desde `server/` (`server/wrangler.jsonc`).
  - Actualizar `SERVER` en `src/jam.rs:26` y el esquema/URL en `src/deeplink.rs`.
- **Opción más simple para la v1 de SONDA:** Desactivar Jam temporalmente (ocultar el botón de la barra lateral en `src/ui/shell.rs:600` o mostrar en `src/ui/jam.rs` una pantalla limpia *"Jam — Próximamente en SONDA"* sin abrir WebSocket), y reactivarlo en una fase posterior con tu propio Cloudflare Worker.

---

## 4. Identificadores y Endpoints Atados a la Identidad de `ytm-rs`

| Servicio / Módulo | Identificador / Clave actual | ¿Falla o es inapropiado si se renombra? | Acción recomendada |
| :--- | :--- | :--- | :--- |
| **Discord Rich Presence** (`src/discord.rs:18-24`) | `CLIENT_ID = "1521756469433991299"` (muestra *"Listening to Youtube Music"* en Discord), `ICON = ".../grapedjuice.github.io/ytm-rs/icon-192.png"`, `BADGE_BASE` | Muestra el nombre/icono de la app registrada por `grapedjuice` | Crear tu propia Discord App en Developer Portal para obtener un `CLIENT_ID` de SONDA y alojar badges propios (o usar texto sin badge remoto). `[SOLO LEÍDO EN CÓDIGO]` |
| **Last.fm** (`src/lastfm.rs:19-20`) | `API_KEY` y `SECRET` hardcoded de `ytm-rs` | En el navegador de Last.fm dirá *"Allow ytm-rs to access your account"* | Registrar una API Key gratuita de Last.fm para SONDA. `[SOLO LEÍDO EN CÓDIGO]` |
| **ListenBrainz** (`src/listenbrainz.rs:242-243`) | `"media_player": "ytm-rs"`, `"submission_client": "ytm-rs"` | Funciona, pero reporta `ytm-rs` en el historial | Cambiar a `"SONDA"` / `"sonda"`. `[SOLO LEÍDO EN CÓDIGO]` |
| **Better Lyrics API** (`src/lyrics.rs:482, 565`) | `User-Agent: ytm-rs/<ver> (+https://github.com/grapedjuice/ytm-rs)` | Funciona igual, pero identifica al fork como `ytm-rs` | Cambiar User-Agent a `sonda/<ver> (+<tu-repo>)`. `[SOLO LEÍDO EN CÓDIGO]` |
| **Turnstile / JWT** (`src/turnstile.rs`) | Resuelve widget Turnstile en `lyrics.api.dacubeking.com` | **Independiente del nombre del binario**; funciona igual | **NO TOCAR** (verificado en ejecución: obtuvo token 23h). `[VERIFICADO EN EJECUCIÓN]` |
| **AirPlay / Chromecast** (`src/airplay.rs:417`, `src/chromecast.rs:267, 485`) | `User-Agent: AirPlay/665.13.1 (ytm-rs/...)`, `"userAgent": "ytm-rs"`, `"title": "ytm-rs"` | Cosmético en logs/pantalla Cast | Cambiar `"ytm-rs"` -> `"SONDA"`. `[SOLO LEÍDO EN CÓDIGO]` |
| **InnerTube / YouTube** (`src/innertube.rs`, `src/ytmapi.rs`, `src/webmusic.rs`) | Clientes `VISIONOS`, `IOS_PRODUCER`, `ANDROID_VR`, `WEB_REMIX` | **Crítico:** simulan clientes oficiales de Apple/Android/Web | **ZONA NO TOCAR.** No poner `"SONDA"` en estos headers o YouTube bloqueará los streams. `[VERIFICADO EN EJECUCIÓN]` |

---

## 5. Migración y Convivencia con `ytm-rs` Instalado

Si un usuario ya tiene `ytm-rs` instalado, **chocarían** si no se cambian estos 6 puntos `[SOLO LEÍDO EN CÓDIGO + VERIFICADO EN EJECUCIÓN en hotkeys]`:

1. **Carpeta de datos (`src/main.rs:545`):** `%APPDATA%\ytm-rs\data` -> cambiar a `%APPDATA%\sonda\data` (`ProjectDirs::from("", "", "sonda")`). Así cada app tiene su propio `app.ron`, `ytmapi.json`, `lyrics_jwt`, `thumbs/`, logs y caché.
2. **Credential Manager (`src/vault.rs:12`):** `SERVICE = "ytm-rs"` -> `"sonda"`. Si no se cambia, SONDA leería/rotaría las cookies de Google de `ytm-rs`, invalidando la sesión de la otra app (Google detecta rotación doble como sesión robada).
3. **Instalador Inno Setup (`installer/ytm-rs.iss:25`):** Nuevo `AppId` GUID único y `DefaultDirName={autopf}\SONDA`.
4. **Protocolo y Named Pipe (`src/deeplink.rs:110, 419`):** `ytm-rs://` -> `sonda://` y `\\.\pipe\ytm-rs-jam-{user}` -> `\\.\pipe\sonda-{user}`. Si comparten el pipe, abrir SONDA activaría la ventana de `ytm-rs` si está abierta.
5. **Carpeta de descargas (`src/downloads.rs:108`):** `Music\ytm-rs` -> `Music\SONDA`.
6. **Atajos globales (`src/hotkeys.rs`):** En la prueba `task-281` se observó `[VERIFICADO EN EJECUCIÓN]` que `shift+alt+KeyP/N/B/Equal/Minus` dieron `HotKey already registered` porque otra instancia/app ya los tenía tomados; no rompe el arranque (solo emite `WARN`), pero conviene documentarlo.

---

## 6. Mapa de Cambios Futuros vs. ZONA NO TOCAR

### 6.1 ZONA NO TOCAR (Reproducción y Núcleo YouTube Music)
Para garantizar que SONDA reproduzca al 100% igual que `ytm-rs`, **NO modificar**:
- `src/audio.rs`, `src/audio/*` (`eq.rs`, `limiter.rs`, `reverb.rs`, `spectrum.rs`, `stereo.rs`, `tempo.rs`)
- `src/stream.rs`, `src/hls.rs`, `src/hls/transport.rs`
- `src/innertube.rs`, `src/ytmapi.rs`, `src/ytm.rs`, `src/webmusic.rs`, `src/jsc.rs`, `src/ytdlp.rs`, `src/node.rs`, `assets/ejs/*`
- `src/sponsorblock.rs`, `src/lyrics.rs`, `src/turnstile.rs`, `src/translate.rs`, `src/ui/karaoke.rs`

### 6.2 Mapa de Cambios Deseados para SONDA

| Cambio deseado | Archivos a tocar | Qué puede romperse si se hace mal |
| :--- | :--- | :--- |
| **Tema / Colores propios** | `assets/themes/presets/` (crear `sonda.json` + `assets/themes/covers/sonda.jpg`), `src/preset.rs:14` (`DEFAULT_ID = "sonda"`), `src/theme.rs` (colores base `BG`, `RED` si se cambian) | `build.rs` embebe todos los `.json`/`.jpg` de `assets/themes/`. Un JSON con campos desconocidos falla al deserializar (`#[serde(deny_unknown_fields)]` en `preset.rs`). |
| **Nuevo Logo e Iconos** | `assets/icon/icon.ico`, `assets/icon/icon.png`, `src/appicon.rs`, `src/ui/shell.rs:513-520` (logo vectorial en sidebar), `installer/ytm-rs.iss:44` | Si `icon.ico` no incluye entradas PNG válidas (16..256 px), `appicon::get(...).icon_data().expect(...)` en `main.rs:157` hace **panic al arrancar**. |
| **Pantalla de bienvenida** | `src/ui/mod.rs` (estado `welcome_seen` persistido en `app.ron`), `src/ui/dialogs.rs` o overlay dedicado en `src/ui/shell.rs` | No bloquear `audio`/`backend` durante el modal; respetar `theme::set_mode` y `DEFAULT_SIZE`. |
| **"Jam" en vez de "Escuchar juntos"** | `locales/*/jam.ftl`, `locales/*/window.ftl`, `src/ui/jam.rs`, `src/ui/shell.rs:596-600` (o desactivar temporalmente para v1) | Sintaxis Fluent (`.ftl`): no romper variables como `{ $count }`, o `fluent-templates` fallará/hará fallback. |
| **Textos de UI ("ytm-rs" -> "SONDA")** | `locales/*/*.ftl`, `src/ui/pages.rs`, `src/ui/notes.rs`, `src/ui/shell.rs`, `src/main.rs:145`, `src/media.rs:109`, `src/tray.rs` | En `locales/`, mantener placeholders Fluent intactos; en `tray.rs`, mantener límite de 127 UTF-16 code units para tooltips de Windows. |

---

## 7. Licencia (`GPL-3.0-only`), Créditos y Obligaciones Legales

- **Licencia del proyecto:** `GPL-3.0-only` (`LICENSE`, `Cargo.toml:5`) `[SOLO LEÍDO EN CÓDIGO]`.
- **Qué implica publicar un instalador `.exe` de SONDA:**
  - Estás legalmente obligado a **publicar el código fuente completo** de SONDA (incluyendo cualquier modificación y el `Cargo.lock`/scripts de build) bajo **GPL-3.0** (ej. en un repositorio público de GitHub) y distribuir `LICENSE` junto con el instalador (como ya hace `installer/ytm-rs.iss:61`).
- **Avisos y créditos que debes conservar:**
  - `LICENSE` completo (GPL-3.0) y avisos de `src/recognize/signature.rs` (derivado de *SongRec*, GPL-3.0).
  - Créditos en `README.md`, `locales/*/settings.ftl` y *Ajustes › Acerca de* (`src/ui/pages.rs:3843-3851`): **Kawarp** (MIT © Better Lyrics, shader de fondo en `shader.rs` y `art.rs`), **Better Lyrics** (fuentes de letras y temas comunitarios), **Inter / Lucide / fuentes embebidas** (`assets/fonts/LICENSE-*.txt`), y `linux/LICENSE-openssl.txt` si compilas en Linux.
- **Atribución del fork y descargo de responsabilidad:**
  - En `README.md`, instalador y *Ajustes › Acerca de* (`src/ui/pages.rs:3802-3853`): añadir explícitamente **"SONDA es un fork modificado de ytm-rs (grapedjuice/ytm-rs), licenciado bajo GPL-3.0"** y **"Proyecto independiente, no afiliado a Google LLC ni a YouTube Music"**.

---

## 8. Plan de Fases Propuesto para el Fork **SONDA** (Pendiente de Aprobación)

1. **Fase 1 — Rebrand Mínimo Seguro (Compila, Arranca y Reproduce Igual):**
   - Renombrar crate/binario (`Cargo.toml` -> `sonda`), `ProjectDirs` (`sonda`), `vault::SERVICE` (`sonda`), named pipe (`sonda-{user}`), esquema (`sonda://`), `downloads` (`Music\SONDA`), `main.rs` título `"SONDA"`, `media.rs` (`display_name: "SONDA"`), `tray.rs`, `autostart.rs`, textos UI principales (`pages.rs`, `notes.rs`, `shell.rs`) y nuevo `AppId` GUID en `installer/sonda.iss`.
   - Desactivar temporalmente `update.rs` (no apuntar a `grapedjuice/ytm-rs`) y mostrar *"Próximamente"* en Jam (o deshabilitar conexión al relay de `ytm-rs`).
   - *Verificación:* Compila en release, abre ventana con título `SONDA`, crea perfil aislado en `%APPDATA%\sonda\data`, busca y reproduce audio Opus + letras exactamente igual que `ytm-rs`.
2. **Fase 2 — Identidad Visual (Logo, Iconos, Tema Propio y Bienvenida):**
   - Reemplazar `assets/icon/icon.ico` / `icon.png` (validando entradas PNG 16..256 px), logo en sidebar (`shell.rs`), añadir preset `assets/themes/presets/sonda.json` como `DEFAULT_ID`, y añadir pantalla/modal de bienvenida en primer arranque.
   - *Verificación:* Icono en ventana/tray/Explorer correcto, tema `sonda` activo por defecto, bienvenida aparece solo una vez.
3. **Fase 3 — Textos Multilingües, Créditos GPL-3.0 y "Acerca de":**
   - Actualizar `locales/*/*.ftl` (`ytm-rs` -> `SONDA`, `"Escuchar juntos"` -> `"Jam"` si aplica), añadir en *Acerca de* la mención de fork de `ytm-rs` (GPL-3.0), créditos de Kawarp/Better Lyrics y aviso de no afiliación con Google/YouTube.
   - *Verificación:* `cargo test` pasa, cambio de idioma en Ajustes muestra `SONDA` y créditos correctos.
4. **Fase 4 — Infraestructura Propia (Updater, Jam Relay e IDs Externos):**
   - Configurar repo GitHub de SONDA + `.github/workflows/release.yml`, apuntar `update.rs` a tu repo y probar con `YTM_UPDATE_FEED` local. Desplegar Cloudflare Worker propio desde `server/` (si se habilita Jam) y registrar `CLIENT_ID` de Discord / API key de Last.fm propios.
   - *Verificación:* Check de actualización contra tu repo, sala Jam funcional entre 2 instancias, instalador Inno Setup limpio.
