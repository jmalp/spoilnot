// Pure client-side parser for pasted recipe text or schema.org Recipe JSON-LD (zero backend).
import { RecipeLines } from './box';
import { content as makeContent, RecipeLimits, type Ingredient, type RecipeContent, type Step } from './models';
import { IngredientParser } from './parser';
import { RecipeText, SourceUrl } from './text';

type JsonRecord = Record<string, unknown>;

const MAX_PASTE_CHARS = 512 * 1024;
const JSONLD_SCRIPT = /<script\b[^>]*type\s*=\s*["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi;

/** Parses pasted JSON-LD (raw JSON or HTML script blocks) or plain-text recipes into a [RecipeContent] draft. */
export function parsePastedRecipe(raw: string): RecipeContent | null {
  const input = raw.slice(0, MAX_PASTE_CHARS).trim();
  if (!input) return null;
  const fromLd = parseJsonLd(input);
  if (fromLd) return fromLd;
  return parsePlainText(input);
}

function parseJsonLd(input: string): RecipeContent | null {
  const blocks: string[] = [];
  for (const match of input.matchAll(JSONLD_SCRIPT)) {
    if (match[1]?.trim()) blocks.push(match[1]);
  }
  if (blocks.length === 0 && (input.startsWith('{') || input.startsWith('['))) {
    blocks.push(input);
  }
  if (blocks.length === 0) return null;

  const recipes: JsonRecord[] = [];
  for (const block of blocks) {
    const parsed = parseLooseJson(block);
    if (parsed !== null) collectRecipes(parsed, recipes);
  }
  if (recipes.length === 0) return null;
  // Prefer the Recipe node with the most ingredients (matching Android's JsonLd.best).
  recipes.sort((a, b) => countList(b.recipeIngredient) - countList(a.recipeIngredient));
  return mapJsonLdRecipe(recipes[0]!);
}

function parseLooseJson(text: string): unknown {
  const clean = text.replace(/^\uFEFF/, '').trim();
  try {
    return JSON.parse(clean);
  } catch {
    // Tolerate trailing commas common in hand-copied JSON-LD snippets.
    try {
      return JSON.parse(clean.replace(/,\s*([}\]])/g, '$1'));
    } catch {
      return null;
    }
  }
}

function isRecipeType(typeField: unknown): boolean {
  if (typeof typeField === 'string') return /^(https?:\/\/schema\.org\/)?recipe$/i.test(typeField.trim());
  if (Array.isArray(typeField)) return typeField.some(isRecipeType);
  return false;
}

function collectRecipes(node: unknown, out: JsonRecord[]) {
  if (!node || typeof node !== 'object') return;
  if (Array.isArray(node)) {
    for (const item of node) collectRecipes(item, out);
    return;
  }
  const obj = node as JsonRecord;
  if (isRecipeType(obj['@type'])) out.push(obj);
  if (Array.isArray(obj['@graph'])) collectRecipes(obj['@graph'], out);
}

function countList(value: unknown): number {
  if (Array.isArray(value)) return value.length;
  if (typeof value === 'string') return value.split(/\r\n|\r|\n/).filter((l) => l.trim() !== '').length;
  return 0;
}

function firstString(value: unknown): string | null {
  if (typeof value === 'string') return value.trim() || null;
  if (Array.isArray(value)) {
    for (const item of value) {
      const s = firstString(item);
      if (s) return s;
    }
  }
  if (value && typeof value === 'object') {
    const rec = value as JsonRecord;
    return firstString(rec.name) ?? firstString(rec.text) ?? firstString(rec.url);
  }
  return null;
}

function imageFrom(value: unknown): string | null {
  if (typeof value === 'string') return SourceUrl.isWebUrl(value.trim()) ? value.trim() : null;
  if (Array.isArray(value)) {
    for (const item of value) {
      const url = imageFrom(item);
      if (url) return url;
    }
    return null;
  }
  if (value && typeof value === 'object') {
    const rec = value as JsonRecord;
    return imageFrom(rec.url) ?? imageFrom(rec.contentUrl);
  }
  return null;
}

