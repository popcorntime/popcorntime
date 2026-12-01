package app.popcorntime.tv.data

import app.popcorntime.tv.data.repo.InMemoryLocalPrefs
import app.popcorntime.tv.data.repo.PreferencesRepository
import app.popcorntime.tv.data.repo.UserPrefs
import com.apollographql.apollo.ApolloClient
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesRepositoryTest {
    private val server = MockWebServer().apply { start() }
    private val apollo = ApolloClient.Builder().serverUrl(server.url("/").toString()).build()
    private val local = InMemoryLocalPrefs()
    private var signedIn = false
    private val repo = PreferencesRepository(apollo, local) { signedIn }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `a guest's choice is kept on the TV, with no API call`() = runTest {
        val update = async(start = CoroutineStart.UNDISPATCHED) { repo.updates.first() }
        repo.update(UserPrefs("FR", "fr"))
        assertEquals(UserPrefs("FR", "fr"), update.await())
        assertEquals(UserPrefs("FR", "fr"), repo.current())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `signed in, the account's preferences win`() = runTest {
        local.set(UserPrefs("FR", "fr"))
        signedIn = true
        server.enqueue(
            MockResponse().setBody(
                """{"data":{"preferences":{"__typename":"UserPreferences","userId":"u","country":"DE","language":"de"}}}""",
            ),
        )
        assertEquals(UserPrefs("DE", "de"), repo.current())
        assertEquals(UserPrefs("DE", "de"), repo.current()) // cached
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a new account with nothing saved keeps the guest's choice`() = runTest {
        local.set(UserPrefs("BE", "nl"))
        signedIn = true
        server.enqueue(MockResponse().setBody("""{"data":{"preferences":null}}"""))
        assertEquals(UserPrefs("BE", "nl"), repo.current())
    }
}
