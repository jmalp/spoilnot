package com.parcha.spoilnot.feature.plan.domain

import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.Product
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.recipes.domain.PantryMatch
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import java.time.LocalDate

/** A reminder on Home to thaw a freezer-only item needed for tomorrow's planned meal. */
data class ThawHint(val product: Product, val batch: StockBatch, val mealTitle: String, val recipeId: String?)

/**
 * Finds ingredients for tomorrow's uncooked planned meals whose only usable stock is in the Freezer, so Home can
 * remind the household to move them to the Fridge tonight.
 */
object ThawHints {
    const val MAX = 4

    fun forTomorrow(
        meals: List<PlannedMeal>,
        recipes: List<Recipe>,
        pantry: PantryData,
        today: LocalDate,
    ): List<ThawHint> {
        val tomorrow = today.plusDays(1)
        val tomorrowMeals = meals
            .filter { it.date == tomorrow && it.cookedAt == null && it.recipeId != null }
            .sortedWith(compareBy<PlannedMeal> { it.slot.ordinal }.thenBy { it.position })
        if (tomorrowMeals.isEmpty()) return emptyList()

        val usable = pantry.batches.filter {
            it.quantity > 0 && (it.expiryDate == null || !it.expiryDate.isBefore(today))
        }
        val byProduct = usable.groupBy { it.productId }
        // Only flag items that exist in the Freezer and NOT already thawed in another location.
        val freezerOnlyBatches: Map<String, StockBatch> = byProduct.mapNotNull { (pid, batches) ->
            val hasNonFreezer = batches.any { it.location != Location.Freezer }
            if (hasNonFreezer) {
                null
            } else {
                val earliest = batches
                    .filter { it.location == Location.Freezer }
                    .minWithOrNull(compareBy(nullsLast()) { it.expiryDate })
                earliest?.let { pid to it }
            }
        }.toMap()
        if (freezerOnlyBatches.isEmpty()) return emptyList()

        val freezerPantry = PantryData(
            products = pantry.products.filter { it.id in freezerOnlyBatches },
            batches = freezerOnlyBatches.values.toList(),
            fromCache = pantry.fromCache,
        )
        val byId = recipes.associateBy { it.id }
        val seenProducts = HashSet<String>()
        val hints = mutableListOf<ThawHint>()

        for (meal in tomorrowMeals) {
            val recipe = byId[meal.recipeId] ?: continue
            for (ingredient in recipe.content.ingredients) {
                val product = PantryMatch.productFor(ingredient.raw, freezerPantry, today) ?: continue
                if (!seenProducts.add(product.id)) continue
                val batch = freezerOnlyBatches[product.id] ?: continue
                hints += ThawHint(product, batch, meal.title, recipe.id)
                if (hints.size >= MAX) return hints
            }
        }
        return hints
    }
}
