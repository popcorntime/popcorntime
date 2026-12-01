package app.popcorntime.tv.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.net.Uri

/**
 * Opens [url] in whatever app handles it: a provider's app, YouTube, or a browser.
 * Returns false when nothing on the TV can open it, which is common on TVs with no browser.
 */
fun Context.openUrl(url: String): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
}

/** Opens Google Play on a search for [appName], so the person can install the provider's app. */
fun Context.openPlayStoreSearch(appName: String): Boolean =
    openUrl("market://search?q=${Uri.encode(appName)}&c=apps")
