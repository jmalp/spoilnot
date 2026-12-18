import { useId, useMemo, useState } from 'react';
import { catchError, map, of } from 'rxjs';
import { useObservable, useToday } from '../../core/hooks';
import { plural, str } from '../../core/i18n';
import { useHouseholdSession, useServices } from '../../core/services';
import {
  Insights,
  MonthTotals,
  type InsightsSummary,
  type MonthStats,
  type WasteComparison,
} from '../../domain/insights/insights';
import { DISCARD_REASONS, type Product } from '../../domain/pantry/models';
import type { YearMonth } from '../../domain/time';
import { AccentCard, Icon, LeafBadge, PlainCard, Progress } from '../kit';
import { categoryLabel, reasonLabel } from '../pantry/labels';
import { DetailScaffold } from '../Scaffold';
import { LegendItem, MonthBars, ON_PRIMARY_RING, OnPrimaryLegend, ReasonBars, UsageRing } from './Charts';
import { insights$ } from './insightsStream';
import { monthName, moodText, percent, streakParts } from './labels';
import './insights.css';

/**
 * Your kitchen (DESIGN 5.7, 19.8; InsightsPage in the app): a pushed screen with this month's name above its title,
 * then this month on the primary card, the last six months, the streak and why things were thrown away.
 */
export function InsightsScreen({ onBack }: { onBack: () => void }) {
  const me = useHouseholdSession();
  const { stats, pantry, clock } = useServices();
  const today = useToday(clock);
  // Read all stored months (1 tiny doc per month) so streaks are never capped at 6 months.
  const summary = useObservable(
    useMemo(() => insights$(stats, me.householdId, of(today), () => Insights.ALL_TIME), [stats, me.householdId, today]),
    null,
  );
  // Cached products only (zero extra server reads) for top repeat-wasted items.
  const cachedProducts = useObservable<Product[]>(
    useMemo(
      () =>
        pantry.observeCached(me.householdId).pipe(
          map((d) => d.products),
          catchError(() => of([] as Product[])),
        ),
      [pantry, me.householdId],
    ),
    [],
  );
  const repeatProducts = useMemo(
    () =>
      cachedProducts
        .filter((p) => (p.thrownCount ?? 0) > 0)
        .sort((a, b) => (b.thrownCount ?? 0) - (a.thrownCount ?? 0) || a.name.localeCompare(b.name))
        .slice(0, 3)
        .map((p): [string, number] => [p.name, p.thrownCount ?? 0]),
    [cachedProducts],
  );
  const rescuedProducts = useMemo(
    () =>
      cachedProducts
        .filter((p) => (p.rescuedCount ?? 0) > 0)
        .sort((a, b) => (b.rescuedCount ?? 0) - (a.rescuedCount ?? 0) || a.name.localeCompare(b.name))
        .slice(0, 5)
        .map((p): [string, number] => [p.name, p.rescuedCount ?? 0]),
    [cachedProducts],
  );
  return (
    <DetailScaffold
      title={str('insights_title')}
      eyebrow={summary ? monthName(summary.current.month, 'long', summary.current.month) : undefined}
      onBack={onBack}
      header="pushed"
      testId="screen_insights"
    >
      {summary === null ? (
        <div className="sn-centered">
          <Progress />
        </div>
      ) : (
        <InsightsContent summary={summary} repeatProducts={repeatProducts} rescuedProducts={rescuedProducts} />
      )}
    </DetailScaffold>
  );
}

