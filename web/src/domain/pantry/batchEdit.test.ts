import { expect, it } from 'vitest';
import { addDays } from '../time';
import { batch, TODAY } from './fixtures';
import { batchEditOf, datedEdit } from './models';

it('an estimated date stops being one when it changes, and only then', () => {
  const before = batchEditOf({ ...batch('b1', 'milk', { inDays: 5 }), estimated: true });
  expect(datedEdit(before, addDays(TODAY, 5)).estimated).toBe(true);
  expect(datedEdit(before, addDays(TODAY, 8)).estimated).toBe(false);
  expect(datedEdit(before, null).estimated).toBe(false);
});
