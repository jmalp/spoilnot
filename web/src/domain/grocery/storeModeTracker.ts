// Runs the store mode rules while the page is on screen (DESIGN 20.15), ported from StoreModeTracker.kt. The page asks
// where the phone is only when *Store geofence In-Store Mode* is on, a list has a store with its switch on and the
// location is already allowed; nothing here ever makes the browser ask.
import {
  BehaviorSubject,
  catchError,
  combineLatest,
  defer,
  distinctUntilChanged,
  EMPTY,
  filter,
  firstValueFrom,
  map,
  mergeMap,
  Observable,
  of,
  switchMap,
  timeout,
  timer,
  type Subscription,
} from 'rxjs';
import { deepEqual } from '../../core/deepEqual';
import { retryLoading } from '../load';
import type { HouseholdRepository } from '../household';
import type { Clock } from '../time';
import type { GroceryRepository } from './models';
import {
  arrivedByNotification,
  CHECK_EVERY,
  currentStay,
  next,
  NO_STORE,
  opened,
  rivalsAt,
  SAME_VISIT_GAP,
  storePlaces,
  withPlaces,
  type LocationFix,
  type StoreModeEvent,
  type StoreModeState,
  type StoreModeStep,
  type StorePlace,
  type StoreStay,
} from './storeMode';

/** Whether the page may read the location. A browser doesn't say when it is only the approximate one. */
export type LocationAccess = 'allowed' | 'off';

/** The phone's location (core/location.ts). */
export interface StoreLocationSource {
  access$: Observable<LocationAccess>;
  /** Asks the browser for the location; only from a tap on *Turn on*. */
  request(): Promise<LocationAccess>;
  lastKnown(): Promise<LocationFix | null>;
  /** A fix now and every [everyMs] while subscribed. */
  fixes(everyMs: number): Observable<LocationFix>;
}

export type StoreMemory = { householdId: string; stay: StoreStay };

/** This phone told the household at [at] that it is at the store of [listId]. */
export type SharedVisit = { householdId: string; listId: string; at: number };

/** What the tracker keeps on this phone (core/storeModeSettings.ts). */
export interface StoreModeSettings {
  autoGeofence$: Observable<boolean>;
  /** Settings > Show when I'm in store: the household sees the store's name (DESIGN 20.16). */
  shareStorePresence$: Observable<boolean>;
  openListId$: Observable<string | null>;
  memory(): StoreMemory | null;
  setMemory(memory: StoreMemory | null): void;
  /** The visit the household was told last and that hasn't been cleared. */
  sharedVisit(): SharedVisit | null;
  setSharedVisit(visit: SharedVisit | null): void;
}

/** Store mode started, ended or goes on after opening the app; the shell says so. */
export type StoreNotice = {
  event: StoreModeEvent;
  /** The app just opened here and nobody touched it yet, so Shop opens on the store's list. */
  opensShop: boolean;
  /** Still the same visit as before: nothing new to say. */
  quiet: boolean;
};

const OPEN_SHOP_WITHIN = 8_000;
const COUNT_WAIT_MS = 1_500;
const SHARE_AGAIN_AFTER = 60 * 60_000;

export class StoreModeTracker {
  private readonly state = new BehaviorSubject<StoreModeState>(NO_STORE);
  private readonly places = new BehaviorSubject<StorePlace[] | null>(null);
  private readonly access = new BehaviorSubject<LocationAccess | null>(null);
  private householdId: string | null = null;
  private running: Subscription | null = null;
  private hiddenAt: number | null = null;
  private openedAt = 0;
  /** Shop may still open by itself: since [openedAt], until a touch or once it has. */
  private mayOpenShop = false;
  private waiting: StoreNotice[] = [];
  private listener: ((notice: StoreNotice) => void) | null = null;

  constructor(
    private readonly grocery: GroceryRepository,
    private readonly households: Pick<HouseholdRepository, 'setAtStore'>,
    private readonly source: StoreLocationSource,
    private readonly settings: StoreModeSettings,
    private readonly visible$: Observable<boolean>,
    private readonly clock: Clock,
  ) {}

  /** The store this phone is at, or null. Every fix moves seenAt; nobody who shows the store needs that. */
  readonly stay$: Observable<StoreStay | null> = this.state.pipe(
    map(currentStay),
    distinctUntilChanged((a, b) => deepEqual(a && { ...a, seenAt: 0 }, b && { ...b, seenAt: 0 })),
  );