export function InsightsContent({
  summary,
  repeatProducts = [],
  rescuedProducts = [],
}: {
  summary: InsightsSummary;
  repeatProducts?: [string, number][];
  rescuedProducts?: [string, number][];
}) {
  const thisMonth = summary.current.month;
  // The latest month is selected first; tapping another shows its details (after v1).
  const [selected, setSelected] = useState(summary.months.length - 1);
  const tabIdPrefix = useId();
  const panelId = useId();
  const best = summary.bestMonth;
  return (
    <div className="sn-insights">
      <MonthCard summary={summary} />
      <PlainCard className="sn-insights-card sn-insights-card--months" data-testid="card_insights_months">
        <h2 className="t-section-title sn-insights-card__inset">{str('insights_section_months')}</h2>
        {summary.months.every((m) => MonthTotals.total(m) === 0) ? (
          <p className="t-body-large sn-insights-card__inset">{str('insights_months_none')}</p>
        ) : (
          <>
            <MonthBars
              bars={summary.months.map((m) => ({
                label: monthName(m.month, 'short', thisMonth),
                used: m.used,
                thrown: MonthTotals.thrown(m),
                description: str(
                  'insights_month_entry',
                  monthName(m.month, 'long', thisMonth),
                  m.used,
                  MonthTotals.thrown(m),
                ),
              }))}
              selected={selected}
              onSelect={setSelected}
              tabIdPrefix={tabIdPrefix}
              panelId={panelId}
              label={str('insights_section_months')}
            />
            <div className="sn-insights__legend-row sn-insights-card__inset">
              <LegendItem text={str('insights_legend_used')} thrown={false} />
              <LegendItem text={str('insights_legend_thrown')} thrown />
            </div>
            {summary.months[selected] && (
              <MonthDetails
                stats={summary.months[selected]}
                thisMonth={thisMonth}
                panelId={panelId}
                labelledBy={`${tabIdPrefix}-${selected}`}
              />
            )}
          </>
        )}
        {best && (
          <div className="sn-icon-line sn-insights-card__inset">
            <span className="c-primary">
              <Icon name="round/emoji_events" />
            </span>
            <span className="t-row-title">
              {str(
                'insights_best_month',
                monthName(best.month, 'long', thisMonth),
                percent(MonthTotals.usedShare(best)),
              )}
            </span>
          </div>
        )}
      </PlainCard>
      <StreakCard summary={summary} />
      <PlainCard className="sn-insights-card" data-testid="card_insights_reasons">
        <h2 className="t-section-title">{str('insights_section_reasons')}</h2>
        {summary.reasons.length === 0 ? (
          <p className="t-body-large">{str('insights_reasons_none')}</p>
        ) : (
          <ReasonBars reasons={summary.reasons.map(([reason, n]) => [reasonLabel(reason), n])} />
        )}
      </PlainCard>
      {rescuedProducts.length > 0 && (
        <PlainCard className="sn-insights-card" data-testid="card_insights_top_rescued">
          <h2 className="t-section-title">{str('insights_section_top_rescued')}</h2>
          <p className="t-row-supporting c-on-surface-variant">{str('insights_top_rescued_help')}</p>
          <ReasonBars reasons={rescuedProducts} />
        </PlainCard>
      )}
      {(summary.thrownByCategory.length > 0 || repeatProducts.length > 0) && (
        <PlainCard className="sn-insights-card" data-testid="card_insights_repeat_waste">
          <h2 className="t-section-title">{str('insights_section_repeat_waste')}</h2>
          {summary.thrownByCategory.length > 0 && (
            <>
              <h3 className="t-row-supporting c-on-surface-variant">{str('insights_repeat_waste_categories')}</h3>
              <ReasonBars reasons={summary.thrownByCategory.slice(0, 4).map(([cat, n]) => [categoryLabel(cat), n])} />
            </>
          )}
          {repeatProducts.length > 0 && (
            <>
              <h3 className="t-row-supporting c-on-surface-variant">{str('insights_repeat_waste_products')}</h3>
              <ReasonBars reasons={repeatProducts} />
            </>
          )}
        </PlainCard>
      )}
      <p className="t-body-small c-on-surface-variant sn-insights__note">{str('insights_counting_note')}</p>
    </div>
  );
}

/**
 * This month on primary (DESIGN 19.8), like Home's card: the percentage used large, the counts as a legend, the ring
 * at the end and the friendly sentence under them. VoiceOver reads the title, the ring's sentence and the friendly
 * one; the numbers written out aren't read again (review A11Y-07). From 1.5× text the ring goes under the numbers.
 */
function MonthCard({ summary }: { summary: InsightsSummary }) {
  const month = summary.current;
  const thrown = MonthTotals.thrown(month);
  const share = MonthTotals.usedShare(month);
  const description =
    share === null ? str('insights_ring_empty') : str('insights_ring_description', month.used, thrown, percent(share));
  return (
    <section className="sn-month-card" data-testid="card_insights_month">
      <div className={`sn-month-card__row ${share === null ? 'sn-month-card__row--empty' : ''}`}>
        <div className="sn-month-card__numbers">
          {/* onPrimary, not primaryContainer: that is under 4.5:1 on four light themes' primary (19.8). */}
          <h2 className="t-row-supporting">{str('insights_card_title')}</h2>
          {share !== null && (
            <div aria-hidden>
              <p className="t-hero-number">{str('insights_percent', percent(share))}</p>
              <OnPrimaryLegend used={month.used} thrown={thrown} />
            </div>
          )}
        </div>
        <UsageRing
          used={month.used}
          thrown={thrown}
          centerText=""
          description={description}
          size={112}
          colors={ON_PRIMARY_RING}
        />
      </div>
      <p className="t-body-large sn-month-card__mood">{moodText(summary.mood)}</p>
      {summary.wasteComparison && (
        <WasteComparisonLine cmp={summary.wasteComparison} currentMonth={summary.current.month} />
      )}
      {(month.usedRescued ?? 0) > 0 && (
        <p className="t-row-supporting sn-month-card__rescued" data-testid="insights_rescued">
          {plural('insights_rescued_in_time', month.usedRescued!, month.usedRescued!)}
        </p>
      )}
    </section>
  );
}

