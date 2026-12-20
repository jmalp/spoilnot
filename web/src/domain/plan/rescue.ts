// Picks saved recipes to fill empty dinner slots from today through the end of the displayed week (RescueWeekPlanner).
import type { PantryData } from '../pantry/models';
import { RecipeBox } from '../recipes/box';
import { UseItUp } from '../recipes/cooking';
import type { Recipe } from '../recipes/models';
import { compareStrings, type LocalDate } from '../time';
import type { MealSlot } from './models';
import { PlanDays, type PlanDay } from './week';

export type RescueAssignment = { date: LocalDate; slot: MealSlot; recipe: Recipe };

export function planRescueWeek(
  days: readonly PlanDay[],
  recipes: readonly Recipe[],
  pantry: PantryData,
  today: LocalDate,
  maxAssignments = 7,
): RescueAssignment[] {
  if (recipes.length === 0) return [];
  const openDates = days
    .filter((d) => d.date >= today && PlanDays.meals(d).every((m) => m.slot !== 'dinner'))
    .map((d) => d.date)
    .slice(0, maxAssignments);
  if (openDates.length === 0) return [];

  const alreadyPlanned = new Set<string>();
  for (const day of days) {
    for (const meal of PlanDays.meals(day)) {
      if (meal.recipeId) alreadyPlanned.add(meal.recipeId);
    }
  }

  const expiringRanked = UseItUp.suggestions([...recipes], pantry, today, alreadyPlanned).map((s) => s.recipe);
  const expiringIds = new Set(expiringRanked.map((r) => r.id));

  const remaining = recipes.filter((r) => !alreadyPlanned.has(r.id) && !expiringIds.has(r.id));
  const stockMatches = RecipeBox.stockMatches(remaining, pantry, today);
  const stockRanked = remaining
    .map((recipe) => ({ recipe, match: stockMatches.get(recipe.id) }))
    .filter(
      (e): e is { recipe: Recipe; match: NonNullable<typeof e.match> } =>
        !!e.match && e.match.total > 0 && e.match.matched > 0,
    )
    .sort(
      (a, b) =>
        b.match.percent - a.match.percent ||
        a.match.missing - b.match.missing ||
        Number(b.recipe.favorite) - Number(a.recipe.favorite) ||
        compareStrings(a.recipe.content.title.toLowerCase(), b.recipe.content.title.toLowerCase()),
    )
    .map((e) => e.recipe);

  const candidates = [...expiringRanked, ...stockRanked];
  const assignments: RescueAssignment[] = [];
  for (let i = 0; i < Math.min(openDates.length, candidates.length); i++) {
    assignments.push({ date: openDates[i]!, slot: 'dinner', recipe: candidates[i]! });
  }
  return assignments;
}
