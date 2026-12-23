// What is worth knowing before buying a food (DESIGN 5.3), ported from BuyHints.
import type { PantryData, QuantityUnit } from '../pantry/models';
import { NameKey } from '../pantry/rules';
import { addDays, type LocalDate } from '../time';

/** `have` at home, and on how many days it was thrown away lately. */
export type BuyHint = { have: number | null; unit: QuantityUnit; thrown: number | null };

export const BuyHints = {
  /** "Lately". */
  LATELY_DAYS: 60,
  /** Thrown away on this many days lately, it is worth buying less. */
  OFTEN: 3,

  of(name: string, data: PantryData, today: LocalDate): BuyHint | null {
    const key = NameKey.of(name);
    const product = data.products.find((p) => p.nameKey === key) ?? data.products.find((p) => p.aliases.includes(key));
    if (!product) return null;
    const have = data.batches
      .filter((b) => b.productId === product.id && b.quantity > 0 && (b.expiryDate === null || b.expiryDate >= today))
      .reduce((sum, b) => sum + b.quantity, 0);
    const since = addDays(today, -BuyHints.LATELY_DAYS);
    const thrown = new Set((product.thrownOn ?? []).filter((d) => d > since && d <= today)).size;
    if (have <= 0 && thrown < BuyHints.OFTEN) return null;
    return { have: have > 0 ? have : null, unit: product.unit, thrown: thrown >= BuyHints.OFTEN ? thrown : null };
  },
};
