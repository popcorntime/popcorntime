package app.popcorntime.tv.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the current tokens in memory and persists them. [current] is updated before
 * [save] returns, so a retried request always sees the new access token.
 */
interface TokenStore {
    /** Null until [load] finishes. Then [Session.SignedOut] or [Session.SignedIn]. */
    val session: StateFlow<Session?>
    val current: Tokens? get() = (session.value as? Session.SignedIn)?.tokens

    suspend fun load()
    suspend fun save(tokens: Tokens?)
}

sealed interface Session {
    data object SignedOut : Session
    data class SignedIn(val tokens: Tokens) : Session
}

class InMemoryTokenStore(initial: Tokens? = null) : TokenStore {
    private val state = MutableStateFlow<Session?>(initial.toSession())
    override val session: StateFlow<Session?> = state
    override suspend fun load() {
        if (state.value == null) state.value = Session.SignedOut
    }
    override suspend fun save(tokens: Tokens?) {
        state.value = tokens.toSession()
    }
}

internal fun Tokens?.toSession(): Session = if (this == null) Session.SignedOut else Session.SignedIn(this)
