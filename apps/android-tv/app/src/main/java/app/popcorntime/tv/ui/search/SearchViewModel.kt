package app.popcorntime.tv.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.popcorntime.tv.data.model.Title
import app.popcorntime.tv.data.repo.Catalog
import app.popcorntime.tv.data.repo.PrefsSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val items: List<Title> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: Boolean = false,
    val endCursor: String? = null,
    val hasNextPage: Boolean = false,
) {
    val noResults: Boolean get() = query.isNotBlank() && !loading && !error && items.isEmpty()
}

/** Results load [debounceMillis] after typing stops, then page with `search` cursors. */
class SearchViewModel(
    private val catalog: Catalog,
    private val prefs: PrefsSource,
    private val debounceMillis: Long = 300,
    private val pageSize: Int = 30,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state

    private var job: Job? = null

    fun onQueryChange(query: String) {
        if (query == _state.value.query) return
        job?.cancel()
        if (query.isBlank()) {
            _state.value = SearchUiState(query = query)
            return
        }
        _state.update { it.copy(query = query, loading = true, error = false) }
        job = viewModelScope.launch {
            delay(debounceMillis)
            fetch(query, after = null)
        }
    }

    /** Call when the last rows of the grid come into view. */
    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || !s.hasNextPage || s.error) return
        _state.update { it.copy(loadingMore = true) }
        job = viewModelScope.launch { fetch(s.query, after = s.endCursor) }
    }

    fun retry() {
        val s = _state.value
        if (s.query.isBlank()) return
        _state.update { it.copy(error = false, loading = s.items.isEmpty(), loadingMore = s.items.isNotEmpty()) }
        job = viewModelScope.launch { fetch(s.query, after = s.endCursor.takeIf { s.items.isNotEmpty() }) }
    }

    private suspend fun fetch(query: String, after: String?) {
        try {
            val p = prefs.current()
            val page = catalog.search(p.country, p.language, query, after, pageSize)
            _state.update { s ->
                if (s.query != query) return@update s
                val merged = if (after == null) page.items else (s.items + page.items).distinctBy { it.id }
                s.copy(
                    items = merged,
                    loading = false,
                    loadingMore = false,
                    error = false,
                    endCursor = page.endCursor,
                    hasNextPage = page.hasNextPage && page.items.isNotEmpty(),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { s ->
                if (s.query != query) s else s.copy(loading = false, loadingMore = false, error = true)
            }
        }
    }
}
