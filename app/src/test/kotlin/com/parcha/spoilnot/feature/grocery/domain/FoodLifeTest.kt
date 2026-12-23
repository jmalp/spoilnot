package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Typical days and places for food (DESIGN 5.2). Mirrored in foodLife.test.ts. */
class FoodLifeTest {
    private fun estimate(name: String, category: Category) =
        FoodLife.location(name, category).let { it to FoodLife.estimate(name, category, it) }

    @Test
    fun `common foods have their own days and place, not their category's`() {
        assertEquals(Location.Fridge to 5, estimate("Baby spinach", Category.Produce))
        assertEquals(Location.Pantry to 30, estimate("Potatoes", Category.Produce))
        assertEquals(Location.Pantry to 21, estimate("Sweet potatoes", Category.Produce))
        assertEquals(Location.Fridge to 2, estimate("Chicken thighs", Category.MeatFish))
        assertEquals(Location.Fridge to 28, estimate("Large eggs", Category.Dairy))
    }

    @Test
    fun `other food uses its category's days, and a food counts only in its own category`() {
        assertEquals(Location.Fridge to 7, estimate("Romanesco", Category.Produce))
        assertEquals(Location.Freezer to 90, estimate("Frozen spinach", Category.Frozen))
        assertEquals(Location.Pantry to 60, estimate("Potato chips", Category.Snacks))
        assertNull(estimate("Chicken broth", Category.PantryStaples).second)
    }

    @Test
    fun `food that keeps for months and unknown things get no estimate`() {
        assertNull(estimate("Rice", Category.PantryStaples).second)
        assertNull(estimate("Batteries", Category.Other).second)
        assertEquals("the form still suggests it", 180, FoodLife.days("Rice", Category.PantryStaples, Location.Pantry))
    }

    @Test
    fun `moved elsewhere, a food uses its category's days`() {
        assertEquals(7, FoodLife.days("Potatoes", Category.Produce, Location.Fridge))
        assertEquals(90, FoodLife.days("Chicken", Category.MeatFish, Location.Freezer))
    }
}
