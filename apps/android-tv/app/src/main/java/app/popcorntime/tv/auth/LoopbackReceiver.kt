package app.popcorntime.tv.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.coroutines.coroutineContext

/** Waits for the browser to come back to the redirect URI, as desktop's local server does. */
fun interface LoopbackReceiver {
    /** Returns the full callback URL, or throws when the port is busy or time runs out. */
    suspend fun awaitCallback(timeoutMillis: Long): String
}

/**
 * A minimal HTTP listener on 127.0.0.1:[port], the redirect URI registered for the desktop client.
 * It answers the callback with the same success page desktop shows, then closes.
 */
class SocketLoopbackReceiver(
    private val port: Int = 8085,
    private val successUrl: String = "https://watch.popcorntime.app/auth/success",
) : LoopbackReceiver {
    override suspend fun awaitCallback(timeoutMillis: Long): String = withContext(Dispatchers.IO) {
        withTimeout(timeoutMillis) {
            ServerSocket(port, 1, InetAddress.getLoopbackAddress()).use { server ->
                server.soTimeout = 500 // Wake up to notice cancellation.
                var callback: String? = null
                while (callback == null) {
                    coroutineContext.ensureActive()
                    callback = try {
                        server.accept().use(::answer)
                    } catch (e: SocketTimeoutException) {
                        null
                    }
                }
                callback
            }
        }
    }

    /** Answers one request. Returns the callback URL, or null for any other path (a favicon, say). */
    private fun answer(socket: Socket): String? {
        val requestLine = socket.getInputStream().bufferedReader().readLine().orEmpty()
        val path = requestLine.split(" ").getOrNull(1).orEmpty()
        val out = socket.getOutputStream()
        val isCallback = path.startsWith("/callback")
        val response = if (isCallback) {
            "HTTP/1.1 302 Found\r\nLocation: $successUrl\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        } else {
            "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        }
        out.write(response.toByteArray())
        out.flush()
        return if (isCallback) "http://127.0.0.1:$port$path" else null
    }
}
