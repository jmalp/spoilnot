// Week math and the week view (DESIGN 5.9), ported from MealWeek. Pure, so it is tested with a fixed today and week
// start.
import { NameKey } from '../pantry/rules';
import { addDays, compareStrings, daysBetween, epochDay, nullsLast, sortedWith, type LocalDate } from '../time';
import { MEAL_SLOTS, type MealSlot, type PlannedMeal } from './models';

/** 1 is Monday, 7 is Sunday (java.time.DayOfWeek). */
export type DayOfWeek = 1 | 2 | 3 | 4 | 5 | 6 | 7;

/** The day of the week of [date]; 1970-01-01 was a Thursday. */
export const dayOfWeek = (date: LocalDate): DayOfWeek => (((((epochDay(date) + 3) % 7) + 7) % 7) + 1) as DayOfWeek;

/** Regions whose weeks start on Sunday (CLDR), for browsers without Intl week info. */
const SUNDAY_REGIONS = new Set(
  'AG AS BD BR BS BT BW BZ CA CN CO DM DO ET GT GU HK HN ID IL IN JM JP KE KH KR LA MH MM MO MT MX MZ NI NP PA PE PH PK PR PT PY SA SG SV TH TT TW UM US VE VI WS YE ZA ZW'.split(
    ' ',
  ),
);

/** Regions whose weeks start on Saturday (CLDR), for browsers without Intl week info (after v1, WEB-08). */
const SATURDAY_REGIONS = new Set('AE AF BH DJ DZ EG IQ IR JO KW LY OM QA SD SY'.split(' '));

/** The first day of the week in [region] (an ISO 3166 code) by the fallback lists; Monday when unknown. */
export function regionFirstDay(region: string | undefined): DayOfWeek {
  if (region && SUNDAY_REGIONS.has(region)) return 7;
  if (region && SATURDAY_REGIONS.has(region)) return 6;
  return 1;
}

/** The first day of the week in the phone's region (WeekFields.of(Locale.getDefault()) in the app). */
export function firstDayOfWeek(locale: string): DayOfWeek {
  try {
    const l = new Intl.Locale(locale) as Intl.Locale & {
      getWeekInfo?: () => { firstDay: number };
      weekInfo?: { firstDay: number };
    };
    const info = l.getWeekInfo?.() ?? l.weekInfo;
    if (info && info.firstDay >= 1 && info.firstDay <= 7) return info.firstDay as DayOfWeek;
    return regionFirstDay(l.maximize().region);
  } catch {
    return 1;
  }
}

/**
 * Settings > Appearance > Week starts on (web only, after v1, WEB-08): Automatic follows the browser's region, since
 * a web app cannot read the iPhone's own First Day of Week setting; the others pick a day.
 */
export type WeekStart = 'auto' | 'sunday' | 'monday' | 'saturday';
export const WEEK_STARTS: readonly WeekStart[] = ['auto', 'sunday', 'monday', 'saturday'];
export const isWeekStart = (value: unknown): value is WeekStart => WEEK_STARTS.includes(value as WeekStart);

const CHOSEN_DAY: Record<Exclude<WeekStart, 'auto'>, DayOfWeek> = { sunday: 7, monday: 1, saturday: 6 };

/** The first day of Plan's week for the setting [choice], with [locale] deciding Automatic. */
export const weekFirstDay = (choice: WeekStart, locale: string): DayOfWeek =>
  choice === 'auto' ? firstDayOfWeek(locale) : CHOSEN_DAY[choice];

/** One day of the plan: its meals by slot, in order. */
export type PlanDay = {
  date: LocalDate;
  isToday: boolean;
  isPast: boolean;
  slots: Record<MealSlot, PlannedMeal[]>;
};

export const PlanDays = {
  isEmpty: (day: PlanDay) => MEAL_SLOTS.every((s) => day.slots[s].length === 0),
  /** Every meal of the day, breakfast first (Home's Today card). */
  meals: (day: PlanDay): PlannedMeal[] => MEAL_SLOTS.flatMap((s) => day.slots[s]),
};

