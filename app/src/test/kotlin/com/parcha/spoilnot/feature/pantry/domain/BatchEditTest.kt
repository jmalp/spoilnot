package com.parcha.spoilnot.feature.pantry.domain

import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.batch
import org.junit.Assert.assertEquals
import org.junit.Test

class BatchEditTest {
    @Test
    fun `an estimated date stops being one when it changes, and only then`() {
        val before = BatchEdit.of(batch("b1", "milk", inDays = 5).copy(estimated = true))
        assertEquals(true, before.dated(TODAY.plusDays(5)).estimated)
        assertEquals(false, before.dated(TODAY.plusDays(8)).estimated)
        assertEquals(false, before.dated(null).estimated)
    }
}
