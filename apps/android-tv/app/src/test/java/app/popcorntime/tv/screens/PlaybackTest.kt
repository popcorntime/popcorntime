package app.popcorntime.tv.screens

import android.app.Application
import androidx.compose.ui.test.onNodeWithText
import app.popcorntime.tv.R
import app.popcorntime.tv.ui.PopcornRoot
import app.popcorntime.tv.ui.theme.PopcornTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.Shadows.shadowOf

class PlaybackTest : ScreenTest() {
    private val graph = FakeGraph()

    private fun openDetails() {
        compose.setContent { PopcornTheme { PopcornRoot(graph) } }
        waitForText("Arrival")
        compose.onNodeWithText("Heat").select()
        waitForText(str(R.string.details_where_to_watch))
    }

    @Test
    fun `a trailer plays inside the app and Back returns to details`() {
        openDetails()
        scrollToText(str(R.string.details_trailer, 1, "YouTube")).select()
        waitFor { compose.onAllNodes(androidx.compose.ui.test.hasText(str(R.string.details_where_to_watch))).fetchSemanticsNodes().isEmpty() }
        // Nothing was handed to another app.
        assertEquals(null, shadowOf(context as Application).nextStartedActivity)

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForText(str(R.string.details_where_to_watch))
    }

    @Test
    fun `a provider opens its own address, so its TV app can take it`() {
        openDetails()
        compose.onNodeWithText("Netflix").select()
        var opened: String? = null
        waitFor {
            opened = opened ?: shadowOf(context as Application).nextStartedActivity?.dataString
            opened != null
        }
        assertEquals("https://www.netflix.com/title/80117470", opened)
    }
}
