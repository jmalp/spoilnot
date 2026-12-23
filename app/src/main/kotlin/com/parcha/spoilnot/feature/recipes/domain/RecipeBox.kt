package com.parcha.spoilnot.feature.recipes.domain

import com.parcha.spoilnot.feature.pantry.domain.ExpiryStatus
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.NaturalOrder
import com.parcha.spoilnot.feature.pantry.domain.NeedsAttention
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.Product
import java.time.Instant
import java.time.LocalDate

sealed interface RecipeFilter {
    data object All : RecipeFilter

    data object Favorites : RecipeFilter

    data object ReadyToCook : RecipeFilter

    data object UsesExpiring : RecipeFilter

    data class Tag(val tag: String) : RecipeFilter
}

/**
 * How well a recipe's ingredients match what is currently usable in the pantry. [expiring] names the products it would
 * use up, the one that expires first at the start.
 */
data class RecipeStockMatch(val matched: Int, val total: Int, val expiring: List<String> = emptyList()) {
    val missing: Int get() = (total - matched).coerceAtLeast(0)
    val percent: Int get() = if (total == 0) 0 else (matched * 100) / total
    val ready: Boolean get() = total > 0 && missing == 0
}

enum class RecipeSort { Recent, AToZ }

data class RecipeQuery(
    val search: String = "",
    val filter: RecipeFilter = RecipeFilter.All,
    val sort: RecipeSort = RecipeSort.Recent,
)

/** The recipe box list (DESIGN 5.5): search by title, ingredient and tag; All, Favorites, stock and tag chips; sort. */
object RecipeBox {
    /** Computes pantry stock coverage for every recipe in [recipes] against usable (non-expired) stock in [pantry]. */
    fun stockMatches(recipes: List<Recipe>, pantry: PantryData, today: LocalDate): Map<String, RecipeStockMatch> {
        val usableIds = HashSet<String>()
        val expiringOn = HashMap<String, LocalDate>()
        for (b in pantry.batches) {
            if (b.quantity <= 0) continue
            val expiry = b.expiryDate
            if (expiry != null && expiry.isBefore(today)) continue
            usableIds += b.productId
            if (expiry != null && NeedsAttention.usable(ExpiryStatus.of(expiry, today))) {
                expiringOn.merge(b.productId, expiry, ::minOf)
            }
        }
        if (usableIds.isEmpty()) {
            return recipes.associate { it.id to RecipeStockMatch(0, it.content.ingredients.size) }
        }
        // Precompute stemmed word sets for each usable product's name and aliases once across the box.
        val usableProducts = pantry.products.mapNotNull { p ->
            if (p.id !in usableIds) return@mapNotNull null
            val keys = buildList {
                add(PantryMatch.words(p.nameKey))
                for (a in p.aliases) add(PantryMatch.words(a))
            }.filter { it.isNotEmpty() }
            if (keys.isEmpty()) null else p.id to keys
        }
        val names = pantry.products.associate { it.id to it.name }
        return recipes.associate { recipe ->
            val ingredients = recipe.content.ingredients
            var matched = 0
            val matchedExpiring = HashSet<String>()
            for (ing in ingredients) {
                val lineWords = PantryMatch.words(ing.raw)
                if (lineWords.isEmpty()) continue
                var bestProductId: String? = null
                var bestSize = 0
                for ((pid, keySets) in usableProducts) {
                    for (w in keySets) {
                        if (w.size > bestSize && lineWords.containsAll(w)) {
                            bestProductId = pid
                            bestSize = w.size
                        }
                    }
                }
                if (bestProductId != null) {
                    matched++
                    if (bestProductId in expiringOn) matchedExpiring += bestProductId
                }
            }
            recipe.id to RecipeStockMatch(
                matched,
                ingredients.size,
                matchedExpiring.sortedBy { expiringOn.getValue(it) }.map { names.getValue(it) },
            )
        }
    }

