// Mirrors FoodLifeTest: typical days and places for food (DESIGN 5.2).
import { expect, it } from 'vitest';
import type { Category } from '../pantry/models';
import { FoodLife } from './foodLife';

const estimate = (name: string, category: Category) => {
  const location = FoodLife.location(name, category);
  return [location, FoodLife.estimate(name, category, location)];
};

it("gives common foods their own days and place, not their category's", () => {
  expect(estimate('Baby spinach', 'produce')).toEqual(['fridge', 5]);
  expect(estimate('Potatoes', 'produce')).toEqual(['pantry', 30]);
  expect(estimate('Sweet potatoes', 'produce')).toEqual(['pantry', 21]);
  expect(estimate('Chicken thighs', 'meat_fish')).toEqual(['fridge', 2]);
  expect(estimate('Large eggs', 'dairy')).toEqual(['fridge', 28]);
});

it("uses the category's days for other food, and counts a food only in its own category", () => {
  expect(estimate('Romanesco', 'produce')).toEqual(['fridge', 7]);
  expect(estimate('Frozen spinach', 'frozen')).toEqual(['freezer', 90]);
  expect(estimate('Potato chips', 'snacks')).toEqual(['pantry', 60]);
  expect(estimate('Chicken broth', 'pantry_staples')[1]).toBeNull();
});

it('gives no estimate to food that keeps for months or to unknown things', () => {
  expect(estimate('Rice', 'pantry_staples')[1]).toBeNull();
  expect(estimate('Batteries', 'other')[1]).toBeNull();
  // The form still suggests it.
  expect(FoodLife.days('Rice', 'pantry_staples', 'pantry')).toBe(180);
});

it("uses the category's days for a food moved elsewhere", () => {
  expect(FoodLife.days('Potatoes', 'produce', 'fridge')).toBe(7);
  expect(FoodLife.days('Chicken', 'meat_fish', 'freezer')).toBe(90);
});
