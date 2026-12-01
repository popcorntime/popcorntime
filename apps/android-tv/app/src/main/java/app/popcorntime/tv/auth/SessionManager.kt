package app.popcorntime.tv.auth

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Signs in, signs out, and refreshes tokens. One refresh runs at a time. */
class SessionManager(
    private val store: TokenStore,
    private val api: OAuthApi,
) {
    private val refreshLock = Mutex()

    suspend fun signIn(tokens: Tokens) = store.save(tokens)

    suspend fun signOut() = store.save(null)

    /**
     * Called after a 401 that was sent with [failedAccessToken]. Returns the access token
     * to retry with, or null when the request should fail.
     *
     * If another caller already refreshed while this one waited on the lock, the stored
     * token differs from [failedAccessToken] and is returned without a second refresh.
     */
    suspend fun refresh(failedAccessToken: String?): String? = refreshLock.withLock {
        val current = store.current ?: return null
        if (current.accessToken != failedAccessToken) return current.accessToken
        val refreshToken = current.refreshToken ?: run {
            store.save(null)
            return null
        }
        when (val result = api.refresh(refreshToken)) {
            is RefreshResult.Success -> {
                store.save(result.tokens)
                result.tokens.accessToken
            }
            RefreshResult.Rejected -> {
                store.save(null)
                null
            }
            is RefreshResult.Failed -> null
        }
    }
}
