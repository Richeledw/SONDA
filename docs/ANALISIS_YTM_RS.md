# Ingeniería Inversa y Especificación Técnica: `ytm-rs` (`v0.4.1-nightly.20261202`)

**Repositorio objetivo:** `https://github.com/grapedjuice/ytm-rs` (Licencia `GPL-3.0-only`)  
**Tag exacto:** `v0.4.1-nightly.20261202` — Commit: `ec0c23715bca4dc819d7b52890421d27a59d0aac` (`Mini player: a ⋮ menu on the card (#601)`) `[VERIFICADO EN EJECUCIÓN]`  
**Instalador contrastado:** `c:\Users\Richard\Downloads\ytm-rs-setup-0.4.1-nightly.20261202.exe` (`14,583,199` bytes) `[VERIFICADO EN EJECUCIÓN]`  
**Regla de trazabilidad:** Toda afirmación en este documento está etiquetada explícitamente como `[VERIFICADO EN EJECUCIÓN]` (observado compilando, extrayendo o ejecutando el binario release) o `[SOLO LEÍDO EN CÓDIGO]` (inspeccionado directamente en el código fuente del tag). Lo que no pudo ejecutarse en vivo (p. ej. login con cuenta real de Google/Spotify o sala Jam multiusuario) se indica explícitamente.

---

## 1. Verificación del Tag, Extracción del Instalador y Benchmarks Release

### 1.1 Comparativa Instalador vs. `cargo build --release`

El instalador `ytm-rs-setup-0.4.1-nightly.20261202.exe` es un paquete **Inno Setup 6.7.0 (Unicode)** (nota: `innoextract 1.9` falla con `Unexpected setup loader revision: 2`; se extrajo con `innounp 2.70.1`) `[VERIFICADO EN EJECUCIÓN]`.

| Aspecto | Extraído del `.exe` (`D:\dev\ytm-rs-extracted-20261202`) | Compilación local `cargo build --release --locked` (`D:\dev\targets\ytm-rs-re\release\ytm-rs.exe`) | Diferencia / Causa |
| :--- | :--- | :--- | :--- |
| **Versión en `Cargo.toml`** | `0.4.0` (PE `FileVersion` / `ProductVersion`: `0.4.0`) | `0.4.0` (PE `FileVersion` / `ProductVersion`: `0.4.0`) | Idéntico `[VERIFICADO EN EJECUCIÓN]` |
| **Versión en UI / Updater (`YTM_VERSION`)** | `0.4.1-nightly.20261202` (inyectada por `.github/workflows/release.yml` vía `env YTM_VERSION`) | `0.4.0` (fallback a `CARGO_PKG_VERSION` al compilar sin `YTM_VERSION`) | `src/update.rs::build_version()` lee `option_env!("YTM_VERSION")` `[SOLO LEÍDO EN CÓDIGO]` |
| **Tamaño de `ytm-rs.exe`** | `45,311,488` bytes (`43.21 MiB`) | `45,230,080` bytes (`43.13 MiB`) | `+81,408` bytes (`~79.5 KiB`) en el binario oficial por `YTM_VERSION` y entorno CI (`windows-latest`, MSVC/SDK y posible `nasm` para `openh264`) `[VERIFICADO EN EJECUCIÓN]` |
| **SHA-256 de `ytm-rs.exe`** | `E0400BC3BDC8C377ACD51FD54A750866CB2D36F5E322311704F5C853033CC0C3` | `7A97C48589A39284E484863479B623929228CED6C07B8D16354D175B0408E228` | Distinto por timestamp/entorno/env `YTM_VERSION` `[VERIFICADO EN EJECUCIÓN]` |
| **Archivos adicionales** | `README.md` (`24,492` B), `LICENSE` (`35,823` B), `install_script.iss` | Solo `ytm-rs.exe` en `target\release\` | `README.md` y `LICENSE` son byte-a-byte idénticos al repo (`SHA256` match: `True`) `[VERIFICADO EN EJECUCIÓN]` |
| **Icono y Manifiesto Windows** | Embebido vía `build.rs` (`assets/icon/icon.ico`, `SegmentHeap`, export `RTSSHooksCompatibility`) | Embebido vía `build.rs` | Mismo mecanismo en `build.rs` `[SOLO LEÍDO EN CÓDIGO]` |
| **Registro / Accesos directos** | Protocolo `ytm-rs://` en `HKA\Software\Classes\ytm-rs`, Start Menu, opcional Desktop, `unins000.exe` | N/A | Definido en `installer/ytm-rs.iss` `[VERIFICADO EN EJECUCIÓN]` |

### 1.2 Mediciones en Ejecución (Compilación Release)

Pruebas ejecutadas sobre `D:\dev\targets\ytm-rs-re\release\ytm-rs.exe` con perfil limpio `YTM_DATA_DIR=D:\dev\ytm-rs-re\tmp_profile` y `YTM_MUTE=1` en Windows 11 x64 (GPU NVIDIA GeForce RTX 5060, OpenGL 3.3.0):

