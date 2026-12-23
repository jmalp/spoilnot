package com.parcha.spoilnot.feature.grocery.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The "Add several items" sheet's lines (DESIGN 5.3). */
class AddManyTest {
    private fun texts(lines: List<ManyLine>) = lines.map { it.text }

    @Test
    fun commasAndLinesAreSeveralItems() {
        assertTrue(AddMany.isMany("milk, eggs"))
        assertTrue(AddMany.isMany("milk\neggs"))
        assertFalse(AddMany.isMany("1,5 kg rice"))
        assertFalse(AddMany.isMany("mac and cheese"))
    }

    @Test
    fun typedItemsKeepTheirWordsAndSplitAtAnd() {
        assertEquals(
            listOf("Milk chocolate", "2 lb Chicken", "eggs", "bread"),
            texts(AddMany.typed("Milk chocolate, 2 lb Chicken, eggs and bread", emptyList())),
        )
        assertEquals(
            listOf("Rice and peas", "milk"),
            texts(AddMany.typed("Rice and peas, milk", listOf("rice and peas"))),
        )
        assertEquals(listOf("milk", "eggs"), texts(AddMany.typed("milk and eggs", emptyList())))
    }

    @Test
    fun spokenItemsBecomeLinesTheQuickAddReads() {
        val lines = AddMany.spoken("half a pound of ham and maybe 2% milk", emptyList())
        assertEquals(listOf(ManyLine("0.5 lb ham"), ManyLine("2% milk", unsure = true)), lines)
        assertEquals(listOf("ham", "2% milk"), lines.map { it.key })
    }

    @Test
    fun sayingMoreAddsNewItemsAndNewAmounts() {
        val lines = AddMany.spoken("milk and eggs", emptyList())
        val more = AddMany.spoken("two milks bread and eggs", emptyList())
        assertEquals(listOf("milk", "eggs", "2 milks", "bread"), texts(AddMany.merge(lines, more)))
        assertEquals(
            listOf("3 milk", "eggs"),
            texts(AddMany.merge(lines, AddMany.spoken("three milk", emptyList()))),
        )
    }
}
