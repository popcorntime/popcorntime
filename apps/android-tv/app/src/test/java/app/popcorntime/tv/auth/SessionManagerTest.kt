package app.popcorntime.tv.auth

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionManagerTest {
    @Test
    fun `concurrent 401s trigger exactly one refresh`() = runTest {
        val store = InMemoryTokenStore(Tokens("old", "r1"))
        val api = FakeOAuthApi(refreshResult = RefreshResult.Success(Tokens("new", "r2"))).apply {
            refreshDelay = { delay(100) }
        }
        val session = SessionManager(store, api)

        val results = List(5) { async { session.refresh("old") } }.awaitAll()

        assertEquals(List(5) { "new" }, results)
        assertEquals(1, api.refreshCount.get())
        assertEquals(Tokens("new", "r2"), store.current)
    }

    @Test
    fun `stale 401 reuses the token already refreshed`() = runTest {
        val store = InMemoryTokenStore(Tokens("newer", "r"))
        val api = FakeOAuthApi()
        assertEquals("newer", SessionManager(store, api).refresh("old"))
        assertEquals(0, api.refreshCount.get())
    }

    @Test
    fun `rejected refresh signs out`() = runTest {
        val store = InMemoryTokenStore(Tokens("old", "r"))
        assertNull(SessionManager(store, FakeOAuthApi(refreshResult = RefreshResult.Rejected)).refresh("old"))
        assertEquals(Session.SignedOut, store.session.value)
    }

    @Test
    fun `network failure keeps the tokens`() = runTest {
        val store = InMemoryTokenStore(Tokens("old", "r"))
        val api = FakeOAuthApi(refreshResult = RefreshResult.Failed(java.io.IOException()))
        assertNull(SessionManager(store, api).refresh("old"))
        assertEquals(Tokens("old", "r"), store.current)
    }
}
