import type { Lang } from './types';

export const COPY: Record<
  Lang,
  {
    nav: {
      pc: string;
      mobile: string;
      features: string;
      lyrics: string;
      gallery: string;
      engine: string;
      faq: string;
      jamWeb: string;
      download: string;
    };
    pc: {
      chipSuffix: string;
      chipMore: string;
      heroLine1: string[];
      heroLine2: string[];
      heroSub: string;
      heroPrimaryCta: string;
      heroSecondaryCta: string;
      heroMeta: string;
      stats: { num: string; unit: string; label: string }[];
      featEyebrow: string;
      featTitle: string;
      featLede: string;
      rows: {
        eyebrow: string;
        title: string;
        desc: string;
        bullets: string[];
        img: string;
        alt: string;
      }[];
      bento: { title: string; desc: string }[];
      themesEyebrow: string;
      themesTitle: string;
      themesLede: string;
      showcaseEyebrow: string;
      showcaseTitle: string;
      showcaseTabs: { label: string; img: string; alt: string }[];
      engEyebrow: string;
      engTitle: string;
      engLede: string;
      engNodesLeft: { title: string; sub: string }[];
      engNodesRight: { title: string; sub: string }[];
      dlTitle: string;
      dlSub: string;
      dlWinBtn: string;
      dlPortableBtn: string;
      dlUnixBtn: string;
      dlReleasesBtn: string;
      dlShaLabel: string;
      dlBuildTitle: string;
      faq: { q: string; a: string }[];
    };
    mobile: {
      chipSuffix: string;
      heroLine1: string[];
      heroLine2: string[];
      heroSub: string;
      heroPrimaryCta: string;
      heroObtainiumCta: string;
      heroMeta: string;
      iosBadge: string;
      iosTitle: string;
      iosDesc: string;
      stats: { num: string; unit: string; label: string }[];
      featEyebrow: string;
      featTitle: string;
      featLede: string;
      rows: {
        eyebrow: string;
        title: string;
        desc: string;
        bullets: string[];
        img: string;
        alt: string;
      }[];
      showcaseTabs: { label: string; img: string; alt: string }[];
      dlTitle: string;
      dlSub: string;
      dlApkBtn: string;
      dlObtainiumBtn: string;
      dlReleasesBtn: string;
      dlShaLabel: string;
      dlBuildTitle: string;
      faq: { q: string; a: string }[];
    };
    lyrics: {
      eyebrow: string;
      title: string;
      lede: string;
      badge: string;
      transBtn: string;
      themes: { id: string; accent?: string; name: string; desc: string }[];
    };
    jamModal: {
      title: string;
      desc: string;
      placeholder: string;
      createBtn: string;
      copyBtn: string;
      copied: string;
      close: string;
      hint: string;
    };
    common: {
      copy: string;
      copied: string;
      footerSub: string;
      footerFine: string;
      allReleases: string;
    };
  }
