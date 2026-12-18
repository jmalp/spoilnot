// The meal plan (feature/plan/data in the app): a changes-only listener on a window of dates and the writes of
// MealPlanChange. Every field is written explicitly, nulls included (DESIGN 8.1).
import {
  collection,
  doc,
  getDocFromServer,
  onSnapshot,
  query,
  serverTimestamp,
  Timestamp,
  where,
  type DocumentSnapshot,
  type Firestore,
  type WriteBatch,
} from 'firebase/firestore';
import { distinctUntilChanged, map, Observable, switchMap } from 'rxjs';
import { deepEqual } from '../core/deepEqual';
import { naturalOrder } from '../domain/pantry/rules';
import {
  isMealPlanChange,
  MealPlanLimits,
  mealSlotOf,
  type MealPlanData,
  type MealPlanRepository,
  type MealTemplate,
  type MealTemplateEntry,
  type PlannedMeal,
} from '../domain/plan/models';
import { isLocalDate, sortedWith, type LocalDate } from '../domain/time';
import type { Actor, HouseholdChange } from '../domain/write';
import { liveDocuments, Stamps, Tombstones, type SyncLog } from './delta-sync';
import type { FirebaseSdk } from './firebase';
import type { ChangeMapper } from './writer';
import { lostRace, type AppError } from '../core/errors';
import { capTo, ReadCaps } from '../domain/caps';
import { mapEach, millis, str as text, strings } from './fields';

export const meals = (hid: string) => `households/${hid}/meals`;
export const mealTemplates = (hid: string) => `households/${hid}/mealTemplates`;

export function toTemplate(s: DocumentSnapshot): MealTemplate | null {
  const name = capTo(text(s.get('name'))?.trim() ?? '', MealPlanLimits.TEMPLATE_NAME);
  if (!name) return null;
  const raw = s.get('meals');
  if (!Array.isArray(raw)) return null;
  const entries: MealTemplateEntry[] = [];
  for (const item of raw) {
    if (!item || typeof item !== 'object') continue;
    const m = item as Record<string, unknown>;
    const dayOffset = typeof m.dayOffset === 'number' ? Math.trunc(m.dayOffset) : -1;
    const slot = mealSlotOf(m.slot);
    const title = capTo(text(m.title)?.trim() ?? '', ReadCaps.MEAL_TITLE);
    if (dayOffset < 0 || dayOffset > 6 || slot === null || !title) continue;
    const servings =
      typeof m.servings === 'number' &&
      m.servings >= MealPlanLimits.MIN_SERVINGS &&
      m.servings <= MealPlanLimits.MAX_SERVINGS
        ? Math.trunc(m.servings)
        : null;
    entries.push({
      dayOffset,
      slot,
      recipeId: text(m.recipeId)?.trim() || null,
      title,
      servings,
      cooks: strings(m.cooks).slice(0, MealPlanLimits.MAX_COOKS),
      note: text(m.note)?.trim().slice(0, MealPlanLimits.NOTE) || null,
    });
  }
  if (entries.length === 0) return null;
  return {
    id: s.id,
    name,
    meals: entries,
    createdAt: millis(s, 'createdAt'),
    createdBy: text(s.get('createdBy')),
  };
}

// New fields are optional on read with defaults (DESIGN 8.1); a meal with no valid date or slot is skipped.
export function toMeal(s: DocumentSnapshot): PlannedMeal | null {
  const date = s.get('date');
  const slot = mealSlotOf(s.get('slot'));
  if (!isLocalDate(date) || slot === null) return null;
  const servings = s.get('servings');
  return {
    id: s.id,
    date,
    slot,
    position: typeof s.get('position') === 'number' ? (s.get('position') as number) : 0,
    recipeId: text(s.get('recipeId')),
    title: capTo(text(s.get('title')) ?? '', ReadCaps.MEAL_TITLE),
    servings: typeof servings === 'number' ? Math.trunc(servings) : null,
    cooks: strings(s.get('cooks')),
    note: text(s.get('note')),
    // A Cooked made offline (a pending server time) counts at once (DESIGN 5.9), so it can't be pressed twice.
    cookedAt: millis(s, 'cookedAt'),
    cookedBy: text(s.get('cookedBy')),
    createdAt: millis(s, 'createdAt'),
    createdBy: text(s.get('createdBy')),
    pendingSync: s.metadata.hasPendingWrites,
  };
}

export class FirestoreMealPlanRepository implements MealPlanRepository {
  constructor(
    private readonly sdk: FirebaseSdk,
    private readonly log: SyncLog,
  ) {}

