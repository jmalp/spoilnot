package com.parcha.spoilnot.feature.plan.domain

import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures
import com.parcha.spoilnot.feature.pantry.domain.Product
import com.parcha.spoilnot.feature.recipes.domain.Ingredient
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeContent
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThawHintsTest {
    private val today = LocalDate.of(2026, 12, 18)
    private val tomorrow = today.plusDays(1)

    private fun product(id: String, name: String) = PantryFixtures.product(id, name)

    private fun batch(id: String, product: Product, location: Location, expiry: LocalDate? = today.plusDays(30)) =
        PantryFixtures.batch(id, product.id, quantity = 500.0, location = location)
            .copy(productName = product.name, expiryDate = expiry)

    private fun recipe(id: String, title: String, vararg ingredients: String) = Recipe(
        id = id,
        content = RecipeContent(
            title = title,
            ingredients = ingredients.map { Ingredient(raw = it) },
        ),
    )

    private fun meal(id: String, date: LocalDate, recipe: Recipe, cooked: Boolean = false) = PlannedMeal(
        id = id,
        date = date,
        slot = MealSlot.Dinner,
        position = 0,
        recipeId = recipe.id,
        title = recipe.title,
        servings = 4,
        cooks = emptyList(),
        note = null,
        cookedAt = if (cooked) Instant.EPOCH else null,
    )

    @Test
    fun flagsFreezerOnlyStockForTomorrowsMeal() {
        val chicken = product("p1", "Chicken breast")
        val batch = batch("b1", chicken, Location.Freezer)
        val curry = recipe("r1", "Chicken Curry", "500 g chicken breast", "1 onion")
        val pantry = PantryData(listOf(chicken), listOf(batch), fromCache = false)

        val hints = ThawHints.forTomorrow(listOf(meal("m1", tomorrow, curry)), listOf(curry), pantry, today)
        assertEquals(1, hints.size)
        assertEquals("Chicken breast", hints[0].product.name)
        assertEquals("Chicken Curry", hints[0].mealTitle)
        assertEquals("b1", hints[0].batch.id)
    }

    @Test
    fun skipsWhenAlreadyThawedInFridge() {
        val chicken = product("p1", "Chicken breast")
        val frozen = batch("b1", chicken, Location.Freezer)
        val fridge = batch("b2", chicken, Location.Fridge)
        val curry = recipe("r1", "Chicken Curry", "500 g chicken breast")
        val pantry = PantryData(listOf(chicken), listOf(frozen, fridge), fromCache = false)

        val hints = ThawHints.forTomorrow(listOf(meal("m1", tomorrow, curry)), listOf(curry), pantry, today)
        assertTrue(hints.isEmpty())
    }

    @Test
    fun ignoresTodayAndCookedMeals() {
        val chicken = product("p1", "Chicken breast")
        val frozen = batch("b1", chicken, Location.Freezer)
        val curry = recipe("r1", "Chicken Curry", "500 g chicken breast")
        val pantry = PantryData(listOf(chicken), listOf(frozen), fromCache = false)

        val hints = ThawHints.forTomorrow(
            listOf(meal("m1", today, curry), meal("m2", tomorrow, curry, cooked = true)),
            listOf(curry),
            pantry,
            today,
        )
        assertTrue(hints.isEmpty())
    }
}
