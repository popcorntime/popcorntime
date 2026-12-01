package app.popcorntime.tv.ui.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.popcorntime.tv.R
import app.popcorntime.tv.data.repo.PrefsSource
import app.popcorntime.tv.data.repo.Provider
import app.popcorntime.tv.data.repo.ProviderSource
import app.popcorntime.tv.data.repo.UserPrefs
import app.popcorntime.tv.i18n.SupportedCountry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SettingsSection { COUNTRY, LANGUAGE, PROVIDERS, ANALYTICS, ACCOUNT }

data class SettingsUiState(
    val prefs: UserPrefs? = null,
    val section: SettingsSection = SettingsSection.COUNTRY,
    val providers: List<Provider> = emptyList(),
    val providersLoading: Boolean = false,
    val providersError: Boolean = false,
    val saving: Boolean = false,
    @StringRes val message: Int? = null,
) {
    val favoriteCount: Int get() = providers.count { it.favorite }
}

class SettingsViewModel(
    private val prefs: PrefsSource,
    private val providerSource: ProviderSource,
    val countries: List<SupportedCountry>,
    /** Guests pick country and language, kept on the TV; favorites need an account. */
    val signedIn: Boolean = true,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state
    private var providersJob: Job? = null

    init {
        viewModelScope.launch {
            val current = prefs.current()
            _state.update { it.copy(prefs = current) }
            if (signedIn) loadProviders(current.country)
        }
    }

    fun show(section: SettingsSection) = _state.update { it.copy(section = section) }

    /** Languages the current country offers, default first, as locales.ts lists them. */
    fun languages(): List<String> {
        val country = _state.value.prefs?.country ?: return emptyList()
        return countries.firstOrNull { it.code.equals(country, ignoreCase = true) }?.languages.orEmpty()
    }

    /** Keeps the language when the new country offers it; otherwise uses that country's default. */
    fun selectCountry(code: String) {
        val current = _state.value.prefs ?: return
        if (code.equals(current.country, ignoreCase = true)) return
        val country = countries.firstOrNull { it.code == code } ?: return
        val language = if (current.language in country.languages) current.language else country.defaultLanguage
        save(UserPrefs(country.code, language), reloadProviders = true)
    }

    fun selectLanguage(language: String) {
        val current = _state.value.prefs ?: return
        if (language == current.language || language !in languages()) return
        save(current.copy(language = language), reloadProviders = false)
    }

    /** Shows the change at once and reverts it if the server doesn't save it. */
    fun toggleFavorite(key: String) {
        val country = _state.value.prefs?.country ?: return
        val provider = _state.value.providers.firstOrNull { it.key == key } ?: return
        val favorite = !provider.favorite
        setFavoriteLocally(key, favorite)
        viewModelScope.launch {
            try {
                providerSource.setFavorite(country, key, favorite)
                _state.update { it.copy(message = R.string.watch_preferences_saved) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setFavoriteLocally(key, !favorite)
                _state.update { it.copy(message = R.string.preferences_error) }
            }
        }
    }

    fun retryProviders() {
        _state.value.prefs?.let { loadProviders(it.country) }
    }

    private fun save(next: UserPrefs, reloadProviders: Boolean) {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, message = null) }
        viewModelScope.launch {
            try {
                val saved = prefs.update(next)
                _state.update { it.copy(prefs = saved, saving = false, message = R.string.preferences_saved) }
                if (reloadProviders && signedIn) loadProviders(saved.country)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, message = R.string.preferences_error) }
            }
        }
    }

    private fun loadProviders(country: String) {
        providersJob?.cancel()
        _state.update { it.copy(providersLoading = true, providersError = false) }
        providersJob = viewModelScope.launch {
            try {
                // Fixed order (weight, then name), so focus stays put when a favorite is toggled.
                val list = providerSource.providers(country)
                    .sortedWith(compareByDescending<Provider> { it.weight }.thenBy { it.name.lowercase() })
                _state.update { it.copy(providers = list, providersLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(providersLoading = false, providersError = true) }
            }
        }
    }

    private fun setFavoriteLocally(key: String, favorite: Boolean) = _state.update { s ->
        s.copy(providers = s.providers.map { if (it.key == key) it.copy(favorite = favorite) else it })
    }
}
