package app.popcorntime.tv.i18n

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Makes the app's interface follow the account language, as desktop does.
 * Setting a new language recreates the activity, so it's skipped when nothing changes.
 */
object AppLanguage {
    fun apply(language: String) {
        val tag = androidTag(language)
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() == tag) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    /** Desktop codes to Android tags: Norwegian ships as Bokmål (values-nb). */
    internal fun androidTag(language: String): String = when (language.lowercase()) {
        "no" -> "nb"
        else -> language.lowercase()
    }
}
