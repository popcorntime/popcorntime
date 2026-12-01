package app.popcorntime.tv.channels

import android.net.Uri
import androidx.core.net.toUri

/** Links the TV home screen opens the app with. */
object DeepLinks {
    const val SCHEME = "popcorntime"

    fun home(): Uri = "$SCHEME://home".toUri()

    fun details(id: Int): Uri = "$SCHEME://details/$id".toUri()

    /** The title a link points at, or null for home or anything unknown. */
    fun detailsId(uri: Uri?): Int? {
        if (uri?.scheme != SCHEME || uri.host != "details") return null
        return uri.pathSegments.firstOrNull()?.toIntOrNull()
    }
}
