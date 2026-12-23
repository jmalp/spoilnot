// Mirrors RecipeGroceryAmountTest: what a recipe line adds to a grocery list is something you can buy (DESIGN 5.5).
import { describe, expect, it } from 'vitest';
import { recipe, TEST_WORDS } from './fixtures';
import { RecipeGrocery, selectedByDefault } from './service';

const candidate = (line: string, factor = 1) =>
  RecipeGrocery.candidates(
    recipe('r1', { title: 'Stew', ingredients: [line] }),
    { products: [], batches: [], fromCache: false },
    [],
    TEST_WORDS,
    factor,
  )[0]!;

const adds = (name: string, quantity: number | null, ...lines: string[]) => {
  for (const line of lines) {
    const c = candidate(line);
    expect([c.name, c.quantity], line).toEqual([name, quantity]);
  }
};

describe('recipe amounts on a grocery list', () => {
  it('part of a piece is bought whole', () => {
    adds('Onion', 1, '1/2 onion, diced', '½ large onion');
    adds('Avocados', 2, '1 1/2 avocados');
    expect(candidate('1/2 onion', 2).quantity).toBe(1);
    expect(candidate('1/2 onion', 3).quantity).toBe(2);
  });

  it('a bunch, a head or a jar is one of the food', () => {
    adds('Cilantro', 1, '1/4 bunch cilantro', '1 bunch of cilantro');
    adds('Broccoli', 1, '1 large head broccoli, cut into florets');
    adds('Salsa', 2, '2 jars salsa');
    adds('Black Beans', 1, '1 (14 oz) can black beans');
    adds('Black Beans', null, '14 oz can black beans');
  });

  it("slices, sprigs and other portions don't say how much to buy", () => {
    adds('Bacon', null, '8 slices bacon', '8 bacon slices');
    adds('Thyme', null, '3 sprigs thyme', '3 sprigs of fresh thyme', 'a few sprigs of thyme');
    adds('Butter', null, '1/2 stick butter');
    adds('Celery', null, '2 celery stalks', '2 stalks celery');
    adds('Ginger', null, '1-inch piece ginger', '1 inch piece of fresh ginger');
    adds('Salt', null, 'a pinch of salt', 'Pinch of salt', '1 pinch salt');
  });

  it('spices and oils never get an amount, unless a package is asked for', () => {
    adds('Paprika', null, '3/4 of paprika', '3/4 paprika', '3/4 tsp paprika');
    adds('Ground Black Pepper', null, '1 ground black pepper');
    adds('Olive Oil', null, '2 olive oil');
    adds('Taco Seasoning', 1, '1 package taco seasoning');
    adds('Pepper', 1, '1 pepper');
  });

  it('juice and zest are bought as the fruit', () => {
    adds('Lemon', 1, 'juice of 1/2 lemon', 'Zest of 1 lemon', 'Juice and zest of 1 large lemon');
    adds('Limes', 2, 'juice from 2 limes');
    adds('Lemon', null, 'Juice of half a lemon');
    expect(candidate('juice of 1/2 lemon', 3).quantity).toBe(2);
  });

  it('foods that only look like a portion keep their name', () => {
    adds('Half And Half', null, '1 cup half and half');
    adds('Strip Steak', 1, '1 strip steak');
    adds('Bay Leaves', 2, '2 bay leaves');
    adds('Cinnamon Sticks', 2, '2 cinnamon sticks');
    adds('Orange Juice', null, '1 cup orange juice');
  });

  it('water starts unticked', () => {
    expect(selectedByDefault(candidate('2 cups water'))).toBe(false);
    expect(selectedByDefault(candidate('1/4 cup warm water'))).toBe(false);
    expect(selectedByDefault(candidate('1 bottle sparkling water'))).toBe(true);
    expect(selectedByDefault(candidate('1 onion'))).toBe(true);
  });
});