/** Parses ISO-8601 durations (PT1H20M, P0DT45M) or readable durations ("1 hr 20 min", "45 mins", "1.5 hours"). */
export function parseDurationMinutes(value: unknown): number | null {
  if (typeof value === 'number' && Number.isFinite(value) && value > 0) return Math.round(value);
  if (typeof value !== 'string') return null;
  const text = value.trim();
  if (!text) return null;
  const iso = /^P(?:(\d+)D)?(?:T(?:(\d+(?:\.\d+)?)H)?(?:(\d+(?:\.\d+)?)M)?(?:(\d+)S)?)?$/i.exec(text);
  if (iso && (iso[1] || iso[2] || iso[3] || iso[4])) {
    const days = Number(iso[1] ?? 0);
    const hours = Number(iso[2] ?? 0);
    const mins = Number(iso[3] ?? 0);
    const secs = Number(iso[4] ?? 0);
    const total = Math.round(days * 1440 + hours * 60 + mins + secs / 60);
    return total > 0 && total <= 10_000 ? total : null;
  }
  let total = 0;
  let matched = false;
  const hourMatch = /(\d+(?:\.\d+)?)\s*(?:hours?|hrs?|h)\b/i.exec(text);
  if (hourMatch) {
    total += Number(hourMatch[1]) * 60;
    matched = true;
  }
  const minMatch = /(\d+(?:\.\d+)?)\s*(?:minutes?|mins?|m)\b/i.exec(text);
  if (minMatch) {
    total += Number(minMatch[1]);
    matched = true;
  }
  if (!matched && /^\d+$/.test(text)) {
    total = Number(text);
    matched = true;
  }
  const rounded = Math.round(total);
  return matched && rounded > 0 && rounded <= 10_000 ? rounded : null;
}

function parseYield(value: unknown): { servings: number | null; servingsText: string | null } {
  const raw = typeof value === 'number' ? String(value) : firstString(value);
  if (!raw) return { servings: null, servingsText: null };
  const clean = RecipeText.clean(raw, RecipeLimits.SERVINGS_TEXT);
  const match = /\d+/.exec(raw);
  const n = match ? Number(match[0]) : null;
  const servings = n !== null && n >= 1 && n <= RecipeLimits.MAX_SERVINGS ? n : null;
  return { servings, servingsText: clean };
}

function parseJsonLdIngredients(value: unknown): Ingredient[] {
  const lines: string[] = [];
  if (typeof value === 'string') {
    lines.push(...value.split(/\r\n|\r|\n/));
  } else if (Array.isArray(value)) {
    for (const item of value) {
      if (typeof item === 'string') lines.push(...item.split(/\r\n|\r|\n/));
    }
  }
  return lines
    .map((line) => RecipeText.clean(line, RecipeLimits.INGREDIENT))
    .filter((line): line is string => line !== null)
    .slice(0, RecipeLimits.MAX_INGREDIENTS)
    .map((line) => IngredientParser.parse(line));
}

function parseJsonLdSteps(value: unknown, group: string | null = null): Step[] {
  const out: Step[] = [];
  const pushText = (text: string, g: string | null) => {
    for (const part of text.split(/\r\n|\r|\n/)) {
      const cleaned = RecipeText.clean(stripStepPrefix(part), RecipeLimits.STEP);
      if (cleaned) out.push({ text: cleaned, group: g });
    }
  };
  if (typeof value === 'string') {
    pushText(value, group);
  } else if (Array.isArray(value)) {
    for (const item of value) {
      if (typeof item === 'string') {
        pushText(item, group);
      } else if (item && typeof item === 'object') {
        const rec = item as JsonRecord;
        const type = typeof rec['@type'] === 'string' ? rec['@type'].toLowerCase() : '';
        if (type.includes('howtosection') || Array.isArray(rec.itemListElement)) {
          const section = RecipeText.clean(firstString(rec.name), 80);
          out.push(...parseJsonLdSteps(rec.itemListElement, section ?? group));
        } else {
          const text = firstString(rec.text) ?? firstString(rec.name);
          if (text) pushText(text, group);
        }
      }
    }
  }
  return out.slice(0, RecipeLimits.MAX_STEPS);
}

