package com.parcha.spoilnot.feature.pantry.domain

import com.parcha.spoilnot.core.write.HouseholdChange
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** The household's products and batches as the listeners currently see them (DESIGN 9.1). */
data class PantryData(
    val products: List<Product>,
    val batches: List<StockBatch>,
    /** Served from the local cache only: offline or still connecting (DESIGN 9.5). */
    val fromCache: Boolean,
    /**
     * Both products and stock have been read from the server at least once: in this listener, or in a full read on
     * record on this phone. Until then a missing batch may only be not loaded yet, so the restock engine waits
     * (DESIGN 9.6).
     */
    val serverRead: Boolean = false,
)

/**
 * One write in a pantry plan. Plans are built by [PantryService] (pure business rules) and applied by the
 * [com.parcha.spoilnot.core.write.HouseholdWriter], so the rules are testable without Firestore.
 */
sealed interface PantryChange : HouseholdChange {
    data class CreateProduct(val product: Product) : PantryChange

    /**
     * Writes the fields of [product] that differ from [before], and only those, so an edit never puts back what
     * another member changed meanwhile (after v1, DESIGN 9.4). [before] is the product as this phone last read it.
     */
    data class UpdateProduct(val product: Product, val before: Product) : PantryChange

    /** The restock engine's own flag only, so it never overwrites someone's concurrent product edit (DESIGN 9.6). */
    data class SetRestockArmed(val productId: String, val armed: Boolean) : PantryChange

    /** Marks a batch opened on [openedOn] with its new [expiryDate]; null [openedOn] puts it back (Undo). */
    data class MarkOpened(val batchId: String, val openedOn: LocalDate?, val expiryDate: LocalDate?) : PantryChange

    /** Remembers how long [productId] keeps once opened, without touching its other fields. */
    data class SetOpenedShelfLife(val productId: String, val days: Int) : PantryChange

    /** Increments or decrements a product's repeat-waste counter, and adds [on] to its days or takes it off. */
    data class CountThrown(val productId: String, val delta: Int, val on: LocalDate) : PantryChange

    /** Increments or decrements a product's rescued-in-time counter. */
    data class CountRescued(val productId: String, val delta: Int) : PantryChange

    /** Remembers that recipes call [productId] [alias] (a name key), without touching its other fields. */
    data class AddAlias(val productId: String, val alias: String) : PantryChange

    data class CreateBatch(val batch: StockBatch) : PantryChange

    /**
     * Adds [delta] with an atomic increment, so +1 and -1 from two phones commute (DESIGN 9.3). [revive] also removes
     * a tombstone: the Undo of a -1 that used the batch up, which a phone may already have removed (8.5 invariant 1).
     */
    data class AddToBatch(val batchId: String, val delta: Double, val revive: Boolean = false) : PantryChange

    /** Writes the fields of [after] that differ from [before], and only those (after v1, DESIGN 9.4). */
    data class UpdateBatch(val batchId: String, val before: BatchEdit, val after: BatchEdit) : PantryChange

    /** Keeps a batch's copies of the product fields in line with the product (DESIGN 8.5, invariant 2). */
    data class SyncBatchProduct(val batchId: String, val name: String, val unit: QuantityUnit, val category: Category) :
        PantryChange

    data class DeleteBatch(val batchId: String) : PantryChange

    /**
     * A product's tombstone (after v1): only the Undo of an addition that created it writes one (LOGIC-10), so a
     * product nobody meant to make goes again.
     */
    data class DeleteProduct(val productId: String) : PantryChange

    /**
     * Puts a deleted batch back (Undo): removes the tombstone and changes nothing else, so what the document holds
     * stays, including another member's change and fields a newer app added (after v1, DESIGN 8.6). [batch] is this
     * phone's copy, for planning.
     */
    data class RestoreBatch(val batch: StockBatch) : PantryChange

    data class LogEvent(
        val eventId: String,
        val type: PantryEvent.Type,
        val productId: String,
        val name: String,
        val quantity: Double?,
        val reason: DiscardReason?,
    ) : PantryChange

    data class DeleteEvent(val eventId: String) : PantryChange
}

/** Products, batches and their history. Writes go through the HouseholdWriter. */
interface PantryRepository {
    /**
     * The products and stock as the server listeners bring them (DESIGN 9.8). One pair of listeners per household
     * and phone, shared by every collector, which stops 5 s after the last one leaves (after v1, DESIGN 9.1).
     */
    fun observe(householdId: String): Flow<PantryData>

    /**
     * The same from the local cache only, with no server listener (after v1, DESIGN 9.6): free, and it sees whatever
     * the screens' listeners and this phone's own writes put in the cache. [PantryData.fromCache] is always true, and
     * [PantryData.serverRead] means a full read of both collections is on record on this phone.
     */
    fun observeCached(householdId: String): Flow<PantryData>

    /**
     * Who deleted [batchId], from the tombstone in the local cache (no read is billed); null when it isn't there
     * (after v1, DESIGN 9.2: the Edit window says who removed its item).
     */
    suspend fun removedBy(householdId: String, batchId: String): String?

    /** The most recent events for one product, newest first (DESIGN 5.2 product detail). */
    fun observeEvents(householdId: String, productId: String, limit: Int): Flow<List<PantryEvent>>
}
