package app.popcorntime.tv.ui

import app.popcorntime.tv.R
import app.popcorntime.tv.data.repo.Provider
import app.popcorntime.tv.data.repo.ProviderSource
import app.popcorntime.tv.data.repo.UserPrefs
import app.popcorntime.tv.i18n.SupportedCountry
import app.popcorntime.tv.ui.settings.SettingsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val countries = listOf(
        SupportedCountry("US", "en", listOf("en")),
        SupportedCountry("CA", "en", listOf("en", "fr")),
        SupportedCountry("FR", "fr", listOf("fr")),
        SupportedCountry("BE", "fr", listOf("fr", "nl", "de")),
    )

    private class FakeProviders : ProviderSource {
        val requested = mutableListOf<String>()
        val favorites = mutableListOf<Pair<String, Boolean>>()
        var fails = false
        override suspend fun providers(country: String): List<Provider> {
            requested += country
            return listOf(
                Provider("b", "Beta", null, favorite = false, weight = 5),
                Provider("a", "Alpha", null, favorite = true, weight = 5),
                Provider("z", "Zed", null, favorite = false, weight = 9),
            )
        }
        override suspend fun setFavorite(country: String, key: String, favorite: Boolean) {
            if (fails) error("offline")
            favorites += key to favorite
        }
    }

    private val prefs = FakePrefs(UserPrefs("CA", "fr"))
    private val providers = FakeProviders()

    @Test
    fun `providers keep a fixed order by weight, then name`() = runTest(main.dispatcher) {
        val vm = SettingsViewModel(prefs, providers, countries)
        advanceUntilIdle()
        assertEquals(listOf("z", "a", "b"), vm.state.value.providers.map { it.key })
        assertEquals(1, vm.state.value.favoriteCount)
    }

    @Test
    fun `a new country keeps the language when it offers it`() = runTest(main.dispatcher) {
        val vm = SettingsViewModel(prefs, providers, countries)
        advanceUntilIdle()
        vm.selectCountry("BE")
        advanceUntilIdle()
        assertEquals(listOf(UserPrefs("BE", "fr")), prefs.saved)
        assertEquals(listOf("CA", "BE"), providers.requested) // reloaded for the new country
        assertEquals(R.string.preferences_saved, vm.state.value.message)
    }

    @Test
    fun `a new country without the language switches to its default`() = runTest(main.dispatcher) {
        val vm = SettingsViewModel(FakePrefs(UserPrefs("BE", "nl")), providers, countries)
        advanceUntilIdle()
        vm.selectCountry("US")
        advanceUntilIdle()
        assertEquals("en", vm.state.value.prefs?.language)
    }

    @Test
    fun `only the country's languages can be picked`() = runTest(main.dispatcher) {
        val vm = SettingsViewModel(prefs, providers, countries)
        advanceUntilIdle()
        assertEquals(listOf("en", "fr"), vm.languages())
        vm.selectLanguage("de")
        vm.selectLanguage("en")
        advanceUntilIdle()
        assertEquals(listOf(UserPrefs("CA", "en")), prefs.saved)
    }

    @Test
    fun `a failed save keeps the old preferences`() = runTest(main.dispatcher) {
        prefs.fails = true
        val vm = SettingsViewModel(prefs, providers, countries)
        advanceUntilIdle()
        vm.selectCountry("FR")
        advanceUntilIdle()
        assertEquals(UserPrefs("CA", "fr"), vm.state.value.prefs)
        assertEquals(R.string.preferences_error, vm.state.value.message)
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun `toggling a favorite shows at once and reverts on failure`() = runTest(main.dispatcher) {
        val vm = SettingsViewModel(prefs, providers, countries)
        advanceUntilIdle()
        vm.toggleFavorite("b")
        assertTrue(vm.state.value.providers.first { it.key == "b" }.favorite)
        advanceUntilIdle()
        assertEquals(listOf("b" to true), providers.favorites)

        providers.fails = true
        vm.toggleFavorite("a")
        advanceUntilIdle()
        assertTrue(vm.state.value.providers.first { it.key == "a" }.favorite)
        assertEquals(R.string.preferences_error, vm.state.value.message)
    }
}
