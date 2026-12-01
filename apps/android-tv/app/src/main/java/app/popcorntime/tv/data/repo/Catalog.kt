package app.popcorntime.tv.data.repo

import app.popcorntime.tv.data.model.HomeRows
import app.popcorntime.tv.data.model.MediaDetails
import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.data.model.SearchPage

/** Read and write titles. Split out so ViewModels can be tested with a fake. */
interface Catalog {
    suspend fun home(country: String, language: String?): HomeRows
    suspend fun search(country: String, language: String?, query: String, after: String?, pageSize: Int): SearchPage
    suspend fun details(id: Int, country: String, language: String?): MediaDetails
    suspend fun setReaction(mediaId: Int, reaction: Reaction?)
}