    fun list(
        recipes: List<Recipe>,
        query: RecipeQuery,
        matches: Map<String, RecipeStockMatch> = emptyMap(),
    ): List<Recipe> {
        val search = NameKey.of(query.search)
        val filtered = recipes.filter { recipe ->
            val chip = when (val f = query.filter) {
                RecipeFilter.All -> true
                RecipeFilter.Favorites -> recipe.favorite
                RecipeFilter.ReadyToCook -> matches[recipe.id]?.let { it.total > 0 && it.matched > 0 } == true
                RecipeFilter.UsesExpiring -> !matches[recipe.id]?.expiring.isNullOrEmpty()
                is RecipeFilter.Tag -> recipe.content.tags.any { NameKey.of(it) == NameKey.of(f.tag) }
            }
            chip && (search.isEmpty() || matches(recipe, search))
        }
        return when (query.filter) {
            RecipeFilter.ReadyToCook -> filtered.sortedWith(
                compareByDescending<Recipe> { matches[it.id]?.percent ?: 0 }
                    .thenBy { matches[it.id]?.missing ?: Int.MAX_VALUE }
                    .thenBy(NaturalOrder) { it.title },
            )

            RecipeFilter.UsesExpiring -> filtered.sortedWith(
                compareByDescending<Recipe> { matches[it.id]?.expiring?.size ?: 0 }
                    .thenByDescending { matches[it.id]?.percent ?: 0 }
                    .thenBy { matches[it.id]?.missing ?: Int.MAX_VALUE }
                    .thenBy(NaturalOrder) { it.title },
            )

            else -> when (query.sort) {
                RecipeSort.Recent -> filtered.sortedWith(
                    compareByDescending<Recipe, Instant?>(nullsLast()) { it.createdAt }
                        .thenBy(NaturalOrder) { it.title },
                )

                RecipeSort.AToZ -> filtered.sortedWith(compareBy(NaturalOrder) { it.title })
            }
        }
    }

    /** User tags for the chips, the most used first. */
    fun tags(recipes: List<Recipe>): List<String> = recipes
        .flatMap { it.content.tags }
        .groupBy { NameKey.of(it) }
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, List<String>>> { it.value.size }.thenBy { it.key })
        .map { it.value.first() }

    /** The recipe already saved from the same page, for "Already saved" (DESIGN 5.5). */
    fun duplicateOf(sourceUrl: String?, recipes: List<Recipe>): Recipe? {
        val key = SourceUrl.sameKey(sourceUrl) ?: return null
        return recipes.firstOrNull { SourceUrl.sameKey(it.content.sourceUrl) == key }
    }

    private fun matches(recipe: Recipe, search: String): Boolean {
        val c = recipe.content
        return NameKey.of(c.title).contains(search) ||
            c.tags.any { NameKey.of(it).contains(search) } ||
            c.ingredients.any { NameKey.of(it.raw).contains(search) }
    }
}

/**
 * "Probably in pantry" (DESIGN 11.5): a product matches an ingredient when every word of its nameKey,
 * singularized, appears in the ingredient line. Only a hint; the user decides.
 */
object PantryMatch {
    private val WORD = Regex("""[^\p{L}\p{N}]+""")

    /** A grade of olive oil, not a different thing to buy (after v1, LOGIC-16): "extra-virgin olive oil" is olive oil. */
    private val GRADE = Regex("""(?<![\p{L}\p{N}])extra[- ]virgin(?![\p{L}\p{N}])""")
    private const val VOWELS = "aeiou"

    fun singular(word: String): String = when {
        word.length <= 3 -> word

        word.endsWith("ies") -> word.dropLast(3) + "y"

        word.endsWith("oes") -> word.dropLast(2)

        word.endsWith("ches") || word.endsWith("shes") || word.endsWith("sses") || word.endsWith("xes") ->
            word.dropLast(2)

        word.endsWith("ss") || word.endsWith("us") || word.endsWith("is") -> word

        word.endsWith("s") -> word.dropLast(1)

        else -> word
    }

