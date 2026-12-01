package app.popcorntime.tv.auth

import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Authorization Code with PKCE for the in-app login page. The redirect URI is the one
 * already registered for the desktop client. The WebView catches it, so nothing listens
 * on port 8085.
 */
class PkceRequest private constructor(
    val codeVerifier: String,
    val state: String,
    val authorizeUrl: String,
) {
    companion object {
        const val REDIRECT_URI = "http://127.0.0.1:8085/callback"

        fun create(
            authorizationEndpoint: String,
            clientId: String,
            random: SecureRandom = SecureRandom(),
        ): PkceRequest {
            val verifier = randomToken(random, 32)
            val state = randomToken(random, 16)
            val url = authorizationEndpoint.toHttpUrl().newBuilder()
                .addQueryParameter("response_type", "code")
                .addQueryParameter("client_id", clientId)
                .addQueryParameter("redirect_uri", REDIRECT_URI)
                .addQueryParameter("scope", SCOPES)
                .addQueryParameter("state", state)
                .addQueryParameter("code_challenge", challengeFor(verifier))
                .addQueryParameter("code_challenge_method", "S256")
                .build()
            return PkceRequest(verifier, state, url.toString())
        }

        fun challengeFor(verifier: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
            return base64Url(digest)
        }

        private fun randomToken(random: SecureRandom, bytes: Int): String =
            base64Url(ByteArray(bytes).also(random::nextBytes))

        private fun base64Url(bytes: ByteArray): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /** True when the WebView is about to load our redirect URI. */
    fun isCallback(url: String): Boolean = url.startsWith(REDIRECT_URI)

    /** Reads the code from the redirect, checking state to block CSRF. */
    fun parseCallback(url: String): CallbackResult {
        val parsed = url.toHttpUrlOrNull() ?: return CallbackResult.Error("invalid_callback")
        parsed.queryParameter("error")?.let { return CallbackResult.Error(it) }
        if (parsed.queryParameter("state") != state) return CallbackResult.Error("state_mismatch")
        val code = parsed.queryParameter("code") ?: return CallbackResult.Error("missing_code")
        return CallbackResult.Code(code)
    }

    sealed interface CallbackResult {
        data class Code(val code: String) : CallbackResult
        data class Error(val error: String) : CallbackResult
    }
}