- **Tiempo de arranque hasta ventana visible (`MainWindowHandle`):** `<= 1,707 ms` (medido con muestreo tras `Start-Process`) `[VERIFICADO EN EJECUCIÓN]`.
- **RAM en reposo (pantalla Inicio cargada):** `WorkingSet64 = 142.89 MB`, `PrivateMemorySize64 = 119.21 MB` `[VERIFICADO EN EJECUCIÓN]`.
- **RAM durante reproducción activa (stream Opus + carátula + fondo Kawarp + prefetch siguiente pista):** `WorkingSet64 = 171.43 MB`, `PrivateMemorySize64 = 148.25 MB` `[VERIFICADO EN EJECUCIÓN]`.
- **Tamaño del binario release:** `45,230,080` bytes (`43.13 MiB`, con `lto = "fat"`, `codegen-units = 1`, `strip = true`, `opt-level = 3`) `[VERIFICADO EN EJECUCIÓN]`.
- **Detección de idioma y cliente API en vivo:** Detectó `es-ES` automáticamente y extrajo en vivo la versión de cliente `music.youtube.com client 1.20261130.07.00` `[VERIFICADO EN EJECUCIÓN]`.

---

## 2. Arquitectura General

### 2.1 Stack y Dependencias Clave (`Cargo.toml`)

- **Lenguaje / Edición:** Rust edition `2024` (`rustc 1.100.1` usado en compilación) `[VERIFICADO EN EJECUCIÓN]`.
- **UI y Ventana:** `eframe 0.37` (features `glow`, `wgpu_no_default_features`, `persistence`, `accesskit`, `wayland`, `x11`), `egui 0.37.0`, `egui_extras 0.37.0`, `wgpu 30.0.1` (opt-in Vulkan/Metal) `[SOLO LEÍDO EN CÓDIGO]`.
  - **Crates parcheados en `vendor/` (`[patch.crates-io]`):**
    - `epaint` (`vendor/epaint`): ajuste de layout de texto RTL (`#141`).
    - `souvlaki` (`vendor/souvlaki`): emisión inmediata en MPRIS + propiedades `Shuffle`/`LoopStatus`.
    - `winit` (`vendor/winit`): throttle de repintado al mover ventana en Windows (~30 fps) para no congelar video, soporte HiDPI dinámico en X11 y persistencia de posición en KWin `[SOLO LEÍDO EN CÓDIGO]`.
- **Audio y Decodificación:** `rodio 0.22.2` (`playback`, `symphonia-aac`, `symphonia-isomp4`, `symphonia-mp3`), `symphonia 0.5.5` (`mkv`, `ogg`, `aac`), `rusty-opus 1.0.2`, `mpeg2ts-reader 0.18.2`, `cpal 0.18.2` (para captura en Windows/macOS en *Recognize song*) `[SOLO LEÍDO EN CÓDIGO]`.
- **Video:** `openh264 0.8` (decodificación H.264 en CPU) `[SOLO LEÍDO EN CÓDIGO]`.
- **Red, Async y Concurrencia:** `tokio 1.53.2` (`rt-multi-thread`), `reqwest 0.12` (`default-tls`, `gzip`, `json`, `socks`), `tokio-tungstenite 0.30.0` (`native-tls`), `crossbeam-channel 0.5.17`, `mdns-sd 0.22.0` (AirPlay/Chromecast), `native-tls 0.2` `[SOLO LEÍDO EN CÓDIGO]`.
- **WebView y JS:** `tao 0.37.1` + `wry 0.57.0` (procesos hijos aislados para login Google/Spotify y Turnstile de letras), `rquickjs 0.14.0` (resolución de challenges JS en `jsc.rs`) `[SOLO LEÍDO EN CÓDIGO]`.
- **Sistema e Integraciones:** `tray-icon 0.26.1`, `souvlaki 0.8.3`, `global-hotkey 0.9`, `keyring 3.6.3` (Windows Credential Manager / Keychain / Secret Service), `discord-rich-presence 1.1.0`, `fluent-templates 0.15.1`, `sys-locale 0.3.2`, `windows 0.62.2` `[SOLO LEÍDO EN CÓDIGO]`.
- **Etiquetado y Criptografía:** `mp4ameta 0.13.0`, `lofty 0.25.5`, `ogg 0.9.2`, `sha1`, `sha2`, `hmac`, `hkdf`, `chacha20poly1305`, `num-bigint`, `realfft 3.5` (Shazam) `[SOLO LEÍDO EN CÓDIGO]`.

### 2.2 Hilos y Flujo de Datos

1. **Hilo UI (`eframe::run_native` / `src/main.rs`, `src/ui/mod.rs`):**
   - Posee el estado visual (`ui::App`), dibuja la interfaz cada frame, recolecta `ui::Action` y las aplica al final del frame.
   - Envía comandos `backend::Req` (red/API/streams) y `audio::AudioCmd` (motor de audio) por canales `crossbeam_channel::unbounded` `[SOLO LEÍDO EN CÓDIGO]`.
   - Recibe `backend::Resp`, `audio::AudioEvent` y `souvlaki::MediaControlEvent`. Un callback `wake` (`ctx.request_repaint()`) despierta la UI desde hilos en segundo plano `[SOLO LEÍDO EN CÓDIGO]`.
2. **Runtime Tokio (`src/backend.rs`):**
   - Runtime multi-hilo de Tokio que atiende `Req`: llamadas InnerTube (`ytmapi`/`ytm`), resolución de streams (`innertube`/`webmusic`/`ytdlp`), descargas paralelas por bloques (`stream.rs`), letras (`lyrics.rs`), traducción (`translate.rs`), SponsorBlock, Discord/Last.fm/ListenBrainz, Jam WebSocket (`jam.rs`) `[SOLO LEÍDO EN CÓDIGO]`.
3. **Hilo de Audio (`src/audio.rs`):**
   - Un hilo dedicado posee el dispositivo `cpal`/`rodio` (`MixerDeviceSink` + `Player`).
   - La UI lee posición, duración, estado `playing`, nivel RMS (`level`) y espectro (`spectrum`) de forma **lock-free** mediante `AudioStatus` (atómicos `AtomicU64`, `AtomicU32`, `AtomicBool`) `[SOLO LEÍDO EN CÓDIGO]`.
