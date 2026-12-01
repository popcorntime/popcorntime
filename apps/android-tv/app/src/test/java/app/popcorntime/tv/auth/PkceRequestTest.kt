package app.popcorntime.tv.auth

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceRequestTest {
    @Test
    fun `challenge matches RFC 7636 appendix B`() {
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            PkceRequest.challengeFor("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
        )
    }

    @Test
    fun `authorize url carries every required parameter`() {
        val req = PkceRequest.create("https://accounts.example.test/oauth2/auth", "client-1")
        val url = req.authorizeUrl.toHttpUrl()
        assertEquals("code", url.queryParameter("response_type"))
        assertEquals("client-1", url.queryParameter("client_id"))
        assertEquals(PkceRequest.REDIRECT_URI, url.queryParameter("redirect_uri"))
        assertEquals("openid offline profile", url.queryParameter("scope"))
        assertEquals("S256", url.queryParameter("code_challenge_method"))
        assertEquals(PkceRequest.challengeFor(req.codeVerifier), url.queryParameter("code_challenge"))
        assertEquals(req.state, url.queryParameter("state"))
    }

    @Test
    fun `callback with matching state yields the code`() {
        val req = PkceRequest.create("https://a.test/auth", "c")
        val result = req.parseCallback("${PkceRequest.REDIRECT_URI}?code=xyz&state=${req.state}")
        assertEquals(PkceRequest.CallbackResult.Code("xyz"), result)
    }

    @Test
    fun `callback with wrong state is rejected`() {
        val req = PkceRequest.create("https://a.test/auth", "c")
        val result = req.parseCallback("${PkceRequest.REDIRECT_URI}?code=xyz&state=forged")
        assertEquals(PkceRequest.CallbackResult.Error("state_mismatch"), result)
    }

    @Test
    fun `callback error is passed through`() {
        val req = PkceRequest.create("https://a.test/auth", "c")
        val result = req.parseCallback("${PkceRequest.REDIRECT_URI}?error=access_denied&state=${req.state}")
        assertEquals(PkceRequest.CallbackResult.Error("access_denied"), result)
    }

    @Test
    fun `only the redirect uri counts as a callback`() {
        val req = PkceRequest.create("https://a.test/auth", "c")
        assertTrue(req.isCallback("http://127.0.0.1:8085/callback?code=1"))
        assertFalse(req.isCallback("https://accounts.popcorntime.app/login"))
    }
}
