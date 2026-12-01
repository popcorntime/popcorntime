package app.popcorntime.tv.ui

import app.popcorntime.tv.data.model.Reaction
import app.popcorntime.tv.ui.details.DetailsUiState
import app.popcorntime.tv.ui.details.DetailsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetailsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val catalog = FakeCatalog()
    private fun DetailsViewModel.content() = state.value as DetailsUiState.Content

    @Test
    fun `like, then like again, clears the reaction`() = runTest(main.dispatcher) {
        val vm = DetailsViewModel(1, catalog, testPrefs)
        advanceUntilIdle()

        vm.toggle(Reaction.LIKE)
        assertEquals(Reaction.LIKE, vm.content().details.reaction) // shows before the server answers
        advanceUntilIdle()
        vm.toggle(Reaction.LIKE)
        advanceUntilIdle()

        assertNull(vm.content().details.reaction)
        assertEquals(listOf(Reaction.LIKE, null), catalog.reactionCalls)
    }

    @Test
    fun `dislike replaces like`() = runTest(main.dispatcher) {
        catalog.details = catalog.details.copy(reaction = Reaction.LIKE)
        val vm = DetailsViewModel(1, catalog, testPrefs)
        advanceUntilIdle()
        vm.toggle(Reaction.DISLIKE)
        advanceUntilIdle()
        assertEquals(Reaction.DISLIKE, vm.content().details.reaction)
    }

    @Test
    fun `a failed save puts the old reaction back`() = runTest(main.dispatcher) {
        catalog.reactionFails = true
        val vm = DetailsViewModel(1, catalog, testPrefs)
        advanceUntilIdle()
        vm.toggle(Reaction.LIKE)
        advanceUntilIdle()
        assertNull(vm.content().details.reaction)
        assertTrue(vm.content().reactionFailed)
    }

    @Test
    fun `carries the country for watch links`() = runTest(main.dispatcher) {
        val vm = DetailsViewModel(1, catalog, testPrefs)
        advanceUntilIdle()
        assertEquals("US", vm.content().country)
        assertFalse(vm.content().reactionFailed)
    }
}
