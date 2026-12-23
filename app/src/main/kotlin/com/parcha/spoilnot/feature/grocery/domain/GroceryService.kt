package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.core.write.HouseholdWriter
import com.parcha.spoilnot.core.write.Undo
import com.parcha.spoilnot.core.write.capTo
import com.parcha.spoilnot.feature.pantry.domain.AddPlan
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.DateType
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.NameCase
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.NaturalOrder
import com.parcha.spoilnot.feature.pantry.domain.PantryChange
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryLimits
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import com.parcha.spoilnot.feature.pantry.domain.Product
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.pantry.domain.ShelfLife
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.pantry.domain.StockDraft
import com.parcha.spoilnot.feature.recipes.domain.IngredientParser
import java.time.LocalDate
import javax.inject.Inject

/** "2 kg rice - organic" in the quick-add field: optional leading quantity & unit, name, and optional inline note. */
data class QuickAdd(val name: String, val quantity: Double?, val unit: QuantityUnit?, val note: String? = null) {
    /**
     * Whether "Increase quantity" can add this to [existing] (after v1, LOGIC-08): only in the same unit, or when one
     * side has none. There is no unit conversion (DESIGN 2), so 2 kg is never added to 500 g.
     */
    fun canIncrease(existing: GroceryItem): Boolean = existing.unit == null || unit == null || existing.unit == unit
}

object QuickAddParser {
    private val NUMBER = Regex("""^(\d+(?:[.,]\d+)?)(\s*)(.*)$""")

    /** The recipe parser's words for the units the pantry has (after v1, LOGIC-08: "3 lbs", "2 litres"). */
    private val RECIPE_UNITS = mapOf(
        "g" to QuantityUnit.Grams,
        "kg" to QuantityUnit.Kilograms,
        "ml" to QuantityUnit.Milliliters,
        "l" to QuantityUnit.Liters,
        "oz" to QuantityUnit.Ounces,
        "lb" to QuantityUnit.Pounds,
    )
    private val WORDS: Map<String, QuantityUnit> = buildMap {
        QuantityUnit.entries.forEach { put(it.wire.replace('_', ' '), it) }
        IngredientParser.UNITS.forEach { (canonical, words) ->
            RECIPE_UNITS[canonical]?.let { unit -> words.forEach { put(it, unit) } }
        }
    }

    /** A unit word, an optional dot, then a space: "2 lemons" is not 2 litres of "emons". */
    private val UNIT = Regex(
        """^(${WORDS.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }})\.?\s+(.*)$""",
        RegexOption.IGNORE_CASE,
    )

    /** Trailing parenthetical note: "milk (oat)" or "2 lb chicken (organic)". */
    private val PAREN_NOTE = Regex("""^(.+?)\s*\(([^()]+)\)$""")

    /** Trailing dash note with surrounding whitespace so hyphenated names ("stir-fry") stay intact. */
    private val DASH_NOTE = Regex("""^(.+?)\s+[-–—]\s+(.+)$""")

    fun parse(text: String): QuickAdd {
        val raw = NameKey.clean(text)
        var base = raw
        var note: String? = null
        DASH_NOTE.matchEntire(base)?.let { m ->
            val left = m.groupValues[1].trim()
            val right = m.groupValues[2].trim()
            if (left.isNotEmpty() && right.isNotEmpty()) {
                base = left
                note = right
            }
        }
        if (note == null) {
            PAREN_NOTE.matchEntire(base)?.let { m ->
                val left = m.groupValues[1].trim()
                val right = m.groupValues[2].trim()
                if (left.isNotEmpty() && right.isNotEmpty()) {
                    base = left
                    note = right
                }
            }
        }
        val cleanNote = note?.take(GroceryRules.MAX_NOTE_LENGTH)?.trim()?.ifEmpty { null }
        val match = NUMBER.matchEntire(base) ?: return QuickAdd(base, null, null, cleanNote)
        val (number, space, rest) = match.destructured
        val quantity = number.replace(',', '.').toDouble()
        val unitMatch = UNIT.matchEntire(rest)
        val unit = unitMatch?.let { WORDS[it.groupValues[1].lowercase()] }
        // A unit may follow the number directly ("2l milk", "500g rice"); a name may not ("7up").
        if (unit == null && space.isEmpty()) return QuickAdd(base, null, null, cleanNote)
        val name = unitMatch?.groupValues?.get(2)?.trim() ?: rest
        return when {
            name.isEmpty() -> QuickAdd(base, null, null, cleanNote)

            // "0 eggs" means eggs: an amount of nothing is no amount.
            quantity <= 0.0 -> QuickAdd(name, null, null, cleanNote)

            else -> QuickAdd(name, quantity, unit, cleanNote)
        }
    }
}

