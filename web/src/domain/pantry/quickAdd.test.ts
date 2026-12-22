import { describe, expect, it } from 'vitest';
import type { Product } from './models';
import { parsePantryQuickAdd } from './quickAdd';

const TODAY = '2026-12-18';

function makeProduct(overrides: Partial<Product> = {}): Product {
  return {
    id: 'p1',
    name: 'Whole Milk',
    nameKey: 'whole milk',
    category: 'dairy',
    defaultLocation: 'fridge',
    unit: 'l',
    minQuantity: 1,
    autoAddToGrocery: true,
    buyQuantity: 2,
    restockArmed: true,
    typicalShelfLifeDays: 10,
    recentShelfLifeDays: [10],
    createdAt: 1,
    lastAddedQuantity: 2,
    aliases: [],
    openedShelfLifeDays: 4,
    ...overrides,
  };
}

describe('parsePantryQuickAdd', () => {
  it('parses quantity, name, built-in location, and relative expiry in days', () => {
    const draft = parsePantryQuickAdd('2 milk fridge +7d', TODAY, [], new Set());
    expect(draft).toMatchObject({
      name: 'Milk',
      quantity: 2,
      unit: 'pcs',
      location: 'fridge',
      expiryDate: '2026-12-25',
      category: 'dairy',
    });
  });

  it('parses unit attached to quantity, pantry location, and months expiry', () => {
    const draft = parsePantryQuickAdd('500g rice pantry +6m', TODAY, [], new Set());
    expect(draft).toMatchObject({
      name: 'Rice',
      quantity: 500,
      unit: 'g',
      location: 'pantry',
      expiryDate: '2027-06-18',
    });
  });

  it('parses weeks and years expiry offsets', () => {
    expect(parsePantryQuickAdd('eggs +2w', TODAY, [], new Set())?.expiryDate).toBe('2027-01-01');
    expect(parsePantryQuickAdd('honey +1y', TODAY, [], new Set())?.expiryDate).toBe('2027-12-18');
  });

  it('matches custom household locations longest-first', () => {
    const draft = parsePantryQuickAdd('3 steaks garage freezer +3m', TODAY, [], new Set(), [
      'Garage',
      'Garage Freezer',
    ]);
    expect(draft).toMatchObject({
      name: 'Steaks',
      quantity: 3,
      location: 'Garage Freezer',
      expiryDate: '2027-03-18',
    });
  });

  it('reuses existing product defaults, shelf-life suggestion, and locked unit when in stock', () => {
    const product = makeProduct();
    const draft = parsePantryQuickAdd('3 whole milk', TODAY, [product], new Set(['p1']));
    expect(draft).toMatchObject({
      name: 'Whole Milk',
      quantity: 3,
      unit: 'l',
      location: 'fridge',
      category: 'dairy',
      expiryDate: '2026-12-28',
      autoAddToGrocery: true,
      minQuantity: 1,
      buyQuantity: 2,
    });
  });

  it('drops an inline note and keeps the name (pantry items have no notes, DESIGN 20.10)', () => {
    const milk = parsePantryQuickAdd('milk - organic', TODAY, [], new Set());
    expect(milk).toMatchObject({ name: 'Milk' });
    expect(milk).not.toHaveProperty('note');
    const draft = parsePantryQuickAdd('2 lb chicken (organic) freezer +3m', TODAY, [], new Set());
    expect(draft).toMatchObject({
      name: 'Chicken',
      quantity: 2,
      unit: 'lb',
      location: 'freezer',
      expiryDate: '2027-03-18',
    });
  });

  it('returns null for empty or token-only inputs', () => {
    expect(parsePantryQuickAdd('   ', TODAY, [], new Set())).toBeNull();
    expect(parsePantryQuickAdd('+7d', TODAY, [], new Set())).toBeNull();
  });
});
