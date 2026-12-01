package app.popcorntime.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavController
import app.popcorntime.tv.ui.onboarding.AccountOnboarding
import app.popcorntime.tv.ui.onboarding.LaunchOnboarding
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.tv.material3.MaterialTheme
import app.popcorntime.tv.AppGraph
import app.popcorntime.tv.R
import android.net.Uri
import app.popcorntime.tv.channels.DeepLinks
import app.popcorntime.tv.auth.Session
import app.popcorntime.tv.data.model.Trailer
import app.popcorntime.tv.data.model.VideoSource
import app.popcorntime.tv.ui.player.TrailerPlayer
import app.popcorntime.tv.i18n.DesktopStrings
import app.popcorntime.tv.ui.common.SignInPrompt
import app.popcorntime.tv.ui.details.DetailsScreen
import app.popcorntime.tv.ui.details.DetailsViewModel
import app.popcorntime.tv.ui.home.HomeScreen
import app.popcorntime.tv.ui.home.HomeViewModel
import app.popcorntime.tv.ui.login.LoginScreen
import app.popcorntime.tv.ui.login.LoginViewModel
import app.popcorntime.tv.ui.search.SearchScreen
import app.popcorntime.tv.ui.search.SearchViewModel
import app.popcorntime.tv.ui.settings.SettingsScreen
import app.popcorntime.tv.ui.settings.SettingsViewModel

/**
 * Home opens with or without an account. Signing in is optional: the API serves home rows
 * to anyone, while search, details, and favorites need an account and show a prompt.
 */
@Composable
fun PopcornRoot(graph: AppGraph, deepLink: Uri? = null, onDeepLinkHandled: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        graph.tokenStore.load()
        graph.settings.load()
    }
    val session by graph.tokenStore.session.collectAsStateWithLifecycle()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    LaunchedEffect(settings?.enableAnalytics) { settings?.let { graph.analytics.setEnabled(it.enableAnalytics) } }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val current = session ?: return@Box // Null only while the stores load: a frame or two.
        val s = settings ?: return@Box
        if (!s.onboardingComplete) {
            // Desktop's first-run screens come before anything else, account or not.
            LaunchOnboarding(onDone = { scope.launch { graph.settings.update { it.copy(onboardingComplete = true) } } })
        } else {
            MainNav(graph, signedIn = current is Session.SignedIn, deepLink = deepLink, onDeepLinkHandled = onDeepLinkHandled)
        }
    }
}

@Composable
private fun MainNav(graph: AppGraph, signedIn: Boolean, deepLink: Uri?, onDeepLinkHandled: () -> Unit) {
    val nav = rememberNavController()
    LaunchedEffect(signedIn) {
        // Interface language follows the account, or the guest's choice: now, then after each change.
        graph.applyLanguage(graph.preferences.current().language)
        graph.preferences.updates.collect {
            graph.applyLanguage(it.language)
            graph.syncChannels() // The home screen row follows the country too.
        }
    }
    val signIn = { nav.navigate(LOGIN) { launchSingleTop = true } }
    LaunchedEffect(deepLink) {
        // Select on a program in the home screen channel opens its details.
        if (deepLink != null) {
            DeepLinks.detailsId(deepLink)?.let { nav.navigate("details/$it") }
            onDeepLinkHandled()
        }
    }
    LaunchedEffect(signedIn) {
        // A new account goes through desktop's account onboarding once.
        if (signedIn && !graph.preferences.accountHasPreferences()) {
            nav.navigate(ACCOUNT_ONBOARDING) { launchSingleTop = true }
        }
    }
    DisposableEffect(nav) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            destination.route?.substringBefore('/')?.let(graph.analytics::screen)
        }
        nav.addOnDestinationChangedListener(listener)
        onDispose { nav.removeOnDestinationChangedListener(listener) }
    }
    val scope = rememberCoroutineScope()
    val analyticsEnabled = graph.settings.settings.collectAsStateWithLifecycle().value?.enableAnalytics ?: false

    NavHost(navController = nav, startDestination = HOME) {
        composable(HOME) {
            // A new ViewModel after sign-in or sign-out, since the account's preferences change the rows.
            val vm: HomeViewModel = viewModel(key = "home-$signedIn") { HomeViewModel(graph.catalog, graph.preferences) }
            HomeScreen(
                vm = vm,
                signedIn = signedIn,
                onOpen = { id -> nav.navigate("details/$id") },
                onSearch = { nav.navigate(SEARCH) },
                onSettings = { nav.navigate(SETTINGS) },
                onSignIn = signIn,
            )
        }
        composable(SEARCH) {
            if (!signedIn) {
                SignInPrompt(stringResource(R.string.guest_search), onSignIn = signIn)
            } else {
                val vm: SearchViewModel = viewModel { SearchViewModel(graph.catalog, graph.preferences) }
                SearchScreen(vm, onOpen = { id -> nav.navigate("details/$id") })
            }
        }
        composable("details/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
            if (!signedIn) {
                SignInPrompt(stringResource(R.string.guest_details), onSignIn = signIn)
            } else {
                val id = entry.arguments?.getInt("id") ?: 0
                val vm: DetailsViewModel = viewModel(key = "details-$id") {
                    DetailsViewModel(id, graph.catalog, graph.preferences, onReacted = { title, liked ->
                        runCatching { graph.homeChannels.setOnWatchlist(title, liked) }
                    })
                }
                DetailsScreen(
                    vm = vm,
                    onTrailer = { t -> nav.navigate("trailer/${t.source.name}/${Uri.encode(t.videoId)}") },
                    resolveLink = graph.links::resolve,
                )
            }
        }
        composable("trailer/{source}/{videoId}") { entry ->
            val source = runCatching { VideoSource.valueOf(entry.arguments?.getString("source").orEmpty()) }.getOrNull()
            val videoId = entry.arguments?.getString("videoId").orEmpty()
            if (source == null || videoId.isEmpty()) {
                LaunchedEffect(Unit) { nav.popBackStack() }
            } else {
                TrailerPlayer(Trailer(source, videoId), onClose = { nav.popBackStack() })
            }
        }
        composable(SETTINGS) {
            val vm: SettingsViewModel = viewModel(key = "settings-$signedIn") {
                SettingsViewModel(graph.preferences, graph.providers, DesktopStrings.countries, signedIn)
            }
            SettingsScreen(
                vm = vm,
                session = graph.sessionManager,
                onSignIn = signIn,
                analytics = if (graph.analytics.available) analyticsEnabled else null,
                onAnalyticsChange = { on -> scope.launch { graph.settings.update { it.copy(enableAnalytics = on) } } },
            )
        }
        composable(ACCOUNT_ONBOARDING) {
            AccountOnboarding(graph, onDone = {
                scope.launch { graph.settings.update { it.copy(tosAccepted = true) } }
                nav.popBackStack(ACCOUNT_ONBOARDING, inclusive = true)
            })
        }
        composable(LOGIN) {
            if (signedIn) {
                // Signed in: go back to where the person asked to sign in.
                LaunchedEffect(Unit) { nav.popBackStack(LOGIN, inclusive = true) }
            } else {
                val vm: LoginViewModel = viewModel { LoginViewModel(graph) }
                LoginScreen(vm)
            }
        }
    }
}

private const val HOME = "home"
private const val SEARCH = "search"
private const val SETTINGS = "settings"
private const val LOGIN = "login"
private const val ACCOUNT_ONBOARDING = "onboarding"

