package app.popcorntime.tv.data.model

enum class MediaKind { MOVIE, SHOW }

/** A title as it appears on a card in a row or grid. */
data class Title(
    val id: Int,
    val kind: MediaKind,
    val title: String,
    val year: Int?,
    val poster: String?,
    val backdrop: String?,
    val overview: String?,
)

data class HomeRows(
    val topMovies: List<Title>,
    val topShows: List<Title>,
    val newMovies: List<Title>,
    val newShows: List<Title>,
)

data class SearchPage(
    val items: List<Title>,
    val endCursor: String?,
    val hasNextPage: Boolean,
)

enum class Reaction { LIKE, DISLIKE }

enum class VideoSource { YOUTUBE, RUMBLE }

data class Trailer(val source: VideoSource, val videoId: String)

/** Where to watch a title, one row per provider offer. */
data class WatchOption(
    val providerId: String,
    val providerName: String,
    val logo: String?,
    val urlHash: String,
    val priceTypes: List<String>,
)

data class MediaDetails(
    val id: Int,
    val kind: MediaKind,
    val title: String,
    val year: Int?,
    val tagline: String?,
    val overview: String?,
    val genres: List<String>,
    val runtime: String?,
    val poster: String?,
    val backdrop: String?,
    val watchOptions: List<WatchOption>,
    val trailers: List<Trailer>,
    val reaction: Reaction?,
)
