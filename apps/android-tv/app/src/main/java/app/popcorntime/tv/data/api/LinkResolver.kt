package app.popcorntime.tv.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Follows a watch link's redirects to the provider's own address. */
fun interface LinkResolver {
    suspend fun resolve(url: String): String
}

/**
 * `go.popcorntime.app` links redirect to the provider. Opening the provider's address directly lets
 * Android hand it to the provider's TV app (Netflix, Prime Video, Tubi) instead of needing a browser.
 * Any failure returns the original link.
 */
class HttpLinkResolver(private val http: OkHttpClient) : LinkResolver {
    override suspend fun resolve(url: String): String = withContext(Dispatchers.IO) {
        runCatching {
            http.newCall(Request.Builder().url(url).head().build()).execute().use { it.request.url.toString() }
        }.getOrDefault(url)
    }
}
