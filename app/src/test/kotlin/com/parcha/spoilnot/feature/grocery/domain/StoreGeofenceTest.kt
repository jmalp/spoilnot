package com.parcha.spoilnot.feature.grocery.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreGeofenceTest {
    private val costco = GroceryList(
        id = "costco",
        name = "Costco",
        isDefault = false,
        storeLocation = StoreLocation(
            address = "1240 Market Way",
            lat = 37.7749,
            lng = -122.4194,
            radiusMeters = 120,
            autoInStore = true,
            exitUnpack = true,
        ),
    )
    private val traderJoes = GroceryList(
        id = "tj",
        name = "Trader Joe's",
        isDefault = false,
        storeLocation = StoreLocation(
            address = "480 Oak Ave",
            lat = 37.7812,
            lng = -122.4110,
            radiusMeters = 100,
            autoInStore = true,
            exitUnpack = true,
        ),
    )

    @Test
    fun `distanceMeters computes near-zero for identical coordinates and accurate offset`() {
        assertTrue(StoreGeofence.distanceMeters(37.7749, -122.4194, 37.7749, -122.4194) < 0.01)
        val dist = StoreGeofence.distanceMeters(37.7749, -122.4194, 37.7758, -122.4194)
        assertTrue("Expected ~100m, got $dist", dist in 90.0..110.0)
    }

    @Test
    fun `matchingStore returns store inside radius only when autoInStore is on and items remain`() {
        val counts = mapOf("costco" to 3, "tj" to 0)
        assertEquals(costco, StoreGeofence.matchingStore(37.7750, -122.4194, listOf(costco, traderJoes), counts))
        // Empty list is skipped
        assertNull(StoreGeofence.matchingStore(37.7812, -122.4110, listOf(costco, traderJoes), counts))
        // Outside radius
        assertNull(StoreGeofence.matchingStore(37.7500, -122.4000, listOf(costco, traderJoes), counts))
        // Disabled store
        val disabled = costco.copy(storeLocation = costco.storeLocation!!.copy(autoInStore = false))
        assertNull(StoreGeofence.matchingStore(37.7749, -122.4194, listOf(disabled), counts))
    }

    @Test
    fun `shared grocery text parser splits bullets and commas while ignoring urls`() {
        assertEquals(emptyList<String>(), SharedGroceryText.parse("https://example.com/recipe"))
        assertEquals(
            listOf("2 lb chicken", "oat milk", "cilantro"),
            SharedGroceryText.parse("- 2 lb chicken\n• oat milk, cilantro"),
        )
        assertEquals(listOf("1,5 kg flour", "eggs"), SharedGroceryText.parse("1,5 kg flour, eggs"))
    }
}