function WasteComparisonLine({ cmp, currentMonth }: { cmp: WasteComparison; currentMonth: YearMonth }) {
  const prevName = monthName(cmp.previousMonth, 'long', currentMonth);
  const delta = Math.abs(cmp.diff);
  const pct = cmp.percentChange;
  let icon: 'round/trending_down' | 'round/trending_up' | 'round/check_circle' = 'round/check_circle';
  let text: string;
  if (cmp.diff < 0) {
    icon = 'round/trending_down';
    text =
      pct !== null
        ? plural('insights_waste_fewer_pct', delta, delta, prevName, pct)
        : plural('insights_waste_fewer', delta, delta, prevName);
  } else if (cmp.diff > 0) {
    icon = 'round/trending_up';
    text =
      pct !== null
        ? plural('insights_waste_more_pct', delta, delta, prevName, pct)
        : plural('insights_waste_more', delta, delta, prevName);
  } else if (cmp.currentThrown === 0) {
    text = str('insights_waste_still_zero', prevName);
  } else {
    text = str('insights_waste_same', prevName);
  }
  return (
    <p className="t-row-supporting sn-month-card__mom" data-testid="insights_mom_waste">
      <Icon name={icon} size={18} />
      <span>{text}</span>
    </p>
  );
}

/**
 * The tapped month in a box of the page's color: its counts, the share used and why things were thrown away (after
 * v1). It is a polite live region, so VoiceOver reads the new month when another is tapped.
 */
function MonthDetails({
  stats,
  thisMonth,
  panelId,
  labelledBy,
}: {
  stats: MonthStats;
  thisMonth: YearMonth;
  panelId: string;
  labelledBy: string;
}) {
  const total = MonthTotals.total(stats);
  const reasons = DISCARD_REASONS.map((r) => [r, stats.thrown[r] ?? 0] as const)
    .filter(([, n]) => n > 0)
    .sort((a, b) => b[1] - a[1]);
  return (
    <div
      id={panelId}
      role="tabpanel"
      aria-labelledby={labelledBy}
      className="sn-insights__month-details"
      aria-live="polite"
      data-testid="insights_month_details"
    >
      <span className="t-row-title sn-insights__month-name">{monthName(stats.month, 'long', thisMonth)}</span>
      <span className="t-body-large">
        {total === 0
          ? str('insights_month_nothing')
          : str('insights_month_details', stats.used, MonthTotals.thrown(stats), percent(MonthTotals.usedShare(stats)))}
      </span>
      {reasons.length > 0 && (
        <span className="t-body-medium c-on-surface-variant">
          {str('insights_month_reasons', reasons.map(([r, n]) => `${reasonLabel(r)} ${n}`).join(', '))}
        </span>
      )}
    </div>
  );
}

/**
 * The streak as an accent card (DESIGN 19.8): the fire in a leaf, "Streak", then the days large over what they mean,
 * read together. Before a streak can be counted, or on a day something was thrown away, a sentence says so instead.
 */
function StreakCard({ summary }: { summary: InsightsSummary }) {
  const streak = streakParts(summary);
  return (
    <AccentCard className="sn-streak" data-testid="card_insights_streak">
      <LeafBadge icon="round/local_fire_department" size={56} iconSize={28} />
      <div className="sn-streak__text">
        <h2 className="t-row-supporting sn-streak__title">{str('insights_section_streak')}</h2>
        {streak.days ? (
          <p>
            <span className="t-accent-number">{streak.days}</span>
            <br />
            <span className="t-body-medium sn-streak__sentence">{streak.sentence}</span>
          </p>
        ) : (
          <p className="t-body-medium sn-streak__sentence">{streak.sentence}</p>
        )}
        {summary.bestStreak !== null && summary.bestStreak > 0 && summary.bestStreak !== summary.daysWithoutWaste && (
          <p className="t-row-supporting sn-streak__best" data-testid="insights_best_streak">
            {plural('insights_best_streak', summary.bestStreak, summary.bestStreak)}
          </p>
        )}
      </div>
    </AccentCard>
  );
}
