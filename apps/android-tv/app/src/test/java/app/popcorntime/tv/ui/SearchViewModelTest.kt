package app.popcorntime.tv.ui

import app.popcorntime.tv.data.model.SearchPage
import app.popcorntime.tv.ui.search.SearchViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val catalog = FakeCatalog()
    private fun vm() = SearchViewModel(catalog, testPrefs, debounceMillis = 300, pageSize = 2)

    @Test
    fun `typing quickly sends one request 300 ms after the last key`() = runTest(main.dispatcher) {
        val vm = vm()
        vm.onQueryChange("d")
        advanceTimeBy(100)
        vm.onQueryChange("du")
        advanceTimeBy(100)
        vm.onQueryChange("dun")
        advanceTimeBy(299)
        runCurrent()
        assertTrue(catalog.searchCalls.isEmpty())
        assertTrue(vm.state.value.loading)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf(FakeCatalog.SearchCall("dun", null)), catalog.searchCalls)
    }

    @Test
    fun `loadMore follows the cursor and stops at the last page`() = runTest(main.dispatcher) {
        catalog.searchResult = { call ->
            when (call.after) {
                null -> SearchPage(listOf(title(1), title(2)), "c1", hasNextPage = true)
                "c1" -> SearchPage(listOf(title(3)), "c2", hasNextPage = false)
                else -> error("unexpected cursor ${call.after}")
            }
        }
        val vm = vm()
        vm.onQueryChange("x")
        advanceUntilIdle()
        vm.loadMore()
        advanceUntilIdle()
        vm.loadMore() // no next page: ignored
        advanceUntilIdle()

        assertEquals(listOf(1, 2, 3), vm.state.value.items.map { it.id })
        assertEquals(listOf(null, "c1"), catalog.searchCalls.map { it.after })
        assertFalse(vm.state.value.hasNextPage)
    }

    @Test
    fun `duplicate titles across pages show once`() = runTest(main.dispatcher) {
        catalog.searchResult = { call ->
            if (call.after == null) SearchPage(listOf(title(1), title(2)), "c1", true)
            else SearchPage(listOf(title(2), title(3)), null, false)
        }
        val vm = vm()
        vm.onQueryChange("x")
        advanceUntilIdle()
        vm.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(1, 2, 3), vm.state.value.items.map { it.id })
    }

    @Test
    fun `a new query drops results from the old one`() = runTest(main.dispatcher) {
        catalog.searchResult = { call -> SearchPage(listOf(title(if (call.query == "a") 1 else 9)), null, false) }
        val vm = vm()
        vm.onQueryChange("a")
        advanceUntilIdle()
        vm.onQueryChange("b")
        advanceUntilIdle()
        assertEquals(listOf(9), vm.state.value.items.map { it.id })
    }

    @Test
    fun `clearing the query clears results without a request`() = runTest(main.dispatcher) {
        catalog.searchResult = { SearchPage(listOf(title(1)), null, false) }
        val vm = vm()
        vm.onQueryChange("a")
        advanceUntilIdle()
        vm.onQueryChange("")
        advanceUntilIdle()
        assertTrue(vm.state.value.items.isEmpty())
        assertEquals(1, catalog.searchCalls.size)
    }

    @Test
    fun `an error can be retried`() = runTest(main.dispatcher) {
        var fail = true
        catalog.searchResult = { if (fail) error("offline") else SearchPage(listOf(title(1)), null, false) }
        val vm = vm()
        vm.onQueryChange("a")
        advanceUntilIdle()
        assertTrue(vm.state.value.error)

        fail = false
        vm.retry()
        advanceUntilIdle()
        assertFalse(vm.state.value.error)
        assertEquals(listOf(1), vm.state.value.items.map { it.id })
    }
}
