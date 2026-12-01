package app.popcorntime.tv.data.repo

import app.popcorntime.tv.data.model.HomeRows
import app.popcorntime.tv.data.model.MediaDetails
import app.popcorntime.tv.data.model.MediaKind
import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.data.model.SearchPage
import app.popcorntime.tv.data.model.Title
import app.popcorntime.tv.data.model.Trailer
import app.popcorntime.tv.data.model.VideoSource
import app.popcorntime.tv.data.model.WatchOption
import app.popcorntime.tv.graphql.HomeCollectionQuery
import app.popcorntime.tv.graphql.MediaQuery
import app.popcorntime.tv.graphql.SearchQuery
import app.popcorntime.tv.graphql.SetReactionMutation
import app.popcorntime.tv.graphql.fragment.MediaCard
import app.popcorntime.tv.graphql.type.SearchArguments
import app.popcorntime.tv.graphql.type.SortKey
import app.popcorntime.tv.graphql.type.UserReactionType
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Optional
import app.popcorntime.tv.graphql.type.MediaKind as ApiMediaKind
import app.popcorntime.tv.graphql.type.VideoSource as ApiVideoSource

class MediaRepository(private val apollo: ApolloClient) : Catalog {

    override suspend fun home(country: String, language: String?): HomeRows {
        val home = apollo.query(HomeCollectionQuery(country, Optional.presentIfNotNull(language)))
            .execute().dataOrThrow().homeCollection
            ?: return HomeRows(emptyList(), emptyList(), emptyList(), emptyList())
        return HomeRows(
            topMovies = home.topMovies.map { it.mediaCard.toTitle() },
            topShows = home.topSeries.map { it.mediaCard.toTitle() },
            newMovies = home.newMovies.map { it.mediaCard.toTitle() },
            newShows = home.newTvshows.map { it.mediaCard.toTitle() },
        )
    }

    override suspend fun search(
        country: String,
        language: String?,
        query: String,
        after: String?,
        pageSize: Int,
        kind: MediaKind?,
        byPopularity: Boolean,
    ): SearchPage {
        val result = apollo.query(
            SearchQuery(
                country = country,
                language = Optional.presentIfNotNull(language),
                query = Optional.present(query),
                first = Optional.present(pageSize),
                after = Optional.presentIfNotNull(after),
                arguments = Optional.presentIfNotNull(
                    kind?.let { SearchArguments(kind = Optional.present(if (it == MediaKind.SHOW) ApiMediaKind.TV_SHOW else ApiMediaKind.MOVIE)) },
                ),
                sortKey = Optional.present(if (byPopularity) SortKey.POSITION else SortKey.ID),
            ),
        ).execute().dataOrThrow().search
        return SearchPage(
            items = result.nodes.map { it.mediaCard.toTitle() },
            endCursor = result.pageInfo.endCursor,
            hasNextPage = result.pageInfo.hasNextPage,
        )
    }

    override suspend fun details(id: Int, country: String, language: String?): MediaDetails {
        val media = apollo.query(MediaQuery(id, country, Optional.presentIfNotNull(language)))
            .execute().dataOrThrow().media
            ?: throw NoSuchElementException("Title $id not found")
        val reaction = media.onMovie?.reaction ?: media.onTVShow?.reaction
        return MediaDetails(
            id = media.id,
            kind = media.kind.toKind(),
            title = media.title,
            year = media.year,
            tagline = media.tagline,
            overview = media.overview,
            genres = media.genres.map { it.rawValue },
            runtime = media.onMovie?.runtime,
            poster = media.poster,
            backdrop = media.backdrop,
            watchOptions = media.availabilities.map {
                WatchOption(
                    providerId = it.providerId,
                    providerName = it.providerName,
                    logo = it.logo,
                    urlHash = it.urlHash,
                    priceTypes = it.pricesType.orEmpty().map { type -> type.rawValue },
                )
            },
            trailers = media.videos.mapNotNull { video ->
                when (video.source) {
                    ApiVideoSource.YOUTUBE -> Trailer(VideoSource.YOUTUBE, video.videoId)
                    ApiVideoSource.RUMBLE -> Trailer(VideoSource.RUMBLE, video.videoId)
                    else -> null
                }
            },
            reaction = when (reaction) {
                UserReactionType.LIKE -> Reaction.LIKE
                UserReactionType.DISLIKE -> Reaction.DISLIKE
                else -> null
            },
        )
    }

    override suspend fun setReaction(mediaId: Int, reaction: Reaction?) {
        val apiReaction = when (reaction) {
            Reaction.LIKE -> UserReactionType.LIKE
            Reaction.DISLIKE -> UserReactionType.DISLIKE
            null -> null
        }
        val ok = apollo.mutation(SetReactionMutation(mediaId, Optional.present(apiReaction)))
            .execute().dataOrThrow().setReaction
        check(ok) { "Server didn't save the reaction" }
    }
}

private fun MediaCard.toTitle() = Title(
    id = id,
    kind = kind.toKind(),
    title = title,
    year = year,
    poster = poster,
    backdrop = backdrop,
    overview = overview,
)

private fun ApiMediaKind.toKind() = if (this == ApiMediaKind.TV_SHOW) MediaKind.SHOW else MediaKind.MOVIE

private fun <D : Operation.Data> ApolloResponse<D>.dataOrThrow(): D =
    data ?: throw exception ?: IllegalStateException(errors?.firstOrNull()?.message ?: "No data")