  /** Null until the page has been on screen. */
  readonly access$: Observable<LocationAccess | null> = this.access.pipe(distinctUntilChanged());

  /** What to say, kept until the shell listens. */
  readonly notices$ = new Observable<StoreNotice>((subscriber) => {
    this.listener = (notice) => subscriber.next(notice);
    this.waiting.splice(0).forEach(this.listener);
    return () => {
      this.listener = null;
    };
  });

  /**
   * Follows [householdId], as its member [uid], until the returned function is called. [fromLink]: the page was opened by a notification, a
   * share or on another screen than Home, which decides what shows.
   */
  start(householdId: string, uid: string, fromLink: boolean): () => void {
    this.running?.unsubscribe();
    this.householdId = householdId;
    this.openedAt = this.clock.now();
    this.mayOpenShop = !fromLink;
    const memory = this.settings.memory();
    const stay = memory?.householdId === householdId ? memory.stay : null;
    this.state.next(opened({ ...NO_STORE, stay }, this.openedAt));
    const running = this.visible$.pipe(distinctUntilChanged()).subscribe((visible) => this.onVisible(visible));
    this.running = running;
    running.add(
      combineLatest([
        // A household always has a list, so none means that they haven't been read yet.
        this.grocery.observeCachedLists(householdId).pipe(filter((lists) => lists.length > 0)),
        this.settings.autoGeofence$,
        this.settings.openListId$,
      ])
        .pipe(
          map(([lists, on, open]) => (on ? storePlaces(lists, open) : [])),
          distinctUntilChanged(deepEqual),
          retryLoading(),
        )
        .subscribe((places) => {
          this.change((s) => withPlaces(s, places));
          this.places.next(places);
        }),
    );
    running.add(
      this.visible$
        .pipe(
          distinctUntilChanged(),
          switchMap((visible) => (visible ? this.source.access$ : of())),
        )
        .subscribe((access) => {
          this.access.next(access);
          // Without a location nothing could end it, and the household would go on seeing it.
          if (access === 'off') this.change((s) => withPlaces(s, []));
        }),
    );
    running.add(
      combineLatest([this.visible$, this.places, this.access])
        .pipe(
          map(([visible, places, access]) => visible && places !== null && places.length > 0 && access === 'allowed'),
          distinctUntilChanged(),
          switchMap((watch) => (watch ? this.watch() : of())),
        )
        .subscribe((fix) => void this.judge(fix)),
    );
    running.add(
      combineLatest([this.places, this.stay$, this.settings.shareStorePresence$, this.visible$])
        .pipe(
          // Until the lists are known, whether it is still at the last store isn't either.
          map(([places, at, share, visible]) =>
            places === null ? null : { listId: share ? (at?.listId ?? null) : null, visible },
          ),
          distinctUntilChanged(deepEqual),
          switchMap((now) => (now ? this.tellHousehold(householdId, uid, now.listId, now.visible) : EMPTY)),
        )
        .subscribe(),
    );
    return () => {
      if (this.running !== running) return;
      this.remember();
      running.unsubscribe();
      this.running = null;
      this.householdId = null;
      this.places.next(null);
      this.state.next(NO_STORE);
      // What nobody has shown yet isn't for the next person who signs in.
      this.waiting = [];
    };
  }

  /** Signed out: the next person starts without a store. */
  forget(): void {
    this.settings.setMemory(null);
    this.settings.setSharedVisit(null);
  }

  /** A touch, a key, or a link that opened: from now on the screen is the person's choice. */
  onUserInteraction(): void {
    this.mayOpenShop = false;
  }

  /** The arrival notification for [listId] was tapped. */
  async arrivedByNotification(listId: string): Promise<void> {
    const running = this.running;
    const places = await firstValueFrom(this.places.pipe(filter((p) => p !== null)));
    // Without the location nothing could end it.
    const access = await firstValueFrom(this.access.pipe(filter((a) => a !== null)));
    if (access !== 'allowed' || this.running !== running) return;
    this.change((s) => arrivedByNotification(s, listId, places, this.clock.now()));
  }

  /** *Turn on* was tapped; false when the browser won't allow it. */
  async turnOnLocation(): Promise<boolean> {
    const access = await this.source.request();
    if (this.running) this.access.next(access);
    return access === 'allowed';
  }

