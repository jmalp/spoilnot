import type { GroceryItem } from '../grocery/models';
import type { PantryData } from '../pantry/models';
import type { LocalDate } from '../time';
import { PantryMatch } from './box';
import type { Recipe, RecipeWords } from './models';
import { RecipeGrocery } from './service';

/**
 * Where a recipe's ingredient is, said under its line (DESIGN 20.12), ported from IngredientPlace. inPantry: usable
 * stock matches it, whatever the amount. onGroceries: not in the pantry, and waiting unchecked on the grocery list.
 */
export type IngredientPlace = 'inPantry' | 'onGroceries' | 'missing';

/** One for each of [recipe]'s ingredients, in order, with [items] from one grocery list. */
export function ingredientPlaces(
  recipe: Recipe,
  pantry: PantryData,
  items: GroceryItem[],
  words: RecipeWords,
  today: LocalDate,
): IngredientPlace[] {
  return RecipeGrocery.candidates(recipe, pantry, items, words, 1, today).map((c) => {
    if (PantryMatch.productFor(c.ingredient.raw, pantry, today) !== null) return 'inPantry';
    return c.onList ? 'onGroceries' : 'missing';
  });
}
