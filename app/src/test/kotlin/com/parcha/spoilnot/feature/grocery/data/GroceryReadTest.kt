package com.parcha.spoilnot.feature.grocery.data

import com.parcha.spoilnot.core.firebase.fakeSnapshot
import com.parcha.spoilnot.feature.grocery.data.FirestoreGroceryRepository.Companion.toItem
import com.parcha.spoilnot.feature.grocery.data.FirestoreGroceryRepository.Companion.toList
import org.junit.Assert.assertEquals
import org.junit.Test

class GroceryReadTest {
    @Test
    fun `item names are cut to 80 characters and list names to 60`() {
        assertEquals("E".repeat(80), fakeSnapshot("i1", mapOf("name" to "E".repeat(10_000))).toItem().name)
        assertEquals("L".repeat(60), fakeSnapshot("g1", mapOf("name" to "L".repeat(10_000))).toList().name)
        assertEquals("Eggs", fakeSnapshot("i2", mapOf("name" to "Eggs")).toItem().name)
    }

    @Test
    fun `a store's name is cut to 60 characters, and one without a name reads as empty`() {
        fun nameOf(vararg name: Pair<String, Any?>) = fakeSnapshot(
            "g1",
            mapOf("name" to "Groceries", "storeLocation" to mapOf("lat" to 40.0, "lng" to -74.0, *name)),
        ).toList().storeLocation?.name
        assertEquals("Corner Market", nameOf("name" to "Corner Market"))
        assertEquals("S".repeat(60), nameOf("name" to "S".repeat(10_000)))
        assertEquals("", nameOf())
        assertEquals("", nameOf("name" to 7))
    }
}
