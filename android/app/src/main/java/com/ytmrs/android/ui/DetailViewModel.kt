package com.ytmrs.android.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ytmrs.android.model.ArtistPage
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.CollectionPage
import com.ytmrs.android.model.DetailRoute
import com.ytmrs.android.model.LyricsResult
import com.ytmrs.android.model.MoodPage
import com.ytmrs.android.model.SongRating
import com.ytmrs.android.model.Target
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.LyricsClient
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val stack: List<DetailRoute> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val collection: CollectionPage? = null,
    val artist: ArtistPage? = null,
    val mood: MoodPage? = null,
) {
    val current: DetailRoute? get() = stack.lastOrNull()
}

data class LyricsUiState(
    val isLoading: Boolean = false,
    val result: LyricsResult? = null,
    val selectedSourceIndex: Int = 0,
)

class DetailViewModel(
    private val api: YtmApi = YtmApi(),
    private val lyricsClient: LyricsClient = LyricsClient(api),
) : ViewModel() {

    private val _detail = MutableStateFlow(DetailUiState())
    val detail: StateFlow<DetailUiState> = _detail.asStateFlow()

    private val _lyrics = MutableStateFlow(LyricsUiState())
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()

    private val _rating = MutableStateFlow<SongRating?>(null)
    val rating: StateFlow<SongRating?> = _rating.asStateFlow()

    private val _savedAlbumIds = MutableStateFlow<Set<String>>(emptySet())
    val savedAlbumIds: StateFlow<Set<String>> = _savedAlbumIds.asStateFlow()

    private val _savedPlaylistIds = MutableStateFlow<Set<String>>(emptySet())
    val savedPlaylistIds: StateFlow<Set<String>> = _savedPlaylistIds.asStateFlow()

    private val _userPlaylists = MutableStateFlow<List<Card>>(emptyList())
    val userPlaylists: StateFlow<List<Card>> = _userPlaylists.asStateFlow()

    private val _playlistsLoading = MutableStateFlow(false)
    val playlistsLoading: StateFlow<Boolean> = _playlistsLoading.asStateFlow()

    private var detailJob: Job? = null
    private var lyricsJob: Job? = null
    private var translateJob: Job? = null
    private var ratingJob: Job? = null
    private var lastLyricsId: String? = null
    private var lastLyricsDurationSec: Int = 0
    private val translationCache = HashMap<String, List<String?>>()

    fun open(route: DetailRoute) {
        _detail.update { it.copy(stack = it.stack + route) }
        loadRoute(route)
    }

    fun pop() {
        val nextStack = _detail.value.stack.dropLast(1)
        _detail.update { it.copy(stack = nextStack, collection = null, artist = null, mood = null, error = null) }
        nextStack.lastOrNull()?.let(::loadRoute)
    }

    fun retry() {
        _detail.value.current?.let(::loadRoute)
    }

    fun clearAll() {
        detailJob?.cancel()
        _detail.value = DetailUiState()
    }

    private fun loadRoute(route: DetailRoute) {
        detailJob?.cancel()
        _detail.update { it.copy(isLoading = true, error = null, collection = null, artist = null, mood = null) }
        detailJob = viewModelScope.launch {
            try {
                when (route) {
                    is DetailRoute.Album -> {
                        val album = api.album(route.id)
                        _detail.update { it.copy(isLoading = false, collection = album) }
                    }
                    is DetailRoute.Playlist -> {
                        val pl = api.playlist(route.id)
                        _detail.update { it.copy(isLoading = false, collection = pl) }
                    }
                    is DetailRoute.Artist -> {
                        val art = api.artist(route.id)
                        _detail.update { it.copy(isLoading = false, artist = art) }
                    }
                    is DetailRoute.Mood -> {
                        val m = api.mood(route.params)
                        _detail.update { it.copy(isLoading = false, mood = m) }
                    }
                }
            } catch (e: Exception) {
                Log.e("YTM", "Error cargando detalle $route: ${e.message}", e)
                _detail.update { it.copy(isLoading = false, error = friendlyErrorMessage(e)) }
            }
        }
    }

    fun loadMorePlaylist() {
        val st = _detail.value
        val col = st.collection ?: return
        val token = col.continuation ?: return
        if (st.isLoading || st.isLoadingMore) return

        _detail.update { it.copy(isLoadingMore = true) }
        viewModelScope.launch {
            try {
                val (more, moreIds, nextToken) = api.playlistMore(token)
                _detail.update { cur ->
                    val currentCol = cur.collection ?: return@update cur.copy(isLoadingMore = false)
                    cur.copy(
                        isLoadingMore = false,
                        collection = currentCol.copy(
                            tracks = currentCol.tracks + more,
                            setIds = currentCol.setIds + moreIds,
                            continuation = nextToken,
                        ),
                    )
                }
            } catch (e: Exception) {
                Log.w("YTM", "Error cargando más de playlist: ${e.message}")
                _detail.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun ensureLyricsFor(track: Track?, durationMs: Long) {
        if (track == null) return
        val durSec = (durationMs / 1000L).toInt().takeIf { it > 0 } ?: track.durationSec ?: 0
        val needsRetryWithDuration = track.id == lastLyricsId &&
            lastLyricsDurationSec <= 0 &&
            durSec > 0 &&
            !_lyrics.value.isLoading &&
            _lyrics.value.result?.sources?.none { it.synced } == true
        if (track.id == lastLyricsId && !needsRetryWithDuration && (_lyrics.value.result != null || _lyrics.value.isLoading)) return
        lastLyricsId = track.id
        lastLyricsDurationSec = durSec

        lyricsJob?.cancel()
        if (!needsRetryWithDuration) {
            _lyrics.value = LyricsUiState(isLoading = true, result = null, selectedSourceIndex = 0)
        }
        lyricsJob = viewModelScope.launch {
            val res = lyricsClient.fetchLyrics(track, durSec.takeIf { it > 0 })
            _lyrics.value = LyricsUiState(
                isLoading = false,
                result = res,
                selectedSourceIndex = 0,
            )
        }
    }

    fun selectLyricsSource(index: Int) {
        _lyrics.update { it.copy(selectedSourceIndex = index) }
    }

    fun searchLyricsManual(trackId: String, query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        lyricsJob?.cancel()
        _lyrics.update { it.copy(isLoading = true) }
        lyricsJob = viewModelScope.launch {
            val found = runCatching { lyricsClient.searchLrclibManual(clean) }.getOrNull().orEmpty()
            val existing = _lyrics.value.result?.takeIf { it.videoId == trackId }?.sources.orEmpty()
            val merged = (found + existing).distinctBy { it.providerName }
            _lyrics.value = LyricsUiState(
                isLoading = false,
                result = LyricsResult(videoId = trackId, sources = merged),
                selectedSourceIndex = 0,
            )
        }
    }

    fun importLocalLyrics(trackId: String, rawText: String, sourceLabel: String) {
        val source = lyricsClient.parseImportedLyrics(rawText, sourceLabel) ?: return
        val existing = _lyrics.value.result?.takeIf { it.videoId == trackId }?.sources.orEmpty()
        val merged = listOf(source) + existing.filterNot { it.providerName == source.providerName }
        _lyrics.value = LyricsUiState(
            isLoading = false,
            result = LyricsResult(videoId = trackId, sources = merged),
            selectedSourceIndex = 0,
        )
    }

    fun ensureTranslations(targetLang: String, enabled: Boolean) {
        if (!enabled) return
        val res = _lyrics.value.result ?: return
        val idx = _lyrics.value.selectedSourceIndex.coerceIn(0, (res.sources.size - 1).coerceAtLeast(0))
        val src = res.sources.getOrNull(idx) ?: return
        if (src.lines.isEmpty()) return

        val cacheKey = "${res.videoId}|${src.providerName}|$targetLang"
        val cached = translationCache[cacheKey]
        if (cached != null && cached.size == src.lines.size) {
            applyTranslations(res.videoId, idx, cached)
            return
        }

        translateJob?.cancel()
        translateJob = viewModelScope.launch {
            val texts = src.lines.map { it.text }
            val translated = runCatching { lyricsClient.translateLines(texts, targetLang) }.getOrNull() ?: return@launch
            translationCache[cacheKey] = translated
            applyTranslations(res.videoId, idx, translated)
        }
    }

    private fun applyTranslations(videoId: String, sourceIdx: Int, translated: List<String?>) {
        _lyrics.update { cur ->
            val res = cur.result ?: return@update cur
            if (res.videoId != videoId) return@update cur
            val src = res.sources.getOrNull(sourceIdx) ?: return@update cur
            if (src.lines.size != translated.size) return@update cur
            val updatedLines = src.lines.mapIndexed { i, line ->
                line.copy(translation = translated[i] ?: line.translation)
            }
            val updatedSources = res.sources.toMutableList()
            updatedSources[sourceIdx] = src.copy(lines = updatedLines)
            cur.copy(result = res.copy(sources = updatedSources))
        }
    }

    fun refreshRating(videoId: String?) {
        ratingJob?.cancel()
        if (videoId == null) {
            _rating.value = null
            return
        }
        ratingJob = viewModelScope.launch {
            _rating.value = runCatching { api.songRating(videoId) }.getOrNull()
        }
    }

    fun toggleLike(videoId: String) {
        val current = _rating.value
        val next = if (current == SongRating.LIKE) SongRating.INDIFFERENT else SongRating.LIKE
        _rating.value = next
        viewModelScope.launch {
            runCatching { api.setLike(videoId, next == SongRating.LIKE) }
                .onFailure { _rating.value = current }
        }
    }

    fun toggleDislike(videoId: String) {
        val current = _rating.value
        val next = if (current == SongRating.DISLIKE) SongRating.INDIFFERENT else SongRating.DISLIKE
        _rating.value = next
        viewModelScope.launch {
            runCatching {
                if (next == SongRating.DISLIKE) api.dislike(videoId) else api.setLike(videoId, false)
            }.onFailure { _rating.value = current }
        }
    }

    fun refreshLibraryIndex() {
        viewModelScope.launch {
            _playlistsLoading.value = true
            runCatching { api.savedAlbums() }.onSuccess { albums ->
                _savedAlbumIds.value = albums.mapNotNull { (it.target as? Target.Album)?.id }.toSet()
            }
            runCatching { api.savedPlaylists() }.onSuccess { playlists ->
                _userPlaylists.value = playlists
                _savedPlaylistIds.value = playlists.mapNotNull {
                    (it.target as? Target.Playlist)?.id?.removePrefix("VL")
                }.toSet()
            }
            _playlistsLoading.value = false
        }
    }

    fun clearLibraryIndex() {
        _savedAlbumIds.value = emptySet()
        _savedPlaylistIds.value = emptySet()
        _userPlaylists.value = emptyList()
    }

    fun toggleSaveCollection(
        collection: CollectionPage,
        save: Boolean,
        onAuthExpired: () -> Unit,
        onNotice: (String) -> Unit,
    ) {
        val saveId = collection.saveId ?: return
        val key = collection.id.removePrefix("VL")
        val targetFlow = if (collection.isAlbum) _savedAlbumIds else _savedPlaylistIds
        val prev = targetFlow.value
        targetFlow.value = if (save) prev + key else prev - key
        onNotice(
            if (save) appString(com.ytmrs.android.R.string.notice_saved_library)
            else appString(com.ytmrs.android.R.string.notice_removed_library)
        )

        viewModelScope.launch {
            runCatching { api.saveCollection(saveId, save) }
                .onFailure { err ->
                    targetFlow.value = prev
                    if (err is YtmApi.YtmAuthException) {
                        onAuthExpired()
                    } else {
                        onNotice(appString(com.ytmrs.android.R.string.notice_library_update_failed, err.message.orEmpty()))
                    }
                }
        }
    }

    fun addTrackToPlaylist(
        playlistId: String,
        playlistTitle: String,
        track: Track,
        onAuthExpired: () -> Unit,
        onNotice: (String) -> Unit,
    ) {
        onNotice(appString(com.ytmrs.android.R.string.notice_adding_to_list, playlistTitle))
        viewModelScope.launch {
            runCatching { api.addVideosToPlaylist(playlistId, listOf(track.id)) }
                .onSuccess {
                    onNotice(appString(com.ytmrs.android.R.string.notice_added_to_list, playlistTitle))
                    if (_detail.value.collection?.id?.removePrefix("VL") == playlistId.removePrefix("VL")) {
                        retry()
                    }
                }
                .onFailure { err ->
                    if (err is YtmApi.YtmAuthException) {
                        onAuthExpired()
                    } else {
                        onNotice(appString(com.ytmrs.android.R.string.detail_add_failed, err.message.orEmpty()))
                    }
                }
        }
    }

    fun createPlaylistWithTrack(
        title: String,
        track: Track,
        onAuthExpired: () -> Unit,
        onNotice: (String) -> Unit,
    ) {
        onNotice(appString(com.ytmrs.android.R.string.notice_creating_list, title))
        viewModelScope.launch {
            runCatching { api.createPlaylist(title, track.id) }
                .onSuccess { newId ->
                    val newCard = Card(
                        title = title,
                        subtitle = appString(com.ytmrs.android.R.string.detail_private_playlist),
                        thumbs = track.thumbs,
                        target = Target.Playlist(newId),
                        round = false,
                    )
                    _userPlaylists.update { listOf(newCard) + it }
                    _savedPlaylistIds.update { it + newId.removePrefix("VL") }
                    onNotice(appString(com.ytmrs.android.R.string.notice_added_new_list, title))
                }
                .onFailure { err ->
                    if (err is YtmApi.YtmAuthException) {
                        onAuthExpired()
                    } else {
                        onNotice(friendlyErrorText(err.message, appString(com.ytmrs.android.R.string.notice_list_create_failed)))
                    }
                }
        }
    }

    fun createPlaylist(
        title: String,
        onAuthExpired: () -> Unit,
        onNotice: (String) -> Unit,
    ) {
        onNotice(appString(com.ytmrs.android.R.string.notice_creating_list, title))
        viewModelScope.launch {
            runCatching { api.createPlaylist(title, null) }
                .onSuccess { newId ->
                    val newCard = Card(
                        title = title,
                        subtitle = appString(com.ytmrs.android.R.string.detail_private_playlist),
                        thumbs = emptyList(),
                        target = Target.Playlist(newId),
                        round = false,
                    )
                    _userPlaylists.update { listOf(newCard) + it }
                    _savedPlaylistIds.update { it + newId.removePrefix("VL") }
                    onNotice(appString(com.ytmrs.android.R.string.notice_list_created, title))
                }
                .onFailure { err ->
                    if (err is YtmApi.YtmAuthException) {
                        onAuthExpired()
                    } else {
                        onNotice(friendlyErrorText(err.message, appString(com.ytmrs.android.R.string.notice_list_create_failed)))
                    }
                }
        }
    }

    fun removeTrackFromOwnedPlaylist(
        collection: CollectionPage,
        index: Int,
        track: Track,
        setVideoId: String,
        onAuthExpired: () -> Unit,
        onRemovedWithUndo: (undo: () -> Unit) -> Unit,
        onError: (String) -> Unit,
    ) {
        val prevTracks = collection.tracks
        val prevSetIds = collection.setIds
        if (index !in prevTracks.indices) return

        val nextTracks = prevTracks.toMutableList().apply { removeAt(index) }
        val nextSetIds = prevSetIds.toMutableList().apply { if (index in indices) removeAt(index) }
        _detail.update { cur ->
            val col = cur.collection ?: return@update cur
            if (col.id != collection.id) return@update cur
            cur.copy(collection = col.copy(tracks = nextTracks, setIds = nextSetIds))
        }

        viewModelScope.launch {
            runCatching { api.removeVideoFromPlaylist(collection.id, track.id, setVideoId) }
                .onSuccess {
                    onRemovedWithUndo {
                        _detail.update { cur ->
                            val col = cur.collection ?: return@update cur
                            if (col.id != collection.id) return@update cur
                            val restoredTracks = col.tracks.toMutableList().apply {
                                add(index.coerceAtMost(size), track)
                            }
                            val restoredSetIds = col.setIds.toMutableList().apply {
                                add(index.coerceAtMost(size), null)
                            }
                            cur.copy(collection = col.copy(tracks = restoredTracks, setIds = restoredSetIds))
                        }
                        viewModelScope.launch {
                            runCatching {
                                api.addVideosToPlaylist(collection.id, listOf(track.id), skipDuplicates = true)
                            }.onSuccess {
                                if (_detail.value.collection?.id == collection.id) retry()
                            }
                        }
                    }
                }
                .onFailure { err ->
                    _detail.update { cur ->
                        val col = cur.collection ?: return@update cur
                        if (col.id != collection.id) return@update cur
                        cur.copy(collection = col.copy(tracks = prevTracks, setIds = prevSetIds))
                    }
                    if (err is YtmApi.YtmAuthException) {
                        onAuthExpired()
                    } else {
                        onError(appString(com.ytmrs.android.R.string.notice_remove_list_failed, err.message.orEmpty()))
                    }
                }
        }
    }
}
