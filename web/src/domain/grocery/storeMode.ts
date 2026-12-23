// When store mode starts and ends (DESIGN 20.15), ported from StoreMode.kt; both apps run the storeMode cases in
// parity-cases.json. Times are epoch milliseconds.
import { distanceMeters } from './geofence';
import { storeNameOr, type GroceryList, type StoreLocation } from './models';

/** Where the phone was at [at], and how sure it is. Never written anywhere or sent (DESIGN 20.16). */
export type LocationFix = { lat: number; lng: number; accuracyMeters: number; at: number };

/** A list whose store can start store mode. [toBuy] is only asked for when two stores share a place. */
export type StorePlace = {
  listId: string;
  name: string;
  location: Pick<StoreLocation, 'lat' | 'lng' | 'radiusMeters'>;
  isDefault: boolean;
  isOpen: boolean;
  toBuy: number;
};

/** The lists with a store whose switch is on. */
export const storePlaces = (lists: readonly GroceryList[], openListId: string | null = null): StorePlace[] =>
  lists.flatMap((list) =>
    list.storeLocation?.autoInStore
      ? [
          {
            listId: list.id,
            name: storeNameOr(list.storeLocation, list.name),
            location: list.storeLocation,
            isDefault: list.isDefault,
            isOpen: list.id === openListId,
            toBuy: 0,
          },
        ]
      : [],
  );

/** Being at the store of [listId]; [seenAt] is the last good fix that said so. */
export type StoreStay = { listId: string; storeName: string; enteredAt: number; seenAt: number };

/** Store mode as this phone knows it. [stay] is kept while the app is closed; [currentStay] is the one to show. */
export type StoreModeState = {
  stay: StoreStay | null;
  /** The app was opened so long after [stay] that only a new fix can say whether it still holds. */
  doubted: boolean;
  /** Set when the app opens, until a fix taken since then has been judged: one fix is enough then. */
  openedAt: number | null;
  /** The store the good fixes in a row have been inside of, and the first of them. */
  insideId: string | null;
  insideSince: number | null;
  /** The first of the good fixes in a row that were clearly outside of [stay]'s store. */
  outsideSince: number | null;
};

export const NO_STORE: StoreModeState = {
  stay: null,
  doubted: false,
  openedAt: null,
  insideId: null,
  insideSince: null,
  outsideSince: null,
};

export const currentStay = (state: StoreModeState): StoreStay | null => (state.doubted ? null : state.stay);

export type StoreModeEvent = { kind: 'arrived' | 'left'; listId: string; storeName: string };
export type StoreModeStep = { state: StoreModeState; events: StoreModeEvent[] };

const MINUTE = 60_000;
const HOUR = 60 * MINUTE;
const MAX_FIX_AGE = 2 * MINUTE;
/** Away for less than this, coming back to the app changes nothing. */
export const SAME_VISIT_GAP = 5 * MINUTE;
/** How often the app asks where the phone is while it is on screen. */
export const CHECK_EVERY = 30_000;
/** Two fixes CHECK_EVERY apart enter; the phone may deliver the second one a little early. */
const ENTER_GAP = 27_000;
/** Others stop seeing a visit after this long, and so does this phone until a fix confirms it. */
export const DOUBT_AFTER = 2 * HOUR;
const TELL_LEFT_WITHIN = 12 * HOUR;
const MIN_ACCURACY_METERS = 100;
const LEAVE_MARGIN_METERS = 50;
/** Two lists' stores closer than this are the same place, saved twice. */
const SAME_PLACE_METERS = 50;

const unchanged = (state: StoreModeState): StoreModeStep => ({ state, events: [] });
const isGoodFor = (fix: LocationFix, place: StorePlace) =>
  fix.accuracyMeters <= Math.max(MIN_ACCURACY_METERS, place.location.radiusMeters);
const distance = (a: { lat: number; lng: number }, b: { lat: number; lng: number }) =>
  distanceMeters(a.lat, a.lng, b.lat, b.lng);

/** The app opened: a cold start, or back after SAME_VISIT_GAP or more. */
export const opened = (state: StoreModeState, now: number): StoreModeState => ({
  ...NO_STORE,
  stay: state.stay,
  doubted: state.stay !== null && now - state.stay.seenAt >= DOUBT_AFTER,
  openedAt: now,
});

