package app.popcorntime.tv.data.repo

import app.popcorntime.tv.graphql.PreferencesQuery
import app.popcorntime.tv.graphql.UpdatePreferencesMutation
import app.popcorntime.tv.i18n.DesktopStrings
import com.apollographql.apollo.ApolloClient
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

data class UserPrefs(val country: String, val language: String)

interface PrefsSource {
    /** The account's country and language, or a fallback from the device locale. */
    suspend fun current(): UserPrefs

    /** Emits after [update] saves new preferences, so screens can reload. */
    val updates: SharedFlow<UserPrefs>

    suspend fun update(prefs: UserPrefs): UserPrefs

    /** False for a signed-in account that never saved preferences: it gets the account onboarding. */
    suspend fun accountHasPreferences(): Boolean
}

/**
 * Signed in, preferences live on the account. As a guest, the API refuses `preferences`,
 * so they're kept on the TV in [local] instead.
 */
class PreferencesRepository(
    private val apollo: ApolloClient,
    private val local: LocalPrefs,
    private val isSignedIn: () -> Boolean,
) : PrefsSource {
    private val lock = Mutex()
    private var cached: UserPrefs? = null
    private val _updates = MutableSharedFlow<UserPrefs>(extraBufferCapacity = 1)
    override val updates: SharedFlow<UserPrefs> = _updates

    /** Server answers are cached while signed in. Fallbacks aren't, so the next screen asks again. */
    override suspend fun current(): UserPrefs = lock.withLock {
        if (!isSignedIn()) {
            cached = null // Another account may sign in next.
            return local.get() ?: fallbackPrefs(Locale.getDefault())
        }
        cached?.let { return it }
        val saved = runCatching { apollo.query(PreferencesQuery()).execute().data?.preferences }.getOrNull()
        if (saved != null) {
            return UserPrefs(saved.country, saved.language).also { cached = it }
        }
        // New account with nothing saved yet: keep what the guest picked, else the device locale.
        local.get() ?: fallbackPrefs(Locale.getDefault())
    }

    override suspend fun accountHasPreferences(): Boolean {
        if (!isSignedIn()) return true
        lock.withLock { if (cached != null) return true }
        val response = runCatching { apollo.query(PreferencesQuery()).execute() }.getOrNull() ?: return true
        // Only a clear "no preferences" counts; an error isn't a reason to onboard again.
        return response.data == null || response.data?.preferences != null
    }

    override suspend fun update(prefs: UserPrefs): UserPrefs {
        val result = if (isSignedIn()) {
            val response = apollo.mutation(UpdatePreferencesMutation(prefs.country, prefs.language)).execute()
            val saved = response.data?.updatePreferences
                ?: throw response.exception ?: IllegalStateException(response.errors?.firstOrNull()?.message ?: "Not saved")
            UserPrefs(saved.country, saved.language).also { lock.withLock { cached = it } }
        } else {
            prefs
        }
        local.set(result)
        _updates.tryEmit(result)
        return result
    }
}

/**
 * Device locale mapped onto a supported country, so a TV set to French in Belgium
 * starts with BE and fr, and an unsupported country starts with US and English.
 */
internal fun fallbackPrefs(locale: Locale): UserPrefs {
    val country = DesktopStrings.country(locale.country) ?: DesktopStrings.country("US")!!
    val language = locale.language.let { if (it == "iw") "he" else if (it == "nb") "no" else it }
    return UserPrefs(
        country = country.code,
        language = if (language in country.languages) language else country.defaultLanguage,
    )
}
