package com.parcha.spoilnot.feature.pantry.domain

import java.time.Instant
import java.time.LocalDate

/**
 * Where a batch is stored. [wire] is the stored value (DESIGN 8.2): one of the four built-ins (`fridge`, `freezer`,
 * `pantry`, `other`) or a household-defined custom location name (up to 30 chars, stored verbatim).
 */
data class Location(val wire: String) : Comparable<Location> {
    val isBuiltIn: Boolean get() = this in entries

    /** Stable test-tag name: PascalCase for built-ins (`Fridge`, `Freezer`, `Pantry`, `Other`), verbatim for custom. */
    val name: String
        get() = when (this) {
            Fridge -> "Fridge"
            Freezer -> "Freezer"
            Pantry -> "Pantry"
            Other -> "Other"
            else -> wire
        }

    override fun compareTo(other: Location): Int {
        val a = entries.indexOf(this)
        val b = entries.indexOf(other)
        return when {
            a >= 0 && b >= 0 -> a.compareTo(b)
            a >= 0 -> -1
            b >= 0 -> 1
            else -> NaturalOrder.compare(this.wire, other.wire)
        }
    }

    companion object {
        val Fridge = Location("fridge")
        val Freezer = Location("freezer")
        val Pantry = Location("pantry")
        val Other = Location("other")

        /** The four built-in storage locations in display order. */
        val entries: List<Location> = listOf(Fridge, Freezer, Pantry, Other)

        fun fromWire(value: String?): Location {
            val clean = value?.trim().orEmpty()
            if (clean.isEmpty()) return Other
            return entries.firstOrNull { it.wire == clean }
                ?: Location(clean.take(40))
        }

        fun custom(name: String): Location = fromWire(name)

        /** Built-ins followed by any household custom locations. */
        fun all(customLocations: List<String>): List<Location> =
            entries + customLocations.map(::custom).filterNot { it.isBuiltIn }.distinct()
    }
}

enum class Category(val wire: String) {
    Produce("produce"),
    Dairy("dairy"),
    MeatFish("meat_fish"),
    Bakery("bakery"),
    Frozen("frozen"),
    PantryStaples("pantry_staples"),
    Drinks("drinks"),
    Snacks("snacks"),

    /** Leftovers and cooked dishes (beta feedback). */
    Cooked("cooked"),
    Other("other"),
    ;

    /** Sensible default storage location for a new product in this category (after v1). */
    fun defaultLocation(): Location = when (this) {
        Frozen -> Location.Freezer
        PantryStaples, Bakery, Snacks -> Location.Pantry
        Produce, Dairy, MeatFish, Drinks, Cooked, Other -> Location.Fridge
    }

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value } ?: Other
    }
}

/** No conversion between units in v1 (DESIGN 2). */
enum class QuantityUnit(val wire: String) {
    Pieces("pcs"),
    Grams("g"),
    Kilograms("kg"),
    Ounces("oz"),
    Pounds("lb"),
    Milliliters("ml"),
    Liters("l"),
    FluidOunces("fl_oz"),
    ;

    /** Unit-aware stepper and quick-use delta (after v1). */
    fun stepDelta(): Double = when (this) {
        Grams -> 50.0
        Milliliters -> 100.0
        Kilograms, Liters -> 0.25
        Pounds -> 0.5
        Pieces, Ounces, FluidOunces -> 1.0
    }

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value } ?: Pieces

        /** The unit menu: pieces first, then the preferred system (Settings > Appearance), then the other. */
        fun menu(imperialFirst: Boolean): List<QuantityUnit> {
            val metric = listOf(Grams, Kilograms, Milliliters, Liters)
            val imperial = listOf(Ounces, Pounds, FluidOunces)
            return listOf(Pieces) + if (imperialFirst) imperial + metric else metric + imperial
        }
    }
}

/** Use by is a safety date; best before is a quality date. Changes the warning wording (DESIGN 5.2). */
enum class DateType(val wire: String) {
    UseBy("use_by"),
    BestBefore("best_before"),
    ;

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value } ?: UseBy
    }
}

/** households/{hid}/products/{id}: a kind of food (DESIGN 8.2). */
data class Product(
    val id: String,
    val name: String,
    val nameKey: String,
    val category: Category,
    val defaultLocation: Location,
    val unit: QuantityUnit,
    /** Keep at least. */
    val minQuantity: Double?,
    val autoAddToGrocery: Boolean,
    val buyQuantity: Double?,
    val restockArmed: Boolean,
    val typicalShelfLifeDays: Int?,
    /** Shelf lives of the most recent batches, newest last (deviation, see docs/DECISIONS.md). */
    val recentShelfLifeDays: List<Int>,
    val createdAt: Instant?,
    /** Recent shelf lives grouped by storage location (after v1). */
    val shelfLifeByLocation: Map<Location, List<Int>> = emptyMap(),
    /** How much was added the last time, in [unit]: the usual amount for recipe grocery items (after v1). */
    val lastAddedQuantity: Double? = null,
    /**
     * Other names this product goes by in recipes, as name keys, learned when someone renames a recipe grocery item
     * to this product (after v1, DESIGN 5.5). At most [PantryLimits.MAX_ALIASES].
     */
    val aliases: List<String> = emptyList(),
    /** How many days it keeps once opened, as last chosen in Mark opened (after v1, DESIGN 5.2). */
    val openedShelfLifeDays: Int? = null,
    /** Optional grocery list ID that restock / quick-add targets instead of the default list. */
    val preferredListId: String? = null,
    /** How many batches of this product have been thrown away (for repeat-waste insights). */
    val thrownCount: Int = 0,
    /** How many batches of this product were rescued within 3 days of expiring (for top-rescued insights). */
    val rescuedCount: Int = 0,
    /** The days some of it was thrown away (DESIGN 5.3, "Buy less?"). */
    val thrownOn: List<LocalDate> = emptyList(),
    /** Always at home, such as salt: recipes leave it unticked (DESIGN 5.5). */
    val alwaysHave: Boolean = false,
    /** Who wrote it last (DESIGN 8.1); the Edit window names them (after v1, 9.2). */
    val updatedBy: String? = null,
) {
    val isStaple: Boolean get() = minQuantity != null
}

