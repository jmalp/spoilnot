// The recipe box list, pantry matching and the editor's lines (DESIGN 5.5, 11.5), ported from RecipeBox.
import { NeedsAttention } from '../pantry/items';
import type { PantryData, Product } from '../pantry/models';
import { Expiry, NameKey, naturalOrder } from '../pantry/rules';
import { compareStrings, sortedWith, type LocalDate } from '../time';
import { RecipeLimits, type Ingredient, type Recipe, type Step } from './models';
import { IngredientParser } from './parser';
import { RecipeText, SourceUrl } from './text';

export type RecipeFilter =
  { kind: 'all' } | { kind: 'favorites' } | { kind: 'ready' } | { kind: 'expiring' } | { kind: 'tag'; tag: string };
export type RecipeSort = 'recent' | 'aToZ';
export type RecipeQuery = { search: string; filter: RecipeFilter; sort: RecipeSort };
export const DEFAULT_RECIPE_QUERY: RecipeQuery = { search: '', filter: { kind: 'all' }, sort: 'recent' };

/** How well a recipe's ingredients match what is currently usable in the pantry. */
export type RecipeStockMatch = {
  matched: number;
  total: number;
  missing: number;
  percent: number;
  /** The products expiring soon it would use up, the most urgent first. */
  expiring: string[];
  ready: boolean;
};

function matches(recipe: Recipe, search: string): boolean {
  const c = recipe.content;
  return (
    NameKey.of(c.title).includes(search) ||
    c.tags.some((t) => NameKey.of(t).includes(search)) ||
    c.ingredients.some((i) => NameKey.of(i.raw).includes(search))
  );
}

