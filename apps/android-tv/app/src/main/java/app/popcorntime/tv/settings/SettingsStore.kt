package app.popcorntime.tv.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/** The app's own settings on this TV, the same three desktop keeps. */
data class AppSettings(
    val onboardingComplete: Boolean = false,
    val tosAccepted: Boolean = false,
    val enableAnalytics: Boolean = false,
)

interface SettingsStore {
    /** Null until [load] finishes. */
    val settings: StateFlow<AppSettings?>
    suspend fun load()
    suspend fun update(change: (AppSettings) -> AppSettings)
}

class InMemorySettingsStore(initial: AppSettings = AppSettings()) : SettingsStore {
    private val state = MutableStateFlow<AppSettings?>(initial)
    override val settings: StateFlow<AppSettings?> = state
    override suspend fun load() = Unit
    override suspend fun update(change: (AppSettings) -> AppSettings) {
        state.value = change(state.value ?: AppSettings())
    }
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class DataStoreSettingsStore(context: Context) : SettingsStore {
    private val store = context.applicationContext.settingsDataStore
    private val state = MutableStateFlow<AppSettings?>(null)
    override val settings: StateFlow<AppSettings?> = state

    override suspend fun load() {
        if (state.value != null) return
        val data = store.data.first()
        state.value = AppSettings(
            onboardingComplete = data[ONBOARDING] ?: false,
            tosAccepted = data[TOS] ?: false,
            enableAnalytics = data[ANALYTICS] ?: false,
        )
    }

    override suspend fun update(change: (AppSettings) -> AppSettings) {
        val next = change(state.value ?: AppSettings())
        state.value = next
        store.edit {
            it[ONBOARDING] = next.onboardingComplete
            it[TOS] = next.tosAccepted
            it[ANALYTICS] = next.enableAnalytics
        }
    }

    private companion object {
        val ONBOARDING = booleanPreferencesKey("onboarding_complete")
        val TOS = booleanPreferencesKey("tos_accepted")
        val ANALYTICS = booleanPreferencesKey("enable_analytics")
    }
}
