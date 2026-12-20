// Pure distance & geofence matching for store-linked grocery lists ($0 on-device, no paid Places API).
import type { GroceryList } from './models';

const EARTH_RADIUS_METERS = 6_371_000;
const toRad = (deg: number) => (deg * Math.PI) / 180;

/** Great-circle distance in meters between two WGS84 coordinates (Haversine). */
export function distanceMeters(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return EARTH_RADIUS_METERS * c;
}

/**
 * Returns the nearest store-linked list whose geofence contains (lat, lng), has autoInStore enabled, and (when
 * uncheckedCounts is provided) has at least 1 unchecked item to buy.
 */
export function matchingStore(
  lat: number,
  lng: number,
  lists: readonly GroceryList[],
  uncheckedCounts?: ReadonlyMap<string, number>,
): GroceryList | null {
  let best: { list: GroceryList; dist: number } | null = null;
  for (const list of lists) {
    const loc = list.storeLocation;
    if (!loc || !loc.autoInStore) continue;
    if (uncheckedCounts && (uncheckedCounts.get(list.id) ?? 0) <= 0) continue;
    const dist = distanceMeters(lat, lng, loc.lat, loc.lng);
    if (dist <= loc.radiusMeters && (!best || dist < best.dist)) {
      best = { list, dist };
    }
  }
  return best?.list ?? null;
}

/** Lists with an armed geofence (autoInStore on + unchecked items when counts are known). */
export function armedStoreLists(
  lists: readonly GroceryList[],
  uncheckedCounts?: ReadonlyMap<string, number>,
): GroceryList[] {
  return lists.filter((list) => {
    const loc = list.storeLocation;
    if (!loc || !loc.autoInStore) return false;
    return !uncheckedCounts || (uncheckedCounts.get(list.id) ?? 0) > 0;
  });
}

/** Parses shared plain text (non-URL) or voice/URL quick-add lists into individual grocery lines. */
export function parseSharedGroceryText(raw: string | null | undefined): string[] {
  if (!raw || raw.trim() === '') return [];
  const trimmed = raw.trim();
  if (/^https?:\/\//i.test(trimmed)) return [];
  const seen = new Set<string>();
  const out: string[] = [];
  for (const line of trimmed.split(/\r?\n/)) {
    for (const piece of line.split(/,(?!\d)/)) {
      const clean = piece
        .replace(/^[\s\-*•·[\]xX☐☑✓]+/, '')
        .trim()
        .slice(0, 80);
      const key = clean.toLowerCase();
      if (clean && !seen.has(key)) {
        seen.add(key);
        out.push(clean);
        if (out.length >= 25) return out;
      }
    }
  }
  return out;
}
