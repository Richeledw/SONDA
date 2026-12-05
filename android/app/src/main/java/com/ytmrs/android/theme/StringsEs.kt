package com.ytmrs.android.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

data class AppLocaleBundle(
    val navHome: String,
    val navExplore: String,
    val navLibrary: String,
    val navListenTogether: String,
    val settingsTitle: String,
    val searchHint: String,
    val loading: String,
    val loadFailed: String,
    val tryAgain: String,
    val noResults: String,
    val refresh: String,
    val nothingPlaying: String,
    val nowPlaying: String,
    val play: String,
    val pause: String,
    val previous: String,
    val next: String,
    val shuffle: String,
    val repeat: String,
    val like: String,
    val dislike: String,
    val queue: String,
    val upNext: String,
    val clearQueue: String,
    val emptyQueue: String,
    val lyrics: String,
    val artwork: String,
    val loadingLyrics: String,
    val noLyrics: String,
    val lyricsUnsynced: String,
    val resumeAutoscroll: String,
    val shufflePlay: String,
    val topSongs: String,
    val albumsSingles: String,
    val similarArtists: String,
    val navNewReleases: String,
    val navNewReleasesForYou: String,
    val navTopSongs: String,
    val navCharts: String,
    val librarySignInHint: String,
    val signInGoogle: String,
    val signOut: String,
    val notSignedIn: String,
    val signedInAs: String,
    val libraryEmpty: String,
    val jamIntro: String,
    val phase2Hint: String,
)

/**
 * Cadenas localizadas de SONDA reactivas en tiempo real para los 8 idiomas soportados + Sistema.
 */
object StringsEs {
    private val ES = AppLocaleBundle(
        navHome = "Inicio",
        navExplore = "Explorar",
        navLibrary = "Biblioteca",
        navListenTogether = "Jam",
        settingsTitle = "Ajustes",
        searchHint = "Busca canciones, álbumes y artistas",
        loading = "Cargando…",
        loadFailed = "No se pudo cargar esta página",
        tryAgain = "Reintentar",
        noResults = "No hay resultados",
        refresh = "Actualizar",
        nothingPlaying = "No se está reproduciendo nada",
        nowPlaying = "Reproducción en curso",
        play = "Reproducir",
        pause = "Pausar",
        previous = "Anterior",
        next = "Siguiente",
        shuffle = "Aleatorio",
        repeat = "Repetir",
        like = "Me gusta",
        dislike = "No me gusta esta canción",
        queue = "Cola",
        upNext = "A continuación",
        clearQueue = "Vaciar cola",
        emptyQueue = "La cola está vacía",
        lyrics = "Letras",
        artwork = "Carátula",
        loadingLyrics = "Cargando la letra…",
        noLyrics = "No hay letra para esta canción",
        lyricsUnsynced = "La letra no está sincronizada",
        resumeAutoscroll = "Reanudar desplazamiento automático",
        shufflePlay = "Reproducir en aleatorio",
        topSongs = "Canciones destacadas",
        albumsSingles = "Álbumes y sencillos",
        similarArtists = "También te puede gustar",
        navNewReleases = "Novedades populares",
        navNewReleasesForYou = "Novedades para ti",
        navTopSongs = "Canciones destacadas",
        navCharts = "Éxitos",
        librarySignInHint = "Inicia sesión para ver tus listas, canciones que te gustan e historial.",
        signInGoogle = "Iniciar sesión con Google",
        signOut = "Cerrar sesión",
        notSignedIn = "Sin iniciar sesión",
        signedInAs = "Sesión iniciada",
        libraryEmpty = "No hay elementos en esta sección",
        jamIntro = "Crea una sesión para escuchar música a la vez con tus amigos y compartir la cola.",
        phase2Hint = "Próximamente",
    )

