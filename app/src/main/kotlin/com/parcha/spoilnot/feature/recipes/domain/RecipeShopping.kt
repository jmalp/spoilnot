package com.parcha.spoilnot.feature.recipes.domain

import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.Product
import kotlin.math.ceil

/**
 * What an ingredient is called on a grocery list (DESIGN 5.5, after v1): "1 extra-large onion, finely diced" is
 * bought as "Onion". Size, preparation and freshness words around the name are dropped, as is anything after a
 * comma, in parentheses, after "or" and phrases such as "to taste". So are the words for a portion ("8 slices
 * bacon"), for what it comes in ("1 bunch cilantro") and "juice of". Words that change what is bought (ground, whole,
 * frozen, baby, hot) stay.
 */
object ShoppingName {
    /** Size words, dropped only at the start ("large eggs"). */
    private val SIZE = setOf(
        "extra-large", "extra large", "x-large", "xl", "large", "medium", "small", "big", "jumbo", "heaping",
        "heaped", "level", "generous",
    )

    /** Preparation and freshness words, dropped at the start or the end ("onion finely chopped"). */
    private val PREP = setOf(
        "fresh", "freshly", "ripe", "chopped", "diced", "minced", "sliced", "grated", "shredded", "peeled", "crushed",
        "finely", "roughly", "coarsely", "thinly", "thickly", "cubed", "halved", "quartered", "mashed", "melted",
        "softened", "beaten", "toasted", "cooked", "uncooked", "drained", "rinsed", "trimmed", "pitted", "seeded",
        "deseeded", "deveined", "boneless", "skinless", "packed", "lightly", "firmly", "sifted", "room-temperature",
        "room temperature", "about", "approximately", "and", "extra-virgin", "extra virgin",
    )

    /** Portions, dropped at the start: what the recipe uses, which doesn't say how much to buy ("8 slices bacon"). */
    private val PORTION = setOf(
        "slice", "slices", "sprig", "sprigs", "stick", "sticks", "stalk", "stalks", "strips", "handful", "handfuls",
        "pinch", "pinches", "dash", "dashes", "splash", "drizzle", "sprinkle", "squeeze", "drops", "knob", "piece",
        "pieces", "wedge", "wedges", "leaves", "inch", "inches",
    )

    /** Portions that also come after the food ("8 bacon slices"); "bay leaves" and "cinnamon sticks" are the food. */
    private val PORTION_AFTER = setOf("slice", "slices", "sprig", "sprigs", "stalk", "stalks")

    /** What a food is sold in, dropped at the start; the count stays ("1 bunch cilantro" is one). */
    private val SOLD_IN = setOf(
        "bunch", "bunches", "head", "heads", "bulb", "bulbs", "ear", "ears", "can", "cans", "tin", "tins", "jar",
        "jars", "bottle", "bottles", "bag", "bags", "box", "boxes", "carton", "cartons", "tub", "tubs",
    )
    private val ARTICLE = setOf("a", "an", "of", "few", "half a", "half an")
    private val LEADING = SIZE + PREP + PORTION + SOLD_IN + ARTICLE

    /** "Juice and zest of 1 lemon" is bought as a lemon. */
    private val JUICE_OF =
        Regex("""^(?:the )?(?:juice|zest)(?: and (?:juice|zest))? (?:of|from) """, RegexOption.IGNORE_CASE)

    /** Bought once in a while, whatever the recipe's number: as the whole name or its last words. */
    private val NO_AMOUNT = setOf(
        "salt", "black pepper", "white pepper", "ground pepper", "cayenne", "paprika", "cumin", "cinnamon", "nutmeg",
        "allspice", "cardamom", "turmeric", "saffron", "oregano", "thyme", "rosemary", "marjoram", "seasoning",
        "peppercorns", "pepper flakes", "chili flakes", "chili powder", "garlic powder", "onion powder", "curry powder",
        "baking powder", "baking soda", "vanilla extract", "oil",
    )