/** Outcome of the quick-add field. */
sealed interface QuickAddResult {
    data class Added(val undo: Undo) : QuickAddResult

    /** DESIGN 5.3: the name is already on the list unchecked; ask to increase it or add anyway. */
    data class AlreadyOnList(val existing: GroceryItem, val request: QuickAdd) : QuickAddResult
}

/** One checked item in the Add to pantry sheet. */
data class PantryEntry(
    val item: GroceryItem,
    val quantity: Double,
    val unit: QuantityUnit,
    val expiryDate: LocalDate?,
    val location: Location,
    val dateType: DateType = DateType.UseBy,
    val estimated: Boolean = false,
)

/**
 * What a line of the Add to pantry sheet starts with (DESIGN 5.3). [product] is the one the item adds to: its linked
 * product while it exists, else the one of its name (after v1, LOGIC-03). A product with stock fixes the unit
 * ([unitLocked], DESIGN 2: no conversion, LOGIC-04), and the item's amount is used only in that unit or when the item
 * has none; otherwise the product's last added amount, or none, so the person types it.
 */
data class EntryDefaults(
    val product: Product?,
    val quantity: Double?,
    val unit: QuantityUnit,
    val unitLocked: Boolean,
    val expiry: LocalDate?,
    val location: Location,
    val category: Category = Category.Other,
    /** [expiry] is a typical date for this food (FoodLife), not one the household has used. */
    val estimated: Boolean = false,
) {
    /** Enough is known to add it without asking: an amount, and what kind of food it is. */
    val sure: Boolean get() = (quantity ?: 0.0) > 0 && (product != null || category != Category.Other)
}

object AddToPantryRules {
    fun productFor(item: GroceryItem, products: List<Product>): Product? =
        item.productId?.let { id -> products.firstOrNull { it.id == id } }
            ?: products.firstOrNull { it.nameKey == NameKey.of(item.name) }

    fun defaults(item: GroceryItem, data: PantryData, today: LocalDate): EntryDefaults {
        val product = productFor(item, data.products)
        val category = product?.category ?: item.category ?: AisleGuess.of(item.name) ?: Category.Other
        val locked = product != null && data.batches.any { it.productId == product.id && it.quantity > 0 }
        val unit = if (locked) product.unit else item.unit ?: product?.unit ?: QuantityUnit.Pieces
        val sameUnit = item.unit == null || item.unit == unit
        val quantity = when {
            sameUnit -> item.quantity ?: 1.0
            else -> product?.lastAddedQuantity?.takeIf { it > 0 }
        }
        val location = product?.defaultLocation ?: FoodLife.location(item.name, category)
        val known = ShelfLife.suggestDays(product, location)
        val days = known ?: FoodLife.estimate(item.name, category, location)
        return EntryDefaults(
            product = product,
            quantity = quantity,
            unit = unit,
            unitLocked = locked,
            expiry = ShelfLife.suggestExpiry(days, today),
            location = location,
            category = category,
            estimated = known == null && days != null,
        )
    }

    /** What a line such as "2 lb chicken" adds to the pantry (DESIGN 5.2): the usual or typical place and date. */
    fun typed(text: String, data: PantryData, today: LocalDate): PantryEntry {
        val request = QuickAddParser.parse(text)
        val name = request.name.take(GroceryRules.MAX_NAME_LENGTH).trim()
        val product = data.products.firstOrNull { it.nameKey == NameKey.of(name) }
        val item = GroceryItem(
            id = "",
            name = name,
            nameKey = NameKey.of(name),
            quantity = request.quantity,
            unit = request.unit,
            note = null,
            category = product?.category ?: AisleGuess.of(name, data.products),
            checked = true,
            checkedBy = null,
            source = ItemSource.Manual,
            productId = product?.id,
            recipeId = null,
            createdBy = null,
            createdAt = null,
        )
        val d = defaults(item, data, today)
        return PantryEntry(item, d.quantity ?: 1.0, d.unit, d.expiry, d.location, estimated = d.estimated)
    }

