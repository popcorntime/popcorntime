package app.popcorntime.tv.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** Country and language for someone browsing without an account, kept on the TV. */
interface LocalPrefs {
    suspend fun get(): UserPrefs?
    suspend fun set(prefs: UserPrefs)
}

class InMemoryLocalPrefs(private var prefs: UserPrefs? = null) : LocalPrefs {
    override suspend fun get() = prefs
    override suspend fun set(prefs: UserPrefs) {
        this.prefs = prefs
    }
}

private val Context.guestDataStore: DataStore<Preferences> by preferencesDataStore(name = "guest_prefs")

class DataStoreLocalPrefs(context: Context) : LocalPrefs {
    private val store = context.applicationContext.guestDataStore

    override suspend fun get(): UserPrefs? {
        val data = store.data.first()
        val country = data[COUNTRY] ?: return null
        val language = data[LANGUAGE] ?: return null
        return UserPrefs(country, language)
    }

    override suspend fun set(prefs: UserPrefs) {
        store.edit {
            it[COUNTRY] = prefs.country
            it[LANGUAGE] = prefs.language
        }
    }

    private companion object {
        val COUNTRY = stringPreferencesKey("country")
        val LANGUAGE = stringPreferencesKey("language")
    }
}
