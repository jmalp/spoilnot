package com.parcha.spoilnot.feature.pantry.domain

import java.time.LocalDate

/**
 * Automatic expiry adjustment when moving a batch between Fridge and Freezer:
 * - Freezing (`non-Freezer -> Freezer`): extends expiry to at least [FREEZE_DAYS] (+90 days) from [today].
 * - Thawing (`Freezer -> Fridge`): tightens expiry to at most [THAW_DAYS] (+3 days) from [today] so thawed stock
 *   never sits forgotten in the fridge.
 */
object AutoExpiry {
    const val FREEZE_DAYS = 90L
    const val THAW_DAYS = 3L

    enum class Adjustment { ExtendedFreeze, TightenedThaw, Unchanged }

    data class Result(val expiryDate: LocalDate?, val adjustment: Adjustment)

    fun forMove(batch: StockBatch, target: Location, today: LocalDate, enabled: Boolean = true): Result {
        if (!enabled || batch.location == target) return Result(batch.expiryDate, Adjustment.Unchanged)
        return when {
            target == Location.Freezer && batch.location != Location.Freezer -> {
                val frozen = today.plusDays(FREEZE_DAYS)
                val next = batch.expiryDate?.let { maxOf(it, frozen) } ?: frozen
                val adj = if (next != batch.expiryDate) Adjustment.ExtendedFreeze else Adjustment.Unchanged
                Result(next, adj)
            }

            batch.location == Location.Freezer && target == Location.Fridge -> {
                val thawed = today.plusDays(THAW_DAYS)
                val next = batch.expiryDate?.let { minOf(it, thawed) } ?: thawed
                val adj = if (next != batch.expiryDate) Adjustment.TightenedThaw else Adjustment.Unchanged
                Result(next, adj)
            }

            else -> Result(batch.expiryDate, Adjustment.Unchanged)
        }
    }
}
