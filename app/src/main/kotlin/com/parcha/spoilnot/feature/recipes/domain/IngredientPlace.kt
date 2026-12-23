package com.parcha.spoilnot.feature.recipes.domain

import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import java.time.LocalDate

/** Where a recipe's ingredient is, said under its line on the recipe page (DESIGN 20.12). */
enum class IngredientPlace {
    /** Usable stock matches it, whatever the amount: the same match as the recipe box's cards. */
    InPantry,

    /** Not in the pantry, and waiting unchecked on the grocery list. */
    OnGroceries,
    Missing,
    ;

    companion object {
        /** One for each of [recipe]'s ingredients, in order, with [items] from one grocery list. */
        fun of(
            recipe: Recipe,
            pantry: PantryData,
            items: List<GroceryItem>,
            words: RecipeWords,
            today: LocalDate,
        ): List<IngredientPlace> = RecipeGrocery.candidates(recipe, pantry, items, words, today = today).map {
            when {
                PantryMatch.productFor(it.ingredient.raw, pantry, today) != null -> InPantry
                it.onList -> OnGroceries
                else -> Missing
            }
        }
    }
}
