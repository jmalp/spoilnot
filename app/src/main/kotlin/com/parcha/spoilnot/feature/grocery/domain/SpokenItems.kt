package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.recipes.domain.PantryMatch

/** [unsure]: they said "maybe" or the like, so it is shown but not chosen. */
data class SpokenItem(val name: String, val quantity: Double?, val unit: QuantityUnit?, val unsure: Boolean)

/**
 * What someone says into the microphone, as items (DESIGN 5.3). It leaves out the words around them ("so I would like
 * to add to the list"), follows a change of mind ("no, make that three"), and marks what they weren't sure about. The
 * web has the same rules in spokenItems.ts, and both run the phrases in src/test/resources/spoken-items.txt.
 */
object SpokenItems {
    /** More than this from one sentence is not a grocery list. */
    const val MAX_ITEMS = 40
    private const val MAX_NAME_WORDS = 5

    private val UNIT_WORDS = listOf(
        "pounds?|lbs?" to QuantityUnit.Pounds,
        "ounces?|oz" to QuantityUnit.Ounces,
        "kilograms?|kilos?|kgs?" to QuantityUnit.Kilograms,
        "grams?|g" to QuantityUnit.Grams,
        "milliliters?|millilitres?|ml" to QuantityUnit.Milliliters,
        "liters?|litres?|l" to QuantityUnit.Liters,
    )
    private val UNITS = UNIT_WORDS.joinToString("|") { it.first }
    private const val ONE_CONTAINER =
        "gallon|quart|pint|loaf|bag|jar|can|tin|carton|box|bottle|bunch|head|pack|package|packet|roll|tub|" +
            "container|case|block|stick|tube|piece|slice|clove|bar|cup"
    private const val CONTAINERS =
        "gallons|quarts|pints|loaves|bags|jars|cans|tins|cartons|boxes|bottles|bunches|heads|packs|packages|" +
            "packets|rolls|tubs|containers|cases|blocks|sticks|tubes|pieces|slices|cloves|bars|cups"

    private val NUMBERS: Map<String, Int> = buildMap {
        (
            "one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen " +
                "seventeen eighteen nineteen twenty"
            ).split(' ').forEachIndexed { i, w -> put(w, i + 1) }
        "thirty forty fifty sixty seventy eighty ninety".split(' ').forEachIndexed { i, w -> put(w, 30 + i * 10) }
    }

    private const val WE = "(?:i|we|you|they)(?: all)?(?: (?:really|just|also|still|definitely))*"
    private const val LIST = "(?:shopping |grocery |groceries )?list"

