// What an ingredient is called on a grocery list and which product it means (DESIGN 5.5, after v1), ported from
// ShoppingName and ProductLink.
import type { Product } from '../pantry/models';
import { NameKey } from '../pantry/rules';
import { PantryMatch } from './box';
import type { Ingredient } from './models';
import { IngredientParser } from './parser';

/** Size words, dropped only at the start ("large eggs"). */
const SIZE = [
  'extra-large',
  'extra large',
  'x-large',
  'xl',
  'large',
  'medium',
  'small',
  'big',
  'jumbo',
  'heaping',
  'heaped',
  'level',
  'generous',
];
/** Preparation and freshness words, dropped at the start or the end ("onion finely chopped"). */
const PREP = [
  ...'fresh freshly ripe chopped diced minced sliced grated shredded peeled crushed finely roughly coarsely thinly'.split(
    ' ',
  ),
  ...'thickly cubed halved quartered mashed melted softened beaten toasted cooked uncooked drained rinsed trimmed'.split(
    ' ',
  ),
  ...'pitted seeded deseeded deveined boneless skinless packed lightly firmly sifted room-temperature'.split(' '),
  'room temperature',
  'about',
  'approximately',
  'and',
  'extra-virgin',
  'extra virgin',
];
/** Portions, dropped at the start: what the recipe uses, which doesn't say how much to buy ("8 slices bacon"). */
const PORTION = new Set(
  (
    'slice slices sprig sprigs stick sticks stalk stalks strips handful handfuls pinch pinches dash dashes splash ' +
    'drizzle sprinkle squeeze drops knob piece pieces wedge wedges leaves inch inches'
  ).split(' '),
);
/** Portions that also come after the food ("8 bacon slices"); "bay leaves" and "cinnamon sticks" are the food. */
const PORTION_AFTER = new Set('slice slices sprig sprigs stalk stalks'.split(' '));
/** What a food is sold in, dropped at the start; the count stays ("1 bunch cilantro" is one). */
const SOLD_IN = (
  'bunch bunches head heads bulb bulbs ear ears can cans tin tins jar jars bottle bottles bag bags box boxes ' +
  'carton cartons tub tubs'
).split(' ');
const ARTICLE = ['a', 'an', 'of', 'few', 'half a', 'half an'];
const LEADING = new Set([...SIZE, ...PREP, ...PORTION, ...SOLD_IN, ...ARTICLE]);
const PREPARED = new Set(PREP);
const TRAILING = new Set([...PREP, ...PORTION_AFTER]);
/** "Juice and zest of 1 lemon" is bought as a lemon. */
const JUICE_OF = /^(?:the )?(?:juice|zest)(?: and (?:juice|zest))? (?:of|from) /i;
/** Bought once in a while, whatever the recipe's number: as the whole name or its last words. */
const NO_AMOUNT = [
  ...'salt cayenne paprika cumin cinnamon nutmeg allspice cardamom turmeric saffron oregano thyme rosemary'.split(' '),
  ...'marjoram seasoning peppercorns oil'.split(' '),
  'black pepper',
  'white pepper',
  'ground pepper',
  'pepper flakes',
  'chili flakes',
  'chili powder',
  'garlic powder',
  'onion powder',
  'curry powder',
  'baking powder',
  'baking soda',
  'vanilla extract',
];
/** Units counted as pieces: "2 cans tomatoes" is 2 of an item called tomatoes. */
const COUNTED = new Set<string | null>(['can', 'package', null]);
/** Phrases that end the name: "salt to taste", "parsley for garnish", "butter or margarine". */
const TAIL = /\s+(?:to taste|for (?:garnish|serving|the \w+)|as needed|if needed|optional|divided|plus more.*|or .*)$/i;
const PARENS = /\([^)]*\)/g;
const EDGE_PUNCTUATION = /^[\s,.;:*-]+|[\s,.;:*-]+$/g;

function dropLeading(words: string[], drop: Set<string>): string[] {
  let i = 0;
  while (i < words.length - 1) {
    const two = `${words[i]} ${words[i + 1]}`.toLowerCase();
    if (drop.has(two) && i + 2 < words.length) i += 2;
    else if (drop.has(words[i]!.toLowerCase())) i += 1;
    else return words.slice(i);
  }
  return words.slice(i);
}

function dropTrailing(words: string[], drop: Set<string>): string[] {
  let end = words.length;
  while (end > 1 && drop.has(words[end - 1]!.toLowerCase())) end--;
  return words.slice(0, end);
}

/** What follows "juice of", or null when the text doesn't start with it. */
const juiceOf = (text: string) => (JUICE_OF.test(text) ? text.replace(JUICE_OF, '').trim() : null);

const wordsOf = (text: string) =>
  text
    .split(' ')
    .map((w) => w.replace(/^-+/, ''))
    .filter((w) => w !== '');

function isPortion(line: string): boolean {
  const words = wordsOf(NameKey.clean(line.replace(PARENS, ' ').split(',')[0]!).toLowerCase());
  const kept = dropLeading(words, LEADING);
  const end = dropTrailing(kept, PREPARED);
  return (
    words.slice(0, words.length - kept.length).some((w) => PORTION.has(w)) ||
    (end.length > 1 && PORTION_AFTER.has(end.at(-1)!))
  );
}

