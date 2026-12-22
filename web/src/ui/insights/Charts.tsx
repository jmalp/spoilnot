import { useRef, type KeyboardEvent } from 'react';
import { plural, str } from '../../core/i18n';
import type { WasteComparison } from '../../domain/insights/insights';
import type { YearMonth } from '../../domain/time';
import { Icon } from '../kit';
import { monthName } from './labels';
import './insights.css';

/**
 * Charts for Your kitchen (InsightsCharts in the app). Thrown away is never told apart by color alone (DESIGN 6.4): it
 * is striped and outlined, and every chart has a text legend and a spoken summary. Used is primary, thrown away tertiary
 * on tertiaryContainer.
 *
 * The charts grow with CSS animations when they first show (insights.css), not with React state on every frame
 * (after v1, review WEB-13: opening the screen re-rendered every chart about 47 times). Reduce motion turns them off.
 */

/** One month in [MonthBars]; [description] is what VoiceOver reads for it. */
export type MonthBar = { label: string; used: number; thrown: number; description: string };

/**
 * Used and thrown away per month, side by side (DESIGN 19.8): solid bars for used, striped outlined bars for thrown
 * away, each with its number above and the month below. Each month is a tab that shows its details; the chosen one
 * has a secondaryContainer background and a heavier label, and VoiceOver reads each month on its own. The bars keep
 * their final layout and grow in (a CSS transform), so the numbers sit in their final place from the start.
 */
export function MonthBars({
  bars,
  selected,
  onSelect,
  height = 132,
  tabIdPrefix,
  panelId,
  label,
}: {
  bars: MonthBar[];
  selected: number;
  onSelect: (index: number) => void;
  height?: number;
  tabIdPrefix?: string;
  panelId?: string;
  label?: string;
}) {
  const tabsRef = useRef<(HTMLButtonElement | null)[]>([]);
  const max = Math.max(1, ...bars.map((b) => Math.max(b.used, b.thrown)));
  const barHeight = (value: number) => Math.max(2, height * (value / max));
  const moveTo = (index: number) => {
    onSelect(index);
    tabsRef.current[index]?.focus();
  };
  const onKeyDown = (event: KeyboardEvent<HTMLDivElement>) => {
    if (bars.length === 0) return;
    if (event.key === 'ArrowRight') {
      event.preventDefault();
      moveTo((selected + 1) % bars.length);
    } else if (event.key === 'ArrowLeft') {
      event.preventDefault();
      moveTo((selected - 1 + bars.length) % bars.length);
    } else if (event.key === 'Home') {
      event.preventDefault();
      moveTo(0);
    } else if (event.key === 'End') {
      event.preventDefault();
      moveTo(bars.length - 1);
    }
  };
  return (
    // Keyed on the counts, so new counts grow in again.
    <div
      className="sn-month-bars"
      role="tablist"
      aria-label={label}
      onKeyDown={onKeyDown}
      key={bars.map((b) => `${b.used}/${b.thrown}`).join(',')}
    >
      {bars.map((bar, index) => {
        const isSelected = index === selected;
        return (
          <button
            ref={(el) => {
              tabsRef.current[index] = el;
            }}
            key={bar.label + index}
            id={tabIdPrefix ? `${tabIdPrefix}-${index}` : undefined}
            type="button"
            role="tab"
            tabIndex={isSelected ? 0 : -1}
            aria-selected={isSelected}
            aria-controls={panelId}
            aria-label={bar.description}
            className={`sn-month-bar m3-state ${isSelected ? 'sn-month-bar--selected' : ''}`}
            data-testid={`month_bar_${index}`}
            onClick={() => onSelect(index)}
          >
            <span className="sn-month-bar__pair" aria-hidden>
              <span className="sn-bar">
                <span className="t-chip-label">{bar.used}</span>
                <span className="sn-bar__solid sn-grow-up" style={{ height: barHeight(bar.used) }} />
              </span>
              <span className="sn-bar">
                <span className="t-chip-label">{bar.thrown}</span>
                <span className="sn-bar__striped sn-grow-up" style={{ height: barHeight(bar.thrown) }} />
              </span>
            </span>
            <span className="t-row-supporting sn-month-bar__label">{bar.label}</span>
          </button>
        );
      })}
    </div>
  );
}

/** A small swatch and its label, for chart legends: solid for used, striped and outlined for thrown away. */
export function LegendItem({ text, thrown }: { text: string; thrown: boolean }) {
  return (
    <span className="sn-legend t-row-supporting c-on-surface-variant">
      <span className={`sn-legend__swatch ${thrown ? 'sn-bar__striped' : 'sn-bar__solid'}`} />
      {text}
    </span>
  );
}

/**
 * Why things were thrown away (DESIGN 19.8): each reason's name and count over a striped bar as long as its share of
 * the longest, growing in from the start.
 */
export function ReasonBars({ reasons }: { reasons: [string, number][] }) {
  const max = Math.max(1, ...reasons.map(([, n]) => n));
  return (
    <div className="sn-reason-bars" key={reasons.map(([l, n]) => `${l}/${n}`).join(',')}>
      {reasons.map(([label, count]) => (
        <div key={label} className="sn-reason-bars__reason">
          <div className="sn-reason-bars__head t-reason">
            <span>{label}</span>
            <span className="sn-reason-bars__count">{count}</span>
          </div>
          <span
            className="sn-bar__striped sn-reason-bars__bar sn-grow-right"
            style={{ width: `${(count / max) * 100}%` }}
            aria-hidden
          />
        </div>
      ))}
    </div>
  );
}

/** Month-over-month waste comparison line shown inside Your kitchen cards (Home & Insights). */
export function WasteComparisonLine({ cmp, currentMonth }: { cmp: WasteComparison; currentMonth: YearMonth }) {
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