4. **Procesos Hijos (`src/main.rs`, `src/login.rs`, `src/turnstile.rs`, `src/update.rs`):**
   - `--login <dir>` / `--login-spotify <dir>`: abre ventana `tao`+`wry` fuera del proceso principal para evitar conflicto `tao`/`winit` en Windows y liberar memoria WebView al cerrar `[SOLO LEÍDO EN CÓDIGO]`.
   - `--turnstile <dir>`: resuelve Cloudflare Turnstile para obtener JWT de Better Lyrics API (verificado en log: `lyrics: new access token (23h)`) `[VERIFICADO EN EJECUCIÓN]`.
   - `--apply-update`: copia `update.exe` que espera cierre del proceso padre e instala actualización `[SOLO LEÍDO EN CÓDIGO]`.

---

## 3. Subsistemas Detallados

### 3.1 Reproducción y Pipeline de Audio (`src/audio.rs`, `src/stream.rs`, `src/innertube.rs`, `src/webmusic.rs`, `src/hls.rs`, `src/audio/*`)

1. **Resolución de URLs y Streams:**
   - **Usuario anónimo o sin Premium:** Usa `innertube.rs` con cliente `VISIONOS` (`clientName: "VISIONOS"`, `id: "101"`, `version: "1.02"`), que devuelve URLs progresivas directas sin cifrado ni PO Token. Prioriza `itag 251` (Opus en WebM, ~130-160 kbps), fallback a `140` (AAC-LC en MP4) y `139` (HE-AAC) `[VERIFICADO EN EJECUCIÓN: log mostró visionOS: 4D7u5KF7SP8 itag 251 (134 kbps)]`.
   - **Videos "Made for Kids":** Fallback a cliente `IOS_PRODUCER` (`id: "92"`, `version: "0.147.945"`) para AAC directo `[SOLO LEÍDO EN CÓDIGO]`.
   - **Redes con corte a 1 MiB:** Fallback a HLS (`hls_audio`, `itag 234` AAC-LC sobre segmentos MPEG-TS en `hls.rs`) `[SOLO LEÍDO EN CÓDIGO]`.
   - **Usuario Premium firmado / edad restringida / podcasts RSS:** `webmusic.rs` usa `WEB_REMIX` con cookies y resuelve challenges JS con `jsc.rs` (`rquickjs` + `assets/ejs/yt.solver.*.js`) `[SOLO LEÍDO EN CÓDIGO]`.
   - **Respaldo externo:** `ytdlp.rs` + `node.rs` (descarga Node.js si hace falta) como último recurso `[SOLO LEÍDO EN CÓDIGO]`.
2. **Buffer HTTP Paralelo y Ventana (`src/stream.rs`):**
   - Divide el archivo en primer bloque `FIRST = 64 KiB` (arranque rápido) y bloques de `BLOCK = 256 KiB` descargados por `WORKERS = 4` concurrentes.
   - Prioriza siempre el bloque que el lector necesita (arranque o seek). Timeout de estancamiento `STALL = 20 s`, `RETRIES = 6`, hasta `MAX_REFRESHES = 2` si GoogleVideo devuelve `403`.
   - Prefetch (`HEAD_BLOCKS = 2`) para precargar la siguiente canción sin consumir memoria completa `[VERIFICADO EN EJECUCIÓN: prefetch qPRNIHxLhmc en tour2.log]`.
   - Archivos `> 40 MiB` (`WINDOWED_FROM`) usan ventana deslizante (`AHEAD = 40` bloques, `BEHIND = 8`) `[SOLO LEÍDO EN CÓDIGO]`.
3. **Procesamiento DSP (`src/audio.rs`, `src/audio/*`):**
   - **Normalización:** Lee `loudnessDb` (o `trackAbsoluteLoudnessLkfs` vs `-14.0`) y calcula ganancia de normalización con limitador anti-clipping (`audio/limiter.rs`) `[VERIFICADO EN EJECUCIÓN: audio: loudness Some(3.1400003) dB, normalization gain 0.697]`.
   - **Crossfade y Gapless:** `Crossfade` lineal por muestras (`Ramp::In` / `Ramp::Out`) con `AudioEvent::Ending` y `AudioCmd::Handoff`; *Gapless* pre-calienta la siguiente pista con `AudioCmd::QueueNext` `[SOLO LEÍDO EN CÓDIGO]`.
   - **Volumen logarítmico:** Curva cúbica por defecto (`volume.cbrt()` al migrar de lineal, amplitud = `v^3`) `[SOLO LEÍDO EN CÓDIGO]`.
   - **Ecualizador de 10 bandas (`src/audio/eq.rs`):** Bandas `[31.25, 62.5, 125, 250, 500, 1000, 2000, 4000, 8000, 16000]` Hz, `±12 dB`, 10 presets (`Flat`, `Bass boost`, `Treble boost`, `Vocal`, `Rock`, `Pop`, `Electronic`, `Acoustic`, `Classical`, `Late night`), ajuste por mínimos cuadrados (Välimäki & Liski 2017) sobre filtros biquad RBJ, interpolación suave por atómicos sin locks, opción "Evitar clipping" `[VERIFICADO EN EJECUCIÓN en 05c_settings_eq.png + leído en eq.rs]`.
   - **Otros efectos:** `tempo.rs` (velocidad/tono), `reverb.rs`, `stereo.rs`, `spectrum.rs` (barras para visualizador) `[SOLO LEÍDO EN CÓDIGO]`.
