import { BehaviorSubject, NEVER, Observable, of, Subject } from 'rxjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { GroceryItem, GroceryList, GroceryRepository } from './models';
import type { LocationFix, StoreStay } from './storeMode';
import {
  StoreModeTracker,
  type LocationAccess,
  type SharedVisit,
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
  let share: BehaviorSubject<boolean>;
  let shared: SharedVisit | null;
  /** The lists the household was told, in order; null is "at no store". */
  let told: (string | null)[];
  let write: () => Promise<void>;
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
    share = new BehaviorSubject(true);
    shared = null;
    told = [];
    write = () => Promise.resolve();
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
      {
        setAtStore: (_hid, _uid, listId) => {
          told.push(listId);
          return write();
        },
      },
      source,
      {
        autoGeofence$: on,
        shareStorePresence$: share,
        openListId$: of(null),
        sharedVisit: () => shared,
        setSharedVisit: (v) => {
          shared = v;
        },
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

  it('tells the household on entering, every hour, and on leaving', async () => {
    const t = tracker();
    stop = t.made.start('h', 'sam', false);
    await fixAt(HERE);
    await fixAt(HERE);
    expect(told).toEqual(['groceries']);
    await vi.advanceTimersByTimeAsync(61 * 60_000);
    expect(told).toEqual(['groceries', 'groceries']);
    await fixAt(AWAY);
    await vi.advanceTimersByTimeAsync(30_000);
    await fixAt(AWAY);
    expect(t.stay()).toBeNull();
    expect(told).toEqual(['groceries', 'groceries', null]);
  });

  it('tells nothing while hidden, nor again within the hour', async () => {
    const t = tracker();
    stop = t.made.start('h', 'sam', false);
    await fixAt(HERE);
    visible.next(false);
    await vi.advanceTimersByTimeAsync(70 * 60_000);
    expect(told).toEqual(['groceries']);
    visible.next(true);
    await settle();
    expect(told).toEqual(['groceries', 'groceries']);
    visible.next(false);
    visible.next(true);
    await settle();
    expect(told).toHaveLength(2);
  });

  it('clears it when either switch goes off, also while the first write waits, and shares nothing when off', async () => {
    for (const off of [on, share]) {
      told = [];
      shared = memory = null;
      write = () => new Promise(() => undefined);
      const t = tracker();
      stop = t.made.start('h', 'sam', false);
      await fixAt(HERE);
      off.next(false);
      await settle();
      expect(told).toEqual(['groceries', null]);
      stop();
      off.next(true);
    }
    told = [];
    share.next(false);
    const t = tracker();
    stop = t.made.start('h', 'sam', false);
    await fixAt(HERE);
    expect(t.stay()).not.toBeNull();
    expect(told).toEqual([]);
  });

  it('clears what the last page shared once it has left, and a refused write stops nothing', async () => {
    write = () => Promise.reject(new Error('refused'));
    const enteredAt = START - 60 * 60_000;
    memory = {
      householdId: 'h',
      stay: { listId: 'groceries', storeName: 'Corner Market', enteredAt, seenAt: enteredAt },
    };
    shared = { householdId: 'h', listId: 'groceries', at: START - 60_000 };
    const t = tracker();
    stop = t.made.start('h', 'sam', false);
    await settle();
    expect(told).toEqual([]);
    await fixAt(AWAY);
    expect(told).toEqual([null]);
    expect(shared).toBeNull();
    expect(t.said()).toEqual(['left']);
  });

  it('opens Shop at the store, once', async () => {
    const t = tracker();
    stop = t.made.start('h', 'sam', false);
    await fixAt(HERE);
    expect(t.said()).toEqual(['arrived shop']);
    expect(t.stay()).toMatchObject({ listId: 'groceries', storeName: 'Corner Market' });
    expect(memory).toMatchObject({ householdId: 'h', stay: { listId: 'groceries' } });
  });

  it('leaves the screen alone after a link, a touch, or 8 seconds', async () => {
    const link = tracker();
    stop = link.made.start('h', 'sam', true);
    await fixAt(HERE);
    expect(link.said()).toEqual(['arrived']);
    stop();

    memory = null;
    const touched = tracker();
    stop = touched.made.start('h', 'sam', false);
    touched.made.onUserInteraction();
    await fixAt(HERE);
    expect(touched.said()).toEqual(['arrived']);
    stop();

    memory = null;
    const late = tracker();
    stop = late.made.start('h', 'sam', false);
    await vi.advanceTimersByTimeAsync(9_000);
    await fixAt(HERE);
    expect(late.said()).toEqual(['arrived']);
  });

  it('reads no location while hidden, switched off, not allowed or without a store', async () => {
    const t = tracker();
    stop = t.made.start('h', 'sam', false);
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
    stop = t.made.start('h', 'sam', true);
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
    stop = same.made.start('h', 'sam', false);
    expect(same.stay()).not.toBeNull();
    await fixAt(HERE);
    expect(same.said()).toEqual(['quiet arrived shop']);
    stop();

    memory = { householdId: 'h', stay };
    const gone = tracker();
    stop = gone.made.start('h', 'sam', false);
    await fixAt(AWAY);
    expect(gone.said()).toEqual(['left']);
    expect(memory).toBeNull();
    stop();

    memory = { householdId: 'other', stay };
    const other = tracker();
    stop = other.made.start('h', 'sam', false);
    expect(other.stay()).toBeNull();
  });

  it('back within 5 minutes nothing changes; later it is a new opening', async () => {
    const t = tracker();
    stop = t.made.start('h', 'sam', true);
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
    stop = t.made.start('h', 'sam', false);
    await settle();
    expect(t.said()).toEqual(['arrived shop']);
  });

  it('at a shared place picks the list with things to buy', async () => {
    lists.next([market, { ...market, id: 'party', name: 'Party', isDefault: false }]);
    const t = tracker({ groceries: [{ checked: true }], party: [{ checked: false }] });
    stop = t.made.start('h', 'sam', true);
    await fixAt(HERE);
    expect(t.stay()?.listId).toBe('party');
  });

  it('a tapped arrival notification counts only while the location is allowed', async () => {
    const t = tracker();
    stop = t.made.start('h', 'sam', true);
    await t.made.arrivedByNotification('groceries');
    expect(t.stay()?.listId).toBe('groceries');
    stop();

    memory = null;
    access.next('off');
    const off = tracker();
    stop = off.made.start('h', 'sam', true);
    await off.made.arrivedByNotification('groceries');
    expect(off.stay()).toBeNull();
  });
});
