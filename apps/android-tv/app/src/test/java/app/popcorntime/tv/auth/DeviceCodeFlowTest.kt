package app.popcorntime.tv.auth

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceCodeFlowTest {
    private val tokens = Tokens("access", "refresh")

    @Test
    fun `polls at the server interval until approved`() = runTest {
        val api = FakeOAuthApi(polls = mutableListOf(PollResult.Pending, PollResult.Pending, PollResult.Success(tokens)))
        val flow = DeviceCodeFlow(api, clock = { testScheduler.currentTime })

        val states = flow.run().toList()

        assertEquals(DeviceLoginState.Requesting, states[0])
        assertTrue(states[1] is DeviceLoginState.ShowCode)
        assertEquals(DeviceLoginState.Success(tokens), states.last())
        assertEquals(3, api.pollCount.get())
        assertEquals(15_000L, testScheduler.currentTime) // 3 polls x 5 s
    }

    @Test
    fun `slow_down adds 5 seconds to every later poll`() = runTest {
        val api = FakeOAuthApi(polls = mutableListOf(PollResult.SlowDown, PollResult.Pending, PollResult.Success(tokens)))
        DeviceCodeFlow(api, clock = { testScheduler.currentTime }).run().toList()
        assertEquals(5_000L + 10_000L + 10_000L, testScheduler.currentTime)
    }

    @Test
    fun `stops on expired_token`() = runTest {
        val api = FakeOAuthApi(polls = mutableListOf(PollResult.Pending, PollResult.Expired, PollResult.Success(tokens)))
        val last = DeviceCodeFlow(api, clock = { testScheduler.currentTime }).run().toList().last()
        assertEquals(DeviceLoginState.Expired, last)
        assertEquals(2, api.pollCount.get())
    }

    @Test
    fun `stops on access_denied`() = runTest {
        val api = FakeOAuthApi(polls = mutableListOf(PollResult.Denied))
        val last = DeviceCodeFlow(api, clock = { testScheduler.currentTime }).run().toList().last()
        assertEquals(DeviceLoginState.Denied, last)
    }

    @Test
    fun `expires locally when the code lifetime runs out`() = runTest {
        val api = FakeOAuthApi(
            deviceCode = DeviceCode("dev", "CODE", "https://example.test/device", null, expiresIn = 12, interval = 5),
        )
        val last = DeviceCodeFlow(api, clock = { testScheduler.currentTime }).run().toList().last()
        assertEquals(DeviceLoginState.Expired, last)
        assertEquals(2, api.pollCount.get()) // at 5 s and 10 s; 15 s is past the deadline
    }

    @Test
    fun `gives up after repeated network failures`() = runTest {
        val boom = java.io.IOException("offline")
        val api = FakeOAuthApi(polls = MutableList(3) { PollResult.Failed(boom) })
        val last = DeviceCodeFlow(api, clock = { testScheduler.currentTime }, maxFailures = 3).run().toList().last()
        assertEquals(DeviceLoginState.Failed(boom), last)
    }
}
