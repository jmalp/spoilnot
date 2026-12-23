package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every phrase in spoken-items.txt, which the web's spokenItems.test.ts runs too. */
class SpokenItemsTest {
    private fun show(item: SpokenItem) = (if (item.unsure) "?" else "") + listOfNotNull(
        item.quantity?.let { if (it % 1 == 0.0) it.toLong().toString() else it.toString() },
        item.unit?.let(UNITS::getValue),
        item.name.lowercase(),
    ).joinToString(" ")

    @Test
    fun everyPhraseGivesItsItems() {
        val lines = checkNotNull(javaClass.getResource("/spoken-items.txt")).readText().lines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
        assertTrue(lines.size > 300)
        val expected = lines.joinToString("\n") { it.trim() }
        val heard = lines.joinToString("\n") { line ->
            val said = line.substringBefore("=>").trim()
            "$said => ${SpokenItems.parse(said).joinToString(" | ", transform = ::show)}".trim()
        }
        assertEquals(expected, heard)
    }

    @Test
    fun theHouseholdsOwnNamesAreNotCut() {
        assertEquals(
            listOf("rice milk", "eggs"),
            SpokenItems.parse("rice milk eggs", listOf("Rice milk")).map {
                it.name
            },
        )
    }

    private companion object {
        val UNITS = mapOf(
            QuantityUnit.Pounds to "lb",
            QuantityUnit.Ounces to "oz",
            QuantityUnit.Kilograms to "kg",
            QuantityUnit.Grams to "g",
            QuantityUnit.Milliliters to "ml",
            QuantityUnit.Liters to "l",
        )
    }
}
