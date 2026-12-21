import { combineLatest, distinctUntilChanged, map, of, switchMap, type Observable } from 'rxjs';
import { retryLoading } from '../../domain/load';
import { Insights, type InsightsSummary, type MonthStats, type StatsRepository } from '../../domain/insights/insights';
import type { LocalDate, YearMonth } from '../../domain/time';

/**
 * The household's summary from [from] on, recomputed when the day changes (insightsFlow). Home asks for the current
 * month only (one document per open); the Insights screen for all stored months, with [countingSince$] the household's
 * first day, so no streak starts before the household existed (review UI-03).
 */
export function insights$(
  stats: StatsRepository,
  householdId: string,
  today$: Observable<LocalDate>,
  from: (today: LocalDate) => YearMonth,
  countingSince$: Observable<LocalDate | null> = of(null),
): Observable<InsightsSummary> {
  const first$ = today$.pipe(map(from), distinctUntilChanged());
  return combineLatest([
    first$.pipe(
      switchMap((first) => stats.observeMonths(householdId, first).pipe(retryLoading(undefined, [] as MonthStats[]))),
    ),
    today$,
    countingSince$,
  ]).pipe(map(([months, day, since]) => Insights.summary(months, day, since)));
}