/** The recipe box list: search by title, ingredient and tag; All, Favorites, stock and tag chips; sort. */
export const RecipeBox = {
  /** Computes pantry stock coverage for every recipe against usable (non-expired) stock in [pantry]. */
  stockMatches(recipes: Recipe[], pantry: PantryData, today: LocalDate): Map<string, RecipeStockMatch> {
    const usableIds = new Set<string>();
    const expiringOn = new Map<string, LocalDate>();
    for (const b of pantry.batches) {
      if (b.quantity <= 0) continue;
      if (b.expiryDate !== null && b.expiryDate < today) continue;
      usableIds.add(b.productId);
      if (b.expiryDate !== null && NeedsAttention.usable(Expiry.of(b.expiryDate, today))) {
        const first = expiringOn.get(b.productId);
        if (first === undefined || b.expiryDate < first) expiringOn.set(b.productId, b.expiryDate);
      }
    }
    const result = new Map<string, RecipeStockMatch>();
    if (usableIds.size === 0) {
      for (const r of recipes) {
        const total = r.content.ingredients.length;
        result.set(r.id, { matched: 0, total, missing: total, percent: 0, expiring: [], ready: false });
      }
      return result;
    }
    const names = new Map(pantry.products.map((p) => [p.id, p.name]));
    const usableProducts: { id: string; keySets: Set<string>[] }[] = [];
    for (const p of pantry.products) {
      if (!usableIds.has(p.id)) continue;
      const keySets = [p.nameKey, ...p.aliases].map((k) => PantryMatch.words(k)).filter((s) => s.size > 0);
      if (keySets.length > 0) usableProducts.push({ id: p.id, keySets });
    }
    for (const recipe of recipes) {
      const ingredients = recipe.content.ingredients;
      let matched = 0;
      const matchedExpiring = new Set<string>();
      for (const ing of ingredients) {
        const lineWords = PantryMatch.words(ing.raw);
        if (lineWords.size === 0) continue;
        let bestId: string | null = null;
        let bestSize = 0;
        for (const p of usableProducts) {
          for (const w of p.keySets) {
            if (w.size > bestSize && [...w].every((x) => lineWords.has(x))) {
              bestId = p.id;
              bestSize = w.size;
            }
          }
        }
        if (bestId !== null) {
          matched++;
          if (expiringOn.has(bestId)) matchedExpiring.add(bestId);
        }
      }
      const total = ingredients.length;
      const missing = Math.max(0, total - matched);
      const percent = total === 0 ? 0 : Math.floor((matched * 100) / total);
      result.set(recipe.id, {
        matched,
        total,
        missing,
        percent,
        expiring: sortedWith([...matchedExpiring], (a, b) =>
          compareStrings(expiringOn.get(a)!, expiringOn.get(b)!),
        ).map((id) => names.get(id)!),
        ready: total > 0 && missing === 0,
      });
    }
    return result;
  },

  list(recipes: Recipe[], query: RecipeQuery, stockMatches?: Map<string, RecipeStockMatch>): Recipe[] {
    const search = NameKey.of(query.search);
    const f = query.filter;
    const filtered = recipes.filter((recipe) => {
      const m = stockMatches?.get(recipe.id);
      const chip =
        f.kind === 'all'
          ? true
          : f.kind === 'favorites'
            ? recipe.favorite
            : f.kind === 'ready'
              ? !!m && m.total > 0 && m.matched > 0
              : f.kind === 'expiring'
                ? (m?.expiring.length ?? 0) > 0
                : recipe.content.tags.some((t) => NameKey.of(t) === NameKey.of(f.tag));
      return chip && (search === '' || matches(recipe, search));
    });
    const byTitle = (a: Recipe, b: Recipe) => naturalOrder(a.content.title, b.content.title);
    if (f.kind === 'ready') {
      return sortedWith(
        filtered,
        (a, b) => (stockMatches?.get(b.id)?.percent ?? 0) - (stockMatches?.get(a.id)?.percent ?? 0),
        (a, b) => (stockMatches?.get(a.id)?.missing ?? 9999) - (stockMatches?.get(b.id)?.missing ?? 9999),
        byTitle,
      );
    }
    if (f.kind === 'expiring') {
      return sortedWith(
        filtered,
        (a, b) => (stockMatches?.get(b.id)?.expiring.length ?? 0) - (stockMatches?.get(a.id)?.expiring.length ?? 0),
        (a, b) => (stockMatches?.get(b.id)?.percent ?? 0) - (stockMatches?.get(a.id)?.percent ?? 0),
        (a, b) => (stockMatches?.get(a.id)?.missing ?? 9999) - (stockMatches?.get(b.id)?.missing ?? 9999),
        byTitle,
      );
    }
    if (query.sort === 'aToZ') return sortedWith(filtered, byTitle);
    // Newest first; a recipe not yet on the server (no time) is the newest of all.
    const time = (r: Recipe) => r.createdAt ?? Number.POSITIVE_INFINITY;
    return sortedWith(filtered, (a, b) => time(b) - time(a) || 0, byTitle);
  },

  /** User tags for the chips, the most used first. */
  tags(recipes: Recipe[]): string[] {
    const groups = new Map<string, string[]>();
    for (const tag of recipes.flatMap((r) => r.content.tags)) {
      const key = NameKey.of(tag);
      groups.set(key, [...(groups.get(key) ?? []), tag]);
    }
    return [...groups.entries()]
      .sort((a, b) => b[1].length - a[1].length || (a[0] < b[0] ? -1 : a[0] > b[0] ? 1 : 0))
      .map(([, spellings]) => spellings[0]!);
  },

  /** An existing recipe with the same canonical source link (DESIGN 5.5), or null. */
  duplicateOf(sourceUrl: string | null, recipes: Recipe[]): Recipe | null {
    const key = SourceUrl.canonical(sourceUrl);
    if (!key) return null;
    return recipes.find((r) => SourceUrl.canonical(r.content.sourceUrl) === key) ?? null;
  },
};

const WORD = /[^\p{L}\p{N}]+/u;
/** A grade of olive oil, not a different thing to buy (after v1, LOGIC-16): "extra-virgin olive oil" is olive oil. */
const GRADE = /(?<![\p{L}\p{N}])extra[- ]virgin(?![\p{L}\p{N}])/gu;
const VOWELS = 'aeiou';

/**
 * "Probably in pantry" (DESIGN 11.5): a product matches an ingredient when every word of its nameKey, singularized,
 * appears in the ingredient line. Only a hint; the user decides.
 */