    /** Applied in order. "_" holds a name together, and one ending in "_" describes the food after it. */
    private val FIRST = compile(
        // Names with a joining word in them.
        "(mac|macaroni)(?: and| n|&) cheese" to "\$1_and_cheese",
        "half and half" to "half_and_half",
        "(pork|franks) and beans" to "\$1_and_beans",
        "(salt and vinegar|sweet and sour|sweet and spicy|bread and butter(?= pickles?)|cookies and " +
            "cream)" to "<join>\$1",
        "cream of (\\w+)" to "cream_of_\$1_",
        "no (sugar|salt) added" to "no_\$1_added_",
        "no pulp" to "no_pulp_",
        "(sugar|gluten|dairy|fat|lactose|caffeine|nut) free" to "\$1_free_",
        "(two|2|one|1) percent(?: milk)?" to "<percent \$1>",
        "pound cake" to "pound_cake",
        // Thinking aloud, and the end.
        "what else(?: (?:do|did|should) (?:we|i) (?:need|want|get))?" to ",",
        "let me (?:see|think)|let's see|hold on|hang on|(?:just )?(?:one|a) (?:second|sec|moment|minute)" to ",",
        "(?:and )?one (?:more|last) thing" to ",",
        "(?:and )?(?:i think |i guess )?(?:that's|that is|that'll be|that will be" +
            "|that should be|this is) (?:about )?(?:it|all|everything)(?: for now| (?:that )?(?:i|we) need)?" to ",",
        "(?:and )?(?:stuff|things) like that|and (?:stuff|things|so on)|or something(?: like that)?" to ",",
        "i(?:'m| am) (?:at|in) (?:the )?\\w+ (?:and|so|but)" to ",",
        "(?:what's it called|what is it called|whatchamacallit|how do you say)" to ",",
        "(?:hey|okay|ok) (?:google|siri)" to ",",
        "(?:the )?\\w+ ones|the \\w+ one|the (?:\\w+ ){1,3}kind" to "",
        "(?:stuff|things|something|ingredients) (?:for|to make) (?:the |my |our |a )?\\w+(?: (?:night" +
            "|party|lunch|dinner))?" to ",",
        "$WE (?:don't|do not) think (?:(?:we|i) (?:have|got)|there's|there is)(?: any| enough)?" to "<yes>",
        "$WE (?:don't|do not) think (?:we|i) need" to "<have>",
        "i was (?:going to|gonna) (?:get|buy|add)" to "<not>",
        "take (\\S+(?: \\S+)?) (?:off|out)(?: of)?(?: (?:the|my|our) (?:shopping |grocery )?list)?" to "<not> \$1",
        // Not sure.
        "i think(?= ,|$)" to "<maybe-that>",
        "(?:and |but )?if (?:they|you) (?:have|got) (?:it|them|any|some|one)(?= [^\\s,])" to "<maybe>",
        "(?:do|did) (?:we|i) (?:still )?(?:need|have|want)|should (?:we|i) (?:get|buy|add)" to "<maybe>",
        "(?:but |and )?(?:i(?:'m| am) )?not (?:really |so |too )?sure (?:about|on) (?:that|it|this|them" +
            "|those)(?: one)?" to "<maybe-that>",
        "(?:but |and )?(?:only )?if (?:we|you|i|they) (?:still )?(?:need|want|have) (?:it|them|any|some" +
            "|one)" to "<maybe-that>",
        "(?:i(?:'m| am) )?not (?:really |so |too )?sure (?:if|whether) (?:we|i) (?:need|want|have)" to "<maybe>",
        "(?:i(?:'m| am) )?not (?:really |so |too )?sure(?: about)?(?: ,)?(?: but)?(?= (?:maybe|perhaps" +
            "|possibly) )" to "",
        "(?:i(?:'m| am) )?not (?:really |so |too )?sure(?: about)?" to "<maybe>",
        "i (?:don't|do not) know(?: about (?:that|it))?|i dunno" to ",",
        "$WE (?:could|can|should)(?: really)? use" to "<yes>",
        "$WE (?:might|may|could)(?: also)? (?:need|want|use|get)" to "<maybe>",
        "maybe|perhaps|possibly|probably|i guess|i suppose" to "<maybe>",
        // Taking something back. "Don't forget the eggs" asks for them.
        "(?:please )?(?:don't|do not|can't|let's not) forget(?: about)?(?: to)?|remember(?: to)?|make " +
            "sure(?: to)?" to "<yes>",
        "(?:no )?(?:scratch|forget|cancel|delete|remove|skip|undo) (?:that|it|this)(?: one| last one)?" to "<drop>",
        "(?:no )?never ?mind(?= (?:the|about) )(?: about)?" to "<not>",
        "(?:no )?never ?mind" to "<drop>",
        "(?:scratch|forget|cancel|delete|remove|skip|take off|take out|leave out)(?: about)?" to "<not>",
        // Asking for more because there is none.
        "$WE (?:have|got|have got) no(?: more)?|there(?:'s| is| are| isn't| is not| aren't) (?:no" +
            "|any)(?: more)?" to "<yes>",
        "$WE (?:don't|do not) have(?: any)?(?: more)?" to "<yes>",
        "(?:$WE|we're|we are|i'm|i am)(?: \\w+)? (?:out of|low on)|running (?:out of|low on)" to "<yes>",
        "(?:almost |nearly |all )?(?:out of|low on)" to "<yes>",
        // There is enough.
        "(?:we're|we are|i'm|i am) (?:good|fine|okay|set|all set) (?:on|for|with)" to "<have>",
        "(?:don't|do not) (?:get|buy|add|put|need|want|bother with)" to "<not>",
        "instead of" to "<not>",
        "$WE (?:don't|do not|won't) (?:need|want)(?: any)?(?: more)?" to "<have>",
        "$WE(?:'ve)?(?: already)? (?:have|got)(?: enough)?(?! to)" to "<have>",
        // Changing one's mind.
        "(?:oh |wait |sorry |actually )*no (?:, )?(?:wait |sorry |actually )?(?:, )?make (?:that|it)" to "<fix>",
        "(?:actually |wait |sorry )?(?:, )?make (?:that|it)" to "<fix>",
        "i mean(?:t)?|or rather|(?:oh )?no wait|wait no|no sorry|sorry no" to "<fix>",
        "no(?= ,)" to "<fix>",
        "actually|sorry" to "<act>",
        // Asking.
        "(?:can|could|would|will) you(?: please)?" to "<yes>",
        "the (?:things|stuff|items) (?:i|we) (?:need|want)(?: to (?:buy|get))?(?: are| is)?|(?:the|my" +
            "|our) list is" to "<yes>",
        "(?:to|on|onto|in|for|into) (?:the|my|our) $LIST" to "",
        "i(?:'d| would) (?:really )?(?:like|love)(?: to)?|let me|let's|let us" to "<yes>",
        "$WE(?:'ll|'re|'m| are| am| will)? ?(?:have to|need to|got to|gotta|gonna|going to|want to" +
            "|wanna|should|must)" to "<yes>",
        "$WE(?:'ll)?(?: will)? (?:need|want)" to "<yes>",
        "(?:remind (?:me|us)(?: to)?|restock(?: on)?|stock up on)" to "<yes>",
        "(?:needs?|wants?|gotta|have to)(?: to)?" to "<yes>",
        "(?:add|put|buy|get|grab|order|pick up|write down|include|throw in|toss in)(?: me| us)?(?: in)?" to "<yes>",
    )

