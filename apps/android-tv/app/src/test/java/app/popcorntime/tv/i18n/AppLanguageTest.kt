package app.popcorntime.tv.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun `desktop codes map to Android tags`() {
        assertEquals("fr", AppLanguage.androidTag("fr"))
        assertEquals("nb", AppLanguage.androidTag("no"))
        assertEquals("he", AppLanguage.androidTag("he"))
        assertEquals("pt", AppLanguage.androidTag("PT"))
    }
}
