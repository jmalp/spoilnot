// Insights (DESIGN 5.7), ported from feature/insights/domain: monthly counts, the mood line, the streak and the best
// month. Counts are of batches (one per purchase), not quantities, because units differ.
import type { Observable } from 'rxjs';
import { CATEGORIES, DISCARD_REASONS, type Category, type DiscardReason } from '../pantry/models';
import { daysBetween, plusMonths, yearMonthOf, type LocalDate, type YearMonth } from '../time';

export type MonthStats = {
  month: YearMonth;
  used: number;
  thrown: Partial<Record<DiscardReason, number>>;
  /** Day of the month to batches thrown away that day, for the streak. */
  thrownByDay: Record<number, number>;
  /** Batches used up 0–3 days before their expiry date ("rescued in time"). */
  usedRescued?: number;
  /** Thrown-away batches by category, for repeat-waste insights. */
  thrownByCategory?: Partial<Record<Category, number>>;
  /** Exact latest throw-away date recorded on this month doc (fixes the 6-month streak cap). */
  lastThrownDate?: LocalDate | null;
};

export const monthStats = (
  month: YearMonth,
  used = 0,
  thrown: Partial<Record<DiscardReason, number>> = {},
  thrownByDay: Record<number, number> = {},
  extra: {
    usedRescued?: number;
    thrownByCategory?: Partial<Record<Category, number>>;
    lastThrownDate?: LocalDate | null;
  } = {},
): MonthStats => ({
  month,
  used,
  thrown,
  thrownByDay,
  ...(extra.usedRescued ? { usedRescued: extra.usedRescued } : {}),
  ...(extra.thrownByCategory && Object.keys(extra.thrownByCategory).length > 0
    ? { thrownByCategory: extra.thrownByCategory }
    : {}),
  ...(extra.lastThrownDate ? { lastThrownDate: extra.lastThrownDate } : {}),
});

export const MonthTotals = {
  thrown: (m: MonthStats): number => Object.values(m.thrown).reduce((sum, n) => sum + (n ?? 0), 0),
  total: (m: MonthStats): number => m.used + MonthTotals.thrown(m),
  /** Share of finished batches that were used, 0 to 1; null when nothing was finished. */
  usedShare(m: MonthStats): number | null {
    const total = MonthTotals.total(m);
    return total === 0 ? null : m.used / total;
  },
};

export interface StatsRepository {
  /** The months from [from] on that have any counts, oldest first. Months without a document are left out. */
  observeMonths(householdId: string, from: YearMonth): Observable<MonthStats[]>;
}

/** How this month went, for the friendly line on the Home card and Insights. */
export type Mood = 'nothingYet' | 'great' | 'good' | 'okay' | 'low';

/** Month-over-month waste comparison between the current month and the immediately preceding month. */
export type WasteComparison = {
  previousMonth: YearMonth;
  currentThrown: number;
  previousThrown: number;
  /** Positive means more waste than last month; negative means fewer items wasted. */
  diff: number;
  /** Absolute percentage change relative to previousThrown, or null when previousThrown === 0. */
  percentChange: number | null;
};

/** What the Insights screen and the Home card show. */
export type InsightsSummary = {
  current: MonthStats;
  mood: Mood;
  /** The last [Insights.MONTHS] months, oldest first, with empty months filled in. */
  months: MonthStats[];
  /** Thrown-away batches over those months by reason, most first; reasons with none are left out. */
  reasons: [DiscardReason, number][];
  /**
   * Days since the last batch was thrown away (0 when it was today); null when nothing was finished in the period.
   * When nothing was thrown away at all, it counts the days since counting began, today included: the first month
   * with counts, or the household's first day when that is later (review UI-03).
   */
  daysWithoutWaste: number | null;
  /** True when [daysWithoutWaste] counts from the start of the tracked period (nothing thrown away yet). */
  neverThrown: boolean;
  /** Longest consecutive waste-free streak in days across all stored months; null when nothing was tracked. */
  bestStreak: number | null;
  /** Thrown-away batches over the 6-month window by category, most first. */
  thrownByCategory: [Category, number][];
  /** The month with the highest used share (at least [Insights.BEST_MONTH_MIN] batches), if two months qualify. */
  bestMonth: MonthStats | null;
  /** Month-over-month waste comparison when both this month and last month have tracked activity. */
  wasteComparison?: WasteComparison | null;
};

const dayOf = (month: YearMonth, day: number): LocalDate => `${month}-${String(day).padStart(2, '0')}`;

