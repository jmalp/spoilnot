package com.parcha.spoilnot.feature.grocery.domain

import kotlinx.coroutines.flow.Flow

/** What store mode keeps on this phone: its switches, the open list, and the stay "You left" needs at the next open. */
interface StoreModeSettings {
    /** Settings > Store geofence In-Store Mode. */
    val autoGeofence: Flow<Boolean>

    /** The list Shop shows. */
    val selectedGroceryListId: Flow<String?>

    suspend fun setSelectedGroceryListId(listId: String?)

    suspend fun storeMemory(): StoreMemory?

    suspend fun setStoreMemory(memory: StoreMemory?)
}

/** The last [stay], in the household it belongs to. */
data class StoreMemory(val householdId: String, val stay: StoreStay)
