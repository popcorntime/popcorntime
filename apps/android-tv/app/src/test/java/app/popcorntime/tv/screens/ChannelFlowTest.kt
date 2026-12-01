package app.popcorntime.tv.screens

import androidx.compose.ui.test.onNodeWithText
import app.popcorntime.tv.R
import app.popcorntime.tv.channels.DeepLinks
import app.popcorntime.tv.ui.PopcornRoot
import app.popcorntime.tv.ui.theme.PopcornTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelFlowTest : ScreenTest() {
    private val graph = FakeGraph()

    @Test
    fun `a program on the home screen opens its details`() {
        compose.setContent { PopcornTheme { PopcornRoot(graph, deepLink = DeepLinks.details(1)) } }
        waitForText(str(R.string.details_where_to_watch))
    }

    @Test
    fun `a liked title goes on the Watch Next watchlist`() {
        compose.setContent { PopcornTheme { PopcornRoot(graph, deepLink = DeepLinks.details(1)) } }
        waitForText(str(R.string.details_where_to_watch))
        compose.onNodeWithText(str(R.string.details_like)).select()
        waitFor { graph.homeChannels.watchlist.isNotEmpty() }
        assertEquals(setOf(1), graph.homeChannels.watchlist)
    }

    @Test
    fun `changing country refreshes the home screen row`() {
        compose.setContent { PopcornTheme { PopcornRoot(graph) } }
        waitForText("Arrival")
        compose.onNodeWithText(str(R.string.settings_title)).select()
        waitForText(str(R.string.preferences_country_description))
        scrollToText(str(R.string.country_fr)).select()
        waitFor { graph.channelSyncs > 0 }
    }
}