  // Changes-only, limited to the dates on screen (DESIGN 9.8): a week seen for the first time is read in full, then
  // only what changed. Dates are 'YYYY-MM-DD' strings, so a string range is a date range.
  observe(householdId: string, from: LocalDate, to: LocalDate): Observable<MealPlanData> {
    return this.sdk.instance$.pipe(
      switchMap((db) => {
        const all = collection(db, meals(householdId));
        const window = query(all, where('date', '>=', from), where('date', '<=', to));
        return liveDocuments(db, all, this.log, window, `${all.path}?date=${from}..${to}`);
      }),
      map((live) => ({
        meals: mapEach(live.documents, toMeal),
        fromCache: live.fromCache,
      })),
      distinctUntilChanged(deepEqual),
    );
  }

  observeTemplates(householdId: string): Observable<MealTemplate[]> {
    return this.sdk.instance$.pipe(
      switchMap(
        (db) =>
          new Observable<MealTemplate[]>((sub) =>
            onSnapshot(
              collection(db, mealTemplates(householdId)),
              (snap) => {
                const list = sortedWith(mapEach(snap.docs, toTemplate), (a, b) => naturalOrder(a.name, b.name));
                sub.next(list);
              },
              (err) => sub.error(err),
            ),
          ),
      ),
      distinctUntilChanged(deepEqual),
    );
  }
}

const fields = (meal: PlannedMeal) => ({
  date: meal.date,
  slot: meal.slot,
  position: meal.position,
  recipeId: meal.recipeId,
  title: meal.title,
  servings: meal.servings,
  cooks: meal.cooks,
  note: meal.note,
  cookedAt: meal.cookedAt !== null ? Timestamp.fromMillis(meal.cookedAt) : null,
  cookedBy: meal.cookedBy,
});

/** Firestore writes for MealPlanChange (MealPlanChangeMapper). */
export const mealPlanMapper: ChangeMapper = {
  /** The rules mark a meal cooked once (DESIGN 8.5): a refused Cooked lost to another phone's when it is cooked now. */
  async whyRefused(db: Firestore, hid: string, chunk: HouseholdChange[]): Promise<AppError | null> {
    const cooked = chunk.filter(isMealPlanChange).find((c) => c.type === 'meal.setCooked' && c.cooked);
    if (!cooked || cooked.type !== 'meal.setCooked') return null;
    const snapshot = await getDocFromServer(doc(db, meals(hid), cooked.mealId));
    if (snapshot.get('cookedAt') == null) return null;
    const by: unknown = snapshot.get('cookedBy');
    return lostRace('cooked', typeof by === 'string' ? by : null);
  },
  write(batch: WriteBatch, db: Firestore, hid: string, actor: Actor, change: HouseholdChange): boolean {
    if (!isMealPlanChange(change)) return false;
    const meal = (id: string) => doc(db, meals(hid), id);
    const stamp = Stamps.updated(actor);
    switch (change.type) {
      case 'meal.create':
        batch.set(meal(change.meal.id), { ...fields(change.meal), ...Stamps.created(actor), ...stamp });
        break;
      // Undo removes the tombstone and nothing else (DESIGN 8.6).
      case 'meal.restore':
        batch.set(meal(change.meal.id), Tombstones.restore(actor), { merge: true });
        break;
      case 'meal.update':
        batch.update(meal(change.mealId), {
          servings: change.servings,
          cooks: change.cooks,
          note: change.note,
          ...stamp,
        });
        break;
      case 'meal.delete':
        batch.set(meal(change.mealId), Tombstones.fields(actor), { merge: true });
        break;
      case 'meal.move':
        batch.update(meal(change.mealId), {
          date: change.date,
          slot: change.slot,
          position: change.position,
          ...stamp,
        });
        break;
      case 'meal.setCooked':
        batch.update(meal(change.mealId), {
          cookedAt: change.cooked ? serverTimestamp() : null,
          cookedBy: change.cooked ? actor.uid : null,
          ...stamp,
        });
        break;
      case 'meal.saveTemplate':
        batch.set(doc(db, mealTemplates(hid), change.template.id), {
          name: change.template.name,
          meals: change.template.meals.map((e) => ({
            dayOffset: e.dayOffset,
            slot: e.slot,
            recipeId: e.recipeId,
            title: e.title,
            servings: e.servings,
            cooks: e.cooks,
            note: e.note,
          })),
          ...Stamps.created(actor),
          ...stamp,
        });
        break;
      case 'meal.deleteTemplate':
        batch.delete(doc(db, mealTemplates(hid), change.templateId));
        break;
    }
    return true;
  },
};