    private val EN = AppLocaleBundle(
        navHome = "Home",
        navExplore = "Explore",
        navLibrary = "Library",
        navListenTogether = "Jam",
        settingsTitle = "Settings",
        searchHint = "Search songs, albums and artists",
        loading = "Loading…",
        loadFailed = "Couldn't load this page",
        tryAgain = "Try again",
        noResults = "No results",
        refresh = "Refresh",
        nothingPlaying = "Nothing playing",
        nowPlaying = "Now playing",
        play = "Play",
        pause = "Pause",
        previous = "Previous",
        next = "Next",
        shuffle = "Shuffle",
        repeat = "Repeat",
        like = "Like",
        dislike = "Dislike this song",
        queue = "Queue",
        upNext = "Up next",
        clearQueue = "Clear queue",
        emptyQueue = "Queue is empty",
        lyrics = "Lyrics",
        artwork = "Artwork",
        loadingLyrics = "Loading lyrics…",
        noLyrics = "No lyrics for this song",
        lyricsUnsynced = "Lyrics are not synced",
        resumeAutoscroll = "Resume auto-scroll",
        shufflePlay = "Shuffle play",
        topSongs = "Top songs",
        albumsSingles = "Albums & singles",
        similarArtists = "Fans might also like",
        navNewReleases = "New releases",
        navNewReleasesForYou = "New releases for you",
        navTopSongs = "Top songs",
        navCharts = "Charts",
        librarySignInHint = "Sign in to see your playlists, liked songs and history.",
        signInGoogle = "Sign in with Google",
        signOut = "Sign out",
        notSignedIn = "Not signed in",
        signedInAs = "Signed in",
        libraryEmpty = "Nothing here yet",
        jamIntro = "Start a session to listen together with friends and share the queue.",
        phase2Hint = "Coming soon",
    )

    private val DE = AppLocaleBundle(
        navHome = "Start",
        navExplore = "Entdecken",
        navLibrary = "Bibliothek",
        navListenTogether = "Jam",
        settingsTitle = "Einstellungen",
        searchHint = "Songs, Alben und Künstler suchen",
        loading = "Wird geladen…",
        loadFailed = "Seite konnte nicht geladen werden",
        tryAgain = "Erneut versuchen",
        noResults = "Keine Ergebnisse",
        refresh = "Aktualisieren",
        nothingPlaying = "Nichts wird abgespielt",
        nowPlaying = "Aktuelle Wiedergabe",
        play = "Abspielen",
        pause = "Pause",
        previous = "Zurück",
        next = "Weiter",
        shuffle = "Zufall",
        repeat = "Wiederholen",
        like = "Gefällt mir",
        dislike = "Mag ich nicht",
        queue = "Warteschlange",
        upNext = "Als Nächstes",
        clearQueue = "Leeren",
        emptyQueue = "Warteschlange ist leer",
        lyrics = "Songtext",
        artwork = "Cover",
        loadingLyrics = "Songtext wird geladen…",
        noLyrics = "Kein Songtext verfügbar",
        lyricsUnsynced = "Songtext ist nicht synchronisiert",
        resumeAutoscroll = "Auto-Scroll fortsetzen",
        shufflePlay = "Zufallswiedergabe",
        topSongs = "Top-Songs",
        albumsSingles = "Alben & Singles",
        similarArtists = "Ähnliche Künstler",
        navNewReleases = "Neuerscheinungen",
        navNewReleasesForYou = "Neu für dich",
        navTopSongs = "Top-Songs",
        navCharts = "Charts",
        librarySignInHint = "Melde dich an, um Playlists, Likes und Verlauf zu sehen.",
        signInGoogle = "Mit Google anmelden",
        signOut = "Abmelden",
        notSignedIn = "Nicht angemeldet",
        signedInAs = "Angemeldet",
        libraryEmpty = "Noch keine Einträge",
        jamIntro = "Starte eine Sitzung, um gemeinsam mit Freunden zu hören.",
        phase2Hint = "Demnächst",
    )

