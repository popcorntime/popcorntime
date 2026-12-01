package app.popcorntime.tv.data.repo

import app.popcorntime.tv.graphql.HomeCollectionQuery
import app.popcorntime.tv.graphql.fragment.MediaCard
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional

data class HomeRows(
    val topMovies: List<MediaCard>,
    val topShows: List<MediaCard>,
    val newMovies: List<MediaCard>,
    val newShows: List<MediaCard>,
)

class MediaRepository(private val apollo: ApolloClient) {
    suspend fun home(country: String, language: String?): HomeRows {
        val response = apollo.query(HomeCollectionQuery(country, Optional.presentIfNotNull(language))).execute()
        val home = response.data?.homeCollection
            ?: throw response.exception ?: IllegalStateException(response.errors?.firstOrNull()?.message ?: "No data")
        return HomeRows(
            topMovies = home.topMovies.map { it.mediaCard },
            topShows = home.topSeries.map { it.mediaCard },
            newMovies = home.newMovies.map { it.mediaCard },
            newShows = home.newTvshows.map { it.mediaCard },
        )
    }
}
