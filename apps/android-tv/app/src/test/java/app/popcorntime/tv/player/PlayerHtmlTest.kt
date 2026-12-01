package app.popcorntime.tv.player

import app.popcorntime.tv.data.model.Trailer
import app.popcorntime.tv.data.model.VideoSource
import app.popcorntime.tv.ui.player.playerHtml
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerHtmlTest {
    @Test
    fun `YouTube uses the iframe API with our origin`() {
        val html = playerHtml(Trailer(VideoSource.YOUTUBE, "tFMo3UJ4B4g"))
        assertTrue(html.contains("videoId: 'tFMo3UJ4B4g'"))
        assertTrue(html.contains("origin: 'https://popcorntime.app'"))
        assertTrue(html.contains("PopcornTV.ended()"))
    }

    @Test
    fun `a video ID can't break out into script`() {
        val html = playerHtml(Trailer(VideoSource.YOUTUBE, "x'); alert(1); //"))
        assertTrue(html.contains("videoId: 'xalert1'"))
        assertFalse(html.contains("alert(1)"))
        val rumble = playerHtml(Trailer(VideoSource.RUMBLE, "v1\"><script>"))
        assertTrue(rumble.contains("rumble.com/embed/v1script/"))
    }
}
