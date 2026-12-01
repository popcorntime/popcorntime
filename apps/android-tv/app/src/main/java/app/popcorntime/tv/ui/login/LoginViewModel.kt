package app.popcorntime.tv.ui.login

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.popcorntime.tv.AppContainer
import app.popcorntime.tv.BuildConfig
import app.popcorntime.tv.R
import app.popcorntime.tv.auth.DeviceCode
import app.popcorntime.tv.auth.DeviceLoginState
import app.popcorntime.tv.auth.PkceRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LoginMode {
    data object Checking : LoginMode
    /** Default when the server supports it: code plus QR, approved on a phone. */
    data class DeviceCode(val code: app.popcorntime.tv.auth.DeviceCode?) : LoginMode
    /** Fallback intro before the in-app login page opens. */
    data object WebIntro : LoginMode
    data class Web(val request: PkceRequest) : LoginMode
    data object Exchanging : LoginMode
}

data class LoginUiState(
    val mode: LoginMode = LoginMode.Checking,
    @StringRes val message: Int? = null,
)

class LoginViewModel(private val container: AppContainer) : ViewModel() {
    private val api = container.oauthApi
    private val session = container.sessionManager

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state

    private var deviceSupported = false
    private var deviceJob: Job? = null

    init {
        viewModelScope.launch {
            deviceSupported = BuildConfig.DEVICE_CODE_LOGIN &&
                runCatching { api.config().deviceAuthorizationEndpoint != null }.getOrDefault(false)
            if (deviceSupported) startDeviceCode() else showWebIntro()
        }
    }

    fun startDeviceCode() {
        deviceJob?.cancel()
        _state.value = LoginUiState(LoginMode.DeviceCode(null))
        deviceJob = viewModelScope.launch {
            container.deviceCodeFlow().run().collect { step ->
                when (step) {
                    DeviceLoginState.Requesting -> Unit
                    is DeviceLoginState.ShowCode -> _state.update {
                        LoginUiState(LoginMode.DeviceCode(step.code))
                    }
                    is DeviceLoginState.Success -> session.signIn(step.tokens)
                    DeviceLoginState.Expired -> {
                        // Codes are short-lived. Get a new one without asking.
                        _state.update { it.copy(message = R.string.login_code_expired) }
                        delay(1_000)
                        startDeviceCode()
                    }
                    DeviceLoginState.Denied -> _state.update { it.copy(message = R.string.login_denied) }
                    is DeviceLoginState.Failed -> _state.update { it.copy(message = R.string.login_failed) }
                }
            }
        }
    }

    fun showWebIntro(@StringRes message: Int? = null) {
        deviceJob?.cancel()
        _state.value = LoginUiState(LoginMode.WebIntro, message)
    }

    fun openWebLogin() {
        deviceJob?.cancel()
        viewModelScope.launch {
            val config = runCatching { api.config() }.getOrElse {
                showWebIntro(R.string.login_failed)
                return@launch
            }
            val request = PkceRequest.create(config.authorizationEndpoint, BuildConfig.CLIENT_ID)
            _state.value = LoginUiState(LoginMode.Web(request))
        }
    }

    /** The WebView reached the redirect URI. */
    fun onCallback(request: PkceRequest, url: String) {
        when (val result = request.parseCallback(url)) {
            is PkceRequest.CallbackResult.Error -> showWebIntro(
                if (result.error == "access_denied") R.string.login_denied else R.string.login_failed,
            )
            is PkceRequest.CallbackResult.Code -> {
                _state.value = LoginUiState(LoginMode.Exchanging)
                viewModelScope.launch {
                    runCatching { api.exchangeCode(result.code, request.codeVerifier, PkceRequest.REDIRECT_URI) }
                        .onSuccess { session.signIn(it) }
                        .onFailure { showWebIntro(R.string.login_failed) }
                }
            }
        }
    }

    /** Back from the login page returns to the code screen when there is one. */
    fun closeWebLogin() {
        if (deviceSupported) startDeviceCode() else showWebIntro()
    }
}

/** Text shown on screen as the place to enter the code. */
internal fun DeviceCode.displayUri(): String = verificationUri.removePrefix("https://").removePrefix("http://")
