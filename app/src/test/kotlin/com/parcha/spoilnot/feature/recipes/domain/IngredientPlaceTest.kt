package com.parcha.spoilnot.feature.recipes.domain

import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.ItemSource
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.TODAY
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.batch
import com.parcha.spoilnot.feature.pantry.domain.PantryFixtures.product
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where each of a recipe's ingredients is (DESIGN 20.12): in the pantry, on Groceries, or neither. */
class IngredientPlaceTest {
    private val pancakes =
        recipe("r1", "Pancakes", servings = 4, ingredients = listOf("1 cup milk", "2 eggs", "1 tsp salt"))

    private fun item(name: String, checked: Boolean = false, productId: String? = null) = GroceryItem(
        id = name, name = name, nameKey = name.lowercase(), quantity = 1.0, unit = null, note = null,
        category = Category.Dairy, checked = checked, checkedBy = null, source = ItemSource.Manual,
        productId = productId, recipeId = null, createdBy = "bob", createdAt = null,
    )

    private fun places(pantry: PantryData, items: List<GroceryItem>) =
        IngredientPlace.of(pancakes, pantry, items, TEST_WORDS, TODAY)

    @Test
    fun `an ingredient is in the pantry, on Groceries or neither`() {
        val pantry = PantryData(listOf(product("milk")), listOf(batch("b", "milk")), fromCache = false)
        assertEquals(
            listOf(IngredientPlace.InPantry, IngredientPlace.OnGroceries, IngredientPlace.Missing),
            places(pantry, listOf(item("Eggs"))),
        )
    }

    @Test
    fun `what the pantry has comes before what is on the list`() {
        val pantry = PantryData(listOf(product("milk")), listOf(batch("b", "milk")), fromCache = false)
        assertEquals(IngredientPlace.InPantry, places(pantry, listOf(item("Milk", productId = "milk"))).first())
    }

    @Test
    fun `expired food and items already checked off do not count`() {
        val expired = PantryData(listOf(product("milk")), listOf(batch("b", "milk", inDays = -1)), fromCache = false)
        assertEquals(
            listOf(IngredientPlace.Missing, IngredientPlace.Missing, IngredientPlace.Missing),
            places(expired, listOf(item("Eggs", checked = true))),
        )
    }
}
