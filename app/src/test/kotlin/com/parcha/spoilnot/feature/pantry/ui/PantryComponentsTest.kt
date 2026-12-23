package com.parcha.spoilnot.feature.pantry.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onChildAt
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.DateType
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.batch
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.product
import com.parcha.spoilnot.feature.pantry.domain.PantryItem
import com.parcha.spoilnot.feature.pantry.domain.PantryItems
import com.parcha.spoilnot.feature.pantry.domain.Product
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.pantry.domain.StockDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Compose component tests on the JVM (DESIGN 13.1), on a phone-sized screen. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PantryComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    private val noActions = BatchActions({}, {}, {}, {}, {})

    /**
     * A row for one milk that expires in [days] (DESIGN 19.6): short status words on screen, the full wording read. The
     * second line joins its parts with a no-break space before each "·".
     */
    private fun row(days: Long?, type: DateType = DateType.UseBy) {
        val item = PantryItems.all(
            listOf(product("milk")),
            listOf(batch("m1", "milk", inDays = days, dateType = type)),
            TODAY,
        ).single()
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { PantryItemRow(item, TODAY, noActions, {}) }
        }
    }

    @Test
    fun aRowShowsShortStatusWordsAndReadsTheFullWording() {
        row(1)
        compose.onNodeWithText("Tomorrow\u00A0· Fridge", useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasContentDescription("Milk, 1 piece, Expires tomorrow, Fridge")).assertIsDisplayed()
    }

    @Test
    fun expiredUseByTellsYouToThrowItAway() {
        row(-2)
        compose.onNodeWithText("Expired\u00A0· Fridge", useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasContentDescription("Expired 2 days ago. Throw it away", substring = true)).assertIsDisplayed()
    }

    @Test
    fun bestBeforeUsesSofterWording() {
        row(-2, DateType.BestBefore)
        compose.onNodeWithText("Past best before\u00A0· Fridge", useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasContentDescription("Past its best before date. Check before using", substring = true))
            .assertIsDisplayed()
    }

    @Test
    fun soonAndWeekCountDays() {
        row(3)
        compose.onNodeWithText("3 days\u00A0· Fridge", useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasContentDescription("Expires in 3 days", substring = true)).assertIsDisplayed()
    }

    @Test
    fun aRowWithoutADateSaysSo() {
        row(null)
        compose.onNodeWithText("No expiry date\u00A0· Fridge", useUnmergedTree = true).assertIsDisplayed()
    }

    private fun items(products: List<Product>, batches: List<StockBatch>) = PantryItems.all(products, batches, TODAY)

    @Test
    fun anOpenedRowSaysSoAndItsMenuNoLongerOffersMarkOpened() {
        val sealed = items(listOf(product("milk")), listOf(batch("m1", "milk", inDays = 3))).single()
        var marked: String? = null
        val actions = BatchActions({}, {}, {}, {}, {}, onOpened = { marked = it.id })
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { PantryItemRow(sealed, TODAY, actions, {}) }
        }
        compose.onNodeWithTag("menu_m1").performClick()
        compose.onNodeWithText("Mark opened").performClick()
        assertEquals("m1", marked)
    }

    @Test
    fun anOpenedRowReadsOpened() {
        val opened = items(
            listOf(product("milk")),
            listOf(batch("m1", "milk", inDays = 3).copy(openedOn = TODAY)),
        ).single()
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { PantryItemRow(opened, TODAY, noActions, {}) }
        }
        compose.onNodeWithText("Opened", substring = true).assertExists()
        compose.onNodeWithTag("menu_m1").performClick()
        compose.onNodeWithText("Mark opened").assertDoesNotExist()
    }

    @Test
    fun rowReadsNameQuantityStatusAndLocation() {
        val item = items(listOf(product("milk")), listOf(batch("m1", "milk", quantity = 2.0, inDays = 1))).single()
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { PantryItemRow(item, TODAY, noActions, {}) }
        }
        compose.onNode(hasContentDescription("Milk, 2 pieces, Expires tomorrow, Fridge")).assertIsDisplayed()
    }

    @Test
    fun staplesAtZeroShowOutAndOpenToAddStock() {
        val item = items(listOf(product("oil", name = "Olive oil", min = 1.0)), emptyList()).single()
        var opened: PantryItem? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { PantryItemRow(item, TODAY, noActions, { opened = it }) }
        }
        compose.onNode(hasContentDescription("Olive oil, out of stock")).assertIsDisplayed()
        compose.onNodeWithText("Out\u00A0· Fridge", useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(hasContentDescription("Olive oil, out of stock")).performClick()
        assertTrue(opened is PantryItem.Out)
    }

    @Test
    fun tappingAPurchaseOpensItForEditing() {
        val item = items(listOf(product("milk")), listOf(batch("m1", "milk"))).single()
        var opened: PantryItem? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { PantryItemRow(item, TODAY, noActions, { opened = it }) }
        }
        compose.onNodeWithTag("pantry_item_m1").onChildAt(0).performClick()
        assertEquals("m1", (opened as PantryItem.Purchase).batch.id)
    }

    @Test
    fun everySwipeActionHasAMenuEquivalent() {
        val calls = mutableListOf<String>()
        val actions = BatchActions(
            onMinus = { calls += "minus" },
            onPlus = { calls += "plus" },
            onUsedUp = { calls += "used" },
            onThrowAway = { calls += "throw" },
            onMove = { calls += "move" },
        )
        val item = items(listOf(product("milk")), listOf(batch("m1", "milk", quantity = 2.0))).single()
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { PantryItemRow(item, TODAY, actions, {}) }
        }
        listOf("Use 1", "Add 1", "Used up", "Throw away", "Move").forEach { entry ->
            compose.onNodeWithContentDescription("More actions for Milk").performClick()
            compose.onNodeWithText(entry).performClick()
        }
        assertEquals(listOf("minus", "plus", "used", "throw", "move"), calls)
    }

    @Test
    fun theAmountIsPlainTextWithAFullTargetAndOpensTheStepper() {
        val item = items(listOf(product("milk")), listOf(batch("m1", "milk", quantity = 2.0))).single()
        var asked: String? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                PantryItemRow(item, TODAY, noActions, {}, onToggleQty = { asked = it })
            }
        }
        compose.onNodeWithTag("qty_pill_m1").assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals("m1", asked)
    }

    @Test
    fun addFormValidatesAndSavesDecimals() {
        var saved: StockDraft? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(emptyList(), emptySet(), TODAY) {
                    saved =
                        it
                }
            }
        }
        compose.onNodeWithTag("button_save_item").performClick()
        compose.onNodeWithText("Enter a name.").assertIsDisplayed()
        assertNull(saved)

        compose.onNodeWithTag("field_name").performTextInput("  Rice ")
        compose.onNodeWithTag("field_quantity").performTextClearance()
        compose.onNodeWithTag("field_quantity").performTextInput("1,5")
        // Rice guesses PantryStaples -> Location.Pantry, so quick-date chips show Pantry horizons (+2w..+6m).
        compose.onNodeWithTag("field_expiry").performScrollTo()
        compose.onNodeWithText("+1 month").performClick()
        compose.onNodeWithTag("button_save_item").performClick()

        assertEquals("Rice", saved?.name)
        assertEquals(1.5, saved!!.quantity, 0.0)
        assertEquals(Location.Pantry, saved.location)
        assertEquals(TODAY.plusMonths(1), saved.expiryDate)
    }

    /** After v1 (UX-09): the keyboard opens on Name, and a new name takes the aisle Groceries would guess. */
    @Test
    fun addFormFocusesNameAndGuessesTheCategoryUntilOneIsPicked() {
        var saved: StockDraft? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(emptyList(), emptySet(), TODAY) { saved = it }
            }
        }
        compose.onNodeWithTag("field_name").assertIsFocused()
        compose.onNodeWithTag("field_name").performTextInput("Greek yogurt")
        compose.onNodeWithTag("button_save_item").performClick()
        assertEquals(Category.Dairy, saved?.category)

        // A category picked by hand stays, whatever the name becomes.
        compose.onNodeWithText("Dairy and eggs").performScrollTo().performClick()
        compose.onNodeWithText("Snacks").performClick()
        compose.onNodeWithTag("field_name").performTextClearance()
        compose.onNodeWithTag("field_name").performTextInput("Spinach")
        compose.onNodeWithTag("button_save_item").performClick()
        assertEquals(Category.Snacks, saved?.category)
    }

    @Test
    fun addFormForAChosenProductDoesNotTakeTheFocus() {
        val rice = product("rice", unit = QuantityUnit.Kilograms)
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(listOf(rice), emptySet(), TODAY, prefill = rice) {}
            }
        }
        compose.onNodeWithTag("field_name").assertIsNotFocused()
    }

    @Test
    fun choosingAnExistingProductFillsItsDefaultsAndLocksItsUnit() {
        val rice = product("rice", unit = QuantityUnit.Kilograms, recent = listOf(30))
        var saved: StockDraft? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(listOf(rice), setOf("rice"), TODAY) {
                    saved =
                        it
                }
            }
        }
        compose.onNodeWithTag("field_name").performTextInput("ri")
        compose.onNode(hasText("Rice")).performClick()
        compose.onNodeWithText("Can't change while you have some").assertIsDisplayed()
        compose.onNodeWithTag("button_save_item").performClick()
        assertEquals(QuantityUnit.Kilograms, saved?.unit)
        assertEquals(TODAY.plusDays(30), saved?.expiryDate)
    }

    @Test
    fun theAutoAddSwitchRevealsKeepAtLeastAndRequiresIt() {
        var saved: StockDraft? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(emptyList(), emptySet(), TODAY) { saved = it }
            }
        }
        compose.onNodeWithTag("field_name").performTextInput("Eggs")
        compose.onNodeWithTag("field_keep_at_least").assertDoesNotExist()
        compose.onNodeWithTag("switch_auto_add").performScrollTo().performClick()
        compose.onNodeWithTag("button_save_item").performClick()
        compose.onNodeWithText("Enter how many to keep, above 0.").performScrollTo().assertIsDisplayed()
        assertNull(saved)
        compose.onNodeWithTag("field_keep_at_least").performTextInput("6")
        compose.onNodeWithTag("button_save_item").performClick()
        assertEquals(6.0, saved!!.minQuantity!!, 0.0)
        assertTrue(saved.autoAddToGrocery)
        assertEquals(DateType.UseBy, saved.dateType)
    }

    /** Quantity and Unit, Category and the list, Keep at least and Buy are equal halves 8 dp apart (DESIGN 20.10). */
    @Test
    fun theFormsPairsAreEqualHalvesWithEachLabelOverItsStepper() {
        val eggs = product("eggs", min = 6.0).copy(buyQuantity = 12.0)
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(listOf(eggs), emptySet(), TODAY, prefill = eggs) {}
            }
        }
        val keep = compose.onNodeWithTag("field_keep_at_least").performScrollTo().getBoundsInRoot()
        val buy = compose.onNodeWithTag("field_buy_quantity").getBoundsInRoot()
        assertEquals(keep.width.value, buy.width.value, 1f)
        assertEquals(8f, (buy.left - keep.right).value, 1f)
        mapOf("Keep at least" to keep, "Buy" to buy).forEach { (label, stepper) ->
            val bounds = compose.onNodeWithText(label, useUnmergedTree = true).getBoundsInRoot()
            assertEquals(label, (stepper.left + stepper.right).value / 2, (bounds.left + bounds.right).value / 2, 1f)
        }
    }

    /** The list always shows, also with one list; the default list is saved as null (DESIGN 20.10). */
    @Test
    fun theDefaultListAlwaysShowsAndIsSavedAsNull() {
        val lists = listOf(
            GroceryList("g1", "Groceries", isDefault = true),
            GroceryList("g2", "Costco", isDefault = false),
        )
        var saved: StockDraft? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(emptyList(), emptySet(), TODAY, groceryLists = lists) { saved = it }
            }
        }
        compose.onNodeWithTag("field_name").performTextInput("Eggs")
        compose.onNodeWithTag("button_save_item").performClick()
        assertNull(saved!!.preferredListId)
        compose.onNodeWithText("Groceries").performScrollTo().performClick()
        compose.onNodeWithText("Costco").performClick()
        compose.onNodeWithTag("button_save_item").performClick()
        assertEquals("g2", saved.preferredListId)
        assertFalse(saved.autoAddToGrocery)
    }

    /** Keep at least and Buy step like the quantity and take decimals; an empty Buy is "not set". */
    @Test
    fun keepAtLeastAndBuyAreSteppersAndAnEmptyBuyIsNotSet() {
        var saved: StockDraft? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(emptyList(), emptySet(), TODAY) { saved = it }
            }
        }
        fun step(tag: String, label: String) =
            compose.onNode(hasContentDescription(label) and hasAnyAncestor(hasTestTag(tag))).performClick()
        compose.onNodeWithTag("field_name").performTextInput("Rice")
        compose.onNodeWithTag("switch_auto_add").performScrollTo().performClick()
        repeat(2) { step("field_keep_at_least", "Add 1") }
        // It stops at the last amount above 0.
        repeat(3) { step("field_keep_at_least", "Remove 1") }
        step("field_buy_quantity", "Add 1")
        step("field_buy_quantity", "Remove 1")
        compose.onNodeWithTag("button_save_item").performClick()
        assertEquals(1.0, saved!!.minQuantity!!, 0.0)
        assertNull(saved.buyQuantity)

        compose.onNodeWithTag("field_buy_quantity").performTextInput("0,5")
        compose.onNodeWithTag("button_save_item").performClick()
        assertEquals(0.5, saved.buyQuantity!!, 0.0)
    }

    /** On a short screen the two steppers come into view above the button without a scroll (DESIGN 20.10). */
    @Test
    @Config(qualifiers = "w411dp-h600dp")
    fun turningKeepSomeInStockOnShowsBothSteppers() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { AddItemForm(emptyList(), emptySet(), TODAY) {} }
        }
        compose.onNodeWithTag("switch_auto_add").performScrollTo().performClick()
        compose.waitForIdle()
        val button = compose.onNodeWithTag("button_save_item").getBoundsInRoot()
        listOf("field_keep_at_least", "field_buy_quantity").forEach { tag ->
            val stepper = compose.onNodeWithTag(tag).assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue("$tag is above the button", stepper.bottom <= button.top)
        }
    }

    /** What an app from before this form kept (15 values by position, a note among them) is dropped, not misread. */
    @Test
    fun aDraftFromAnOlderVersionStartsAfresh() {
        val old = listOf(
            "Milk", "2", "Pieces", "Dairy", null, "fridge", false, "", "", false, true, true, "Top shelf", false, null,
        )
        assertNull(ItemFormState.Saver.restore(old))
    }

    @Test
    fun aDraftIsKeptWithEverythingInIt() {
        val form = ItemFormState(
            "Milk", "2", QuantityUnit.Liters, Category.Dairy, TODAY, Location.Freezer, true, "1", "0.5", "g2",
        ).also { it.expiryEdited = true }
        val scope = SaverScope { true }
        val saved = with(ItemFormState.Saver) { scope.save(form) }!!
        val back = ItemFormState.Saver.restore(saved)!!
        assertEquals(saved, with(ItemFormState.Saver) { scope.save(back) })
        assertEquals("g2", back.preferredListId)
        assertTrue(back.expiryEdited)
    }

    /** The date picker can take the date away again (DESIGN 20.10, the datePick picture). */
    @Test
    fun theDatePickerClearsTheDate() {
        var date: java.time.LocalDate? = TODAY.plusDays(9)
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { ExpiryField(date, TODAY, { date = it }) }
        }
        compose.onNodeWithTag("field_expiry").performClick()
        compose.onNodeWithTag("date_none").performClick()
        assertNull(date)
    }

    @Test
    fun dateChipsToggleAndHaveNoNoExpiryChip() {
        var date: java.time.LocalDate? = null
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                var value by androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf<java.time.LocalDate?>(null)
                }
                DateChips(value, TODAY) {
                    value = it
                    date = it
                }
            }
        }
        compose.onNodeWithText("+3 days").performClick()
        assertEquals(TODAY.plusDays(3), date)
        // Tapping the chosen chip again clears the date (beta feedback).
        compose.onNodeWithText("+3 days").performClick()
        assertNull(date)
        compose.onNodeWithText("No expiry").assertDoesNotExist()
    }

    @Test
    fun dateChipsAdaptToLocationAndCategory() {
        assertEquals(
            listOf(TODAY.plusMonths(1), TODAY.plusMonths(3), TODAY.plusMonths(6), TODAY.plusYears(1)),
            quickDateOptions(Location.Freezer, Category.Frozen, TODAY).map { it.second },
        )
        assertEquals(
            listOf(TODAY.plusWeeks(2), TODAY.plusMonths(1), TODAY.plusMonths(3), TODAY.plusMonths(6)),
            quickDateOptions(Location.Pantry, Category.PantryStaples, TODAY).map { it.second },
        )
        assertEquals(
            listOf(TODAY.plusDays(2), TODAY.plusDays(4), TODAY.plusWeeks(1), TODAY.plusWeeks(2)),
            quickDateOptions(Location.Fridge, Category.Cooked, TODAY).map { it.second },
        )
        assertEquals(
            listOf(TODAY.plusDays(3), TODAY.plusWeeks(1), TODAY.plusWeeks(2), TODAY.plusMonths(1)),
            quickDateOptions(Location.Fridge, Category.Dairy, TODAY).map { it.second },
        )
    }

    @Test
    fun saveAndAddAnotherResetsFormAndSmartLocationFollowsCategory() {
        val added = mutableListOf<StockDraft>()
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                AddItemForm(
                    products = emptyList(),
                    productsWithStock = emptySet(),
                    today = TODAY,
                    onSave = { added += it },
                    onSaveAndAddAnother = { added += it },
                )
            }
        }
        compose.onNodeWithTag("field_name").performTextInput("Frozen peas")
        compose.waitForIdle()
        compose.onNodeWithText("+3 months").assertIsDisplayed()
        compose.onNodeWithTag("button_save_and_add_another").performClick()
        assertEquals(1, added.size)
        assertEquals(Location.Freezer, added[0].location)
        // Form cleared and stayed open for the next item.
        compose.onNodeWithTag("field_name").performTextInput("Pasta")
        compose.waitForIdle()
        compose.onNodeWithTag("button_save_item").performClick()
        assertEquals(2, added.size)
        assertEquals("Pasta", added[1].name)
        assertEquals(Location.Pantry, added[1].location)
    }
}
