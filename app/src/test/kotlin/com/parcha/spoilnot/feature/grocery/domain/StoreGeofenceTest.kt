package com.parcha.spoilnot.feature.grocery.domain

import org.junit.Assert.assertEquals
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

    /** Which stores the phone watches in the background; being in one is StoreModeRules'. */
    @Test
    fun `armedLists are the ones that start by themselves and have something to buy`() {
        val lists = listOf(costco, traderJoes)
        assertEquals(listOf(costco), StoreGeofence.armedLists(lists, mapOf("costco" to 3, "tj" to 0)))
        assertEquals(lists, StoreGeofence.armedLists(lists))
        val disabled = costco.copy(storeLocation = costco.storeLocation!!.copy(autoInStore = false))
        assertEquals(emptyList<GroceryList>(), StoreGeofence.armedLists(listOf(disabled)))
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
