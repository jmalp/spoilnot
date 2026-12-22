import { useMemo, useState } from 'react';
import { str } from '../../core/i18n';
import { useOptionalPreferences } from '../../core/services';
import { weekFirstDay, type WeekStart } from '../../domain/plan/week';
import { addDays, epochDay, fromEpochDay, type LocalDate } from '../../domain/time';
import { Button } from './Button';
import { Dialog } from './Dialog';
import { IconButton } from './IconButton';

const utc = (date: LocalDate) => new Date(`${date}T00:00:00Z`);

/** A known Sunday in UTC (`2026-10-25`) so adding `jsDay` (`0..6`) gives any weekday cleanly. */
const BASE_SUNDAY: LocalDate = '2026-10-25';

/** The first day of the month after (or before) [date]'s month. */
function shiftMonth(first: LocalDate, by: number): LocalDate {
  const d = utc(first);
  d.setUTCMonth(d.getUTCMonth() + by, 1);
  return d.toISOString().slice(0, 10);
}

/**
 * The Material 3 date picker dialog (DatePickerDialog in the app): "Select date", the chosen date as a headline, a
 * month grid following Settings > Appearance > Week starts on and the browser locale, with today outlined and the
 * choice filled, and Cancel and OK, with No date at the start where a date can be taken away.
 */
export function DatePickerDialog({
  value,
  today,
  onPick,
  onDismiss,
  onClear,
  weekStart: weekStartOverride,
  locale: localeOverride,
}: {
  value: LocalDate | null;
  today: LocalDate;
  onPick: (date: LocalDate) => void;
  onDismiss: () => void;
  /** Offers "No date", which takes the date away. */
  onClear?: () => void;
  weekStart?: WeekStart;
  locale?: string;
}) {
  const prefs = useOptionalPreferences();
  const locale =
    localeOverride ?? (typeof navigator !== 'undefined' && navigator.language ? navigator.language : 'en-US');
  const weekStart = weekStartOverride ?? prefs?.weekStart ?? 'auto';
  const formatters = useMemo(
    () => ({
      monthTitle: new Intl.DateTimeFormat(locale, { month: 'long', year: 'numeric', timeZone: 'UTC' }),
      headline: new Intl.DateTimeFormat(locale, { month: 'short', day: 'numeric', year: 'numeric', timeZone: 'UTC' }),
      weekdayShort: new Intl.DateTimeFormat(locale, { weekday: 'narrow', timeZone: 'UTC' }),
      weekdayLong: new Intl.DateTimeFormat(locale, { weekday: 'long', timeZone: 'UTC' }),
      fullDay: new Intl.DateTimeFormat(locale, { dateStyle: 'full', timeZone: 'UTC' }),
    }),
    [locale],
  );
  const [selected, setSelected] = useState<LocalDate | null>(value);
  const [month, setMonth] = useState(`${(value ?? today).slice(0, 7)}-01`);
  const first = epochDay(month);
  // weekFirstDay returns 1=Mon..7=Sun; getUTCDay() is 0=Sun..6=Sat.
  const firstJsDay = weekFirstDay(weekStart, locale) % 7;
  const startOffset = (utc(month).getUTCDay() - firstJsDay + 7) % 7;
  const daysInMonth = epochDay(shiftMonth(month, 1)) - first;
  const cells: (LocalDate | null)[] = [
    ...Array.from({ length: startOffset }, () => null),
    ...Array.from({ length: daysInMonth }, (_, i) => fromEpochDay(first + i)),
  ];
  while (cells.length % 7 !== 0) cells.push(null);
  const weeks: (LocalDate | null)[][] = [];
  for (let i = 0; i < cells.length; i += 7) weeks.push(cells.slice(i, i + 7));
  const monthLabel = formatters.monthTitle.format(utc(month));

  return (
    <Dialog
      ariaLabel={str('web_select_date')}
      onDismiss={onDismiss}
      actions={
        <>
          {onClear && (
            <Button variant="text" className="m3-date-picker__clear" onClick={onClear} data-testid="date_none">
              {str('action_no_date')}
            </Button>
          )}
          <Button variant="text" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button
            variant="text"
            disabled={!selected}
            onClick={() => selected && onPick(selected)}
            data-testid="date_ok"
          >
            {str('action_ok')}
          </Button>
        </>
      }
    >
      <div className="m3-date-picker">
        <p className="t-label-large">{str('web_select_date')}</p>
        <p className="t-headline-large m3-date-picker__headline">
          {selected ? formatters.headline.format(utc(selected)) : str('web_select_date')}
        </p>
        <hr className="sn-divider m3-date-picker__divider" />
        <div className="m3-date-picker__month">
          <span className="t-title-small">{monthLabel}</span>
          <span>
            <IconButton
              icon="round/chevron_left"
              label={str('web_previous_month')}
              onClick={() => setMonth(shiftMonth(month, -1))}
            />
            <IconButton
              icon="round/chevron_right"
              label={str('web_next_month')}
              onClick={() => setMonth(shiftMonth(month, 1))}
            />
          </span>
        </div>
        <div className="m3-date-picker__grid" role="grid" aria-label={monthLabel}>
          <div className="m3-date-picker__row" role="row">
            {Array.from({ length: 7 }, (_, i) => {
              const refDay = utc(addDays(BASE_SUNDAY, (firstJsDay + i) % 7));
              return (
                <span
                  key={`w${i}`}
                  role="columnheader"
                  aria-label={formatters.weekdayLong.format(refDay)}
                  className="m3-date-picker__weekday t-body-small"
                >
                  {formatters.weekdayShort.format(refDay)}
                </span>
              );
            })}
          </div>
          {weeks.map((week, w) => (
            <div key={`r${w}`} className="m3-date-picker__row" role="row">
              {week.map((date, d) =>
                date === null ? (
                  <span key={`e${w}-${d}`} role="gridcell" aria-disabled="true" />
                ) : (
                  <span key={date} role="gridcell">
                    <button
                      type="button"
                      className={`m3-date-picker__day t-body-large ${date === selected ? 'm3-date-picker__day--selected' : ''} ${date === today ? 'm3-date-picker__day--today' : ''}`}
                      aria-label={formatters.fullDay.format(utc(date))}
                      aria-pressed={date === selected}
                      onClick={() => setSelected(date)}
                    >
                      {Number(date.slice(8, 10))}
                    </button>
                  </span>
                ),
              )}
            </div>
          ))}
        </div>
      </div>
    </Dialog>
  );
}
