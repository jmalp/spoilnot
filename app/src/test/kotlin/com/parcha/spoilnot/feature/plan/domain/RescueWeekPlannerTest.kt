package com.parcha.spoilnot.feature.plan.domain

import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.DateType
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.Product
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.recipes.domain.Ingredient
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeContent
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RescueWeekPlannerTest {
    private val today = LocalDate.of(2026, 12, 20)

    @Test
    fun `fills open dinners from today onward prioritizing expiring ingredients`() {
        val spinach = Product(
            id = "p_spinach",
            name = "Baby Spinach",
            nameKey = NameKey.of("Baby Spinach"),
            category = Category.Produce,
            defaultLocation = Location.Fridge,
            unit = QuantityUnit.Pieces,
            minQuantity = null,
            autoAddToGrocery = false,
            buyQuantity = null,
            restockArmed = true,
            typicalShelfLifeDays = 5,
            recentShelfLifeDays = emptyList(),
            createdAt = null,
        )
        val pantry = PantryData(
            products = listOf(spinach),
            batches = listOf(
                StockBatch(
                    id = "b1",
                    productId = spinach.id,
                    productName = spinach.name,
                    unit = QuantityUnit.Pieces,
                    category = Category.Produce,
                    quantity = 1.0,
                    expiryDate = today.plusDays(1),
                    dateType = DateType.UseBy,
                    location = Location.Fridge,
                    note = null,
                    createdAt = null,
                ),
            ),
            fromCache = false,
        )
        val curry = Recipe(
            id = "r_curry",
            content = RecipeContent(
                title = "Spinach Curry",
                ingredients = listOf(Ingredient(raw = "1 bag baby spinach", name = "baby spinach")),
            ),
        )
        val days = listOf(
            PlanDay(today.minusDays(1), isToday = false, isPast = true, slots = emptyMap()),
            PlanDay(today, isToday = true, isPast = false, slots = emptyMap()),
            PlanDay(today.plusDays(1), isToday = false, isPast = false, slots = emptyMap()),
        )
        val plan = RescueWeekPlanner.plan(days, listOf(curry), pantry, today)
        assertEquals(1, plan.size)
        assertEquals(today, plan.first().date)
        assertEquals(MealSlot.Dinner, plan.first().slot)
        assertEquals("r_curry", plan.first().recipe.id)
    }
}
