package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.parcha.spoilnot.R
import com.parcha.spoilnot.feature.grocery.domain.GroceryLayout
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.StoreOrder
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.ui.BatchActions
import com.parcha.spoilnot.feature.pantry.ui.PantryHandlers
import com.parcha.spoilnot.feature.pantry.ui.PantryTab
import com.parcha.spoilnot.feature.pantry.ui.PantryViewModel
import com.parcha.spoilnot.feature.plan.ui.PlanHandlers
import com.parcha.spoilnot.feature.plan.ui.PlanTab
import com.parcha.spoilnot.feature.plan.ui.PlanViewModel
import com.parcha.spoilnot.feature.recipes.ui.RecipesHandlers
import com.parcha.spoilnot.feature.recipes.ui.RecipesNavigation
import com.parcha.spoilnot.feature.recipes.ui.RecipesTab
import com.parcha.spoilnot.feature.recipes.ui.RecipesViewModel
import com.parcha.spoilnot.testing.setThemed
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every tab's header lines up (DESIGN 20.6): the tab's name, a heading, starts at the same place, with the person
 * button at the same height. Home's header needs its view model, so AppShellTest looks at it.
 */
@RunWith(RobolectricTestRunner::class)
// Real text metrics: without them a title line isn't 40 sp tall and the header can't be compared.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TabHeaderAlignmentTest {
    @get:Rule
    val compose = createComposeRule()

    private val settings = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.open_settings)

    private val pantry = PantryViewModel.UiState(
        loading = false,
        itemCount = 0,
        pantryEmpty = true,
        today = TODAY,
        data = PantryData(emptyList(), emptyList(), fromCache = false),
    )
    private val list = GroceryList("default", "Groceries", isDefault = true)
    private val groceries = GroceriesViewModel.UiState(
        loading = false,
        lists = listOf(list),
        list = list,
        items = emptyList(),
        view = StoreOrder.sort(GroceryLayout.of(emptyList()), emptyList()),
        pantry = PantryData(emptyList(), emptyList(), fromCache = false),
        today = TODAY,
        myUid = "u1",
    )

    private enum class Tab(val title: String) { Pantry("Pantry"), Recipes("Recipes"), Plan("Plan"), Shop("Shop") }

    private var shown by mutableStateOf(Tab.Pantry)

    private fun show(fontScale: Float) = compose.setThemed(dark = false, fontScale = fontScale) {
        val snackbar = remember { SnackbarHostState() }
        when (shown) {
            Tab.Pantry -> PantryTab(
                state = pantry,
                snackbar = snackbar,
                onOpenSettings = {},
                handlers = PantryHandlers({}, {}, {}, {}, {}, {}, {}, BatchActions({}, {}, {}, {}, {})),
            )

            Tab.Recipes -> RecipesTab(
                state = RecipesViewModel.UiState(loading = false),
                snackbar = snackbar,
                navigation = RecipesNavigation({}, {}, {}, {}, {}),
                handlers = RecipesHandlers({}, {}, {}, {}, {}, {}),
            )

            Tab.Plan -> PlanTab(
                state = PlanViewModel.UiState(loading = false, isThisWeek = true),
                snackbar = snackbar,
                onOpenSettings = {},
                handlers = PlanHandlers({}, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}),
            )

            Tab.Shop -> GroceriesTab(
                state = groceries,
                text = "",
                suggestions = emptyList(),
                aisleHint = false,
                snackbar = snackbar,
                onOpenSettings = {},
                handlers = GroceriesHandlers({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}),
            )
        }
    }

    /** The bounds of [tab]'s title, which is a heading, and of its person button. */
    private fun header(tab: Tab): Pair<DpRect, DpRect> {
        shown = tab
        compose.waitForIdle()
        val title = compose.onNode(isHeading() and hasText(tab.title)).getBoundsInRoot()
        return title to compose.onNode(hasContentDescription(settings) and hasClickAction()).getBoundsInRoot()
    }

    private fun assertSame(what: String, expected: Dp, actual: Dp) =
        assertEquals(what, expected.value, actual.value, 0.5f)

    private fun assertHeadersLineUp(fontScale: Float) {
        show(fontScale)
        val (pantryTitle, pantryButton) = header(Tab.Pantry)
        Tab.entries.forEach { tab ->
            val (title, button) = header(tab)
            assertSame("$tab's title starts", pantryTitle.left, title.left)
            assertSame("$tab's person button", pantryButton.right, button.right)
            // Plan has "This week" under its title, which lifts the title (DESIGN 20.11).
            if (tab != Tab.Plan) {
                assertSame("$tab's title top", pantryTitle.top, title.top)
                assertSame("$tab's person button top", pantryButton.top, button.top)
            }
        }
    }

    @Test
    fun everyTabsNameIsAHeadingInTheSamePlace() = assertHeadersLineUp(fontScale = 1f)

    @Test
    fun alsoAtTwiceTheTextSize() = assertHeadersLineUp(fontScale = 2f)

    @Test
    fun theSwitcherKeepsA48DpTargetThatWorksAtItsEdges() {
        show(fontScale = 1f)
        header(Tab.Shop)
        val switcher = compose.onNodeWithTag("grocery_list_switcher")
        val bounds = switcher.getBoundsInRoot()
        assert(bounds.bottom - bounds.top >= 48.dp) { "the switcher is ${bounds.bottom - bounds.top} tall" }
        // A tap near its top edge, outside the title's line, still opens the menu.
        switcher.performTouchInput { click(Offset(centerX, 2f)) }
        compose.onNodeWithText(
            InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.grocery_new_list),
        ).assertExists()
    }
}
