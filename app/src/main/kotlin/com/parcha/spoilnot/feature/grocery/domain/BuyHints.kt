package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import java.time.LocalDate

/** What is worth knowing before buying a food (DESIGN 5.3): [have] at home, and on how many days it was thrown away. */
data class BuyHint(val have: Double?, val unit: QuantityUnit, val thrown: Int?)

object BuyHints {
    /** "Lately". */
    const val LATELY_DAYS = 60L

    /** Thrown away on this many days lately, it is worth buying less. */
    const val OFTEN = 3

    fun of(name: String, data: PantryData, today: LocalDate): BuyHint? {
        val key = NameKey.of(name)
        val product = data.products.firstOrNull { it.nameKey == key }
            ?: data.products.firstOrNull { key in it.aliases }
            ?: return null
        val have = data.batches
            .filter { it.productId == product.id && it.quantity > 0 && it.expiryDate?.isBefore(today) != true }
            .sumOf { it.quantity }
        val thrown = product.thrownOn.distinct().count { it > today.minusDays(LATELY_DAYS) && it <= today }
        if (have <= 0 && thrown < OFTEN) return null
        return BuyHint(have.takeIf { it > 0 }, product.unit, thrown.takeIf { it >= OFTEN })
    }
}
