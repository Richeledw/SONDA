package com.ytmrs.android.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ytmrs.android.model.ExplorePage
import com.ytmrs.android.network.YtmApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExploreUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val page: ExplorePage? = null,
)

class ExploreViewModel(application: Application) : AndroidViewModel(application) {
    private val api = YtmApi()

    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    private var lastCountry: String? = null

    init {
        loadExplore(null)
    }

    fun loadExplore(countryOverride: String? = lastCountry) {
        lastCountry = countryOverride
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val page = api.explore(countryOverride)
                _state.update { it.copy(isLoading = false, error = null, page = page) }
            } catch (e: Exception) {
                Log.e("YTM", "Error cargando Explorar: ${e.message}", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = friendlyErrorMessage(e),
                    )
                }
            }
        }
    }

    fun refreshIfCountryChanged(country: String) {
        val normalized = country.takeIf { it.isNotBlank() }
        if (normalized != lastCountry) {
            loadExplore(normalized)
        }
    }
}
