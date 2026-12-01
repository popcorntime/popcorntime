package app.popcorntime.tv.auth

import kotlinx.serialization.Serializable

@Serializable
data class Tokens(
    val accessToken: String,
    val refreshToken: String?,
    /** Wall-clock expiry in epoch milliseconds, when the server sent `expires_in`. */
    val expiresAtMillis: Long? = null,
) {
    override fun toString(): String =
        "Tokens(accessToken=****, refreshToken=${refreshToken?.let { "****" }}, expiresAtMillis=$expiresAtMillis)"
}