    private val SECOND = compile(
        "<percent (?:two|2)>" to "2%_milk",
        "<percent (?:one|1)>" to "1%_milk",
        "half (?:an? )?dozen" to "6",
        "(?:an? )?couple(?: of)?" to "2",
        "(?:an? )?dozen(?: of)?" to "12",
        "half (?:an? |of an? )?($UNITS)" to "0.5 \$1",
        "(?:an? )?quarter (?:of an? |an? )?($UNITS)" to "0.25 \$1",
        "an? ($UNITS)(?= of | and a half | ,|$)" to "1 \$1",
        "half(?: an?| of an?)?" to "",
        "(\\d[\\d.]*) (?:or|to) (\\d[\\d.]*)" to "\$2",
        "(\\d[\\d.]*)(?: more)? of (?:them|those|these|each)" to "<count> \$1",
        "(\\d[\\d.]*) more" to "\$1",
        "\\d+ (?:things|items)" to ",",
        "(\\d[\\d.]*) of (?:the|those|these)" to "\$1",
        // What it comes in: "two loaves of bread" is 2, "a loaf" or "a six pack" is just bread.
        "(?:\\d[\\d.]* )?(?:${ONE_CONTAINER}) of" to ",",
        "(\\d[\\d.]*) (?:(?:big|large|small|little) )?(?:$CONTAINERS)(?: of)?(?= [^\\s,<])(?! (?:and" +
            "|or|plus) )" to "\$1",
        "(?:$CONTAINERS) of" to ",",
        // Who or what it's for.
        "for (?:the |my |our |his |her |this |a )?\\w+(?: (?:night|party|lunch|lunches|dinner|salad|day" +
            "|week|weekend|morning))?" to "",
        "no(?= \\d)" to "<act>",
        "(?:but )?(?:no|not)(?: any| more)?" to "<not>",
        // Noise.
        "u+m+|u+h+|uhm+|h+m+|er+m?|ah+|oh+|okay|ok|alright|all right|well|so basically|basically" +
            "|honestly|literally|you know|" +
            "i think|like|just|about|around|please|thank you|thanks|hey|hi|yeah|yes|yep|right|wait|definitely|really|" +
            "left|only|regular|normal|kind of|sort of|lots of|a lot of|plenty of|a bunch of|a few|today" +
            "|tomorrow" to " ",
        "so|but|because" to "<but>",
        "or" to "<or>",
        "and|plus|then|also|&" to "<and>",
        "a little(?: bit of)?|a|an|the|some|any|more|another|few|my|our" to "<a>",
    )