    /**
     * The form words are compared in (after v1, LOGIC-16), so both singulars of a plural meet: "cookies" (cooky or
     * cookie), "cookie", "chilies" and "chili" all become "cooki"/"chili"; "leaves" and "leaf", "knives" and "knife",
     * "olives" and "olive" become "leav", "kniv" and "oliv". Not a word to show anyone.
     */
    fun stem(word: String): String {
        val w = singular(word)
        return when {
            w.endsWith("ie") -> w.dropLast(1)
            w.length >= 2 && w.endsWith("y") && w[w.length - 2] !in VOWELS -> w.dropLast(1) + "i"
            w.length > 3 && w.endsWith("fe") -> w.dropLast(2) + "v"
            w.length > 3 && w.endsWith("ve") -> w.dropLast(1)
            w.length > 3 && w.endsWith("f") -> w.dropLast(1) + "v"
            else -> w
        }
    }

    fun wordList(text: String): List<String> =
        NameKey.of(text).replace(GRADE, " ").split(WORD).filter { it.isNotEmpty() }.map { stem(it) }

    fun words(text: String): Set<String> = wordList(text).toSet()

    fun matches(nameKey: String, line: String): Boolean {
        val product = words(nameKey)
        return product.isNotEmpty() && words(line).containsAll(product)
    }

    /**
     * The in-stock product that best matches [line] (checking both product names and learned aliases, picking the most
     * matched words, then the trailing head noun). When [today] is given, expired-only batches are ignored.
     */
    fun productFor(line: String, pantry: PantryData, today: LocalDate? = null): Product? {
        val inStock = pantry.batches
            .filter { it.quantity > 0 && (today == null || it.expiryDate == null || !it.expiryDate.isBefore(today)) }
            .map { it.productId }
            .toSet()
        val ordered = wordList(line)
        val lineWords = ordered.toSet()
        var best: Product? = null
        var bestSize = 0
        var bestTail = -1
        for (p in pantry.products) {
            if (p.id !in inStock) continue
            val keys = buildList {
                add(p.nameKey)
                addAll(p.aliases)
            }
            for (k in keys) {
                val w = words(k)
                if (w.isEmpty() || !lineWords.containsAll(w)) continue
                val tail = w.maxOfOrNull { ordered.lastIndexOf(it) } ?: -1
                if (w.size > bestSize || (w.size == bestSize && tail > bestTail)) {
                    best = p
                    bestSize = w.size
                    bestTail = tail
                }
            }
        }
        return best
    }
}

/**
 * The editor's one-per-line text (DESIGN 5.5 Create manually). A line ending in a colon, such as "For the sauce:",
 * starts a group for the lines after it.
 */
object RecipeLines {
    private const val MAX_GROUP = 80

    fun ingredientsToText(ingredients: List<Ingredient>): String = toText(ingredients.map { it.group to it.raw })

    fun stepsToText(steps: List<Step>): String = toText(steps.map { it.group to it.text })

    fun ingredients(text: String): List<Ingredient> = grouped(text, RecipeLimits.INGREDIENT)
        .take(RecipeLimits.MAX_INGREDIENTS)
        .map { (group, line) -> IngredientParser.parse(line, group) }

    fun steps(text: String): List<Step> = grouped(text, RecipeLimits.STEP)
        .take(RecipeLimits.MAX_STEPS)
        .map { (group, line) -> Step(line, group) }

    fun tags(text: String): List<String> = RecipeText.tags(listOf(text))

    private fun toText(lines: List<Pair<String?, String>>): String {
        val out = mutableListOf<String>()
        var group: String? = null
        for ((g, line) in lines) {
            if (g != group && g != null) out += "$g:"
            group = g
            out += line
        }
        return out.joinToString("\n")
    }

    private fun grouped(text: String, limit: Int): List<Pair<String?, String>> {
        var group: String? = null
        val out = mutableListOf<Pair<String?, String>>()
        for (raw in text.lines()) {
            val line = RecipeText.clean(raw, limit) ?: continue
            if (line.endsWith(':') && line.length <= MAX_GROUP) {
                group = line.dropLast(1).trim().ifEmpty { null }
            } else {
                out += group to line
            }
        }
        return out
    }
}
