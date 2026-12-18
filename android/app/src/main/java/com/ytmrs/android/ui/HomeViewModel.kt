package com.ytmrs.android.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.ytmrs.android.auth.SessionStore
import com.ytmrs.android.model.Chip
import com.ytmrs.android.model.HomePage
import com.ytmrs.android.model.Shelf
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.YtmApi
import com.ytmrs.android.theme.YtmColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val page: HomePage? = null,
    val selectedParams: String? = null,
    val dynamicAccent: Color = YtmColors.DefaultAccent,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val api = YtmApi()
    private val cacheStore = HomeFeedCacheStore(application)
    private val imageLoader = ImageLoader(application)

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var lastAccentUrl: String? = null
    private var lastLoadedAtMs: Long = 0L
    private var loadJob: Job? = null

    init {
        loadHome(params = null, forceRefresh = false)
    }

    private fun currentCacheKey(params: String?): String {
        val hl = YtmApi.overrideHl ?: Locale.getDefault().language
        val gl = YtmApi.overrideGl ?: Locale.getDefault().country
        val signedIn = SessionStore.current()?.currentSession != null
        return "$hl|$gl|signed=$signedIn|p=${params.orEmpty()}"
    }

    private fun isOnline(): Boolean {
        val cm = getApplication<Application>().getSystemService(ConnectivityManager::class.java) ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun pullToRefresh() {
        if (!isOnline()) {
            _state.update { it.copy(isRefreshing = false) }
            return
        }
        loadHome(params = _state.value.selectedParams, forceRefresh = true)
    }

    fun refreshIfStale() {
        val now = System.currentTimeMillis()
        if (!HomeFeedComposer.isStale(lastLoadedAtMs, now)) return
        if (!isOnline()) return
        loadHome(params = _state.value.selectedParams, forceRefresh = true)
    }

    fun loadHome(
        params: String? = _state.value.selectedParams,
        forceRefresh: Boolean = false,
    ) {
        loadJob?.cancel()
        val cacheKey = currentCacheKey(params)

        loadJob = viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { cacheStore.loadPage(cacheKey) }
            val hasCurrentOrCached = _state.value.page != null && _state.value.selectedParams == params
            if (cached != null && !hasCurrentOrCached) {
                lastLoadedAtMs = cached.savedAtMs
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = null,
                        page = cached.page,
                        selectedParams = params,
                    )
                }
                extractAccentFromHome(cached.page)
            }

            if (!isOnline()) {
                val hasPage = _state.value.page != null
                _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        selectedParams = params,
                        error = if (hasPage) null else friendlyErrorMessage(java.net.UnknownHostException()),
                    )
                }
                return@launch
            }

            val showingPage = _state.value.page != null
            _state.update {
                it.copy(
                    isLoading = !showingPage,
                    isRefreshing = forceRefresh && showingPage,
                    error = null,
                    selectedParams = params,
                )
            }

            try {
                val now = System.currentTimeMillis()
                val seenBefore = withContext(Dispatchers.IO) { cacheStore.loadSeen(now) }
                val signedIn = SessionStore.current()?.currentSession != null
                val rawPage = api.home(
                    params = params,
                    forceFreshVisitor = forceRefresh && !signedIn,
                )

                val combinedShelves = ArrayList<Shelf>(rawPage.shelves)
                var nextContinuation = rawPage.continuation
                var composed = HomeFeedComposer.compose(combinedShelves, seenBefore, now)

                // Si quedan pocas novedades o filas tras priorizar lo no visto, completar con continuaciones reales
                var extraFetches = 0
                while (
                    nextContinuation != null &&
                    extraFetches < 2 &&
                    (composed.size < HomeFeedComposer.MIN_FRESH_SHELVES ||
                        HomeFeedComposer.countFreshItems(composed, seenBefore, now) < HomeFeedComposer.MIN_FRESH_ITEMS)
                ) {
                    val more = runCatching { api.homeMore(nextContinuation!!) }.getOrNull() ?: break
                    combinedShelves.addAll(more.shelves)
                    nextContinuation = more.continuation
                    composed = HomeFeedComposer.compose(combinedShelves, seenBefore, now)
                    extraFetches++
                }

                // Si aún faltan novedades en el Inicio principal, complementar con filas reales de Explorar
                if (
                    params == null &&
                    (composed.size < HomeFeedComposer.MIN_FRESH_SHELVES ||
                        HomeFeedComposer.countFreshItems(composed, seenBefore, now) < HomeFeedComposer.MIN_FRESH_ITEMS)
                ) {
                    val explore = runCatching { api.explore() }.getOrNull()
                    if (explore != null) {
                        val locCtx = com.ytmrs.android.theme.localizedContext(getApplication())
                        if (explore.topSongs.isNotEmpty()) {
                            combinedShelves.add(
                                Shelf(
                                    title = locCtx.getString(com.ytmrs.android.R.string.nav_top_songs),
                                    strapline = null,
                                    strapThumb = null,
                                    kind = ShelfKind.Songs(tracks = explore.topSongs, rows = 4),
                                )
                            )
                        }
                        if (explore.newAlbums.isNotEmpty()) {
                            combinedShelves.add(
                                Shelf(
                                    title = locCtx.getString(com.ytmrs.android.R.string.nav_new_releases),
                                    strapline = null,
                                    strapThumb = null,
                                    kind = ShelfKind.Cards(items = explore.newAlbums),
                                )
                            )
                        }
                        if (explore.charts.isNotEmpty()) {
                            combinedShelves.add(
                                Shelf(
                                    title = locCtx.getString(com.ytmrs.android.R.string.nav_charts),
                                    strapline = null,
                                    strapThumb = null,
                                    kind = ShelfKind.Cards(items = explore.charts),
                                )
                            )
                        }
                        composed = HomeFeedComposer.compose(combinedShelves, seenBefore, now)
                    }
                }

                val finalPage = rawPage.copy(
                    shelves = composed,
                    continuation = nextContinuation,
                )
                val prevShelves = _state.value.page?.shelves.orEmpty()
                if (prevShelves.isNotEmpty()) {
                    val overlap = HomeFeedComposer.overlapPercent(prevShelves, composed)
                    Log.d("YTM", "HomeRenew: shelves=${composed.size}, overlap=${"%.1f".format(overlap)}%, force=$forceRefresh, signedIn=$signedIn")
                }

                lastLoadedAtMs = now
                withContext(Dispatchers.IO) {
                    cacheStore.savePage(cacheKey, now, finalPage)
                    cacheStore.recordSeen(HomeFeedComposer.extractAllKeys(composed), now)
                }

                _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                        page = finalPage,
                    )
                }
                extractAccentFromHome(finalPage)
            } catch (e: Exception) {
                Log.e("YTM", "Error cargando Inicio: ${e.message}", e)
                val hasPage = _state.value.page != null
                _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = if (hasPage) null else friendlyErrorMessage(e),
                    )
                }
            }
        }
    }

    fun selectChip(chip: Chip) {
        val nextParams = if (chip.selected) null else chip.params
        loadHome(nextParams, forceRefresh = false)
    }

    fun loadMore() {
        val current = _state.value
        val token = current.page?.continuation ?: return
        if (current.isLoading || current.isLoadingMore || !isOnline()) return

        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val more = api.homeMore(token)
                val seen = withContext(Dispatchers.IO) { cacheStore.loadSeen(now) }
                _state.update { st ->
                    val existing = st.page ?: return@update st.copy(isLoadingMore = false)
                    val merged = HomeFeedComposer.compose(existing.shelves + more.shelves, seen, now)
                    st.copy(
                        isLoadingMore = false,
                        page = existing.copy(
                            shelves = merged,
                            continuation = more.continuation,
                        ),
                    )
                }
                withContext(Dispatchers.IO) {
                    cacheStore.recordSeen(HomeFeedComposer.extractAllKeys(more.shelves), now)
                }
            } catch (e: Exception) {
                Log.w("YTM", "Error cargando más estantes de Inicio: ${e.message}")
                _state.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    /**
     * Extrae el color de acento dinámico ("accent": "cover") desde la carátula de la pista actual,
     * o desde la primera carátula de Inicio si no hay pista sonando.
     */
    fun updateAccentForTrack(track: Track?) {
        val rawUrl = track?.thumbs?.let { Thumb.pick(it, 120) } ?: return
        extractAccentFromUrl(rawUrl)
    }

    private fun extractAccentFromHome(home: HomePage) {
        if (lastAccentUrl != null) return
        val rawUrl = home.shelves.firstNotNullOfOrNull { shelf ->
            when (val kind = shelf.kind) {
                is ShelfKind.Cards -> kind.items.firstOrNull()?.thumbs?.let { Thumb.pick(it, 120) }
                is ShelfKind.Songs -> kind.tracks.firstOrNull()?.thumbs?.let { Thumb.pick(it, 120) }
            }
        } ?: return
        extractAccentFromUrl(rawUrl)
    }

    private fun extractAccentFromUrl(rawUrl: String) {
        val url = Thumb.sized(rawUrl, 226)
        if (url == lastAccentUrl) return
        lastAccentUrl = url

        viewModelScope.launch {
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    val req = ImageRequest.Builder(getApplication())
                        .data(url)
                        .allowHardware(false)
                        .build()
                    val result = imageLoader.execute(req) as? SuccessResult ?: return@runCatching null
                    val bmp = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                    extractPaletteAccent(bmp)
                }.getOrNull()
            }
            if (extracted != null) {
                Log.d("YTM", "Acento dinámico extraído de carátula: #${Integer.toHexString(extracted.hashCode())}")
                _state.update { it.copy(dynamicAccent = extracted) }
            }
        }
    }

    private fun extractPaletteAccent(bitmap: Bitmap): Color? {
        extractKawarpAccent(bitmap)?.let { return it }
        val palette = Palette.from(bitmap).generate()
        val rgb = palette.getVibrantColor(0)
            .takeIf { it != 0 }
            ?: palette.getLightVibrantColor(0).takeIf { it != 0 }
            ?: palette.getDominantColor(0).takeIf { it != 0 }
            ?: return null
        return Color(rgb)
    }
}
