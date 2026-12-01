package app.popcorntime.tv.i18n

import app.popcorntime.tv.data.repo.UserPrefs
import app.popcorntime.tv.data.repo.fallbackPrefs
import app.popcorntime.tv.graphql.type.Genre
import app.popcorntime.tv.graphql.type.WatchPriceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DesktopStringsTest {
    @Test
    fun `every supported country has a name and its default language`() {
        assertTrue(DesktopStrings.countries.size >= 40)
        DesktopStrings.countries.forEach { c ->
            assertNotNull(c.code, DesktopStrings.countryName(c.code))
            assertTrue(c.code, c.defaultLanguage in c.languages)
            c.languages.forEach { assertNotNull("${c.code}/$it", DesktopStrings.languageName(it)) }
        }
    }

    @Test
    fun `every genre and price type in the schema has a label`() {
        Genre.knownEntries.forEach { assertNotNull(it.rawValue, DesktopStrings.genre(it.rawValue)) }
        WatchPriceType.knownEntries.forEach { assertNotNull(it.rawValue, DesktopStrings.priceType(it.rawValue)) }
    }

    @Test
    fun `device locale maps onto a supported country`() {
        assertEquals(UserPrefs("BE", "nl"), fallbackPrefs(Locale("nl", "BE")))
        assertEquals(UserPrefs("BE", "fr"), fallbackPrefs(Locale("en", "BE")))
        assertEquals(UserPrefs("US", "en"), fallbackPrefs(Locale("xx", "ZZ")))
    }
}
