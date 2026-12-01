package app.popcorntime.tv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.popcorntime.tv.data.model.HomeRows
import app.popcorntime.tv.data.repo.Catalog
import app.popcorntime.tv.data.repo.PrefsSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Content(val rows: HomeRows) : HomeUiState
    data object Error : HomeUiState
}

class HomeViewModel(private val catalog: Catalog, private val prefs: PrefsSource) : ViewModel() {
    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state

    init {
        load()
        // A new country or language in settings changes every row.
        viewModelScope.launch { prefs.updates.collect { load() } }
    }

    fun load() {
        _state.value = HomeUiState.Loading
        viewModelScope.launch {
            _state.value = runCatching {
                val p = prefs.current()
                catalog.home(p.country, p.language)
            }.fold(onSuccess = { HomeUiState.Content(it) }, onFailure = { HomeUiState.Error })
        }
    }
}
