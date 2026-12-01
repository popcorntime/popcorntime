package app.popcorntime.tv.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The subset of the OpenID discovery document the TV app reads. */
@Serializable
data class OidcConfig(
    @SerialName("authorization_endpoint") val authorizationEndpoint: String,
    @SerialName("token_endpoint") val tokenEndpoint: String,
    @SerialName("device_authorization_endpoint") val deviceAuthorizationEndpoint: String? = null,
)

@Serializable
internal data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("token_type") val tokenType: String? = null,
)

@Serializable
internal data class ErrorResponse(
    val error: String,
    @SerialName("error_description") val errorDescription: String? = null,
)

/** RFC 8628 section 3.2 device authorization response. */
@Serializable
data class DeviceCode(
    @SerialName("device_code") val deviceCode: String,
    @SerialName("user_code") val userCode: String,
    @SerialName("verification_uri") val verificationUri: String,
    @SerialName("verification_uri_complete") val verificationUriComplete: String? = null,
    @SerialName("expires_in") val expiresIn: Long,
    /** Seconds between polls. RFC 8628 says to use 5 when the server leaves it out. */
    val interval: Long = 5,
)

sealed interface PollResult {
    data class Success(val tokens: Tokens) : PollResult
    data object Pending : PollResult
    data object SlowDown : PollResult
    data object Expired : PollResult
    data object Denied : PollResult
    data class Failed(val cause: Throwable) : PollResult
}

sealed interface RefreshResult {
    data class Success(val tokens: Tokens) : RefreshResult

    /** The server rejected the refresh token, so the user has to sign in again. */
    data object Rejected : RefreshResult

    /** Network or server trouble. Keep the tokens and try again later. */
    data class Failed(val cause: Throwable) : RefreshResult
}

class OAuthException(val error: String, message: String? = null) : Exception(message ?: error)
