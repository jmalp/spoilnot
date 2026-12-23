package com.parcha.spoilnot.feature.grocery.domain

import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** What store mode keeps on this phone: its switches, the open list, and the stay "You left" needs at the next open. */
interface StoreModeSettings {
    /** Settings > Store geofence In-Store Mode. */
    val autoGeofence: Flow<Boolean>

    /** Settings > Show when I'm in store: the household sees the store's name (DESIGN 20.16). */
    val shareStorePresence: Flow<Boolean>

    /** The list Shop shows. */
    val selectedGroceryListId: Flow<String?>

    suspend fun setSelectedGroceryListId(listId: String?)

    suspend fun storeMemory(): StoreMemory?

    suspend fun setStoreMemory(memory: StoreMemory?)

    /** The visit the household was told last and that hasn't been cleared. */
    suspend fun sharedVisit(): SharedVisit?

    suspend fun setSharedVisit(visit: SharedVisit?)
}

/** This phone told the household [householdId] at [at] that it is at the store of [listId]. */
data class SharedVisit(val householdId: String, val listId: String, val at: Instant)

/** The last [stay], in the household it belongs to. */
data class StoreMemory(val householdId: String, val stay: StoreStay)
