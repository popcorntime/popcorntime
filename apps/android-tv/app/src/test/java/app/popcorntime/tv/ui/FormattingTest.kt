package app.popcorntime.tv.ui

import app.popcorntime.tv.data.api.Links
import app.popcorntime.tv.data.model.Trailer
import app.popcorntime.tv.data.model.VideoSource
import app.popcorntime.tv.ui.details.formatRuntime
import app.popcorntime.tv.ui.details.genreLabel
import app.popcorntime.tv.ui.details.priceLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {
    @Test
    fun genres() {
        assertEquals("Science fiction", genreLabel("SCIENCE_FICTION"))
        assertEquals("Tv movie", genreLabel("TV_MOVIE"))
    }

    @Test
    fun prices() {
        assertEquals("Subscription", priceLabel("FLATRATE"))
        assertEquals("Rent", priceLabel("RENT"))
    }

    @Test
    fun runtime() {
        assertEquals("2 h 8 min", formatRuntime("128"))
        assertEquals("45 min", formatRuntime("45"))
        assertEquals("1h 30m", formatRuntime("1h 30m"))
    }

    @Test
    fun links() {
        assertEquals("https://go.popcorntime.app/abc?country=US", Links.watch("abc", "us"))
        assertEquals("https://www.youtube.com/watch?v=xyz", Links.trailer(Trailer(VideoSource.YOUTUBE, "xyz")))
        assertEquals("https://rumble.com/embed/v123/", Links.trailer(Trailer(VideoSource.RUMBLE, "v123")))
    }
}
