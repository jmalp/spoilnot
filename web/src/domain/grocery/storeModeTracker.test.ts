import { BehaviorSubject, NEVER, Observable, of, Subject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { GroceryItem, GroceryList, GroceryRepository } from './models';
import type { LocationFix, StoreStay } from './storeMode';
import {
  StoreModeTracker,
  type LocationAccess,
  type StoreLocationSource,
  type StoreMemory,
  type StoreNotice,
} from './storeModeTracker';

const START = Date.parse('2026-12-23T15:00:00Z');
const market: GroceryList = {
  id: 'groceries',
  name: 'Groceries',
  isDefault: true,
  aisleOrder: [],
  storeLocation: {
    name: 'Corner Market',
    address: '',
    lat: 40,
    lng: -74,
    radiusMeters: 150,
    autoInStore: true,
    exitUnpack: true,
  },
};
const HERE = { lat: 40, lng: -74 };
const AWAY = { lat: 41, lng: -74 };

describe('StoreModeTracker', () => {
  let access: BehaviorSubject<LocationAccess>;
  let fixes: Subject<LocationFix>;
  let watching: number;
  let known: LocationFix | null;
  let visible: BehaviorSubject<boolean>;
  let on: BehaviorSubject<boolean>;
  let lists: BehaviorSubject<GroceryList[]>;
  let memory: StoreMemory | null;
  let stop: (() => void) | null;

  beforeEach(() => {
    vi.useFakeTimers({ now: START });
    access = new BehaviorSubject<LocationAccess>('allowed');
    fixes = new Subject();
    watching = 0;
    known = null;
    visible = new BehaviorSubject(true);
    on = new BehaviorSubject(true);
    lists = new BehaviorSubject([market]);
    memory = null;
    stop = null;
  });
  afterEach(() => {
    stop?.();
    vi.useRealTimers();
  });

  function tracker(items: Record<string, Partial<GroceryItem>[]> = {}) {
    const source: StoreLocationSource = {
      access$: access,
      request: () => Promise.resolve(access.value),
      lastKnown: () => Promise.resolve(known),
      fixes: () =>
        new Observable((s) => {
          watching++;
          const inner = fixes.subscribe(s);
          return () => {
            watching--;
            inner.unsubscribe();
          };
        }),
    };
    const grocery = {
      observeCachedLists: () => lists,
      observeItems: (_: string, id: string) => (items[id] ? of(items[id]) : NEVER),
    } as unknown as GroceryRepository;
    const made = new StoreModeTracker(
      grocery,
      source,
      {
        autoGeofence$: on,
        openListId$: of(null),
        memory: () => memory,
        setMemory: (m) => {
          memory = m;
        },
      },
      visible,
      { now: () => Date.now() },
    );
    const notices: StoreNotice[] = [];
    let stay: StoreStay | null = null;
    made.notices$.subscribe((n) => notices.push(n));
    made.stay$.subscribe((s) => (stay = s));
    const said = () => notices.map((n) => `${n.quiet ? 'quiet ' : ''}${n.event.kind}${n.opensShop ? ' shop' : ''}`);
    return { made, said, stay: () => stay };
  }
  const settle = () => vi.advanceTimersByTimeAsync(0);
  const fixAt = async (place: { lat: number; lng: number }) => {
    fixes.next({ ...place, accuracyMeters: 20, at: Date.now() });
    await settle();
  };

  it('opens Shop at the store, once', async () => {
    const t = tracker();
    stop = t.made.start('h', false);
    await fixAt(HERE);
    expect(t.said()).toEqual(['arrived shop']);
    expect(t.stay()).toMatchObject({ listId: 'groceries', storeName: 'Corner Market' });
    expect(memory).toMatchObject({ householdId: 'h', stay: { listId: 'groceries' } });
  });

  it('leaves the screen alone after a link, a touch, or 8 seconds', async () => {
    const link = tracker();
    stop = link.made.start('h', true);
    await fixAt(HERE);
    expect(link.said()).toEqual(['arrived']);
    stop();

    memory = null;
    const touched = tracker();
    stop = touched.made.start('h', false);
    touched.made.onUserInteraction();
    await fixAt(HERE);
    expect(touched.said()).toEqual(['arrived']);
    stop();

    memory = null;
    const late = tracker();
    stop = late.made.start('h', false);
    await vi.advanceTimersByTimeAsync(9_000);
    await fixAt(HERE);
    expect(late.said()).toEqual(['arrived']);
  });

  it('reads no location while hidden, switched off, not allowed or without a store', async () => {
    const t = tracker();
    stop = t.made.start('h', false);
    expect(watching).toBe(1);
    visible.next(false);
    expect(watching).toBe(0);
    visible.next(true);
    on.next(false);
    expect(watching).toBe(0);
    on.next(true);
    access.next('off');
    expect(watching).toBe(0);
    access.next('allowed');
    lists.next([{ ...market, storeLocation: null }]);
    expect(watching).toBe(0);
    lists.next([market]);
    expect(watching).toBe(1);
    stop();
    expect(watching).toBe(0);
  });

  it('ends at once, without a word, when the setting or the location goes off', async () => {
    const t = tracker();
    stop = t.made.start('h', true);
    await fixAt(HERE);
    on.next(false);
    expect(t.stay()).toBeNull();
    on.next(true);
    await vi.advanceTimersByTimeAsync(60_000);
    await fixAt(HERE);
    await vi.advanceTimersByTimeAsync(30_000);
    await fixAt(HERE);
    expect(t.stay()).not.toBeNull();
    access.next('off');
    expect(t.stay()).toBeNull();
    expect(t.said()).toEqual(['arrived', 'arrived']);
  });

  it('goes on after a reload in the store, and says "left" after one elsewhere', async () => {
    const stay = { listId: 'groceries', storeName: 'Corner Market', enteredAt: START, seenAt: START };
    memory = { householdId: 'h', stay };
    const same = tracker();
    stop = same.made.start('h', false);
    expect(same.stay()).not.toBeNull();
    await fixAt(HERE);
    expect(same.said()).toEqual(['quiet arrived shop']);
    stop();

    memory = { householdId: 'h', stay };
    const gone = tracker();
    stop = gone.made.start('h', false);
    await fixAt(AWAY);
    expect(gone.said()).toEqual(['left']);
    expect(memory).toBeNull();
    stop();

    memory = { householdId: 'other', stay };
    const other = tracker();
    stop = other.made.start('h', false);
    expect(other.stay()).toBeNull();
  });

  it('back within 5 minutes nothing changes; later it is a new opening', async () => {
    const t = tracker();
    stop = t.made.start('h', true);
    await fixAt(AWAY);
    visible.next(false);
    await vi.advanceTimersByTimeAsync(4 * 60_000);
    visible.next(true);
    await fixAt(HERE);
    expect(t.said()).toEqual([]);
    visible.next(false);
    await vi.advanceTimersByTimeAsync(6 * 60_000);
    visible.next(true);
    await fixAt(HERE);
    expect(t.said()).toEqual(['arrived shop']);
  });

  it('starts from a recent last known fix', async () => {
    known = { ...HERE, accuracyMeters: 20, at: START - 60_000 };
    const t = tracker();
    stop = t.made.start('h', false);
    await settle();
    expect(t.said()).toEqual(['arrived shop']);
  });

  it('at a shared place picks the list with things to buy', async () => {
    lists.next([market, { ...market, id: 'party', name: 'Party', isDefault: false }]);
    const t = tracker({ groceries: [{ checked: true }], party: [{ checked: false }] });
    stop = t.made.start('h', true);
    await fixAt(HERE);
    expect(t.stay()?.listId).toBe('party');
  });

  it('a tapped arrival notification counts only while the location is allowed', async () => {
    const t = tracker();
    stop = t.made.start('h', true);
    await t.made.arrivedByNotification('groceries');
    expect(t.stay()?.listId).toBe('groceries');
    stop();

    memory = null;
    access.next('off');
    const off = tracker();
    stop = off.made.start('h', true);
    await off.made.arrivedByNotification('groceries');
    expect(off.stay()).toBeNull();
  });
});
