package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.batch
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.product
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BuyHintsTest {
    private val milk = product("milk").copy(aliases = listOf("whole milk"))

    private fun hint(name: String, data: PantryData) = BuyHints.of(name, data, TODAY)

    @Test
    fun `says what is at home, by name or by a recipe's name`() {
        val data = PantryData(
            listOf(milk),
            listOf(
                batch("a", "milk", 2.0),
                batch("b", "milk", 1.0, inDays = null),
                batch("c", "milk", 4.0, inDays = -1),
            ),
            fromCache = false,
        )
        assertEquals(BuyHint(3.0, QuantityUnit.Pieces, null), hint("MILK ", data))
        assertEquals(BuyHint(3.0, QuantityUnit.Pieces, null), hint("Whole milk", data))
        assertNull(hint("Eggs", data))
    }

    @Test
    fun `nothing to say about food that ran out`() {
        assertNull(hint("Milk", PantryData(listOf(milk), listOf(batch("a", "milk", 0.0)), fromCache = false)))
    }

    @Test
    fun `three days in the last sixty is often`() {
        fun thrown(vararg daysAgo: Long) = PantryData(
            listOf(milk.copy(thrownOn = daysAgo.map { TODAY.minusDays(it) })),
            emptyList(),
            fromCache = false,
        )
        assertEquals(BuyHint(null, QuantityUnit.Pieces, 3), hint("Milk", thrown(0, 10, 59)))
        assertNull(hint("Milk", thrown(0, 10, 60)))
        assertNull(hint("Milk", thrown(5, 5, 5)))
    }
}
