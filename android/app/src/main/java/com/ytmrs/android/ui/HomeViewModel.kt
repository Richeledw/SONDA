package com.ytmrs.android.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.ytmrs.android.model.Chip
import com.ytmrs.android.model.HomePage
import com.ytmrs.android.model.ShelfKind
import com.ytmrs.android.model.Thumb
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.YtmApi
import com.ytmrs.android.theme.YtmColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HomeUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val page: HomePage? = null,
    val selectedParams: String? = null,
    val dynamicAccent: Color = YtmColors.DefaultAccent,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val api = YtmApi()
    private val imageLoader = ImageLoader(application)

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var lastAccentUrl: String? = null

    init {
        loadHome(null)
    }

    fun loadHome(params: String? = _state.value.selectedParams) {
        _state.update {
            it.copy(
                isLoading = true,
                error = null,
                selectedParams = params,
            )
        }
        viewModelScope.launch {
            try {
                val home = api.home(params)
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = null,
                        page = home,
                    )
                }
                extractAccentFromHome(home)
            } catch (e: Exception) {
                Log.e("YTM", "Error cargando Inicio: ${e.message}", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = friendlyErrorMessage(e),
                    )
                }
            }
        }
    }

    fun selectChip(chip: Chip) {
        val nextParams = if (chip.selected) null else chip.params
        loadHome(nextParams)
    }

    fun loadMore() {
        val current = _state.value
        val token = current.page?.continuation ?: return
        if (current.isLoading || current.isLoadingMore) return

        _state.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            try {
                val more = api.homeMore(token)
                _state.update { st ->
                    val existing = st.page ?: return@update st.copy(isLoadingMore = false)
                    st.copy(
                        isLoadingMore = false,
                        page = existing.copy(
                            shelves = existing.shelves + more.shelves,
                            continuation = more.continuation,
                        ),
                    )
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