4. **SponsorBlock (`src/sponsorblock.rs`):**
   - Consulta `https://sponsor.ajay.app/api/skipSegments/<sha256_prefix_4hex>` con categorías `["music_offtopic","sponsor","selfpromo","interaction"]` y `actionType=skip`. Verifica coincidencia de duración (`|video_duration - duration| < 3.0 s`) antes de saltar `[SOLO LEÍDO EN CÓDIGO]`.
5. **Cola, Radio y Autoplay (`src/ui/queue.rs`, `src/backend.rs`):**
   - Cola con Shuffle, Repeat (Off/All/One), Smart Shuffle, y Radio/Autoplay vía InnerTube `/next` al iniciar desde búsqueda/tarjeta o al agotarse la cola `[VERIFICADO EN EJECUCIÓN en 10_queue_drawer.png]`.

### 3.2 API de YouTube Music (`src/ytmapi.rs`, `src/ytm.rs`)

- **Contexto de cliente (`WEB_REMIX`):** `clientName: "WEB_REMIX"`, `clientVersion` extraída dinámicamente de `https://music.youtube.com` (cacheada 24 h en `ytmapi.json`, fallback `"1.20261006.10.00"`), `X-YouTube-Client-Name: "67"`, `platform: "DESKTOP"`, `hl`/`gl`, `timeZone`, `utcOffsetMinutes`, `X-Goog-Visitor-Id` `[VERIFICADO EN EJECUCIÓN: music.youtube.com client 1.20261130.07.00]`.
- **Endpoints InnerTube utilizados (`https://music.youtube.com/youtubei/v1/<endpoint>?prettyPrint=false`):**
  - Navegación/Lectura: `browse` (`FEmusic_home`, `FEmusic_moods_and_genres`, `FEmusic_moods_and_genres_category`, `FEmusic_new_releases_albums`, `FEmusic_library_non_music_audio_list`, `FEmusic_library_corpus_artists`, `FEmusic_history`, `VL<playlist>`, `MPTC<videoId>` créditos, continuaciones), `search`, `music/get_search_suggestions`, `next` (cola/radio/relacionados/letras), `navigation/resolve_url`, `get_panel` (`PAplaylist_collaborate`), `account/account_menu`, `account/accounts_list` `[SOLO LEÍDO EN CÓDIGO]`.
  - Mutaciones (autenticadas): `like/like`, `like/removelike`, `like/dislike`, `playlist/create`, `playlist/delete`, `browse/edit_playlist`, `playlist/get_add_to_playlist` (en `youtube.com`), `subscription/subscribe`, `subscription/unsubscribe`, `feedback`, `music/delete_privately_owned_entity`, `comment/create_comment`, `comment/create_comment_reply`, `comment/perform_comment_action`, `player` (reporte de reproducción) `[SOLO LEÍDO EN CÓDIGO]`.
- **Autenticación y Cookies (`src/login.rs`, `src/webmusic.rs`):**
  - Ventana WebView hija (`accounts.google.com` -> `music.youtube.com`) captura cookies incluyendo `HttpOnly` hasta detectar `SAPISID`. Firma peticiones con `SAPISIDHASH` (SHA-1 de `timestamp origin sapisid`) y soporta rotación periódica de cookies y cambio de Brand Channel (`X-Goog-PageId`) `[SOLO LEÍDO EN CÓDIGO]`. *(No verificado en ejecución por requerir cuenta Google real).*
- **Manejo de errores y reintentos (`src/ytmapi.rs`):**
  - Anónimo: `retry_anonymous` reintenta 3 veces (`500 ms`, `1.5 s`, `3 s` + jitter); refresca `visitorData` en HTTP 400 o último intento.
  - Autenticado: `retry_signed_in` reintenta 3 veces (`700 ms`, `2 s`, `4 s` + jitter) ante 403 aleatorios; ante racha de rechazos activa `paused_until` global `[SOLO LEÍDO EN CÓDIGO]`.

### 3.3 Letras (`src/lyrics.rs`, `src/translate.rs`, `src/turnstile.rs`, `src/ui/karaoke.rs`)

- **Fuentes (en orden de prioridad, 17 proveedores + Musixmatch guardado):**
  1. **Better Lyrics API (`https://lyrics.api.dacubeking.com/`):** SSE stream con JWT obtenido vía Cloudflare Turnstile (`turnstile.rs`). Provee `BLyricsRich` (TTML sílabas), `BinimumRich` (TTML), `PortatoRich` (QQ QRC), `BLyricsSynced`, `BinimumSynced`, `LrclibSynced`, `LegatoSynced` (KuGou LRC), `LrclibPlain` `[VERIFICADO EN EJECUCIÓN: token 23h + portato-richsynced]`.
  2. **Unison (`https://unison.betterlyrics.org/lyrics`):** `UnisonRich`, `UnisonWord`, `UnisonSynced`, `UnisonPlain` `[SOLO LEÍDO EN CÓDIGO]`.
  3. **NetEase Cloud Music (`https://music.163.com`):** opcional (desactivado por defecto), `NeteaseWord`, `NeteaseSynced`, `NeteasePlain` `[SOLO LEÍDO EN CÓDIGO]`.
  4. **LRCLib directo (`https://lrclib.net/api/search`)** y **OriginalRetimed** (re-temporizado para edits de velocidad) `[SOLO LEÍDO EN CÓDIGO]`.
  5. **YouTube Music (`yt-lyrics`):** texto plano de la pestaña Lyrics `[SOLO LEÍDO EN CÓDIGO]`.
