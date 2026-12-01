package app.popcorntime.tv.auth

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.TimeoutCancellationException
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL

class SocketLoopbackReceiverTest {
    private fun freePort() = ServerSocket(0).use { it.localPort }

    private fun get(url: String): Pair<Int, String?> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        return conn.responseCode to conn.getHeaderField("Location")
    }

    @Test
    fun `returns the callback and sends the browser to the success page`() = runBlocking {
        val port = freePort()
        val receiver = SocketLoopbackReceiver(port, successUrl = "https://example.test/ok")
        val result = async { receiver.awaitCallback(5_000) }
        // Wait for the listener, then check other paths get a 404 and the listener keeps going.
        var other: Pair<Int, String?>? = null
        repeat(100) { if (other == null) other = runCatching { get("http://127.0.0.1:$port/favicon.ico") }.getOrNull() ?: run { delay(20); null } }
        assertEquals(404, other?.first)
        val answer = get("http://127.0.0.1:$port/callback?code=c&state=s")
        assertEquals(302 to "https://example.test/ok", answer)
        assertEquals("http://127.0.0.1:$port/callback?code=c&state=s", result.await())
    }

    @Test(expected = TimeoutCancellationException::class)
    fun `gives up when nobody comes back`() = runBlocking<Unit> {
        SocketLoopbackReceiver(freePort()).awaitCallback(300)
    }
}
