package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** Saved GPS geofence for a store-linked grocery list (on-device $0 geofencing). */
data class StoreLocation(
    /** Empty for a store saved before names existed, or by a build from before them; see [nameOr]. */
    val name: String = "",
    val address: String = "",
    val lat: Double,
    val lng: Double,
    val radiusMeters: Int = DEFAULT_RADIUS_METERS,
    val autoInStore: Boolean = true,
    val exitUnpack: Boolean = true,
) {
    /** The store's name, or its list's name when it has none. */
    fun nameOr(listName: String): String = name.ifBlank { listName }

    companion object {
        const val MAX_NAME_LENGTH = 60

        /** New stores; a saved store keeps its radius. */
        const val DEFAULT_RADIUS_METERS = 150
        const val MIN_RADIUS_METERS = 50
        const val MAX_RADIUS_METERS = 1000
    }
}

/**
 * households/{hid}/groceryLists/{listId} (DESIGN 8.2). [aisleOrder]: the aisles in this list's store order, learned
 * from check-offs (after v1, DESIGN 5.3). [storeLocation]: optional GPS geofence for Auto In-Store Mode.
 */
data class GroceryList(
    val id: String,
    val name: String,
    val isDefault: Boolean,
    val aisleOrder: List<Category> = emptyList(),
    val storeLocation: StoreLocation? = null,
)

enum class ItemSource(val wire: String) {
    Manual("manual"),
    LowStock("low_stock"),
    Recipe("recipe"),

    /** After v1: added from the week's meal plan (DESIGN 5.9). Older app versions show these as Manual. */
    MealPlan("meal_plan"),
    ;

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value } ?: Manual
    }
}

/** What the grocery Edit sheet sets on an item (besides its name). */
data class GroceryItemFields(
    val quantity: Double?,
    val unit: QuantityUnit?,
    val note: String?,
    val category: Category?,
) {
    companion object {
        fun of(item: GroceryItem) = GroceryItemFields(item.quantity, item.unit, item.note, item.category)
    }
}

/** households/{hid}/groceryLists/{listId}/items/{itemId} (DESIGN 8.2). */
data class GroceryItem(
    val id: String,
    val name: String,
    val nameKey: String,
    val quantity: Double?,
    val unit: QuantityUnit?,
    val note: String?,
    val category: Category?,
    val checked: Boolean,
    val checkedBy: String?,
    val source: ItemSource,
    val productId: String?,
    val recipeId: String?,
    val createdBy: String?,
    val createdAt: Instant?,
    val pendingSync: Boolean = false,
    /**
     * The recipe name (a name key) someone renamed this item from, remembered on the product it becomes when added
     * to the pantry (after v1, DESIGN 5.5).
     */
    val aliasOf: String? = null,
)

/** One write in a grocery plan, applied by the HouseholdWriter together with any pantry changes. */
sealed interface GroceryChange : HouseholdChange {
    data class CreateList(val list: GroceryList) : GroceryChange

    data class RenameList(val listId: String, val name: String) : GroceryChange

    /** The store order learned from check-offs (DESIGN 5.3). */
    data class SetAisleOrder(val listId: String, val order: List<Category>) : GroceryChange

    /** Sets or clears a store geofence for Auto In-Store Mode on arrival. */
    data class SetStoreLocation(val listId: String, val storeLocation: StoreLocation?) : GroceryChange

    data class DeleteList(val listId: String) : GroceryChange

    data class CreateItem(val listId: String, val item: GroceryItem) : GroceryChange

    /** Puts a deleted item back under its old id (Undo). */
    data class RestoreItem(val listId: String, val item: GroceryItem) : GroceryChange

    /** Writes the fields of [after] that differ from [before], and only those (after v1, DESIGN 9.4). */
    data class UpdateItem(
        val listId: String,
        val itemId: String,
        val before: GroceryItemFields,
        val after: GroceryItemFields,
    ) : GroceryChange

    /** A new name (after v1), relinked to the household's product of that name, if any. */
    data class RenameItem(
        val listId: String,
        val itemId: String,
        val name: String,
        val nameKey: String,
        val productId: String?,
    ) : GroceryChange

    data class AddToItem(val listId: String, val itemId: String, val delta: Double) : GroceryChange

    data class SetChecked(val listId: String, val itemId: String, val checked: Boolean) : GroceryChange

    /** [tombstone] false only when the whole list goes, since nothing listens to a deleted list's items. */
    data class DeleteItem(val listId: String, val itemId: String, val tombstone: Boolean = true) : GroceryChange

    /**
     * grocery_added in the activity log (DESIGN 5.6). [count] is set when several items were added at once from the
     * recipe called [name]. Check-offs (grocery_checked) are no longer logged after v1 (R15).
     */
    data class LogEvent(
        val eventId: String,
        val type: GroceryEventType,
        val name: String,
        val listName: String?,
        val count: Int? = null,
    ) : GroceryChange

    /**
     * The restock engine's merge-write of `low_{productId}` (DESIGN 9.6). [writeCreated] is true when the item is not
     * live in the local cache (new, or a tombstone coming back): then it also writes `createdAt` (never `createdBy`) and
     * starts unchecked. Otherwise `checked` is left alone, so a live item already in the cart stays there.
     */
    data class UpsertLowStock(
        val listId: String,
        val productId: String,
        val name: String,
        val nameKey: String,
        val unit: QuantityUnit,
        val category: Category,
        val quantity: Double,
        val writeCreated: Boolean,
    ) : GroceryChange
}

enum class GroceryEventType(val wire: String) {
    Added("grocery_added"),
}

object GroceryRules {
    const val MAX_NAME_LENGTH = 80
    const val MAX_LIST_NAME_LENGTH = 60
    const val MAX_NOTE_LENGTH = 200

    /** DESIGN 8.2: low-stock items use a deterministic id, so two phones write the same document. */
    fun lowStockItemId(productId: String) = "low_$productId"
}

/** Grocery lists and their items. Writes go through the HouseholdWriter. */
interface GroceryRepository {
    /** List names, always listened to (DESIGN 9.1). */
    fun observeLists(householdId: String): Flow<List<GroceryList>>

    /** List names from the local cache only, for the restock engine (after v1, DESIGN 9.6). */
    fun observeCachedLists(householdId: String): Flow<List<GroceryList>>

    /** Items of one list, while it is visible (DESIGN 9.1); one shared pair of listeners per list and phone. */
    fun observeItems(householdId: String, listId: String): Flow<List<GroceryItem>>

    /** Whether an item is in the local cache, so the restock engine knows whether to write createdAt. */
    suspend fun isCached(householdId: String, listId: String, itemId: String): Boolean

    /** Every item id of a list, read from the server, for deleting a list. */
    suspend fun itemIds(householdId: String, listId: String): List<String>
}
