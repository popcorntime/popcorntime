package app.popcorntime.tv.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.popcorntime.tv.R
import app.popcorntime.tv.auth.SessionManager
import app.popcorntime.tv.ui.theme.Safe
import kotlinx.coroutines.launch

/** Sign out only for now. M3 adds country, language, and favorite providers. */
@Composable
fun SettingsScreen(session: SessionManager) {
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().padding(horizontal = Safe.horizontal, vertical = Safe.vertical)) {
        Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        Button(onClick = { scope.launch { session.signOut() } }, modifier = Modifier.focusRequester(focus)) {
            Text(stringResource(R.string.settings_sign_out))
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
