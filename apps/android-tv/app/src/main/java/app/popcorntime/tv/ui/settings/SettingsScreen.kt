package app.popcorntime.tv.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.popcorntime.tv.R
import app.popcorntime.tv.auth.SessionManager
import app.popcorntime.tv.data.api.Images
import app.popcorntime.tv.i18n.DesktopStrings
import app.popcorntime.tv.ui.common.SignInPrompt
import app.popcorntime.tv.ui.theme.Safe
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.text.Collator

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    session: SessionManager,
    onSignIn: () -> Unit,
    /** Null when the build has no analytics, which hides the setting. */
    analytics: Boolean? = null,
    onAnalyticsChange: (Boolean) -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val firstFocus = remember { FocusRequester() }

    Column(Modifier.fillMaxSize().padding(horizontal = Safe.horizontal, vertical = Safe.vertical)) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            state.message?.let { stringResource(it) } ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            SectionList(state, vm, Modifier.width(320.dp).fillMaxHeight(), firstFocus, analytics)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                when (state.section) {
                    SettingsSection.COUNTRY -> CountryList(state, vm)
                    SettingsSection.LANGUAGE -> LanguageList(state, vm)
                    SettingsSection.PROVIDERS -> if (vm.signedIn) {
                        ProviderList(state, vm)
                    } else {
                        SignInPrompt(stringResource(R.string.guest_favorites), onSignIn, Modifier)
                    }
                    SettingsSection.ANALYTICS -> if (analytics != null) AnalyticsSetting(analytics, onAnalyticsChange)
                    SettingsSection.ACCOUNT -> if (vm.signedIn) Account(session) else SignInButton(onSignIn)
                }
            }
        }
    }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }
}

/** Left pane. Moving focus onto a section shows it on the right. */
@Composable
private fun SectionList(state: SettingsUiState, vm: SettingsViewModel, modifier: Modifier, firstFocus: FocusRequester, analytics: Boolean?) {
    val prefs = state.prefs
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionItem(
                title = stringResource(R.string.preferences_country),
                value = prefs?.country?.let { code -> DesktopStrings.countryName(code)?.let { stringResource(it) } ?: code },
                selected = state.section == SettingsSection.COUNTRY,
                modifier = Modifier.focusRequester(firstFocus),
            ) { vm.show(SettingsSection.COUNTRY) }
        }
        item {
            SectionItem(
                title = stringResource(R.string.preferences_language),
                value = prefs?.language?.let { code -> DesktopStrings.languageName(code)?.let { stringResource(it) } ?: code },
                selected = state.section == SettingsSection.LANGUAGE,
            ) { vm.show(SettingsSection.LANGUAGE) }
        }
        item {
            SectionItem(
                title = stringResource(R.string.watch_preferences_title),
                value = if (vm.signedIn) pluralStringResource(R.plurals.settings_favorites_count, state.favoriteCount, state.favoriteCount) else null,
                selected = state.section == SettingsSection.PROVIDERS,
            ) { vm.show(SettingsSection.PROVIDERS) }
        }
        if (analytics != null) {
            item {
                SectionItem(
                    title = stringResource(R.string.settings_analytics),
                    value = stringResource(if (analytics) R.string.settings_on else R.string.settings_off),
                    selected = state.section == SettingsSection.ANALYTICS,
                ) { vm.show(SettingsSection.ANALYTICS) }
            }
        }
        item {
            SectionItem(
                title = stringResource(if (vm.signedIn) R.string.sign_out else R.string.guest_sign_in),
                value = null,
                selected = state.section == SettingsSection.ACCOUNT,
            ) { vm.show(SettingsSection.ACCOUNT) }
        }
    }
}

@Composable
private fun SectionItem(title: String, value: String?, selected: Boolean, modifier: Modifier = Modifier, onShow: () -> Unit) {
    ListItem(
        selected = selected,
        onClick = onShow,
        modifier = modifier.onFocusChanged { if (it.isFocused) onShow() },
        headlineContent = { Text(title) },
        supportingContent = value?.let { { Text(it) } },
    )
}

@Composable
private fun CountryList(state: SettingsUiState, vm: SettingsViewModel) {
    val context = LocalContext.current
    val collator = remember { Collator.getInstance() }
    val countries = remember(vm.countries) {
        vm.countries
            .map { it.code to (DesktopStrings.countryName(it.code)?.let(context::getString) ?: it.code) }
            .sortedWith { a, b -> collator.compare(a.second, b.second) }
    }
    Description(stringResource(R.string.preferences_country_description))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(countries, key = { it.first }) { (code, name) ->
            Choice(name, chosen = code.equals(state.prefs?.country, ignoreCase = true), enabled = !state.saving) {
                vm.selectCountry(code)
            }
        }
    }
}

@Composable
private fun LanguageList(state: SettingsUiState, vm: SettingsViewModel) {
    Description(stringResource(R.string.preferences_language_description))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(vm.languages(), key = { it }) { code ->
            val name = DesktopStrings.languageName(code)?.let { stringResource(it) } ?: code
            Choice(name, chosen = code == state.prefs?.language, enabled = !state.saving) { vm.selectLanguage(code) }
        }
    }
}

@Composable
private fun ProviderList(state: SettingsUiState, vm: SettingsViewModel) {
    Description(stringResource(R.string.watch_preferences_description))
    when {
        state.providersLoading -> Text(stringResource(R.string.loading))
        state.providersError -> Column {
            Text(stringResource(R.string.settings_providers_error))
            Spacer(Modifier.height(12.dp))
            Button(onClick = vm::retryProviders) { Text(stringResource(R.string.retry)) }
        }
        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(state.providers, key = { it.key }) { provider ->
                ListItem(
                    selected = provider.favorite,
                    onClick = { vm.toggleFavorite(provider.key) },
                    headlineContent = { Text(provider.name) },
                    leadingContent = {
                        AsyncImage(
                            model = Images.logo(provider.logo),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(32.dp),
                        )
                    },
                    trailingContent = {
                        Text(stringResource(if (provider.favorite) R.string.watch_preferences_remove else R.string.watch_preferences_add))
                    },
                )
            }
        }
    }
}

/** Desktop's analytics switch: anonymous usage data, off until turned on. */
@Composable
private fun AnalyticsSetting(enabled: Boolean, onChange: (Boolean) -> Unit) {
    Description(stringResource(R.string.settings_analytics_description))
    ListItem(
        selected = enabled,
        onClick = { onChange(!enabled) },
        headlineContent = { Text(stringResource(R.string.settings_analytics)) },
        trailingContent = { Text(stringResource(if (enabled) R.string.settings_on else R.string.settings_off)) },
    )
}

@Composable
private fun SignInButton(onSignIn: () -> Unit) {
    Button(onClick = onSignIn) { Text(stringResource(R.string.guest_sign_in)) }
}

@Composable
private fun Account(session: SessionManager) {
    val scope = rememberCoroutineScope()
    Button(onClick = { scope.launch { session.signOut() } }) { Text(stringResource(R.string.sign_out)) }
}

@Composable
private fun Choice(label: String, chosen: Boolean, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        selected = chosen,
        enabled = enabled,
        onClick = onClick,
        headlineContent = { Text(label) },
        trailingContent = if (chosen) {
            { Text("✓") }
        } else {
            null
        },
    )
}

@Composable
private fun Description(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.widthIn(max = 640.dp).padding(bottom = 12.dp))
}