    private val JA = AppLocaleBundle(
        navHome = "ホーム",
        navExplore = "探索",
        navLibrary = "ライブラリ",
        navListenTogether = "Jam",
        settingsTitle = "設定",
        searchHint = "曲、アルバム、アーティストを検索",
        loading = "読み込み中…",
        loadFailed = "ページを読み込めませんでした",
        tryAgain = "再試行",
        noResults = "結果がありません",
        refresh = "更新",
        nothingPlaying = "再生していません",
        nowPlaying = "再生中",
        play = "再生",
        pause = "一時停止",
        previous = "前へ",
        next = "次へ",
        shuffle = "シャッフル",
        repeat = "リピート",
        like = "高評価",
        dislike = "低評価",
        queue = "キュー",
        upNext = "次の曲",
        clearQueue = "キューを空にする",
        emptyQueue = "キューは空です",
        lyrics = "歌詞",
        artwork = "アートワーク",
        loadingLyrics = "歌詞を読み込み中…",
        noLyrics = "この曲の歌詞はありません",
        lyricsUnsynced = "同期された歌詞ではありません",
        resumeAutoscroll = "自動スクロールを再開",
        shufflePlay = "シャッフル再生",
        topSongs = "人気の曲",
        albumsSingles = "アルバムとシングル",
        similarArtists = "関連アーティスト",
        navNewReleases = "新着リリース",
        navNewReleasesForYou = "おすすめの新着",
        navTopSongs = "人気の曲",
        navCharts = "チャート",
        librarySignInHint = "ログインするとプレイリストや履歴を表示できます。",
        signInGoogle = "Googleでログイン",
        signOut = "ログアウト",
        notSignedIn = "未ログイン",
        signedInAs = "ログイン済み",
        libraryEmpty = "項目がありません",
        jamIntro = "友達と一緒に音楽を聴くセッションを開始します。",
        phase2Hint = "近日公開",
    )

    private val FR = AppLocaleBundle(
        navHome = "Accueil",
        navExplore = "Explorer",
        navLibrary = "Bibliothèque",
        navListenTogether = "Jam",
        settingsTitle = "Paramètres",
        searchHint = "Rechercher titres, albums et artistes",
        loading = "Chargement…",
        loadFailed = "Impossible de charger cette page",
        tryAgain = "Réessayer",
        noResults = "Aucun résultat",
        refresh = "Actualiser",
        nothingPlaying = "Aucune lecture en cours",
        nowPlaying = "Lecture en cours",
        play = "Lire",
        pause = "Pause",
        previous = "Précédent",
        next = "Suivant",
        shuffle = "Aléatoire",
        repeat = "Répéter",
        like = "J'aime",
        dislike = "Je n'aime pas",
        queue = "File d'attente",
        upNext = "À suivre",
        clearQueue = "Vider",
        emptyQueue = "La file est vide",
        lyrics = "Paroles",
        artwork = "Pochette",
        loadingLyrics = "Chargement des paroles…",
        noLyrics = "Aucune parole disponible",
        lyricsUnsynced = "Paroles non synchronisées",
        resumeAutoscroll = "Reprendre le défilement",
        shufflePlay = "Lecture aléatoire",
        topSongs = "Titres populaires",
        albumsSingles = "Albums et singles",
        similarArtists = "Artistes similaires",
        navNewReleases = "Nouveautés",
        navNewReleasesForYou = "Nouveautés pour vous",
        navTopSongs = "Titres populaires",
        navCharts = "Classements",
        librarySignInHint = "Connectez-vous pour voir vos playlists et votre historique.",
        signInGoogle = "Se connecter avec Google",
        signOut = "Se déconnecter",
        notSignedIn = "Non connecté",
        signedInAs = "Connecté",
        libraryEmpty = "Aucun élément ici",
        jamIntro = "Créez une session pour écouter de la musique avec vos amis.",
        phase2Hint = "Bientôt disponible",
    )