- **Sincronización y Animaciones (`src/ui/karaoke.rs`):**
  - Portado de `@braccato/core` 1.16: adelanto visual `150 ms` (word/syllable) y `115 ms` (line), scroll `0.5 s` adelantado.
  - Relleno karaoke con gradiente lineal (`-0.2..-0.1` a `1.4..1.5` sobre `1.6x` duración de palabra), modo "letter wave" (elevación letra por letra), resplandor Gaussian blur (`drop-shadow 0 0 0.8rem`), escala de línea activa `0.95 -> 1.0` (`166 ms`), scroll con `cubic-bezier(0.86, 0, 0.2, 1)` (`750 ms+`), e intros instrumentales con icono `♪` animado `[VERIFICADO EN EJECUCIÓN: 08c_lyrics_rendered.png + leído en karaoke.rs]`.
- **Romanización y Traducción (`src/translate.rs`):**
  - Primero consulta `https://unison.betterlyrics.org/translate` (devuelve traducción y romanización juntas); lo faltante usa Google Translate sin clave (`translate.googleapis.com/translate_a/single` cliente `gtx`, fallback `clients5.google.com` `dict-chrome-ex`). Cacheado en `translations/` `[SOLO LEÍDO EN CÓDIGO]`.

### 3.4 Interfaz de Usuario (`src/ui/*`, `src/theme.rs`, `src/preset.rs`, `src/shader.rs`)

- **Pantallas (`Page` en `src/ui/mod.rs`):** `Home`, `Explore`, `Mood(params)`, `Library(LibTab: Playlists, Saved, Songs, Albums, Artists, Podcasts, History, Uploads, Downloads)`, `Search(query)`, `Album(id)`, `Playlist(id)`, `Artist(id)`, `Settings` (modal), `Transfer` (Spotify), `Jam` (Escuchar juntos), más overlay `NowPlaying` (`Lyrics`, `UpNext`, `Related`, `Comments`, `Art`), `Queue` drawer, `Command Palette` y `Mini Player` (`400x112` o PiP de video `480x270`) `[VERIFICADO EN EJECUCIÓN: Home, Explore, Library, Jam, Settings, Search, NowPlaying, Queue, Mini Player]`.
- **30 Temas (`assets/themes/presets/*.json` + `covers/*.jpg`):**
  - Cargados en tiempo de compilación por `build.rs`. Cada JSON define `background` (`mode`: `kawarp`, `cover_static`, `accent_gradient`, `solid`, `cover_fullbleed`), `lyrics`, `cover`, `now_playing`, `chrome` (`bar_height`, `bar_radius`, `bar_margin`) y `app` (`sidebar`, `nav`, `bar_alpha`, radios, `text_dim`, etc.). Soporta `theme.conf` / `accent.txt` estilo pywal/wallust `[SOLO LEÍDO EN CÓDIGO + VERIFICADO EN EJECUCIÓN en 05d_settings_themes.png]`.
- **Fondo animado Kawarp (`src/shader.rs`):**
  - Port de Kawarp en **GLSL** (OpenGL) y **WGSL** (wgpu): 1 pasada de fragment shader sobre textura `64x64` de la carátula desenfocada, distorsionada con 2 octavas de ruido Simplex (`snoise`), viñeta radial, saturación, contraste, dim y dithering anti-banding, con crossfade entre pistas `[VERIFICADO EN EJECUCIÓN en 07_playing.png y 08_now_playing.png]`.
- **Tipografías, Iconos y Colores (`src/theme.rs`, `assets/fonts/`):**
  - Fuentes embebidas: `Inter` (por defecto), `DMSans`, `Figtree`, `GoogleSansFlex`, `InstrumentSans`, e iconos vectoriales en fuente `lucide.ttf`.
  - Colores base oscuros: `BG = rgb(12,10,14)` (`#0c0a0e`), `TEXT = rgb(242,240,245)`, `TEXT_DIM = rgb(178,172,186)`, `TEXT_FAINT = rgb(130,124,140)`, `RED = rgb(255,48,72)` (`#ff3048`). Ventana por defecto `1200x780`, mínima `760x480` `[SOLO LEÍDO EN CÓDIGO]`.
- **Estados:** Skeletons animados al cargar (`widgets::skeleton`), reintento automático offline con acceso a Descargas (`pages::placeholder`), mensaje "Inicia sesión" en Biblioteca sin cuenta `[VERIFICADO EN EJECUCIÓN en 03_library.png y 08_now_playing.png]`.

### 3.5 Funciones de Sistema e Integraciones

