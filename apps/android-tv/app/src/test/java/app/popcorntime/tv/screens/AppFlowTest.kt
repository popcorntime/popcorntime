package app.popcorntime.tv.screens

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import app.popcorntime.tv.R
import app.popcorntime.tv.auth.Session
import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.data.repo.UserPrefs
import app.popcorntime.tv.ui.PopcornRoot
import app.popcorntime.tv.ui.theme.PopcornTheme
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class AppFlowTest : ScreenTest() {
    private val graph = FakeGraph()

    private fun start() {
        compose.setContent { PopcornTheme { PopcornRoot(graph) } }
        waitForText("Arrival")
    }

    @Test
    fun `home shows the rows and applies the account language`() {
        start()
        compose.onNodeWithText(str(R.string.home_top_movies)).assertExists()
        compose.onNodeWithText("Severance").assertExists()
        assertEquals(listOf("en"), graph.languages)
    }

    @Test
    fun `D-pad moves from the header into the first row`() {
        start()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithText(str(R.string.nav_search)).assertIsFocused()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        // Focus leaves the header for the first card, and the hero follows it.
        compose.onNode(hasText("Arrival") and isFocused()).assertExists()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.onNode(hasText("Heat") and isFocused()).assertExists()
        compose.onNodeWithText("Overview of Heat").assertExists()
    }

    @Test
    fun `a card opens details, Like saves, Back returns home`() {
        start()
        compose.onNodeWithText("Heat").select()
        waitForText(str(R.string.details_where_to_watch))
        compose.onNodeWithText("Netflix").assertExists()
        compose.onNodeWithText(str(R.string.details_like)).assertIsFocused().select()
        waitFor { graph.catalog.reactionCalls.isNotEmpty() }
        assertEquals(listOf(Reaction.LIKE), graph.catalog.reactionCalls)

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForText(str(R.string.home_top_movies))
    }

    @Test
    fun `settings changes country and language, then signs out`() {
        start()
        compose.onNodeWithText(str(R.string.settings_title)).select()
        waitForText(str(R.string.preferences_country_description))
        scrollToText(str(R.string.country_fr)).select()
        waitFor { graph.preferences.saved.isNotEmpty() }
        assertEquals(UserPrefs("FR", "fr"), graph.preferences.saved.last())
        waitFor { graph.languages.contains("fr") }

        compose.onAllNodesWithText(str(R.string.sign_out)).onFirst().select() // the section
        compose.onAllNodesWithText(str(R.string.sign_out)).onLast().select() // the button
        waitFor { graph.tokenStore.session.value == Session.SignedOut }
        // Signed out is a guest: home again, with a sign-in button.
        waitForText(str(R.string.guest_sign_in))
    }
}
