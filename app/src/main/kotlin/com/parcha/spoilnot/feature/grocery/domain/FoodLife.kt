package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.ShelfLife

/**
 * How long a food usually keeps, and where, before the household has a date of its own for it (DESIGN 5.2): cautious
 * days for common foods, else the category's. A food counts only in its own category, so "potato chips" aren't
 * potatoes. Mirrored in foodLife.ts.
 */
object FoodLife {
    /** Food that keeps for longer than this gets no estimated date: a guess would call good rice expired one day. */
    const val MAX_ESTIMATE_DAYS = 90

    private class Entry(val category: Category, val location: Location, val days: Int)

    private val FOODS: Map<String, Entry> = buildMap {
        fun put(category: Category, location: Location, vararg foods: Pair<String, Int>) =
            foods.forEach { (food, days) -> put(food, Entry(category, location, days)) }
        put(
            Category.Produce, Location.Fridge,
            "spinach" to 5, "arugula" to 5, "salad" to 5, "lettuce" to 7, "kale" to 7, "herb" to 7,
            "cilantro" to 7, "parsley" to 7, "basil" to 5, "mint" to 7, "strawberry" to 5, "raspberry" to 3,
            "blueberry" to 10, "berry" to 4, "grape" to 10, "mushroom" to 7, "asparagus" to 4, "broccoli" to 7,
            "cauliflower" to 7, "cucumber" to 7, "bell pepper" to 10, "zucchini" to 7, "green bean" to 7,
            "corn" to 3, "carrot" to 28, "celery" to 14, "cabbage" to 28, "beet" to 21, "radish" to 14,
            "ginger" to 28, "scallion" to 7, "leek" to 10, "apple" to 28, "orange" to 21, "lemon" to 21,
            "lime" to 21,
        )
        put(
            Category.Produce, Location.Pantry,
            "potato" to 30, "sweet potato" to 21, "onion" to 30, "garlic" to 60, "shallot" to 30,
            "banana" to 5, "avocado" to 4, "tomato" to 7, "mango" to 5, "peach" to 4, "plum" to 4, "pear" to 5,
            "pineapple" to 4, "melon" to 7, "watermelon" to 7,
        )
        put(
            Category.Dairy, Location.Fridge,
            "milk" to 7, "half and half" to 7, "cream" to 7, "cottage cheese" to 7, "sour cream" to 14,
            "yogurt" to 14, "yoghurt" to 14, "kefir" to 14, "creamer" to 14, "mozzarella" to 14, "feta" to 14,
            "cheese" to 21, "cheddar" to 28, "egg" to 28, "butter" to 60, "parmesan" to 60,
        )
        put(
            Category.MeatFish, Location.Fridge,
            "chicken" to 2, "turkey" to 2, "fish" to 2, "salmon" to 2, "cod" to 2, "shrimp" to 2, "prawn" to 2,
            "ground beef" to 2, "mince" to 2, "sausage" to 2, "beef" to 3, "pork" to 3, "steak" to 3,
            "lamb" to 3, "ham" to 5, "bacon" to 7, "chorizo" to 7, "salami" to 21,
        )
        put(
            Category.Bakery, Location.Pantry,
            "croissant" to 2, "baguette" to 2, "muffin" to 3, "cake" to 3, "bread" to 5, "loaf" to 5,
            "bun" to 5, "roll" to 5, "bagel" to 5, "pita" to 5, "naan" to 5, "tortilla" to 14,
        )
    }
    private val LONGEST_FIRST = FOODS.keys.sortedByDescending { it.split(' ').size * 100 + it.length }

    private fun entry(name: String, category: Category): Entry? {
        val text = " ${AisleGuess.words(name).joinToString(" ")} "
        return LONGEST_FIRST.firstOrNull { text.contains(" $it ") && FOODS.getValue(it).category == category }
            ?.let(FOODS::getValue)
    }

    /** Where a new product goes: potatoes and bananas in the pantry, other produce in the fridge. */
    fun location(name: String, category: Category): Location =
        entry(name, category)?.location ?: category.defaultLocation()

    /** Usual days in [location], or null when nothing is known. */
    fun days(name: String, category: Category, location: Location): Int? =
        entry(name, category)?.takeIf { it.location == location }?.days ?: ShelfLife.defaultDays(category, location)

    /** [days] as a date nobody typed (DESIGN 5.3), or null for food that keeps for months. */
    fun estimate(name: String, category: Category, location: Location): Int? =
        days(name, category, location)?.takeIf { it <= MAX_ESTIMATE_DAYS }
}