- **Bandeja del sistema (`src/tray.rs`):** `tray-icon`, menú con canción actual, Play/Pause, Next, Prev, Recognize, Show/Hide, Quit `[SOLO LEÍDO EN CÓDIGO]`.
- **Controles multimedia del SO (`src/media.rs`):** `souvlaki` (SMTC en Windows + botones en miniatura de barra de tareas `thumbbar.rs`, MPRIS en Linux, Now Playing en macOS) con despacho directo al motor de audio `[SOLO LEÍDO EN CÓDIGO]`.
- **Atajos globales (`src/hotkeys.rs`):** `global-hotkey`, guardados en `hotkeys.json` (por defecto `shift+alt+KeyP/N/B/Equal/Minus`) `[SOLO LEÍDO EN CÓDIGO]`.
- **Descargas con carátula (`src/downloads.rs`, `src/m4a.rs`, `src/opus.rs`):** Guarda `.m4a` (AAC, `mp4ameta`) o `.opus` (Ogg, `lofty`/`ogg`) con metadatos, carátula y letras (LRC o texto), indexado en `downloads.json` y reproducible offline `[SOLO LEÍDO EN CÓDIGO]`.
- **Actualizador automático y Modo Portable (`src/update.rs`):** Consulta GitHub Releases (`stable` o `nightly`), verifica SHA-256, descarga instalador o zip portable (`portable.txt` junto al `.exe`) y aplica al cerrar vía `update.exe --apply-update` `[SOLO LEÍDO EN CÓDIGO]`.
- **Proxy (`src/proxy.rs`):** `System` (Windows proxy / env vars), `Off`, `Custom` (`http`/`socks5`, guardado en Credential Manager), propagado a subprocesos y WebViews `[SOLO LEÍDO EN CÓDIGO]`.
- **Importar desde Spotify (`src/transfer/spotify.rs`, `src/transfer/mod.rs`):** Lee playlists públicas o biblioteca privada (vía cookie `sp_dc` de WebView) usando tokens TOTP + GraphQL persistido de `open.spotify.com` y busca coincidencias en YTM `[SOLO LEÍDO EN CÓDIGO]`.
- **Otras integraciones:** AirPlay (`airplay.rs`, RAOP + AirPlay 2 SRP), Chromecast (`chromecast.rs`, TLS + WAV stream), Discord Rich Presence (`discord.rs`), Last.fm (`lastfm.rs`), ListenBrainz (`listenbrainz.rs`), Reconocimiento de canciones estilo Shazam (`recognize/`) `[SOLO LEÍDO EN CÓDIGO]`.

### 3.6 Escuchar Juntos ("Jam") (`src/jam.rs`, `server/src/lib.rs`)

- **Arquitectura:** Relay WebSocket en Cloudflare Worker (`wss://ytm-rs-jam.grapedjuice.workers.dev`) con un Durable Object SQLite por código de sala (6 caracteres de `ABCDEFGHJKMNPQRSTUVWXYZ23456789`). No transmite audio; cada cliente streamea desde YouTube `[SOLO LEÍDO EN CÓDIGO]`.
- **Límites y reglas del relay (`server/src/lib.rs`):** Máximo `MAX_MEMBERS = 16` por sala, frames `<= 256 KiB`, rate limit token-bucket (burst `20`, `5 msg/s`), periodo de gracia `5 min` al vaciarse, migración de host al miembro más antiguo si el host sale `[SOLO LEÍDO EN CÓDIGO]`.
- **Mensajes JSON (`v=1`):**
  - Cliente -> Servidor: `ping` (keepalive), `ping {c}` (sincronización de reloj), `state` / `tick` / `control {on}` / `end` (solo host), `req {cmd}` (`add`, `next`, `toggle`, `skip`, `prev`, `seek`, `jump`), `bye`.
  - Servidor -> Cliente: `welcome`, `members`, `control`, `state`, `tick`, `req` (solo al host), `pong`, `error`, `ended` `[SOLO LEÍDO EN CÓDIGO]`.

### 3.7 Persistencia (`src/main.rs`, `src/vault.rs`, `src/cache.rs`)

- **Directorio de datos (`data_dir()`):**
  1. `YTM_DATA_DIR` si está definido.
  2. `<exe_dir>\data` si existe `portable.txt` junto al `.exe`.
  3. `%APPDATA%\ytm-rs\data` (vía `directories::ProjectDirs`) `[SOLO LEÍDO EN CÓDIGO + VERIFICADO EN EJECUCIÓN con YTM_DATA_DIR]`.
- **Archivos en `data_dir()`:**
  - `app.ron`: estado/ajustes de UI y ventana (`eframe` persistence) `[VERIFICADO EN EJECUCIÓN]`.
  - `ytmapi.json`: versión `WEB_REMIX` y `visitor_data` `[VERIFICADO EN EJECUCIÓN]`.
  - `home.json`: caché de inicio `[VERIFICADO EN EJECUCIÓN]`.
  - `lyrics_jwt`: token JWT de Better Lyrics (24 h) `[VERIFICADO EN EJECUCIÓN]`.
  - `ytm-rs.log` / `ytm-rs.prev.log`: logs de ejecución release `[SOLO LEÍDO EN CÓDIGO]`.
  - `downloads.json`, `hotkeys.json`, `proxy`, `sidebar_width` `[SOLO LEÍDO EN CÓDIGO]`.
  - Carpetas caché (`cache.rs`): `thumbs/`, `translations/`, `webview-lyrics/`, `updates/` `[VERIFICADO EN EJECUCIÓN]`.
  - **Secretos (`vault.rs`):** Cookies de Google (`google session`) y Spotify (`spotify`) + proxy custom en **Windows Credential Manager** divididos en chunks de `2560` bytes `[SOLO LEÍDO EN CÓDIGO]`.

---

## 4. Diagrama del Flujo de Reproducción

