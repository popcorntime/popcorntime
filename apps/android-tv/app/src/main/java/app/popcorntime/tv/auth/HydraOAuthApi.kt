package app.popcorntime.tv.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * Talks to Hydra with plain OkHttp. [http] must not carry the API auth interceptor or
 * authenticator, and must not follow redirects.
 */
class HydraOAuthApi(
    private val http: OkHttpClient,
    private val authServer: String,
    private val clientId: String,
    private val clock: () -> Long = System::currentTimeMillis,
) : OAuthApi {

    private val json = Json { ignoreUnknownKeys = true }
    private val configLock = Mutex()
    @Volatile private var cached: OidcConfig? = null

    override suspend fun config(): OidcConfig = cached ?: configLock.withLock {
        cached ?: loadConfig().also { cached = it }
    }

    private suspend fun loadConfig(): OidcConfig {
        val base = authServer.trimEnd('/')
        return try {
            val request = Request.Builder().url("$base/.well-known/openid-configuration").get().build()
            call(request) { response ->
                if (!response.isSuccessful) throw IOException("Discovery returned ${response.code}")
                json.decodeFromString(OidcConfig.serializer(), response.body!!.string())
            }
        } catch (e: IOException) {
            // Same paths the desktop app uses. Not cached, so the next call tries discovery again.
            return OidcConfig(
                authorizationEndpoint = "$base/oauth2/auth",
                tokenEndpoint = "$base/oauth2/token",
            )
        }
    }

    override suspend fun requestDeviceCode(): DeviceCode {
        val endpoint = config().deviceAuthorizationEndpoint
            ?: throw OAuthException("unsupported_grant_type", "Server has no device_authorization_endpoint")
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("scope", SCOPES)
            .build()
        return call(Request.Builder().url(endpoint).post(body).build()) { response ->
            val text = response.body!!.string()
            if (!response.isSuccessful) throw parseError(text, response.code)
            json.decodeFromString(DeviceCode.serializer(), text)
        }
    }

    override suspend fun pollDeviceToken(deviceCode: String): PollResult = try {
        val body = FormBody.Builder()
            .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
            .add("device_code", deviceCode)
            .add("client_id", clientId)
            .build()
        call(Request.Builder().url(config().tokenEndpoint).post(body).build()) { response ->
            val text = response.body!!.string()
            if (response.isSuccessful) {
                PollResult.Success(parseTokens(text, previousRefreshToken = null))
            } else {
                when (parseError(text, response.code).error) {
                    "authorization_pending" -> PollResult.Pending
                    "slow_down" -> PollResult.SlowDown
                    "expired_token" -> PollResult.Expired
                    "access_denied" -> PollResult.Denied
                    else -> PollResult.Failed(parseError(text, response.code))
                }
            }
        }
    } catch (e: IOException) {
        PollResult.Failed(e)
    }

    override suspend fun exchangeCode(code: String, codeVerifier: String, redirectUri: String): Tokens {
        val body = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("code_verifier", codeVerifier)
            .add("redirect_uri", redirectUri)
            .add("client_id", clientId)
            .build()
        return call(Request.Builder().url(config().tokenEndpoint).post(body).build()) { response ->
            val text = response.body!!.string()
            if (!response.isSuccessful) throw parseError(text, response.code)
            parseTokens(text, previousRefreshToken = null)
        }
    }

    override suspend fun refresh(refreshToken: String): RefreshResult = try {
        val body = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .add("client_id", clientId)
            .build()
        call(Request.Builder().url(config().tokenEndpoint).post(body).build()) { response ->
            val text = response.body!!.string()
            when {
                response.isSuccessful -> RefreshResult.Success(parseTokens(text, refreshToken))
                // invalid_grant (and invalid_client) mean the token is dead, not that the network is.
                response.code in 400..499 -> RefreshResult.Rejected
                else -> RefreshResult.Failed(parseError(text, response.code))
            }
        }
    } catch (e: IOException) {
        RefreshResult.Failed(e)
    }

    /** A refresh response without a refresh token keeps the old one instead of saving an empty value. */
    private fun parseTokens(text: String, previousRefreshToken: String?): Tokens {
        val parsed = json.decodeFromString(TokenResponse.serializer(), text)
        return Tokens(
            accessToken = parsed.accessToken,
            refreshToken = parsed.refreshToken?.takeIf { it.isNotEmpty() } ?: previousRefreshToken,
            expiresAtMillis = parsed.expiresIn?.let { clock() + it * 1000 },
        )
    }

    private fun parseError(text: String, code: Int): OAuthException = try {
        val error = json.decodeFromString(ErrorResponse.serializer(), text)
        OAuthException(error.error, error.errorDescription)
    } catch (e: Exception) {
        OAuthException("http_$code")
    }

    private suspend fun <T> call(request: Request, block: (Response) -> T): T =
        withContext(Dispatchers.IO) { http.newCall(request).execute().use(block) }
}
