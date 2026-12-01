package app.popcorntime.tv.ui

import app.popcorntime.tv.data.model.HomeRows
import app.popcorntime.tv.data.model.MediaDetails
import app.popcorntime.tv.data.model.MediaKind
import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.data.model.SearchPage
import app.popcorntime.tv.data.model.Title
import app.popcorntime.tv.data.repo.Catalog
import app.popcorntime.tv.data.repo.PrefsSource
import app.popcorntime.tv.data.repo.UserPrefs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

fun title(id: Int) = Title(id, MediaKind.MOVIE, "Title $id", 2024, null, null, null)

class FakePrefs(var prefs: UserPrefs = UserPrefs("US", "en")) : PrefsSource {
    val saved = mutableListOf<UserPrefs>()
    var fails = false
    private val _updates = MutableSharedFlow<UserPrefs>(extraBufferCapacity = 8)
    override val updates: SharedFlow<UserPrefs> = _updates
    var hasAccountPrefs = true
    override suspend fun current() = prefs
    override suspend fun accountHasPreferences() = hasAccountPrefs
    override suspend fun update(prefs: UserPrefs): UserPrefs {
        if (fails) error("offline")
        saved += prefs
        this.prefs = prefs
        _updates.tryEmit(prefs)
        return prefs
    }
}

val testPrefs = FakePrefs()

class FakeCatalog : Catalog {
    data class SearchCall(val query: String, val after: String?, val kind: MediaKind? = null, val byPopularity: Boolean = false)

    val searchCalls = mutableListOf<SearchCall>()
    var searchResult: (SearchCall) -> SearchPage = { SearchPage(emptyList(), null, false) }

    val reactionCalls = mutableListOf<Reaction?>()
    var reactionFails = false

    var details = MediaDetails(
        id = 1, kind = MediaKind.MOVIE, title = "Title 1", year = 2024, tagline = null, overview = null,
        genres = emptyList(), runtime = null, poster = null, backdrop = null,
        watchOptions = emptyList(), trailers = emptyList(), reaction = null,
    )

    var homeRows = HomeRows(emptyList(), emptyList(), emptyList(), emptyList())
    override suspend fun home(country: String, language: String?) = homeRows

    override suspend fun search(
        country: String,
        language: String?,
        query: String,
        after: String?,
        pageSize: Int,
        kind: MediaKind?,
        byPopularity: Boolean,
    ): SearchPage {
        val call = SearchCall(query, after, kind, byPopularity)
        searchCalls += call
        return searchResult(call)
    }

    override suspend fun details(id: Int, country: String, language: String?) = details

    override suspend fun setReaction(mediaId: Int, reaction: Reaction?) {
        reactionCalls += reaction
        if (reactionFails) error("offline")
    }
}