```mermaid
flowchart TD
    UI["UI: Selección de Track / Play"] --> CheckDL{"¿Descargado localmente?\n(downloads.json)"}
    CheckDL -- "Sí" --> FileReader["Abrir .m4a / .opus local"]
    CheckDL -- "No" --> AuthCheck{"¿Sesión Premium\no Edad/Podcast RSS?"}
    AuthCheck -- "No" --> VisionOS["InnerTube /player\n(Cliente VISIONOS, itag 251/140/139)"]
    AuthCheck -- "Sí" --> WebMusic["webmusic.rs WEB_REMIX\n+ jsc.rs (rquickjs solver)"]
    VisionOS -- "Made for Kids" --> iOSProd["Cliente IOS_PRODUCER\n(AAC directo)"]
    VisionOS -- "Corte 1 MiB" --> HLS["hls_audio (itag 234)\nSegmentos MPEG-TS"]
    VisionOS -- "Fallo total" --> YtDlp["ytdlp.rs + node.rs\n(Fallback)"]
    VisionOS -- "OK" --> StreamBuf["stream.rs: Buffer paralelo\nFIRST=64KiB, BLOCK=256KiB, 4 workers"]
    WebMusic --> StreamBuf
    iOSProd --> StreamBuf
    HLS --> StreamBuf
    YtDlp --> StreamBuf
    FileReader --> Decoder["TrackDecoder (Symphonia / RustyOpus)"]
    StreamBuf --> Decoder
    Decoder --> AudioThread["Hilo Audio (audio.rs)\nTempo -> Norm/Crossfade -> Limiter -> 10-Band EQ -> Log Vol"]
    AudioThread --> Output{"Destino de Salida"}
    Output --> LocalDev["cpal/rodio (WASAPI)"]
    Output --> AirPlay["airplay.rs (ALAC/RTP)"]
    Output --> Cast["chromecast.rs (WAV HTTP)"]
```

---

## 5. Inventario Completo de Funciones

| Función | Ubicación en el código | Estado de verificación |
| :--- | :--- | :--- |
| Inicio rápido, UI `eframe`/`egui`, barra de título custom | `src/main.rs`, `src/ui/titlebar.rs` | `[VERIFICADO EN EJECUCIÓN]` (`01_home.png`, arranque <= 1.7 s) |
| Feed Inicio, chips de estado, scroll infinito | `src/ytm.rs`, `src/ui/pages.rs` | `[VERIFICADO EN EJECUCIÓN]` (`01_home.png`) |
| Explorar (Novedades, Éxitos/Charts, Moods) | `src/ytm.rs`, `src/ui/pages.rs` | `[VERIFICADO EN EJECUCIÓN]` (`02_explore.png`) |
| Búsqueda y resultados (Mejor resultado, Canciones, Artistas) | `src/ytm.rs`, `src/ui/pages.rs` | `[VERIFICADO EN EJECUCIÓN]` (`06_search.png`) |
| Reproducción Opus/AAC vía `VISIONOS` + buffer por bloques | `src/innertube.rs`, `src/stream.rs`, `src/audio.rs` | `[VERIFICADO EN EJECUCIÓN]` (`tour2.log`: `itag 251`, `07_playing.png`) |
| Normalización de volumen + Limitador | `src/audio.rs`, `src/audio/limiter.rs` | `[VERIFICADO EN EJECUCIÓN]` (`tour2.log`: `loudness 3.14 dB, gain 0.697`) |
| Ecualizador de 10 bandas + 10 presets + anti-clipping | `src/audio/eq.rs`, `src/ui/pages.rs` | `[VERIFICADO EN EJECUCIÓN]` (`05c_settings_eq.png`) |
| Cola, Radio/Autoplay, Shuffle, Repeat, Prefetch | `src/ui/queue.rs`, `src/backend.rs` | `[VERIFICADO EN EJECUCIÓN]` (`10_queue_drawer.png`, `tour2.log`) |
| Fondo animado Kawarp (GLSL/WGSL) + 30 temas | `src/shader.rs`, `src/preset.rs`, `assets/themes/` | `[VERIFICADO EN EJECUCIÓN]` (`05d_settings_themes.png`, `08_now_playing.png`) |
| Letras sincronizadas (Turnstile JWT + Better Lyrics SSE + karaoke) | `src/lyrics.rs`, `src/turnstile.rs`, `src/ui/karaoke.rs` | `[VERIFICADO EN EJECUCIÓN]` (`tour3.log`, `08c_lyrics_rendered.png`) |
| Mini Reproductor (`400x112`) y PiP de video | `src/ui/mini.rs` | `[VERIFICADO EN EJECUCIÓN]` (`09_mini_player.png`) |
| Crossfade y Gapless playback | `src/audio.rs` | `[SOLO LEÍDO EN CÓDIGO]` (UI en `05b_settings_playback.png`, DSP leído) |
| SponsorBlock (saltar segmentos no musicales) | `src/sponsorblock.rs` | `[SOLO LEÍDO EN CÓDIGO]` |
| Romanización y Traducción de letras | `src/translate.rs` | `[SOLO LEÍDO EN CÓDIGO]` |
| Login Google/Spotify vía WebView + Credential Manager | `src/login.rs`, `src/webmusic.rs`, `src/vault.rs` | `[SOLO LEÍDO EN CÓDIGO]` (no probado sin cuenta) |
| Escuchar juntos (Jam) + Cloudflare Worker Durable Object | `src/jam.rs`, `src/ui/jam.rs`, `server/src/lib.rs` | `[VERIFICADO EN EJECUCIÓN]` UI (`04_jam.png`); protocolo `[SOLO LEÍDO EN CÓDIGO]` |
| Descargas `.m4a`/`.opus` con carátula y letras | `src/downloads.rs`, `src/m4a.rs`, `src/opus.rs` | `[SOLO LEÍDO EN CÓDIGO]` |
| Bandeja, SMTC/MPRIS, Atajos globales, Proxy, Auto-updater | `src/tray.rs`, `src/media.rs`, `src/hotkeys.rs`, `src/proxy.rs`, `src/update.rs` | `[SOLO LEÍDO EN CÓDIGO]` |
| Importar desde Spotify (TOTP + GraphQL) | `src/transfer/spotify.rs`, `src/transfer/mod.rs` | `[SOLO LEÍDO EN CÓDIGO]` |
| AirPlay, Chromecast, Discord RPC, Last.fm, ListenBrainz, Shazam | `src/airplay.rs`, `src/chromecast.rs`, `src/discord.rs`, `src/lastfm.rs`, `src/listenbrainz.rs`, `src/recognize/` | `[SOLO LEÍDO EN CÓDIGO]` |

