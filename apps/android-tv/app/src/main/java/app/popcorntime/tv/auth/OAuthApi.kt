package app.popcorntime.tv.auth

/** Calls to the Hydra OAuth server. Split out so flows can be tested with a fake. */
interface OAuthApi {
    suspend fun config(): OidcConfig
    suspend fun requestDeviceCode(): DeviceCode
    suspend fun pollDeviceToken(deviceCode: String): PollResult
    suspend fun exchangeCode(code: String, codeVerifier: String, redirectUri: String): Tokens
    suspend fun refresh(refreshToken: String): RefreshResult
}

internal const val SCOPES = "openid offline profile"
