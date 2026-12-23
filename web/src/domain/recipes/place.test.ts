// Ported from IngredientPlaceTest.
import { describe, expect, it } from 'vitest';
import type { GroceryItem } from '../grocery/models';
import { batch, product, TODAY } from '../pantry/fixtures';
import type { PantryData } from '../pantry/models';
import { recipe, TEST_WORDS } from './fixtures';
import { ingredientPlaces } from './place';

const pancakes = recipe('r1', { title: 'Pancakes', servings: 4, ingredients: ['1 cup milk', '2 eggs', '1 tsp salt'] });
const item = (name: string, change: Partial<GroceryItem> = {}): GroceryItem => ({
  id: name,
  name,
  nameKey: name.toLowerCase(),
  quantity: 1,
  unit: null,
  note: null,
  category: 'dairy',
  checked: false,
  checkedBy: null,
  source: 'manual',
  productId: null,
  recipeId: null,
  createdBy: 'bob',
  createdAt: null,
  pendingSync: false,
  aliasOf: null,
  ...change,
});
const milk = (inDays = 5): PantryData => ({
  products: [product('milk')],
  batches: [batch('b', 'milk', { inDays })],
  fromCache: false,
});
const places = (pantry: PantryData, items: GroceryItem[]) =>
  ingredientPlaces(pancakes, pantry, items, TEST_WORDS, TODAY);

describe('ingredientPlaces', () => {
  it('an ingredient is in the pantry, on Groceries or neither', () => {
    expect(places(milk(), [item('Eggs')])).toEqual(['inPantry', 'onGroceries', 'missing']);
  });

  it('what the pantry has comes before what is on the list', () => {
    expect(places(milk(), [item('Milk', { productId: 'milk' })])[0]).toBe('inPantry');
  });

  it('expired food and items already checked off do not count', () => {
    expect(places(milk(-1), [item('Eggs', { checked: true })])).toEqual(['missing', 'missing', 'missing']);
  });
});