---

## 6. Riesgos y Partes Difíciles de Replicar

1. **Resolución de streams de YouTube sin corte a 1 MiB:** YouTube cambia frecuentemente los clientes InnerTube (`VISIONOS`, `IOS_PRODUCER`, `WEB_REMIX` + `jsc` solver + HLS fallback). Requiere mantener paridad exacta de headers, `User-Agent` y solver JS (`rquickjs`).
2. **Parches en `vendor/` (`epaint`, `winit`, `souvlaki`):** El comportamiento exacto de resize/drag en Windows sin congelar video, RTL en `epaint` y controles MPRIS inmediatos dependen de estos 3 forks locales.
3. **Motor de letras karaoke (`src/ui/karaoke.rs`, 4,178 líneas):** Replicar el renderizado por palabra/sílaba, *letter wave*, blur gaussiano de glifos y scroll con curvas `cubic-bezier` sin artifacts visuales en `egui` es altamente complejo.
4. **Cloudflare Turnstile para Better Lyrics API (`src/turnstile.rs`):** Depende de WebView2 en subproceso para obtener el JWT cada 24 h.
5. **Seguridad / Antivirus en Windows durante compilación:** En este entorno, Kaspersky (`avp.exe`) bloqueó `build_script_build.exe` de `encoding_rs` dentro de `target\` local (`os error 5/32`); compilar hacia `CARGO_TARGET_DIR=D:\dev\targets\...` evitó el bloqueo.
6. **AirPlay 2 (SRP + ChaCha20-Poly1305) y Chromecast (TLS + protobuf manual):** Protocolos binarios de red sensibles a latencia y timing.

---

## 7. Plan de Fases Propuesto para Clonar (Pendiente de Aprobación)

Cada fase representa una tarea concreta, atómica y verificable al 100%:

1. **Fase 1 — Esqueleto, `build.rs`, Persistencia y Ventana `eframe`:** Configurar `Cargo.toml` (incluyendo `vendor/`), `build.rs` (iconos, temas, manifiesto `SegmentHeap`), `main.rs`, `vault.rs`, `proxy.rs` y `i18n.rs`. *Verificación:* Compila en release y abre ventana `1200x780` con barra de título custom.
2. **Fase 2 — Motor de Audio (`rodio`/`cpal`) y DSP:** Implementar `audio.rs` (hilo dedicado, `AudioStatus` lock-free), `stream.rs` (descarga paralela por bloques), `eq.rs` (10 bandas), `limiter.rs`, volumen logarítmico, normalización, crossfade y gapless. *Verificación:* Reproduce audio local/HTTP con EQ y normalización activos sin glitches.
3. **Fase 3 — Cliente InnerTube (`ytmapi` + `ytm` + `innertube`) y Navegación Pública:** Implementar scraping de `WEB_REMIX`, `VISIONOS` / `IOS_PRODUCER` / HLS, Home, Explore, Search, Album, Artist, Playlist y Radio. *Verificación:* Navegar y reproducir canciones anónimamente desde búsqueda e inicio.
4. **Fase 4 — UI Principal, Kawarp Shader y Sistema de 30 Temas:** Implementar `theme.rs`, `preset.rs`, `shader.rs` (GLSL + WGSL), `shell.rs`, `pages.rs`, `nowplaying.rs`, `mini.rs` y `queue.rs`. *Verificación:* Renderizado idéntico en los 30 temas y mini reproductor.
5. **Fase 5 — Letras Karaoke, Traducción y SponsorBlock:** Implementar `lyrics.rs`, `turnstile.rs`, `translate.rs`, `ui/karaoke.rs` y `sponsorblock.rs`. *Verificación:* Letras palabra por palabra con relleno karaoke, traducción y salto automático de intros.
6. **Fase 6 — Autenticación WebView, Biblioteca y Descargas:** Implementar `login.rs`, `webmusic.rs`, `jsc.rs`, `downloads.rs` (`m4a.rs`/`opus.rs`) y mutaciones de biblioteca/playlists. *Verificación:* Login Google en subproceso, carga de biblioteca y descarga `.m4a`/`.opus` con carátula.
7. **Fase 7 — Sistema, Jam ("Escuchar juntos") e Integraciones:** Implementar `tray.rs`, `media.rs`, `hotkeys.rs`, `update.rs`, `jam.rs` (+ worker `server/`), `transfer/spotify.rs`, Discord RPC, Last.fm/ListenBrainz, AirPlay/Cast y Recognize. *Verificación:* Sala Jam funcional, controles SMTC/tray y migración desde Spotify.

---

## 8. Capturas Verificadas en Ejecución (`docs/ytm-rs-capturas/`)

Todas las capturas fueron generadas por el binario compilado `release` en ejecución real:
- `01_home.png`, `02_explore.png`, `03_library.png`, `04_jam.png`
- `05_settings.png`, `05b_settings_playback.png`, `05c_settings_eq.png`, `05d_settings_themes.png`
- `06_search.png`, `07_playing.png`, `08_now_playing.png`, `08b_now_playing_lyrics.png`, `08c_lyrics_rendered.png`
- `09_mini_player.png`, `10_queue_drawer.png`
