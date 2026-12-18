package com.ytmrs.android.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.SearchFilter
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val suggestions: List<String> = emptyList(),
    val history: List<String> = emptyList(),
    val topResult: Card? = null,
    val tracks: List<Track> = emptyList(),
    val cards: List<Card> = emptyList(),
    val allArtists: List<Card> = emptyList(),
    val allAlbums: List<Card> = emptyList(),
    val allVideos: List<Track> = emptyList(),
    val allPlaylists: List<Card> = emptyList(),
    val allPodcasts: List<Card> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val hasSearched: Boolean = false,
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val api: YtmApi = YtmApi()
    private val historyStore = SearchHistoryStore(application)

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var suggestJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { historyStore.load() }
            _state.update { it.copy(history = saved) }
        }
    }

    fun onQueryChange(q: String) {
        _state.update { it.copy(query = q) }
        suggestJob?.cancel()
        if (q.isBlank()) {
            _state.update { it.copy(suggestions = emptyList(), hasSearched = false) }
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

    fun removeHistoryItem(query: String) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) { historyStore.remove(query) }
            _state.update { it.copy(history = updated) }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) { historyStore.clear() }
            _state.update { it.copy(history = updated) }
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
            val updatedHistory = withContext(Dispatchers.IO) { historyStore.add(trimmed) }
            _state.update { it.copy(history = updatedHistory) }
            try {
                when (filter) {
                    SearchFilter.ALL -> {
                        val (rawTracks, rawArtists, rawAlbums, rawVideos, rawPlaylists, rawPodcasts) = coroutineScope {
                            val tracksDef = async { runCatching { api.searchTracks(trimmed, SearchFilter.SONGS) }.getOrDefault(emptyList()) }
                            val artistsDef = async { runCatching { api.searchCards(trimmed, SearchFilter.ARTISTS) }.getOrDefault(emptyList()) }
                            val albumsDef = async { runCatching { api.searchCards(trimmed, SearchFilter.ALBUMS) }.getOrDefault(emptyList()) }
                            val videosDef = async { runCatching { api.searchTracks(trimmed, SearchFilter.VIDEOS) }.getOrDefault(emptyList()) }
                            val playlistsDef = async { runCatching { api.searchCards(trimmed, SearchFilter.PLAYLISTS) }.getOrDefault(emptyList()) }
                            val podcastsDef = async { runCatching { api.searchCards(trimmed, SearchFilter.PODCASTS) }.getOrDefault(emptyList()) }
                            AllSearchBundle(
                                tracks = tracksDef.await(),
                                artists = artistsDef.await(),
                                albums = albumsDef.await(),
                                videos = videosDef.await(),
                                playlists = playlistsDef.await(),
                                podcasts = podcastsDef.await(),
                            )
                        }
                        val tracks = SearchRanker.rankAndFilterTracks(trimmed, rawTracks, allowVideos = false)
                        val artists = SearchRanker.rankCards(trimmed, rawArtists)
                        val albums = SearchRanker.rankCards(trimmed, rawAlbums)
                        val videos = SearchRanker.rankAndFilterTracks(trimmed, rawVideos, allowVideos = true)
                        val playlists = SearchRanker.rankCards(trimmed, rawPlaylists)
                        val podcasts = SearchRanker.rankCards(trimmed, rawPodcasts)
                        val topResult = SearchRanker.pickTopResult(trimmed, tracks, artists, albums)

                        val remainingArtists = if (topResult != null && topResult == artists.firstOrNull()) {
                            artists.drop(1)
                        } else {
                            artists
                        }
                        _state.update {
                            it.copy(
                                isLoading = false,
                                topResult = topResult,
                                tracks = tracks,
                                cards = emptyList(),
                                allArtists = remainingArtists.take(4),
                                allAlbums = albums.take(4),
                                allVideos = videos.take(4),
                                allPlaylists = playlists.take(4),
                                allPodcasts = podcasts.take(3),
                                error = null,
                            )
                        }
                    }
                    SearchFilter.SONGS -> {
                        val tracks = SearchRanker.rankAndFilterTracks(
                            query = trimmed,
                            raw = api.searchTracks(trimmed, SearchFilter.SONGS),
                            allowVideos = false,
                        )
                        _state.update {
                            it.copy(
                                isLoading = false,
                                topResult = null,
                                tracks = tracks,
                                cards = emptyList(),
                                allArtists = emptyList(),
                                allAlbums = emptyList(),
                                allVideos = emptyList(),
                                allPlaylists = emptyList(),
                                allPodcasts = emptyList(),
                                error = null,
                            )
                        }
                    }
                    SearchFilter.VIDEOS -> {
                        val tracks = SearchRanker.rankAndFilterTracks(
                            query = trimmed,
                            raw = api.searchTracks(trimmed, SearchFilter.VIDEOS),
                            allowVideos = true,
                        )
                        _state.update {
                            it.copy(
                                isLoading = false,
                                topResult = null,
                                tracks = tracks,
                                cards = emptyList(),
                                allArtists = emptyList(),
                                allAlbums = emptyList(),
                                allVideos = emptyList(),
                                allPlaylists = emptyList(),
                                allPodcasts = emptyList(),
                                error = null,
                            )
                        }
                    }
                    SearchFilter.ALBUMS, SearchFilter.ARTISTS, SearchFilter.PLAYLISTS, SearchFilter.COMMUNITY -> {
                        val cards = SearchRanker.rankCards(trimmed, api.searchCards(trimmed, filter))
                        _state.update {
                            it.copy(
                                isLoading = false,
                                topResult = null,
                                tracks = emptyList(),
                                cards = cards,
                                allArtists = emptyList(),
                                allAlbums = emptyList(),
                                allVideos = emptyList(),
                                allPlaylists = emptyList(),
                                allPodcasts = emptyList(),
                                error = null,
                            )
                        }
                    }
                    SearchFilter.PODCASTS -> {
                        val (cards, episodes) = coroutineScope {
                            val showsDef = async { api.searchCards(trimmed, SearchFilter.PODCASTS) }
                            val epsDef = async { runCatching { api.searchEpisodes(trimmed) }.getOrDefault(emptyList()) }
                            SearchRanker.rankCards(trimmed, showsDef.await()) to epsDef.await()
                        }
                        _state.update {
                            it.copy(
                                isLoading = false,
                                topResult = null,
                                tracks = episodes,
                                cards = cards,
                                allArtists = emptyList(),
                                allAlbums = emptyList(),
                                allVideos = emptyList(),
                                allPlaylists = emptyList(),
                                allPodcasts = emptyList(),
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

    private data class AllSearchBundle(
        val tracks: List<Track>,
        val artists: List<Card>,
        val albums: List<Card>,
        val videos: List<Track>,
        val playlists: List<Card>,
        val podcasts: List<Card>,
    )
}
