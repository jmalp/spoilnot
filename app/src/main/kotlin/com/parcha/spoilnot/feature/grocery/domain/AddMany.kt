package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.pantry.domain.Amounts
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import java.io.Serializable

/** A line of the "Add several items" sheet (DESIGN 5.3), written as in the quick-add field: "2 lb chicken". */
data class ManyLine(val text: String, val unsure: Boolean = false) : Serializable {
    val key: String get() = NameKey.of(QuickAddParser.parse(text).name)
}

/** Several items at once, spoken, typed or pasted (DESIGN 5.3). [products] below are the household's own names. */
object AddMany {
    /** Longer than any list someone types; the field stops here. */
    const val MAX_TEXT_LENGTH = 2_000
    private val AND = Regex("""\sand\s""", RegexOption.IGNORE_CASE)

    /** Whether text typed in the quick-add field is several items: it has commas or lines. */
    fun isMany(text: String): Boolean = SharedGroceryText.parse(text).size > 1

    fun spoken(text: String, products: List<String>): List<ManyLine> = SpokenItems.parse(text, products).map { item ->
        val amount = item.quantity?.let(Amounts::format)
        ManyLine(listOfNotNull(amount, item.unit?.wire, item.name).joinToString(" "), item.unsure)
    }

    /** Typed or pasted: one item for each comma or line; without them, read as if it were spoken. */
    fun typed(text: String, products: List<String>): List<ManyLine> {
        val parts = SharedGroceryText.parse(text)
        if (parts.size <= 1) return spoken(text, products)
        val known = products.mapTo(HashSet(), NameKey::of)
        return parts.flatMap { part ->
            if (AND.containsMatchIn(part) &&
                NameKey.of(part) !in known
            ) {
                spoken(part, products)
            } else {
                listOf(ManyLine(part))
            }
        }
    }

    /** [lines] and then [more]; an item already there keeps its place and takes the new amount, if one was given. */
    fun merge(lines: List<ManyLine>, more: List<ManyLine>): List<ManyLine> = more.fold(lines) { all, line ->
        val at = all.indexOfFirst { it.key == line.key }
        when {
            at < 0 -> all + line
            QuickAddParser.parse(line.text).quantity == null -> all
            else -> all.toMutableList().also { it[at] = line }
        }
    }
}
