// Several items at once, spoken, typed or pasted (DESIGN 5.3), ported from AddMany.
import { Amounts } from '../pantry/amounts';
import { NameKey } from '../pantry/rules';
import { parseSharedGroceryText } from './geofence';
import { parseQuickAdd } from './service';
import { spokenItems } from './spokenItems';

/** A line of the "Add several items" sheet, written as in the quick-add field: "2 lb chicken". */
export type ManyLine = { text: string; unsure: boolean };

export const lineKey = (line: Pick<ManyLine, 'text'>): string => NameKey.of(parseQuickAdd(line.text).name);

/** `products` are the household's own names. */
export const AddMany = {
  /** Longer than any list someone types; the field stops here. */
  MAX_TEXT_LENGTH: 2_000,

  /** Whether text typed in the quick-add field is several items: it has commas or lines. */
  isMany: (text: string): boolean => parseSharedGroceryText(text).length > 1,

  spoken: (text: string, products: string[]): ManyLine[] =>
    spokenItems(text, products).map((i) => ({
      text: [i.quantity === null ? null : Amounts.format(i.quantity), i.unit, i.name]
        .filter((p) => p !== null)
        .join(' '),
      unsure: i.unsure,
    })),

  /** Typed or pasted: one item for each comma or line; without them, read as if it were spoken. */
  typed(text: string, products: string[]): ManyLine[] {
    const parts = parseSharedGroceryText(text);
    if (parts.length <= 1) return AddMany.spoken(text, products);
    const known = new Set(products.map(NameKey.of));
    return parts.flatMap((part) =>
      /\sand\s/i.test(part) && !known.has(NameKey.of(part))
        ? AddMany.spoken(part, products)
        : [{ text: part, unsure: false }],
    );
  },

  /** `lines` and then `more`; an item already there keeps its place and takes the new amount, if one was given. */
  merge: (lines: ManyLine[], more: ManyLine[]): ManyLine[] =>
    more.reduce((all, line) => {
      const at = all.findIndex((l) => lineKey(l) === lineKey(line));
      if (at < 0) return [...all, line];
      return parseQuickAdd(line.text).quantity === null ? all : all.map((l, i) => (i === at ? line : l));
    }, lines),
};