    private fun compile(vararg rules: Pair<String, String>): List<Pair<Regex, String>> =
        rules.map { (pattern, to) -> Regex("(?<=^| )(?:$pattern)(?= |$)", RegexOption.IGNORE_CASE) to to }

    private val SPACES = Regex(" {2,}")

    private fun apply(text: String, rules: List<Pair<Regex, String>>): String =
        rules.fold(text) { t, (pattern, to) -> t.replace(pattern, to).replace(SPACES, " ") }

    private val HUNDRED = Regex("(?<=^| )an? hundred(?= |$)", RegexOption.IGNORE_CASE)
    private val DOZENS = Regex("dozens?", RegexOption.IGNORE_CASE)
    private val FRACTION = Regex("""(\d+)/(\d+)""")
    private val AND_A_HALF = Regex("""(?<=^| )(\d+) and a half(?= |$)""")
    private val A_UNIT_AND_A_HALF = Regex("(?<=^| )an? ($UNITS) and a half(?= |$)", RegexOption.IGNORE_CASE)
    private val UNITS_AND_A_HALF = Regex("(?<=^| )(\\d+) ($UNITS) and a half(?= |$)", RegexOption.IGNORE_CASE)

    /** "twenty four" is 24 and "two and a half" 2.5; a dozen of them is counted here too. */
    private fun countNumbers(text: String): String {
        val out = mutableListOf<String>()
        var tens = false
        for (word in text.replace(HUNDRED, "100").split(' ')) {
            val n = NUMBERS[word.lowercase()]
            val last = out.lastOrNull()?.toDoubleOrNull() ?: 0.0
            if (n != null) {
                if (tens && n < 10) out[out.lastIndex] = plain(last + n) else out += n.toString()
                tens = n >= 20
                continue
            }
            tens = false
            val fraction = FRACTION.matchEntire(word)
            when {
                word.equals("hundred", ignoreCase = true) && last > 0 -> out[out.lastIndex] = plain(last * 100)

                DOZENS.matches(word) && last > 0 -> out[out.lastIndex] = plain(last * 12)

                fraction != null -> {
                    val (a, b) = fraction.destructured.toList().map { it.toDouble() }
                    val whole = if (last > 0 && last % 1 == 0.0) out.removeAt(out.lastIndex).toDouble() else 0.0
                    if (b > 0) out += plain(whole + a / b)
                }

                else -> out += word
            }
        }
        return out.joinToString(" ")
            .replace(AND_A_HALF, "\$1.5")
            .replace(A_UNIT_AND_A_HALF, "1.5 \$1")
            .replace(UNITS_AND_A_HALF, "\$1.5 \$2")
    }

    private fun plain(n: Double) = if (n % 1 == 0.0) n.toLong().toString() else n.toString()

