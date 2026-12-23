// Desktop inline Pantry quick-add parser: e.g. "2 milk fridge +7d", "500g rice pantry +6m", "chicken freezer +3m".
import { guessCategoryForNewProduct } from '../grocery/aisles';
import { parseQuickAdd } from '../grocery/service';
import { addDays, addMonths, type LocalDate } from '../time';
import {
  defaultLocationFor,
  LOCATIONS,
  PantryLimits,
  type BuiltinLocation,
  type Location,
  type Product,
} from './models';
import { NameCase } from './nameCase';
import { NameKey, ShelfLife } from './rules';
import type { StockDraft } from './service';

const EXPIRY_TOKEN = /(?:^|\s)\+(\d{1,4})\s*([dwmy])(?=\s|$)/i;
const BUILTIN_SET = new Set<string>(LOCATIONS);

function parseExpiryToken(raw: string, today: LocalDate): { rest: string; expiryDate: LocalDate | null } {
  const match = EXPIRY_TOKEN.exec(raw);
  if (!match) return { rest: raw, expiryDate: null };
  const n = Number(match[1]);
  const unit = match[2]!.toLowerCase();
  if (!Number.isFinite(n) || n <= 0) return { rest: raw, expiryDate: null };
  let expiryDate: LocalDate | null = null;
  if (unit === 'd' && n <= 3650) expiryDate = addDays(today, n);
  else if (unit === 'w' && n <= 520) expiryDate = addDays(today, n * 7);
  else if (unit === 'm' && n <= 120) expiryDate = addMonths(today, n);
  else if (unit === 'y' && n <= 10) expiryDate = addMonths(today, n * 12);
  if (!expiryDate) return { rest: raw, expiryDate: null };
  const before = raw.slice(0, match.index);
  const after = raw.slice(match.index + match[0].length);
  return { rest: `${before} ${after}`.trim(), expiryDate };
}

function escapeRegExp(s: string): string {
  return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

function parseLocationToken(
  raw: string,
  customLocations: readonly string[],
): { rest: string; location: Location | null } {
  // Match custom locations longest-first at the end (e.g. "Garage Freezer"), then built-in locations.
  const candidates: { pattern: string; value: Location }[] = [
    ...customLocations
      .map((l) => l.trim())
      .filter(Boolean)
      .sort((a, b) => b.length - a.length)
      .map((value) => ({ pattern: value, value })),
    ...LOCATIONS.map((value): { pattern: string; value: BuiltinLocation } => ({ pattern: value, value })),
  ];
  for (const { pattern, value } of candidates) {
    const re = new RegExp(`^(.+?)\\s+(?:in\\s+)?${escapeRegExp(pattern)}$`, 'i');
    const match = re.exec(raw);
    if (match && match[1]!.trim() !== '') {
      return { rest: match[1]!.trim(), location: value };
    }
  }
  return { rest: raw, location: null };
}

/**
 * Parses a single-line desktop pantry entry like "2 milk fridge +7d" or "500g rice pantry +6m" into a StockDraft.
 * Reuses existing product defaults (unit, category, shelf-life, staple settings) when matched by nameKey.
 */
export function parsePantryQuickAdd(
  input: string,
  today: LocalDate,
  products: readonly Product[],
  productsWithStock: ReadonlySet<string>,
  customLocations: readonly string[] = [],
): StockDraft | null {
  const trimmed = NameKey.clean(input);
  if (!trimmed) return null;

  const { rest: afterExpiry, expiryDate: parsedExpiry } = parseExpiryToken(trimmed, today);
  if (!afterExpiry) return null;

  const { rest: afterLoc, location: parsedLocation } = parseLocationToken(afterExpiry, customLocations);
  // "milk - organic" is still Milk: what follows the dash is a note, which pantry items no longer have.
  const parsed = parseQuickAdd(afterLoc);
  const cleanName = NameKey.clean(parsed.name).slice(0, PantryLimits.MAX_NAME_LENGTH).trim();
  if (!cleanName) return null;

  const key = NameKey.of(cleanName);
  const existing = products.find((p) => p.nameKey === key) ?? null;

  const category = existing ? existing.category : guessCategoryForNewProduct(cleanName, [...products]);
  const location: Location = parsedLocation ?? (existing ? existing.defaultLocation : defaultLocationFor(category));
  const unitLocked = existing && productsWithStock.has(existing.id) ? existing.unit : null;
  const unit = unitLocked ?? parsed.unit ?? existing?.unit ?? 'pcs';
  const quantity = parsed.quantity ?? 1;

  let expiryDate = parsedExpiry;
  if (expiryDate === null && existing && (BUILTIN_SET.has(location) || existing.typicalShelfLifeDays !== null)) {
    const suggestedDays = ShelfLife.suggestDays(existing, location);
    if (suggestedDays !== null) expiryDate = addDays(today, suggestedDays);
  }

  return {
    name: existing ? existing.name : NameCase.title(cleanName),
    quantity,
    unit,
    expiryDate,
    dateType: 'use_by',
    location,
    category,
    minQuantity: existing?.autoAddToGrocery ? existing.minQuantity : null,
    autoAddToGrocery: existing?.autoAddToGrocery ?? false,
    buyQuantity: existing?.autoAddToGrocery ? existing.buyQuantity : null,
    preferredListId: existing?.preferredListId ?? null,
  };
}
