package com.ytmrs.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.roundToInt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ytmrs.android.R
import com.ytmrs.android.auth.AuthSession
import com.ytmrs.android.auth.SessionStore
import com.ytmrs.android.jam.JamClient
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.DetailRoute
import com.ytmrs.android.model.NavTab
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.network.YtmApi
import com.ytmrs.android.playback.PlayerController
import com.ytmrs.android.playback.PlayerUiState
import com.ytmrs.android.theme.LocalYtmAccent
import com.ytmrs.android.theme.Lucide
import com.ytmrs.android.theme.LucideIcon
import com.ytmrs.android.theme.PlayPauseVectorIcon
import com.ytmrs.android.theme.StringsEs
import com.ytmrs.android.theme.YtmColors
import com.ytmrs.android.theme.YtmFonts
import com.ytmrs.android.theme.YtmRadii
import com.ytmrs.android.theme.YtmTheme

@Composable
fun YtmApp(
    resetOnboardingTrigger: Int = 0,
    incomingJamCode: String? = null,
    onConsumeJamCode: () -> Unit = {},
    homeViewModel: HomeViewModel = viewModel(),
    exploreViewModel: ExploreViewModel = viewModel(),
    libraryViewModel: LibraryViewModel = viewModel(),
    searchViewModel: SearchViewModel = viewModel(),
    detailViewModel: DetailViewModel = viewModel(),
) {
    val context = LocalContext.current
    val playerController = remember { PlayerController.getInstance(context) }
    val castManager = remember { com.ytmrs.android.cast.SondaCastManager.getInstance(context) }
    val castState by castManager.state.collectAsStateWithLifecycle()
    val settingsStore = remember { SettingsStore(context) }
    val sessionStore = remember { SessionStore.getInstance(context) }
    initNetworkStrings(context)
    val jamClient = remember { JamClient(context.applicationContext, playerController) }
    val loadedSettings by settingsStore.settings.collectAsStateWithLifecycle(initialValue = null)
    val settings = loadedSettings ?: AppSettings()
    val session by sessionStore.session.collectAsStateWithLifecycle()
    val jamState by jamClient.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val homeState by homeViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        castManager.init(onSessionStarted = {
            if (playerController.state.value.isPlaying) {
                playerController.togglePlayPause()
            }
        })
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        homeViewModel.refreshIfStale()
    }
    val exploreState by exploreViewModel.state.collectAsStateWithLifecycle()
    val libraryState by libraryViewModel.state.collectAsStateWithLifecycle()
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()
    val detailState by detailViewModel.detail.collectAsStateWithLifecycle()
    val lyricsState by detailViewModel.lyrics.collectAsStateWithLifecycle()
    val ratingState by detailViewModel.rating.collectAsStateWithLifecycle()
    val savedAlbumIds by detailViewModel.savedAlbumIds.collectAsStateWithLifecycle()
    val savedPlaylistIds by detailViewModel.savedPlaylistIds.collectAsStateWithLifecycle()
    val userPlaylists by detailViewModel.userPlaylists.collectAsStateWithLifecycle()
    val playlistsLoading by detailViewModel.playlistsLoading.collectAsStateWithLifecycle()
    val playerState by playerController.state.collectAsStateWithLifecycle()
    LaunchedEffect(playerState.currentTrack?.id, castState.isConnected) {
        val track = playerState.currentTrack
        if (castState.isConnected && track != null) {
            castManager.castTrack(track, playerState.positionMs)
        }
    }
    val downloadManager = remember { com.ytmrs.android.downloads.DownloadManager.getInstance(context) }
    val downloads by downloadManager.downloads.collectAsStateWithLifecycle(initialValue = emptyList())
    val totalDownloadBytes by downloadManager.totalBytes.collectAsStateWithLifecycle(initialValue = 0L)
    val downloadedIds = remember(downloads) { downloads.map { it.videoId }.toHashSet() }
    val updateState by com.ytmrs.android.update.AppUpdater.state.collectAsStateWithLifecycle()
    var whatsNewRelease by remember { mutableStateOf<Pair<String, String>?>(null) }
    var checkedAutoUpdate by remember { mutableStateOf(false) }
    var dismissedUpdateDialog by remember { mutableStateOf(false) }
    var askedNotificationPermission by remember { mutableStateOf(false) }
    val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }

    fun ensureNotificationPermission() {
        if (askedNotificationPermission) return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val audioReadPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scope.launch { downloadManager.reconcileWithMediaStore() }
        }
    }

    fun ensureAudioReadAndReconcile() {
        val perm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            android.Manifest.permission.READ_MEDIA_AUDIO
        } else {
            android.Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            perm,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) {
            scope.launch { downloadManager.reconcileWithMediaStore() }
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            audioReadPermissionLauncher.launch(perm)
        }
    }

    var checkedWhatsNew by remember { mutableStateOf(false) }
    LaunchedEffect(loadedSettings) {
        val loaded = loadedSettings ?: return@LaunchedEffect
        if (checkedWhatsNew) return@LaunchedEffect
        checkedWhatsNew = true
        val currentCode = com.ytmrs.android.BuildConfig.VERSION_CODE
        if (loaded.lastSeenVersionCode < currentCode) {
            val shouldShow = loaded.lastSeenVersionCode > 0 || loaded.hasSeenOnboarding
            settingsStore.update { it.copy(lastSeenVersionCode = currentCode) }
            if (shouldShow) {
                val notes = com.ytmrs.android.update.AppUpdater.consumeReleaseNotes(context)
                whatsNewRelease = com.ytmrs.android.BuildConfig.VERSION_NAME to notes
            }
        }
    }

    LaunchedEffect(loadedSettings?.notifyUpdates) {
        val loaded = loadedSettings ?: return@LaunchedEffect
        if (loaded.notifyUpdates && !checkedAutoUpdate) {
            checkedAutoUpdate = true
            com.ytmrs.android.update.AppUpdater.checkForUpdate(context, silent = true)
        }
    }

    LaunchedEffect(playerState.isPlaying) {
        if (playerState.isPlaying) {
            ensureNotificationPermission()
        }
    }

    LaunchedEffect(session != null) {
        if (session != null) {
            detailViewModel.refreshLibraryIndex()
        } else {
            detailViewModel.clearLibraryIndex()
        }
    }

    val systemLocalesKey = androidx.compose.ui.platform.LocalConfiguration.current.locales.toLanguageTags()
    val effectiveAppLang = com.ytmrs.android.theme.effectiveAppLanguage(context)

    LaunchedEffect(Unit) {
        settingsStore.migrateLegacyAppLanguageIfNeeded()
        com.ytmrs.android.theme.StringsEs.setLanguage(com.ytmrs.android.theme.effectiveAppLanguage(context))
        downloadManager.reconcileWithMediaStore()
    }

    LaunchedEffect(effectiveAppLang, systemLocalesKey) {
        com.ytmrs.android.theme.StringsEs.setLanguage(effectiveAppLang)
        com.ytmrs.android.theme.syncNotificationChannels(context)
    }

    LaunchedEffect(effectiveAppLang, settings.countryCode, systemLocalesKey) {
        val activeLocale = androidx.core.os.LocaleListCompat.getAdjustedDefault()[0] ?: java.util.Locale.getDefault()
        val effectiveHl = effectiveAppLang
        val effectiveGl = settings.countryCode.takeIf { it.isNotBlank() }
            ?: activeLocale?.country?.takeIf { it.length == 2 }?.uppercase()
            ?: "US"
        val prevHl = com.ytmrs.android.network.YtmApi.overrideHl
        val prevGl = com.ytmrs.android.network.YtmApi.overrideGl
        com.ytmrs.android.network.YtmApi.overrideHl = effectiveHl
        com.ytmrs.android.network.YtmApi.overrideGl = effectiveGl
        exploreViewModel.refreshIfCountryChanged(effectiveGl)
        if ((prevHl != null && prevHl != effectiveHl) || (prevGl != null && prevGl != effectiveGl)) {
            homeViewModel.loadHome()
            if (prevHl != null && prevHl != effectiveHl) {
                exploreViewModel.loadExplore(effectiveGl)
            }
        }
    }

    var lastResumedEpisodeId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(playerState.currentTrack?.id, playerState.durationMs) {
        val track = playerState.currentTrack ?: return@LaunchedEffect
        val isPod = track.isEpisode || (track.durationSec ?: 0) >= 900
        if (isPod && settings.rememberPosition && playerState.durationMs > 0L && lastResumedEpisodeId != track.id) {
            lastResumedEpisodeId = track.id
            val saved = EpisodeProgressStore.get(track.id)
            if (saved != null && !saved.played && saved.positionMs in 5_000L until (playerState.durationMs - 15_000L)) {
                playerController.seekTo(saved.positionMs)
            }
        }
    }

    val posBucket = playerState.positionMs / 5_000L
    LaunchedEffect(playerState.currentTrack?.id, playerState.isPlaying, posBucket) {
        val track = playerState.currentTrack ?: return@LaunchedEffect
        val isPod = track.isEpisode || (track.durationSec ?: 0) >= 900
        if (isPod && playerState.durationMs > 0L && playerState.positionMs > 0L) {
            EpisodeProgressStore.update(track.id, playerState.positionMs, playerState.durationMs)
        }
    }

    val reduceEffects = remember(context) {
        val am = context.getSystemService(android.app.ActivityManager::class.java)
        val pm = context.getSystemService(android.os.PowerManager::class.java)
        am?.isLowRamDevice == true ||
            pm?.isPowerSaveMode == true ||
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
    }
    val effectiveFrostedGlass = settings.frostedGlass && !reduceEffects
    val effectiveAnimatedBg = settings.animatedBg && !settings.flatBg && !reduceEffects
    val effectiveAnimatedCovers = settings.animatedCovers && !reduceEffects

    var currentTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(NavTab.HOME) }
    var jamPrefillCode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(incomingJamCode) {
        if (!incomingJamCode.isNullOrBlank()) {
            jamPrefillCode = incomingJamCode
            currentTab = NavTab.JAM
            onConsumeJamCode()
        }
    }
    var settingsReturnTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<NavTab?>(null) }
    var appliedStartTab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var settingsSection by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var libraryDetailOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var welcomeOpen by remember { mutableStateOf(false) }
    var checkedOnboarding by remember { mutableStateOf(false) }
    LaunchedEffect(resetOnboardingTrigger) {
        if (resetOnboardingTrigger > 0) {
            settingsStore.update { it.copy(hasSeenOnboarding = false) }
            welcomeOpen = true
        }
    }
    LaunchedEffect(loadedSettings) {
        val loaded = loadedSettings ?: return@LaunchedEffect
        if (!checkedOnboarding) {
            checkedOnboarding = true
            if (!loaded.hasSeenOnboarding) {
                welcomeOpen = true
            }
        }
    }
    var profileDrawerOpen by remember { mutableStateOf(false) }
    var editProfileOpen by remember { mutableStateOf(false) }
    var loginOpen by remember { mutableStateOf(false) }
    var castSheetTrack by remember { mutableStateOf<com.ytmrs.android.model.Track?>(null) }
    var nowPlayingOpen by remember { mutableStateOf(false) }
    var nowPlayingInitialTab by remember { mutableStateOf(NowPlayingTab.ART) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var pendingDeleteVideoIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingDeleteIsAll by remember { mutableStateOf(false) }
    val deleteApprovalLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val ids = pendingDeleteVideoIds
        val wasAll = pendingDeleteIsAll
        pendingDeleteVideoIds = emptyList()
        if (result.resultCode == android.app.Activity.RESULT_OK && ids.isNotEmpty()) {
            scope.launch {
                downloadManager.finishPendingDeletes(ids)
                undoAction = null
                val lctx = com.ytmrs.android.theme.localizedContext(context)
                statusNotice = lctx.getString(
                    if (wasAll) com.ytmrs.android.R.string.notice_downloads_deleted
                    else com.ytmrs.android.R.string.notice_download_deleted,
                )
            }
        } else if (ids.isNotEmpty()) {
            undoAction = null
            statusNotice = com.ytmrs.android.theme.localizedContext(context)
                .getString(com.ytmrs.android.R.string.notice_download_delete_denied)
        }
    }

    fun handleDeleteDownloadResult(
        res: com.ytmrs.android.downloads.DeleteDownloadResult,
        isAll: Boolean,
    ) {
        val lctx = com.ytmrs.android.theme.localizedContext(context)
        when (res) {
            is com.ytmrs.android.downloads.DeleteDownloadResult.Deleted -> {
                undoAction = null
                statusNotice = lctx.getString(
                    if (isAll) com.ytmrs.android.R.string.notice_downloads_deleted
                    else com.ytmrs.android.R.string.notice_download_deleted,
                )
            }
            is com.ytmrs.android.downloads.DeleteDownloadResult.RequiresApproval -> {
                pendingDeleteVideoIds = res.pendingVideoIds
                pendingDeleteIsAll = isAll
                runCatching {
                    deleteApprovalLauncher.launch(
                        androidx.activity.result.IntentSenderRequest.Builder(res.intentSender).build(),
                    )
                }.onFailure { err ->
                    pendingDeleteVideoIds = emptyList()
                    undoAction = null
                    statusNotice = lctx.getString(
                        com.ytmrs.android.R.string.notice_download_delete_failed,
                        err.message ?: "",
                    )
                }
            }
            is com.ytmrs.android.downloads.DeleteDownloadResult.Failed -> {
                undoAction = null
                statusNotice = lctx.getString(
                    com.ytmrs.android.R.string.notice_download_delete_failed,
                    res.message,
                )
            }
        }
    }
    var menuTrack by remember { mutableStateOf<com.ytmrs.android.model.Track?>(null) }
    var menuOwnedContext by remember { mutableStateOf<Triple<com.ytmrs.android.model.CollectionPage, Int, String>?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<com.ytmrs.android.model.Track?>(null) }
    var pendingRemoveConfirm by remember { mutableStateOf<Triple<com.ytmrs.android.model.CollectionPage, Int, Pair<com.ytmrs.android.model.Track, String>>?>(null) }
    val radioApi = remember { com.ytmrs.android.network.YtmApi() }

    LaunchedEffect(statusNotice, undoAction) {
        if (statusNotice != null) {
            kotlinx.coroutines.delay(4000)
            statusNotice = null
            undoAction = null
        }
    }

    val handleAuthExpired: () -> Unit = {
        sessionStore.clear()
        statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_session_expired)
        undoAction = null
        loginOpen = true
    }

    val isOnline by rememberIsOnline()
    var wasOnline by remember { mutableStateOf(isOnline) }
    LaunchedEffect(isOnline) {
        if (!wasOnline && isOnline) {
            if (homeState.page == null || homeState.error != null) {
                homeViewModel.loadHome()
            }
            if (exploreState.page == null || exploreState.error != null) {
                exploreViewModel.loadExplore(settings.countryCode.takeIf { it.isNotBlank() })
            }
            if (libraryState.error != null) {
                libraryViewModel.loadCurrentTab()
            }
            if (detailState.error != null) {
                detailViewModel.retry()
            }
        }
        wasOnline = isOnline
    }

    val effectiveName = settings.localProfileName?.takeIf { it.isNotBlank() } ?: session?.accountName
    val effectivePhoto: Any? = remember(settings.localProfilePhotoPath, session?.accountPhoto) {
        settings.localProfilePhotoPath?.takeIf { java.io.File(it).exists() } ?: session?.accountPhoto
    }

    val canHandleBack = loginOpen ||
        editProfileOpen ||
        profileDrawerOpen ||
        nowPlayingOpen ||
        searchOpen ||
        detailState.current != null ||
        (currentTab == NavTab.LIBRARY && libraryDetailOpen) ||
        (currentTab == NavTab.SETTINGS && settingsSection != null) ||
        currentTab != NavTab.HOME

    BackHandler(enabled = canHandleBack) {
        when {
            loginOpen -> loginOpen = false
            editProfileOpen -> editProfileOpen = false
            profileDrawerOpen -> profileDrawerOpen = false
            nowPlayingOpen -> nowPlayingOpen = false
            searchOpen -> searchOpen = false
            detailState.current != null -> detailViewModel.pop()
            currentTab == NavTab.LIBRARY && libraryDetailOpen -> libraryDetailOpen = false
            currentTab == NavTab.SETTINGS && settingsSection != null -> settingsSection = null
            currentTab == NavTab.SETTINGS -> {
                currentTab = settingsReturnTab ?: NavTab.HOME
                settingsReturnTab = null
            }
            currentTab != NavTab.HOME -> currentTab = NavTab.HOME
        }
    }

    LaunchedEffect(settings.startTab) {
        if (!appliedStartTab) {
            appliedStartTab = true
            currentTab = when (settings.startTab) {
                "EXPLORE" -> NavTab.EXPLORE
                "LIBRARY" -> NavTab.LIBRARY
                else -> NavTab.HOME
            }
        }
    }

    LaunchedEffect(session != null) {
        if (session != null) {
            runCatching { YtmApi().accountInfo() }.getOrNull()?.let { (name, photo) ->
                sessionStore.updateProfile(name, photo)
            }
            libraryViewModel.loadCurrentTab()
        } else {
            libraryViewModel.clear()
        }
        homeViewModel.loadHome()
        exploreViewModel.loadExplore(settings.countryCode.takeIf { it.isNotBlank() })
        detailViewModel.refreshRating(playerState.currentTrack?.id)
    }

    LaunchedEffect(playerState.currentTrack?.id, playerState.durationMs > 0L) {
        detailViewModel.ensureLyricsFor(playerState.currentTrack, playerState.durationMs)
    }

    LaunchedEffect(playerState.currentTrack?.id) {
        detailViewModel.refreshRating(playerState.currentTrack?.id)
        homeViewModel.updateAccentForTrack(playerState.currentTrack)
    }

    val effectiveTranslationLang = settings.translationLang.takeIf { it.isNotBlank() }
        ?: effectiveAppLang.ifBlank { "en" }
    LaunchedEffect(
        lyricsState.result?.videoId,
        lyricsState.selectedSourceIndex,
        settings.showTranslation,
        effectiveTranslationLang,
    ) {
        detailViewModel.ensureTranslations(effectiveTranslationLang, settings.showTranslation)
    }

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun openCard(card: Card) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        searchOpen = false
        when (val t = card.target) {
            is Target.Song -> playerController.playTrack(t.track)
            is Target.Album -> detailViewModel.open(DetailRoute.Album(t.id))
            is Target.Playlist -> detailViewModel.open(DetailRoute.Playlist(t.id))
            is Target.Artist -> detailViewModel.open(DetailRoute.Artist(t.id))
        }
    }

    val hasTrackCover = playerState.currentTrack?.thumbs?.isNotEmpty() == true
    val targetAccent = if (settings.accentChoice == AccentChoice.DEFAULT || !hasTrackCover) {
        YtmColors.DefaultAccent
    } else {
        homeState.dynamicAccent
    }
    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = GlassNavDefaults.AccentColorTransitionMs),
        label = "dynamicAccent",
    )

    val hazeState = remember { HazeState() }
    val saveableStateHolder = rememberSaveableStateHolder()
    val reduceMotion = remember { context.isAnimatorScaleZero() }

    LaunchedEffect(nowPlayingOpen, searchOpen) {
        if (nowPlayingOpen || !searchOpen) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    YtmTheme(accent = animatedAccent) {
        val accent = LocalYtmAccent.current
        val bgModifier = if (settings.flatBg) {
            Modifier.background(YtmColors.Bg)
        } else {
            val topAlpha = (0.28f * settings.bgBrightness).coerceIn(0.06f, 0.52f)
            Modifier
                .background(YtmColors.Bg)
                .background(
                    Brush.verticalGradient(
                        0.0f to accent.copy(alpha = topAlpha),
                        0.28f to accent.copy(alpha = topAlpha * 0.42f),
                        0.58f to YtmColors.Bg.copy(alpha = 0.94f),
                        1.0f to YtmColors.Bg,
                    ),
                )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(bgModifier),
        ) {
            if (!welcomeOpen) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
                topBar = {
                    TopSearchBar(
                        searchOpen = searchOpen,
                        query = searchState.query,
                        displayName = effectiveName,
                        photoModel = effectivePhoto,
                        onQueryChange = searchViewModel::onQueryChange,
                        onSearchSubmit = { searchViewModel.search() },
                        onOpenSearch = {
                            searchOpen = true
                            statusNotice = null
                        },
                        onCloseSearch = { searchOpen = false },
                        onOpenProfileDrawer = {
                            currentTab = NavTab.SETTINGS
                            settingsSection = null
                            libraryDetailOpen = false
                            searchOpen = false
                            detailViewModel.clearAll()
                            statusNotice = null
                        },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    val showOffline = !isOnline && when {
                        searchOpen -> (searchState.tracks.isEmpty() && searchState.cards.isEmpty()) || searchState.error != null
                        detailState.current != null -> detailState.collection == null && detailState.artist == null && detailState.mood == null
                        currentTab == NavTab.HOME -> homeState.page == null || homeState.error != null
                        currentTab == NavTab.EXPLORE -> exploreState.page == null || exploreState.error != null
                        currentTab == NavTab.RADIO -> (homeState.page == null && exploreState.page == null)
                        currentTab == NavTab.JAM -> !jamState.active
                        currentTab == NavTab.LIBRARY -> libraryState.selectedTab != com.ytmrs.android.model.LibraryTab.DOWNLOADS &&
                            (libraryState.error != null || (libraryState.cards.isEmpty() && libraryState.tracks.isEmpty()))
                        else -> false
                    }

                    if (showOffline) {
                        OfflineScreen(
                            onRetry = {
                                when {
                                    searchOpen -> searchViewModel.search()
                                    detailState.current != null -> detailViewModel.retry()
                                    currentTab == NavTab.HOME -> homeViewModel.loadHome()
                                    currentTab == NavTab.EXPLORE -> exploreViewModel.loadExplore(settings.countryCode.takeIf { it.isNotBlank() })
                                    currentTab == NavTab.LIBRARY -> libraryViewModel.loadCurrentTab()
                                }
                            },
                            onGoDownloads = {
                                searchOpen = false
                                detailViewModel.clearAll()
                                libraryViewModel.selectTab(com.ytmrs.android.model.LibraryTab.DOWNLOADS)
                                libraryDetailOpen = true
                                currentTab = NavTab.LIBRARY
                            },
                        )
                    } else if (searchOpen) {
                        SearchScreen(
                            state = searchState,
                            currentPlayingId = playerState.currentTrack?.id,
                            onSelectFilter = searchViewModel::selectFilter,
                            onSuggestionClick = { s -> searchViewModel.search(s) },
                            onRetry = { searchViewModel.search() },
                            onTrackClick = { track, _ ->
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                playerController.playTrack(track)
                            },
                            onCardClick = ::openCard,
                            onTrackMenu = { menuTrack = it },
                            onRemoveHistory = searchViewModel::removeHistoryItem,
                            onClearHistory = searchViewModel::clearHistory,
                        )
                    } else if (detailState.current != null) {
                        DetailHostScreen(
                            state = detailState,
                            currentPlayingId = playerState.currentTrack?.id,
                            savedAlbumIds = savedAlbumIds,
                            savedPlaylistIds = savedPlaylistIds,
                            onBack = detailViewModel::pop,
                            onRetry = detailViewModel::retry,
                            onLoadMorePlaylist = detailViewModel::loadMorePlaylist,
                            onPlayTracks = playerController::playList,
                            onShuffleTracks = playerController::playShuffled,
                            onOpenCard = ::openCard,
                            onTrackMenu = {
                                menuOwnedContext = null
                                menuTrack = it
                            },
                            onOwnedTrackMenu = { col, idx, track, setId ->
                                menuOwnedContext = Triple(col, idx, setId)
                                menuTrack = track
                            },
                            onToggleSaveCollection = { col, save ->
                                if (session == null) {
                                    statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_signin_to_save)
                                    undoAction = null
                                    loginOpen = true
                                } else {
                                    detailViewModel.toggleSaveCollection(
                                        collection = col,
                                        save = save,
                                        onAuthExpired = handleAuthExpired,
                                        onNotice = { msg ->
                                            undoAction = null
                                            statusNotice = msg
                                        },
                                    )
                                }
                            },
                            onDownloadAll = { col ->
                                ensureNotificationPermission()
                                scope.launch {
                                    downloadManager.enqueueAll(col.tracks, settings.wifiOnlyDownloads)
                                        .onSuccess { count ->
                                            val lc = com.ytmrs.android.theme.localizedContext(context)
                                            undoAction = null
                                            statusNotice = if (count == 0) {
                                                lc.getString(com.ytmrs.android.R.string.notice_all_downloaded)
                                            } else {
                                                lc.resources.getQuantityString(com.ytmrs.android.R.plurals.downloading_songs_count, count, count)
                                            }
                                        }
                                        .onFailure { err ->
                                            undoAction = null
                                            statusNotice = friendlyErrorText(err.message, com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_download_start_failed))
                                        }
                                }
                            },
                        )
                    } else {
                        val tabsOrder = remember { listOf(NavTab.HOME, NavTab.EXPLORE, NavTab.RADIO, NavTab.LIBRARY) }
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                if (reduceMotion) {
                                    fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                                } else {
                                    val fromIdx = tabsOrder.indexOf(initialState)
                                    val toIdx = tabsOrder.indexOf(targetState)
                                    val dir = if (fromIdx >= 0 && toIdx >= 0 && toIdx < fromIdx) -1 else 1
                                    (slideInHorizontally(
                                        animationSpec = tween(
                                            durationMillis = GlassNavDefaults.TabTransitionMs,
                                            easing = FastOutSlowInEasing,
                                        ),
                                    ) { width -> dir * (width * 0.30f).roundToInt() } +
                                        fadeIn(
                                            tween(
                                                durationMillis = GlassNavDefaults.TabTransitionMs,
                                                easing = FastOutSlowInEasing,
                                            ),
                                        )) togetherWith
                                        (slideOutHorizontally(
                                            animationSpec = tween(
                                                durationMillis = GlassNavDefaults.TabTransitionMs,
                                                easing = FastOutSlowInEasing,
                                            ),
                                        ) { width -> -dir * (width * 0.30f).roundToInt() } +
                                            fadeOut(
                                                tween(
                                                    durationMillis = GlassNavDefaults.TabTransitionMs,
                                                    easing = FastOutSlowInEasing,
                                                ),
                                            ))
                                }
                            },
                            label = "moduleSharedAxis",
                        ) { tab ->
                            saveableStateHolder.SaveableStateProvider(tab.name) {
                                when (tab) {
                            NavTab.HOME -> HomeScreen(
                                state = homeState,
                                onSelectChip = homeViewModel::selectChip,
                                onRetry = { homeViewModel.loadHome(forceRefresh = true) },
                                onRefresh = homeViewModel::pullToRefresh,
                                onLoadMore = homeViewModel::loadMore,
                                onCardClick = ::openCard,
                                onTrackClick = { track ->
                                    val allTracks = homeState.page?.shelves
                                        ?.flatMap { s -> (s.kind as? ShelfKind.Songs)?.tracks.orEmpty() }
                                        .orEmpty()
                                    val idx = allTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                    playerController.playList(allTracks.ifEmpty { listOf(track) }, idx)
                                },
                                onTrackMenu = { menuTrack = it },
                                onGoToDownloads = {
                                    currentTab = NavTab.LIBRARY
                                    libraryViewModel.selectTab(com.ytmrs.android.model.LibraryTab.DOWNLOADS)
                                    libraryDetailOpen = true
                                },
                                isSignedIn = session != null,
                                onSignInClick = { loginOpen = true },
                            )
                            NavTab.EXPLORE -> ExploreScreen(
                                state = exploreState,
                                onRetry = {
                                    exploreViewModel.loadExplore(settings.countryCode.takeIf { it.isNotBlank() })
                                },
                                onCardClick = ::openCard,
                                onTrackClick = { track, list ->
                                    val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                    playerController.playList(list, idx)
                                },
                                onMoodClick = { mood ->
                                    detailViewModel.open(DetailRoute.Mood(mood.params))
                                },
                                onTrackMenu = { menuTrack = it },
                            )
                            NavTab.RADIO -> RadioScreen(
                                homePage = homeState.page,
                                explorePage = exploreState.page,
                                onCardClick = ::openCard,
                                onMoodClick = { mood -> detailViewModel.open(DetailRoute.Mood(mood.params)) },
                                onOpenJam = {
                                    currentTab = NavTab.JAM
                                    libraryDetailOpen = false
                                    searchOpen = false
                                    detailViewModel.clearAll()
                                    statusNotice = null
                                },
                            )
                            NavTab.LIBRARY -> LibraryScreen(
                                isSignedIn = session != null,
                                state = libraryState,
                                currentPlayingId = playerState.currentTrack?.id,
                                downloads = downloads,
                                totalDownloadBytes = totalDownloadBytes,
                                showDetail = libraryDetailOpen,
                                userPlaylists = userPlaylists,
                                onSignInClick = { loginOpen = true },
                                onSelectTab = libraryViewModel::selectTab,
                                onOpenSection = { tab ->
                                    libraryViewModel.selectTab(tab)
                                    libraryDetailOpen = true
                                    if (tab == com.ytmrs.android.model.LibraryTab.DOWNLOADS) {
                                        ensureAudioReadAndReconcile()
                                    }
                                },
                                onBackFromSection = { libraryDetailOpen = false },
                                onCreatePlaylist = { title ->
                                    detailViewModel.createPlaylist(
                                        title = title,
                                        onAuthExpired = handleAuthExpired,
                                        onNotice = { msg ->
                                            undoAction = null
                                            statusNotice = msg
                                        },
                                    )
                                },
                                onRetry = libraryViewModel::loadCurrentTab,
                                onCardClick = ::openCard,
                                onTrackClick = { track, list ->
                                    if (libraryState.selectedTab == com.ytmrs.android.model.LibraryTab.HISTORY) {
                                        playerController.playTrack(track)
                                    } else {
                                        val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                        playerController.playList(list, idx)
                                    }
                                },
                                onTrackMenu = { menuTrack = it },
                                onDeleteDownload = { videoId ->
                                    scope.launch {
                                        handleDeleteDownloadResult(downloadManager.deleteTrack(videoId), isAll = false)
                                    }
                                },
                                onDeleteAllDownloads = {
                                    scope.launch {
                                        handleDeleteDownloadResult(downloadManager.deleteAll(), isAll = true)
                                    }
                                },
                            )
                            NavTab.JAM -> JamScreen(
                                state = jamState,
                                defaultName = effectiveName ?: androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.jam_guest),
                                onStartHost = jamClient::startHost,
                                onJoinRoom = jamClient::joinRoom,
                                onSetControl = jamClient::setControl,
                                onSetGuestLimit = jamClient::setGuestWaitingLimit,
                                onLeaveOrEnd = jamClient::leaveOrEnd,
                                queue = playerState.queue,
                                queueIndex = playerState.queueIndex,
                                onPlayQueueIndex = playerController::jumpToQueue,
                                onOpenSearch = { searchOpen = true },
                                initialJoinCode = jamPrefillCode,
                            )
                            NavTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                session = session,
                                displayName = effectiveName,
                                photoModel = effectivePhoto,
                                activeSection = settingsSection,
                                onSelectSection = { settingsSection = it },
                                onEditProfileClick = { editProfileOpen = true },
                                onUpdateSettings = { transform ->
                                    scope.launch { settingsStore.update(transform) }
                                },
                                onSignInClick = { loginOpen = true },
                                onSignOutClick = {
                                    sessionStore.clear()
                                    statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_signed_out)
                                },
                                onBack = { currentTab = NavTab.HOME },
                                onOpenJam = { currentTab = NavTab.JAM },
                                onShowWelcome = { welcomeOpen = true },
                            )
                        }
                            }
                        }
                    }

                    val banner = playerState.error?.let { friendlyErrorText(it) }
                    if (banner != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 16.dp, bottom = 176.dp)
                                .clip(RoundedCornerShape(YtmRadii.Panel))
                                .background(YtmColors.Menu.copy(alpha = 0.94f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(YtmRadii.Panel))
                                .clickable {
                                    playerController.clearError()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = banner,
                                fontFamily = YtmFonts.Inter,
                                fontSize = 13.sp,
                                color = YtmColors.Text,
                            )
                        }
                    }
                }
            }

            // Degradado de apoyo detrás de la zona inferior (mini reproductor + barra)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                YtmColors.Bg.copy(alpha = GlassNavDefaults.SupportScrimBottomAlpha),
                            ),
                        ),
                    ),
            )

            // Mini reproductor + barra inferior flotante de vidrio
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(
                        start = GlassNavDefaults.BarHorizontalMargin,
                        end = GlassNavDefaults.BarHorizontalMargin,
                        bottom = GlassNavDefaults.BarBottomMargin,
                    ),
                verticalArrangement = Arrangement.spacedBy(GlassNavDefaults.MiniPlayerGap),
            ) {
                PlayerBar(
                    state = playerState,
                    accent = accent,
                    accentControls = settings.accentControls,
                    alwaysShowSeek = settings.alwaysShowSeek,
                    frostedGlass = effectiveFrostedGlass,
                    hazeState = hazeState,
                    onOpenNowPlaying = {
                        if (playerState.currentTrack != null) {
                            nowPlayingInitialTab = NowPlayingTab.ART
                            nowPlayingOpen = true
                        }
                    },
                    onOpenQueue = {
                        if (playerState.currentTrack != null) {
                            nowPlayingInitialTab = NowPlayingTab.UP_NEXT
                            nowPlayingOpen = true
                        }
                    },
                    onPlayPause = playerController::togglePlayPause,
                    onNext = playerController::next,
                    onPrevious = playerController::previous,
                    onSeekTo = playerController::seekTo,
                )
                GlassBottomNavBar(
                    currentTab = currentTab,
                    accent = accent,
                    hazeState = hazeState,
                    blurEnabled = effectiveFrostedGlass,
                    onSelectTab = {
                        currentTab = it
                        libraryDetailOpen = false
                        searchOpen = false
                        detailViewModel.clearAll()
                        statusNotice = null
                    },
                )
            }

            // Reproductor completo deslizante (Now Playing) con apertura, arrastre y minimizado fluido estilo Voxtrona
            VoxPlayerSheetHost(
                visible = nowPlayingOpen && playerState.currentTrack != null,
                state = playerState,
                reduceMotion = reduceMotion,
                onDismissRequest = { nowPlayingOpen = false },
            ) { renderedState ->
                val curTrackId = renderedState.currentTrack?.id
                val isCurDownloaded = curTrackId != null && downloads.any { it.videoId == curTrackId }
                NowPlayingScreen(
                    state = renderedState,
                    lyricsState = lyricsState,
                    accent = accent,
                    lyricsScale = settings.lyricsScale,
                    lyricsOffsetMs = settings.lyricsOffsetMs,
                    showTranslation = settings.showTranslation,
                    translationScale = settings.translationScale,
                    animatedBg = effectiveAnimatedBg,
                    animatedCovers = effectiveAnimatedCovers,
                    bgSpeed = settings.bgSpeed,
                    bgBrightness = settings.bgBrightness,
                    flatBg = settings.flatBg,
                    rating = ratingState,
                    initialTab = nowPlayingInitialTab,
                    autoplayEnabled = settings.autoplay,
                    isOfflineAudio = isCurDownloaded,
                    isTrackMenuOpen = menuTrack != null,
                    settings = settings,
                    onUpdateSettings = { transform ->
                        scope.launch { settingsStore.update(transform) }
                    },
                    onToggleAutoplay = {
                        scope.launch { settingsStore.update { it.copy(autoplay = !it.autoplay) } }
                    },
                    onArtistClick = { artistId ->
                        nowPlayingOpen = false
                        detailViewModel.open(DetailRoute.Artist(artistId))
                    },
                    onClose = { nowPlayingOpen = false },
                    onPlayPause = {
                        if (castState.isConnected) castManager.togglePlayPause()
                        else playerController.togglePlayPause()
                    },
                    onNext = playerController::next,
                    onPrevious = playerController::previous,
                    onSeekTo = { ms ->
                        if (castState.isConnected) castManager.seekTo(ms)
                        else playerController.seekTo(ms)
                    },
                    onToggleShuffle = playerController::toggleShuffle,
                    onCycleRepeat = playerController::cycleRepeat,
                    onJumpToQueue = playerController::jumpToQueue,
                    onRemoveFromQueue = playerController::removeFromQueue,
                    onClearQueue = playerController::clearQueueExceptCurrent,
                    onSelectLyricsSource = detailViewModel::selectLyricsSource,
                    onSearchLyrics = detailViewModel::searchLyricsManual,
                    onImportLyrics = detailViewModel::importLocalLyrics,
                    onLikeClick = {
                        val id = renderedState.currentTrack?.id ?: return@NowPlayingScreen
                        if (session == null) {
                            loginOpen = true
                        } else {
                            detailViewModel.toggleLike(id)
                        }
                    },
                    onDislikeClick = {
                        val id = renderedState.currentTrack?.id ?: return@NowPlayingScreen
                        if (session == null) {
                            loginOpen = true
                        } else {
                            detailViewModel.toggleDislike(id)
                        }
                    },
                    onTrackMenu = { menuTrack = it },
                )
            }

            ProfileDrawer(
                visible = profileDrawerOpen,
                session = session,
                displayName = effectiveName,
                photoModel = effectivePhoto,
                hazeState = hazeState,
                blurEnabled = effectiveFrostedGlass,
                onDismiss = { profileDrawerOpen = false },
                onEditProfileClick = { editProfileOpen = true },
                onSignInClick = { loginOpen = true },
                onHistoryClick = {
                    searchOpen = false
                    detailViewModel.clearAll()
                    libraryViewModel.selectTab(com.ytmrs.android.model.LibraryTab.HISTORY)
                    libraryDetailOpen = true
                    currentTab = NavTab.LIBRARY
                },
                onJamClick = {
                    searchOpen = false
                    detailViewModel.clearAll()
                    currentTab = NavTab.JAM
                },
                onSettingsClick = {
                    searchOpen = false
                    detailViewModel.clearAll()
                    if (currentTab != NavTab.SETTINGS) {
                        settingsReturnTab = currentTab
                    }
                    settingsSection = null
                    currentTab = NavTab.SETTINGS
                },
                onAboutClick = {
                    searchOpen = false
                    detailViewModel.clearAll()
                    if (currentTab != NavTab.SETTINGS) {
                        settingsReturnTab = currentTab
                    }
                    settingsSection = SettingsSection.ABOUT
                    currentTab = NavTab.SETTINGS
                },
                onSignOutClick = {
                    sessionStore.clear()
                    statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_signed_out)
                },
            )

            if (editProfileOpen) {
                EditProfileDialog(
                    currentLocalName = settings.localProfileName,
                    currentLocalPhotoPath = settings.localProfilePhotoPath,
                    session = session,
                    onSave = { newName, newPhoto ->
                        scope.launch {
                            settingsStore.update {
                                it.copy(
                                    localProfileName = newName,
                                    localProfilePhotoPath = newPhoto,
                                )
                            }
                        }
                    },
                    onDismiss = { editProfileOpen = false },
                )
            }

            }

            if (welcomeOpen) {
                WelcomeScreen(
                    initialName = settings.localProfileName ?: session?.accountName,
                    jamActive = jamState.active,
                    onCompleteWithName = { newName ->
                        scope.launch {
                            settingsStore.update {
                                it.copy(
                                    localProfileName = newName ?: it.localProfileName,
                                    hasSeenOnboarding = true,
                                )
                            }
                        }
                    },
                    onSignInWithGoogle = {
                        welcomeOpen = false
                        loginOpen = true
                    },
                    onSkip = {
                        welcomeOpen = false
                    },
                )
            }

            if (castSheetTrack != null) {
                val targetTrack = castSheetTrack!!
                CastDeviceSheet(
                    state = castState,
                    onStartDiscovery = castManager::startDiscovery,
                    onStopDiscovery = castManager::stopDiscovery,
                    onSelectDevice = { routeId ->
                        val pos = if (playerState.currentTrack?.id == targetTrack.id) playerState.positionMs else 0L
                        castManager.selectDevice(routeId, targetTrack, pos)
                    },
                    onDisconnect = castManager::disconnect,
                    onDismiss = { castSheetTrack = null },
                )
            }

            if (loginOpen) {
                GoogleLoginScreen(
                    sessionStore = sessionStore,
                    onLoginSuccess = {
                        loginOpen = false
                        statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_signed_in)
                    },
                    onCancel = { loginOpen = false },
                )
            }

            menuTrack?.let { selectedTrack ->
                val ownedCtx = menuOwnedContext
                TrackOptionsSheet(
                    track = selectedTrack,
                    playbackSpeed = playerState.playbackSpeed,
                    onSetPlaybackSpeed = playerController::setPlaybackSpeed,
                    castDeviceName = if (castState.isConnected) castState.deviceName else null,
                    onCastClick = {
                        castSheetTrack = selectedTrack
                    },
                    onDismiss = {
                        menuTrack = null
                        menuOwnedContext = null
                    },
                    onPlayNext = { track ->
                        val snap = playerController.playNext(track)
                        undoAction = { playerController.restoreQueue(snap) }
                        statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_play_next)
                    },
                    onAddToQueue = { track ->
                        val snap = playerController.addToQueue(track)
                        undoAction = { playerController.restoreQueue(snap) }
                        statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_added_to_queue)
                    },
                    onStartRadio = { track ->
                        val lc = com.ytmrs.android.theme.localizedContext(context)
                        statusNotice = lc.getString(com.ytmrs.android.R.string.notice_starting_radio)
                        undoAction = null
                        scope.launch {
                            runCatching { radioApi.radio(track.id) }
                                .onSuccess { radioTracks ->
                                    val filtered = com.ytmrs.android.playback.RadioFilter.filter(
                                        candidates = radioTracks,
                                        existingQueue = emptyList(),
                                        recentIds = emptySet(),
                                        filterUnreliable = settings.filterUnreliable,
                                        seedTrack = track,
                                    )
                                    val list = listOf(track) + filtered
                                    playerController.playList(list, 0)
                                    statusNotice = if (filtered.isEmpty()) {
                                        lc.getString(com.ytmrs.android.R.string.notice_radio_empty)
                                    } else {
                                        null
                                    }
                                }
                                .onFailure {
                                    statusNotice = lc.getString(com.ytmrs.android.R.string.notice_radio_failed)
                                }
                        }
                    },
                    onGoToAlbum = { albumId ->
                        nowPlayingOpen = false
                        searchOpen = false
                        detailViewModel.open(DetailRoute.Album(albumId))
                    },
                    onGoToArtist = { artistId ->
                        nowPlayingOpen = false
                        searchOpen = false
                        detailViewModel.open(DetailRoute.Artist(artistId))
                    },
                    onAddToPlaylist = { track ->
                        if (session == null) {
                            statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_signin_edit_lists)
                            undoAction = null
                            loginOpen = true
                        } else {
                            if (userPlaylists.isEmpty()) {
                                detailViewModel.refreshLibraryIndex()
                            }
                            addToPlaylistTrack = track
                        }
                    },
                    onRemoveFromPlaylist = if (ownedCtx != null) {
                        { track ->
                            pendingRemoveConfirm = Triple(ownedCtx.first, ownedCtx.second, track to ownedCtx.third)
                        }
                    } else null,
                    isDownloaded = selectedTrack.id in downloadedIds,
                    onDownload = { track ->
                        ensureNotificationPermission()
                        downloadManager.enqueueTrack(track, settings.wifiOnlyDownloads)
                            .onSuccess {
                                undoAction = null
                                statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_downloading_title, track.title)
                            }
                            .onFailure { err ->
                                undoAction = null
                                statusNotice = err.message ?: com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_download_start_failed)
                            }
                    },
                    onDeleteDownload = { track ->
                        scope.launch {
                            handleDeleteDownloadResult(downloadManager.deleteTrack(track.id), isAll = false)
                        }
                    },
                )
            }

            addToPlaylistTrack?.let { track ->
                AddToPlaylistSheet(
                    track = track,
                    playlists = userPlaylists,
                    isLoading = playlistsLoading,
                    onDismiss = { addToPlaylistTrack = null },
                    onSelectPlaylist = { plId, plTitle ->
                        detailViewModel.addTrackToPlaylist(
                            playlistId = plId,
                            playlistTitle = plTitle,
                            track = track,
                            onAuthExpired = handleAuthExpired,
                            onNotice = { msg ->
                                undoAction = null
                                statusNotice = msg
                            },
                        )
                    },
                    onCreatePlaylist = { title ->
                        detailViewModel.createPlaylistWithTrack(
                            title = title,
                            track = track,
                            onAuthExpired = handleAuthExpired,
                            onNotice = { msg ->
                                undoAction = null
                                statusNotice = msg
                            },
                        )
                    },
                )
            }

            pendingRemoveConfirm?.let { (col, idx, trackAndSetId) ->
                val (track, setId) = trackAndSetId
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { pendingRemoveConfirm = null },
                    containerColor = YtmColors.Menu,
                    titleContentColor = YtmColors.Text,
                    textContentColor = YtmColors.TextDim,
                    title = {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.dialog_remove_from_list_title),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                    },
                    text = {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.dialog_remove_from_list_msg, track.title, col.title),
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.5.sp,
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                pendingRemoveConfirm = null
                                detailViewModel.removeTrackFromOwnedPlaylist(
                                    collection = col,
                                    index = idx,
                                    track = track,
                                    setVideoId = setId,
                                    onAuthExpired = handleAuthExpired,
                                    onRemovedWithUndo = { undo ->
                                        undoAction = undo
                                        statusNotice = com.ytmrs.android.theme.localizedContext(context).getString(com.ytmrs.android.R.string.notice_removed_from_list)
                                    },
                                    onError = { msg ->
                                        undoAction = null
                                        statusNotice = msg
                                    },
                                )
                            },
                        ) {
                            Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_remove), color = accent)
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { pendingRemoveConfirm = null },
                        ) {
                            Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_cancel), color = YtmColors.TextDim)
                        }
                    },
                )
            }

            whatsNewRelease?.let { (ver, notes) ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { whatsNewRelease = null },
                    containerColor = YtmColors.Menu,
                    titleContentColor = YtmColors.Text,
                    textContentColor = YtmColors.TextDim,
                    title = {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.whats_new_title, ver),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                    },
                    text = {
                        Text(
                            text = notes.ifBlank { androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.whats_new_default, ver) },
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.5.sp,
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { whatsNewRelease = null },
                        ) {
                            Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_understood), color = accent)
                        }
                    },
                )
            }

            val availableUpdate = updateState as? com.ytmrs.android.update.UpdateUiState.Available
            if (availableUpdate != null && !dismissedUpdateDialog && settings.notifyUpdates && settingsSection != SettingsSection.ABOUT) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { dismissedUpdateDialog = true },
                    containerColor = YtmColors.Menu,
                    titleContentColor = YtmColors.Text,
                    textContentColor = YtmColors.TextDim,
                    title = {
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.update_available_title, availableUpdate.release.tagName),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        )
                    },
                    text = {
                        Text(
                            text = availableUpdate.release.releaseNotes.ifBlank {
                                androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.update_available_desc)
                            },
                            fontFamily = YtmFonts.Inter,
                            fontSize = 13.5.sp,
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                dismissedUpdateDialog = true
                                scope.launch {
                                    com.ytmrs.android.update.AppUpdater.downloadAndInstall(context, availableUpdate.release)
                                }
                            },
                        ) {
                            Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_install), color = accent)
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { dismissedUpdateDialog = true },
                        ) {
                            Text(androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_later), color = YtmColors.TextDim)
                        }
                    },
                )
            }

            statusNotice?.let { notice ->
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                        .clip(RoundedCornerShape(YtmRadii.Panel))
                        .background(YtmColors.Menu.copy(alpha = 0.96f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(YtmRadii.Panel))
                        .clickable {
                            statusNotice = null
                            undoAction = null
                        }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = notice,
                        fontFamily = YtmFonts.Inter,
                        fontSize = 13.5.sp,
                        color = YtmColors.Text,
                    )
                    undoAction?.let { undo ->
                        Text(
                            text = androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.action_undo),
                            fontFamily = YtmFonts.Inter,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                            color = accent,
                            modifier = Modifier.clickable {
                                undo()
                                statusNotice = null
                                undoAction = null
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopSearchBar(
    searchOpen: Boolean,
    query: String,
    displayName: String?,
    photoModel: Any?,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onOpenProfileDrawer: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (searchOpen) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable {
                        focusManager.clearFocus(force = true)
                        keyboard?.hide()
                        onCloseSearch()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(glyph = Lucide.CHEVRON_LEFT, size = 20.sp, tint = YtmColors.Text)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenProfileDrawer),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (photoModel != null) {
                        AsyncImage(
                            model = photoModel,
                            contentDescription = displayName ?: StringsEs.SIGNED_IN_AS,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        LucideIcon(glyph = Lucide.CIRCLE_USER, size = 20.sp, tint = YtmColors.TextDim)
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(YtmRadii.Search))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(YtmRadii.Search))
                .clickable(enabled = !searchOpen, onClick = onOpenSearch)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LucideIcon(glyph = Lucide.SEARCH, size = 20.sp, tint = YtmColors.TextDim)
            Spacer(Modifier.width(10.dp))
            if (searchOpen) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = StringsEs.SEARCH_HINT,
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.sp,
                            color = YtmColors.TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = YtmFonts.Inter,
                            fontSize = 14.sp,
                            color = YtmColors.Text,
                        ),
                        cursorBrush = SolidColor(YtmColors.Text),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus(force = true)
                                keyboard?.hide()
                                onSearchSubmit()
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    LucideIcon(
                        glyph = Lucide.X,
                        size = 16.sp,
                        tint = YtmColors.TextDim,
                        modifier = Modifier.clickable { onQueryChange("") },
                    )
                }
            } else {
                Text(
                    text = StringsEs.SEARCH_HINT,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 14.sp,
                    color = YtmColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                LucideIcon(glyph = Lucide.HEADPHONES, size = 16.sp, tint = YtmColors.TextFaint)
            }
        }
    }
}

