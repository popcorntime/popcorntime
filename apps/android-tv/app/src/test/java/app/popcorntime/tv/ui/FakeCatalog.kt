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

fun title(id: Int) = Title(id, MediaKind.MOVIE, "Title $id", 2024, null, null, null)

val testPrefs = PrefsSource { UserPrefs("US", "en") }

class FakeCatalog : Catalog {
    data class SearchCall(val query: String, val after: String?)

    val searchCalls = mutableListOf<SearchCall>()
    var searchResult: (SearchCall) -> SearchPage = { SearchPage(emptyList(), null, false) }

    val reactionCalls = mutableListOf<Reaction?>()
    var reactionFails = false

    var details = MediaDetails(
        id = 1, kind = MediaKind.MOVIE, title = "Title 1", year = 2024, tagline = null, overview = null,
        genres = emptyList(), runtime = null, poster = null, backdrop = null,
        watchOptions = emptyList(), trailers = emptyList(), reaction = null,
    )

    override suspend fun home(country: String, language: String?) =
        HomeRows(emptyList(), emptyList(), emptyList(), emptyList())

    override suspend fun search(country: String, language: String?, query: String, after: String?, pageSize: Int): SearchPage {
        val call = SearchCall(query, after)
        searchCalls += call
        return searchResult(call)
    }

    override suspend fun details(id: Int, country: String, language: String?) = details

    override suspend fun setReaction(mediaId: Int, reaction: Reaction?) {
        reactionCalls += reaction
        if (reactionFails) error("offline")
    }
}
