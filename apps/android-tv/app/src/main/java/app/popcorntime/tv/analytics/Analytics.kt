package app.popcorntime.tv.analytics

import android.content.Context
import com.posthog.PostHog
import com.posthog.android.PostHogAndroid
import com.posthog.android.PostHogAndroidConfig

/** Anonymous usage data, off until the person turns it on in Settings, as on desktop. */
interface Analytics {
    /** False when the build has no analytics key; Settings then hides the switch. */
    val available: Boolean
    fun setEnabled(enabled: Boolean)
    fun screen(name: String)
}

object NoAnalytics : Analytics {
    override val available = false
    override fun setEnabled(enabled: Boolean) = Unit
    override fun screen(name: String) = Unit
}

/** PostHog, set up like desktop's: opted out by default, no session recording. */
class PostHogAnalytics(context: Context, apiKey: String, host: String) : Analytics {
    override val available = true

    init {
        val config = PostHogAndroidConfig(apiKey = apiKey, host = host).apply {
            optOut = true
            captureScreenViews = false // Screens are sent by name from navigation instead.
            captureDeepLinks = false
            sessionReplay = false
        }
        PostHogAndroid.setup(context.applicationContext, config)
    }

    override fun setEnabled(enabled: Boolean) {
        if (enabled) {
            PostHog.optIn()
        } else {
            PostHog.optOut()
            PostHog.reset()
        }
    }

    override fun screen(name: String) = PostHog.screen(name)
}
