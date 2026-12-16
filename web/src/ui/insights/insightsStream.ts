import { combineLatest, distinctUntilChanged, map, switchMap, type Observable } from 'rxjs';
import { retryLoading } from '../../domain/load';
import { Insights, type InsightsSummary, type MonthStats, type StatsRepository } from '../../domain/insights/insights';
import type { LocalDate, YearMonth } from '../../domain/time';

/**
 * The household's summary from [from] on, recomputed when the day changes (insightsFlow). Home asks for the current
 * month only (one document per open); the Insights screen for all stored months.
 */
export function insights$(
  stats: StatsRepository,
  householdId: string,
  today$: Observable<LocalDate>,
  from: (today: LocalDate) => YearMonth,
): Observable<InsightsSummary> {
  const first$ = today$.pipe(map(from), distinctUntilChanged());
  return combineLatest([
    first$.pipe(
      switchMap((first) => stats.observeMonths(householdId, first).pipe(retryLoading(undefined, [] as MonthStats[]))),
    ),
    today$,
  ]).pipe(map(([months, day]) => Insights.summary(months, day)));
}
