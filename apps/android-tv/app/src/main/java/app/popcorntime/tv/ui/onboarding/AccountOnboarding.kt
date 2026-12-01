package app.popcorntime.tv.ui.onboarding

import android.annotation.SuppressLint
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Button
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import app.popcorntime.tv.AppGraph
import app.popcorntime.tv.R
import app.popcorntime.tv.data.api.Images
import app.popcorntime.tv.data.model.MediaKind
import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.data.model.Title
import app.popcorntime.tv.data.repo.Provider
import app.popcorntime.tv.data.repo.UserPrefs
import app.popcorntime.tv.i18n.DesktopStrings
import app.popcorntime.tv.ui.components.MediaCardView
import app.popcorntime.tv.ui.theme.Safe
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.text.Collator

private enum class AccountStep { PREFERENCES, PROVIDERS, FAVORITES, TERMS }

/**
 * Desktop's onboarding for a new account: country and language, streaming services,
 * a few favorite titles, then the Terms of Service. Back steps back.
 */
@Composable
fun AccountOnboarding(graph: AppGraph, onDone: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(AccountStep.PREFERENCES) }
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf<UserPrefs?>(null) }
    LaunchedEffect(Unit) { prefs = graph.preferences.current() }
    BackHandler(enabled = step != AccountStep.PREFERENCES) { step = AccountStep.entries[step.ordinal - 1] }
    val next = { step = AccountStep.entries[step.ordinal + 1] }

    Column(Modifier.fillMaxSize().padding(horizontal = Safe.horizontal, vertical = Safe.vertical)) {
        val current = prefs ?: return@Column
        when (step) {
            AccountStep.PREFERENCES -> PreferencesStep(current) { chosen ->
                scope.launch {
                    // Saved to the account; the next steps use the chosen country even if saving fails.
                    prefs = runCatching { graph.preferences.update(chosen) }.getOrDefault(chosen)
                    next()
                }
            }
            AccountStep.PROVIDERS -> ProvidersStep(graph, current.country, onNext = next)
            AccountStep.FAVORITES -> FavoritesStep(graph, current, onNext = next)
            AccountStep.TERMS -> TermsStep(onAccept = onDone)
        }
    }
}

@Composable
private fun Header(title: Int, description: String) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(8.dp))
    Text(description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.widthIn(max = 720.dp))
    Spacer(Modifier.height(16.dp))
}

