package app.popcorntime.tv.data

import app.popcorntime.tv.data.api.HttpLinkResolver
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkResolverTest {
    private val server = MockWebServer().apply { start() }
    private val resolver = HttpLinkResolver(OkHttpClient())

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `follows redirects to the provider's address`() = runTest {
        val final = server.url("/title/42").toString()
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", final))
        server.enqueue(MockResponse().setResponseCode(200))
        assertEquals(final, resolver.resolve(server.url("/go/hash").toString()))
    }

    @Test
    fun `keeps the original link when the request fails`() = runTest {
        val dead = "http://127.0.0.1:1/go/hash"
        assertEquals(dead, resolver.resolve(dead))
    }
}
