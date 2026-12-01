package app.popcorntime.tv.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.popcorntime.tv.AppContainer
import app.popcorntime.tv.data.repo.HomeRows
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Content(val rows: HomeRows) : HomeUiState
    data object Error : HomeUiState
}

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state

    init {
        load()
    }

    fun load() {
        _state.value = HomeUiState.Loading
        viewModelScope.launch {
            _state.value = runCatching {
                val prefs = container.preferencesRepository.current()
                container.mediaRepository.home(prefs.country, prefs.language)
            }.fold(onSuccess = { HomeUiState.Content(it) }, onFailure = { HomeUiState.Error })
        }
    }
}