@Composable
private fun PreferencesStep(start: UserPrefs, onContinue: (UserPrefs) -> Unit) {
    val context = LocalContext.current
    val collator = remember { Collator.getInstance() }
    var country by remember { mutableStateOf(DesktopStrings.country(start.country) ?: DesktopStrings.countries.first()) }
    var language by remember { mutableStateOf(start.language) }
    val countries = remember {
        DesktopStrings.countries
            .map { it to (DesktopStrings.countryName(it.code)?.let(context::getString) ?: it.code) }
            .sortedWith { a, b -> collator.compare(a.second, b.second) }
    }
    val focus = remember { FocusRequester() }
    val inCountry = DesktopStrings.inCountry(country.code)?.let { stringResource(it) } ?: ""

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(Modifier.weight(1f)) {
            Header(R.string.onboarding_country_title, stringResource(R.string.onboarding_country_description))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(countries, key = { it.first.code }) { (c, name) ->
                    ListItem(
                        selected = c == country,
                        onClick = {
                            country = c
                            if (language !in c.languages) language = c.defaultLanguage
                        },
                        headlineContent = { Text(name) },
                        modifier = if (c == country) Modifier.focusRequester(focus) else Modifier,
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Header(R.string.onboarding_language_title, stringResource(R.string.onboarding_language_description, inCountry))
            country.languages.forEach { code ->
                ListItem(
                    selected = code == language,
                    onClick = { language = code },
                    headlineContent = { Text(DesktopStrings.languageName(code)?.let { stringResource(it) } ?: code) },
                )
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = { onContinue(UserPrefs(country.code, language)) }) {
                Text(stringResource(R.string.onboarding_providers_continue))
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

internal enum class ProviderCategory(val label: Int) {
    POPULAR(R.string.onboarding_providers_popular),
    FREE(R.string.onboarding_providers_free),
    SUBSCRIPTION(R.string.onboarding_providers_subscription),
    ALL(R.string.onboarding_providers_all),
}

/** Desktop's provider categories: the 20 heaviest, free without subscription, subscription without free, all. */
internal fun List<Provider>.inCategory(category: ProviderCategory): List<Provider> = when (category) {
    ProviderCategory.POPULAR -> sortedByDescending { it.weight }.take(20)
    ProviderCategory.FREE -> filter { "FREE" in it.priceTypes && "FLATRATE" !in it.priceTypes }
    ProviderCategory.SUBSCRIPTION -> filter { "FLATRATE" in it.priceTypes && "FREE" !in it.priceTypes }
    ProviderCategory.ALL -> sortedBy { it.name.lowercase() }
}

@Composable
private fun ProvidersStep(graph: AppGraph, country: String, onNext: () -> Unit) {
    val scope = rememberCoroutineScope()
    val providers = remember { mutableStateListOf<Provider>() }
    var category by remember { mutableStateOf(ProviderCategory.POPULAR) }
    LaunchedEffect(country) {
        runCatching { graph.providers.providers(country) }.onSuccess { providers.clear(); providers.addAll(it) }
    }
    val toggle = { p: Provider ->
        val index = providers.indexOfFirst { it.key == p.key }
        if (index >= 0) providers[index] = p.copy(favorite = !p.favorite)
        scope.launch {
            runCatching { graph.providers.setFavorite(country, p.key, !p.favorite) }
                .onFailure { if (index >= 0) providers[index] = p }
        }
        Unit
    }

    Header(R.string.onboarding_providers_title, stringResource(R.string.onboarding_providers_description))
    StepButtons(R.string.onboarding_providers_skip, R.string.onboarding_providers_continue, onNext)
    Spacer(Modifier.height(16.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(ProviderCategory.entries) { c ->
            ListItem(selected = c == category, onClick = { category = c }, headlineContent = { Text(stringResource(c.label)) }, modifier = Modifier.widthIn(max = 220.dp))
        }
    }
    Spacer(Modifier.height(16.dp))
    LazyVerticalGrid(GridCells.Adaptive(260.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(providers.inCategory(category), key = { it.key }) { p ->
            ListItem(
                selected = p.favorite,
                onClick = { toggle(p) },
                headlineContent = { Text(p.name) },
                leadingContent = { AsyncImage(Images.logo(p.logo), null, Modifier.size(32.dp), contentScale = ContentScale.Fit) },
                trailingContent = if (p.favorite) {
                    { Text("✓") }
                } else {
                    null
                },
            )
        }
    }
}

internal enum class FavoriteCategory(val label: Int, val kind: MediaKind?) {
    ALL(R.string.onboarding_favorites_all, null),
    MOVIES(R.string.onboarding_favorites_movies, MediaKind.MOVIE),
    SHOWS(R.string.onboarding_favorites_shows, MediaKind.SHOW),
}

/** Select on a poster cycles it through like, dislike, and neither. */
internal fun Reaction?.next(): Reaction? = when (this) {
    null -> Reaction.LIKE
    Reaction.LIKE -> Reaction.DISLIKE
    Reaction.DISLIKE -> null
}

@Composable
private fun FavoritesStep(graph: AppGraph, prefs: UserPrefs, onNext: () -> Unit) {
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf(FavoriteCategory.ALL) }
    val titles = remember { mutableStateListOf<Title>() }
    val reactions = remember { mutableStateMapOf<Int, Reaction?>() }
    LaunchedEffect(category) {
        runCatching {
            graph.catalog.search(prefs.country, prefs.language, "", null, 48, kind = category.kind, byPopularity = true)
        }.onSuccess { titles.clear(); titles.addAll(it.items) }
    }

    Header(R.string.onboarding_favorites_title, stringResource(R.string.onboarding_favorites_description))
    StepButtons(R.string.onboarding_favorites_skip, R.string.onboarding_favorites_continue, onNext)
    Spacer(Modifier.height(16.dp))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(FavoriteCategory.entries) { c ->
            ListItem(selected = c == category, onClick = { category = c }, headlineContent = { Text(stringResource(c.label)) }, modifier = Modifier.widthIn(max = 220.dp))
        }
    }
    Spacer(Modifier.height(16.dp))
    LazyVerticalGrid(GridCells.Adaptive(156.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        items(titles, key = { it.id }) { title ->
            val reaction = reactions[title.id]
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MediaCardView(title, onClick = {
                    val chosen = reaction.next()
                    reactions[title.id] = chosen
                    scope.launch {
                        runCatching { graph.catalog.setReaction(title.id, chosen) }.onFailure { reactions[title.id] = reaction }
                    }
                })
                Text(
                    when (reaction) {
                        Reaction.LIKE -> stringResource(R.string.details_like)
                        Reaction.DISLIKE -> stringResource(R.string.details_dislike)
                        null -> ""
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun StepButtons(skip: Int, next: Int, onNext: () -> Unit) {
    val focus = remember { FocusRequester() }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Button(onClick = onNext, modifier = Modifier.focusRequester(focus)) { Text(stringResource(next)) }
        OutlinedButton(onClick = onNext) { Text(stringResource(skip)) }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The Terms of Service from popcorntime.app/terms, then accept. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun TermsStep(onAccept: () -> Unit) {
    var failed by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    Header(R.string.tos_title, stringResource(R.string.tos_description))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Button(onClick = onAccept, modifier = Modifier.focusRequester(focus)) { Text(stringResource(R.string.tos_accept)) }
    }
    Spacer(Modifier.height(16.dp))
    Box(Modifier.fillMaxSize()) {
        if (failed) {
            Text(stringResource(R.string.tos_unavailable), style = MaterialTheme.typography.bodyLarge)
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        isFocusable = true
                        webViewClient = object : WebViewClient() {
                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                if (request.isForMainFrame) failed = true
                            }
                        }
                        loadUrl(TERMS_URL)
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

const val TERMS_URL = "https://popcorntime.app/terms"