export const Insights = {
  /** The chart covers this many months, including the current one. */
  MONTHS: 6,
  /** A month needs this many finished batches to be the best month. */
  BEST_MONTH_MIN: 5,
  /** Earliest month ID queried by Insights so streaks aren't capped at 6 months (1 tiny doc per month). */
  ALL_TIME: '2020-01' as YearMonth,

  /** The first month the chart covers. */
  firstMonth: (today: LocalDate): YearMonth => plusMonths(yearMonthOf(today), -(Insights.MONTHS - 1)),

  mood(stats: MonthStats): Mood {
    const share = MonthTotals.usedShare(stats);
    if (share === null) return 'nothingYet';
    if (share >= 0.9) return 'great';
    if (share >= 0.75) return 'good';
    if (share >= 0.5) return 'okay';
    return 'low';
  },

  /** [stored] months as of [today]; [countingSince] is the household's first day, when it is known. */
  summary(stored: MonthStats[], today: LocalDate, countingSince: LocalDate | null = null): InsightsSummary {
    const thisMonth = yearMonthOf(today);
    const byMonth = new Map(stored.map((m) => [m.month, m]));
    const months = Array.from({ length: Insights.MONTHS }, (_, i) => {
      const month = plusMonths(thisMonth, i - (Insights.MONTHS - 1));
      return byMonth.get(month) ?? monthStats(month);
    });
    const current = months[months.length - 1]!;
    const reasons = DISCARD_REASONS.map((reason): [DiscardReason, number] => [
      reason,
      months.reduce((sum, m) => sum + (m.thrown[reason] ?? 0), 0),
    ])
      .filter(([, n]) => n > 0)
      .sort((a, b) => b[1] - a[1]);
    const thrownByCategory = CATEGORIES.map((category): [Category, number] => [
      category,
      months.reduce((sum, m) => sum + (m.thrownByCategory?.[category] ?? 0), 0),
    ])
      .filter(([, n]) => n > 0)
      .sort((a, b) => b[1] - a[1]);
    const allSorted = [...stored].sort((a, b) => (a.month < b.month ? -1 : a.month > b.month ? 1 : 0));
    const [days, never, bestStreak] = streakStats(allSorted, today, countingSince);
    const qualifying = months.filter((m) => MonthTotals.total(m) >= Insights.BEST_MONTH_MIN);
    const best =
      qualifying.length >= 2
        ? qualifying.reduce((a, b) => ((MonthTotals.usedShare(b) ?? 0) > (MonthTotals.usedShare(a) ?? 0) ? b : a))
        : null;
    const previous = months[months.length - 2];
    let wasteComparison: WasteComparison | null = null;
    if (previous && MonthTotals.total(previous) > 0 && MonthTotals.total(current) > 0) {
      const currentThrown = MonthTotals.thrown(current);
      const previousThrown = MonthTotals.thrown(previous);
      const diff = currentThrown - previousThrown;
      wasteComparison = {
        previousMonth: previous.month,
        currentThrown,
        previousThrown,
        diff,
        percentChange: previousThrown <= 0 ? null : Math.round((Math.abs(diff) / previousThrown) * 100),
      };
    }
    return {
      current,
      mood: Insights.mood(current),
      months,
      reasons,
      daysWithoutWaste: days,
      neverThrown: never,
      bestStreak,
      thrownByCategory,
      bestMonth: best,
      wasteComparison,
    };
  },
};

function throwDatesOf(months: MonthStats[], today: LocalDate): LocalDate[] {
  const dates = new Set<LocalDate>();
  for (const m of months) {
    let anyDay = false;
    for (const [day, n] of Object.entries(m.thrownByDay)) {
      if (n > 0) {
        const d = dayOf(m.month, Number(day));
        if (d <= today) {
          dates.add(d);
          anyDay = true;
        }
      }
    }
    if (!anyDay && MonthTotals.thrown(m) > 0 && m.lastThrownDate && m.lastThrownDate <= today) {
      dates.add(m.lastThrownDate);
    }
  }
  return [...dates].sort();
}

// Counting starts with the first month with counts, and never before countingSince, the household's first day: the
// days before it existed weren't waste-free, they weren't counted (DESIGN 5.7, review UI-03).
function streakStats(
  months: MonthStats[],
  today: LocalDate,
  countingSince: LocalDate | null,
): [number | null, boolean, number | null] {
  const throws = throwDatesOf(months, today);
  const first = months.find((m) => MonthTotals.total(m) > 0);
  const firstDay = first ? dayOf(first.month, 1) : null;
  const start = firstDay && countingSince && countingSince > firstDay ? countingSince : firstDay;
  if (throws.length === 0) {
    if (!start) return [null, false, null];
    const run = start <= today ? daysBetween(start, today) + 1 : 0;
    return [run, true, run];
  }
  const lastThrown = throws[throws.length - 1]!;
  const current = daysBetween(lastThrown, today);
  let best = current;
  // Gap before the first recorded throw (from when counting began).
  if (start && start < throws[0]!) best = Math.max(best, daysBetween(start, throws[0]!));
  // Gaps between consecutive throw dates (strictly between them: throw on day 1 and day 10 -> 8 waste-free days).
  for (let i = 1; i < throws.length; i++) {
    best = Math.max(best, Math.max(0, daysBetween(throws[i - 1]!, throws[i]!) - 1));
  }
  return [current, false, best];
}
