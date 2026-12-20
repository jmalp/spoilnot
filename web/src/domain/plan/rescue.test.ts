import { describe, expect, it } from 'vitest';
import { batch, product, TODAY } from '../pantry/fixtures';
import { recipe } from '../recipes/fixtures';
import { MealWeek } from './week';
import { planRescueWeek } from './rescue';

describe('planRescueWeek', () => {
  it('fills open dinners from today onward prioritizing expiring ingredients', () => {
    const spinach = product('p_spinach', { name: 'Baby Spinach', category: 'produce' });
    const pantry = {
      products: [spinach],
      batches: [batch('b1', spinach.id, { name: spinach.name, inDays: 1 })],
      fromCache: false,
    };
    const curry = recipe('r_curry', {
      title: 'Spinach Curry',
      ingredients: ['1 bag baby spinach'],
    });
    const days = MealWeek.build('2026-10-11', [], TODAY);
    const result = planRescueWeek(days, [curry], pantry, TODAY);
    expect(result).toHaveLength(1);
    expect(result[0]!.date).toBe(TODAY);
    expect(result[0]!.slot).toBe('dinner');
    expect(result[0]!.recipe.id).toBe('r_curry');
  });
});
