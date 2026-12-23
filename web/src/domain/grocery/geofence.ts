// The distance to a store, for store mode (storeMode.ts), and shared grocery text.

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
