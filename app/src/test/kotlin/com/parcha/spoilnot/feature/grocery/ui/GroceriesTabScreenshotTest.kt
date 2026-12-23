package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.parcha.spoilnot.core.navigation.TopLevelDestination
import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.GroceryLayout
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.ItemSource
import com.parcha.spoilnot.feature.grocery.domain.LocationAccess
import com.parcha.spoilnot.feature.grocery.domain.StoreLocation
import com.parcha.spoilnot.feature.grocery.domain.StoreOrder
import com.parcha.spoilnot.feature.grocery.domain.StoreStay
import com.parcha.spoilnot.feature.grocery.domain.StoreVisitors
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.testing.Screenshots
import com.parcha.spoilnot.testing.setTabShell
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Groceries tab in the 2026-11 look (DESIGN 19.5, 19.7, 19.10): what is left to buy above the list's name, the
 * round quick-add field, the aisles as groups of rows with their label chips, and In cart. Light and dark, text at 1.0
 * and 2.0.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class GroceriesTabScreenshotTest(private val dark: Boolean, private val fontScale: Float) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0} font={1}")
        fun params() = Screenshots.params()
    }

    @get:Rule
    val compose = createComposeRule()

    private fun item(
        id: String,
        name: String,
        category: Category,
        quantity: Double? = null,
        source: ItemSource = ItemSource.Manual,
        checked: Boolean = false,
        by: String? = "u1",
    ) = GroceryItem(
        id = id,
        name = name,
        nameKey = name.lowercase(),
        quantity = quantity,
        unit = quantity?.let { QuantityUnit.Pieces },
        note = null,
        category = category,
        checked = checked,
        checkedBy = null,
        source = source,
        productId = null,
        recipeId = null,
        createdBy = by,
        createdAt = null,
    )

    private val items = listOf(
        item("eggs", "Eggs", Category.Dairy, 12.0, by = "u2"),
        item("oil", "Olive oil", Category.Dairy, 1.0, ItemSource.LowStock, by = null),
        item("tortillas", "Tortillas", Category.Bakery, 2.0, ItemSource.MealPlan, by = null),
        item("flour", "Flour", Category.PantryStaples, 2.0, ItemSource.Recipe, by = null),
        item("milk", "Milk", Category.Dairy, 2.0, checked = true),
    )

    private val names = mapOf("u1" to "Sam", "u2" to "Jordan")

    private val state = GroceriesViewModel.UiState(
        loading = false,
        lists = listOf(GroceryList("default", "Groceries", isDefault = true)),
        list = GroceryList("default", "Groceries", isDefault = true),
        items = items,
        view = StoreOrder.sort(GroceryLayout.of(items), emptyList()),
        addedBy = addedBy(items, "u1", names),
        memberNames = names,
        pantry = PantryData(emptyList(), emptyList(), fromCache = false),
        today = TODAY,
        myUid = "u1",
    )

    private val handlers = GroceriesHandlers({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})

    private fun show(state: GroceriesViewModel.UiState, handlers: GroceriesHandlers = this.handlers) =
        compose.setTabShell(
            dark,
            fontScale,
            TopLevelDestination.Groceries,
            state.toBuy.takeIf {
                state.store != null
            },
        ) {
            GroceriesTab(
                state = state,
                text = "",
                suggestions = emptyList(),
                aisleHint = false,
                snackbar = remember { SnackbarHostState() },
                onOpenSettings = {},
                handlers = handlers,
            )
        }

    @Test
    fun theListInAislesAndTheCart() {
        // A store is saved, so there is no Set store button.
        val store = StoreLocation(address = "1240 Market Way", lat = 40.0, lng = -74.0)
        val saved = state.list!!.copy(storeLocation = store)
        show(state.copy(lists = listOf(saved), list = saved))

        compose.onNodeWithTag("grocery_set_store").assertDoesNotExist()
        // Eggs, Olive oil, Tortillas and Flour are left to buy; Milk is in the cart.
        compose.onNodeWithText("4 to buy").assertExists()
        compose.onNode(isHeading() and hasText("Dairy and eggs")).assertExists()
        compose.onNodeWithText("Added by Jordan", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Added automatically", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("fab_add_to_pantry").assertHasClickAction()
        compose.onNodeWithText("Unpack 1 to pantry").assertExists()
        compose.onRoot().captureRoboImage(Screenshots.screenshotName("groceries_tab", dark, fontScale))
    }

    /** Store mode (DESIGN 20.15): its own header with the add field, no list picker, and nothing to leave it with. */
    @Test
    fun storeMode() {
        val now = Instant.parse("2026-12-23T15:00:00Z")
        show(state.copy(store = StoreStay("default", "Corner Market", now, now)))

        compose.onNode(isHeading() and hasText("In store · Corner Market")).assertExists()
        compose.onNodeWithText("1 of 5 in cart").assertExists()
        compose.onNodeWithText("Groceries list").assertExists()
        compose.onNodeWithTag("grocery_quick_add").assertExists()
        compose.onNodeWithTag("grocery_list_switcher").assertDoesNotExist()
        compose.onNodeWithText("Leave").assertDoesNotExist()
        compose.onNodeWithText("Unpack 1 to pantry").assertHasClickAction()
        compose.onRoot().captureRoboImage(Screenshots.screenshotName("groceries_store_mode", dark, fontScale))
    }

    private val jordanIsThere =
        listOf(StoreVisitors("default", "Corner Market", you = false, others = listOf("Jordan")))
    private val jordansCart = items.map { if (it.checked) it.copy(checkedBy = "u2") else it }

    /** Someone else shops the open list (DESIGN 20.16): their cart isn't yours to clear or unpack. */
    @Test
    fun someoneElseShopsIt() {
        val cart = StoreOrder.sort(GroceryLayout.of(jordansCart), emptyList())
        show(state.copy(items = jordansCart, view = cart, shoppers = jordanIsThere))

        compose.onNodeWithTag("grocery_shoppers").assert(
            hasText("Jordan is at Corner Market") and hasText("Got 1 of 5 so far. Add what you need."),
        )
        compose.onNodeWithText("Clear cart").assertDoesNotExist()
        compose.onNodeWithTag("fab_add_to_pantry").assertDoesNotExist()
        compose.onRoot().captureRoboImage(Screenshots.screenshotName("groceries_someone_shops", dark, fontScale))
    }

    @Test
    fun bothInStore() {
        val now = Instant.parse("2026-12-23T15:00:00Z")
        val cart = StoreOrder.sort(GroceryLayout.of(jordansCart), emptyList())
        show(
            state.copy(
                items = jordansCart,
                view = cart,
                shoppers = jordanIsThere.map { it.copy(you = true) },
                store = StoreStay("default", "Corner Market", now, now),
            ),
        )

        compose.onNodeWithTag("grocery_shoppers").assert(
            hasText("Jordan is here too") and hasText("You both see what gets checked off."),
        )
        compose.onNodeWithTag("fab_add_to_pantry").assertHasClickAction()
        compose.onRoot().captureRoboImage(Screenshots.screenshotName("groceries_both_in_store", dark, fontScale))
    }

    @Test
    fun locationOff() {
        var asked = 0
        val store = StoreLocation("Corner Market", lat = 40.0, lng = -74.0)
        val saved = state.list!!.copy(storeLocation = store)
        show(
            state.copy(lists = listOf(saved), list = saved, locationProblem = LocationAccess.PhoneOff),
            handlers.copy(onTurnOnLocation = { asked++ }),
        )

        compose.onNodeWithText("Location is off, so store mode can't start").assertExists()
        compose.onNodeWithTag("store_location_turn_on").performClick()
        assertEquals(1, asked)
        compose.onRoot().captureRoboImage(Screenshots.screenshotName("groceries_location_off", dark, fontScale))
    }

    /** A list with no saved store offers Set store beside the person button (DESIGN 20.14). */
    @Test
    fun aListWithoutAStoreOffersToSetOne() {
        var opened = 0
        val hardware = GroceryList("hardware", "Hardware", isDefault = false)
        show(
            state.copy(lists = state.lists + hardware, list = hardware, items = emptyList(), view = noItems),
            handlers.copy(onOpenStoreLocation = { opened++ }),
        )

        compose.onNodeWithText("All caught up").assertExists()
        compose.onNodeWithTag("grocery_set_store").performClick()
        assertEquals(1, opened)
        compose.onRoot().captureRoboImage(Screenshots.screenshotName("groceries_no_store", dark, fontScale))
    }

    /** The picker's menu names every list with what is left to buy on it; there is no row of chips (DESIGN 20.14). */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun theMenuShowsEachListsCount() {
        val costco = GroceryList("costco", "Costco", isDefault = false)
        val atCostco = listOf(StoreVisitors("costco", "Costco", you = false, others = listOf("Jordan")))
        val menu = mutableListOf<Boolean>()
        show(
            state.copy(lists = state.lists + costco, otherCounts = mapOf("costco" to 2), shoppers = atCostco),
            handlers.copy(onListMenu = { menu += it }),
        )
        compose.onNodeWithText("Costco", substring = true).assertDoesNotExist()

        compose.onNodeWithTag("grocery_list_switcher").performClick()

        compose.waitForIdle()
        assertTrue("the menu asks for the other lists' counts", menu.last())
        compose.onNodeWithText("Groceries · 4").assertExists()
        compose.onNodeWithText("Costco · 2", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Jordan is there", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Store location").assertExists()
        // Only the phone's location starts store mode (DESIGN 20.15).
        compose.onNodeWithText("In-Store", substring = true).assertDoesNotExist()
        captureScreenRoboImage(Screenshots.screenshotName("groceries_list_menu", dark, fontScale))
    }

    private val noItems = StoreOrder.sort(GroceryLayout.of(emptyList()), emptyList())
}