export const PantryMatch = {
  singular(word: string): string {
    if (word.length <= 3) return word;
    if (word.endsWith('ies')) return `${word.slice(0, -3)}y`;
    if (word.endsWith('oes')) return word.slice(0, -2);
    if (word.endsWith('ches') || word.endsWith('shes') || word.endsWith('sses') || word.endsWith('xes'))
      return word.slice(0, -2);
    if (word.endsWith('ss') || word.endsWith('us') || word.endsWith('is')) return word;
    if (word.endsWith('s')) return word.slice(0, -1);
    return word;
  },

  /**
   * The form words are compared in (after v1, LOGIC-16), so both singulars of a plural meet: "cookies" (cooky or
   * cookie), "cookie", "chilies" and "chili" all become "cooki"/"chili"; "leaves" and "leaf", "knives" and "knife",
   * "olives" and "olive" become "leav", "kniv" and "oliv". Not a word to show anyone.
   */
  stem(word: string): string {
    const w = PantryMatch.singular(word);
    if (w.endsWith('ie')) return w.slice(0, -1);
    if (w.length >= 2 && w.endsWith('y') && !VOWELS.includes(w.at(-2)!)) return `${w.slice(0, -1)}i`;
    if (w.length > 3 && w.endsWith('fe')) return `${w.slice(0, -2)}v`;
    if (w.length > 3 && w.endsWith('ve')) return w.slice(0, -1);
    if (w.length > 3 && w.endsWith('f')) return `${w.slice(0, -1)}v`;
    return w;
  },

  wordList: (text: string): string[] =>
    NameKey.of(text)
      .replace(GRADE, ' ')
      .split(WORD)
      .filter((w) => w !== '')
      .map(PantryMatch.stem),

  words: (text: string): Set<string> => new Set(PantryMatch.wordList(text)),

  matches(nameKey: string, line: string): boolean {
    const product = PantryMatch.words(nameKey);
    const words = PantryMatch.words(line);
    return product.size > 0 && [...product].every((w) => words.has(w));
  },

  /**
   * The in-stock product that best matches [line] (checking both product names and learned aliases, picking the most
   * matched words, then the trailing head noun). When [today] is given, expired-only batches are ignored.
   */
  productFor(line: string, pantry: PantryData, today: string | null = null): Product | null {
    const inStock = new Set(
      pantry.batches
        .filter((b) => b.quantity > 0 && (today === null || b.expiryDate === null || b.expiryDate >= today))
        .map((b) => b.productId),
    );
    const ordered = PantryMatch.wordList(line);
    const lineWords = new Set(ordered);
    let best: Product | null = null;
    let bestSize = 0;
    let bestTail = -1;
    for (const p of pantry.products) {
      if (!inStock.has(p.id)) continue;
      for (const k of [p.nameKey, ...p.aliases]) {
        const w = PantryMatch.words(k);
        if (w.size === 0 || ![...w].every((x) => lineWords.has(x))) continue;
        const tail = Math.max(-1, ...[...w].map((x) => ordered.lastIndexOf(x)));
        if (w.size > bestSize || (w.size === bestSize && tail > bestTail)) {
          best = p;
          bestSize = w.size;
          bestTail = tail;
        }
      }
    }
    return best;
  },
};

/**
 * The editor's one-per-line text (DESIGN 5.5). A line ending in a colon, such as "For the sauce:", starts a group for
 * the lines after it.
 */
export const RecipeLines = {
  ingredientsToText: (ingredients: Ingredient[]): string => toText(ingredients.map((i) => [i.group, i.raw])),
  stepsToText: (steps: Step[]): string => toText(steps.map((s) => [s.group, s.text])),
  ingredients: (text: string): Ingredient[] =>
    grouped(text, RecipeLimits.INGREDIENT)
      .slice(0, RecipeLimits.MAX_INGREDIENTS)
      .map(([group, line]) => IngredientParser.parse(line, group)),
  steps: (text: string): Step[] =>
    grouped(text, RecipeLimits.STEP)
      .slice(0, RecipeLimits.MAX_STEPS)
      .map(([group, line]) => ({ text: line, group })),
  tags: (text: string): string[] => RecipeText.tags([text]),
};

const MAX_GROUP = 80;

function toText(lines: [string | null, string][]): string {
  const out: string[] = [];
  let group: string | null = null;
  for (const [g, line] of lines) {
    if (g !== group && g !== null) out.push(`${g}:`);
    group = g;
    out.push(line);
  }
  return out.join('\n');
}

function grouped(text: string, limit: number): [string | null, string][] {
  let group: string | null = null;
  const out: [string | null, string][] = [];
  for (const raw of text.split(/\r\n|\r|\n/)) {
    const line = RecipeText.clean(raw, limit);
    if (line === null) continue;
    if (line.endsWith(':') && line.length <= MAX_GROUP) {
      group = line.slice(0, -1).trim() || null;
    } else {
      out.push([group, line]);
    }
  }
  return out;
}
