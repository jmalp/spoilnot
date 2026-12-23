package com.parcha.spoilnot.feature.recipes.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.parcha.spoilnot.core.designsystem.component.PushedScaffold
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.product
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.recipes.domain.CookLine
import com.parcha.spoilnot.feature.recipes.domain.ExtractionMethod
import com.parcha.spoilnot.feature.recipes.domain.Ingredient
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeContent
import com.parcha.spoilnot.feature.recipes.domain.RecipeForm
import com.parcha.spoilnot.feature.recipes.domain.Step
import com.parcha.spoilnot.testing.Screenshots
import com.parcha.spoilnot.testing.setThemed
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Recipe edit, cook mode and I cooked this, light and dark at 1.0× and 2.0× text (after v1, review CODE-07). */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class RecipePagesScreenshotTest(private val dark: Boolean, private val fontScale: Float) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0} font={1}")
        fun params() = Screenshots.params()
    }

    @get:Rule
    val compose = createComposeRule()

    private fun name(name: String) = Screenshots.screenshotName(name, dark, fontScale)

    @Test
    fun recipeEdit() {
        val form = RecipeForm(
            title = "Test pancakes",
            servings = "4",
            totalMinutes = "25",
            ingredients = "2 cups flour\n2 eggs\n1 cup milk",
            steps = "Mix.\nCook.",
            tags = "Breakfast",
        )
        compose.setThemed(dark, fontScale) {
            PushedScaffold(
                title = "Edit recipe",
                onBack = {},
                actions = { RecipeEditSave(saving = false, onSave = {}) },
            ) { padding ->
                RecipeFormFields(
                    form,
                    problems = emptySet(),
                    onChange = {},
                    modifier = Modifier.padding(padding),
                )
            }
        }
        compose.onRoot().captureRoboImage(name("recipe_edit"))
    }

    /** What an import found, before saving (DESIGN 11.4, 19.12): checked by hand, pills, rows and numbered steps. */
    @Test
    fun recipePreview() {
        val content = RecipeContent(
            title = "Fluffy buttermilk pancakes",
            sourceUrl = "https://recipes.example.test/pancakes",
            servings = 4,
            totalMinutes = 25,
            ingredients = listOf(Ingredient("2 cups flour"), Ingredient("2 eggs"), Ingredient("1 cup buttermilk")),
            steps = listOf(Step("Whisk."), Step("Cook until golden.")),
        )
        compose.setThemed(dark, fontScale) {
            PushedScaffold(title = "Recipe preview", onBack = {}) { padding ->
                RecipePreview(
                    content,
                    ExtractionMethod.Heuristic,
                    saving = false,
                    onSave = {},
                    modifier = Modifier.padding(padding),
                )
            }
        }
        compose.onRoot().captureRoboImage(name("recipe_preview"))
    }

    private val longStep = Recipe(
        "r",
        RecipeContent(
            title = "Weeknight chicken curry with rice",
            servings = 4,
            ingredients = listOf(Ingredient("2 cups flour")),
            steps = listOf(
                Step(
                    "Simmer the curry for 20 minutes, stirring now and then, until it thickens. Cover the rice and " +
                        "steam it for 5 minutes off the heat. Serve at once.",
                ),
                Step("Cook."),
            ),
        ),
    )

    /** The timers' clock stands still, so the pictures always show the whole time left. */
    private fun showCookMode() = compose.setThemed(dark, fontScale) {
        CookSteps(longStep, servings = 4, Modifier.size(360.dp, 640.dp), nowMs = { 0L })
    }

    private fun startTimer(seconds: Int) {
        compose.onNodeWithTag("cook_timer_pill_$seconds").performScrollTo().performClick()
    }

    /** A long step on a small phone (DESIGN 20.13): it scrolls, and the toolbar has its own space under it. */
    @Test
    fun cookMode() {
        showCookMode()
        compose.onRoot().captureRoboImage(name("recipe_cook_mode"))
    }

    @Test
    fun cookModeWithATimer() {
        showCookMode()
        startTimer(1200)
        compose.onRoot().captureRoboImage(name("recipe_cook_mode_timer"))
    }

    @Test
    fun cookModeWithTwoTimers() {
        showCookMode()
        startTimer(1200)
        startTimer(300)
        // The last button of the last card can be reached: nothing covers the end of the page.
        compose.onAllNodesWithContentDescription("Reset timer")[1].performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage(name("recipe_cook_mode_two_timers"))
    }

    /** Each amount is named for its ingredient; from 1.5× text it sits under the ingredient (A11Y-07). */
    @Test
    fun cooked() {
        val lines = listOf(
            CookLine(product("flour", "Flour", unit = QuantityUnit.Kilograms), listOf("2 cups flour"), 1.0, 0.25),
            CookLine(product("egg", "Eggs"), listOf("2 eggs"), 6.0, 2.0),
        )
        compose.setThemed(dark, fontScale) { CookedSheet(lines, onUse = {}, onDismiss = {}) }
        compose.waitForIdle()
        captureScreenRoboImage(name("recipe_cooked"))
    }
}