    private val PT = AppLocaleBundle(
        navHome = "Início",
        navExplore = "Explorar",
        navLibrary = "Biblioteca",
        navListenTogether = "Jam",
        settingsTitle = "Configurações",
        searchHint = "Buscar músicas, álbuns e artistas",
        loading = "Carregando…",
        loadFailed = "Não foi possível carregar esta página",
        tryAgain = "Tentar novamente",
        noResults = "Sem resultados",
        refresh = "Atualizar",
        nothingPlaying = "Nada tocando",
        nowPlaying = "Tocando agora",
        play = "Reproduzir",
        pause = "Pausar",
        previous = "Anterior",
        next = "Próxima",
        shuffle = "Aleatório",
        repeat = "Repetir",
        like = "Curtir",
        dislike = "Não gostei",
        queue = "Fila",
        upNext = "A seguir",
        clearQueue = "Limpar fila",
        emptyQueue = "A fila está vazia",
        lyrics = "Letras",
        artwork = "Capa",
        loadingLyrics = "Carregando letra…",
        noLyrics = "Sem letra disponível",
        lyricsUnsynced = "Letra não sincronizada",
        resumeAutoscroll = "Retomar rolagem automática",
        shufflePlay = "Ordem aleatória",
        topSongs = "Músicas em destaque",
        albumsSingles = "Álbuns e singles",
        similarArtists = "Artistas semelhantes",
        navNewReleases = "Lançamentos",
        navNewReleasesForYou = "Novidades para você",
        navTopSongs = "Em alta",
        navCharts = "Paradas",
        librarySignInHint = "Faça login para ver suas playlists, curtidas e histórico.",
        signInGoogle = "Entrar com Google",
        signOut = "Sair",
        notSignedIn = "Desconectado",
        signedInAs = "Conectado",
        libraryEmpty = "Nenhum item nesta seção",
        jamIntro = "Crie uma sessão para ouvir música junto com seus amigos.",
        phase2Hint = "Em breve",
    )

    private val RU = AppLocaleBundle(
        navHome = "Главная",
        navExplore = "Обзор",
        navLibrary = "Медиатека",
        navListenTogether = "Jam",
        settingsTitle = "Настройки",
        searchHint = "Поиск треков, альбомов и исполнителей",
        loading = "Загрузка…",
        loadFailed = "Не удалось загрузить страницу",
        tryAgain = "Повторить",
        noResults = "Ничего не найдено",
        refresh = "Обновить",
        nothingPlaying = "Ничего не играет",
        nowPlaying = "Сейчас играет",
        play = "Воспроизвести",
        pause = "Пауза",
        previous = "Назад",
        next = "Далее",
        shuffle = "Перемешать",
        repeat = "Повтор",
        like = "Нравится",
        dislike = "Не нравится",
        queue = "Очередь",
        upNext = "Далее",
        clearQueue = "Очистить",
        emptyQueue = "Очередь пуста",
        lyrics = "Текст",
        artwork = "Обложка",
        loadingLyrics = "Загрузка текста…",
        noLyrics = "Текст песни отсутствует",
        lyricsUnsynced = "Текст не синхронизирован",
        resumeAutoscroll = "Возобновить автопрокрутку",
        shufflePlay = "Перемешать",
        topSongs = "Популярные треки",
        albumsSingles = "Альбомы и синглы",
        similarArtists = "Похожие исполнители",
        navNewReleases = "Новинки",
        navNewReleasesForYou = "Новое для вас",
        navTopSongs = "Популярное",
        navCharts = "Чарты",
        librarySignInHint = "Войдите, чтобы видеть плейлисты, лайки и историю.",
        signInGoogle = "Войти через Google",
        signOut = "Выйти",
        notSignedIn = "Вход не выполнен",
        signedInAs = "Вход выполнен",
        libraryEmpty = "Здесь пока пусто",
        jamIntro = "Создайте сессию, чтобы слушать музыку вместе с друзьями.",
        phase2Hint = "Скоро",
    )

