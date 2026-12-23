package com.parcha.spoilnot.feature.recipes.ui

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.feature.recipes.domain.Ingredient
import com.parcha.spoilnot.feature.recipes.domain.IngredientPlace
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeContent
import com.parcha.spoilnot.feature.recipes.domain.Step
import com.parcha.spoilnot.testing.setThemed
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The recipe screens' new look (DESIGN 19.12): cook mode's top and buttons, and a recipe's numbered steps. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class RecipeLookTest {
    @get:Rule
    val compose = createComposeRule()

    private val recipe = Recipe(
        "r",
        RecipeContent(
            title = "Test pancakes",
            servings = 4,
            ingredients = listOf(Ingredient("2 cups flour")),
            steps = listOf(Step("Whisk."), Step("Cook.")),
        ),
    )

    @Test
    fun cookModeSaysTheStepUnderTheName_andItsButtonsFollowThePage() {
        var backs = 0
        compose.setThemed(dark = false, fontScale = 1f) {
            CookSteps(recipe, servings = 4, Modifier.height(800.dp), onBack = { backs++ })
        }
        compose.onNode(isHeading() and hasText("Test pancakes")).assertExists()
        compose.onNodeWithText("Step 1 of 2 · screen stays on").assertExists()
        // The screen's Back, and the step's Back named for what it does (review A11Y-08).
        compose.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
        compose.onNode(hasContentDescription("Back to the previous step")).assertIsNotEnabled()
        compose.onNodeWithTag("cook_next").assertIsEnabled().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Step 2 of 2 · screen stays on").assertExists()
        compose.onNode(hasContentDescription("Back to the previous step")).assertIsEnabled()
        compose.onNodeWithTag("cook_next").assertIsNotEnabled()
        compose.onNodeWithText("Ingredients").assertHasClickAction()
    }

    /** A timer counts down on every step, pauses, takes another minute and says when it is done (DESIGN 20.13). */
    @Test
    fun aTimerFollowsTheStepsAndSaysWhenItIsDone() {
        var now = 0L
        val timed = recipe.copy(content = recipe.content.copy(steps = listOf(Step("Rest 5 minutes."), Step("Cook."))))
        compose.setThemed(dark = false, fontScale = 1f) {
            CookSteps(timed, servings = 4, Modifier.height(800.dp), nowMs = { now })
        }
        fun pass(seconds: Int) {
            now += seconds * 1000L
            compose.mainClock.advanceTimeBy(600)
            compose.waitForIdle()
        }
        compose.onNodeWithTag("cook_timer_pill_300").performClick()
        compose.onNodeWithText("05:00").assertExists()
        pass(60)
        compose.onNodeWithTag("cook_next").performClick()
        compose.onNodeWithText("04:00").assertExists()
        compose.onNodeWithContentDescription("Pause timer").performClick()
        pass(60)
        compose.onNodeWithText("04:00").assertExists()
        compose.onNodeWithTag("cook_timer_plus_1m").performClick()
        compose.onNodeWithText("05:00").assertExists()
        compose.onNodeWithContentDescription("Resume timer").performClick()
        pass(300)
        compose.onNodeWithText("Timer done!").assertExists()
    }

    @Test
    fun aRecipesStepsAreReadWithTheirNumbers() {
        compose.setThemed(dark = false, fontScale = 1f) {
            RecipeBody(recipe, servings = 4, onServings = {}, onOpenOriginal = {})
        }
        compose.onNode(isHeading() and hasText("Test pancakes")).assertExists()
        // The number in its leaf and the step are one stop: "1, Whisk."
        compose.onNode(hasText("1") and hasText("Whisk.")).assertExists()
        compose.onNodeWithTag("recipe_servings").assertExists()
    }

    /** Each ingredient says where it is, and only one that is nowhere can be added from its row (DESIGN 20.12). */
    @Test
    fun anIngredientSaysWhereItIs_andOnlyAMissingOneHasACart() {
        val added = mutableListOf<Int>()
        compose.setThemed(dark = false, fontScale = 1f) {
            IngredientChecklist(
                listOf(null to "1 cup milk", null to "2 eggs", null to "1 tsp salt", null to "1 lemon"),
                remember { mutableStateListOf() },
                places = listOf(
                    IngredientPlace.InPantry,
                    IngredientPlace.OnGroceries,
                    IngredientPlace.Missing,
                    IngredientPlace.Missing,
                ),
                listName = "Groceries",
                addedStores = mapOf(3 to "Costco"),
                onAddSingle = { added += it },
            )
        }
        compose.onNode(hasText("1 cup milk") and hasText("In your pantry")).assertExists()
        compose.onNode(hasText("2 eggs") and hasText("On Groceries")).assertExists()
        compose.onNode(hasText("1 tsp salt") and hasText("Not in your pantry")).assertExists()
        compose.onNode(hasText("1 lemon") and hasText("On Costco")).assertExists()
        compose.onNodeWithContentDescription("Add 1 tsp salt to grocery list").performClick()
        assertEquals(listOf(2), added)
        listOf(0, 1, 3).forEach { compose.onNodeWithTag("recipe_add_single_$it").assertDoesNotExist() }
    }

    /** The bar leaves out what the recipe has nothing for (DESIGN 20.12). */
    @Test
    fun aRecipeWithoutIngredientsOrStepsCanStillBePlanned() {
        var planned = 0
        compose.setThemed(dark = false, fontScale = 1f) {
            RecipeBottomBar(onAddToList = null, onCooked = null, onPlan = { planned++ }, onCook = null)
        }
        compose.onNodeWithContentDescription("Plan this recipe").performClick()
        assertEquals(1, planned)
        listOf("recipe_add_to_list", "recipe_cooked", "recipe_cook").forEach {
            compose.onNodeWithTag(it).assertDoesNotExist()
        }
    }
}
