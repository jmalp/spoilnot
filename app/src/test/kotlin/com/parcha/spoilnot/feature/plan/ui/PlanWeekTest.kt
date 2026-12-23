package com.parcha.spoilnot.feature.plan.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.MealWeek
import com.parcha.spoilnot.feature.recipes.domain.recipe
import com.parcha.spoilnot.testing.setThemed
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Plan tab's week (DESIGN 5.9, 19.12): the row of days, the header's line, and how rows read. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PlanWeekTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 27)
    private val start = LocalDate.of(2026, 10, 26)
    private var chosen by mutableStateOf<LocalDate?>(null)
    private val added = mutableListOf<Pair<LocalDate, MealSlot>>()
    private var filled = 0
    private val handlers = PlanHandlers(
        {}, {}, {}, { day, slot -> added += day to slot }, {}, {}, {}, {}, {},
        onRescueWeek = { filled++ },
        onPickDay = { chosen = it },
    )

    private val meals = listOf(
        planned("m1", 27, MealSlot.Dinner, "Curry", "r1", 4, listOf("u1", "u2")),
        planned("m2", 27, MealSlot.Dinner, "Rice", null, null, emptyList()),
        planned("m3", 31, MealSlot.Lunch, "Soup", null, 2, listOf("u2")),
    )

    private fun state(weeksAway: Long = 0) = PlanViewModel.UiState(
        loading = false,
        weekStart = start,
        weeksAway = weeksAway,
        days = MealWeek.build(start, meals, today),
        members = listOf(Member("u1", "Sam", Role.Owner, null), Member("u2", "Alex", Role.Member, null)),
        recipes = listOf(recipe("r1", "Curry")),
        myUid = "u1",
    )

    private fun show(state: PlanViewModel.UiState, fontScale: Float = 1f) {
        compose.setThemed(dark = false, fontScale = fontScale) {
            PlanTab(
                state.copy(chosenDay = chosen),
                remember {
                    SnackbarHostState()
                },
                onOpenSettings = {},
                handlers = handlers,
            )
        }
    }

    @Test
    fun eachDayButtonIsNamedInFull_todaySaysSo() {
        show(state())
        compose.onNodeWithTag("plan_day_button_2026-10-27")
            .assertContentDescriptionEquals("Tuesday, Oct 27, today")
            .assertHasClickAction()
        compose.onNodeWithTag("plan_day_button_2026-10-28").assertContentDescriptionEquals("Wednesday, Oct 28")
        // What a tap does, for TalkBack: "double tap to show this day".
        val label = compose.onNodeWithTag("plan_day_button_2026-10-28").fetchSemanticsNode()
            .config[SemanticsActions.OnClick].label
        assertEquals("Show this day", label)
    }

    @Test
    fun aDayButtonSwitchesTheFocusedDay() {
        show(state())
        compose.onNodeWithTag("plan_day_button_2026-10-29").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("plan_day_2026-10-29").assertIsDisplayed()
        compose.onNodeWithTag("plan_day_button_2026-11-01").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("plan_day_2026-11-01").assertIsDisplayed()
    }

    /** Add meal starts on the day that shows (DESIGN 20.11): today, then whichever day was tapped. */
    @Test
    fun addMealIsForTheDayShown() {
        show(state())
        compose.onNodeWithTag("fab_add_meal").performClick()
        compose.onNodeWithTag("plan_day_button_2026-10-29").performClick()
        compose.onNodeWithTag("fab_add_meal").performClick()
        assertEquals(listOf(today, LocalDate.of(2026, 10, 29)), added.map { it.first })
    }

    @Test
    fun atNormalTextTheRowFitsTheWidth() {
        show(state())
        compose.onNode(hasTestTag("plan_day_row") and hasScrollAction()).assertDoesNotExist()
    }

    @Test
    fun atLargeTextTheRowScrollsSideways() {
        show(state(), fontScale = 2f)
        compose.onNode(hasTestTag("plan_day_row") and hasScrollAction()).assertExists()
    }

    @Test
    fun theWeekIsNamedUnderTheTitle_andOtherWeeksGoBackToThisWeek() {
        var weeksAway by mutableStateOf(0L)
        compose.setThemed(dark = false, fontScale = 1f) {
            PlanTab(state(weeksAway), remember { SnackbarHostState() }, onOpenSettings = {}, handlers = handlers)
        }
        compose.onNodeWithText("This week").assertIsDisplayed()
        compose.onNodeWithTag("plan_this_week").assertDoesNotExist()
        val names = mapOf(1L to "Next week", 2L to "In 2 weeks", -1L to "Last week", -2L to "2 weeks ago")
        names.forEach { (weeks, name) ->
            weeksAway = weeks
            compose.onNodeWithText(name).assertIsDisplayed()
            compose.onNodeWithTag("plan_this_week").assertIsDisplayed()
        }
    }

    /** Wednesday to Sunday but Tuesday: today's dinner is planned, Monday's is past (DESIGN 20.11). */
    @Test
    fun openDinnersAreCountedFromToday_andAutoFillIsOnTheirCard() {
        show(state())
        compose.onNodeWithText("5 open dinners this week").assertIsDisplayed()
        compose.onNodeWithTag("plan_rescue_week").performClick()
        assertEquals(1, filled)
    }

    /** The sheet starts on the day and meal it was opened for, and both can be changed (DESIGN 20.11). */
    @Test
    fun addMealCanChangeItsDayAndMeal() {
        var landed: Pair<LocalDate, MealSlot>? = null
        compose.setThemed(dark = false, fontScale = 1f) {
            AddMealSheet(
                today, MealSlot.Dinner, MealWeek.days(start), emptyList(), emptyList(), emptyList(), "u1",
                onAddRecipe = { _, _, _, _ -> },
                onAddOther = { day, slot, _, _ -> landed = day to slot },
                onDismiss = {},
            )
        }
        compose.onNodeWithText("Dinner · Tuesday, Oct 27").assertIsDisplayed()
        compose.onNodeWithTag("plan_add_day_2026-10-28").performClick()
        compose.onNodeWithTag("plan_add_slot_breakfast").performClick()
        compose.onNodeWithText("Breakfast · Wednesday, Oct 28").assertIsDisplayed()
        compose.onNodeWithTag("plan_other_field").performTextInput("Leftovers")
        compose.onNodeWithTag("plan_add_other").performClick()
        assertEquals(LocalDate.of(2026, 10, 28) to MealSlot.Breakfast, landed)
    }

    @Test
    fun aMealIsOneSentence_andEmptySlotsHavePlus() {
        show(state())
        compose.onNodeWithTag("plan_meal_m1")
            .assertContentDescriptionEquals("Dinner: Curry, 4 servings, cooking: You, Alex")
            .assertHasClickAction()
        compose.onNodeWithContentDescription("Add to Breakfast, Tuesday, Oct 27").assertHasClickAction()
        // Today's title is a heading; switching to Wednesday shows Wednesday's heading.
        compose.onNode(isHeading() and hasText("Tuesday, Oct 27")).assertExists()
        compose.onNodeWithTag("plan_day_button_2026-10-28").performClick()
        compose.waitForIdle()
        compose.onNode(isHeading() and hasText("Wednesday, Oct 28")).assertExists()
    }
}
