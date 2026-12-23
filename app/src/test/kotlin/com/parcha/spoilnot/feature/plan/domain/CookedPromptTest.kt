package com.parcha.spoilnot.feature.plan.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CookedPromptTest {
    private val day = LocalDate.of(2026, 10, 29)

    private fun meal(id: String, date: LocalDate = day, slot: MealSlot = MealSlot.Dinner, recipe: String? = "r") =
        PlannedMeal(id, date, slot, 0, recipe, id, null, emptyList(), null)

    private fun ask(meals: List<PlannedMeal>, now: LocalDateTime, no: Set<String> = emptySet()) =
        CookedPrompt.meal(meals, setOf("r"), no, now)?.id

    @Test
    fun `asks after dinner, through the night and the next morning`() {
        val meals = listOf(meal("tacos"))
        assertNull(ask(meals, day.atTime(19, 59)))
        assertEquals("tacos", ask(meals, day.atTime(20, 0)))
        assertEquals("tacos", ask(meals, day.plusDays(1).atTime(0, 30)))
        assertEquals("tacos", ask(meals, day.plusDays(1).atTime(11, 59)))
        assertNull(ask(meals, day.plusDays(1).atTime(12, 0)))
        assertNull(ask(meals, day.plusDays(2).atTime(8, 0)))
    }

    @Test
    fun `only a dinner from a saved recipe that nobody answered for`() {
        val evening = day.atTime(21, 0)
        assertNull(ask(listOf(meal("lunch", slot = MealSlot.Lunch)), evening))
        assertNull(ask(listOf(meal("leftovers", recipe = null)), evening))
        assertNull(ask(listOf(meal("deleted", recipe = "gone")), evening))
        assertNull(ask(listOf(meal("done").copy(cookedAt = Instant.EPOCH)), evening))
        assertNull(ask(listOf(meal("tacos")), evening, no = setOf("tacos")))
    }
}