function hasNoAmount(line: string): boolean {
  const name = ShoppingName.of(line).toLowerCase();
  return NO_AMOUNT.some((n) => name === n || name.endsWith(` ${n}`));
}

/**
 * "1 extra-large onion, finely diced" is bought as "Onion": size, preparation and freshness words around the name are
 * dropped, as is anything after a comma, in parentheses, after "or" and phrases such as "to taste". So are the words
 * for a portion ("8 slices bacon"), for what it comes in ("1 bunch cilantro") and "juice of". Words that change what
 * is bought (ground, whole, frozen, baby, hot) stay.
 */
export const ShoppingName = {
  of(name: string): string {
    let text = NameKey.clean(NameKey.plainSpaces(name).replace(PARENS, ' ').split(',')[0]!);
    text = text.replace(TAIL, '').replace(EDGE_PUNCTUATION, '');
    const fruit = juiceOf(text);
    if (fruit !== null) text = fruit.slice(IngredientParser.quantity(fruit)?.end ?? 0);
    let words = dropLeading(wordsOf(text), LEADING);
    words = dropTrailing(words, TRAILING);
    const result = words.join(' ').replace(EDGE_PUNCTUATION, '');
    const cleaned = result || NameKey.clean(name);
    return cleaned.charAt(0).toUpperCase() + cleaned.slice(1);
  },

  /**
   * How many to buy at [factor] times the recipe, always whole ("½ onion" is 1), or null when the line doesn't say: a
   * measure ("2 tbsp"), a portion ("8 slices") or a spice or oil, which is bought once in a while.
   */
  count(parsed: Ingredient, factor: number): number | null {
    const line = parsed.name ?? parsed.raw;
    const fruit = juiceOf(NameKey.clean(line));
    const count = parsed.qty ?? (fruit === null ? null : (IngredientParser.quantity(fruit)?.value ?? null));
    if (count === null || !COUNTED.has(parsed.unit)) return null;
    if (parsed.unit === null && (isPortion(line) || hasNoAmount(line))) return null;
    return Math.ceil(count * factor - 1e-9);
  },
};

/** The household's products with their words worked out once, for linking many ingredients. */
export class ProductIndex {
  readonly byKey = new Map<string, Product>();
  readonly aliases: [Product, [string, Set<string>][]][];
  readonly words = new Map<Product, Set<string>>();

  constructor(products: Product[]) {
    for (const p of products) if (!this.byKey.has(p.nameKey)) this.byKey.set(p.nameKey, p);
    this.aliases = products
      .filter((p) => p.aliases.length > 0)
      .map((p) => [p, p.aliases.map((a): [string, Set<string>] => [a, PantryMatch.words(a)])]);
    for (const p of products) {
      const w = PantryMatch.words(p.nameKey);
      if (w.size > 0) this.words.set(p, w);
    }
  }

  /** Every word that could link an ingredient to [product]: its name's and its aliases'. */
  linkWords(product: Product): Set<string> {
    return new Set([...(this.words.get(product) ?? []), ...product.aliases.flatMap((a) => [...PantryMatch.words(a)])]);
  }
}

const sameSet = (a: Set<string>, b: Set<string>) => a.size === b.size && [...a].every((w) => b.has(w));

/**
 * The household product a recipe ingredient means, in stock or not. Names the household taught a product (aliases)
 * come first. Otherwise words are compared singular, and a product matches when its words are all in the ingredient
 * with at most one more; the most shared words win. A product with more words than the ingredient never matches.
 */
export const ProductLink = {
  find(name: string, products: Product[] | ProductIndex, wanted?: Set<string>): Product | null {
    const index = products instanceof ProductIndex ? products : new ProductIndex(products);
    const want = wanted ?? PantryMatch.words(name);
    const key = NameKey.of(name);
    const exact = index.byKey.get(key);
    if (exact) return exact;
    if (want.size === 0) return null;
    // A name someone taught a product, by renaming a recipe item, wins over a word match.
    const taught = index.aliases.find(([, aliases]) => aliases.some(([alias, w]) => alias === key || sameSet(w, want)));
    if (taught) return taught[0];
    const ordered = PantryMatch.wordList(name);
    let best: Product | null = null;
    let bestSize = -1;
    let bestTail = -1;
    for (const [product, w] of index.words) {
      if (![...w].every((x) => want.has(x)) || want.size - w.size > 1) continue;
      // Head noun tie-break: in English ("flour tortillas"), the trailing noun identifies the item.
      const tail = Math.max(-1, ...[...w].map((x) => ordered.lastIndexOf(x)));
      const better =
        w.size > bestSize ||
        (w.size === bestSize && tail > bestTail) ||
        (w.size === bestSize && tail === bestTail && best !== null && product.nameKey < best.nameKey);
      if (better) {
        best = product;
        bestSize = w.size;
        bestTail = tail;
      }
    }
    return best;
  },
};
