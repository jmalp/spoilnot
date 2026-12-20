package com.parcha.spoilnot.feature.plan.domain

import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeBox
import com.parcha.spoilnot.feature.recipes.domain.UseItUp
import java.time.LocalDate

/** One auto-suggested dinner placement for "Auto-fill Rescue Week". */
data class RescueAssignment(val date: LocalDate, val slot: MealSlot, val recipe: Recipe)

/**
 * Picks saved recipes to fill empty dinner slots from [today] through the end of the displayed week, prioritizing
 * recipes that rescue expiring pantry stock first, then highest in-stock match percentage.
 */
object RescueWeekPlanner {
    fun plan(
        days: List<PlanDay>,
        recipes: List<Recipe>,
        pantry: PantryData,
        today: LocalDate,
        maxAssignments: Int = 7,
    ): List<RescueAssignment> {
        if (recipes.isEmpty()) return emptyList()
        val openDates = days
            .filter { !it.date.isBefore(today) && it.meals.none { m -> m.slot == MealSlot.Dinner } }
            .map { it.date }
            .take(maxAssignments)
        if (openDates.isEmpty()) return emptyList()

        val alreadyPlanned = days.flatMap { it.meals }.mapNotNull { it.recipeId }.toMutableSet()
        val expiringRanked = UseItUp.suggestions(recipes, pantry, today, alreadyPlanned).map { it.recipe }
        val expiringIds = expiringRanked.map { it.id }.toSet()

        val remaining = recipes.filter { it.id !in alreadyPlanned && it.id !in expiringIds }
        val stockMatches = RecipeBox.stockMatches(remaining, pantry, today)
        val stockRanked = remaining
            .mapNotNull { r -> stockMatches[r.id]?.takeIf { it.total > 0 && it.matched > 0 }?.let { r to it } }
            .sortedWith(
                compareByDescending<Pair<Recipe, com.parcha.spoilnot.feature.recipes.domain.RecipeStockMatch>> {
                    it.second.percent
                }
                    .thenBy { it.second.missing }
                    .thenByDescending { it.first.favorite }
                    .thenBy { it.first.title.lowercase() },
            )
            .map { it.first }

        val candidates = (expiringRanked + stockRanked).distinctBy { it.id }
        return openDates.zip(candidates) { date, recipe -> RescueAssignment(date, MealSlot.Dinner, recipe) }
    }
}