function stringList(value: unknown): string[] {
  if (typeof value === 'string') return [value];
  if (Array.isArray(value)) return value.filter((v): v is string => typeof v === 'string');
  return [];
}

function mapJsonLdRecipe(r: JsonRecord): RecipeContent {
  const title = RecipeText.clean(firstString(r.name), RecipeLimits.TITLE) ?? '';
  const sourceUrl = SourceUrl.canonical(firstString(r.url) ?? firstString(r['@id']));
  const prepMinutes = parseDurationMinutes(r.prepTime);
  const cookMinutes = parseDurationMinutes(r.cookTime);
  const totalMinutes =
    parseDurationMinutes(r.totalTime) ??
    (prepMinutes !== null || cookMinutes !== null ? (prepMinutes ?? 0) + (cookMinutes ?? 0) : null);
  const { servings, servingsText } = parseYield(r.recipeYield);
  const tags = RecipeText.tags([
    ...stringList(r.recipeCategory),
    ...stringList(r.recipeCuisine),
    ...stringList(r.keywords),
  ]);
  return makeContent(title, {
    sourceUrl,
    sourceName: RecipeText.clean(firstString(r.author), RecipeLimits.SOURCE_NAME),
    imageUrl: imageFrom(r.image),
    description: RecipeText.clean(firstString(r.description), RecipeLimits.DESCRIPTION),
    servings,
    servingsText,
    prepMinutes,
    cookMinutes,
    totalMinutes,
    ingredients: parseJsonLdIngredients(r.recipeIngredient),
    steps: parseJsonLdSteps(r.recipeInstructions),
    tags,
    importMethod: sourceUrl ? 'web' : 'manual',
  });
}

