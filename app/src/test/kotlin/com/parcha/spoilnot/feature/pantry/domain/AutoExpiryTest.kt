package com.parcha.spoilnot.feature.pantry.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class AutoExpiryTest {
    private val today = LocalDate.of(2026, 12, 20)

    private fun batch(location: Location, expiry: LocalDate?) = StockBatch(
        id = "b1",
        productId = "p1",
        productName = "Chicken Thighs",
        unit = QuantityUnit.Pounds,
        category = Category.MeatFish,
        quantity = 2.0,
        expiryDate = expiry,
        dateType = DateType.UseBy,
        location = location,
        note = null,
        createdAt = null,
    )

    @Test
    fun `moving to freezer extends short expiry to +90 days`() {
        val result = AutoExpiry.forMove(batch(Location.Fridge, today.plusDays(2)), Location.Freezer, today)
        assertEquals(today.plusDays(90), result.expiryDate)
        assertEquals(AutoExpiry.Adjustment.ExtendedFreeze, result.adjustment)
    }

    @Test
    fun `moving to freezer keeps expiry already longer than +90 days`() {
        val far = today.plusDays(180)
        val result = AutoExpiry.forMove(batch(Location.Fridge, far), Location.Freezer, today)
        assertEquals(far, result.expiryDate)
        assertEquals(AutoExpiry.Adjustment.Unchanged, result.adjustment)
    }

    @Test
    fun `thawing from freezer to fridge tightens expiry to +3 days`() {
        val result = AutoExpiry.forMove(batch(Location.Freezer, today.plusDays(60)), Location.Fridge, today)
        assertEquals(today.plusDays(3), result.expiryDate)
        assertEquals(AutoExpiry.Adjustment.TightenedThaw, result.adjustment)
    }

    @Test
    fun `disabled flag leaves expiry untouched`() {
        val orig = today.plusDays(60)
        val result = AutoExpiry.forMove(batch(Location.Freezer, orig), Location.Fridge, today, enabled = false)
        assertEquals(orig, result.expiryDate)
        assertEquals(AutoExpiry.Adjustment.Unchanged, result.adjustment)
    }
}