    private val IT = AppLocaleBundle(
        navHome = "Home",
        navExplore = "Esplora",
        navLibrary = "Raccolta",
        navListenTogether = "Jam",
        settingsTitle = "Impostazioni",
        searchHint = "Cerca brani, album e artisti",
        loading = "Caricamento…",
        loadFailed = "Impossibile caricare la pagina",
        tryAgain = "Riprova",
        noResults = "Nessun risultato",
        refresh = "Aggiorna",
        nothingPlaying = "Nessuna riproduzione",
        nowPlaying = "In riproduzione",
        play = "Riproduci",
        pause = "Pausa",
        previous = "Precedente",
        next = "Successivo",
        shuffle = "Casuale",
        repeat = "Ripeti",
        like = "Mi piace",
        dislike = "Non mi piace",
        queue = "Coda",
        upNext = "Prossimi brani",
        clearQueue = "Svuota coda",
        emptyQueue = "La coda è vuota",
        lyrics = "Testo",
        artwork = "Copertina",
        loadingLyrics = "Caricamento testo…",
        noLyrics = "Nessun testo disponibile",
        lyricsUnsynced = "Testo non sincronizzato",
        resumeAutoscroll = "Riprendi scorrimento",
        shufflePlay = "Riproduzione casuale",
        topSongs = "Brani popolari",
        albumsSingles = "Album e singoli",
        similarArtists = "Artisti simili",
        navNewReleases = "Nuove uscite",
        navNewReleasesForYou = "Novità per te",
        navTopSongs = "Brani principali",
        navCharts = "Classifiche",
        librarySignInHint = "Accedi per vedere playlist, brani piaciuti e cronologia.",
        signInGoogle = "Accedi con Google",
        signOut = "Esci",
        notSignedIn = "Non connesso",
        signedInAs = "Connesso",
        libraryEmpty = "Nessun elemento qui",
        jamIntro = "Avvia una sessione per ascoltare musica insieme agli amici.",
        phase2Hint = "Prossimamente",
    )

    private val SUPPORTED_LANGUAGES = setOf("en", "es", "de", "ja", "fr", "pt", "ru", "it")

    fun normalizeSupported(code: String): String {
        val lower = code.lowercase()
        return if (lower in SUPPORTED_LANGUAGES) lower else "en"
    }

    fun resolveSystemLanguage(): String {
        val locales = androidx.core.os.LocaleListCompat.getAdjustedDefault()
        for (i in 0 until locales.size()) {
            val lang = locales[i]?.language?.lowercase().orEmpty()
            if (lang in SUPPORTED_LANGUAGES) return lang
        }
        val fallback = Locale.getDefault().language.lowercase()
        return if (fallback in SUPPORTED_LANGUAGES) fallback else "en"
    }

    private fun bundleFor(code: String): AppLocaleBundle = when (code) {
        "es" -> ES
        "de" -> DE
        "ja" -> JA
        "fr" -> FR
        "pt" -> PT
        "ru" -> RU
        "it" -> IT
        else -> EN
    }

    private var currentCode by mutableStateOf(resolveSystemLanguage())
    private var current by mutableStateOf(bundleFor(currentCode))

    fun setLanguage(code: String) {
        val resolved = if (code == "system" || code.isBlank()) {
            resolveSystemLanguage()
        } else {
            val lower = code.lowercase()
            if (lower in SUPPORTED_LANGUAGES) lower else "en"
        }
        currentCode = resolved
        current = bundleFor(resolved)
    }

