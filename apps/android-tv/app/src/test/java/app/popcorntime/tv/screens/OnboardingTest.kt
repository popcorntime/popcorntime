package app.popcorntime.tv.screens

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import app.popcorntime.tv.R
import app.popcorntime.tv.ui.PopcornRoot
import app.popcorntime.tv.ui.theme.PopcornTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingTest : ScreenTest() {
    @Test
    fun `first run shows desktop's welcome, manifesto, and timeline, then home`() {
        val graph = FakeGraph(signedIn = false, onboarded = false)
        compose.setContent { PopcornTheme { PopcornRoot(graph) } }
        waitForText(str(R.string.onboarding_hello))
        compose.onNodeWithText(str(R.string.onboarding_next)).assertIsFocused().select()
        waitForText(str(R.string.onboarding_skip))
        compose.onNodeWithText(str(R.string.onboarding_skip)).assertIsFocused().select()
        waitForText(str(R.string.timeline_tv))
        compose.onNodeWithText(str(R.string.onboarding_finish)).assertIsFocused().select()

        waitForText("Arrival")
        assertTrue(graph.settings.settings.value!!.onboardingComplete)
    }

    @Test
    fun `a new account goes through preferences, providers, favorites, and terms`() {
        val graph = FakeGraph(signedIn = true).apply { preferences.hasAccountPrefs = false }
        compose.setContent { PopcornTheme { PopcornRoot(graph) } }
        waitForText(str(R.string.onboarding_country_title))
        compose.onNodeWithText(str(R.string.onboarding_providers_continue)).select()
        waitFor { graph.preferences.saved.isNotEmpty() }

        waitForText(str(R.string.onboarding_providers_title))
        waitForText("Zed") // the heaviest provider, first under Popular
        compose.onNodeWithText("Zed").select()
        waitFor { graph.providers.favorites.isNotEmpty() }
        assertEquals("z" to true, graph.providers.favorites.single())
        compose.onNodeWithText(str(R.string.onboarding_providers_continue)).assertIsFocused().select()

        waitForText(str(R.string.onboarding_favorites_title))
        compose.onNodeWithText(str(R.string.onboarding_favorites_continue)).assertIsFocused().select()

        waitForText(str(R.string.tos_title))
        compose.onNodeWithText(str(R.string.tos_accept)).assertIsFocused().select()
        waitForText(str(R.string.home_top_movies))
        assertTrue(graph.settings.settings.value!!.tosAccepted)
    }

    @Test
    fun `analytics is a switch in settings, off until turned on`() {
        val graph = FakeGraph()
        compose.setContent { PopcornTheme { PopcornRoot(graph) } }
        waitForText("Arrival")
        compose.onNodeWithText(str(R.string.settings_title)).select()
        waitForText(str(R.string.settings_analytics))
        compose.onAllNodesWithText(str(R.string.settings_analytics)).onFirst().select()
        waitForText(str(R.string.settings_analytics_description))
        compose.onAllNodesWithText(str(R.string.settings_analytics))[1].select()
        waitFor { graph.analytics.isOn }
        assertTrue(graph.settings.settings.value!!.enableAnalytics)
        assertEquals(listOf("home", "settings"), graph.analytics.screens)
    }
}