/** households/{hid}/stock/{id}: one purchase with one date and one location (DESIGN 8.2). */
data class StockBatch(
    val id: String,
    val productId: String,
    val productName: String,
    val unit: QuantityUnit,
    val category: Category,
    val quantity: Double,
    val expiryDate: LocalDate?,
    val dateType: DateType,
    val location: Location,
    val createdAt: Instant?,
    /** True while a local change has not reached the server (DESIGN 6.7 pending-sync icon). */
    val pendingSync: Boolean = false,
    /** When it was opened (after v1, DESIGN 5.2); null while sealed. */
    val openedOn: LocalDate? = null,
    /** [expiryDate] is the app's estimate, not a date someone set (DESIGN 5.3). */
    val estimated: Boolean = false,
    /** Who wrote it last (DESIGN 8.1); the Edit window names them (after v1, 9.2). */
    val updatedBy: String? = null,
)

/** What a person enters in the Add item sheet. */
data class StockDraft(
    val name: String,
    val quantity: Double,
    val unit: QuantityUnit,
    val expiryDate: LocalDate?,
    val dateType: DateType,
    val location: Location,
    val category: Category,
    val minQuantity: Double?,
    val autoAddToGrocery: Boolean,
    val buyQuantity: Double?,
    val preferredListId: String? = null,
    /** [expiryDate] is an estimate: it is marked as one, and nothing is learned from it (DESIGN 5.2). */
    val estimated: Boolean = false,
)

/**
 * A batch's own fields that an edit or the Move action sets. The quantity is not one of them: it only ever changes
 * by an increment (after v1, DESIGN 9.3).
 */
data class BatchEdit(
    val expiryDate: LocalDate?,
    val dateType: DateType,
    val location: Location,
    val estimated: Boolean = false,
) {
    /** With [date], which is no longer an estimate once it changes. */
    fun dated(date: LocalDate?) = copy(expiryDate = date, estimated = estimated && date == expiryDate)

    companion object {
        fun of(batch: StockBatch) = BatchEdit(batch.expiryDate, batch.dateType, batch.location, batch.estimated)
    }
}

/**
 * The Edit window (beta feedback): one purchase and its product together. Keep at least and Buy quantity only exist
 * with Add to grocery list automatically on.
 */
data class ItemEdit(
    val name: String,
    val quantity: Double,
    val unit: QuantityUnit,
    val category: Category,
    val expiryDate: LocalDate?,
    val location: Location,
    val autoAddToGrocery: Boolean,
    val minQuantity: Double?,
    val buyQuantity: Double?,
    val preferredListId: String? = null,
    val alwaysHave: Boolean = false,
) {
    companion object {
        /** What the Edit window shows for [batch] and its [product], as the form would hand it back unchanged. */
        fun of(batch: StockBatch, product: Product?): ItemEdit {
            val autoAdd = product?.autoAddToGrocery == true
            return ItemEdit(
                name = product?.name ?: batch.productName,
                quantity = batch.quantity,
                unit = product?.unit ?: batch.unit,
                category = product?.category ?: batch.category,
                expiryDate = batch.expiryDate,
                location = batch.location,
                autoAddToGrocery = autoAdd,
                minQuantity = product?.minQuantity?.takeIf { autoAdd },
                buyQuantity = product?.buyQuantity?.takeIf { autoAdd },
                preferredListId = product?.preferredListId,
                alwaysHave = product?.alwaysHave == true,
            )
        }
    }
}

enum class DiscardReason(val wire: String) {
    Expired("expired"),
    Spoiled("spoiled"),
    DidNotLike("didnt_like"),
    Other("other"),
    ;

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value }
    }
}

/** A pantry event in the activity log (DESIGN 5.6), as shown in product history. */
data class PantryEvent(
    val id: String,
    val type: Type,
    val actorName: String,
    val quantity: Double?,
    val reason: DiscardReason?,
    val createdAt: Instant?,
) {
    enum class Type { Added, Discarded }
}

object PantryLimits {
    /** The longest "use within" for Mark opened (DESIGN 5.2); the rules allow this. */
    const val MAX_OPENED_DAYS = 365

    /** Recipe names remembered per product (DESIGN 5.5); the rules allow this many. */
    const val MAX_ALIASES = 30

    const val MAX_NAME_LENGTH = 80
}
