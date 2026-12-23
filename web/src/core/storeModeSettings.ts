// What store mode keeps on this phone (DESIGN 20.15): the settings it follows, and the store it was at last.
import { distinctUntilChanged, map, Observable } from 'rxjs';
import type { StoreMemory, StoreModeSettings } from '../domain/grocery/storeModeTracker';
import type { AppPreferences, Preferences } from './preferences';

export const STORE_MEMORY_KEY = 'spoilnot.storeStay';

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

export class LocalStoreModeSettings implements StoreModeSettings {
  constructor(private readonly preferences: AppPreferences) {}

  readonly autoGeofence$ = this.follow((p) => p.autoGeofence);
  readonly openListId$ = this.follow((p) => p.selectedGroceryListId);

  memory(): StoreMemory | null {
    try {
      return parse(localStorage.getItem(STORE_MEMORY_KEY));
    } catch {
      return null;
    }
  }

  setMemory(memory: StoreMemory | null): void {
    try {
      if (memory) localStorage.setItem(STORE_MEMORY_KEY, JSON.stringify(memory));
      else localStorage.removeItem(STORE_MEMORY_KEY);
    } catch {
      // Without storage the visit is forgotten when the page closes.
    }
  }

  private follow<T>(pick: (p: Preferences) => T): Observable<T> {
    return new Observable<Preferences>((subscriber) => {
      subscriber.next(this.preferences.get());
      return this.preferences.subscribe(() => subscriber.next(this.preferences.get()));
    }).pipe(map(pick), distinctUntilChanged());
  }
}
