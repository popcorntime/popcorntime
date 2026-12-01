package app.popcorntime.tv.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.popcorntime.tv.data.model.MediaDetails
import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.data.model.Title
import app.popcorntime.tv.data.repo.Catalog
import app.popcorntime.tv.data.repo.PrefsSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DetailsUiState {
    data object Loading : DetailsUiState
    data object Error : DetailsUiState
    data class Content(
        val details: MediaDetails,
        val country: String,
        val reactionFailed: Boolean = false,
    ) : DetailsUiState
}

class DetailsViewModel(
    private val id: Int,
    private val catalog: Catalog,
    private val prefs: PrefsSource,
    /** After a reaction saves: liked titles go on the TV's Watch Next watchlist. */
    private val onReacted: (Title, liked: Boolean) -> Unit = { _, _ -> },
) : ViewModel() {
    private val _state = MutableStateFlow<DetailsUiState>(DetailsUiState.Loading)
    val state: StateFlow<DetailsUiState> = _state

    init {
        load()
    }

    fun load() {
        _state.value = DetailsUiState.Loading
        viewModelScope.launch {
            _state.value = try {
                val p = prefs.current()
                DetailsUiState.Content(catalog.details(id, p.country, p.language), p.country)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DetailsUiState.Error
            }
        }
    }

    /** Select on Like when already liked clears it. Shows the change at once and reverts on failure. */
    fun toggle(reaction: Reaction) {
        val content = _state.value as? DetailsUiState.Content ?: return
        val before = content.details.reaction
        val after = if (before == reaction) null else reaction
        _state.value = content.copy(details = content.details.copy(reaction = after), reactionFailed = false)
        viewModelScope.launch {
            try {
                catalog.setReaction(id, after)
                val d = content.details
                onReacted(Title(d.id, d.kind, d.title, d.year, d.poster, d.backdrop, d.overview), after == Reaction.LIKE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { s ->
                    if (s is DetailsUiState.Content) {
                        s.copy(details = s.details.copy(reaction = before), reactionFailed = true)
                    } else {
                        s
                    }
                }
            }
        }
    }
}
