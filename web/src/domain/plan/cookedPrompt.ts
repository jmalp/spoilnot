// When Home asks "Did you cook this?" about a planned dinner (DESIGN 5.9), ported from CookedPrompt.
import { addDays, type LocalDate } from '../time';
import type { PlannedMeal } from './models';

export const CookedPrompt = {
  /** Dinner is over: ask about today's. */
  FROM_HOUR: 20,
  /** Until then the next morning, ask about yesterday's. */
  UNTIL_HOUR: 12,

  /** The dinner to ask about: from a saved recipe, not marked cooked, and not answered with No. */
  meal(
    meals: PlannedMeal[],
    recipeIds: ReadonlySet<string>,
    answeredNo: ReadonlySet<string>,
    today: LocalDate,
    hour: number,
  ): PlannedMeal | null {
    if (hour < CookedPrompt.FROM_HOUR && hour >= CookedPrompt.UNTIL_HOUR) return null;
    const date = hour >= CookedPrompt.FROM_HOUR ? today : addDays(today, -1);
    return (
      meals
        .filter(
          (m) =>
            m.date === date &&
            m.slot === 'dinner' &&
            m.cookedAt === null &&
            m.recipeId !== null &&
            recipeIds.has(m.recipeId) &&
            !answeredNo.has(m.id),
        )
        .sort((a, b) => a.position - b.position)[0] ?? null
    );
  },
};
