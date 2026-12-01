package app.popcorntime.tv.data.repo

import app.popcorntime.tv.graphql.PreferencesQuery
import com.apollographql.apollo.ApolloClient
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

data class UserPrefs(val country: String, val language: String)

fun interface PrefsSource {
    suspend fun current(): UserPrefs
}

class PreferencesRepository(private val apollo: ApolloClient) : PrefsSource {
    private val lock = Mutex()
    private var cached: UserPrefs? = null

    /**
     * The account's country and language, or the device locale when none are saved yet.
     * Cached after the first server answer; M3 settings will update it.
     */
    override suspend fun current(): UserPrefs = lock.withLock {
        cached?.let { return it }
        val saved = runCatching { apollo.query(PreferencesQuery()).execute().data?.preferences }.getOrNull()
        if (saved != null) {
            return UserPrefs(saved.country, saved.language).also { cached = it }
        }
        // Not cached, so the next screen asks the server again.
        val locale = Locale.getDefault()
        UserPrefs(
            country = locale.country.ifEmpty { "US" },
            language = locale.language.ifEmpty { "en" },
        )
    }
}
