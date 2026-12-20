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
     * Returns the nearest store-linked list whose geofence contains ([lat], [lng]), has [StoreLocation.autoInStore]
     * enabled, and (when [uncheckedCounts] is provided) has at least 1 unchecked item to buy.
     */
    fun matchingStore(
        lat: Double,
        lng: Double,
        lists: List<GroceryList>,
        uncheckedCounts: Map<String, Int>? = null,
    ): GroceryList? = lists
        .mapNotNull { list ->
            val loc = list.storeLocation ?: return@mapNotNull null
            if (!loc.autoInStore) return@mapNotNull null
            if (uncheckedCounts != null && (uncheckedCounts[list.id] ?: 0) <= 0) return@mapNotNull null
            val distance = distanceMeters(lat, lng, loc.lat, loc.lng)
            if (distance <= loc.radiusMeters) list to distance else null
        }
        .minByOrNull { it.second }
        ?.first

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
