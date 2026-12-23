import { expect, test } from 'vitest';
import { batch, product, TODAY } from '../pantry/fixtures';
import type { PantryData } from '../pantry/models';
import { addDays } from '../time';
import { BuyHints } from './buyHints';

const milk = { ...product('milk'), aliases: ['whole milk'] };
const hint = (name: string, data: Partial<PantryData>) =>
  BuyHints.of(name, { products: [milk], batches: [], fromCache: false, ...data }, TODAY);

test("says what is at home, by name or by a recipe's name", () => {
  const batches = [
    batch('a', 'milk', { quantity: 2 }),
    batch('b', 'milk', { quantity: 1, inDays: null }),
    batch('c', 'milk', { quantity: 4, inDays: -1 }),
  ];
  expect(hint('MILK ', { batches })).toEqual({ have: 3, unit: 'pcs', thrown: null });
  expect(hint('Whole milk', { batches })).toEqual({ have: 3, unit: 'pcs', thrown: null });
  expect(hint('Eggs', { batches })).toBeNull();
  expect(hint('Milk', { batches: [batch('a', 'milk', { quantity: 0 })] })).toBeNull();
});

test('three days in the last sixty is often', () => {
  const thrown = (...daysAgo: number[]) =>
    hint('Milk', { products: [{ ...milk, thrownOn: daysAgo.map((d) => addDays(TODAY, -d)) }] });
  expect(thrown(0, 10, 59)).toEqual({ have: null, unit: 'pcs', thrown: 3 });
  expect(thrown(0, 10, 60)).toBeNull();
  expect(thrown(5, 5, 5)).toBeNull();
});