export const MealWeek = {
  DAYS: 7,

  /** The first day of the week containing [date], for weeks starting on [firstDay]. */
  start: (date: LocalDate, firstDay: DayOfWeek): LocalDate => addDays(date, -((dayOfWeek(date) - firstDay + 7) % 7)),

  end: (start: LocalDate): LocalDate => addDays(start, MealWeek.DAYS - 1),

  days: (start: LocalDate): LocalDate[] => Array.from({ length: MealWeek.DAYS }, (_, i) => addDays(start, i)),

  /** The week starting [start]: every day with its three slots, meals ordered by position, then creation. */
  build(start: LocalDate, meals: PlannedMeal[], today: LocalDate): PlanDay[] {
    return MealWeek.days(start).map((date) => {
      const dayMeals = meals.filter((m) => m.date === date);
      const slots = Object.fromEntries(
        MEAL_SLOTS.map((slot) => [
          slot,
          sortedWith(
            dayMeals.filter((m) => m.slot === slot),
            (a, b) => a.position - b.position,
            (a, b) => nullsLast<number>((x, y) => x - y)(a.createdAt, b.createdAt),
          ),
        ]),
      ) as Record<MealSlot, PlannedMeal[]>;
      return { date, isToday: date === today, isPast: date < today, slots };
    });
  },

  /**
   * The recipes planned on [today] or later among [meals], cooked or not, so Use it up doesn't suggest what the plan
   * already uses (after v1, UX-05).
   */
  plannedFrom(meals: PlannedMeal[], today: LocalDate): Set<string> {
    return new Set(meals.filter((m) => m.date >= today && m.recipeId !== null).map((m) => m.recipeId!));
  },

  /**
   * The [days] from today on without a dinner (DESIGN 20.11): what Auto-fill fills, and what its card counts, so the
   * two always agree.
   */
  openDinners: (days: readonly PlanDay[]): LocalDate[] =>
    days.filter((d) => !d.isPast && d.slots.dinner.length === 0).map((d) => d.date),

  /** Where a new meal goes in a slot: after the last one. */
  nextPosition: (slotMeals: PlannedMeal[]): number => Math.max(-1, ...slotMeals.map((m) => m.position)) + 1,

  /**
   * Copy last week: [previous] meals moved by whole weeks from [from] to [to], keeping recipe, title, servings, cooks
   * and note but not Cooked. Meals of the same name in a slot are counted (after v1, LOGIC-14): as many are copied as
   * last week had, minus those already in [existing] on that day and slot, so two "Leftovers" stay two and copying
   * twice adds nothing. Copies go after the meals already in their slot, in their old order. Ids are left empty for
   * the service to fill.
   */
  copy(previous: PlannedMeal[], from: LocalDate, to: LocalDate, existing: PlannedMeal[]): PlannedMeal[] {
    const shift = daysBetween(from, to);
    const key = (date: LocalDate, slot: MealSlot, title: string) => `${date}|${slot}|${NameKey.of(title)}`;
    // Meals of the same name in a slot are counted (after v1, LOGIC-14).
    const already = new Map<string, number>();
    for (const m of existing) {
      const k = key(m.date, m.slot, m.title);
      already.set(k, (already.get(k) ?? 0) + 1);
    }
    const next = new Map<string, number>();
    for (const m of existing) {
      const k = `${m.date}|${m.slot}`;
      next.set(k, Math.max(next.get(k) ?? 0, m.position + 1));
    }
    const ordered = sortedWith(
      previous,
      (a, b) => compareStrings(a.date, b.date),
      (a, b) => MEAL_SLOTS.indexOf(a.slot) - MEAL_SLOTS.indexOf(b.slot),
      (a, b) => a.position - b.position,
    );
    const copies: PlannedMeal[] = [];
    for (const meal of ordered) {
      const date = addDays(meal.date, shift);
      const k = key(date, meal.slot, meal.title);
      const there = already.get(k) ?? 0;
      if (there > 0) {
        already.set(k, there - 1);
        continue;
      }
      const slotKey = `${date}|${meal.slot}`;
      const position = next.get(slotKey) ?? 0;
      next.set(slotKey, position + 1);
      copies.push({
        ...meal,
        id: '',
        date,
        position,
        cookedAt: null,
        cookedBy: null,
        createdAt: null,
        createdBy: null,
        pendingSync: false,
      });
    }
    return copies;
  },
};
