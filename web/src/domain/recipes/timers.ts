/** One cooking duration found in a recipe step's text, ready to tap to start a timer. */
export type DetectedTimer = {
  /** Short label shown on the pill, e.g. "15 min", "1 hr 30 min", "10–12 min". */
  label: string;
  /** Total duration in seconds (for ranges like "10–12 min", uses the lower bound so food isn't overcooked). */
  seconds: number;
};

const NUM = String.raw`\d+(?:[.,]\d+)?(?:\s*[¼½¾])?|\d*\s*[¼½¾]`;
const RANGE_SEP = String.raw`\s*(?:-|–|—|\bto\b)\s*`;
const HOUR_UNIT = String.raw`(?:hours?|hrs?\.?|h)\b`;
const MIN_UNIT = String.raw`(?:minutes?|mins?\.?|m)\b`;
const SEC_UNIT = String.raw`(?:seconds?|secs?\.?)\b`;

const COMBINED = new RegExp(
  String.raw`(?<![\p{L}\p{N}])(${NUM})\s*${HOUR_UNIT}(?:\s*(?:and|,)?\s*)(${NUM})\s*${MIN_UNIT}`,
  'giu',
);
const SINGLE_OR_RANGE = new RegExp(
  String.raw`(?<![\p{L}\p{N}])(${NUM})(?:${RANGE_SEP}(${NUM}))?\s*(${HOUR_UNIT}|${MIN_UNIT}|${SEC_UNIT})`,
  'giu',
);

const MAX_SECONDS = 24 * 60 * 60;

function parseNumber(raw: string): number | null {
  const s = raw.trim().replace(',', '.');
  const frac = s.endsWith('¼') ? 0.25 : s.endsWith('½') ? 0.5 : s.endsWith('¾') ? 0.75 : null;
  if (frac !== null) {
    const whole = s.slice(0, -1).trim();
    if (whole === '') return frac;
    const parsed = Number(whole);
    return Number.isFinite(parsed) ? parsed + frac : null;
  }
  const parsed = Number(s);
  return Number.isFinite(parsed) ? parsed : null;
}

const formatNum = (value: number): string => (Number.isInteger(value) ? String(value) : String(value));

export const StepTimers = {
  detect(text: string): DetectedTimer[] {
    if (!text.trim()) return [];
    const matches: { start: number; end: number; seconds: number; label: string }[] = [];

    for (const m of text.matchAll(COMBINED)) {
      const hours = parseNumber(m[1] ?? '');
      const mins = parseNumber(m[2] ?? '');
      if (hours === null || mins === null) continue;
      const seconds = Math.round(hours * 3600 + mins * 60);
      if (seconds >= 1 && seconds <= MAX_SECONDS) {
        matches.push({
          start: m.index ?? 0,
          end: (m.index ?? 0) + m[0].length,
          seconds,
          label: StepTimers.formatDurationLabel(seconds),
        });
      }
    }

    for (const m of text.matchAll(SINGLE_OR_RANGE)) {
      const start = m.index ?? 0;
      const end = start + m[0].length;
      if (matches.some((existing) => existing.start < end && start < existing.end)) continue;
      const firstVal = parseNumber(m[1] ?? '');
      if (firstVal === null) continue;
      const secondVal = m[2] ? parseNumber(m[2]) : null;
      const unitRaw = (m[3] ?? '').toLowerCase().replace(/\.$/, '');
      const factor = unitRaw.startsWith('h') ? 3600 : unitRaw.startsWith('m') ? 60 : 1;
      const low = secondVal !== null ? Math.min(firstVal, secondVal) : firstVal;
      const high = secondVal !== null ? Math.max(firstVal, secondVal) : null;
      const seconds = Math.round(low * factor);
      if (seconds < 1 || seconds > MAX_SECONDS) continue;
      const label =
        high !== null && high > low
          ? `${formatNum(low)}–${formatNum(high)} ${unitRaw.startsWith('h') ? 'hr' : unitRaw.startsWith('m') ? 'min' : 'sec'}`
          : StepTimers.formatDurationLabel(seconds);
      matches.push({ start, end, seconds, label });
    }

    const seen = new Set<string>();
    const out: DetectedTimer[] = [];
    for (const m of matches.sort((a, b) => a.start - b.start)) {
      const key = `${m.seconds}:${m.label}`;
      if (seen.has(key)) continue;
      seen.add(key);
      out.push({ label: m.label, seconds: m.seconds });
    }
    return out;
  },

  /** Formats remaining [seconds] as "MM:SS" or "H:MM:SS". */
  formatCountdown(seconds: number): string {
    const clamped = Math.max(0, Math.trunc(seconds));
    const h = Math.floor(clamped / 3600);
    const m = Math.floor((clamped % 3600) / 60);
    const s = clamped % 60;
    const pad = (n: number) => String(n).padStart(2, '0');
    return h > 0 ? `${h}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`;
  },

  /** Short human label for a duration in seconds: "45 sec", "15 min", "1 hr 30 min". */
  formatDurationLabel(seconds: number): string {
    const h = Math.floor(seconds / 3600);
    const m = Math.floor((seconds % 3600) / 60);
    const s = seconds % 60;
    if (h > 0 && m > 0) return `${h} hr ${m} min`;
    if (h > 0) return `${h} hr`;
    if (m > 0 && s > 0) return `${m} min ${s} sec`;
    if (m > 0) return `${m} min`;
    return `${s} sec`;
  },
};
