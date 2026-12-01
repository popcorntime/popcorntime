package app.popcorntime.tv.data.repo

import app.popcorntime.tv.graphql.PreferencesQuery
import com.apollographql.apollo.ApolloClient
import java.util.Locale

data class UserPrefs(val country: String, val language: String)

class PreferencesRepository(private val apollo: ApolloClient) {
    /** The account's country and language, or the device locale when none are saved yet. */
    suspend fun current(): UserPrefs {
        val saved = runCatching { apollo.query(PreferencesQuery()).execute().data?.preferences }.getOrNull()
        val locale = Locale.getDefault()
        return UserPrefs(
            country = saved?.country ?: locale.country.ifEmpty { "US" },
            language = saved?.language ?: locale.language.ifEmpty { "en" },
        )
    }
}
