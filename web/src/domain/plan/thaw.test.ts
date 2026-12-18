import { describe, expect, it } from 'vitest';
import type { PantryData, Product, StockBatch } from '../pantry/models';
import { NameKey } from '../pantry/rules';
import type { Recipe } from '../recipes/models';
import type { PlannedMeal } from './models';
import { ThawHints } from './thaw';

const today = '2026-12-18';
const tomorrow = '2026-12-19';

const product = (id: string, name: string): Product => ({
  id,
  name,
  nameKey: NameKey.of(name),
  category: 'meat_fish',
  defaultLocation: 'freezer',
  unit: 'g',
  minQuantity: null,
  autoAddToGrocery: false,
  buyQuantity: null,
  restockArmed: false,
  typicalShelfLifeDays: null,
  recentShelfLifeDays: [],
  shelfLifeByLocation: {},
  lastAddedQuantity: null,
  openedShelfLifeDays: null,
  aliases: [],
  preferredListId: null,
  thrownCount: 0,
  createdAt: null,
});

const batch = (id: string, p: Product, location: string): StockBatch => ({
  id,
  productId: p.id,
  productName: p.name,
  unit: p.unit,
  category: p.category,
  quantity: 500,
  expiryDate: '2027-01-15',
  dateType: 'best_before',
  location,
  note: null,
  openedOn: null,
  createdAt: null,
  pendingSync: false,
});

const recipe = (id: string, title: string, ingredients: string[]): Recipe => ({
  id,
  content: {
    title,
    sourceUrl: null,
    sourceName: null,
    imageUrl: null,
    description: null,
    servings: 4,
    servingsText: null,
    prepMinutes: null,
    cookMinutes: null,
    totalMinutes: null,
    ingredients: ingredients.map((raw) => ({ raw, qty: null, unit: null, name: null, group: null })),
    steps: [],
    notes: null,
    tags: [],
    importMethod: 'manual',
  },
  favorite: false,
  rating: null,
  createdAt: null,
  createdBy: null,
});

const meal = (id: string, date: string, r: Recipe, cookedAt: number | null = null): PlannedMeal => ({
  id,
  date,
  slot: 'dinner',
  position: 0,
  recipeId: r.id,
  title: r.content.title,
  servings: 4,
  cooks: [],
  note: null,
  cookedAt,
  cookedBy: null,
  createdAt: null,
  createdBy: null,
  pendingSync: false,
});

describe('ThawHints', () => {
  it('flags freezer-only stock needed for tomorrows meal', () => {
    const chicken = product('p1', 'Chicken breast');
    const b1 = batch('b1', chicken, 'freezer');
    const curry = recipe('r1', 'Chicken Curry', ['500 g chicken breast', '1 onion']);
    const pantry: PantryData = { products: [chicken], batches: [b1], fromCache: false };
    const hints = ThawHints.forTomorrow([meal('m1', tomorrow, curry)], [curry], pantry, today);
    expect(hints).toHaveLength(1);
    expect(hints[0]?.product.name).toBe('Chicken breast');
    expect(hints[0]?.mealTitle).toBe('Chicken Curry');
  });

  it('skips when already thawed in fridge', () => {
    const chicken = product('p1', 'Chicken breast');
    const pantry: PantryData = {
      products: [chicken],
      batches: [batch('b1', chicken, 'freezer'), batch('b2', chicken, 'fridge')],
      fromCache: false,
    };
    const curry = recipe('r1', 'Chicken Curry', ['500 g chicken breast']);
    expect(ThawHints.forTomorrow([meal('m1', tomorrow, curry)], [curry], pantry, today)).toEqual([]);
  });
});