> = {
  es: {
    nav: {
      pc: 'PC',
      mobile: 'Android / iOS',
      features: 'Funciones',
      lyrics: 'Letras',
      gallery: 'Galería',
      engine: 'Bajo el capó',
      faq: 'FAQ',
      jamWeb: 'JAM Web',
      download: 'Descargar',
    },
    pc: {
      chipSuffix: 'disponible para PC',
      chipMore: 'Novedades →',
      heroLine1: ['Tu', 'música', 'en', 'escritorio,'],
      heroLine2: ['sin', 'el', 'navegador.'],
      heroSub:
        'SONDA Desktop es un cliente nativo de música para Windows, Linux y macOS construido en Rust. Letras sincronizadas en tiempo real, ecualizador de 10 bandas, temas dinámicos y sesiones Jam sin consumir memoria de un navegador.',
      heroPrimaryCta: 'Descargar para Windows (.exe)',
      heroSecondaryCta: 'Ver en GitHub',
      heroMeta: 'Libre y código abierto · GPL-3.0 · Windows · Linux · macOS',
      stats: [
        { num: '100%', unit: 'Nativo', label: 'Motor en Rust sin navegador oculto' },
        { num: '10', unit: 'bandas', label: 'Ecualizador + anti-clipping' },
        { num: '0', unit: 'anuncios', label: 'Privacidad y código abierto GPL-3.0' },
        { num: '3', unit: 'sistemas', label: 'Windows, Linux y macOS' },
      ],
      featEyebrow: 'SONDA Desktop',
      featTitle: 'Diseñado para sonar limpio y responder al instante.',
      featLede:
        'Olvida las pestañas pesadas. SONDA en PC combina reproducción nativa de baja latencia, paleta dinámica SondaAurora, letras karaoke y salas Jam compartidas.',
      rows: [
        {
          eyebrow: 'Interfaz y reproducción',
          title: 'Carátulas vivas, cola persistente y búsqueda instantánea',
          desc: 'Explora tu inicio, recomendaciones y álbumes en una interfaz oscura fluida con contraste cuidado y transiciones suaves.',
          bullets: [
            'Paleta dinámica SondaAurora adaptada a cada carátula.',
            'Control completo por atajos de teclado y teclas multimedia.',
            'Instalador nativo para Windows (.exe) y versión portátil (.zip).',
          ],
          img: './desktop/capturas/04_sonda_playing.png',
          alt: 'Reproductor en curso de SONDA Desktop',
        },
        {
          eyebrow: 'Sesiones Jam y ecualizador',
          title: 'Escucha sincronizada en grupo y ajuste de audio preciso',
          desc: 'Crea o únete a una sala Jam entre escritorio y móvil en segundos, y afina el sonido con ecualización de 10 bandas y presets.',
          bullets: [
            'Salas Jam en tiempo real compatibles entre SONDA Desktop y SONDA Mobile.',
            'Ecualizador de 10 bandas integrado sin extensiones externas.',
            'Letras sincronizadas con desplazamiento suave y traducción.',
          ],
          img: './desktop/capturas/01_sonda_jam.png',
          alt: 'Sesiones Jam en SONDA Desktop',
        },
      ],
      bento: [
        {
          title: 'Audio nativo en Rust',
          desc: 'Decodificación rápida, bajo uso de RAM y reproducción continua sin bloqueos de interfaz.',
        },
        {
          title: 'Temas dinámicos y desenfoque',
          desc: 'Personaliza el reproductor con estilos visuales adaptativos, brillo neón y fondos ambientales.',
        },
        {
          title: 'Compatible con JAM Web',
          desc: 'Comparte un código de sala para que cualquiera añada pistas y escuche al mismo tiempo.',
        },
        {
          title: 'Código abierto GPL-3.0',
          desc: 'Sin rastreadores ni telemetría. Compilable desde el código fuente en desktop/.',
        },
      ],
      themesEyebrow: 'Galería 3D y Temas',
      themesTitle: 'Vistas inmersivas, renderizadas de forma nativa.',
      themesLede:
        'Explora los estilos visuales, paneles de letras y vistas de reproducción de SONDA en una cuadrícula en perspectiva con difuminado radial.',
      showcaseEyebrow: 'Capturas de PC',
      showcaseTitle: 'Cada pantalla de SONDA Desktop.',
      showcaseTabs: [
        { label: 'Inicio', img: './desktop/capturas/10_sonda_sidebar_white_logo.png', alt: 'Inicio de SONDA Desktop' },
        { label: 'Reproductor', img: './desktop/capturas/04_sonda_playing.png', alt: 'Reproductor de SONDA Desktop' },
        { label: 'Letras', img: './desktop/capturas/13_sonda_lyrics.png', alt: 'Letras sincronizadas en SONDA Desktop' },
        { label: 'Ecualizador', img: './desktop/capturas/12_sonda_eq.png', alt: 'Ecualizador de SONDA Desktop' },
        { label: 'Sesiones Jam', img: './desktop/capturas/01_sonda_jam.png', alt: 'Sesiones Jam en SONDA Desktop' },
        { label: 'Acerca de', img: './desktop/capturas/11_sonda_about_clean.png', alt: 'Acerca de SONDA Desktop' },
      ],
      engEyebrow: 'Bajo el capó',
      engTitle: 'Arquitectura limpia de escritorio.',
      engLede:
        'Cada módulo de SONDA Desktop corre de forma nativa para mantener el arranque inmediato y la latencia al mínimo.',
      engNodesLeft: [
        { title: 'Núcleo Rust', sub: 'Rendimiento nativo y memoria segura' },
        { title: 'Audio Engine', sub: 'Reproducción directa + EQ 10 bandas' },
        { title: 'SondaAurora', sub: 'Paletas dinámicas y desenfoque GPU' },
      ],
      engNodesRight: [
        { title: 'LRCLib Sync', sub: 'Letras karaoke y traducción' },
        { title: 'Jam Sync', sub: 'Salas en tiempo real' },
        { title: 'Caché Local', sub: 'Cola persistente y acceso rápido' },
      ],
      dlTitle: 'Descarga SONDA para PC',
      dlSub: 'Elige el instalador para tu sistema operativo o compílalo desde el código fuente.',
      dlWinBtn: 'Windows x64 (.exe)',
      dlPortableBtn: 'Windows Portable (.zip)',
      dlUnixBtn: 'Linux · macOS (Releases)',
      dlReleasesBtn: 'Ver lanzamientos',
      dlShaLabel: 'SHA-256 Windows (.exe):',
      dlBuildTitle: 'Compilar SONDA Desktop desde el código fuente (Rust)',
      faq: [
        {
          q: '¿SONDA Desktop usa Electron o un navegador incrustado?',
          a: 'No. El núcleo de escritorio está construido en Rust para ofrecer arranque rápido y un consumo mínimo de memoria frente a clientes web.',
        },
        {
          q: '¿Cómo funcionan las sesiones Jam entre PC y Android?',
          a: 'Desde la pestaña Jam obtienes un código o enlace de sala. Quienes se unan desde SONDA Desktop, SONDA Android o JAM Web escucharán la cola en sincronía.',
        },
        {
          q: '¿Dónde descargo la versión para Linux o macOS?',
          a: 'Puedes acceder a todos los paquetes publicados y notas de versión directamente en GitHub Releases.',
        },
      ],
    },
    mobile: {
      chipSuffix: 'disponible para Android',
      heroLine1: ['Tu', 'música', 'en', 'Android,'],
      heroLine2: ['fluida', 'y', 'nativa.'],
      heroSub:
        'SONDA Mobile está escrito al 100 % en Kotlin, Jetpack Compose y Media3 ExoPlayer. Letras karaoke palabra por palabra, ecualizador de 10 bandas, modo horizontal panorámico y sesiones Jam en un APK ligero.',
      heroPrimaryCta: 'Descargar APK',
      heroObtainiumCta: 'Instalar con Obtainium',
      heroMeta: 'Libre y código abierto · GPL-3.0 · Android 8.0+ (API 26–35)',
      iosBadge: 'iOS — Próximamente',
      iosTitle: 'Soporte para iOS en camino',
      iosDesc:
        'Actualmente la versión móvil oficial está disponible para Android 8.0+. La edición nativa para iOS se encuentra planificada como próximo hito.',
      stats: [
        { num: '5.5', unit: 'MB', label: 'APK optimizado con R8' },
        { num: '0', unit: 'WebView', label: 'Interfaz 100 % Jetpack Compose' },
        { num: '10', unit: 'bandas', label: 'Ecualizador + anti-clipping' },
        { num: '26+', unit: 'API', label: 'Compatible de Android 8.0 a 15' },
      ],
      featEyebrow: 'SONDA Mobile',
      featTitle: 'Pensado para el pulgar y el modo horizontal.',
      featLede:
        'Arranque instantáneo, bajo consumo de batería y diseño adaptativo de borde a borde incluso detrás del recorte de cámara.',
      rows: [
        {
          eyebrow: 'Inicio y navegación',
          title: 'Selecciones rápidas y mezclas al instante',
          desc: 'Explora filtros por estado de ánimo, álbumes y biblioteca sin esperar a que cargue una vista web.',
          bullets: [
            'Motor Media3 ExoPlayer con SeekParameters.EXACT y cola persistente.',
            'Paleta dinámica SondaAurora extraída de cada carátula.',
            'Modo horizontal panorámico detrás de displayCutout.',
          ],
          img: './media/01-home.png',
          alt: 'Pantalla de inicio en SONDA Mobile',
        },
        {
          eyebrow: 'Offline, pódcasts y Jam',
          title: 'Descargas locales y escucha sincronizada',
          desc: 'Guarda pistas para escuchar sin conexión, disfruta pódcasts con saltos de -15s / +30s y comparte sesiones Jam.',
          bullets: [
            'Sesiones Jam compatibles con SONDA Desktop y JAM Web.',
            'Tarjetas visuales de letras listas para compartir.',
            'Actualizador integrado conectado a GitHub Releases.',
          ],
          img: './media/06-library.png',
          alt: 'Biblioteca y descargas en SONDA Mobile',
        },
      ],
      showcaseTabs: [
        { label: 'Demo en vivo', img: './media/navigation.gif', alt: 'Navegación en vivo en SONDA Mobile' },
        { label: '4 Vistas clave', img: './media/screenshots-showcase.png', alt: 'Cuatro vistas de SONDA Mobile' },
        { label: 'Inicio', img: './media/01-home.png', alt: 'Inicio en SONDA Mobile' },
        { label: 'Explorar', img: './media/05-explore.png', alt: 'Explorar en SONDA Mobile' },
        { label: 'Biblioteca', img: './media/06-library.png', alt: 'Biblioteca en SONDA Mobile' },
      ],
      dlTitle: 'Descarga SONDA para Android',
      dlSub: 'APK universal firmado para Android 8.0 o superior. iOS disponible próximamente.',
      dlApkBtn: 'Descargar APK',
      dlObtainiumBtn: 'Añadir a Obtainium',
      dlReleasesBtn: 'GitHub Releases',
      dlShaLabel: 'SHA-256 Android (.apk):',
      dlBuildTitle: 'Compilar SONDA Android desde el código fuente (JDK 17 + Android SDK)',
      faq: [
        {
          q: '¿Por qué aparece un aviso de Play Protect la primera vez?',
          a: 'Es el aviso estándar de Android para apps instaladas fuera de Play Store. Puedes verificar el SHA-256 oficial publicado en esta página.',
        },
        {
          q: '¿Habrá versión para iOS?',
          a: 'Sí, el módulo de iOS figura como Próximamente en la hoja de ruta de SONDA.',
        },
      ],
    },
    lyrics: {
      eyebrow: 'Letras sincronizadas',
      title: 'Letras que siguen tu ritmo.',
      lede: 'Obtención automática con resaltado palabra por palabra, traducción integrada y ajuste fino de desfase.',
      badge: 'Vista previa interactiva · LRCLib',
      transBtn: 'Traducción',
      themes: [
        { id: 'apple', name: 'Aurora Glass', desc: 'Desenfoque y enfoque suave' },
        { id: 'glow', name: 'Lyric Glow', desc: 'Brillo neón cian' },
        { id: 'burn', name: 'Burn', desc: 'Barrido cálido ámbar' },
        { id: 'karaoke', name: 'Karaoke', desc: 'Contraste por opacidad' },
        { id: 'spotlight', name: 'Spotlight', desc: 'Foco central limpio' },
        { id: 'apple', accent: '#19e6d2', name: 'SondaAurora', desc: 'Paleta de carátula' },
      ],
    },
    jamModal: {
      title: 'JAM Web — Escucha compartida',
      desc: 'Únete a una sesión Jam activa de SONDA ingresando el código de sala o generando un enlace compartible.',
      placeholder: 'Código de sala (ej. SONDA-402)',
      createBtn: 'Generar enlace de sala',
      copyBtn: 'Copiar enlace',
      copied: '¡Enlace copiado!',
      close: 'Cerrar',
      hint: 'Compatible en tiempo real con SONDA Desktop y SONDA Mobile.',
    },
    common: {
      copy: 'Copiar',
      copied: '¡Copiado!',
      footerSub: 'Cliente nativo de música para PC y Android',
      footerFine: 'Proyecto independiente de código abierto bajo licencia GNU GPL-3.0.',
      allReleases: 'GitHub Releases',
    },
  },
  en: {
    nav: {
      pc: 'PC',
      mobile: 'Android / iOS',
      features: 'Features',
      lyrics: 'Lyrics',
      gallery: 'Gallery',
      engine: 'Under the hood',
      faq: 'FAQ',
      jamWeb: 'JAM Web',
      download: 'Download',
    },
    pc: {
      chipSuffix: 'available for PC',
      chipMore: 'Release notes →',
      heroLine1: ['Your', 'music', 'on', 'desktop,'],
      heroLine2: ['without', 'the', 'browser.'],
      heroSub:
        'SONDA Desktop is a native music client for Windows, Linux, and macOS built in Rust. Real-time synced lyrics, a 10-band equalizer, dynamic themes, and Jam sessions with zero browser overhead.',
      heroPrimaryCta: 'Download for Windows (.exe)',
      heroSecondaryCta: 'View on GitHub',
      heroMeta: 'Free & open source · GPL-3.0 · Windows · Linux · macOS',
      stats: [
        { num: '100%', unit: 'Native', label: 'Rust engine with zero hidden browser' },
        { num: '10', unit: 'bands', label: 'Equalizer + anti-clipping' },
        { num: '0', unit: 'ads', label: 'Privacy-first GNU GPL-3.0' },
        { num: '3', unit: 'OSes', label: 'Windows, Linux, and macOS' },
      ],
      featEyebrow: 'SONDA Desktop',
      featTitle: 'Built to sound clean and respond instantly.',
      featLede:
        'Skip heavy browser tabs. SONDA on PC pairs native low-latency playback with SondaAurora dynamic palettes, karaoke lyrics, and shared Jam rooms.',
      rows: [
        {
          eyebrow: 'Interface & playback',
          title: 'Living artwork, persistent queue, and instant search',
          desc: 'Browse home picks, mixes, and albums inside a smooth dark interface with balanced contrast and responsive controls.',
          bullets: [
            'SondaAurora dynamic palette adapted to every album cover.',
            'Keyboard shortcuts and system media key support.',
            'Native Windows installer (.exe) and portable archive (.zip).',
          ],
          img: './desktop/capturas/04_sonda_playing.png',
          alt: 'SONDA Desktop now playing view',
        },
        {
          eyebrow: 'Jam sessions & equalizer',
          title: 'Synced group listening and precision audio tuning',
          desc: 'Start or join a Jam room across desktop and mobile in seconds, and shape your sound with a 10-band equalizer.',
          bullets: [
            'Real-time Jam rooms shared across SONDA Desktop and SONDA Mobile.',
            'Built-in 10-band equalizer with presets and no external plugins.',
            'Synced lyrics with smooth scrolling and inline translations.',
          ],
          img: './desktop/capturas/01_sonda_jam.png',
          alt: 'SONDA Desktop Jam sessions',
        },
      ],
      bento: [
        {
          title: 'Native Rust audio',
          desc: 'Fast decoding, low memory footprint, and gapless playback without UI stalls.',
        },
        {
          title: 'Dynamic themes & blur',
          desc: 'Customize the player with adaptive visual styles, glow accents, and ambient backdrops.',
        },
        {
          title: 'JAM Web ready',
          desc: 'Share a room code so friends can queue tracks and listen in lockstep.',
        },
        {
          title: 'Open source GPL-3.0',
          desc: 'No trackers or telemetry. Build directly from source in desktop/.',
        },
      ],
      themesEyebrow: '3D Gallery & Themes',
      themesTitle: 'Immersive views, rendered natively.',
      themesLede:
        'Explore SONDA visual styles, lyrics layouts, and playback views inside a 3D perspective grid with radial edge fade.',
      showcaseEyebrow: 'PC Screenshots',
      showcaseTitle: 'Every screen in SONDA Desktop.',
      showcaseTabs: [
        { label: 'Home', img: './desktop/capturas/10_sonda_sidebar_white_logo.png', alt: 'SONDA Desktop Home' },
        { label: 'Player', img: './desktop/capturas/04_sonda_playing.png', alt: 'SONDA Desktop Player' },
        { label: 'Lyrics', img: './desktop/capturas/13_sonda_lyrics.png', alt: 'SONDA Desktop Synced Lyrics' },
        { label: 'Equalizer', img: './desktop/capturas/12_sonda_eq.png', alt: 'SONDA Desktop Equalizer' },
        { label: 'Jam Sessions', img: './desktop/capturas/01_sonda_jam.png', alt: 'SONDA Desktop Jam Sessions' },
        { label: 'About', img: './desktop/capturas/11_sonda_about_clean.png', alt: 'About SONDA Desktop' },
      ],
      engEyebrow: 'Under the hood',
      engTitle: 'Clean desktop architecture.',
      engLede:
        'Every SONDA Desktop module runs natively for instant startup and minimal latency.',
      engNodesLeft: [
        { title: 'Rust Core', sub: 'Native speed and memory safety' },
        { title: 'Audio Engine', sub: 'Direct playback + 10-band EQ' },
        { title: 'SondaAurora', sub: 'Dynamic palettes & GPU blur' },
      ],
      engNodesRight: [
        { title: 'LRCLib Sync', sub: 'Karaoke lyrics + translation' },
        { title: 'Jam Sync', sub: 'Real-time shared rooms' },
        { title: 'Local Cache', sub: 'Persistent queue & fast access' },
      ],
      dlTitle: 'Download SONDA for PC',
      dlSub: 'Pick the installer for your operating system or build from source.',
      dlWinBtn: 'Windows x64 (.exe)',
      dlPortableBtn: 'Windows Portable (.zip)',
      dlUnixBtn: 'Linux · macOS (Releases)',
      dlReleasesBtn: 'View releases',
      dlShaLabel: 'Windows (.exe) SHA-256:',
      dlBuildTitle: 'Build SONDA Desktop from source (Rust)',
      faq: [
        {
          q: 'Does SONDA Desktop use Electron or an embedded browser?',
          a: 'No. The desktop app is built in Rust for fast startup and minimal memory usage compared to web wrappers.',
        },
        {
          q: 'How do Jam sessions work between PC and Android?',
          a: 'Open the Jam tab to get a room code or link. Anyone joining from SONDA Desktop, SONDA Android, or JAM Web listens in sync.',
        },
        {
          q: 'Where can I get Linux or macOS builds?',
          a: 'All published packages and release notes are available on GitHub Releases.',
        },
      ],
    },
    mobile: {
      chipSuffix: 'available for Android',
      heroLine1: ['Your', 'music', 'on', 'Android,'],
      heroLine2: ['fluid', 'and', 'native.'],
      heroSub:
        'SONDA Mobile is built 100% in Kotlin, Jetpack Compose, and Media3 ExoPlayer. Word-by-word karaoke lyrics, a 10-band equalizer, landscape cutout layout, and Jam sessions in a compact APK.',
      heroPrimaryCta: 'Download APK',
      heroObtainiumCta: 'Install via Obtainium',
      heroMeta: 'Free & open source · GPL-3.0 · Android 8.0+ (API 26–35)',
      iosBadge: 'iOS — Coming soon',
      iosTitle: 'iOS support on the roadmap',
      iosDesc:
        'The official mobile release is currently available for Android 8.0+. A native iOS edition is planned next.',
      stats: [
        { num: '5.5', unit: 'MB', label: 'R8-optimized release APK' },
        { num: '0', unit: 'WebView', label: '100% Jetpack Compose UI' },
        { num: '10', unit: 'bands', label: 'Equalizer + anti-clipping' },
        { num: '26+', unit: 'API', label: 'Supports Android 8.0 to 15' },
      ],
      featEyebrow: 'SONDA Mobile',
      featTitle: 'Designed for one-handed use and landscape mode.',
      featLede:
        'Instant startup, low battery drain, and edge-to-edge layout behind display cutouts.',
      rows: [
        {
          eyebrow: 'Home & navigation',
          title: 'Quick picks and instant mixes',
          desc: 'Browse mood filters, albums, and your library without waiting for a web wrapper.',
          bullets: [
            'Media3 ExoPlayer with SeekParameters.EXACT and persistent queue.',
            'SondaAurora dynamic palette extracted from cover art.',
            'Edge-to-edge landscape layout behind displayCutout.',
          ],
          img: './media/01-home.png',
          alt: 'SONDA Mobile home screen',
        },
        {
          eyebrow: 'Offline, podcasts & Jam',
          title: 'Local downloads and synced listening',
          desc: 'Save tracks for offline playback, enjoy podcasts with -15s / +30s skips, and share Jam rooms.',
          bullets: [
            'Jam sessions compatible with SONDA Desktop and JAM Web.',
            'Shareable lyric cards styled with track artwork.',
            'Built-in updater connected to GitHub Releases.',
          ],
          img: './media/06-library.png',
          alt: 'SONDA Mobile library screen',
        },
      ],
      showcaseTabs: [
        { label: 'Live demo', img: './media/navigation.gif', alt: 'SONDA Mobile live navigation' },
        { label: '4 Key views', img: './media/screenshots-showcase.png', alt: 'SONDA Mobile four key views' },
        { label: 'Home', img: './media/01-home.png', alt: 'SONDA Mobile Home' },
        { label: 'Explore', img: './media/05-explore.png', alt: 'SONDA Mobile Explore' },
        { label: 'Library', img: './media/06-library.png', alt: 'SONDA Mobile Library' },
      ],
      dlTitle: 'Download SONDA for Android',
      dlSub: 'Universal signed APK for Android 8.0+. iOS edition coming soon.',
      dlApkBtn: 'Download APK',
      dlObtainiumBtn: 'Add to Obtainium',
      dlReleasesBtn: 'GitHub Releases',
      dlShaLabel: 'Android (.apk) SHA-256:',
      dlBuildTitle: 'Build SONDA Android from source (JDK 17 + Android SDK)',
      faq: [
        {
          q: 'Why does Play Protect show a prompt on first install?',
          a: 'That is standard Android behavior for apps installed outside the Play Store. You can verify the official SHA-256 listed here.',
        },
        {
          q: 'Will there be an iOS version?',
          a: 'Yes, iOS is marked as Coming soon on the SONDA roadmap.',
        },
      ],
    },
    lyrics: {
      eyebrow: 'Synced lyrics',
      title: 'Lyrics that move with your beat.',
      lede: 'Automatic retrieval with word-by-word fill, inline translation, and fine timing offset.',
      badge: 'Interactive preview · LRCLib',
      transBtn: 'Translation',
      themes: [
        { id: 'apple', name: 'Aurora Glass', desc: 'Soft blur and focus' },
        { id: 'glow', name: 'Lyric Glow', desc: 'Cyan neon glow' },
        { id: 'burn', name: 'Burn', desc: 'Warm amber sweep' },
        { id: 'karaoke', name: 'Karaoke', desc: 'Opacity contrast' },
        { id: 'spotlight', name: 'Spotlight', desc: 'Clean center focus' },
        { id: 'apple', accent: '#19e6d2', name: 'SondaAurora', desc: 'Cover art palette' },
      ],
    },
    jamModal: {
      title: 'JAM Web — Shared listening',
      desc: 'Join an active SONDA Jam session by entering a room code or generating a shareable room link.',
      placeholder: 'Room code (e.g. SONDA-402)',
      createBtn: 'Generate room link',
      copyBtn: 'Copy link',
      copied: 'Link copied!',
      close: 'Close',
      hint: 'Real-time compatible with SONDA Desktop and SONDA Mobile.',
    },
    common: {
      copy: 'Copy',
      copied: 'Copied!',
      footerSub: 'Native music client for PC & Android',
      footerFine: 'Independent open-source project under the GNU GPL-3.0 license.',
      allReleases: 'GitHub Releases',
    },
  },
};
