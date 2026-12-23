package com.parcha.spoilnot.feature.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.parcha.spoilnot.core.designsystem.component.OfflineBanner
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import com.parcha.spoilnot.feature.grocery.domain.StoreVisitors
import com.parcha.spoilnot.feature.grocery.ui.StoreNow
import com.parcha.spoilnot.feature.grocery.ui.StoresNow
import com.parcha.spoilnot.feature.home.domain.HomeDashboard
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.insights.domain.Insights
import com.parcha.spoilnot.feature.insights.domain.MonthStats
import com.parcha.spoilnot.feature.pantry.domain.DiscardReason
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.batch
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.product
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import com.parcha.spoilnot.feature.recipes.domain.UseItUp
import com.parcha.spoilnot.feature.recipes.domain.recipe
import java.time.Instant
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home cards in light and dark at font scale 1.0 and 2.0 (DESIGN 13.1; contrast from beta feedback). */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenshotTest(private val dark: Boolean, private val fontScale: Float) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0} font={1}")
        fun params() =
            listOf(arrayOf<Any>(false, 1f), arrayOf<Any>(true, 1f), arrayOf<Any>(false, 2f), arrayOf<Any>(true, 2f))
    }

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeCards() {
        val pantry = PantryData(
            listOf(
                product("milk"),
                product("yogurt"),
                product("cheese"),
                product("oil", name = "Olive oil", min = 1.0),
            ),
            // Two expired, folded into one line under what can still be used (UX-01), and no activity.
            listOf(
                batch("m1", "milk", inDays = 1),
                batch("m2", "milk", inDays = 2, quantity = 6.0),
                batch("m3", "milk", inDays = 3),
                batch("y1", "yogurt", inDays = -1),
                batch("c1", "cheese", inDays = -3),
            ),
            fromCache = false,
        )
        val summary = HomeDashboard.summary(pantry, emptyList(), emptyList(), TODAY)
        val edited = mutableListOf<String>()
        val navigation = HomeNavigation({}, {}, {}, {}, openPantryItem = { _, batch -> edited += batch })
        val usedUp = mutableListOf<String>()
        val useItUp = UseItUp.suggestions(
            listOf(recipe("r1", "Creamy milk pudding", ingredients = listOf("2 cups milk")), recipe("r2", "Toast")),
            pantry,
            TODAY,
        )
        val meals = listOf(
            PlannedMeal(
                id = "m1", date = TODAY, slot = MealSlot.Breakfast, position = 0, recipeId = null, title = "Porridge",
                servings = null, cooks = listOf("me"), note = null, cookedAt = Instant.parse("2026-10-12T08:00:00Z"),
            ),
            PlannedMeal(
                id = "m2", date = TODAY, slot = MealSlot.Dinner, position = 0, recipeId = "r1", title = "Tacos",
                servings = 4, cooks = listOf("me", "u2"), note = null,
            ),
        )
        val members = listOf(Member("me", "Sam", Role.Owner, null), Member("u2", "Alex", Role.Member, null))
        val october = YearMonth.from(TODAY)
        val insights = Insights.summary(
            listOf(
                MonthStats(october, used = 11, thrown = mapOf(DiscardReason.Expired to 1), thrownByDay = mapOf(3 to 1)),
            ),
            TODAY,
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SpoilNotTheme(darkTheme = dark, colorTheme = ColorTheme.SpoilNot) {
                    Surface(color = SpoilNotSurfaces.current.page) {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            HomeCards(
                                summary, TODAY, "me", navigation, insights, useItUp, meals, members,
                                onUsedUp = { usedUp += it.id },
                            )
                        }
                    }
                }
            }
        }
        // "See all 5" is read with where it leads (DESIGN 20.8).
        compose.onNodeWithContentDescription("See all 5 in Pantry").assertHasClickAction()
        // At most two that can still be used, the most urgent first, then the expired in one row that opens them.
        val rows = compose.onAllNodesWithTag("home_attention_row")
        rows.assertCountEquals(2)
        // Each row is one sentence with the full status wording (review A11Y-07), and a tap edits the item.
        rows[0].assert(hasContentDescription("Milk, 1 piece, Expires tomorrow, Fridge"))
        rows[1].assert(hasContentDescription("Milk, 6 pieces", substring = true))
        compose.onNodeWithTag("home_attention_expired").assertHasClickAction()
            .assert(hasText("2 expired items") and hasText("Review"))
        compose.onNodeWithTag("home_used_up_m1").assert(hasContentDescription("Used up: Milk")).performClick()
        rows[0].performClick()
        compose.runOnIdle {
            assertEquals(listOf("m1"), usedUp)
            assertEquals(listOf("m1"), edited)
        }
        // The whole Used before expiring card opens Your kitchen, and its numbers are read once, in a sentence.
        compose.onNodeWithTag("card_home_insights").assertHasClickAction()
        compose.onAllNodes(hasText("%", substring = true)).assertCountEquals(0)
        compose.onNode(hasContentDescription("11 used", substring = true)).assertExists()
        // The heading's action goes under the heading at large text, never one letter to a line.
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("See all 5", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("lines of See all 5", 1, layouts.single().lineCount)
        val suffix = "${if (dark) "dark" else "light"}_font${fontScale.toInt()}"
        compose.onRoot().captureRoboImage("home_cards_$suffix.png")
    }

    /** Who is at which store (DESIGN 20.16): on its own, several people, and while you shop yourself. */
    @Test
    fun atTheStoreNow() {
        val opened = mutableListOf<String>()
        fun at(id: String, store: String, you: Boolean, left: Int?, vararg others: String) =
            StoreNow(StoreVisitors(id, store, you, others.toList()), left)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SpoilNotTheme(darkTheme = dark, colorTheme = ColorTheme.SpoilNot) {
                    Surface(color = SpoilNotSurfaces.current.page) {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            StoresNow(listOf(at("a", "Costco", false, 1, "Jordan")), { opened += it })
                            StoresNow(
                                listOf(
                                    at("b", "Bakery", false, 0, "Alex", "Jordan"),
                                    at("c", "Costco", false, 2, "Alex", "Jordan", "Robin", "Taylor"),
                                ),
                                { opened += it },
                            )
                            StoresNow(
                                listOf(at("d", "Corner Market", true, 4), at("e", "Costco", false, 2, "Jordan")),
                                { opened += it },
                            )
                            StoresNow(listOf(at("f", "Costco", true, null, "Jordan")), { opened += it })
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("home_store_a").assert(
            hasText("Jordan is at Costco") and hasText("1 left to get. Need anything?"),
        ).performClick()
        compose.onNodeWithTag("home_store_b").assert(
            hasText("Alex and Jordan are at Bakery") and hasText("Everything is in the cart"),
        )
        compose.onNodeWithTag("home_store_c").assert(hasText("Alex, Jordan and 2 more are at Costco"))
        compose.onNodeWithTag("home_store_d").assert(hasText("You're at Corner Market") and hasText("4 left to get"))
            .performScrollTo().performClick()
        // While you shop, another store's row only informs.
        compose.onNodeWithTag("home_store_e").assertHasNoClickAction().assert(hasText("2 left to get"))
        compose.onNodeWithTag("home_store_f").assert(hasText("You and Jordan are at Costco"))
        compose.runOnIdle { assertEquals(listOf("a", "d"), opened) }
        val suffix = "${if (dark) "dark" else "light"}_font${fontScale.toInt()}"
        compose.onNodeWithTag("home_store_a").performScrollTo()
        compose.onRoot().captureRoboImage("home_stores_$suffix.png")
    }

    /** A new household: Needs attention and the grocery list say how to start, with no "all done" check (UX-07). */
    @Test
    fun newHousehold() {
        val summary = HomeDashboard.summary(
            PantryData(emptyList(), emptyList(), false),
            emptyList(),
            emptyList(),
            TODAY,
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SpoilNotTheme(darkTheme = dark, colorTheme = ColorTheme.SpoilNot) {
                    Surface(color = SpoilNotSurfaces.current.page) {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) { HomeCards(summary, TODAY, "me", HomeNavigation({}, {}, {}, {})) }
                    }
                }
            }
        }
        val suffix = "${if (dark) "dark" else "light"}_font${fontScale.toInt()}"
        compose.onRoot().captureRoboImage("home_new_household_$suffix.png")
    }

    /** "Did you cook this?" (DESIGN 5.9), with a name long enough to wrap. */
    @Test
    fun cookedQuestion() {
        val answers = mutableListOf<String>()
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SpoilNotTheme(darkTheme = dark, colorTheme = ColorTheme.SpoilNot) {
                    Surface(color = SpoilNotSurfaces.current.page) {
                        Column(Modifier.padding(16.dp)) {
                            CookedQuestionCard("Lemon and Herb Roast Chicken", {
                                answers += "yes"
                            }, { answers += "no" })
                        }
                    }
                }
            }
        }
        val suffix = "${if (dark) "dark" else "light"}_font${fontScale.toInt()}"
        compose.onRoot().captureRoboImage("home_cooked_question_$suffix.png")
        compose.onNodeWithTag("home_cooked_yes").performClick()
        compose.onNodeWithTag("home_cooked_no").performClick()
        assertEquals(listOf("yes", "no"), answers)
    }

    /** Nothing needs doing: the empty cards are one compact row each (after v1). */
    @Test
    fun calmCards() {
        val pantry = PantryData(listOf(product("rice")), listOf(batch("r1", "rice", inDays = 90)), fromCache = false)
        val summary = HomeDashboard.summary(pantry, emptyList(), emptyList(), TODAY)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SpoilNotTheme(darkTheme = dark, colorTheme = ColorTheme.SpoilNot) {
                    Surface(color = SpoilNotSurfaces.current.page) {
                        Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) { HomeCards(summary, TODAY, "me", HomeNavigation({}, {}, {}, {}), todayMeals = emptyList()) }
                    }
                }
            }
        }
        val suffix = "${if (dark) "dark" else "light"}_font${fontScale.toInt()}"
        compose.onRoot().captureRoboImage("home_calm_$suffix.png")
    }

    /**
     * This phone blocks reminders the member wants (after v1, review UX-02): one line with Turn on in Needs attention,
     * with food to list and calm, under the offline banner rather than as another banner.
     */
    @Test
    fun remindersOff() {
        val pantry = PantryData(
            listOf(product("milk"), product("rice")),
            listOf(batch("m1", "milk", inDays = 1), batch("y1", "milk", inDays = -2)),
            fromCache = true,
        )
        val calm = PantryData(listOf(product("rice")), listOf(batch("r1", "rice", inDays = 90)), fromCache = false)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                SpoilNotTheme(darkTheme = dark, colorTheme = ColorTheme.SpoilNot) {
                    Surface(color = SpoilNotSurfaces.current.page) {
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            OfflineBanner()
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HomeCards(
                                    HomeDashboard.summary(pantry, emptyList(), emptyList(), TODAY),
                                    TODAY,
                                    "me",
                                    HomeNavigation({}, {}, {}, {}),
                                    remindersOff = true,
                                )
                                HomeCards(
                                    HomeDashboard.summary(calm, emptyList(), emptyList(), TODAY),
                                    TODAY,
                                    "me",
                                    HomeNavigation({}, {}, {}, {}),
                                    remindersOff = true,
                                )
                            }
                        }
                    }
                }
            }
        }
        compose.onAllNodesWithTag("home_reminders_turn_on").assertCountEquals(2)
        val suffix = "${if (dark) "dark" else "light"}_font${fontScale.toInt()}"
        compose.onRoot().captureRoboImage("home_reminders_off_$suffix.png")
    }
}
