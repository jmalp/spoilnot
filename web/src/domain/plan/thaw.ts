import type { PantryData, Product, StockBatch } from '../pantry/models';
import { PantryMatch } from '../recipes/box';
import type { Recipe } from '../recipes/models';
import { addDays, type LocalDate } from '../time';
import { MEAL_SLOTS, type PlannedMeal } from './models';

/** A reminder on Home to thaw a freezer-only item needed for tomorrow's planned meal. */
export type ThawHint = {
  product: Product;
  batch: StockBatch;
  mealTitle: string;
  recipeId: string | null;
};

/**
 * Finds ingredients for tomorrow's uncooked planned meals whose only usable stock is in the Freezer, so Home can
 * remind the household to move them to the Fridge tonight.
 */
export const ThawHints = {
  MAX: 4,

  forTomorrow(meals: PlannedMeal[], recipes: Recipe[], pantry: PantryData, today: LocalDate): ThawHint[] {
    const tomorrow = addDays(today, 1);
    const slotOrder = (slot: PlannedMeal['slot']) => MEAL_SLOTS.indexOf(slot);
    const tomorrowMeals = meals
      .filter((m) => m.date === tomorrow && m.cookedAt === null && m.recipeId !== null)
      .sort((a, b) => slotOrder(a.slot) - slotOrder(b.slot) || a.position - b.position);
    if (tomorrowMeals.length === 0) return [];

    const byProduct = new Map<string, StockBatch[]>();
    for (const b of pantry.batches) {
      if (b.quantity <= 0) continue;
      if (b.expiryDate !== null && b.expiryDate < today) continue;
      const list = byProduct.get(b.productId);
      if (list) list.push(b);
      else byProduct.set(b.productId, [b]);
    }

    // Only flag items that exist in the Freezer and NOT already thawed in another location.
    const freezerOnly = new Map<string, StockBatch>();
    for (const [pid, batches] of byProduct.entries()) {
      if (batches.some((b) => b.location !== 'freezer')) continue;
      const frozen = batches
        .filter((b) => b.location === 'freezer')
        .sort((a, b) => (a.expiryDate ?? '9999-99-99').localeCompare(b.expiryDate ?? '9999-99-99'));
      if (frozen[0]) freezerOnly.set(pid, frozen[0]);
    }
    if (freezerOnly.size === 0) return [];

    const freezerPantry: PantryData = {
      products: pantry.products.filter((p) => freezerOnly.has(p.id)),
      batches: [...freezerOnly.values()],
      fromCache: pantry.fromCache,
    };
    const byId = new Map(recipes.map((r) => [r.id, r]));
    const seen = new Set<string>();
    const hints: ThawHint[] = [];

    for (const meal of tomorrowMeals) {
      const recipe = meal.recipeId ? byId.get(meal.recipeId) : undefined;
      if (!recipe) continue;
      for (const ing of recipe.content.ingredients) {
        const product = PantryMatch.productFor(ing.raw, freezerPantry, today);
        if (!product || seen.has(product.id)) continue;
        const batch = freezerOnly.get(product.id);
        if (!batch) continue;
        seen.add(product.id);
        hints.push({ product, batch, mealTitle: meal.title, recipeId: recipe.id });
        if (hints.length >= ThawHints.MAX) return hints;
      }
    }
    return hints;
  },
};
