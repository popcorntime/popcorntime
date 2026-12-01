package app.popcorntime.tv.screens

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import java.time.Duration
import org.robolectric.Shadows.shadowOf
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Runs Compose screens on a simulated 1080p TV (960 x 540 dp at xhdpi).
 * Robolectric stands in for a device, so these run in the normal unit test task.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
abstract class ScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    protected val context: Context get() = ApplicationProvider.getApplicationContext()

    protected fun str(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    /**
     * Waits for [condition], moving Robolectric's clock forward as it goes. The main looper's
     * clock is simulated, so delays (a debounce, a poll) only pass when the test advances it.
     */
    protected fun waitFor(timeoutMillis: Long = 5_000, condition: () -> Boolean) {
        var waited = 0L
        while (true) {
            compose.waitForIdle()
            if (condition()) return
            if (waited >= timeoutMillis) throw AssertionError("Condition not met after $timeoutMillis ms of app time")
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(STEP_MILLIS))
            compose.mainClock.advanceTimeBy(STEP_MILLIS)
            waited += STEP_MILLIS
        }
    }

    /** Waits for text that appears after a coroutine finishes (a fake load, a debounce). */
    protected fun waitForText(text: String, timeoutMillis: Long = 5_000) =
        waitFor(timeoutMillis) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    /** Select on the remote. TV buttons and cards react to keys, not touch, so this uses the click action. */
    protected fun SemanticsNodeInteraction.select(): SemanticsNodeInteraction =
        performSemanticsAction(SemanticsActions.OnClick)

    /** Scrolls whichever list holds [text] until that row is composed, then returns it. */
    protected fun scrollToText(text: String): SemanticsNodeInteraction {
        val lists = compose.onAllNodes(hasScrollToNodeAction())
        val count = lists.fetchSemanticsNodes().size
        for (i in 0 until count) {
            if (runCatching { lists[i].performScrollToNode(hasText(text)) }.isSuccess) break
        }
        return compose.onNode(hasText(text))
    }

    private companion object {
        const val STEP_MILLIS = 50L
    }
}
