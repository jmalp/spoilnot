package com.parcha.spoilnot.feature.plan.domain

import java.time.LocalDateTime
import java.time.LocalTime

/** When Home asks "Did you cook this?" about a planned dinner (DESIGN 5.9). */
object CookedPrompt {
    /** Dinner is over: ask about today's. */
    val FROM: LocalTime = LocalTime.of(20, 0)

    /** Until then the next morning, ask about yesterday's. */
    val UNTIL: LocalTime = LocalTime.NOON

    /** The dinner to ask about: from a saved recipe ([recipeIds]), not marked cooked, and not answered with No. */
    fun meal(
        meals: List<PlannedMeal>,
        recipeIds: Set<String>,
        answeredNo: Set<String>,
        now: LocalDateTime,
    ): PlannedMeal? {
        val date = when {
            now.toLocalTime() >= FROM -> now.toLocalDate()
            now.toLocalTime() < UNTIL -> now.toLocalDate().minusDays(1)
            else -> return null
        }
        return meals
            .filter {
                it.date == date && it.slot == MealSlot.Dinner && it.cookedAt == null &&
                    it.recipeId in recipeIds && it.id !in answeredNo
            }
            .minByOrNull { it.position }
    }
}
