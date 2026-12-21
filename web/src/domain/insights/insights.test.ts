// Ported from InsightsTest.
import { describe, expect, it } from 'vitest';
import { plusMonths } from '../time';
import { Insights, monthStats, MonthTotals } from './insights';
import { StatsChanges } from './stats';

const today = '2026-10-18';
const october = '2026-10';

describe('Insights', () => {
  it("the share used and the mood follow the month's counts", () => {
    expect(MonthTotals.usedShare(monthStats(october))).toBeNull();
    expect(Insights.mood(monthStats(october))).toBe('nothingYet');
    expect(Insights.mood(monthStats(october, 9, { expired: 1 }))).toBe('great');
    expect(Insights.mood(monthStats(october, 3, { expired: 1 }))).toBe('good');
    expect(Insights.mood(monthStats(october, 1, { expired: 1 }))).toBe('okay');
    expect(Insights.mood(monthStats(october, 1, { spoiled: 2 }))).toBe('low');
    expect(MonthTotals.usedShare(monthStats(october, 4))).toBe(1);
  });

  it('six months oldest first, with empty months filled in', () => {
    const summary = Insights.summary([monthStats('2026-07', 3), monthStats(october, 2)], today);
    expect(summary.months.map((m) => m.month)).toEqual([5, 4, 3, 2, 1, 0].map((back) => plusMonths(october, -back)));
    expect(summary.months.map((m) => m.used)).toEqual([0, 0, 3, 0, 0, 2]);
    expect(summary.current.used).toBe(2);
    expect(Insights.firstMonth(today)).toBe('2026-05');
  });

  it('reasons add up over the months, most first, without empty ones', () => {
    const summary = Insights.summary(
      [monthStats('2026-09', 0, { expired: 1, other: 1 }), monthStats(october, 0, { expired: 2, spoiled: 1 })],
      today,
    );
    expect(summary.reasons).toEqual([
      ['expired', 3],
      ['spoiled', 1],
      ['other', 1],
    ]);
  });

  it('the streak counts days since the last throw away, across months', () => {
    const lastMonth = monthStats('2026-09', 0, { expired: 1 }, { 28: 1 });
    const summary = Insights.summary([lastMonth, monthStats(october, 5)], today);
    expect(summary.daysWithoutWaste).toBe(20); // September 28 to October 18
    expect(summary.neverThrown).toBe(false);

    const today0 = monthStats(october, 0, { spoiled: 1 }, { 18: 1, 2: 0 });
    expect(Insights.summary([today0], today).daysWithoutWaste).toBe(0);
  });

  it('with nothing thrown away the streak counts from the first month with counts', () => {
    const summary = Insights.summary([monthStats('2026-09', 2)], today);
    expect(summary.daysWithoutWaste).toBe(48); // September 1 to October 18, both included
    expect(summary.neverThrown).toBe(true);
    expect(Insights.summary([], today).daysWithoutWaste).toBeNull();
  });

  // Days before the household existed were never counted, so no streak includes them (DESIGN 5.7, review UI-03).
  it('the streak starts no earlier than the day counting began', () => {
    const thrownToday = monthStats(october, 1, { spoiled: 1 }, { 18: 1 });
    expect(Insights.summary([thrownToday], today, today).bestStreak).toBe(0); // not 17, October 1 to 17
    expect(Insights.summary([thrownToday], today, '2026-10-12').bestStreak).toBe(6); // October 12 to 17

    const nothingThrown = Insights.summary([monthStats(october, 2)], today, '2026-10-12');
    expect(nothingThrown.daysWithoutWaste).toBe(7); // October 12 to 18, both included
    expect(nothingThrown.bestStreak).toBe(7);
    expect(nothingThrown.neverThrown).toBe(true);

    // A household older than its counts still counts from the first month with counts.
    expect(Insights.summary([monthStats('2026-09', 2)], today, '2025-03-01').daysWithoutWaste).toBe(48);
  });

  it('a throw away dated after today (another time zone) does not end the streak early', () => {
    const tomorrow = monthStats(october, 0, { other: 1 }, { 19: 1, 10: 1 });
    expect(Insights.summary([tomorrow], today).daysWithoutWaste).toBe(8);
  });

  it('the best month needs two months with enough batches', () => {
    const sept = monthStats('2026-09', 9, { expired: 1 });
    const aug = monthStats('2026-08', 4, { expired: 1 });
    const small = monthStats(october, 2);
    expect(Insights.summary([sept, small], today).bestMonth).toBeNull();
    expect(Insights.summary([aug, sept, small], today).bestMonth).toEqual(sept);
  });

  it('undo reverses a count in the same month', () => {
    const counted = StatsChanges.thrownAway('2026-10-31', 'expired');
    expect(StatsChanges.undo(counted)).toEqual({
      type: 'stats.countThrownAway',
      month: october,
      counter: october,
      day: 31,
      reason: 'expired',
      delta: -1,
    });
    expect(StatsChanges.undo(StatsChanges.usedUp(today))).toEqual({
      type: 'stats.countUsedUp',
      month: october,
      counter: october,
      delta: -1,
    });
    expect(StatsChanges.undo(StatsChanges.usedUp(today, 1, true))).toEqual({
      type: 'stats.countUsedUp',
      month: october,
      counter: october,
      delta: -1,
      rescued: true,
    });
    expect(StatsChanges.undo(StatsChanges.thrownAway('2026-10-31', 'expired', 1, 'dairy'))).toEqual({
      type: 'stats.countThrownAway',
      month: october,
      counter: october,
      day: 31,
      reason: 'expired',
      category: 'dairy',
      date: '2026-10-31',
      delta: -1,
    });
  });

  it('tracks streaks past 6 months, best streak across gaps, and thrownByCategory', () => {
    const oldMonth = monthStats('2026-01', 4, { expired: 1 }, { 10: 1 });
    const recentMonth = monthStats('2026-09', 5, { spoiled: 1 }, { 20: 1 }, { thrownByCategory: { dairy: 2 } });
    const curr = monthStats(
      october,
      3,
      { expired: 1 },
      { 15: 1 },
      { usedRescued: 2, thrownByCategory: { dairy: 1, produce: 2 } },
    );
    const summary = Insights.summary([oldMonth, recentMonth, curr], today);
    // Current streak is Oct 15 -> Oct 18 = 3 days; best streak is Jan 10 -> Sep 20 minus 1 = 252 days!
    expect(summary.daysWithoutWaste).toBe(3);
    expect(summary.bestStreak).toBe(252);
    expect(summary.current.usedRescued).toBe(2);
    expect(summary.thrownByCategory).toEqual([
      ['dairy', 3],
      ['produce', 2],
    ]);
  });

  it('computes month-over-month waste comparison when previous month has data', () => {
    const sept = monthStats('2026-09', 5, { expired: 5 });
    const oct = monthStats(october, 7, { expired: 3 });
    expect(Insights.summary([sept, oct], today).wasteComparison).toEqual({
      previousMonth: '2026-09',
      currentThrown: 3,
      previousThrown: 5,
      diff: -2,
      percentChange: 40,
    });
    expect(Insights.summary([oct], today).wasteComparison).toBeNull();
  });
});
