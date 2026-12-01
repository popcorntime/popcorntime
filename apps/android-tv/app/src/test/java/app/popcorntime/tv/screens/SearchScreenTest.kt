package app.popcorntime.tv.screens

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import app.popcorntime.tv.R
import app.popcorntime.tv.data.model.SearchPage
import app.popcorntime.tv.ui.FakeCatalog
import app.popcorntime.tv.ui.FakePrefs
import app.popcorntime.tv.ui.search.SearchScreen
import app.popcorntime.tv.ui.search.SearchViewModel
import app.popcorntime.tv.ui.theme.PopcornTheme
import app.popcorntime.tv.ui.title
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchScreenTest : ScreenTest() {
    private val catalog = FakeCatalog()

    private fun start() {
        val vm = SearchViewModel(catalog, FakePrefs())
        compose.setContent { PopcornTheme { SearchScreen(vm, onOpen = {}) } }
    }

    @Test
    fun `the field has focus and typing shows results`() {
        catalog.searchResult = { SearchPage(listOf(title(7).copy(title = "Dune")), null, false) }
        start()
        compose.onNode(hasSetTextAction()).assertIsFocused().performTextInput("dune")
        waitForText("Dune")
        assertEquals("dune", catalog.searchCalls.single().query)
    }

    @Test
    fun `no results says so`() {
        start()
        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        waitForText(str(R.string.search_no_results, "zzz"))
    }

    @Test
    fun `empty field shows the hint`() {
        start()
        compose.onNodeWithText(str(R.string.search_hint)).assertExists()
    }
}