    /** Things a kitchen buys that have no aisle of their own, and names of more than one word. */
    private val MORE_NAMES =
        (
            "pizza,salsa,jelly,hummus,pickle,olive,tofu,granola,bacon,gum,cherry,coconut,pumpkin,cilantro,burger," +
                "hot dog,soup,pancake mix,milk chocolate,dark chocolate,chocolate milk,chocolate chip," +
                "chocolate chip cookie,chocolate bar,chocolate cake,chocolate ice cream,rice cake,rice noodle," +
                "rice vinegar,rice flour,bread roll,bread crumb,bun,garlic bread,garlic powder,cheese stick," +
                "string cheese,cream cheese,almond milk,oat milk,soy milk,almond butter,egg white,corn tortilla," +
                "corn bread,corn dog,flour tortilla,ice cube,ice pop,turkey bacon,tea bag,coffee creamer," +
                "coffee filter,vegetable oil,coconut oil,beef jerky,ham steak,bean sprout,pasta salad,fruit salad," +
                "potato salad,fruit snack,cereal bar,granola bar,candy bar,beer bread,butter lettuce,paper towel," +
                "toilet paper,dish soap,hand soap,body wash,soap,detergent,laundry detergent,fabric softener," +
                "trash bag,garbage bag,sandwich " +
                "bag,shampoo,conditioner,toothpaste,toothbrush,deodorant,bleach,sponge," +
                "napkin,tissue,foil,aluminum foil,plastic wrap,parchment paper,paper plate,battery,light bulb,diaper," +
                "wipe,baby wipe,baby food,cat litter,dog food,cat food,dog treat,mayo,guacamole,ramen,tater tot," +
                "french fry,waffle,pancake,seltzer,lemonade,tequila,vodka,oregano,cinnamon,cumin,paprika,garlic salt," +
                "sour patch kid,almond,walnut,peanut,cashew,raisin,quinoa,turmeric,taco shell,taco,eggplant," +
                "chocolate syrup,cheddar cheese,mozzarella cheese,parmesan cheese,feta cheese,swiss cheese,coke," +
                "peanut butter cup,hot dog bun,hamburger bun,hot sauce,hot chocolate,cat treat"
            ).split(',')

    /** The words of a name in the form names are compared in, so "cookies" and "cookie" meet. */
    private fun stems(name: String): String = AisleGuess.words(name).joinToString(" ") { PantryMatch.stem(it) }
    private fun stemSet(words: Iterable<String>): Set<String> = words.mapTo(mutableSetOf(), ::stems)
    private fun words(text: String): Set<String> = stemSet(text.split(' '))

    /** Described by the word before them, whatever it is: "chicken broth". */
    private val KINDS = words("broth stock sauce soup paste dressing powder seasoning mix")

    /** After meat: "chicken breast". */
    private val CUTS = words(
        "breast thigh wing leg drumstick tender nugget sausage noodle salad burger patty strip jerky pie rib " +
            "chop loin",
    )

    /** Fruit and the like that name another food when said in the singular: "banana bread". */
    private val FLAVORS = words(
        "apple banana orange lemon lime grape strawberry blueberry raspberry cherry peach mango pineapple " +
            "tomato potato carrot coconut pumpkin zucchini egg olive",
    )
    private val FLAVORED = words(
        "bread juice noodle chip cake muffin pie yogurt jam jelly oil vinegar milk butter flour tea water " +
            "roll bar soda",
    )
    private val MEATS = words("chicken beef pork turkey ham lamb fish salmon tuna")

    /** They describe the food after them. */
    private val KEPT = setOf("frozen", "canned", "tinned")
    private val BUILT_IN = stemSet((AisleGuess.phrases + MORE_NAMES).filter { it !in KEPT })

    /** Left over from a sentence, never an item by themselves. */
    private val LEFTOVERS =
        (
            "i we you they he she it that this them those these me us is are was were be been am do does did can " +
                "could would should will shall may of to with for in on at from by as if than there here who what " +
                "when where why how which i'm we're you're they're i'll we'll i've we've that's it's there's don't " +
                "let have has had got get go going went know guess mean thinking said say says told see look think " +
                "remember tell ask one ones thing things stuff something kids wife husband mom dad partner roommate " +
                "shoot man dude gosh god wow alexa siri google much many too very now again already list groceries " +
                "grocery shopping store"
            ).split(' ').toSet()

    private fun leftover(word: String) = word.lowercase() in LEFTOVERS

