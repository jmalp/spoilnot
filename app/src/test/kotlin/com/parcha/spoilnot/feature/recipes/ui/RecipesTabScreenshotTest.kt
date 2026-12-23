package com.parcha.spoilnot.feature.recipes.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.parcha.spoilnot.core.navigation.TopLevelDestination
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeContent
import com.parcha.spoilnot.feature.recipes.domain.RecipeStockMatch
import com.parcha.spoilnot.testing.Screenshots
import com.parcha.spoilnot.testing.setTabShell
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Recipes tab in the 2026-11 look (DESIGN 19.7, 19.10, 19.12): how many recipes above the title, the round search
 * field, Favorites and the tags as chips, and the cards with their letters in leaves. Light and dark, text at 1.0 and
 * 2.0.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class RecipesTabScreenshotTest(private val dark: Boolean, private val fontScale: Float) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0} font={1}")
        fun params() = Screenshots.params()
    }

    @get:Rule
    val compose = createComposeRule()

    private val recipes = listOf(
        Recipe(
            "curry",
            RecipeContent(title = "Weeknight chicken curry with rice", totalMinutes = 75),
            favorite = true,
        ),
        Recipe("pancakes", RecipeContent(title = "Pancakes", totalMinutes = 20, tags = listOf("Breakfast"))),
        Recipe("tacos", RecipeContent(title = "Tacos")),
        Recipe("pudding", RecipeContent(title = "Creamy milk pudding")),
    )

    private fun show(addMenuOpen: Boolean = false) = compose.setTabShell(dark, fontScale, TopLevelDestination.Recipes) {
        RecipesTab(
            state = RecipesViewModel.UiState(
                loading = false,
                recipes = recipes,
                tags = listOf("Breakfast"),
                stockMatches = mapOf("pudding" to RecipeStockMatch(1, 3, listOf("Milk"))),
            ),
            snackbar = remember { SnackbarHostState() },
            navigation = RecipesNavigation({}, {}, {}, {}, {}),
            handlers = RecipesHandlers({}, {}, {}, {}, {}, {}),
            addMenuOpen = addMenuOpen,
        )
    }

    @Test
    fun theBoxAsCards() {
        show()
        // How many there are, with the order at the end of the line, and no All chip (DESIGN 20.12).
        compose.onNodeWithText("4 recipes").assertExists()
        compose.onNodeWithContentDescription("Sort").assertHasClickAction()
        compose.onNodeWithText("All").assertDoesNotExist()
        compose.onNodeWithTag("recipe_search").assertExists()
        compose.onRoot().captureRoboImage(Screenshots.screenshotName("recipes_tab", dark, fontScale))
    }

    @Test
    fun theWaysToAddOne() {
        show(addMenuOpen = true)
        listOf("add_recipe_paste", "add_recipe_browse", "add_recipe_manual").forEach {
            compose.onNodeWithTag(it).assertIsDisplayed().assertHasClickAction()
        }
        compose.onRoot().captureRoboImage(Screenshots.screenshotName("recipes_tab_add_menu", dark, fontScale))
    }
}
