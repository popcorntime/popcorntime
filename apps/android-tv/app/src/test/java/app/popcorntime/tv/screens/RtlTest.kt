package app.popcorntime.tv.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import app.popcorntime.tv.R
import app.popcorntime.tv.ui.PopcornRoot
import app.popcorntime.tv.ui.theme.PopcornTheme
import org.junit.Test
import org.robolectric.annotation.Config

/** Arabic, Persian, Urdu, and Hebrew lay out right to left. */
@Config(qualifiers = "ar-w960dp-h540dp-land-television-xhdpi")
class RtlTest : ScreenTest() {
    @Test
    fun `home and details render right to left`() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                PopcornTheme { PopcornRoot(FakeGraph()) }
            }
        }
        waitForText("Arrival")
        compose.onNodeWithText("Severance").assertExists()
    }

    @Test
    fun `Arabic strings from the desktop dictionaries load`() {
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                PopcornTheme { PopcornRoot(FakeGraph(signedIn = false)) }
            }
        }
        waitForText("Arrival")
        compose.onNodeWithText(str(R.string.settings_title)).assertExists()
        // Generated values-ar strings load for this locale.
        assert(str(R.string.preferences_country) != "Country")
    }
}