    /**
     * Unpacking in one tap (DESIGN 5.3): what the sheet would add as it opens, and what it would skip
     * ([skippedKeys], the names skipped before on this phone). Null when something needs a look first.
     */
    fun withoutAsking(
        items: List<GroceryItem>,
        data: PantryData,
        today: LocalDate,
        skippedKeys: Set<String>,
    ): Pair<List<PantryEntry>, List<GroceryItem>>? {
        val (skipped, added) = items.partition { it.nameKey in skippedKeys }
        val entries = added.map { item ->
            val d = defaults(item, data, today)
            if (!d.sure) return null
            PantryEntry(item, d.quantity!!, d.unit, d.expiry, d.location, estimated = d.estimated)
        }
        return entries to skipped
    }
}

/** Groups for the list screen: unchecked items by category (aisle), then the In cart section (DESIGN 5.3). */
data class GroceryView(val aisles: List<Pair<Category, List<GroceryItem>>>, val inCart: List<GroceryItem>)

object GroceryLayout {
    fun of(items: List<GroceryItem>): GroceryView {
        val (cart, toBuy) = items.partition { it.checked }
        val byTime = compareBy<GroceryItem, java.time.Instant?>(nullsLast()) {
            it.createdAt
        }.thenBy(NaturalOrder) { it.name }
        val aisles = toBuy.groupBy { it.category ?: Category.Other }.toSortedMap()
            .map { (category, list) -> category to list.sortedWith(byTime) }
        return GroceryView(aisles, cart.sortedWith(compareBy(NaturalOrder) { it.name }))
    }

    /** Pantry products and names already used on the list, for the quick-add suggestions. */
    fun suggestions(query: String, items: List<GroceryItem>, pantry: PantryData, limit: Int = 5): List<String> {
        val key = NameKey.of(query)
        if (key.isEmpty()) return emptyList()
        val names = (pantry.products.map { it.name } + items.map { it.name }).distinctBy { NameKey.of(it) }
        return names.filter { NameKey.of(it).contains(key) && NameKey.of(it) != key }
            .sortedBy { !NameKey.of(it).startsWith(key) }
            .take(limit)
    }
}

