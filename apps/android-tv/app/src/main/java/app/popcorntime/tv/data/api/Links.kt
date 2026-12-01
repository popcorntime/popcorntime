package app.popcorntime.tv.data.api

import app.popcorntime.tv.data.model.Trailer
import app.popcorntime.tv.data.model.VideoSource

object Links {
    fun watch(urlHash: String, country: String): String =
        "https://go.popcorntime.app/$urlHash?country=${country.uppercase()}"

    /** YouTube links open in the YouTube TV app when it's installed. */
    fun trailer(trailer: Trailer): String = when (trailer.source) {
        VideoSource.YOUTUBE -> "https://www.youtube.com/watch?v=${trailer.videoId}"
        VideoSource.RUMBLE -> "https://rumble.com/embed/${trailer.videoId}/"
    }
}
