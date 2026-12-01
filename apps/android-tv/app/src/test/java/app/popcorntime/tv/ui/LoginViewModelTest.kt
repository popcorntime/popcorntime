package app.popcorntime.tv.ui

import app.popcorntime.tv.R
import app.popcorntime.tv.auth.LoopbackReceiver
import app.popcorntime.tv.auth.PkceRequest
import app.popcorntime.tv.auth.Session
import app.popcorntime.tv.screens.FakeGraph
import app.popcorntime.tv.ui.login.LoginMethod
import app.popcorntime.tv.ui.login.LoginMode
import app.popcorntime.tv.ui.login.LoginViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test
    fun `desktop's browser sign-in comes first, then the code, then the login page`() = runTest(main.dispatcher) {
        val vm = LoginViewModel(FakeGraph(signedIn = false, deviceCodeLogin = true, browser = true))
        advanceUntilIdle()
        assertTrue(vm.state.value.mode is LoginMode.Browser)
        assertEquals(listOf(LoginMethod.DEVICE_CODE, LoginMethod.PAGE), vm.state.value.others)
    }

    @Test
    fun `the browser coming back signs in`() = runTest(main.dispatcher) {
        lateinit var vm: LoginViewModel
        val loopback = LoopbackReceiver {
            val request = (vm.state.value.mode as LoginMode.Browser).request
            "${PkceRequest.REDIRECT_URI}?code=abc&state=${request.state}"
        }
        val graph = FakeGraph(signedIn = false, browser = true, loopback = loopback)
        vm = LoginViewModel(graph)
        advanceUntilIdle()
        assertTrue(graph.tokenStore.session.value is Session.SignedIn)
    }

    @Test
    fun `a failed browser sign-in falls back to the code`() = runTest(main.dispatcher) {
        val graph = FakeGraph(signedIn = false, deviceCodeLogin = true, browser = true, loopback = { throw IOException("port busy") })
        val vm = LoginViewModel(graph)
        runCurrent() // Not advanceUntilIdle: device code polling repeats for as long as time moves.
        assertTrue(vm.state.value.mode is LoginMode.DeviceCode)
        assertEquals(R.string.login_browser_failed, vm.state.value.message)
        vm.use(LoginMethod.PAGE) // Stops the polling loop.
        runCurrent()
    }

    @Test
    fun `no browser opening falls back to the login page`() = runTest(main.dispatcher) {
        val vm = LoginViewModel(FakeGraph(signedIn = false, browser = true, loopback = { awaitCancellation() }))
        advanceUntilIdle()
        vm.browserUnavailable()
        assertEquals(LoginMode.PageIntro, vm.state.value.mode)
        assertTrue(vm.state.value.others.isEmpty())
    }

    @Test
    fun `without a browser or device code, only the login page is offered`() = runTest(main.dispatcher) {
        val vm = LoginViewModel(FakeGraph(signedIn = false))
        advanceUntilIdle()
        assertEquals(LoginMode.PageIntro, vm.state.value.mode)
        assertTrue(vm.state.value.others.isEmpty())
    }

    @Test
    fun `a forged callback is refused`() = runTest(main.dispatcher) {
        val graph = FakeGraph(signedIn = false, browser = true, loopback = { "${PkceRequest.REDIRECT_URI}?code=abc&state=forged" })
        val vm = LoginViewModel(graph)
        advanceUntilIdle()
        assertEquals(Session.SignedOut, graph.tokenStore.session.value)
        assertEquals(R.string.login_failed, vm.state.value.message)
    }
}