    val NAV_HOME get() = current.navHome
    val NAV_EXPLORE get() = current.navExplore
    val NAV_LIBRARY get() = current.navLibrary
    val NAV_LISTEN_TOGETHER get() = current.navListenTogether
    val SETTINGS_TITLE get() = current.settingsTitle
    val SEARCH_HINT get() = current.searchHint
    val LOADING get() = current.loading
    val LOAD_FAILED get() = current.loadFailed
    val TRY_AGAIN get() = current.tryAgain
    val NO_RESULTS get() = current.noResults
    val REFRESH get() = current.refresh
    val NOTHING_PLAYING get() = current.nothingPlaying
    val NOW_PLAYING get() = current.nowPlaying
    val PLAY get() = current.play
    val PAUSE get() = current.pause
    val PREVIOUS get() = current.previous
    val NEXT get() = current.next
    val SHUFFLE get() = current.shuffle
    val REPEAT get() = current.repeat
    val LIKE get() = current.like
    val DISLIKE get() = current.dislike
    val QUEUE get() = current.queue
    val UP_NEXT get() = current.upNext
    val CLEAR_QUEUE get() = current.clearQueue
    val EMPTY_QUEUE get() = current.emptyQueue
    val LYRICS get() = current.lyrics
    val ARTWORK get() = current.artwork
    val LOADING_LYRICS get() = current.loadingLyrics
    val NO_LYRICS get() = current.noLyrics
    val LYRICS_UNSYNCED get() = current.lyricsUnsynced
    val RESUME_AUTOSCROLL get() = current.resumeAutoscroll
    val SHUFFLE_PLAY get() = current.shufflePlay
    val TOP_SONGS get() = current.topSongs
    val ALBUMS_SINGLES get() = current.albumsSingles
    val SIMILAR_ARTISTS get() = current.similarArtists
    val NAV_NEW_RELEASES get() = current.navNewReleases
    val NAV_NEW_RELEASES_FOR_YOU get() = current.navNewReleasesForYou
    val NAV_TOP_SONGS get() = current.navTopSongs
    val NAV_CHARTS get() = current.navCharts
    val LIBRARY_SIGN_IN_HINT get() = current.librarySignInHint
    val SIGN_IN_GOOGLE get() = current.signInGoogle
    val SIGN_OUT get() = current.signOut
    val NOT_SIGNED_IN get() = current.notSignedIn
    val SIGNED_IN_AS get() = current.signedInAs
    val LIBRARY_EMPTY get() = current.libraryEmpty
    val JAM_INTRO get() = current.jamIntro
    val PHASE_2_HINT get() = current.phase2Hint

    fun browseLabel(title: String): String {
        if (currentCode != "es") return title
        return when (title) {
            "Moods & genres" -> "Estados de ánimo y géneros"
            "Podcasts" -> "Pódcasts"
            "Moods & moments" -> "Estados de ánimo y momentos"
            "Genres" -> "Géneros"
            "Autumn" -> "Otoño"
            "Chill" -> "Calma"
            "Commute" -> "En el camino"
            "Energize" -> "Energía"
            "Feel good" -> "Buen rollo"
            "Focus" -> "Concentración"
            "Gaming" -> "Videojuegos"
            "Party" -> "Fiesta"
            "Relax" -> "Relajación"
            "Romance" -> "Romance"
            "Sad" -> "Tristeza"
            "Sleep" -> "Dormir"
            "Summer" -> "Verano"
            "Winter" -> "Invierno"
            "Workout" -> "Entrenamiento"
            "African" -> "Música africana"
            "Arabic" -> "Música árabe"
            "Blues" -> "Blues"
            "Bollywood & Indian" -> "Bollywood y música india"
            "Classical" -> "Música clásica"
            "Country & Americana" -> "Country y americana"
            "Dance & electronic" -> "Baile y electrónica"
            "Decades" -> "Décadas"
            "Family" -> "En familia"
            "Folk & acoustic" -> "Folk y acústica"
            "German hip-hop" -> "Hip hop alemán"
            "German pop" -> "Pop alemán"
            "Hip-hop" -> "Hip hop"
            "Indie & alternative" -> "Indie y alternativa"
            "J-Pop" -> "J-pop"
            "Jazz" -> "Jazz"
            "K-Pop" -> "K-pop"
            "Latin" -> "Música latina"
            "Mandopop & cantopop" -> "Mandopop y cantopop"
            "Metal" -> "Metal"
            "Pop" -> "Pop"
            "R&B & soul" -> "R&B y soul"
            "Reggae & caribbean" -> "Reggae y música caribeña"
            "Rock" -> "Rock"
            "Schlager" -> "Schlager"
            "Soundtracks & musicals" -> "Bandas sonoras y musicales"
            "Throwback" -> "Recuerdos"
            "Song mixes" -> "Mixes de canciones"
            else -> title
        }
    }
}
