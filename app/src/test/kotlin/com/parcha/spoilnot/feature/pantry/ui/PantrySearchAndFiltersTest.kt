package com.parcha.spoilnot.feature.pantry.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onChildAt
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.parcha.spoilnot.core.navigation.TopLevelDestination
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.batch
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.product
import com.parcha.spoilnot.feature.pantry.domain.PantryGrouping
import com.parcha.spoilnot.feature.pantry.domain.PantryItems
import com.parcha.spoilnot.feature.pantry.domain.PantryQuery
import com.parcha.spoilnot.feature.pantry.domain.PantrySort
import com.parcha.spoilnot.testing.setTabShell
import com.parcha.spoilnot.testing.setThemed
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pantry's search field and filters (DESIGN 5.2; owner, 2026-11-21): the field shows what was typed even while the
 * pantry's state comes back later, and taking a filter off starts the list at the top again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PantrySearchAndFiltersTest {
    @get:Rule
    val compose = createComposeRule()

    private fun location(i: Int) = if (i % 2 == 0) Location.Fridge else Location.Pantry

    private val products = (1..30).map { i -> product("p$i", name = "Item $i", location = location(i)) }

    // Nothing needs using up soon, so the default view has no Use first group: one group, keyed as a filtered list's
    // is (the owner's case, 2026-11-21).
    private val batches = (1..30).map { i ->
        batch("b$i", "p$i", inDays = 30L + i, name = "Item $i", location = location(i))
    }

    private fun state(query: PantryQuery = PantryQuery()): PantryViewModel.UiState {
        val all = PantryItems.all(products, batches, TODAY)
        return PantryViewModel.UiState(
            loading = false,
            groups = PantryItems.build(all, query),
            itemCount = all.size,
            query = query,
            today = TODAY,
            data = PantryData(products, batches, fromCache = false),
        )
    }

    private fun handlers(onSearch: (String) -> Unit = {}, onFilter: (PantryFilter) -> Unit = {}) = PantryHandlers(
        onAdd = {},
        onSearch = onSearch,
        onFilter = onFilter,
        onSort = {},
        onGroup = {},
        onRetry = {},
        onOpen = {},
        actions = BatchActions({}, {}, {}, {}, {}),
    )

    @Test
    fun theSearchFieldShowsEveryLetterWhileThePantryCatchesUp() {
        var searchText by mutableStateOf("")
        compose.setThemed(dark = false, fontScale = 1f) {
            // The pantry's state never catches up here; on a phone it comes back off the main thread, a little later
            // than each key. The field must not wait for it.
            PantryTab(
                state = state(),
                searchText = searchText,
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers(onSearch = { searchText = it }),
            )
        }
        for (c in "item 12") compose.onNodeWithTag("pantry_search").performTextInput(c.toString())
        compose.onNodeWithTag("pantry_search").assertTextEquals("item 12")
        assertEquals("item 12", searchText)
    }

    @Test
    fun takingAFilterOffStartsTheListAtTheTop() {
        var state by mutableStateOf(state())
        val list = LazyListState()
        compose.setThemed(dark = false, fontScale = 1f) {
            PantryTab(
                state = state,
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers(),
                listState = list,
            )
        }
        compose.waitForIdle()
        assertEquals(0 to 0, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)

        state = state(PantryQuery(filter = PantryFilter.Fridge))
        compose.waitForIdle()
        assertEquals(0 to 0, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)

        // Before, the default view kept the filtered list's first row in view (Item 2, the Fridge's first), with Item 1
        // above it out of sight: the same key in both lists.
        state = state()
        compose.waitForIdle()
        assertEquals(0 to 0, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)
    }

    @Test
    fun aNewSearchStartsAtTheTopEvenFromFarDown() {
        var state by mutableStateOf(state())
        val list = LazyListState()
        compose.setThemed(dark = false, fontScale = 1f) {
            PantryTab(
                state = state,
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers(),
                listState = list,
            )
        }
        compose.runOnIdle { list.requestScrollToItem(20) }
        compose.waitForIdle()
        state = state(PantryQuery(search = "item"))
        compose.waitForIdle()
        assertEquals(0 to 0, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)
    }

    private fun show(state: PantryViewModel.UiState, handlers: PantryHandlers, selected: Set<String> = emptySet()) =
        compose.setThemed(dark = false, fontScale = 1f) {
            PantryTab(
                state = state,
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers,
                selectedIds = selected,
            )
        }

    /** Nothing chosen means everything, so there is no "All"; tapping the chosen filter clears it (DESIGN 20.9). */
    @Test
    fun tappingTheChosenFilterShowsEverythingAgain() {
        var state by mutableStateOf(state())
        compose.setThemed(dark = false, fontScale = 1f) {
            PantryTab(
                state = state,
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers(onFilter = { state = state(PantryQuery(filter = it)) }),
            )
        }
        compose.onNodeWithTag("pantry_filter_All").assertDoesNotExist()
        compose.onNodeWithTag("pantry_filter_Fridge").performScrollTo().assertIsNotSelected().performClick()
        compose.onNodeWithTag("pantry_filter_Fridge").assertIsSelected()
        compose.onNodeWithTag("pantry_item_b1").assertDoesNotExist()

        compose.onNodeWithTag("pantry_filter_Fridge").performClick()
        compose.onNodeWithTag("pantry_filter_Fridge").assertIsNotSelected()
        compose.onNodeWithTag("pantry_item_b1").assertExists()
    }

    /** The sort button is in the first heading (DESIGN 20.9), which names the order when no group does. */
    @Test
    fun theSortButtonStaysWhateverTheListShows() {
        var state by mutableStateOf(state())
        compose.setThemed(dark = false, fontScale = 1f) {
            PantryTab(
                state = state,
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers(),
            )
        }
        val sort = compose.onNodeWithContentDescription("Sort and group")
        sort.assertExists()
        compose.onNode(isHeading() and hasText("Soonest expiry")).assertExists()

        state = state(PantryQuery(sort = PantrySort.Name, filter = PantryFilter.Fridge))
        compose.onNode(isHeading() and hasText("Name")).assertExists()
        sort.assertExists()

        state = state(PantryQuery(grouping = PantryGrouping.Location))
        compose.onNode(isHeading() and hasText("Fridge")).assertExists()
        sort.assertExists()

        state = state(PantryQuery(search = "nothing like it"))
        compose.onNodeWithText("Nothing matches", substring = true).assertExists()
        sort.assertExists()
    }

    /** Selecting keeps the search and the filters, and the header counts and closes it (DESIGN 20.9, [select]). */
    @Test
    fun theHeaderAndTheToolbarWhileSelecting() {
        val calls = mutableListOf<String>()
        val handlers = handlers().copy(
            onClearSelection = { calls += "clear" },
            onBulkStillGood = { calls += "good" },
            onBulkMoveToFreezer = { calls += "freezer" },
            onBulkThrowAway = { calls += "throw" },
            onBulkUsedUp = { calls += "used" },
        )
        // Still good is for food that needs attention, so one of the two does.
        val soon = batches.map { if (it.id == "b1") it.copy(expiryDate = TODAY.plusDays(2)) else it }
        val shown = state().copy(
            groups = PantryItems.build(PantryItems.all(products, soon, TODAY), PantryQuery()),
            data = PantryData(products, soon, fromCache = false),
        )
        show(shown, handlers, selected = setOf("b1", "b2"))

        compose.onNode(isHeading() and hasText("2 selected")).assertExists()
        compose.onNodeWithTag("pantry_search").assertExists()
        compose.onNodeWithTag("pantry_filter_Fridge").assertExists()
        compose.onNodeWithTag("pantry_item_b1").onChildAt(0).assertIsSelected()
        compose.onNodeWithTag("pantry_item_b3").onChildAt(0).assertIsNotSelected()
        listOf("bulk_still_good", "bulk_move_freezer", "bulk_throw_away", "bulk_used_up", "selection_clear").forEach {
            compose.onNodeWithTag(it).performClick()
        }
        assertEquals(listOf("good", "freezer", "throw", "used", "clear"), calls)
    }

    /** Long press and the row's menu start a selection; only a wide window has a Select button (DESIGN 20.19). */
    @Test
    fun aPhoneHasNoSelectButton() {
        show(state(), handlers())
        compose.onNodeWithTag("button_select_items").assertDoesNotExist()
    }

    /** The selection toolbar takes the tab bar's place (DESIGN 20.7), and gives it back. */
    @Test
    fun selectingItemsHidesTheTabBar() {
        var selecting by mutableStateOf(false)
        compose.setTabShell(dark = false, fontScale = 1f, tab = TopLevelDestination.Pantry) {
            PantryTab(
                state = state(),
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers(),
                selecting = selecting,
            )
        }
        compose.onNodeWithTag("tab_bar").assertExists()
        compose.onNodeWithTag("fab_add_item").assertExists()

        selecting = true
        compose.onNodeWithTag("pantry_selection_bar").assertExists()
        compose.onNodeWithTag("tab_bar").assertDoesNotExist()
        compose.onNodeWithTag("fab_add_item").assertDoesNotExist()

        selecting = false
        compose.onNodeWithTag("tab_bar").assertExists()
    }

    @Test
    fun theMicrophoneShowsWhileTheSearchIsEmpty() {
        var searchText by mutableStateOf("")
        compose.setThemed(dark = false, fontScale = 1f) {
            PantryTab(
                state = state(),
                searchText = searchText,
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers(onSearch = { searchText = it }),
            )
        }
        compose.onNodeWithTag("voice_input", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("pantry_search").performTextInput("milk")
        compose.onNodeWithTag("voice_input", useUnmergedTree = true).assertDoesNotExist()
    }
}
