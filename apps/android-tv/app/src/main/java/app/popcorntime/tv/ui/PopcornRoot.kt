package app.popcorntime.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.tv.material3.MaterialTheme
import app.popcorntime.tv.AppContainer
import app.popcorntime.tv.auth.Session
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
import app.popcorntime.tv.i18n.AppLanguage
import app.popcorntime.tv.i18n.DesktopStrings

/** Shows login while signed out, and the main app once tokens exist. */
@Composable
fun PopcornRoot(container: AppContainer) {
    LaunchedEffect(Unit) { container.tokenStore.load() }
    val session by container.tokenStore.session.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (session) {
            null -> Unit // Reading the token store; a frame or two at most.
            Session.SignedOut -> {
                val vm: LoginViewModel = viewModel { LoginViewModel(container) }
                LoginScreen(vm)
            }
            is Session.SignedIn -> MainNav(container)
        }
    }
}

@Composable
private fun MainNav(container: AppContainer) {
    val nav = rememberNavController()
    LaunchedEffect(Unit) {
        // Interface language follows the account: once at sign-in, then after each change in settings.
        AppLanguage.apply(container.preferences.current().language)
        container.preferences.updates.collect { AppLanguage.apply(it.language) }
    }
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            val vm: HomeViewModel = viewModel { HomeViewModel(container.catalog, container.preferences) }
            HomeScreen(
                vm = vm,
                onOpen = { id -> nav.navigate("details/$id") },
                onSearch = { nav.navigate("search") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("search") {
            val vm: SearchViewModel = viewModel { SearchViewModel(container.catalog, container.preferences) }
            SearchScreen(vm, onOpen = { id -> nav.navigate("details/$id") })
        }
        composable("details/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entry ->
            val id = entry.arguments?.getInt("id") ?: 0
            val vm: DetailsViewModel = viewModel { DetailsViewModel(id, container.catalog, container.preferences) }
            DetailsScreen(vm)
        }
        composable("settings") {
            val vm: SettingsViewModel = viewModel {
                SettingsViewModel(container.preferences, container.providers, DesktopStrings.countries)
            }
            SettingsScreen(vm, container.sessionManager)
        }
    }
}
