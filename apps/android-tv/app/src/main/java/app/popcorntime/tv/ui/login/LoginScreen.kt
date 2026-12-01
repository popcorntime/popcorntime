package app.popcorntime.tv.ui.login

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.popcorntime.tv.R
import app.popcorntime.tv.auth.DeviceCode
import app.popcorntime.tv.ui.components.QrCode
import app.popcorntime.tv.ui.theme.Safe

@Composable
fun LoginScreen(vm: LoginViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val mode = state.mode) {
        is LoginMode.Web -> {
            BackHandler { vm.closeWebLogin() }
            WebLoginView(
                url = mode.request.authorizeUrl,
                isCallback = mode.request::isCallback,
                onCallback = { vm.onCallback(mode.request, it) },
            )
        }
        else -> Box(
            Modifier.fillMaxSize().padding(horizontal = Safe.horizontal, vertical = Safe.vertical),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.login_title), style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(32.dp))
                when (mode) {
                    is LoginMode.DeviceCode -> DeviceCodePanel(mode.code, onUseTv = vm::openWebLogin)
                    LoginMode.WebIntro -> WebIntroPanel(onStart = vm::openWebLogin)
                    else -> Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodyLarge)
                }
                state.message?.let {
                    Spacer(Modifier.height(24.dp))
                    Text(stringResource(it), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun DeviceCodePanel(code: DeviceCode?, onUseTv: () -> Unit) {
    val focus = remember { FocusRequester() }
    Row(horizontalArrangement = Arrangement.spacedBy(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.widthIn(max = 520.dp)) {
            if (code == null) {
                Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(
                    stringResource(R.string.login_code_instructions, code.displayUri()),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    code.userCode,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 6.sp,
                )
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.login_qr_instructions), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.login_waiting), style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(32.dp))
            Button(onClick = onUseTv, modifier = Modifier.focusRequester(focus)) {
                Text(stringResource(R.string.login_on_tv))
            }
        }
        if (code != null) {
            QrCode(content = code.verificationUriComplete ?: code.verificationUri, modifier = Modifier.size(240.dp))
        } else {
            Spacer(Modifier.width(240.dp))
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun WebIntroPanel(onStart: () -> Unit) {
    val focus = remember { FocusRequester() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 640.dp)) {
        Text(stringResource(R.string.login_web_intro), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onStart, modifier = Modifier.focusRequester(focus)) {
            Text(stringResource(R.string.login_start))
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
