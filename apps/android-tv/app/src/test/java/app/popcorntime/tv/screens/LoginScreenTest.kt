package app.popcorntime.tv.screens

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithText
import app.popcorntime.tv.R
import app.popcorntime.tv.ui.login.LoginScreen
import app.popcorntime.tv.ui.login.LoginViewModel
import app.popcorntime.tv.ui.theme.PopcornTheme
import org.junit.Test

class LoginScreenTest : ScreenTest() {
    @Test
    fun `without device code login, the login page button has focus`() {
        val vm = LoginViewModel(FakeGraph(signedIn = false))
        compose.setContent { PopcornTheme { LoginScreen(vm) } }
        waitForText(str(R.string.login_start))
        compose.onNodeWithText(str(R.string.login_start)).assertIsFocused()
        compose.onNodeWithText(str(R.string.login_title)).assertExists()
    }

    @Test
    fun `device code login shows the code and a way to sign in on the TV`() {
        val vm = LoginViewModel(FakeGraph(signedIn = false, deviceCodeLogin = true))
        compose.setContent { PopcornTheme { LoginScreen(vm) } }
        waitForText("ABCD-EFGH")
        compose.onNodeWithText(str(R.string.login_on_tv)).assertIsFocused()
    }
}
