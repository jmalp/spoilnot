package com.parcha.spoilnot.feature.pantry.domain

import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.core.write.HouseholdWriter
import com.parcha.spoilnot.core.write.Undo
import com.parcha.spoilnot.feature.insights.domain.StatsChange
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Result of saving the Add item sheet. */
data class AddResult(val productId: String, val batchId: String, val merged: Boolean)

/**
 * The writes for one added batch, plus the data as it will look afterwards, so several additions can be planned
 * into one batched write (DESIGN 5.3 "Add to pantry").
 */
data class AddPlan(val changes: List<HouseholdChange>, val result: AddResult, val after: PantryData)

/**
 * Pantry business rules (DESIGN 5.2, 8.5). Each action builds a plan of [PantryChange]s from the current data and
 * hands it to the [HouseholdWriter], which writes it as one batch.
 */
class PantryService @Inject constructor(
    private val writer: HouseholdWriter,
    private val clock: Clock,
    private val cleanups: EmptyBatchCleanups = EmptyBatchCleanups(),
) {
    private fun today(): LocalDate = LocalDate.now(clock)

    /**
     * Saves a new batch. Reuses the product with the same name key (invariant 4), keeps its unit (no conversion),
     * and increments an existing batch with the same product, date and location instead of duplicating it.
     */
    suspend fun add(householdId: String, actor: Actor, draft: StockDraft, data: PantryData): AddResult {
        val plan = planAdd(draft, data)
        writer.apply(householdId, actor, plan.changes)
        return plan.result
    }

    /**
     * The plan behind [add], without writing it. [productId] is the product the addition is for when it is known (a
     * grocery item's link, after v1, LOGIC-03): it is used while it exists, even under another name, before the name.
     */
    fun planAdd(draft: StockDraft, data: PantryData, productId: String? = null): AddPlan {
        val name = NameCase.of(draft.name)
        require(name.isNotEmpty() && name.length <= PantryLimits.MAX_NAME_LENGTH) { "Invalid name" }
        require(draft.quantity > 0) { "Quantity must be above 0" }
        val key = NameKey.of(name)
        val existing = productId?.let { id -> data.products.firstOrNull { it.id == id } }
            ?: data.products.firstOrNull { it.nameKey == key }
        // An estimate says nothing about how long the food really keeps.
        val learned = draft.expiryDate.takeUnless { draft.estimated }
        val changes = mutableListOf<HouseholdChange>()

        val product = if (existing == null) {
            val recent = ShelfLife.record(emptyList(), today(), learned)
            val byLocation = ShelfLife.recordByLocation(emptyMap(), draft.location, today(), learned)
            Product(
                id = writer.newId(),
                name = name,
                nameKey = key,
                category = draft.category,
                defaultLocation = draft.location,
                unit = draft.unit,
                minQuantity = draft.minQuantity,
                autoAddToGrocery = draft.minQuantity != null && draft.autoAddToGrocery,
                buyQuantity = draft.buyQuantity.takeIf { draft.minQuantity != null },
                restockArmed = true,
                typicalShelfLifeDays = ShelfLife.median(recent),
                recentShelfLifeDays = recent,
                createdAt = null,
                shelfLifeByLocation = byLocation,
                lastAddedQuantity = draft.quantity,
                preferredListId = draft.preferredListId,
            ).also { changes += PantryChange.CreateProduct(it) }
        } else {
            val recent = ShelfLife.record(existing.recentShelfLifeDays, today(), learned)
            val byLocation = ShelfLife.recordByLocation(
                existing.shelfLifeByLocation,
                draft.location,
                today(),
                learned,
            )
            val hasStock = data.batches.any { it.productId == existing.id && it.quantity > 0 }
            // The unit is fixed once a product has stock (invariant 3).
            val unit = if (hasStock) existing.unit else draft.unit
            val updated = existing.copy(
                unit = unit,
                recentShelfLifeDays = recent,
                shelfLifeByLocation = byLocation,
                typicalShelfLifeDays = ShelfLife.median(recent) ?: existing.typicalShelfLifeDays,
                // An amount in another unit would be meaningless in this one.
                lastAddedQuantity = if (unit == draft.unit) draft.quantity else existing.lastAddedQuantity,
                preferredListId = draft.preferredListId ?: existing.preferredListId,
            ).withKeepAtLeast(draft.minQuantity, draft.autoAddToGrocery, draft.buyQuantity, existing)
            if (updated != existing) changes += PantryChange.UpdateProduct(updated, existing)
            updated
        }

        val target = data.batches.firstOrNull {
            // An opened batch keeps to itself: new, sealed stock is not added to it.
            it.productId == product.id && it.expiryDate == draft.expiryDate && it.location == draft.location &&
                it.quantity > 0 && it.openedOn == null
        }
        var batches = data.batches
        val batchId = if (target != null) {
            changes += PantryChange.AddToBatch(target.id, draft.quantity)
            batches = batches.map { if (it.id == target.id) it.copy(quantity = it.quantity + draft.quantity) else it }
            target.id
        } else {
            val id = writer.newId()
            val batch = StockBatch(
                id = id,
                productId = product.id,
                productName = product.name,
                unit = product.unit,
                category = product.category,
                quantity = draft.quantity,
                expiryDate = draft.expiryDate,
                dateType = draft.dateType,
                location = draft.location,
                createdAt = null,
                estimated = draft.estimated && draft.expiryDate != null,
            )
            changes += PantryChange.CreateBatch(batch)
            batches = batches + batch
            id
        }
        changes += PantryChange.LogEvent(
            writer.newId(),
            PantryEvent.Type.Added,
            product.id,
            product.name,
            draft.quantity,
            null,
        )
        val products = data.products.filter { it.id != product.id } + product
        return AddPlan(
            changes,
            AddResult(product.id, batchId, merged = target != null),
            data.copy(products = products, batches = batches),
        )
    }

    /**
     * +1 or -1, always an increment, so presses on two phones add up (after v1, DESIGN 9.4). A -1 that takes this
     * phone's copy to 0 takes what the copy has left, counts the purchase as used for Insights and can be undone. It
     * doesn't delete the batch: whichever phone sees it at 0 on the server does (8.5 invariant 1), so an addition
     * another member made meanwhile is kept.
     */
    suspend fun adjust(householdId: String, actor: Actor, batch: StockBatch, delta: Double): Undo? {
        if (batch.quantity + delta > 0) {
            writer.apply(householdId, actor, listOf(PantryChange.AddToBatch(batch.id, delta)))
            return null
        }
        return takeTheRest(householdId, actor, batch, batch.quantity)
    }

    private fun isRescued(expiryDate: LocalDate?, today: LocalDate): Boolean {
        if (expiryDate == null || expiryDate.isBefore(today)) return false
        return java.time.temporal.ChronoUnit.DAYS.between(today, expiryDate) <= 3L
    }

    /** Takes [amount] off [batch], which this phone's copy says is all of it; Undo puts it back. */
    private suspend fun takeTheRest(householdId: String, actor: Actor, batch: StockBatch, amount: Double): Undo {
        val today = today()
        val rescued = isRescued(batch.expiryDate, today)
        val counted = StatsChange.usedUp(today, rescued = rescued)
        val changes = mutableListOf<HouseholdChange>(PantryChange.AddToBatch(batch.id, -amount), counted)
        val undo = mutableListOf<HouseholdChange>(
            PantryChange.AddToBatch(batch.id, amount, revive = true),
            StatsChange.undo(counted),
        )
        if (rescued && batch.productId.isNotEmpty()) {
            changes += PantryChange.CountRescued(batch.productId, 1)
            undo += PantryChange.CountRescued(batch.productId, -1)
        }
        writer.apply(householdId, actor, changes)
        return Undo(undo)
    }

    /** Deletes the batch and counts it as used for Insights (DESIGN 5.7). Undo restores it, the count, and [undoExtra]. */
    suspend fun usedUp(
        householdId: String,
        actor: Actor,
        batch: StockBatch,
        extra: List<HouseholdChange> = emptyList(),
        undoExtra: List<HouseholdChange> = emptyList(),
    ): Undo = usedUpAll(householdId, actor, listOf(batch), extra, undoExtra)!!

    /** Marks [batches] used up in one action with one Undo. Null when empty. */
    suspend fun usedUpAll(
        householdId: String,
        actor: Actor,
        batches: List<StockBatch>,
        extra: List<HouseholdChange> = emptyList(),
        undoExtra: List<HouseholdChange> = emptyList(),
    ): Undo? {
        if (batches.isEmpty()) return null
        val today = today()
        val changes = mutableListOf<HouseholdChange>()
        val undo = mutableListOf<HouseholdChange>()
        val rescuedPerProduct = linkedMapOf<String, Int>()
        for (batch in batches) {
            val rescued = isRescued(batch.expiryDate, today)
            val counted = StatsChange.usedUp(today, rescued = rescued)
            changes += listOf(PantryChange.DeleteBatch(batch.id), counted)
            undo += listOf(PantryChange.RestoreBatch(batch), StatsChange.undo(counted))
            if (rescued && batch.productId.isNotEmpty()) {
                rescuedPerProduct[batch.productId] = (rescuedPerProduct[batch.productId] ?: 0) + 1
            }
        }
        for ((productId, delta) in rescuedPerProduct) {
            changes += PantryChange.CountRescued(productId, delta)
            undo += PantryChange.CountRescued(productId, -delta)
        }
        changes += extra
        undo += undoExtra
        writer.apply(householdId, actor, changes)
        return Undo(undo)
    }

    /**
     * Quick snooze ("Still good (+3 days)"): extends an expired or soon-expiring batch's expiry date by [days] from
     * today (when already expired) or from its current expiry date (when still in the future). Returns Undo.
     */
    suspend fun snooze(householdId: String, actor: Actor, batch: StockBatch, days: Long = 3L): Undo =
        snoozeEach(householdId, actor, listOf(batch), days)

    /**
     * Still good for several batches in one write: those that need attention, as on a row; the others keep their
     * dates. Null when none does. The Undo has one change for each batch extended.
     */
    suspend fun snoozeAll(householdId: String, actor: Actor, batches: List<StockBatch>, days: Long = 3L): Undo? {
        val today = today()
        val due = batches.filter { NeedsAttention.includes(ExpiryStatus.of(it.expiryDate, today)) }
        return if (due.isEmpty()) null else snoozeEach(householdId, actor, due, days)
    }

    private suspend fun snoozeEach(householdId: String, actor: Actor, batches: List<StockBatch>, days: Long): Undo {
        val today = today()
        val changes = batches.map { batch ->
            val base = batch.expiryDate?.takeIf { !it.isBefore(today) } ?: today
            val before = BatchEdit.of(batch)
            PantryChange.UpdateBatch(batch.id, before, before.dated(base.plusDays(days)))
        }
        writer.apply(householdId, actor, changes)
        return Undo(changes.map { it.copy(before = it.after, after = it.before) })
    }

    /**
     * Marks [count] of [batch] opened today, to be used within [days] (DESIGN 5.2, after v1). The date only ever
     * moves earlier. Opening part of a batch (pieces or weight/volume) splits those into a batch of their own;
     * otherwise the whole batch is opened. [product] remembers [days] for next time. Undo puts the batch back as it
     * was (the remembered days stay).
     */
    suspend fun markOpened(
        householdId: String,
        actor: Actor,
        batch: StockBatch,
        count: Double,
        days: Int,
        product: Product?,
    ): Undo {
        require(days in 1..PantryLimits.MAX_OPENED_DAYS) { "Invalid days" }
        val opened = today()
        val byDays = opened.plusDays(days.toLong())
        val expiry = batch.expiryDate?.let { minOf(it, byDays) } ?: byDays
        val changes = mutableListOf<HouseholdChange>()
        val undo = mutableListOf<HouseholdChange>()
        val splits = count > 0 && count < batch.quantity - EPSILON
        if (splits) {
            val part = batch.copy(
                id = writer.newId(),
                quantity = count,
                expiryDate = expiry,
                openedOn = opened,
                createdAt = null,
            )
            changes += listOf(PantryChange.AddToBatch(batch.id, -count), PantryChange.CreateBatch(part))
            undo += listOf(PantryChange.DeleteBatch(part.id), PantryChange.AddToBatch(batch.id, count))
        } else {
            changes += PantryChange.MarkOpened(batch.id, opened, expiry)
            undo += PantryChange.MarkOpened(batch.id, batch.openedOn, batch.expiryDate)
        }
        if (product != null &&
            product.openedShelfLifeDays != days
        ) {
            changes += PantryChange.SetOpenedShelfLife(product.id, days)
        }
        writer.apply(householdId, actor, changes)
        return Undo(undo)
    }

    /**
     * Takes [amounts] (product id to amount, in the product's unit) off the pantry in one write (DESIGN 5.5, "I cooked
     * this"): the batch that expires first goes first, a batch taken to 0 is used up and counted for Insights, and
     * [extra] (such as the activity event) is written with it. Amounts above the stock take what there is. One Undo
     * puts every batch, count and [undoExtra] back. Returns null when there is nothing to take.
     */
    suspend fun use(
        householdId: String,
        actor: Actor,
        amounts: Map<String, Double>,
        data: PantryData,
        extra: List<HouseholdChange> = emptyList(),
        undoExtra: List<HouseholdChange> = emptyList(),
    ): Undo? {
        val changes = mutableListOf<HouseholdChange>()
        val undo = mutableListOf<HouseholdChange>()
        for ((productId, amount) in amounts) {
            var left = amount
            val batches = data.batches
                .filter { it.productId == productId && it.quantity > 0 }
                .sortedWith(
                    compareBy<StockBatch, LocalDate?>(nullsLast()) { it.expiryDate }
                        .thenBy(nullsLast()) { it.createdAt },
                )
            for (batch in batches) {
                if (left <= EPSILON) break
                if (left >= batch.quantity - EPSILON) {
                    val today = today()
                    val rescued = isRescued(batch.expiryDate, today)
                    val counted = StatsChange.usedUp(today, rescued = rescued)
                    changes += listOf(PantryChange.DeleteBatch(batch.id), counted)
                    undo += listOf(PantryChange.RestoreBatch(batch), StatsChange.undo(counted))
                    if (rescued && batch.productId.isNotEmpty()) {
                        changes += PantryChange.CountRescued(batch.productId, 1)
                        undo += PantryChange.CountRescued(batch.productId, -1)
                    }
                    left -= batch.quantity
                } else {
                    changes += PantryChange.AddToBatch(batch.id, -left)
                    undo += PantryChange.AddToBatch(batch.id, left)
                    left = 0.0
                }
            }
        }
        if (changes.isEmpty()) return null
        writer.apply(householdId, actor, changes + extra)
        return Undo(undo + undoExtra)
    }

    /**
     * Deletes the batch, logs why (DESIGN 5.2) and counts it for Insights. Undo restores the batch, removes the log
     * entry, takes the count back off the same month, and runs [undoExtra].
     */
    suspend fun throwAway(
        householdId: String,
        actor: Actor,
        batch: StockBatch,
        reason: DiscardReason,
        extra: List<HouseholdChange> = emptyList(),
        undoExtra: List<HouseholdChange> = emptyList(),
    ): Undo = throwAwayAll(householdId, actor, listOf(batch), reason, extra, undoExtra)!!

    /**
     * Throws [batches] away for [reason] in one write, each logged, counted for Insights once. One Undo puts them all
     * back. Null when there is nothing to do. ([throwAway] uses it for one batch.)
     */
    suspend fun throwAwayAll(
        householdId: String,
        actor: Actor,
        batches: List<StockBatch>,
        reason: DiscardReason,
        extra: List<HouseholdChange> = emptyList(),
        undoExtra: List<HouseholdChange> = emptyList(),
    ): Undo? {
        if (batches.isEmpty()) return null
        val changes = mutableListOf<HouseholdChange>()
        val undo = mutableListOf<HouseholdChange>()
        val today = today()
        val thrownPerProduct = linkedMapOf<String, Int>()
        for (batch in batches) {
            val eventId = writer.newId()
            val counted = StatsChange.thrownAway(today, reason, 1, batch.category)
            changes += listOf(
                PantryChange.DeleteBatch(batch.id),
                PantryChange.LogEvent(
                    eventId,
                    PantryEvent.Type.Discarded,
                    batch.productId,
                    batch.productName,
                    batch.quantity,
                    reason,
                ),
                counted,
            )
            undo += listOf(
                PantryChange.RestoreBatch(batch),
                PantryChange.DeleteEvent(eventId),
                StatsChange.undo(counted),
            )
            if (batch.productId.isNotEmpty()) {
                thrownPerProduct[batch.productId] = (thrownPerProduct[batch.productId] ?: 0) + 1
            }
        }
        for ((productId, delta) in thrownPerProduct) {
            changes += PantryChange.CountThrown(productId, delta, today)
            undo += PantryChange.CountThrown(productId, -delta, today)
        }
        changes += extra
        undo += undoExtra
        writer.apply(householdId, actor, changes)
        return Undo(undo)
    }

    /**
     * Moves all or part of [batch] to [location], optionally updating its expiry date (e.g. when freezing or
     * thawing). Partial moves split [quantity] into a new batch at [location]. Returns Undo.
     */
    suspend fun move(
        householdId: String,
        actor: Actor,
        batch: StockBatch,
        location: Location,
        quantity: Double = batch.quantity,
        expiryDate: LocalDate? = batch.expiryDate,
    ): Undo? {
        require(quantity > 0) { "Quantity must be above 0" }
        val splits = quantity < batch.quantity - EPSILON
        if (splits) {
            val part = batch.copy(
                id = writer.newId(),
                quantity = quantity,
                location = location,
                expiryDate = expiryDate,
                createdAt = null,
                estimated = batch.estimated && expiryDate == batch.expiryDate,
            )
            writer.apply(
                householdId,
                actor,
                listOf(PantryChange.AddToBatch(batch.id, -quantity), PantryChange.CreateBatch(part)),
            )
            return Undo(listOf(PantryChange.DeleteBatch(part.id), PantryChange.AddToBatch(batch.id, quantity)))
        }
        val before = BatchEdit.of(batch)
        val after = before.dated(expiryDate).copy(location = location)
        if (after == before) return null
        writer.apply(householdId, actor, listOf(PantryChange.UpdateBatch(batch.id, before, after)))
        return Undo(listOf(PantryChange.UpdateBatch(batch.id, after, before)))
    }

    /** Moves all [batches] not already at [location] to [location] in one action with one Undo. */
    suspend fun moveAll(
        householdId: String,
        actor: Actor,
        batches: List<StockBatch>,
        location: Location,
        autoExpiry: Boolean = false,
    ): Undo? {
        val changes = mutableListOf<HouseholdChange>()
        val undo = mutableListOf<HouseholdChange>()
        val today = today()
        for (batch in batches) {
            if (batch.location == location) continue
            val before = BatchEdit.of(batch)
            val nextExpiry = AutoExpiry.forMove(batch, location, today, enabled = autoExpiry).expiryDate
            val after = before.dated(nextExpiry).copy(location = location)
            changes += PantryChange.UpdateBatch(batch.id, before, after)
            undo += PantryChange.UpdateBatch(batch.id, after, before)
        }
        if (changes.isEmpty()) return null
        writer.apply(householdId, actor, changes)
        return Undo(undo)
    }

    /**
     * The Edit window: the purchase's quantity, date and location, and its product's name, unit, category and restock
     * settings, in one write. Only what the person changed from [base] (what the window opened with) is written, a
     * changed quantity as an increment of the difference, so a change another member made meanwhile stays (after v1,
     * DESIGN 9.4). A quantity of 0 takes what the window opened with off the purchase and can be undone. The unit can
     * change only when this is the product's only purchase (no unit conversion, DESIGN 2).
     */
    suspend fun editItem(
        householdId: String,
        actor: Actor,
        base: ItemEditBase,
        edit: ItemEdit,
        data: PantryData,
    ): Undo? {
        if (edit.quantity <= 0) return takeTheRest(householdId, actor, base.batch, base.batch.quantity)
        val changes = planEdit(base, edit, data)
        if (changes.isNotEmpty()) writer.apply(householdId, actor, changes)
        return null
    }

    fun planEdit(base: ItemEditBase, edit: ItemEdit, data: PantryData): List<HouseholdChange> {
        // An edit also saves an older name in capitals (NameCase): "black beans" becomes "Black Beans".
        val name = NameCase.of(edit.name)
        require(name.isNotEmpty() && name.length <= PantryLimits.MAX_NAME_LENGTH) { "Invalid name" }
        val key = NameKey.of(name)
        val batch = base.batch
        val was = base.edit
        val renamed = name != NameKey.clean(was.name)
        if (renamed && data.products.any { it.id != batch.productId && it.nameKey == key }) throw AppError.NameTaken()
        val changes = mutableListOf<HouseholdChange>()

        val delta = edit.quantity - was.quantity
        if (delta != 0.0) changes += PantryChange.AddToBatch(batch.id, delta)
        val before = BatchEdit.of(batch)
        val after = before.dated(if (edit.expiryDate != was.expiryDate) edit.expiryDate else before.expiryDate).copy(
            location = if (edit.location != was.location) edit.location else before.location,
        )
        if (after != before) changes += PantryChange.UpdateBatch(batch.id, before, after)

        // The product as this phone has it now; only the fields the person changed are set on it.
        val product = data.products.firstOrNull { it.id == batch.productId }
        val others = data.batches.filter { it.productId == batch.productId && it.id != batch.id && it.quantity > 0 }
        val unitChanged = edit.unit != was.unit && others.isEmpty()
        val categoryChanged = edit.category != was.category
        val keepChanged = edit.autoAddToGrocery != was.autoAddToGrocery || edit.minQuantity != was.minQuantity ||
            edit.buyQuantity != was.buyQuantity
        var updated = product
        if (product != null) {
            var p: Product = product
            if (renamed) p = p.copy(name = name, nameKey = key)
            if (unitChanged) p = p.copy(unit = edit.unit)
            if (categoryChanged) p = p.copy(category = edit.category)
            if (edit.preferredListId != was.preferredListId) p = p.copy(preferredListId = edit.preferredListId)
            if (edit.alwaysHave != was.alwaysHave) p = p.copy(alwaysHave = edit.alwaysHave)
            if (keepChanged) {
                // An older staple (Keep at least without automatic add, from before the beta) keeps its Keep at least
                // while the switch stays off: the form never showed it (DECISIONS 2026-11-09).
                val keepOlder = !product.autoAddToGrocery && product.minQuantity != null && !edit.autoAddToGrocery
                val min = if (keepOlder) product.minQuantity else edit.minQuantity?.takeIf { edit.autoAddToGrocery }
                val raised = min != null && (product.minQuantity == null || min > product.minQuantity)
                p = p.copy(
                    minQuantity = min,
                    autoAddToGrocery = !keepOlder && min != null,
                    buyQuantity = if (keepOlder) product.buyQuantity else edit.buyQuantity?.takeIf { min != null },
                    restockArmed = product.restockArmed || raised,
                )
            }
            if (p != product) changes += PantryChange.UpdateProduct(p, product)
            updated = p
        }
        // Every purchase carries a copy of the product's name, unit and category (invariant 2).
        if (renamed || unitChanged || categoryChanged) {
            val copyName = updated?.name ?: name
            val copyUnit = updated?.unit ?: if (unitChanged) edit.unit else batch.unit
            val copyCategory = updated?.category ?: edit.category
            (others + batch).forEach {
                changes += PantryChange.SyncBatchProduct(it.id, copyName, copyUnit, copyCategory)
            }
        }
        return changes
    }

    suspend fun undo(householdId: String, actor: Actor, undo: Undo) = writer.apply(householdId, actor, undo.changes)

    /**
     * The Undo of a plan of additions (after v1, LOGIC-10: Add to pantry): the products it created and the batches it
     * created go as tombstones, an amount added to an existing batch comes off again as an increment, a product it
     * updated gets back the fields it changed (only those, DESIGN 9.4), and its activity events are removed. An alias it
     * taught an existing product stays. Changes that are not additions are ignored.
     */
    fun undoAdditions(changes: List<HouseholdChange>): List<HouseholdChange> {
        val createdProducts = changes.filterIsInstance<PantryChange.CreateProduct>().map { it.product.id }.toSet()
        val createdBatches = changes.filterIsInstance<PantryChange.CreateBatch>().map { it.batch.id }.toSet()
        // The first "before" and the last "after" of each product, when one plan updated it more than once.
        val firstBefore = linkedMapOf<String, Product>()
        val lastAfter = mutableMapOf<String, Product>()
        val added = linkedMapOf<String, Double>()
        val undo = mutableListOf<HouseholdChange>()
        for (change in changes) {
            when (change) {
                is PantryChange.CreateBatch -> undo += PantryChange.DeleteBatch(change.batch.id)

                is PantryChange.AddToBatch -> if (change.batchId !in createdBatches) {
                    added[change.batchId] = (added[change.batchId] ?: 0.0) + change.delta
                }

                is PantryChange.UpdateProduct -> if (change.product.id !in createdProducts) {
                    firstBefore.getOrPut(change.product.id) { change.before }
                    lastAfter[change.product.id] = change.product
                }

                is PantryChange.LogEvent -> undo += PantryChange.DeleteEvent(change.eventId)

                else -> Unit
            }
        }
        added.forEach { (batchId, delta) -> undo += PantryChange.AddToBatch(batchId, -delta) }
        firstBefore.forEach { (id, before) -> undo += PantryChange.UpdateProduct(before, lastAfter.getValue(id)) }
        // Products last, after the batches that point at them.
        createdProducts.forEach { undo += PantryChange.DeleteProduct(it) }
        return undo
    }

    /**
     * Batches at 0 or below are hidden and deleted by whichever client notices first (DESIGN 8.5, invariant 1). It is
     * background work nobody asked for, so a refusal isn't shown, and a batch whose clean-up the server refused isn't
     * tried again by this process (after v1, review REL-11: a batch the rules wouldn't let go, at −3, was retried
     * 3.5 times a second with a message each time). A batch whose clean-up hasn't been answered isn't tried twice.
     */
    suspend fun deleteEmptyBatches(householdId: String, actor: Actor, data: PantryData) {
        val empty = cleanups.toTry(data.batches.filter { it.quantity <= 0 && !it.pendingSync }.map { it.id })
        if (empty.isEmpty()) return
        writer.applyQuietly(householdId, actor, empty.map { PantryChange.DeleteBatch(it) }) { refusal ->
            cleanups.answered(empty, refused = refusal != null)
        }
    }

    private fun Product.withKeepAtLeast(min: Double?, autoAdd: Boolean, buy: Double?, before: Product): Product {
        // The sheet only sets Keep at least; leaving it empty keeps what the product already has.
        if (min == null) return this
        val raised = before.minQuantity == null || min > before.minQuantity
        return copy(
            minQuantity = min,
            autoAddToGrocery = autoAdd,
            buyQuantity = buy,
            restockArmed = restockArmed || raised,
        )
    }
}

/** Quantities are doubles; amounts this close count as equal. */
private const val EPSILON = 1e-9