  private onVisible(visible: boolean): void {
    const now = this.clock.now();
    if (!visible) {
      this.hiddenAt = now;
      this.remember();
      return;
    }
    if (this.hiddenAt !== null && now - this.hiddenAt >= SAME_VISIT_GAP) {
      this.openedAt = now;
      this.mayOpenShop = true;
      this.change((s) => ({ state: opened(s, now), events: [] }));
    }
    this.hiddenAt = null;
  }

  /**
   * Writes a change, and the same store again every hour while the page shows, so it doesn't get too old (DESIGN
   * 20.16). The visit is saved before each write: a write that waits for signal reaches the server even after this
   * stops waiting, so leaving has to clear it, also after the page was closed. A failed write is never shown.
   */
  private tellHousehold(hid: string, uid: string, listId: string | null, visible: boolean): Observable<void> {
    const write = () => defer(() => this.households.setAtStore(hid, uid, listId)).pipe(catchError(() => EMPTY));
    const saved = this.settings.sharedVisit();
    const last = saved?.householdId === hid ? saved : null;
    if (listId === null) {
      if (last === null) return EMPTY;
      this.settings.setSharedVisit(null);
      return write();
    }
    if (!visible) return EMPTY;
    const wait = last?.listId === listId ? Math.max(0, last.at + SHARE_AGAIN_AFTER - this.clock.now()) : 0;
    return timer(wait, SHARE_AGAIN_AFTER).pipe(
      mergeMap(() => {
        this.settings.setSharedVisit({ householdId: hid, listId, at: this.clock.now() });
        return write();
      }),
    );
  }

  private watch(): Observable<LocationFix> {
    return new Observable((subscriber) => {
      const fixes = this.source.fixes(CHECK_EVERY).subscribe((fix) => subscriber.next(fix));
      void this.source.lastKnown().then((fix) => fix && !subscriber.closed && subscriber.next(fix));
      return () => fixes.unsubscribe();
    });
  }

  private async judge(fix: LocationFix): Promise<void> {
    const known = this.places.value;
    const running = this.running;
    if (!known) return;
    const places = await this.withCounts(fix, known);
    if (this.running !== running) return;
    this.change((s) => next(s, fix, places, this.clock.now()));
    // Opened again in the store it was already at: Shop opens, and there is nothing new to say.
    const stay = currentStay(this.state.value);
    if (stay?.seenAt === fix.at && this.takeShopOpening()) {
      const event: StoreModeEvent = { kind: 'arrived', listId: stay.listId, storeName: stay.storeName };
      this.tell({ event, opensShop: true, quiet: true });
    }
  }

  /** What is left to buy, read only when two lists' stores are at the same place and that has to decide. */
  private async withCounts(fix: LocationFix, known: StorePlace[]): Promise<StorePlace[]> {
    const hid = this.householdId;
    const rivals = rivalsAt(fix, known);
    if (hid === null || currentStay(this.state.value) || rivals.length < 2) return known;
    const counts = new Map(
      await Promise.all(
        rivals.map(async ({ listId }) => {
          const toBuy = await firstValueFrom(
            this.grocery.observeItems(hid, listId).pipe(
              map((items) => items.filter((i) => !i.checked).length),
              timeout(COUNT_WAIT_MS),
              catchError(() => of(0)),
            ),
            { defaultValue: 0 },
          );
          return [listId, toBuy] as const;
        }),
      ),
    );
    return known.map((p) => ({ ...p, toBuy: counts.get(p.listId) ?? 0 }));
  }

  private change(rule: (state: StoreModeState) => StoreModeStep): void {
    const before = this.state.value.stay;
    const { state, events } = rule(this.state.value);
    this.state.next(state);
    if (state.stay?.enteredAt !== before?.enteredAt || state.stay?.listId !== before?.listId) this.remember();
    for (const event of events) {
      this.tell({ event, opensShop: event.kind === 'arrived' && this.takeShopOpening(), quiet: false });
    }
  }

  private tell(notice: StoreNotice): void {
    if (this.listener) this.listener(notice);
    else this.waiting.push(notice);
  }

  private remember(): void {
    if (this.householdId === null) return;
    const { stay } = this.state.value;
    this.settings.setMemory(stay && { householdId: this.householdId, stay });
  }

  /** True once, when Shop should open by itself. */
  private takeShopOpening(): boolean {
    const may = this.mayOpenShop && this.clock.now() - this.openedAt <= OPEN_SHOP_WITHIN;
    this.mayOpenShop = false;
    return may;
  }
}
