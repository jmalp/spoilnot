package com.parcha.spoilnot.feature.pantry.domain

import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.core.write.HouseholdWriter
import com.parcha.spoilnot.feature.insights.domain.StatsChange
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.batch
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.product
import java.time.Clock
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PantryServiceTest {
    private val repo = RecordingWriter()
    private val clock = Clock.fixed(TODAY.atStartOfDay(ZoneId.of("UTC")).toInstant(), ZoneId.of("UTC"))
    private val service = PantryService(repo, clock)
    private val actor = Actor("u1", "Sam")

    private fun draft(
        name: String = "Milk",
        quantity: Double = 1.0,
        inDays: Long? = 7,
        location: Location = Location.Fridge,
        unit: QuantityUnit = QuantityUnit.Pieces,
        min: Double? = null,
    ) = StockDraft(
        name, quantity, unit,
        inDays?.let {
            TODAY.plusDays(it)
        },
        DateType.UseBy, location, Category.Dairy, min, true, null,
    )

    private fun data(products: List<Product> = emptyList(), batches: List<StockBatch> = emptyList()) =
        PantryData(products, batches, fromCache = false)

    @Test
    fun `opening a whole batch shortens its date, remembers the days and undoes`() = runTest {
        val milk = product("milk")
        val b = batch("m1", "milk", quantity = 1.0, inDays = 20)
        val undo = service.markOpened("h", actor, b, 1.0, 5, milk)
        assertEquals(
            listOf(
                PantryChange.MarkOpened("m1", TODAY, TODAY.plusDays(5)),
                PantryChange.SetOpenedShelfLife("milk", 5),
            ),
            repo.last,
        )
        assertEquals(listOf(PantryChange.MarkOpened("m1", null, TODAY.plusDays(20))), undo.changes)
    }

    @Test
    fun `opening never moves the date later, and a remembered number of days is not written again`() = runTest {
        val milk = product("milk").copy(openedShelfLifeDays = 7)
        service.markOpened("h", actor, batch("m1", "milk", inDays = 2), 1.0, 7, milk)
        assertEquals(listOf(PantryChange.MarkOpened("m1", TODAY, TODAY.plusDays(2))), repo.last)
        service.markOpened("h", actor, batch("m2", "milk", inDays = null), 1.0, 7, milk)
        assertEquals(listOf(PantryChange.MarkOpened("m2", TODAY, TODAY.plusDays(7))), repo.last)
    }

    @Test
    fun `opening some of a batch in pieces moves them to their own batch`() = runTest {
        val yogurts = batch("y1", "yogurt", quantity = 6.0, inDays = 14)
        val undo = service.markOpened("h", actor, yogurts, 1.0, 3, null)
        val part = (repo.last[1] as PantryChange.CreateBatch).batch
        assertEquals(PantryChange.AddToBatch("y1", -1.0), repo.last[0])
        assertEquals(1.0, part.quantity, 0.0)
        assertEquals(TODAY, part.openedOn)
        assertEquals(TODAY.plusDays(3), part.expiryDate)
        assertEquals(listOf(PantryChange.DeleteBatch(part.id), PantryChange.AddToBatch("y1", 1.0)), undo.changes)
    }

    @Test
    fun `new stock is not added to an opened batch`() = runTest {
        val opened = batch("m1", "milk", quantity = 1.0, inDays = 7).copy(openedOn = TODAY)
        service.add(
            "h",
            actor,
            draft(name = "Milk", quantity = 1.0, inDays = 7),
            data(listOf(product("milk")), listOf(opened)),
        )
        assertTrue(repo.last.any { it is PantryChange.CreateBatch })
        assertTrue(repo.last.none { it is PantryChange.AddToBatch })
    }

    @Test
    fun `using takes the batch that expires first, uses up whole batches and undoes everything`() = runTest {
        val soon = batch("e1", "egg", quantity = 2.0, inDays = 2)
        val later = batch("e2", "egg", quantity = 6.0, inDays = 9)
        val noDate = batch("e3", "egg", quantity = 1.0, inDays = null)
        val data = data(listOf(product("egg")), listOf(later, noDate, soon))
        val extra = PantryChange.DeleteEvent("x")
        val undo = service.use("h", actor, mapOf("egg" to 5.0), data, listOf(extra), listOf(extra))!!
        val month = YearMonth.from(TODAY)
        assertEquals(
            listOf(
                PantryChange.DeleteBatch("e1"),
                StatsChange.CountUsedUp(month, 1, rescued = true),
                PantryChange.CountRescued("egg", 1),
                PantryChange.AddToBatch("e2", -3.0),
                extra,
            ),
            repo.last,
        )
        assertEquals(
            listOf(
                PantryChange.RestoreBatch(soon),
                StatsChange.CountUsedUp(month, -1, rescued = true),
                PantryChange.CountRescued("egg", -1),
                PantryChange.AddToBatch("e2", 3.0),
                extra,
            ),
            undo.changes,
        )
    }

    @Test
    fun `using more than there is takes it all, and nothing to take writes nothing`() = runTest {
        val only = batch("m1", "milk", quantity = 1.0)
        service.use("h", actor, mapOf("milk" to 3.0), data(listOf(product("milk")), listOf(only)))
        assertEquals(PantryChange.DeleteBatch("m1"), repo.last.first())
        val before = repo.last
        assertNull(service.use("h", actor, mapOf("milk" to 1.0), data(listOf(product("milk")))))
        assertEquals(before, repo.last)
    }

    @Test
    fun `each add remembers its amount on the product, in the product's unit only`() = runTest {
        service.add("h", actor, draft(name = "Onions", quantity = 3.0, unit = QuantityUnit.Pounds), data())
        assertEquals(3.0, (repo.last[0] as PantryChange.CreateProduct).product.lastAddedQuantity!!, 0.0)
        val onions = product("onions", "Onions", unit = QuantityUnit.Pounds).copy(lastAddedQuantity = 3.0)
        service.add(
            "h",
            actor,
            draft(name = "Onions", quantity = 2.0, unit = QuantityUnit.Pounds),
            data(listOf(onions)),
        )
        assertEquals(2.0, (repo.last[0] as PantryChange.UpdateProduct).product.lastAddedQuantity!!, 0.0)
        // With stock the unit stays pounds, so an amount in pieces is not remembered.
        val stocked = data(listOf(onions), listOf(batch("o1", "onions")))
        service.add("h", actor, draft(name = "Onions", quantity = 5.0), stocked)
        val updated = repo.last.filterIsInstance<PantryChange.UpdateProduct>().singleOrNull()?.product
        assertEquals(3.0, (updated ?: onions).lastAddedQuantity!!, 0.0)
    }

    @Test
    fun `a new name creates a product, a batch and an added event`() = runTest {
        val result = service.add("h", actor, draft(name = "  Greek   yogurt "), data())
        val product = (repo.last[0] as PantryChange.CreateProduct).product
        assertEquals("Greek Yogurt", product.name)
        assertEquals("greek yogurt", product.nameKey)
        assertEquals(listOf(7), product.recentShelfLifeDays)
        assertEquals(7, product.typicalShelfLifeDays)
        assertTrue(product.restockArmed)
        val created = (repo.last[1] as PantryChange.CreateBatch).batch
        assertEquals(product.id, created.productId)
        assertTrue(repo.last[2] is PantryChange.LogEvent)
        assertFalse(result.merged)
    }

    @Test
    fun `the same name in any case reuses the product`() = runTest {
        val milk = product("milk", recent = listOf(5))
        service.add("h", actor, draft(name = "MILK", inDays = 9), data(listOf(milk)))
        val update = repo.last.filterIsInstance<PantryChange.UpdateProduct>().single().product
        assertEquals("milk", update.id)
        assertEquals(listOf(5, 9), update.recentShelfLifeDays)
        assertEquals(7, update.typicalShelfLifeDays)
        assertTrue(repo.last.none { it is PantryChange.CreateProduct })
    }

    @Test
    fun `same product, date and location increments instead of duplicating`() = runTest {
        val milk = product("milk")
        val existing = batch("m1", "milk", quantity = 2.0, inDays = 7)
        val result = service.add("h", actor, draft(quantity = 3.0), data(listOf(milk), listOf(existing)))
        assertEquals(PantryChange.AddToBatch("m1", 3.0), repo.last.filterIsInstance<PantryChange.AddToBatch>().single())
        assertTrue(result.merged)
        assertEquals("m1", result.batchId)
    }

    @Test
    fun `a different date or location is a new batch`() = runTest {
        val milk = product("milk")
        val existing = batch("m1", "milk", inDays = 7)
        service.add("h", actor, draft(inDays = 8), data(listOf(milk), listOf(existing)))
        assertEquals(1, repo.last.filterIsInstance<PantryChange.CreateBatch>().size)
        service.add("h", actor, draft(location = Location.Freezer), data(listOf(milk), listOf(existing)))
        assertEquals(1, repo.last.filterIsInstance<PantryChange.CreateBatch>().size)
    }

    @Test
    fun `the unit stays fixed while the product has stock`() = runTest {
        val milk = product("milk")
        service.add(
            "h",
            actor,
            draft(unit = QuantityUnit.Liters, inDays = 8),
            data(listOf(milk), listOf(batch("m1", "milk"))),
        )
        assertEquals(QuantityUnit.Pieces, repo.last.filterIsInstance<PantryChange.CreateBatch>().single().batch.unit)
        service.add("h", actor, draft(unit = QuantityUnit.Liters), data(listOf(milk)))
        assertEquals(QuantityUnit.Liters, repo.last.filterIsInstance<PantryChange.CreateBatch>().single().batch.unit)
    }

    @Test
    fun `minus one at one is an increment that counts the purchase used, and undo takes both back`() = runTest {
        // SYNC-04: never a tombstone, so another member's addition meanwhile is kept; a phone that sees 0 on the
        // server removes the batch (invariant 1), and Undo also brings it back from there.
        val b = batch("m1", "milk", quantity = 1.0)
        val undo = service.adjust("h", actor, b, -1.0)
        val month = YearMonth.from(TODAY)
        assertEquals(listOf(PantryChange.AddToBatch("m1", -1.0), StatsChange.CountUsedUp(month, 1)), repo.last)
        service.undo("h", actor, undo!!)
        assertEquals(
            listOf(PantryChange.AddToBatch("m1", 1.0, revive = true), StatsChange.CountUsedUp(month, -1)),
            repo.last,
        )
    }

    @Test
    fun `minus one on less than one takes what is left, so the copy reaches 0 and not below`() = runTest {
        val undo = service.adjust("h", actor, batch("r1", "rice", quantity = 0.25), -1.0)!!
        assertEquals(PantryChange.AddToBatch("r1", -0.25), repo.last.first())
        assertEquals(PantryChange.AddToBatch("r1", 0.25, revive = true), undo.changes.first())
    }

    @Test
    fun `plus and minus one use increments`() = runTest {
        assertNull(service.adjust("h", actor, batch("m1", "milk", quantity = 2.0), -1.0))
        assertEquals(listOf(PantryChange.AddToBatch("m1", -1.0)), repo.last)
        service.adjust("h", actor, batch("m1", "milk", quantity = 2.0), 1.0)
        assertEquals(listOf(PantryChange.AddToBatch("m1", 1.0)), repo.last)
    }

    @Test
    fun `throw away deletes, logs the reason, and undo reverses both`() = runTest {
        val b = batch("m1", "milk", quantity = 2.0)
        val undo = service.throwAway("h", actor, b, DiscardReason.Spoiled)
        val event = repo.last[1] as PantryChange.LogEvent
        assertEquals(PantryChange.DeleteBatch("m1"), repo.last[0])
        assertEquals(PantryEvent.Type.Discarded, event.type)
        assertEquals(DiscardReason.Spoiled, event.reason)
        assertEquals(2.0, event.quantity!!, 0.0)
        val counted = StatsChange.CountThrownAway(
            YearMonth.from(TODAY),
            TODAY.dayOfMonth,
            DiscardReason.Spoiled,
            1,
            b.category,
            TODAY,
        )
        assertEquals(counted, repo.last[2])
        assertEquals(PantryChange.CountThrown("milk", 1, TODAY), repo.last[3])
        assertEquals(
            listOf(
                PantryChange.RestoreBatch(b),
                PantryChange.DeleteEvent(event.eventId),
                StatsChange.undo(counted),
                PantryChange.CountThrown("milk", -1, TODAY),
            ),
            undo.changes,
        )
    }

    @Test
    fun `throwing away several is one write, counted per batch, and one undo`() = runTest {
        val a = batch("m1", "milk", inDays = -1)
        val b = batch("y1", "yogurt", inDays = -3)
        val undo = service.throwAwayAll("h", actor, listOf(a, b), DiscardReason.Expired)!!
        val counted = StatsChange.CountThrownAway(
            YearMonth.from(TODAY),
            TODAY.dayOfMonth,
            DiscardReason.Expired,
            1,
            a.category,
            TODAY,
        )
        assertEquals(
            listOf(PantryChange.DeleteBatch("m1"), PantryChange.DeleteBatch("y1")),
            repo.last.filterIsInstance<PantryChange.DeleteBatch>(),
        )
        assertEquals(
            2,
            repo.last.filterIsInstance<PantryChange.LogEvent>().count {
                it.reason == DiscardReason.Expired
            },
        )
        assertEquals(listOf(counted, counted), repo.last.filterIsInstance<StatsChange.CountThrownAway>())
        assertEquals(
            listOf(PantryChange.CountThrown("milk", 1, TODAY), PantryChange.CountThrown("yogurt", 1, TODAY)),
            repo.last.filterIsInstance<PantryChange.CountThrown>(),
        )
        assertEquals(
            listOf(PantryChange.RestoreBatch(a), PantryChange.RestoreBatch(b)),
            undo.changes.filterIsInstance<PantryChange.RestoreBatch>(),
        )
        assertEquals(
            listOf(StatsChange.undo(counted), StatsChange.undo(counted)),
            undo.changes.filterIsInstance<StatsChange.CountThrownAway>(),
        )
        assertNull(service.throwAwayAll("h", actor, emptyList(), DiscardReason.Expired))
    }

    @Test
    fun `editing to zero takes what the window opened with, moving sets the location only`() = runTest {
        val b = batch("m1", "milk", quantity = 2.0)
        val base = ItemEditBase(b, null)
        val undo = service.editItem("h", actor, base, base.edit.copy(quantity = 0.0), data(batches = listOf(b)))
        val month = YearMonth.from(TODAY)
        assertEquals(listOf(PantryChange.AddToBatch("m1", -2.0), StatsChange.CountUsedUp(month, 1)), repo.last)
        assertEquals(
            listOf(PantryChange.AddToBatch("m1", 2.0, revive = true), StatsChange.CountUsedUp(month, -1)),
            undo!!.changes,
        )
        service.move("h", actor, b, Location.Freezer)
        val move = repo.last.single() as PantryChange.UpdateBatch
        assertEquals(BatchEdit.of(b), move.before)
        assertEquals(BatchEdit.of(b).copy(location = Location.Freezer), move.after)
        repo.last = emptyList()
        service.move("h", actor, b, b.location)
        assertTrue("moving to where it is writes nothing", repo.last.isEmpty())
    }

    @Test
    fun `empty batches are deleted unless a local write is pending`() = runTest {
        val data =
            data(
                batches = listOf(
                    batch("a", "milk", quantity = 0.0),
                    batch("b", "milk", quantity = 0.0).copy(pendingSync = true),
                    batch("c", "milk"),
                ),
            )
        service.deleteEmptyBatches("h", actor, data)
        assertEquals(listOf(PantryChange.DeleteBatch("a")), repo.last)
    }

    @Test
    fun `a clean-up the server refused is quiet and isn't tried again`() = runTest {
        val refusing = RecordingWriter(refuse = true)
        val quiet = PantryService(refusing, clock, EmptyBatchCleanups())
        val data = data(batches = listOf(batch("neg", "milk", quantity = -3.0)))
        quiet.deleteEmptyBatches("h", actor, data)
        assertEquals(listOf(PantryChange.DeleteBatch("neg")), refusing.last)
        assertEquals(1, refusing.quietApplies)
        // The rules rolled it back, so the data shows it again: no second write, no message (review REL-11).
        refusing.last = emptyList()
        quiet.deleteEmptyBatches("h", actor, data)
        assertEquals(emptyList<HouseholdChange>(), refusing.last)
        assertEquals(1, refusing.quietApplies)
    }

    /** The Edit window opened on [batch] with the product as [data] has it. */
    private fun planEdit(batch: StockBatch, edit: ItemEdit, data: PantryData) =
        service.planEdit(ItemEditBase(batch, data.products.firstOrNull { it.id == batch.productId }), edit, data)

    private fun itemEdit(
        name: String = "Milk",
        quantity: Double = 2.0,
        unit: QuantityUnit = QuantityUnit.Pieces,
        category: Category = Category.Dairy,
        autoAdd: Boolean = false,
        min: Double? = null,
        buy: Double? = null,
        location: Location = Location.Freezer,
    ) = ItemEdit(name, quantity, unit, category, TODAY.plusDays(4), location, autoAdd, min, buy)

    @Test
    fun `the edit window changes the purchase and its product in one write, keeping its date type`() {
        val milk = product("milk")
        val b1 = batch("b1", "milk").copy(dateType = DateType.BestBefore)
        val data = PantryData(listOf(milk), listOf(b1), false)
        val changes = planEdit(
            b1,
            itemEdit(name = "Oat milk", autoAdd = true, min = 2.0, buy = 4.0),
            data,
        )
        val batch = changes.filterIsInstance<PantryChange.UpdateBatch>().single()
        assertEquals(BatchEdit(TODAY.plusDays(4), DateType.BestBefore, Location.Freezer), batch.after)
        assertEquals(PantryChange.AddToBatch("b1", 1.0), changes.filterIsInstance<PantryChange.AddToBatch>().single())
        val product = changes.filterIsInstance<PantryChange.UpdateProduct>().single().product
        assertEquals("Oat Milk", product.name)
        assertEquals(2.0, product.minQuantity!!, 0.0)
        assertTrue(product.autoAddToGrocery)
        assertEquals(4.0, product.buyQuantity!!, 0.0)
        assertTrue(product.restockArmed)
        assertEquals(listOf("b1"), changes.filterIsInstance<PantryChange.SyncBatchProduct>().map { it.batchId })
    }

    @Test
    fun `turning auto-add off clears Keep at least and Buy quantity`() {
        val rice = product("rice", min = 5.0).copy(buyQuantity = 10.0)
        val b1 = batch("b1", "rice")
        val changes = planEdit(
            b1,
            itemEdit(name = "Rice", min = 5.0, buy = 10.0),
            PantryData(listOf(rice), listOf(b1), false),
        )
        val product = changes.filterIsInstance<PantryChange.UpdateProduct>().single().product
        assertNull(product.minQuantity)
        assertFalse(product.autoAddToGrocery)
        assertNull(product.buyQuantity)
    }

    @Test
    fun `an older staple keeps Keep at least when edited with the switch off`() {
        // LOGIC-05: products from before the beta can have Keep at least with automatic add off; the form never
        // shows it, so saving must not clear it.
        val flour = product("flour", min = 2.0).copy(autoAddToGrocery = false, buyQuantity = 3.0)
        val b1 = batch("b1", "flour")
        val data = PantryData(listOf(flour), listOf(b1), false)
        val kept = planEdit(b1, itemEdit(name = "Flour", quantity = 1.0), data)
        assertTrue("the product did not change", kept.none { it is PantryChange.UpdateProduct })
        val renamed = planEdit(b1, itemEdit(name = "Bread flour"), data)
            .filterIsInstance<PantryChange.UpdateProduct>().single().product
        assertEquals(2.0, renamed.minQuantity!!, 0.0)
        assertFalse(renamed.autoAddToGrocery)
        assertEquals(3.0, renamed.buyQuantity!!, 0.0)
        // Turning the switch on uses the form's values as for any product.
        val on = planEdit(b1, itemEdit(name = "Flour", autoAdd = true, min = 4.0), data)
            .filterIsInstance<PantryChange.UpdateProduct>().single().product
        assertEquals(4.0, on.minQuantity!!, 0.0)
        assertTrue(on.autoAddToGrocery)
        assertNull(on.buyQuantity)
    }

    @Test
    fun `the unit changes only when this is the product's only purchase`() {
        val rice = product("rice")
        val only = PantryData(listOf(rice), listOf(batch("b1", "rice")), false)
        val two = PantryData(listOf(rice), listOf(batch("b1", "rice"), batch("b2", "rice")), false)
        val kg = itemEdit(name = "Rice", unit = QuantityUnit.Kilograms)
        val alone = planEdit(only.batches[0], kg, only)
        assertEquals(QuantityUnit.Kilograms, alone.filterIsInstance<PantryChange.UpdateProduct>().single().product.unit)
        val shared = planEdit(two.batches[0], kg, two)
        assertTrue(
            shared.filterIsInstance<PantryChange.UpdateProduct>().none {
                it.product.unit != QuantityUnit.Pieces
            },
        )
    }

    @Test
    fun `the edit window writes only what changed, so another member's use stays (SYNC-03)`() = runTest {
        // Review 04's p05: Alice opens Milk x3; Bob uses 2; Alice changes only the date and saves.
        val milk = product("milk")
        val opened = batch("m1", "milk", quantity = 3.0, inDays = 5)
        val base = ItemEditBase(opened, milk)
        val now = PantryData(listOf(milk), listOf(opened.copy(quantity = 1.0, updatedBy = "bob")), false)
        val dateOnly = base.edit.copy(expiryDate = TODAY.plusDays(9))
        assertNull(service.editItem("h", actor, base, dateOnly, now))
        val update = repo.last.single() as PantryChange.UpdateBatch
        assertEquals(BatchEdit.of(opened), update.before)
        assertEquals(BatchEdit.of(opened).copy(expiryDate = TODAY.plusDays(9)), update.after)

        // A changed quantity is the difference: "3 to 2" takes 1 off whatever the server has.
        service.editItem("h", actor, base, base.edit.copy(quantity = 2.0), now)
        assertEquals(listOf(PantryChange.AddToBatch("m1", -1.0)), repo.last)

        // Nothing changed: nothing is written.
        repo.last = emptyList()
        service.editItem("h", actor, base, base.edit, now)
        assertTrue(repo.last.isEmpty())
    }

    @Test
    fun `Always have this is saved on the product, and a review keeps the person's own choice`() = runTest {
        val salt = product("salt")
        val base = ItemEditBase(batch("s1", "salt"), salt)
        val on = base.edit.copy(alwaysHave = true)
        assertNull(service.editItem("h", actor, base, on, data(listOf(salt), listOf(base.batch))))
        assertEquals(listOf(PantryChange.UpdateProduct(salt.copy(alwaysHave = true), salt)), repo.last)

        assertTrue(ItemEditWatch.rebase(on, base.edit, base.edit).alwaysHave)
        assertTrue(ItemEditWatch.rebase(base.edit, base.edit, on).alwaysHave)
    }

    @Test
    fun `the edit window leaves product fields it didn't change as the phone has them now`() {
        // The window opened with Keep at least 2 and the staple armed; meanwhile Bob raised Keep at least to 5 and the
        // restock engine disarmed it. Alice only renames.
        val opened = product("milk", min = 2.0)
        val now = opened.copy(minQuantity = 5.0, restockArmed = false, updatedBy = "bob")
        val b1 = batch("m1", "milk")
        val base = ItemEditBase(b1, opened)
        val data = PantryData(listOf(now), listOf(b1), false)
        val changes = service.planEdit(base, base.edit.copy(name = "Whole milk"), data)
        val update = changes.filterIsInstance<PantryChange.UpdateProduct>().single()
        assertEquals(now, update.before)
        assertEquals(now.copy(name = "Whole Milk", nameKey = "whole milk"), update.product)
        assertEquals(listOf("m1"), changes.filterIsInstance<PantryChange.SyncBatchProduct>().map { it.batchId })
    }

    @Test
    fun `a rename copies the new name to every purchase of the product in the same write, and no others`() {
        val milk = product("milk")
        val batches = (1..3).map { batch("m$it", "milk", inDays = it.toLong()) } +
            batch("gone", "milk", quantity = 0.0) + batch("o1", "oat")
        val data = PantryData(listOf(milk, product("oat")), batches, false)
        val changes =
            planEdit(batches[1], itemEdit(name = "whole milk", quantity = 1.0, location = Location.Fridge), data)
        assertEquals("whole milk", changes.filterIsInstance<PantryChange.UpdateProduct>().single().product.nameKey)
        assertEquals(
            listOf("m1", "m3", "m2"),
            changes.filterIsInstance<PantryChange.SyncBatchProduct>().map { it.batchId },
        )
        assertTrue(changes.filterIsInstance<PantryChange.SyncBatchProduct>().all { it.name == "Whole Milk" })
    }

    @Test
    fun `only a raised keep at least re-arms restocking`() {
        val rice = product("rice", min = 2.0).copy(restockArmed = false)
        val b1 = batch("b1", "rice")
        val data = PantryData(listOf(rice), listOf(b1), false)
        val same = planEdit(b1, itemEdit(name = "Rice", quantity = 1.0, autoAdd = true, min = 2.0, buy = 3.0), data)
            .filterIsInstance<PantryChange.UpdateProduct>().single().product
        assertFalse("same minimum does not re-arm", same.restockArmed)
        val lower = planEdit(b1, itemEdit(name = "Rice", quantity = 1.0, autoAdd = true, min = 1.0), data)
            .filterIsInstance<PantryChange.UpdateProduct>().single().product
        assertFalse("a lower minimum does not re-arm", lower.restockArmed)
        val raised = planEdit(b1, itemEdit(name = "Rice", quantity = 1.0, autoAdd = true, min = 4.0), data)
            .filterIsInstance<PantryChange.UpdateProduct>().single().product
        assertTrue(raised.restockArmed)
    }

    @Test
    fun `a rename onto another product's name is refused`() {
        val data = PantryData(listOf(product("milk"), product("eggs")), listOf(batch("b1", "milk")), false)
        assertThrows(AppError.NameTaken::class.java) {
            planEdit(data.batches[0], itemEdit(name = "eggs"), data)
        }
    }

    @Test
    fun `partial move splits into a new batch with updated expiry and one undo`() = runTest {
        val chicken = batch("c1", "chicken", quantity = 1000.0, location = Location.Fridge)
            .copy(unit = QuantityUnit.Grams)
        val frozenExpiry = TODAY.plusMonths(3)
        val undo = service.move("h", actor, chicken, Location.Freezer, 500.0, frozenExpiry)!!
        assertEquals(
            listOf(PantryChange.AddToBatch("c1", -500.0)),
            repo.last.filterIsInstance<PantryChange.AddToBatch>(),
        )
        val created = repo.last.filterIsInstance<PantryChange.CreateBatch>().single().batch
        assertEquals(500.0, created.quantity, 0.0)
        assertEquals(Location.Freezer, created.location)
        assertEquals(frozenExpiry, created.expiryDate)
        assertEquals(
            listOf(PantryChange.DeleteBatch(created.id), PantryChange.AddToBatch("c1", 500.0)),
            undo.changes,
        )
    }

    @Test
    fun `markOpened splits weight or volume batches when opening part of the batch`() = runTest {
        val milk = batch("m1", "milk", quantity = 1000.0).copy(unit = QuantityUnit.Milliliters)
        val undo = service.markOpened("h", actor, milk, 250.0, 5, null)
        assertEquals(
            listOf(PantryChange.AddToBatch("m1", -250.0)),
            repo.last.filterIsInstance<PantryChange.AddToBatch>(),
        )
        val created = repo.last.filterIsInstance<PantryChange.CreateBatch>().single().batch
        assertEquals(250.0, created.quantity, 0.0)
        assertEquals(TODAY, created.openedOn)
        assertEquals(2, undo.changes.size)
    }

    @Test
    fun `shelf life learns per location, suggests defaults, and computes freeze or thaw dates`() {
        var byLoc = ShelfLife.recordByLocation(emptyMap(), Location.Fridge, TODAY, TODAY.plusDays(5))
        byLoc = ShelfLife.recordByLocation(byLoc, Location.Fridge, TODAY, TODAY.plusDays(7))
        byLoc = ShelfLife.recordByLocation(byLoc, Location.Freezer, TODAY, TODAY.plusDays(90))
        val chicken = product("chicken").copy(
            category = Category.MeatFish,
            typicalShelfLifeDays = 4,
            shelfLifeByLocation = byLoc,
        )
        assertEquals(6, ShelfLife.suggestDays(chicken, Location.Fridge))
        assertEquals(90, ShelfLife.suggestDays(chicken, Location.Freezer))
        assertEquals(4, ShelfLife.suggestDays(chicken, Location.Pantry))
        assertEquals(7, ShelfLife.defaultDays(Category.Dairy, Location.Fridge))
        assertEquals(90, ShelfLife.defaultDays(Category.MeatFish, Location.Freezer))
        assertNull(ShelfLife.defaultDays(Category.Other, Location.Fridge))
        assertEquals(TODAY.plusMonths(3), ShelfLife.moveSuggestedExpiry(Location.Fridge, Location.Freezer, TODAY))
        assertEquals(TODAY.plusDays(3), ShelfLife.moveSuggestedExpiry(Location.Freezer, Location.Fridge, TODAY))
        assertNull(ShelfLife.moveSuggestedExpiry(Location.Fridge, Location.Pantry, TODAY))
    }

    @Test
    fun `still good for several items moves only the dates that need attention, with one undo`() = runTest {
        val expired = batch("e1", "milk", inDays = -4)
        val soon = batch("s1", "yogurt", inDays = 2)
        val undo = service.snoozeAll(
            "h",
            actor,
            listOf(expired, soon, batch("l1", "eggs", inDays = 20), batch("n1", "rice", inDays = null)),
        )!!
        val updates = repo.last.filterIsInstance<PantryChange.UpdateBatch>()
        assertEquals(
            mapOf("e1" to TODAY.plusDays(3), "s1" to TODAY.plusDays(5)),
            updates.associate { it.batchId to it.after.expiryDate },
        )
        assertEquals(
            mapOf("e1" to expired.expiryDate, "s1" to soon.expiryDate),
            undo.changes.filterIsInstance<PantryChange.UpdateBatch>().associate { it.batchId to it.after.expiryDate },
        )
        assertNull(service.snoozeAll("h", actor, listOf(batch("l1", "eggs", inDays = 20))))
    }

    @Test
    fun `snooze extends expired items from today and expiring items from their expiry date with undo`() = runTest {
        val expired = batch("e1", "milk", inDays = -4)
        val undoExpired = service.snooze("h", actor, expired, 3L)
        val updateExpired = repo.last.filterIsInstance<PantryChange.UpdateBatch>().single()
        assertEquals(TODAY.plusDays(3), updateExpired.after.expiryDate)
        assertEquals(
            expired.expiryDate,
            undoExpired.changes.filterIsInstance<PantryChange.UpdateBatch>().single().after.expiryDate,
        )

        val soon = batch("s1", "yogurt", inDays = 2)
        service.snooze("h", actor, soon, 3L)
        val updateSoon = repo.last.filterIsInstance<PantryChange.UpdateBatch>().single()
        assertEquals(TODAY.plusDays(5), updateSoon.after.expiryDate)
    }

    @Test
    fun `bulk usedUpAll and moveAll produce one undo and skip already-at-target batches`() = runTest {
        val a = batch("a", "milk", location = Location.Fridge)
        val b = batch("b", "eggs", location = Location.Freezer)
        val undoMove = service.moveAll("h", actor, listOf(a, b), Location.Freezer)!!
        assertEquals(listOf("a"), repo.last.filterIsInstance<PantryChange.UpdateBatch>().map { it.batchId })
        assertEquals(
            Location.Fridge,
            undoMove.changes.filterIsInstance<PantryChange.UpdateBatch>().single().after.location,
        )

        val undoUsed = service.usedUpAll("h", actor, listOf(a, b))!!
        assertEquals(listOf("a", "b"), repo.last.filterIsInstance<PantryChange.DeleteBatch>().map { it.batchId })
        assertEquals(2, undoUsed.changes.filterIsInstance<PantryChange.RestoreBatch>().size)
    }

    @Test
    fun `custom locations are filtered, grouped after built-ins, and validated up to 6`() {
        val garage = Location.custom("Garage freezer")
        val cellar = Location.custom("Cellar")
        val p1 = product("p1", name = "Steak").copy(defaultLocation = garage)
        val p2 = product("p2", name = "Wine").copy(defaultLocation = cellar)
        val b1 = batch("b1", "p1", location = garage)
        val b2 = batch("b2", "p2", location = cellar)
        val b3 = batch("b3", "p3", location = Location.Fridge)
        val groups = PantryItems.build(
            listOf(p1, p2),
            listOf(b1, b2, b3),
            PantryQuery(grouping = PantryGrouping.Location),
            TODAY,
        )
        assertEquals(listOf(Location.Fridge, cellar, garage), groups.map { it.location })
        val filtered = PantryItems.build(
            listOf(p1, p2),
            listOf(b1, b2, b3),
            PantryQuery(customLocation = "Garage freezer"),
            TODAY,
        )
        assertEquals(listOf("b1"), filtered.single().items.map { it.key })
        val sanitized = com.parcha.spoilnot.feature.household.domain.HouseholdRules.sanitizeCustomLocations(
            listOf("Fridge", " Garage ", "garage", "1", "2", "3", "4", "5", "6"),
        )
        assertEquals(listOf("Garage", "1", "2", "3", "4", "5"), sanitized)
    }

    private class RecordingWriter(private val refuse: Boolean = false) : HouseholdWriter {
        var last: List<HouseholdChange> = emptyList()
        var quietApplies = 0
        private var next = 0

        override fun newId() = "id${next++}"

        override suspend fun apply(householdId: String, actor: Actor, changes: List<HouseholdChange>) {
            last = changes
        }

        override suspend fun applyQuietly(
            householdId: String,
            actor: Actor,
            changes: List<HouseholdChange>,
            onAnswer: (AppError?) -> Unit,
        ) {
            last = changes
            quietApplies++
            onAnswer(if (refuse) AppError.PermissionDenied() else null)
        }

        override val errors: Flow<AppError> = emptyFlow()
    }
}