/** Judges one [fix] against the stores in [places]. */
export function next(
  state: StoreModeState,
  fix: LocationFix,
  places: readonly StorePlace[],
  now: number,
): StoreModeStep {
  const step = withPlaces(state, places);
  const before = step.state;
  if (now - fix.at > MAX_FIX_AGE) return step;
  const stay = before.stay;
  const here = stay ? places.find((p) => p.listId === stay.listId) : undefined;
  if (here && !isGoodFor(fix, here)) return step;
  // A last known fix from before the app opened can start store mode, but doesn't use up the first look.
  const firstLook = before.openedAt !== null;
  const openedAt = before.openedAt !== null && fix.at < before.openedAt ? before.openedAt : null;

  if (stay && here) {
    const away = distance(fix, here.location);
    if (away <= here.location.radiusMeters) {
      const again = before.doubted;
      return {
        state: {
          ...NO_STORE,
          stay: { ...stay, enteredAt: again ? fix.at : stay.enteredAt, seenAt: fix.at },
          openedAt,
        },
        events: again ? [{ kind: 'arrived', listId: stay.listId, storeName: stay.storeName }] : [],
      };
    }
    if (away <= here.location.radiusMeters + LEAVE_MARGIN_METERS) {
      return unchanged({ ...before, openedAt, outsideSince: null });
    }
    const inside = insideWith(before, fix, places);
    // The second of two different fixes, or the first one taken since the app opened.
    const secondFix = before.outsideSince !== null && fix.at > before.outsideSince;
    const sinceOpen = firstLook && openedAt === null;
    if (!secondFix && !sinceOpen) return unchanged({ ...inside, outsideSince: before.outsideSince ?? fix.at });
    const left: StoreModeEvent[] =
      now - stay.seenAt <= TELL_LEFT_WITHIN ? [{ kind: 'left', listId: stay.listId, storeName: stay.storeName }] : [];
    const after = enterOr(
      { ...inside, stay: null, doubted: false, outsideSince: null },
      fix,
      places,
      firstLook,
      openedAt,
    );
    return { state: after.state, events: [...left, ...after.events] };
  }
  return enterOr(insideWith(before, fix, places), fix, places, firstLook, openedAt);
}

/**
 * The stores changed, or a switch: ends store mode at once when its store can't start it any more, without a message.
 * A store that was renamed keeps its stay under the new name.
 */
export function withPlaces(state: StoreModeState, places: readonly StorePlace[]): StoreModeStep {
  const { stay } = state;
  if (!stay) return unchanged(state);
  const place = places.find((p) => p.listId === stay.listId);
  if (!place) return unchanged({ ...NO_STORE, openedAt: state.openedAt });
  return unchanged(place.name === stay.storeName ? state : { ...state, stay: { ...stay, storeName: place.name } });
}

/** A tap on the arrival notification counts as a good fix inside; a real one can still end it. */
export function arrivedByNotification(
  state: StoreModeState,
  listId: string,
  places: readonly StorePlace[],
  now: number,
): StoreModeStep {
  const place = places.find((p) => p.listId === listId);
  if (!place || currentStay(state)?.listId === listId) return unchanged(state);
  return entered(place, now, state.openedAt);
}

/** The nearest store [fix] is in and the others at the same place, nearest first. */
export function rivalsAt(fix: LocationFix, places: readonly StorePlace[]): StorePlace[] {
  const inside = places
    .filter((p) => isGoodFor(fix, p) && distance(fix, p.location) <= p.location.radiusMeters)
    .sort((a, b) => distance(fix, a.location) - distance(fix, b.location));
  const nearest = inside[0];
  return nearest ? inside.filter((p) => distance(nearest.location, p.location) <= SAME_PLACE_METERS) : [];
}

/** The store [fix] is in: the nearest, and of those at the same place the one most likely wanted. */
const storeAt = (fix: LocationFix, places: readonly StorePlace[]): StorePlace | undefined =>
  rivalsAt(fix, places).sort(
    (a, b) =>
      Number(b.toBuy > 0) - Number(a.toBuy > 0) ||
      Number(b.isOpen) - Number(a.isOpen) ||
      Number(b.isDefault) - Number(a.isDefault),
  )[0];

function enterOr(
  state: StoreModeState,
  fix: LocationFix,
  places: readonly StorePlace[],
  firstLook: boolean,
  openedAt: number | null,
): StoreModeStep {
  const place = places.find((p) => p.listId === state.insideId);
  if (!place || state.insideSince === null) {
    // Too rough for every store says nothing: the first look is still to come.
    return unchanged({ ...state, openedAt: places.some((p) => isGoodFor(fix, p)) ? openedAt : state.openedAt });
  }
  return firstLook || fix.at - state.insideSince >= ENTER_GAP ? entered(place, fix.at, openedAt) : unchanged(state);
}

const entered = (place: StorePlace, at: number, openedAt: number | null): StoreModeStep => ({
  state: {
    ...NO_STORE,
    stay: { listId: place.listId, storeName: place.name, enteredAt: at, seenAt: at },
    openedAt,
  },
  events: [{ kind: 'arrived', listId: place.listId, storeName: place.name }],
});

/** Follows which store the good fixes in a row are inside of. */
function insideWith(state: StoreModeState, fix: LocationFix, places: readonly StorePlace[]): StoreModeState {
  if (!places.some((p) => isGoodFor(fix, p))) return state;
  const place = storeAt(fix, places);
  if (!place) return { ...state, insideId: null, insideSince: null };
  // Another list at the same place is still the same place.
  const same = state.insideId !== null && rivalsAt(fix, places).some((p) => p.listId === state.insideId);
  return { ...state, insideId: place.listId, insideSince: same ? state.insideSince : fix.at };
}
