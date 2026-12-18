package com.parcha.spoilnot.feature.pantry.domain

import java.time.LocalDate

/**
 * Learning shelf life (DESIGN 5.2): a product's typical shelf life is the median of (expiry date minus date
 * added) over its last 5 batches, tracked both overall and per storage location, with conservative category+location
 * cold-start defaults (after v1).
 */
object ShelfLife {
    const val WINDOW = 5
    const val MAX_DAYS = 3650

    /** The new list of recent shelf lives after a batch added on [added] with [expiry]. */
    fun record(recent: List<Int>, added: LocalDate, expiry: LocalDate?): List<Int> {
        if (expiry == null) return recent
        val days = ExpiryStatus.daysUntil(expiry, added)
        if (days < 0 || days > MAX_DAYS) return recent
        return (recent + days.toInt()).takeLast(WINDOW)
    }

    /** Records [expiry] under [location], keeping the last [WINDOW] shelf lives for that location. */
    fun recordByLocation(
        byLocation: Map<Location, List<Int>>,
        location: Location,
        added: LocalDate,
        expiry: LocalDate?,
    ): Map<Location, List<Int>> {
        if (expiry == null || !location.isBuiltIn) return byLocation
        val days = ExpiryStatus.daysUntil(expiry, added)
        if (days < 0 || days > MAX_DAYS) return byLocation
        val updated = (byLocation[location].orEmpty() + days.toInt()).takeLast(WINDOW)
        return byLocation + (location to updated)
    }

    /** Median, rounding the mean of the two middle values half up for an even count. Null when empty. */
    fun median(values: List<Int>): Int? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid] + 1) / 2
    }

    /** Conservative built-in cold-start shelf life in days for a (category, location) pair, or null when open-ended. */
    fun defaultDays(category: Category, location: Location): Int? = when (location) {
        Location.Freezer -> 90

        Location.Pantry -> when (category) {
            Category.PantryStaples -> 180
            Category.Snacks -> 60
            Category.Bakery -> 5
            Category.Drinks -> 90
            Category.Produce -> 7
            else -> null
        }

        Location.Fridge -> when (category) {
            Category.MeatFish -> 3
            Category.Cooked -> 4
            Category.Produce, Category.Dairy, Category.Bakery -> 7
            Category.Drinks, Category.Snacks -> 14
            Category.PantryStaples -> 30
            else -> null
        }

        Location.Other -> null

        else -> null
    }

    /** Best learned shelf life for [product] in [location], preferring location-specific history. */
    fun suggestDays(product: Product?, location: Location): Int? {
        if (product == null) return null
        val locMedian = product.shelfLifeByLocation[location]?.let(::median)
        if (locMedian != null) return locMedian
        if (location == Location.Freezer && product.defaultLocation != Location.Freezer) return 90
        return product.typicalShelfLifeDays
    }

    /** Suggested expiry date when freezing or thawing a batch; null when no special change applies. */
    fun moveSuggestedExpiry(from: Location, to: Location, today: LocalDate): LocalDate? = when {
        from != Location.Freezer && to == Location.Freezer -> today.plusMonths(3)
        from == Location.Freezer && to == Location.Fridge -> today.plusDays(3)
        else -> null
    }

    /** The pre-filled expiry date for a new batch, or null when nothing is known. */
    fun suggestExpiry(typicalDays: Int?, today: LocalDate): LocalDate? =
        typicalDays?.let { today.plusDays(it.toLong()) }
}