    /** Phrases that end the name: "salt to taste", "parsley for garnish", "butter or margarine". */
    private val TAIL = Regex(
        """\s+(?:to taste|for (?:garnish|serving|the \w+)|as needed|if needed|optional|divided|plus more.*|or .*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val PARENS = Regex("""\([^)]*\)""")
    private val EDGE_PUNCTUATION = Regex("""^[\s,.;:*-]+|[\s,.;:*-]+$""")

    /** The grocery name for [name] (the parsed ingredient name, or the whole line when it has no quantity). */
    fun of(name: String): String {
        var text = NameKey.clean(NameKey.plainSpaces(name).replace(PARENS, " ").substringBefore(','))
        text = text.replace(TAIL, "").replace(EDGE_PUNCTUATION, "")
        text = juiceOf(text)?.let { it.substring(IngredientParser.quantity(it)?.end ?: 0) } ?: text
        var words = text.split(' ').filter { it.isNotEmpty() }
        words = dropLeading(words.map { it.trimStart('-') }.filter { it.isNotEmpty() }, LEADING)
        words = dropTrailing(words, PREP + PORTION_AFTER)
        val result = words.joinToString(" ").replace(EDGE_PUNCTUATION, "")
        val cleaned = result.ifEmpty { NameKey.clean(name) }
        return cleaned.replaceFirstChar { it.uppercaseChar() }
    }

    /**
     * How many to buy for [parsed] at [factor] times the recipe, always whole ("½ onion" is 1), or null when the line
     * doesn't say: a measure ("2 tbsp"), a portion ("8 slices") or a spice or oil, which is bought once in a while.
     */
    fun count(parsed: Ingredient, factor: Double): Double? {
        val line = parsed.name ?: parsed.raw
        val count = parsed.qty
            ?: juiceOf(NameKey.clean(line))?.let { IngredientParser.quantity(it)?.value }
            ?: return null
        if (parsed.unit !in COUNTED || (parsed.unit == null && (isPortion(line) || hasNoAmount(line)))) return null
        return ceil(count * factor - 1e-9)
    }

    /** Units counted as pieces: "2 cans tomatoes" is 2 of an item called tomatoes. */
    private val COUNTED = setOf("can", "package", null)

    private fun juiceOf(text: String): String? = JUICE_OF.find(text)?.let { text.substring(it.range.last + 1).trim() }

    private fun isPortion(line: String): Boolean {
        val words = NameKey.clean(line.replace(PARENS, " ").substringBefore(',')).lowercase()
            .split(' ').map { it.trimStart('-') }.filter { it.isNotEmpty() }
        val kept = dropLeading(words, LEADING)
        val end = dropTrailing(kept, PREP)
        return words.dropLast(kept.size).any { it in PORTION } || (end.size > 1 && end.last() in PORTION_AFTER)
    }

    private fun hasNoAmount(line: String): Boolean {
        val name = of(line).lowercase()
        return NO_AMOUNT.any { name == it || name.endsWith(" $it") }
    }

    private fun dropLeading(words: List<String>, drop: Set<String>): List<String> {
        var i = 0
        while (i < words.size - 1) {
            val two = if (i + 1 < words.size) "${words[i]} ${words[i + 1]}".lowercase() else null
            i += when {
                two != null && two in drop && i + 2 < words.size -> 2
                words[i].lowercase() in drop -> 1
                else -> return words.drop(i)
            }
        }
        return words.drop(i)
    }

    private fun dropTrailing(words: List<String>, drop: Set<String>): List<String> {
        var end = words.size
        while (end > 1 && words[end - 1].lowercase() in drop) end--
        return words.take(end)
    }
}

/**
 * Finds the household product a recipe ingredient means (DESIGN 5.5, after v1), in stock or not, so the grocery
 * item uses its name, unit and category, and Add to pantry adds to it instead of creating a near-duplicate. Names
 * the household taught a product ([Product.aliases], from Change) come first. Otherwise words are compared singular,
 * and a product matches when its words are all in the ingredient with at most one more ("Black pepper" for "ground
 * black pepper"); the most shared words win. A product with more words than the ingredient never matches: "Green
 * onions" is not "onion".
 */
object ProductLink {
    /**
     * The household's products with their words worked out once, for linking many ingredients (Use it up, I cooked
     * this) without splitting every product name again for each line (after v1).
     */
    class Index(products: List<Product>) {
        internal val byKey: Map<String, Product> = buildMap { products.forEach { putIfAbsent(it.nameKey, it) } }
        internal val aliases: List<Pair<Product, List<Pair<String, Set<String>>>>> = products
            .filter { it.aliases.isNotEmpty() }
            .map { p -> p to p.aliases.map { it to PantryMatch.words(it) } }
        internal val words: Map<Product, Set<String>> =
            products.associateWith { PantryMatch.words(it.nameKey) }.filterValues { it.isNotEmpty() }

        /** Every word that could link an ingredient to [product]: its name's and its aliases'. */
        fun linkWords(product: Product): Set<String> =
            words[product].orEmpty() + product.aliases.flatMap { PantryMatch.words(it) }
    }

    fun find(name: String, products: List<Product>): Product? = find(name, Index(products))

    fun find(name: String, index: Index, wanted: Set<String> = PantryMatch.words(name)): Product? {
        val key = NameKey.of(name)
        index.byKey[key]?.let { return it }
        if (wanted.isEmpty()) return null
        // A name someone taught a product, by renaming a recipe item, wins over a word match.
        index.aliases.firstOrNull { (_, aliases) -> aliases.any { (alias, w) -> alias == key || w == wanted } }
            ?.let { return it.first }
        val contained = index.words.filter { (_, w) -> wanted.containsAll(w) && wanted.size - w.size <= 1 }
        return if (contained.isEmpty()) null else contained.best(PantryMatch.wordList(name))
    }

    private fun Map<Product, Set<String>>.best(ordered: List<String>): Product = entries.sortedWith(
        compareByDescending<Map.Entry<Product, Set<String>>> { it.value.size }
            // Head noun tie-break: in English ("flour tortillas"), the trailing noun identifies the item.
            .thenByDescending { entry -> entry.value.maxOfOrNull { ordered.lastIndexOf(it) } ?: -1 }
            .thenBy { it.key.nameKey },
    ).first().key
}
