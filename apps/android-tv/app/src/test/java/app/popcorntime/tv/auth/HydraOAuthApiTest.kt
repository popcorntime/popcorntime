package app.popcorntime.tv.auth

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class HydraOAuthApiTest {
    private val server = MockWebServer()
    private lateinit var api: HydraOAuthApi

    @Before
    fun setUp() {
        server.start()
        api = HydraOAuthApi(OkHttpClient(), server.url("/").toString(), "tv-client", clock = { 1_000L })
    }

    @After
    fun tearDown() = server.shutdown()

    private fun discovery(withDevice: Boolean = true) {
        val base = server.url("/").toString().trimEnd('/')
        val device = if (withDevice) ""","device_authorization_endpoint":"$base/oauth2/device/auth"""" else ""
        server.enqueue(
            MockResponse().setBody(
                """{"authorization_endpoint":"$base/oauth2/auth","token_endpoint":"$base/oauth2/token"$device}""",
            ),
        )
    }

    @Test
    fun `reads endpoints from discovery`() = runTest {
        discovery()
        val config = api.config()
        assertTrue(config.deviceAuthorizationEndpoint!!.endsWith("/oauth2/device/auth"))
        assertEquals("/.well-known/openid-configuration", server.takeRequest().path)
    }

    @Test
    fun `falls back to desktop paths when discovery fails`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        val config = api.config()
        assertTrue(config.tokenEndpoint.endsWith("/oauth2/token"))
        assertNull(config.deviceAuthorizationEndpoint)
    }

    @Test
    fun `maps device poll errors`() = runTest {
        discovery()
        listOf("authorization_pending", "slow_down", "expired_token", "access_denied").forEach {
            server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"$it"}"""))
        }
        assertEquals(PollResult.Pending, api.pollDeviceToken("d"))
        assertEquals(PollResult.SlowDown, api.pollDeviceToken("d"))
        assertEquals(PollResult.Expired, api.pollDeviceToken("d"))
        assertEquals(PollResult.Denied, api.pollDeviceToken("d"))

        server.takeRequest() // discovery
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code"))
        assertTrue(body.contains("client_id=tv-client"))
    }

    @Test
    fun `refresh without a new refresh token keeps the old one`() = runTest {
        discovery()
        server.enqueue(MockResponse().setBody("""{"access_token":"a2","expires_in":3600,"token_type":"bearer"}"""))
        val result = api.refresh("r1")
        assertEquals(RefreshResult.Success(Tokens("a2", "r1", 1_000L + 3_600_000L)), result)
    }

    @Test
    fun `invalid_grant on refresh is a rejection`() = runTest {
        discovery()
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"invalid_grant"}"""))
        assertEquals(RefreshResult.Rejected, api.refresh("r1"))
    }

    @Test
    fun `server error on refresh is a retryable failure`() = runTest {
        discovery()
        server.enqueue(MockResponse().setResponseCode(503))
        assertTrue(api.refresh("r1") is RefreshResult.Failed)
    }
}