const HEADING_INGREDIENTS = /^(?:#+\s*)?ingredients\s*:?$/i;
const HEADING_STEPS = /^(?:#+\s*)?(?:instructions|directions|steps|method|preparation)\s*:?$/i;
const HEADING_NOTES = /^(?:#+\s*)?(?:notes?|tips?)\s*:?$/i;

const META_SERVINGS = /^(?:servings?|serves|yield)\s*:?\s*(.+)$/i;
const META_PREP = /^prep(?:\s+time)?\s*:\s*(.+)$/i;
const META_COOK = /^cook(?:\s+time)?\s*:\s*(.+)$/i;
const META_TOTAL = /^total(?:\s+time)?\s*:\s*(.+)$/i;
const META_SOURCE = /^(?:source|url|link)\s*:\s*(https?:\/\/\S+)$/i;
const META_TAGS = /^tags?\s*:\s*(.+)$/i;

const BULLET_PREFIX = /^\s*(?:[-*•▪◦‣–—]|\[[ xX]?\])\s+/;
const STEP_PREFIX = /^\s*(?:step\s+\d+[:.)\s-]+|\d+[.)]\s+)/i;

const stripBullet = (line: string) => line.replace(BULLET_PREFIX, '').trim();
const stripStepPrefix = (line: string) => line.replace(STEP_PREFIX, '').replace(BULLET_PREFIX, '').trim();

/** Parses pasted plain-text recipes (copied from websites, notes, or messages) into a [RecipeContent] draft. */
function parsePlainText(input: string): RecipeContent {
  const rawLines = input.split(/\r\n|\r|\n/).map((l) => l.trim());
  type Section = 'header' | 'ingredients' | 'steps' | 'notes';
  let section: Section = 'header';
  let title = '';
  let servings: number | null = null;
  let servingsText: string | null = null;
  let prepMinutes: number | null = null;
  let cookMinutes: number | null = null;
  let totalMinutes: number | null = null;
  let sourceUrl: string | null = null;
  let tags: string[] = [];
  const ingredientLines: string[] = [];
  const stepLines: string[] = [];
  const noteLines: string[] = [];
  const headerExtras: string[] = [];

  for (const line of rawLines) {
    if (!line) continue;
    if (HEADING_INGREDIENTS.test(line)) {
      section = 'ingredients';
      continue;
    }
    if (HEADING_STEPS.test(line)) {
      section = 'steps';
      continue;
    }
    if (HEADING_NOTES.test(line)) {
      section = 'notes';
      continue;
    }
    if (section === 'header') {
      const mSource = META_SOURCE.exec(line);
      if (mSource) {
        sourceUrl = SourceUrl.canonical(mSource[1]) ?? sourceUrl;
        continue;
      }
      if (SourceUrl.isWebUrl(line) && !sourceUrl) {
        sourceUrl = SourceUrl.canonical(line);
        continue;
      }
      const mServings = META_SERVINGS.exec(line);
      if (mServings && servings === null) {
        const y = parseYield(mServings[1]);
        servings = y.servings;
        servingsText = y.servingsText;
        continue;
      }
      const mPrep = META_PREP.exec(line);
      if (mPrep) {
        prepMinutes = parseDurationMinutes(mPrep[1]) ?? prepMinutes;
        continue;
      }
      const mCook = META_COOK.exec(line);
      if (mCook) {
        cookMinutes = parseDurationMinutes(mCook[1]) ?? cookMinutes;
        continue;
      }
      const mTotal = META_TOTAL.exec(line);
      if (mTotal) {
        totalMinutes = parseDurationMinutes(mTotal[1]) ?? totalMinutes;
        continue;
      }
      const mTags = META_TAGS.exec(line);
      if (mTags) {
        tags = RecipeLines.tags(mTags[1]!);
        continue;
      }
      if (!title) {
        title = RecipeText.clean(line.replace(/^#+\s*/, ''), RecipeLimits.TITLE) ?? '';
      } else {
        headerExtras.push(line);
      }
      continue;
    }
    if (section === 'ingredients') {
      ingredientLines.push(stripBullet(line));
    } else if (section === 'steps') {
      stepLines.push(stripStepPrefix(line));
    } else {
      noteLines.push(line);
    }
  }

  // If no explicit section headings were present, classify remaining lines best-effort:
  // numbered steps -> steps, quantity/bullet lines -> ingredients, longer prose -> steps.
  if (ingredientLines.length === 0 && stepLines.length === 0 && headerExtras.length > 0) {
    for (const line of headerExtras) {
      if (STEP_PREFIX.test(line)) {
        stepLines.push(stripStepPrefix(line));
      } else if (BULLET_PREFIX.test(line) || IngredientParser.parse(stripBullet(line)).qty !== null) {
        ingredientLines.push(stripBullet(line));
      } else if (line.length > 60 || /[.!?]$/.test(line)) {
        stepLines.push(line);
      } else {
        ingredientLines.push(line);
      }
    }
  }

  const total =
    totalMinutes ?? (prepMinutes !== null || cookMinutes !== null ? (prepMinutes ?? 0) + (cookMinutes ?? 0) : null);

  return makeContent(title, {
    sourceUrl,
    servings,
    servingsText,
    prepMinutes,
    cookMinutes,
    totalMinutes: total,
    ingredients: RecipeLines.ingredients(ingredientLines.join('\n')),
    steps: RecipeLines.steps(stepLines.join('\n')),
    notes: noteLines.length > 0 ? RecipeText.clean(noteLines.join('\n'), RecipeLimits.NOTES) : null,
    tags,
    importMethod: 'manual',
  });
}
