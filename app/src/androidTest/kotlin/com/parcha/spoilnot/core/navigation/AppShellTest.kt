package com.parcha.spoilnot.core.navigation

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.parcha.spoilnot.EmulatorSupport
import com.parcha.spoilnot.HiltTestActivity
import com.parcha.spoilnot.R
import com.parcha.spoilnot.closeKeyboard
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import com.parcha.spoilnot.feature.auth.domain.AuthUser
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.household.domain.Session
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class AppShellTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<HiltTestActivity>()

    private val session = Session.InHousehold(AuthUser("u1", "u1@example.com", "Sam"), "Sam", "h1", Role.Member)

    @Before
    fun noTour() = EmulatorSupport.skipAppTour()

    private fun str(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    // A tab label also appears as the screen title, so match the selectable bar item.
    private fun tabMatcher(id: Int) = hasText(str(id)) and isSelectable()

    private fun tab(id: Int) = compose.onNode(tabMatcher(id))

    /**
     * The shell in a wide window, a tablet in landscape, with the navigation rail beside every screen. A phone shows its
     * tab bar only at a tab's root (`AppShell`, since 2026-12-21), so only the rail can leave a tab while a screen is
     * open on it.
     */
    private fun setWideContent() = compose.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(1280.dp, 800.dp))) {
            SpoilNotTheme { AppShell(session) }
        }
    }

    @Test
    fun showsFiveTabsAndStartsOnHome() {
        compose.setContent { SpoilNotTheme { AppShell(session) } }

        listOf(
            R.string.tab_home,
            R.string.tab_pantry,
            R.string.tab_plan,
            R.string.tab_recipes,
            R.string.tab_shop,
        ).forEach {
            tab(it).assertIsDisplayed()
        }
        tab(R.string.tab_home).assertIsSelected()
        compose.onNodeWithTag("screen_home").assertIsDisplayed()
    }

    @Test
    fun switchingTabsShowsEachScreen() {
        compose.setContent { SpoilNotTheme { AppShell(session) } }

        mapOf(
            R.string.tab_pantry to "screen_pantry",
            R.string.tab_plan to "screen_plan",
            R.string.tab_recipes to "screen_recipes",
            R.string.tab_shop to "screen_groceries",
            R.string.tab_home to "screen_home",
        ).forEach { (label, screen) ->
            tab(label).performClick()
            compose.onNodeWithTag(screen).assertIsDisplayed()
            // Every tab says its name at the top, as a heading (DESIGN 20.6).
            compose.onNode(hasText(str(label)) and isHeading()).assertIsDisplayed()
        }
    }

    /** Home's floating button: each choice lands where it can be added (DESIGN 20.8). */
    @Test
    fun homesAddMenuGoesWhereItSays() {
        compose.setContent { SpoilNotTheme { AppShell(session) } }
        fun choose(tag: String, screen: String) {
            tab(R.string.tab_home).performClick()
            compose.onNodeWithTag("fab_home_add").performClick()
            compose.onNodeWithTag(tag).performClick()
            compose.onNodeWithTag(screen).assertIsDisplayed()
        }

        choose("home_add_grocery_item", "screen_groceries")
        compose.onNodeWithTag("grocery_quick_add").assertIsFocused()
        // The keyboard covers the tab bar, and Home's menu would still be moving with it.
        compose.closeKeyboard(tabMatcher(R.string.tab_home))
        choose("home_add_recipe", "screen_recipes")
        choose("home_add_meal", "screen_plan")
        choose("home_add_pantry_item", "screen_pantry")
        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("sheet_add_item").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun eachTabKeepsItsBackStack() {
        setWideContent()

        // A screen pushed on Recipes (New recipe) is still there after visiting another tab.
        tab(R.string.tab_recipes).performClick()
        compose.onNodeWithTag("fab_add_recipe").performClick()
        compose.onNodeWithTag("add_recipe_manual").performClick()
        compose.onNodeWithTag("screen_recipe_edit").assertIsDisplayed()

        tab(R.string.tab_shop).performClick()
        compose.onNodeWithTag("screen_groceries").assertIsDisplayed()

        tab(R.string.tab_recipes).performClick()
        compose.onNodeWithTag("screen_recipe_edit").assertIsDisplayed()

        compose.onNodeWithContentDescription(str(R.string.back)).performClick()
        compose.onNodeWithTag("screen_recipes").assertIsDisplayed()
    }

    @Test
    fun settingsClosesWhenItsTabIsLeft() {
        setWideContent()

        tab(R.string.tab_pantry).performClick()
        compose.onNodeWithContentDescription(str(R.string.open_settings)).performClick()
        compose.onNodeWithTag("screen_settings").assertIsDisplayed()

        tab(R.string.tab_shop).performClick()
        tab(R.string.tab_pantry).performClick()
        compose.onNodeWithTag("screen_pantry").assertIsDisplayed()
        compose.onNodeWithTag("screen_settings").assertDoesNotExist()
    }
}
