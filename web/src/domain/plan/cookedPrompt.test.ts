import { expect, test } from 'vitest';
import { addDays } from '../time';
import { CookedPrompt } from './cookedPrompt';
import { meal, THURSDAY } from './fixtures';
import type { PlannedMeal } from './models';

const dinner = (over: Partial<PlannedMeal> = {}): PlannedMeal => ({ ...meal('tacos'), recipeId: 'r', ...over });
const ask = (m: PlannedMeal, daysLater: number, hour: number, no: string[] = []) =>
  CookedPrompt.meal([m], new Set(['r']), new Set(no), addDays(THURSDAY, daysLater), hour)?.id ?? null;

test('asks after dinner, through the night and the next morning', () => {
  expect(ask(dinner(), 0, 19)).toBeNull();
  expect(ask(dinner(), 0, 20)).toBe('tacos');
  expect(ask(dinner(), 1, 0)).toBe('tacos');
  expect(ask(dinner(), 1, 11)).toBe('tacos');
  expect(ask(dinner(), 1, 12)).toBeNull();
  expect(ask(dinner(), 2, 8)).toBeNull();
});

test('only a dinner from a saved recipe that nobody answered for', () => {
  expect(ask(dinner({ slot: 'lunch' }), 0, 21)).toBeNull();
  expect(ask(dinner({ recipeId: null }), 0, 21)).toBeNull();
  expect(ask(dinner({ recipeId: 'gone' }), 0, 21)).toBeNull();
  expect(ask(dinner({ cookedAt: 1 }), 0, 21)).toBeNull();
  expect(ask(dinner(), 0, 21, ['tacos'])).toBeNull();
});