/** Grocery list rules (DESIGN 5.3). Plans go to the HouseholdWriter, together with pantry changes when needed. */
class GroceryService @Inject constructor(
    private val writer: HouseholdWriter,
    private val repository: GroceryRepository,
    private val pantry: PantryService,
) {
    /** The quick-add field. Links a matching pantry product, so the item gets its category (aisle). */
    suspend fun quickAdd(
        householdId: String,
        actor: Actor,
        listId: String,
        text: String,
        items: List<GroceryItem>,
        pantryData: PantryData,
        addAnyway: Boolean = false,
        listName: String? = null,
    ): QuickAddResult {
        val request = QuickAddParser.parse(text)
        require(request.name.isNotEmpty() && request.name.length <= GroceryRules.MAX_NAME_LENGTH) { "Invalid name" }
        val key = NameKey.of(request.name)
        if (!addAnyway) {
            items.firstOrNull {
                !it.checked && it.nameKey == key
            }?.let { return QuickAddResult.AlreadyOnList(it, request) }
        }
        val item = typedItem(writer.newId(), request, pantryData, actor.uid)
        writer.apply(
            householdId,
            actor,
            listOf(
                GroceryChange.CreateItem(listId, item),
                GroceryChange.LogEvent(writer.newId(), GroceryEventType.Added, item.name, listName),
            ),
        )
        return QuickAddResult.Added(Undo(listOf(GroceryChange.DeleteItem(listId, item.id, tombstone = true))))
    }

    /** Several items in one write (DESIGN 5.3), each as if typed in the quick-add field, on this list. */
    suspend fun addMany(
        householdId: String,
        actor: Actor,
        list: GroceryList,
        texts: List<String>,
        pantryData: PantryData,
    ): Undo? {
        val items = texts.map(QuickAddParser::parse).filter { it.name.isNotEmpty() }.map { request ->
            val name = request.name.take(GroceryRules.MAX_NAME_LENGTH).trim()
            typedItem(writer.newId(), request.copy(name = name), pantryData, actor.uid)
        }
        if (items.isEmpty()) return null
        val events = items.map { GroceryChange.LogEvent(writer.newId(), GroceryEventType.Added, it.name, list.name) }
        writer.apply(householdId, actor, items.map { GroceryChange.CreateItem(list.id, it) } + events)
        return Undo(items.map { GroceryChange.DeleteItem(list.id, it.id) })
    }

    private fun typedItem(id: String, request: QuickAdd, pantryData: PantryData, uid: String): GroceryItem {
        val key = NameKey.of(request.name)
        val product = pantryData.products.firstOrNull { it.nameKey == key }
        return GroceryItem(
            id = id,
            name = NameCase.title(product?.name ?: request.name),
            nameKey = key,
            quantity = request.quantity,
            unit = request.unit ?: product?.unit?.takeIf { request.quantity != null },
            note = request.note,
            // Typed names get a guessed aisle, so they sort into the store order (DESIGN 5.3).
            category = product?.category ?: AisleGuess.of(request.name, pantryData.products),
            checked = false,
            checkedBy = null,
            source = ItemSource.Manual,
            productId = product?.id,
            recipeId = null,
            createdBy = uid,
            createdAt = null,
        )
    }

    /** "Increase quantity" from the Already on the list prompt, offered only when [QuickAdd.canIncrease]. */
    suspend fun increase(householdId: String, actor: Actor, listId: String, existing: GroceryItem, request: QuickAdd) {
        require(request.canIncrease(existing)) { "Different units" }
        val delta = request.quantity ?: 1.0
        val change = if (existing.quantity == null) {
            val before = GroceryItemFields.of(existing)
            GroceryChange.UpdateItem(
                listId,
                existing.id,
                before,
                before.copy(quantity = 1.0 + delta, unit = existing.unit ?: request.unit),
            )
        } else {
            GroceryChange.AddToItem(listId, existing.id, delta)
        }
        writer.apply(householdId, actor, listOf(change))
    }

    /** Saves [list]'s learned store order (DESIGN 5.3). */
    suspend fun setAisleOrder(householdId: String, actor: Actor, list: GroceryList, order: List<Category>) =
        writer.apply(householdId, actor, listOf(GroceryChange.SetAisleOrder(list.id, order)))

    /** Resets [list]'s learned store order back to default, with Undo. */
    suspend fun resetAisleOrder(householdId: String, actor: Actor, list: GroceryList): Undo? {
        if (list.aisleOrder.isEmpty()) return null
        writer.apply(householdId, actor, listOf(GroceryChange.SetAisleOrder(list.id, emptyList())))
        return Undo(listOf(GroceryChange.SetAisleOrder(list.id, list.aisleOrder)))
    }

    /** Saves or clears [list]'s store geofence location for Auto In-Store Mode, with Undo. */
    suspend fun setStoreLocation(
        householdId: String,
        actor: Actor,
        list: GroceryList,
        location: StoreLocation?,
    ): Undo? {
        val clean = location?.copy(
            name = location.name.trim().capTo(StoreLocation.MAX_NAME_LENGTH),
            address = location.address.trim().take(120),
            radiusMeters = location.radiusMeters.coerceIn(
                StoreLocation.MIN_RADIUS_METERS,
                StoreLocation.MAX_RADIUS_METERS,
            ),
        )
        if (list.storeLocation == clean) return null
        writer.apply(householdId, actor, listOf(GroceryChange.SetStoreLocation(list.id, clean)))
        return Undo(listOf(GroceryChange.SetStoreLocation(list.id, list.storeLocation)))
    }

    /** Moves [item] from [fromListId] to [toListId] in one batch, with Undo. */
    suspend fun moveItem(
        householdId: String,
        actor: Actor,
        fromListId: String,
        toListId: String,
        item: GroceryItem,
    ): Undo? {
        if (fromListId == toListId) return null
        val copy = item.copy(id = writer.newId(), createdAt = null, pendingSync = false)
        writer.apply(
            householdId,
            actor,
            listOf(
                GroceryChange.CreateItem(toListId, copy),
                GroceryChange.DeleteItem(fromListId, item.id, tombstone = true),
            ),
        )
        return Undo(
            listOf(
                GroceryChange.DeleteItem(toListId, copy.id, tombstone = true),
                GroceryChange.RestoreItem(fromListId, item),
            ),
        )
    }

    /**
     * Checking off or unchecking. Not logged in Recent activity since after v1 (R15): the list shows who checked what,
     * and one shopping trip pushed everything else out of the card.
     */
    suspend fun setChecked(householdId: String, actor: Actor, listId: String, item: GroceryItem, checked: Boolean) =
        writer.apply(householdId, actor, listOf(GroceryChange.SetChecked(listId, item.id, checked)))

    suspend fun edit(
        householdId: String,
        actor: Actor,
        listId: String,
        item: GroceryItem,
        quantity: Double?,
        unit: QuantityUnit?,
        note: String?,
        category: Category?,
        name: String? = null,
        products: List<Product> = emptyList(),
    ) {
        // Only what the person changed from [item], the copy the sheet opened with, so another member's change to the
        // item meanwhile stays (after v1, DESIGN 9.4).
        val changes = mutableListOf<HouseholdChange>()
        val before = GroceryItemFields.of(item)
        val after = GroceryItemFields(quantity, unit, note?.trim()?.ifEmpty { null }, category)
        if (after != before) changes += GroceryChange.UpdateItem(listId, item.id, before, after)
        // Renaming (after v1, DESIGN 5.3) relinks the item to the product of its new name.
        val clean = name?.let(NameCase::of)?.take(GroceryRules.MAX_NAME_LENGTH)?.trim()
        if (!clean.isNullOrEmpty() && clean != item.name) {
            val key = NameKey.of(clean)
            val product = products.firstOrNull { it.nameKey == key }
            changes +=
                GroceryChange.RenameItem(listId, item.id, NameCase.title(product?.name ?: clean), key, product?.id)
        }
        if (changes.isNotEmpty()) writer.apply(householdId, actor, changes)
    }

    suspend fun delete(householdId: String, actor: Actor, listId: String, item: GroceryItem): Undo {
        writer.apply(householdId, actor, listOf(GroceryChange.DeleteItem(listId, item.id)))
        return Undo(listOf(GroceryChange.RestoreItem(listId, item)))
    }

    /** Clear checked removes everything in the cart. */
    suspend fun clearChecked(householdId: String, actor: Actor, listId: String, items: List<GroceryItem>): Undo? {
        val checked = items.filter { it.checked }
        if (checked.isEmpty()) return null
        writer.apply(householdId, actor, checked.map { GroceryChange.DeleteItem(listId, it.id) })
        return Undo(checked.map { GroceryChange.RestoreItem(listId, it) })
    }

    suspend fun createList(householdId: String, actor: Actor, name: String): String {
        val id = writer.newId()
        writer.apply(householdId, actor, listOf(GroceryChange.CreateList(GroceryList(id, cleanListName(name), false))))
        return id
    }

    suspend fun renameList(householdId: String, actor: Actor, list: GroceryList, name: String) =
        writer.apply(householdId, actor, listOf(GroceryChange.RenameList(list.id, cleanListName(name))))

    /**
     * Deletes a list and its items (no cascade in Firestore). The default list cannot be deleted. The list goes first:
     * the rules let a member delete items for real only once their list is gone, also in a later batch (DESIGN 8.5).
     */
    suspend fun deleteList(householdId: String, actor: Actor, list: GroceryList) {
        require(!list.isDefault) { "The default list cannot be deleted" }
        val items = repository.itemIds(householdId, list.id)
        writer.apply(
            householdId,
            actor,
            listOf(GroceryChange.DeleteList(list.id)) +
                items.map { GroceryChange.DeleteItem(list.id, it, tombstone = false) },
        )
    }

    /**
     * Done shopping (DESIGN 5.3): creates the stock batches (and any new products) for [entries], removes those
     * items and the [skipped] ones from the list, all in one batched write. Each entry adds to its item's linked
     * product while it exists (after v1, LOGIC-03). The Undo (LOGIC-10) removes what it added (new batches and
     * products as tombstones, amounts added to existing batches as increments) and puts the items back; null when
     * nothing was written.
     */
    suspend fun addToPantry(
        householdId: String,
        actor: Actor,
        listId: String,
        entries: List<PantryEntry>,
        skipped: List<GroceryItem>,
        pantryData: PantryData,
    ): Undo? {
        val changes = pantryChanges(entries, pantryData) { GroceryChange.DeleteItem(listId, it.id) } +
            skipped.map { GroceryChange.DeleteItem(listId, it.id) }
        if (changes.isEmpty()) return null
        writer.apply(householdId, actor, changes)
        val removed = entries.map { it.item } + skipped
        return Undo(pantry.undoAdditions(changes) + removed.map { GroceryChange.RestoreItem(listId, it) })
    }

    /** Several items straight into the pantry (DESIGN 5.2); [entries] come from [AddToPantryRules.typed]. */
    suspend fun addManyToPantry(
        householdId: String,
        actor: Actor,
        entries: List<PantryEntry>,
        pantryData: PantryData,
    ): Undo? {
        val changes = pantryChanges(entries, pantryData) { null }
        if (changes.isEmpty()) return null
        writer.apply(householdId, actor, changes)
        return Undo(pantry.undoAdditions(changes))
    }

    /** Adds each entry on top of the ones before it, with what [also] says for its item. */
    private fun pantryChanges(
        entries: List<PantryEntry>,
        pantryData: PantryData,
        also: (GroceryItem) -> HouseholdChange?,
    ): List<HouseholdChange> {
        var data = pantryData
        val changes = mutableListOf<HouseholdChange>()
        for (entry in entries) {
            val plan = pantry.planAdd(
                StockDraft(
                    name = entry.item.name,
                    quantity = entry.quantity,
                    unit = entry.unit,
                    expiryDate = entry.expiryDate,
                    dateType = entry.dateType,
                    estimated = entry.estimated,
                    location = entry.location,
                    category = entry.item.category ?: Category.Other,
                    minQuantity = null,
                    autoAddToGrocery = false,
                    buyQuantity = null,
                ),
                data,
                productId = entry.item.productId,
            )
            val learned = learnAlias(entry.item.aliasOf, plan)
            changes += learned.changes
            also(entry.item)?.let { changes += it }
            data = learned.after
        }
        return changes
    }

    /** Builds an atomic grocery-item creation + Undo for finishing or discarding a pantry batch. */
    fun quickAddBatchChanges(
        listId: String,
        actor: Actor,
        batch: StockBatch,
        product: Product?,
    ): Pair<List<HouseholdChange>, List<HouseholdChange>> {
        val id = writer.newId()
        val name = NameCase.title((product?.name ?: batch.productName).take(GroceryRules.MAX_NAME_LENGTH).trim())
        val quantity = product?.buyQuantity ?: product?.lastAddedQuantity
        val unit = if (quantity != null) (product?.unit ?: batch.unit) else null
        val item = GroceryItem(
            id = id,
            name = name,
            nameKey = NameKey.of(name),
            quantity = quantity,
            unit = unit,
            note = null,
            category = product?.category ?: batch.category,
            checked = false,
            checkedBy = null,
            source = ItemSource.Manual,
            productId = product?.id ?: batch.productId,
            recipeId = null,
            createdBy = actor.uid,
            createdAt = null,
        )
        return listOf(GroceryChange.CreateItem(listId, item)) to listOf(GroceryChange.DeleteItem(listId, id))
    }

    suspend fun undo(householdId: String, actor: Actor, undo: Undo) = writer.apply(householdId, actor, undo.changes)

    /**
     * A renamed recipe item teaches its product the recipe's name (DESIGN 5.5): a new product is created with it, an
     * existing one gets it added, unless it already has it, it is the product's own name, or the product is full.
     */
    private fun learnAlias(alias: String?, plan: AddPlan): AddPlan {
        if (alias.isNullOrEmpty()) return plan
        val created = plan.changes.filterIsInstance<PantryChange.CreateProduct>().firstOrNull()
        val product = plan.after.products.firstOrNull { it.id == plan.result.productId } ?: return plan
        if (alias == product.nameKey || alias in product.aliases || product.aliases.size >= PantryLimits.MAX_ALIASES) {
            return plan
        }
        val taught = product.copy(aliases = product.aliases + alias)
        val changes = if (created != null) {
            plan.changes.map { if (it == created) PantryChange.CreateProduct(taught) else it }
        } else {
            plan.changes + PantryChange.AddAlias(product.id, alias)
        }
        val after = plan.after.copy(products = plan.after.products.map { if (it.id == product.id) taught else it })
        return plan.copy(changes = changes, after = after)
    }

    private fun cleanListName(name: String): String {
        val clean = NameKey.clean(name)
        require(clean.isNotEmpty() && clean.length <= GroceryRules.MAX_LIST_NAME_LENGTH) { "Invalid list name" }
        return clean
    }
}
