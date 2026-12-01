package app.popcorntime.tv.screens

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import app.popcorntime.tv.R
import app.popcorntime.tv.auth.Tokens
import app.popcorntime.tv.data.repo.UserPrefs
import app.popcorntime.tv.ui.PopcornRoot
import app.popcorntime.tv.ui.theme.PopcornTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** The API serves home rows without an account, so signing in is optional. */
class GuestModeTest : ScreenTest() {
    private val graph = FakeGraph(signedIn = false)

    private fun start() {
        compose.setContent { PopcornTheme { PopcornRoot(graph) } }
        waitForText("Arrival")
    }

    @Test
    fun `signed out opens home with a sign-in button`() {
        start()
        compose.onNodeWithText(str(R.string.home_top_movies)).assertExists()
        compose.onNodeWithText(str(R.string.guest_sign_in)).assertExists()
    }

    @Test
    fun `details asks to sign in, then shows the title after signing in`() {
        start()
        compose.onNodeWithText("Heat").select()
        waitForText(str(R.string.guest_details))
        compose.onNodeWithText(str(R.string.guest_sign_in)).assertIsFocused().select()
        waitForText(str(R.string.login_start))

        runBlocking { graph.sessionManager.signIn(Tokens("a", "r")) }
        // Back on details, now with the account.
        waitForText(str(R.string.details_where_to_watch))
    }

    @Test
    fun `search asks to sign in`() {
        start()
        compose.onNodeWithText(str(R.string.nav_search)).select()
        waitForText(str(R.string.guest_search))
    }

    @Test
    fun `a guest can change country, and favorites ask to sign in`() {
        start()
        compose.onNodeWithText(str(R.string.settings_title)).select()
        waitForText(str(R.string.preferences_country_description))
        scrollToText(str(R.string.country_de)).select()
        waitFor { graph.preferences.saved.isNotEmpty() }
        assertEquals(UserPrefs("DE", "de"), graph.preferences.saved.last())

        compose.onAllNodesWithText(str(R.string.watch_preferences_title)).onFirst().select()
        waitForText(str(R.string.guest_favorites))
    }
}
