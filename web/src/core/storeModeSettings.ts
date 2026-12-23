// What store mode keeps on this phone (DESIGN 20.15): the settings it follows, and the store it was at last.
import { distinctUntilChanged, map, Observable } from 'rxjs';
import type { SharedVisit, StoreMemory, StoreModeSettings } from '../domain/grocery/storeModeTracker';
import type { AppPreferences, Preferences } from './preferences';

export const STORE_MEMORY_KEY = 'spoilnot.storeStay';
const SHARED_VISIT_KEY = 'spoilnot.storeShared';

function parse(raw: string | null): StoreMemory | null {
  try {
    const value = JSON.parse(raw ?? 'null') as Partial<StoreMemory> | null;
    const stay = value?.stay;
    const whole =
      typeof value?.householdId === 'string' &&
      typeof stay?.listId === 'string' &&
      typeof stay.storeName === 'string' &&
      typeof stay.enteredAt === 'number' &&
      typeof stay.seenAt === 'number';
    return whole ? (value as StoreMemory) : null;
  } catch {
    return null;
  }
}

function parseShared(raw: string | null): SharedVisit | null {
  try {
    const value = JSON.parse(raw ?? 'null') as Partial<SharedVisit> | null;
    const whole =
      typeof value?.householdId === 'string' && typeof value.listId === 'string' && typeof value.at === 'number';
    return whole ? (value as SharedVisit) : null;
  } catch {
    return null;
  }
}

function load(key: string): string | null {
  try {
    return localStorage.getItem(key);
  } catch {
    return null;
  }
}

function save(key: string, value: object | null): void {
  try {
    if (value) localStorage.setItem(key, JSON.stringify(value));
    else localStorage.removeItem(key);
  } catch {
    // Without storage the visit is forgotten when the page closes.
  }
}

export class LocalStoreModeSettings implements StoreModeSettings {
  constructor(private readonly preferences: AppPreferences) {}

  readonly autoGeofence$ = this.follow((p) => p.autoGeofence);
  readonly shareStorePresence$ = this.follow((p) => p.shareStorePresence);
  readonly openListId$ = this.follow((p) => p.selectedGroceryListId);

  memory(): StoreMemory | null {
    return parse(load(STORE_MEMORY_KEY));
  }

  setMemory(memory: StoreMemory | null): void {
    save(STORE_MEMORY_KEY, memory);
  }

  sharedVisit(): SharedVisit | null {
    return parseShared(load(SHARED_VISIT_KEY));
  }

  setSharedVisit(visit: SharedVisit | null): void {
    save(SHARED_VISIT_KEY, visit);
  }

  private follow<T>(pick: (p: Preferences) => T): Observable<T> {
    return new Observable<Preferences>((subscriber) => {
      subscriber.next(this.preferences.get());
      return this.preferences.subscribe(() => subscriber.next(this.preferences.get()));
    }).pipe(map(pick), distinctUntilChanged());
  }
}