    /** Words said in a row, cut into the foods they name: "chicken breast ground beef" is two. */
    private fun cut(words: List<String>, known: Set<String>): List<String> {
        val keys = words.map { w -> if ('_' in w) w else stems(w).ifEmpty { w } }
        fun plural(i: Int) = words[i].endsWith("s", ignoreCase = true) &&
            AisleGuess.words(words[i]).firstOrNull() != words[i].lowercase()

        val foods = mutableListOf<MutableList<String>>()
        var open = mutableListOf<String>() // Words that only describe what comes next, so far.
        var last = -1 // The last word of the food before, while something may still join it.
        var i = 0
        while (i < words.size) {
            val size = (minOf(4, words.size - i) downTo 1).firstOrNull { n ->
                val phrase = keys.subList(i, i + n).joinToString(" ")
                phrase in known || phrase in BUILT_IN || (n == 1 && '_' in phrase && !phrase.endsWith('_'))
            } ?: 0
            val key = keys[i]
            if (last >= 0 && open.isEmpty() && !plural(last) && size <= 1) {
                val before = keys[last]
                val joins = key in KINDS || (before in MEATS && key in CUTS) || (before in FLAVORS && key in FLAVORED)
                if (joins) {
                    foods.last() += words[i]
                    last = i++
                    continue
                }
            }
            if (size == 0) {
                open += words[i++]
                continue
            }
            foods += (open + words.subList(i, i + size)).toMutableList()
            open = mutableListOf()
            i += size
            last = i - 1
        }
        if (open.isNotEmpty()) {
            // "cheese curls": one unknown word at the end belongs to the food before it, unless that was a plural.
            if (open.size == 1 && last >= 0 && last == words.size - 2 && !plural(last)) {
                foods.last() += open.first()
            } else {
                foods += open
            }
        }
        return foods.map { it.joinToString(" ") }
    }

    private fun sameFood(name: String) = PantryMatch.wordList(name).joinToString(" ")

