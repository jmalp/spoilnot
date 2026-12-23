package com.parcha.spoilnot.feature.recipes.domain

import com.parcha.spoilnot.feature.pantry.domain.PantryData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a recipe line adds to a grocery list: something you can buy (DESIGN 5.5). Mirrored in amounts.test.ts. */
class RecipeGroceryAmountTest {
    private fun candidate(line: String, factor: Double = 1.0): GroceryCandidate {
        val recipe = Recipe(
            id = "r1",
            content = RecipeContent(title = "Stew", ingredients = listOf(IngredientParser.parse(line))),
        )
        val pantry = PantryData(emptyList(), emptyList(), fromCache = false)
        return RecipeGrocery.candidates(recipe, pantry, emptyList(), TEST_WORDS, factor).single()
    }

    private fun assertAdds(name: String, quantity: Double?, vararg lines: String) = lines.forEach { line ->
        val c = candidate(line)
        assertEquals(line, name to quantity, c.name to c.quantity)
    }

    @Test
    fun `part of a piece is bought whole`() {
        assertAdds("Onion", 1.0, "1/2 onion, diced", "½ large onion")
        assertAdds("Avocados", 2.0, "1 1/2 avocados")
        assertEquals(1.0, candidate("1/2 onion", factor = 2.0).quantity)
        assertEquals(2.0, candidate("1/2 onion", factor = 3.0).quantity)
    }

    @Test
    fun `a bunch, a head or a jar is one of the food`() {
        assertAdds("Cilantro", 1.0, "1/4 bunch cilantro", "1 bunch of cilantro")
        assertAdds("Broccoli", 1.0, "1 large head broccoli, cut into florets")
        assertAdds("Salsa", 2.0, "2 jars salsa")
        assertAdds("Black Beans", 1.0, "1 (14 oz) can black beans")
        assertAdds("Black Beans", null, "14 oz can black beans")
    }

    @Test
    fun `slices, sprigs and other portions don't say how much to buy`() {
        assertAdds("Bacon", null, "8 slices bacon", "8 bacon slices")
        assertAdds("Thyme", null, "3 sprigs thyme", "3 sprigs of fresh thyme", "a few sprigs of thyme")
        assertAdds("Butter", null, "1/2 stick butter")
        assertAdds("Celery", null, "2 celery stalks", "2 stalks celery")
        assertAdds("Ginger", null, "1-inch piece ginger", "1 inch piece of fresh ginger")
        assertAdds("Salt", null, "a pinch of salt", "Pinch of salt", "1 pinch salt")
    }

    @Test
    fun `spices and oils never get an amount, unless a package is asked for`() {
        assertAdds("Paprika", null, "3/4 of paprika", "3/4 paprika", "3/4 tsp paprika")
        assertAdds("Ground Black Pepper", null, "1 ground black pepper")
        assertAdds("Olive Oil", null, "2 olive oil")
        assertAdds("Taco Seasoning", 1.0, "1 package taco seasoning")
        assertAdds("Pepper", 1.0, "1 pepper")
    }

    @Test
    fun `juice and zest are bought as the fruit`() {
        assertAdds("Lemon", 1.0, "juice of 1/2 lemon", "Zest of 1 lemon", "Juice and zest of 1 large lemon")
        assertAdds("Limes", 2.0, "juice from 2 limes")
        assertAdds("Lemon", null, "Juice of half a lemon")
        assertEquals(2.0, candidate("juice of 1/2 lemon", factor = 3.0).quantity)
    }

    @Test
    fun `foods that only look like a portion keep their name`() {
        assertAdds("Half And Half", null, "1 cup half and half")
        assertAdds("Strip Steak", 1.0, "1 strip steak")
        assertAdds("Bay Leaves", 2.0, "2 bay leaves")
        assertAdds("Cinnamon Sticks", 2.0, "2 cinnamon sticks")
        assertAdds("Orange Juice", null, "1 cup orange juice")
    }

    @Test
    fun `water starts unticked`() {
        assertFalse(candidate("2 cups water").selectedByDefault)
        assertFalse(candidate("1/4 cup warm water").selectedByDefault)
        assertTrue(candidate("1 bottle sparkling water").selectedByDefault)
        assertTrue(candidate("1 onion").selectedByDefault)
    }
}
