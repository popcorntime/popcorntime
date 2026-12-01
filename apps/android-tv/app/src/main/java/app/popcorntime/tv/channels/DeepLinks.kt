package app.popcorntime.tv.channels

import android.net.Uri

/** Links the TV home screen opens the app with. */
object DeepLinks {
    const val SCHEME = "popcorntime"

    fun home(): Uri = Uri.parse("$SCHEME://home")

    fun details(id: Int): Uri = Uri.parse("$SCHEME://details/$id")

    /** The title a link points at, or null for home or anything unknown. */
    fun detailsId(uri: Uri?): Int? {
        if (uri?.scheme != SCHEME || uri.host != "details") return null
        return uri.pathSegments.firstOrNull()?.toIntOrNull()
    }
}
