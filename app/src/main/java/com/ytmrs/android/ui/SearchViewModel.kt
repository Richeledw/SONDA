package com.ytmrs.android.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.SearchFilter
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.SONGS,
    val suggestions: List<String> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val cards: List<Card> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasSearched: Boolean = false,
)

class SearchViewModel(
    private val api: YtmApi = YtmApi(),
) : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var suggestJob: Job? = null
    private var searchJob: Job? = null

    fun onQueryChange(q: String) {
        _state.update { it.copy(query = q) }
        suggestJob?.cancel()
        if (q.isBlank()) {
            _state.update { it.copy(suggestions = emptyList()) }
            return
        }
        suggestJob = viewModelScope.launch {
            delay(220L)
            try {
                val items = api.searchSuggestions(q)
                _state.update { it.copy(suggestions = items) }
            } catch (e: Exception) {
                Log.w("YTM", "Sugerencias fallaron: ${e.message}")
            }
        }
    }

    fun selectFilter(filter: SearchFilter) {
        _state.update { it.copy(filter = filter) }
        val q = _state.value.query
        if (q.isNotBlank()) {
            search(q, filter)
        }
    }

    fun search(
        query: String = _state.value.query,
        filter: SearchFilter = _state.value.filter,
    ) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return

        suggestJob?.cancel()
        searchJob?.cancel()
        _state.update {
            it.copy(
                query = trimmed,
                filter = filter,
                suggestions = emptyList(),
                isLoading = true,
                error = null,
                hasSearched = true,
            )
        }

        searchJob = viewModelScope.launch {
            try {
                when (filter) {
                    SearchFilter.SONGS, SearchFilter.VIDEOS -> {
                        val tracks = api.searchTracks(trimmed, filter)
                        _state.update {
                            it.copy(
                                isLoading = false,
                                tracks = tracks,
                                cards = emptyList(),
                                error = null,
                            )
                        }
                    }
                    SearchFilter.ALBUMS, SearchFilter.ARTISTS, SearchFilter.PLAYLISTS, SearchFilter.COMMUNITY -> {
                        val cards = api.searchCards(trimmed, filter)
                        _state.update {
                            it.copy(
                                isLoading = false,
                                tracks = emptyList(),
                                cards = cards,
                                error = null,
                            )
                        }
                    }
                    SearchFilter.PODCASTS -> {
                        val (cards, episodes) = coroutineScope {
                            val showsDef = async { api.searchCards(trimmed, SearchFilter.PODCASTS) }
                            val epsDef = async { runCatching { api.searchEpisodes(trimmed) }.getOrDefault(emptyList()) }
                            showsDef.await() to epsDef.await()
                        }
                        _state.update {
                            it.copy(
                                isLoading = false,
                                tracks = episodes,
                                cards = cards,
                                error = null,
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("YTM", "Error en búsqueda: ${e.message}", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = friendlyErrorMessage(e),
                    )
                }
            }
        }
    }
}