    private val APOSTROPHES = Regex("[\u2018\u2019]")
    private val RESERVED = Regex("[<>_]")
    private val DECIMAL = Regex("""(\d)[.,](?=\d)""")
    private val PUNCTUATION = Regex("""[,;:!?"()\u2013\u2014]|\.(?!\d)| - """)
    private val JOIN = Regex("""<join>(\S+) and (\S+)""", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("""(\d+(?:\.\d+)?)([a-z]*)""", RegexOption.IGNORE_CASE)
    private val HELD_END = Regex("_+(?= |$)")

    /** [products] are the household's own names, which are never cut in two. */
    fun parse(text: String, products: List<String> = emptyList()): List<SpokenItem> {
        val sentence = NameKey.plainSpaces(text)
            .replace(APOSTROPHES, "'")
            .replace("\u00BD", " 1/2")
            .replace("\u00BC", " 1/4")
            .replace("\u00BE", " 3/4")
            .replace(RESERVED, " ")
            .replace(DECIMAL, "\$1.")
            .replace(PUNCTUATION, " , ")
            .replace(SPACES, " ")
            .trim()
        val joined = apply(sentence, FIRST).replace(JOIN, "\$1_and_\$2_")
        val tokens = apply(countNumbers(joined), SECOND).replace("<", " <").replace(">", "> ").split(' ')
            .filter { it.isNotEmpty() }
        return Listener(stemSet(products.filter { AisleGuess.words(it).isNotEmpty() })).hear(tokens)
            .map { item ->
                val name = NameKey.clean(item.name).take(GroceryRules.MAX_NAME_LENGTH).trim()
                // A long run of words the app doesn't know is more likely talk than food.
                item.copy(name = name, unsure = item.unsure || name.split(' ').size > MAX_NAME_WORDS)
            }
            .filter { it.name.isNotEmpty() }
            .take(MAX_ITEMS)
    }

    private fun unitOf(word: String): QuantityUnit? =
        UNIT_WORDS.firstOrNull { (words, _) -> Regex(words, RegexOption.IGNORE_CASE).matches(word) }?.second

    private enum class Fix { Replace, Amount }

    private data class Count(val n: Double, val unit: QuantityUnit?)

    /** Goes through the sentence's words and marks once, keeping the items so far. */
    private class Listener(private val known: Set<String>) {
        private val items = mutableListOf<SpokenItem>()
        private var run = mutableListOf<String>()
        private var count: Count? = null
        private var maybe = false
        private var not = false
        private var have = false
        private var fix: Fix? = null
        private var wasNot = false
        private var counting = false // "five of them": the next number is about the item before.

        fun hear(tokens: List<String>): List<SpokenItem> {
            tokens.forEachIndexed { i, token -> hear(token, tokens.getOrNull(i - 1), tokens.getOrNull(i + 1)) }
            settle()
            if (maybe) unsureLast()
            return items
        }

        private fun hear(token: String, before: String?, next: String?) {
            when (token) {
                "," -> {
                    settle()
                    have = false
                }

                "<and>", "<a>" -> flush()

                "<but>", "<yes>" -> {
                    settle()
                    have = false
                    not = false
                }

                "<or>" -> {
                    settle()
                    if (wasNot) not = true else maybe = true
                }

                "<maybe>" -> {
                    val afterItem = run.any { !leftover(it) }
                    settle()
                    if (afterItem && next in SEPARATORS) unsureLast() else maybe = true
                }

                "<maybe-that>" -> {
                    settle()
                    unsureLast()
                }

                "<drop>" -> {
                    settle()
                    items.removeLastItem()
                }

                "<not>" -> {
                    settle()
                    not = true
                    fix = null
                }

                "<have>" -> {
                    settle()
                    have = true
                    fix = null
                }

                "<fix>", "<act>" -> {
                    flush()
                    count = null
                    fix = if (token == "<fix>") Fix.Replace else Fix.Amount
                }

                "<count>" -> {
                    flush()
                    counting = true
                }

                else -> word(token, before)
            }
        }

        private fun word(token: String, before: String?) {
            val number = NUMBER.matchEntire(token)
            if (number != null) {
                val (digits, letters) = number.destructured
                val attached = unitOf(letters)
                if (letters.isEmpty() || attached != null) {
                    flush()
                    count = Count(digits.toDouble(), attached).takeIf { it.n > 0 }
                    if (counting) settle()
                    counting = false
                    return
                }
            }
            val counted = count
            val unit = if (run.isEmpty() && counted != null && counted.unit == null &&
                before?.startsWith('<') != true
            ) {
                unitOf(token)
            } else {
                null
            }
            if (counted != null && unit != null) count = counted.copy(unit = unit) else run += token
        }

        private fun flush() {
            if (run.isEmpty()) return
            val words = run.dropWhile(::leftover).dropLastWhile(::leftover)
            cut(words, known).forEachIndexed { i, name ->
                add(name.replace(HELD_END, "").replace('_', ' '), count.takeIf { i == 0 })
            }
            if (words.isNotEmpty()) count = null
            run = mutableListOf()
        }

        /** A number with nothing after it is about the item before: "eggs, a dozen". */
        private fun settle() {
            flush()
            val last = items.lastOrNull()
            val counted = count
            if (counted != null && last != null && (fix != null || last.quantity == null)) {
                items[items.lastIndex] = last.copy(quantity = counted.n, unit = counted.unit)
                fix = null
                maybe = false // "milk, maybe two": the milk is certain.
            }
            count = null
        }

        private fun add(name: String, counted: Count?) {
            val key = sameFood(name)
            if (key.isEmpty()) return
            val at = items.indexOfFirst { sameFood(it.name) == key }
            wasNot = not || have
            when {
                wasNot -> if (at >= 0) items.removeAt(at)

                at >= 0 -> {
                    val old = items[at].copy(unsure = items[at].unsure && maybe)
                    items[at] = if (counted == null) old else old.copy(name, counted.n, counted.unit)
                }

                else -> {
                    val old = if (fix == Fix.Replace) items.removeLastItem() else null
                    val unit = if (counted == null) old?.unit else counted.unit
                    items += SpokenItem(name, counted?.n ?: old?.quantity, unit, unsure = maybe)
                }
            }
            maybe = false
            not = false
            fix = null
        }

        private fun unsureLast() {
            items.lastOrNull()?.let { items[items.lastIndex] = it.copy(unsure = true) }
        }

        /** `removeLast` and `removeLastOrNull` differ between Android versions. */
        private fun MutableList<SpokenItem>.removeLastItem(): SpokenItem? = if (isEmpty()) null else removeAt(lastIndex)
    }

    private val SEPARATORS = setOf(null, ",", "<and>", "<but>")
}