@Composable
internal fun PlayerBar(
    state: PlayerUiState,
    accent: Color,
    accentControls: Boolean,
    alwaysShowSeek: Boolean,
    frostedGlass: Boolean,
    onOpenNowPlaying: () -> Unit,
    onOpenQueue: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    hazeState: HazeState? = null,
) {
    val track = state.currentTrack
    val thumbUrl = remember(track?.thumbs) {
        track?.thumbs?.let { Thumb.pick(it, 60) }?.let { Thumb.sized(it, 120) }
    }
    val duration = state.durationMs.coerceAtLeast(1L)
    val fraction = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val playBg = if (accentControls) accent else YtmColors.Text
    val barShape = RoundedCornerShape(GlassNavDefaults.MiniPlayerCornerRadius)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp, max = 96.dp)
            .swipeTrackGesture(
                trackKey = track?.id,
                enabled = track != null,
                canNext = state.canSwipeNext(),
                canPrevious = state.canSwipePrevious(),
                distanceThreshold = 68.dp,
                rotationDivisor = null,
                translationFactor = 0.42f,
                onNext = onNext,
                onPrevious = onPrevious,
            )
            .sondaGlass(shape = barShape, hazeState = hazeState, blurEnabled = frostedGlass)
            .clickable(enabled = track != null, onClick = onOpenNowPlaying),
    ) {
        // Línea fina de progreso dentro del tramo recto superior, sin invadir el bisel ni las esquinas de 32dp
        if (alwaysShowSeek && track != null && state.durationMs > 0L) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 1.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .align(Alignment.TopStart),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(accent),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(YtmRadii.Thumb))
                    .background(Color.White.copy(alpha = 0.07f)),
                contentAlignment = Alignment.Center,
            ) {
                if (thumbUrl != null) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = track?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LucideIcon(glyph = Lucide.MUSIC, size = 18.sp, tint = YtmColors.TextFaint)
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = track?.title ?: StringsEs.NOTHING_PLAYING,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = YtmColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val subtitle = if (track != null) {
                    "${track.artistLine()} · ${formatMs(state.positionMs)} / ${formatMs(state.durationMs)}"
                } else {
                    "0:00 / 0:00"
                }
                Text(
                    text = subtitle,
                    fontFamily = YtmFonts.Inter,
                    fontSize = 11.5.sp,
                    color = YtmColors.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = track != null, onClick = onPrevious),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(
                        glyph = Lucide.SKIP_BACK,
                        size = 20.sp,
                        tint = if (track != null) YtmColors.Text else YtmColors.TextFaint,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = track != null, onClick = onPlayPause),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(playBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.isBuffering && track != null) {
                            CircularProgressIndicator(
                                color = YtmColors.OnText,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            PlayPauseVectorIcon(
                                isPlaying = state.isPlaying,
                                size = 20.dp,
                                tint = YtmColors.OnText,
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = track != null, onClick = onNext),
                    contentAlignment = Alignment.Center,
                ) {
                    LucideIcon(
                        glyph = Lucide.SKIP_FORWARD,
                        size = 20.sp,
                        tint = if (track != null) YtmColors.Text else YtmColors.TextFaint,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BottomNavBar(
    currentTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val capped = androidx.compose.ui.unit.Density(density.density, fontScale = density.fontScale.coerceAtMost(1.2f))
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides capped) {
    val items = listOf(
        Triple(NavTab.HOME, Lucide.HOUSE, StringsEs.NAV_HOME),
        Triple(NavTab.EXPLORE, Lucide.COMPASS, StringsEs.NAV_EXPLORE),
        Triple(NavTab.RADIO, Lucide.RADIO, androidx.compose.ui.res.stringResource(com.ytmrs.android.R.string.nav_radio)),
        Triple(NavTab.LIBRARY, Lucide.LIBRARY, StringsEs.NAV_LIBRARY),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(YtmColors.Bg.copy(alpha = 0.94f))
            .border(width = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (tab, glyph, label) ->
            val selected = tab == currentTab
            val tint = if (selected) YtmColors.Text else YtmColors.TextDim
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) Color.White.copy(alpha = 0.09f) else Color.Transparent)
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 6.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LucideIcon(glyph = glyph, size = 19.sp, tint = tint)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = label,
                    fontFamily = YtmFonts.Inter,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 10.5.sp,
                    color = tint,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}

/**
 * Contenedor animado para [NowPlayingScreen] inspirado en `PlayerSheetKt` de Voxtrona:
 * mantiene la pantalla montada hasta completar el cierre, soporta arrastre vertical con
 * transferencia de velocidad al soltar y usa un resorte críticamente amortiguado sin
 * parpadeos de opacidad durante la apertura y el minimizado.
 */
@Composable
private fun VoxPlayerSheetHost(
    visible: Boolean,
    state: com.ytmrs.android.playback.PlayerUiState,
    reduceMotion: Boolean,
    onDismissRequest: () -> Unit,
    content: @Composable (com.ytmrs.android.playback.PlayerUiState) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val fallbackHeightPx = with(density) {
        LocalConfiguration.current.screenHeightDp.dp.toPx()
    }.coerceAtLeast(1f)
    var sheetHeightPx by remember { mutableFloatStateOf(fallbackHeightPx) }
    var mounted by remember { mutableStateOf(visible) }
    var lastState by remember { mutableStateOf(state) }
    if (state.currentTrack != null) {
        lastState = state
    }

    val closedFraction = remember { Animatable(if (visible) 0f else 1f) }
    var dismissVelocityFraction by remember { mutableFloatStateOf(0f) }

    if (visible && !mounted) {
        mounted = true
    }

    LaunchedEffect(visible, reduceMotion) {
        if (visible) {
            mounted = true
            dismissVelocityFraction = 0f
            if (reduceMotion) {
                closedFraction.animateTo(0f, tween(durationMillis = 140))
            } else {
                closedFraction.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 240f,
                    ),
                )
            }
        } else if (mounted) {
            if (reduceMotion) {
                closedFraction.animateTo(1f, tween(durationMillis = 140))
            } else {
                val initVel = dismissVelocityFraction
                dismissVelocityFraction = 0f
                closedFraction.animateTo(
                    targetValue = 1f,
                    initialVelocity = initVel,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 290f,
                    ),
                )
            }
            mounted = false
        }
    }

    if (!mounted || lastState.currentTrack == null) return

    val nestedConnection = remember(visible, reduceMotion) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (reduceMotion || !visible || source != NestedScrollSource.UserInput) {
                    return androidx.compose.ui.geometry.Offset.Zero
                }
                // Si el usuario ya había empezado a bajar la hoja, permitir subirla antes que el contenido interno
                if (available.y < 0f && closedFraction.value > 0f) {
                    val deltaFrac = available.y / sheetHeightPx.coerceAtLeast(1f)
                    val prev = closedFraction.value
                    val next = (prev + deltaFrac).coerceIn(0f, 1f)
                    scope.launch { closedFraction.snapTo(next) }
                    val consumedY = (next - prev) * sheetHeightPx.coerceAtLeast(1f)
                    return androidx.compose.ui.geometry.Offset(0f, consumedY)
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }

            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: NestedScrollSource,
            ): androidx.compose.ui.geometry.Offset {
                if (reduceMotion || !visible || source != NestedScrollSource.UserInput) {
                    return androidx.compose.ui.geometry.Offset.Zero
                }
                if (available.y > 0f) {
                    val deltaFrac = available.y / sheetHeightPx.coerceAtLeast(1f)
                    val prev = closedFraction.value
                    val next = (prev + deltaFrac).coerceIn(0f, 1f)
                    scope.launch { closedFraction.snapTo(next) }
                    val consumedY = (next - prev) * sheetHeightPx.coerceAtLeast(1f)
                    return androidx.compose.ui.geometry.Offset(0f, consumedY)
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!reduceMotion && visible && closedFraction.value > 0f) {
                    val shouldDismiss = closedFraction.value > 0.25f || available.y > 1450f
                    if (shouldDismiss) {
                        dismissVelocityFraction = (available.y / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 6f)
                        onDismissRequest()
                    } else {
                        val initVel = (available.y / sheetHeightPx.coerceAtLeast(1f)).coerceIn(-4f, 4f)
                        scope.launch {
                            closedFraction.animateTo(
                                targetValue = 0f,
                                initialVelocity = initVel,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 280f,
                                ),
                            )
                        }
                    }
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val frac = closedFraction.value.coerceIn(0f, 1f)
    val scrimAlpha = (0.44f * (1f - frac)).coerceIn(0f, 0.44f)
    val cornerRadius = (28f * frac).coerceIn(0f, 28f).dp

    Box(modifier = Modifier.fillMaxSize()) {
        if (scrimAlpha > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha)),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { sheetHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .nestedScroll(nestedConnection)
                .draggable(
                    orientation = Orientation.Vertical,
                    enabled = visible && !reduceMotion,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (closedFraction.value + delta / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            closedFraction.snapTo(next)
                        }
                    },
                    onDragStopped = { velocityY ->
                        if (closedFraction.value > 0.25f || velocityY > 1450f) {
                            dismissVelocityFraction = (velocityY / sheetHeightPx.coerceAtLeast(1f)).coerceIn(0f, 6f)
                            onDismissRequest()
                        } else {
                            val initVel = (velocityY / sheetHeightPx.coerceAtLeast(1f)).coerceIn(-4f, 4f)
                            scope.launch {
                                closedFraction.animateTo(
                                    targetValue = 0f,
                                    initialVelocity = initVel,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = 280f,
                                    ),
                                )
                            }
                        }
                    },
                )
                .graphicsLayer {
                    if (reduceMotion) {
                        alpha = 1f - frac
                    } else {
                        translationY = frac * sheetHeightPx
                    }
                }
                .then(
                    if (!reduceMotion && frac > 0.005f) {
                        Modifier.clip(RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius))
                    } else {
                        Modifier
                    },
                ),
        ) {
            content(lastState)
        }
    }
}
