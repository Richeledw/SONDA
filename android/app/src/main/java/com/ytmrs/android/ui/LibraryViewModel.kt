package com.ytmrs.android.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ytmrs.android.auth.SessionStore
import com.ytmrs.android.model.Card
import com.ytmrs.android.model.LibraryTab
import com.ytmrs.android.model.Track
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.PLAYLISTS,
    val isLoading: Boolean = false,
    val error: String? = null,
    val cards: List<Card> = emptyList(),
    val tracks: List<Track> = emptyList(),
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val api = YtmApi()
    private val sessionStore = SessionStore.getInstance(application)

    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    fun selectTab(tab: LibraryTab) {
        _state.update { it.copy(selectedTab = tab) }
        loadTab(tab)
    }

    fun loadCurrentTab() {
        loadTab(_state.value.selectedTab)
    }

    fun clear() {
        _state.value = LibraryUiState()
    }

    private fun loadTab(tab: LibraryTab) {
        if (tab == LibraryTab.DOWNLOADS) {
            _state.update { it.copy(isLoading = false, error = null) }
            return
        }
        if (!sessionStore.isSignedIn) {
            _state.update { it.copy(isLoading = false, error = null, cards = emptyList(), tracks = emptyList()) }
            return
        }
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                when (tab) {
                    LibraryTab.PLAYLISTS -> {
                        val list = api.savedPlaylists()
                        _state.update { it.copy(isLoading = false, cards = list, tracks = emptyList()) }
                    }
                    LibraryTab.ALBUMS -> {
                        val list = api.savedAlbums()
                        _state.update { it.copy(isLoading = false, cards = list, tracks = emptyList()) }
                    }
                    LibraryTab.ARTISTS -> {
                        val list = api.subscribedArtists()
                        _state.update { it.copy(isLoading = false, cards = list, tracks = emptyList()) }
                    }
                    LibraryTab.PODCASTS -> {
                        val list = api.savedPodcasts()
                        _state.update { it.copy(isLoading = false, cards = list, tracks = emptyList()) }
                    }
                    LibraryTab.LIKED -> {
                        val list = api.likedSongs()
                        _state.update { it.copy(isLoading = false, tracks = list, cards = emptyList()) }
                    }
                    LibraryTab.HISTORY -> {
                        val list = api.history()
                        _state.update { it.copy(isLoading = false, tracks = list, cards = emptyList()) }
                    }
                    LibraryTab.DOWNLOADS -> {
                        _state.update { it.copy(isLoading = false, error = null) }
                    }
                }
            } catch (e: Exception) {
                Log.e("YTM", "Error cargando Biblioteca (${tab.name}): ${e.message}", e)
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
