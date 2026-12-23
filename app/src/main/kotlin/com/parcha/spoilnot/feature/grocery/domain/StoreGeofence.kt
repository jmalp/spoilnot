package com.parcha.spoilnot.feature.grocery.domain

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure distance & geofence matching for store-linked grocery lists ($0 on-device, no paid Places API).
 */
object StoreGeofence {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /** Great-circle distance in meters between two WGS84 coordinates (Haversine). */
    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Lists eligible for active OS geofencing: have a saved [StoreLocation], [StoreLocation.autoInStore] is on, and
     * (when counts are known) have unchecked items waiting so empty lists never drain battery.
     */
    fun armedLists(lists: List<GroceryList>, uncheckedCounts: Map<String, Int>? = null): List<GroceryList> =
        lists.filter { list ->
            val loc = list.storeLocation ?: return@filter false
            loc.autoInStore && (uncheckedCounts == null || (uncheckedCounts[list.id] ?: 0) > 0)
        }
}
