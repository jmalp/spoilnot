// Helpers for the browser tests: accounts on the Auth emulator and households made through the app, like
// EmulatorSupport and TestPhone in the Android tests. Needs ./scripts/emulators.sh.
import { expect, type Browser, type BrowserContext, type Page } from '@playwright/test';

export const PASSWORD = 'password1';

/** A fresh address per test, so runs never collide in the emulator. */
export function uniqueEmail(name: string): string {
  return `${name.toLowerCase()}-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.com`;
}

/**
 * A fresh household name per test, for [householdId]. The time alone isn't enough: two copies of a test started in
 * the same millisecond (`--repeat-each` on two workers) got the same name, and one seeded the other's household.
 */
export function uniqueHouseholdName(name: string): string {
  return `${name} ${Date.now()}-${Math.floor(Math.random() * 1e6)}`;
}

/** No control shows the browser's own border (DESIGN 20.3): a piece draws the outlines it has. */
async function expectNoBrowserBorders(page: Page) {
  const bordered = await page
    .locator('button, input, textarea, select')
    .evaluateAll((controls) =>
      controls
        .filter((c) => c.getClientRects().length > 0 && /outset|inset/.test(getComputedStyle(c).borderStyle))
        .map((c) => `${c.tagName.toLowerCase()}.${c.className} ${c.getAttribute('aria-label') ?? c.textContent}`),
    );
  expect(bordered).toEqual([]);
}

/** CSS shrinks every corner when two on one side don't fit, so a pill end would square off the 8 px join beside it. */
async function expectCornersAsWritten(page: Page) {
  const shrunk = await page.locator('body *').evaluateAll((elements) =>
    elements
      .filter((e) => {
        const { width, height } = e.getBoundingClientRect();
        if (width === 0 || height === 0) return false;
        const style = getComputedStyle(e);
        const corners = [
          style.borderTopLeftRadius,
          style.borderTopRightRadius,
          style.borderBottomRightRadius,
          style.borderBottomLeftRadius,
        ];
        // Equal corners stay equal when shrunk: that is how a pill is written.
        if (corners.every((c) => c === corners[0]) || corners.some((c) => c.includes('%'))) return false;
        const [tl, tr, br, bl] = corners.map((c) => {
          const [x, y = x] = c.split(' ').map(parseFloat);
          return { x: x!, y: y! };
        });
        return (
          tl!.x + tr!.x > width + 1 ||
          bl!.x + br!.x > width + 1 ||
          tl!.y + bl!.y > height + 1 ||
          tr!.y + br!.y > height + 1
        );
      })
      .map((e) => `${e.tagName.toLowerCase()}.${e.getAttribute('class')} ${e.textContent?.slice(0, 40)}`),
  );
  expect(shrunk).toEqual([]);
}

/**
 * With no outlines, color alone sets a shape apart from what it is on (DESIGN 20.3), dark too. A row must not be that
 * very color; a chip, field or search box needs the contrast theme.test.ts asks of its pairs.
 */
async function expectShapesToStandOut(page: Page) {
  const lost = await page
    .locator('.sn-segment, .sn-choice-chip, .sn-filter-chip, .m3-text-field__box, .sn-connected__button, .sn-search')
    .evaluateAll((shapes) => {
      const luminance = (element: Element) => {
        const [r, g, b, alpha = 1] = getComputedStyle(element)
          .backgroundColor.match(/[\d.]+/g)!
          .map(Number);
        const linear = (c: number) => (c <= 10.31 ? c / 255 / 12.92 : ((c / 255 + 0.055) / 1.055) ** 2.4);
        return alpha < 1 ? null : 0.2126 * linear(r!) + 0.7152 * linear(g!) + 0.0722 * linear(b!);
      };
      // A swipeable row's front layer covers it, so the color seen is the cover's.
      const seen = (shape: Element): number | null => {
        const box = shape.getBoundingClientRect();
        const cover = [...shape.children].find((child) => {
          const { width, height } = child.getBoundingClientRect();
          return width >= box.width - 1 && height >= box.height - 1 && luminance(child) !== null;
        });
        return cover ? seen(cover) : luminance(shape);
      };
      return shapes
        .filter((shape) => {
          if (shape.getClientRects().length === 0) return false;
          const own = seen(shape);
          let parent = shape.parentElement;
          while (parent && luminance(parent) === null) parent = parent.parentElement;
          if (own === null || parent === null) return false;
          const under = luminance(parent)!;
          const ratio = (Math.max(own, under) + 0.05) / (Math.min(own, under) + 0.05);
          return shape.classList.contains('sn-segment') ? ratio === 1 : ratio < 1.05;
        })
        .map((e) => `${e.tagName.toLowerCase()}.${e.getAttribute('class')} ${e.textContent?.slice(0, 40)}`);
    });
  expect(lost).toEqual([]);
}

/** What a screenshot diff can miss once it has been re-recorded: borders, corners and vanished shapes. */
export async function expectDrawnAsSpecified(page: Page) {
  await expectNoBrowserBorders(page);
  await expectCornersAsWritten(page);
  await expectShapesToStandOut(page);
}

/**
 * Opens the app on a fresh phone. Home's Add to Home Screen card (the test browser is Safari on an iPhone) is put
 * away unless [installHelp], and only the first time, so a test can see it come and go.
 */
export async function openApp(page: Page, { dark = false, textScale = 1, installHelp = false } = {}) {
  await page.emulateMedia({ colorScheme: dark ? 'dark' : 'light' });
  await page.addInitScript(
    ([scale, dismissed]) => {
      localStorage.setItem('spoilnot.textScale', scale);
      if (localStorage.getItem('spoilnot.installHelpDismissed') === null) {
        localStorage.setItem('spoilnot.installHelpDismissed', dismissed);
      }
    },
    [String(textScale), String(!installHelp)] as const,
  );
  await page.goto('/');
}

/** Creates an account through Welcome > Create account and waits for the household gate. */
export async function signUp(page: Page, name: string, email = uniqueEmail(name)): Promise<string> {
  await page.getByRole('button', { name: 'Create account' }).click();
  await page.getByLabel('Your name').fill(name);
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill(PASSWORD);
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('heading', { name: `Welcome, ${name}` })).toBeVisible();
  return email;
}

export async function createHousehold(page: Page, name: string) {
  await page.getByLabel('Household name').fill(name);
  await page.getByRole('button', { name: 'Create', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Home', exact: true })).toBeVisible();
}

const phones: BrowserContext[] = [];

/**
 * Another phone: a browser context of its own. Playwright closes the contexts it makes for a test, but not ones a test
 * opens itself; those kept their pages, listeners and timers running in the worker's browser through every later test,
 * which slowed WebKit until unrelated tests timed out. Specs that use this close them after each test
 * (`test.afterEach(closeOtherPhones)`).
 */
export async function newPhone(browser: Browser): Promise<BrowserContext> {
  const context = await browser.newContext();
  phones.push(context);
  return context;
}

/** Opens the Add to pantry sheet from the list's menu; Unpack only opens it when an item needs a look (DESIGN 5.3). */
export async function checkBeforeUnpacking(page: Page) {
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByTestId('menu_check_unpack').click();
  await expect(page.getByTestId('sheet_add_to_pantry')).toBeVisible();
}

export async function closeOtherPhones(): Promise<void> {
  await Promise.all(phones.splice(0).map((context) => context.close().catch(() => undefined)));
}

/** A new phone (browser context) signed up with its own household, on Home. */
export async function memberWithHousehold(browser: Browser, name: string, options = {}): Promise<Page> {
  const page = await (await newPhone(browser)).newPage();
  await openApp(page, options);
  await signUp(page, name);
  await createHousehold(page, `${name}'s home`);
  await page.evaluate(() => document.fonts.ready);
  return page;
}

const FIRESTORE = 'http://127.0.0.1:8080/v1/projects/demo-spoilnot/databases/(default)/documents';
/** The emulator's admin access, which bypasses the rules (test data only). */
const ADMIN = { Authorization: 'Bearer owner', 'Content-Type': 'application/json' };

type Value = string | number | boolean | null | Date | Value[] | { [key: string]: Value };
const firestoreFields = (fields: Record<string, Value>) =>
  Object.fromEntries(Object.entries(fields).map(([k, v]) => [k, firestoreValue(v)]));
const firestoreValue = (v: Value): object =>
  v === null
    ? { nullValue: null }
    : v instanceof Date
      ? { timestampValue: v.toISOString() }
      : Array.isArray(v)
        ? { arrayValue: { values: v.map(firestoreValue) } }
        : typeof v === 'object'
          ? { mapValue: { fields: firestoreFields(v) } }
          : typeof v === 'boolean'
            ? { booleanValue: v }
            : typeof v === 'number'
              ? Number.isInteger(v)
                ? { integerValue: String(v) }
                : { doubleValue: v }
              : { stringValue: v };

async function put(path: string, fields: Record<string, Value>) {
  const body = { fields: firestoreFields(fields) };
  const response = await fetch(`${FIRESTORE}/${path}`, { method: 'PATCH', headers: ADMIN, body: JSON.stringify(body) });
  if (!response.ok) throw new Error(`seed ${path}: ${response.status} ${await response.text()}`);
}

/** Changes only [fields] of a document, keeping the others (an update mask). */
export async function patchFields(path: string, fields: Record<string, Value>) {
  const mask = Object.keys(fields)
    .map((f) => `updateMask.fieldPaths=${encodeURIComponent(f)}`)
    .join('&');
  const body = { fields: firestoreFields(fields) };
  const response = await fetch(`${FIRESTORE}/${path}?${mask}`, {
    method: 'PATCH',
    headers: ADMIN,
    body: JSON.stringify(body),
  });
  if (!response.ok) throw new Error(`patch ${path}: ${response.status} ${await response.text()}`);
}

/** Deletes [fields] of a document, keeping the others. */
export async function removeFields(path: string, fields: string[]) {
  const mask = fields.map((f) => `updateMask.fieldPaths=${encodeURIComponent(f)}`).join('&');
  const response = await fetch(`${FIRESTORE}/${path}?${mask}`, {
    method: 'PATCH',
    headers: ADMIN,
    body: JSON.stringify({ fields: {} }),
  });
  if (!response.ok) throw new Error(`remove ${path}: ${response.status} ${await response.text()}`);
}

/** Deletes a document for real, as another member's Delete list does. */
export async function deleteDocument(path: string) {
  const response = await fetch(`${FIRESTORE}/${path}`, { method: 'DELETE', headers: ADMIN });
  if (!response.ok) throw new Error(`delete ${path}: ${response.status} ${await response.text()}`);
}

type RestValue = {
  stringValue?: string;
  integerValue?: string;
  doubleValue?: number;
  booleanValue?: boolean;
  timestampValue?: string;
  mapValue?: { fields?: Record<string, RestValue> };
  arrayValue?: { values?: RestValue[] };
};
const plain = (v: RestValue): unknown =>
  v.mapValue
    ? Object.fromEntries(Object.entries(v.mapValue.fields ?? {}).map(([k, x]) => [k, plain(x)]))
    : v.arrayValue
      ? (v.arrayValue.values ?? []).map(plain)
      : v.integerValue !== undefined
        ? Number(v.integerValue)
        : (v.stringValue ?? v.doubleValue ?? v.booleanValue ?? v.timestampValue ?? null);

/** A document's fields as plain values, as the server has them; null when it does not exist. */
export async function readFields(path: string): Promise<Record<string, unknown> | null> {
  const response = await fetch(`${FIRESTORE}/${path}`, { headers: ADMIN });
  if (response.status === 404) return null;
  const json = (await response.json()) as { fields?: Record<string, RestValue> };
  return Object.fromEntries(Object.entries(json.fields ?? {}).map(([k, v]) => [k, plain(v)]));
}

/**
 * The id of the household named [name] (test names are unique per run). The app shows Home from its own copy
 * before the server has the household, so this waits a little for it. Two households with the name fail the test:
 * it would seed whichever came first, maybe another test's.
 */
export async function householdId(name: string): Promise<string> {
  for (let attempt = 0; attempt < 20; attempt++) {
    const id = await findHousehold(name);
    if (id) return id;
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
  throw new Error(`No household ${name}`);
}

async function findHousehold(name: string): Promise<string | null> {
  const response = await fetch(`${FIRESTORE}:runQuery`, {
    method: 'POST',
    headers: ADMIN,
    body: JSON.stringify({
      structuredQuery: {
        from: [{ collectionId: 'households' }],
        where: { fieldFilter: { field: { fieldPath: 'name' }, op: 'EQUAL', value: { stringValue: name } } },
      },
    }),
  });
  const rows = (await response.json()) as { document?: { name: string } }[];
  const docs = rows.flatMap((r) => (r.document ? [r.document] : []));
  if (docs.length > 1) throw new Error(`${docs.length} households named ${name}: use uniqueHouseholdName`);
  return docs[0]?.name.split('/').pop() ?? null;
}

/** A date [days] from today in the browser's calendar. */
export function inDays(days: number): string {
  const d = new Date();
  d.setDate(d.getDate() + days);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export type SeedItem = {
  id: string;
  name: string;
  quantity?: number;
  unit?: string;
  expiry?: string | null;
  location?: string;
  category?: string;
  min?: number | null;
};

/** Writes products and purchases as the app would, for a household's pantry. */
export async function seedPantry(hid: string, uid: string, items: SeedItem[]) {
  const now = new Date();
  const stamp = { createdAt: now, createdBy: uid, updatedAt: now, updatedBy: uid };
  for (const item of items) {
    const productId = `p-${item.id}`;
    await put(`households/${hid}/products/${productId}`, {
      name: item.name,
      nameKey: item.name.toLowerCase(),
      category: item.category ?? 'dairy',
      defaultLocation: item.location ?? 'fridge',
      unit: item.unit ?? 'pcs',
      minQuantity: item.min ?? null,
      autoAddToGrocery: item.min != null,
      buyQuantity: null,
      restockArmed: true,
      typicalShelfLifeDays: null,
      recentShelfLifeDays: [],
      lastAddedQuantity: null,
      openedShelfLifeDays: null,
      aliases: [],
      ...stamp,
    });
    if ((item.quantity ?? 1) > 0) {
      await put(`households/${hid}/stock/${item.id}`, {
        productId,
        productName: item.name,
        unit: item.unit ?? 'pcs',
        category: item.category ?? 'dairy',
        quantity: item.quantity ?? 1,
        expiryDate: item.expiry === undefined ? inDays(5) : item.expiry,
        dateType: 'use_by',
        location: item.location ?? 'fridge',
        note: null,
        openedOn: null,
        ...stamp,
      });
    }
  }
}

/** A month's Insights counts ('YYYY-MM'), as the app's increments leave them. */
export async function seedStats(
  hid: string,
  uid: string,
  month: string,
  {
    used = 0,
    thrown = {},
    byDay = {},
  }: { used?: number; thrown?: Record<string, number>; byDay?: Record<number, number> },
) {
  await put(`households/${hid}/stats/${month}`, {
    used,
    ...thrown,
    thrownByDay: Object.fromEntries(Object.entries(byDay).map(([day, n]) => [day, n])),
    updatedAt: new Date(),
    updatedBy: uid,
  });
}

/** The id of a household's default grocery list. */
export async function defaultListId(hid: string): Promise<string> {
  const response = await fetch(`${FIRESTORE}/households/${hid}:runQuery`, {
    method: 'POST',
    headers: ADMIN,
    body: JSON.stringify({
      structuredQuery: {
        from: [{ collectionId: 'groceryLists' }],
        where: { fieldFilter: { field: { fieldPath: 'isDefault' }, op: 'EQUAL', value: { booleanValue: true } } },
      },
    }),
  });
  const rows = (await response.json()) as { document?: { name: string } }[];
  const doc = rows.find((r) => r.document)?.document;
  if (!doc) throw new Error(`No default list in ${hid}`);
  return doc.name.split('/').pop()!;
}

/** The id of a household's grocery list named [name]. */
export async function listIdNamed(hid: string, name: string): Promise<string> {
  // The app shows its own write at once, before the emulator has it: wait for the list to arrive (up to 10 s).
  for (const deadline = Date.now() + 10_000; ;) {
    const response = await fetch(`${FIRESTORE}/households/${hid}:runQuery`, {
      method: 'POST',
      headers: ADMIN,
      body: JSON.stringify({
        structuredQuery: {
          from: [{ collectionId: 'groceryLists' }],
          where: { fieldFilter: { field: { fieldPath: 'name' }, op: 'EQUAL', value: { stringValue: name } } },
        },
      }),
    });
    const rows = (await response.json()) as { document?: { name: string } }[];
    const doc = rows.find((r) => r.document)?.document;
    if (doc) return doc.name.split('/').pop()!;
    if (Date.now() > deadline) throw new Error(`No list ${name} in ${hid}`);
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
}

/** The ids of the documents in a collection on the server, tombstones included. */
export async function documentIds(path: string): Promise<string[]> {
  const response = await fetch(`${FIRESTORE}/${path}`, { headers: ADMIN });
  const json = (await response.json()) as { documents?: { name: string }[] };
  return (json.documents ?? []).map((d) => d.name.split('/').pop()!);
}

export type SeedGroceryItem = {
  id: string;
  name: string;
  quantity?: number | null;
  category?: string | null;
  source?: string;
  productId?: string | null;
  checked?: boolean;
  createdBy?: string;
  note?: string | null;
};

/**
 * Writes grocery items as the app would, added an hour ago. updatedAt is now, like a server timestamp: the
 * changes-only listeners read what changed since their last full read (DESIGN 9.8).
 */
export async function seedGroceries(hid: string, uid: string, listId: string, items: SeedGroceryItem[]) {
  const now = new Date();
  const anHourAgo = new Date(now.getTime() - 60 * 60 * 1000);
  for (const item of items) {
    await put(`households/${hid}/groceryLists/${listId}/items/${item.id}`, {
      name: item.name,
      nameKey: item.name.toLowerCase(),
      quantity: item.quantity ?? null,
      unit: null,
      note: item.note ?? null,
      category: item.category ?? null,
      checked: item.checked ?? false,
      checkedBy: item.checked ? uid : null,
      checkedAt: null,
      source: item.source ?? 'manual',
      productId: item.productId ?? null,
      recipeId: null,
      aliasOf: null,
      createdAt: anHourAgo,
      createdBy: item.createdBy ?? uid,
      updatedAt: now,
      updatedBy: uid,
    });
  }
}

/** A member who joined some time ago, for names such as "added by Jordan". */
export async function seedMember(hid: string, uid: string, displayName: string) {
  await put(`households/${hid}/members/${uid}`, { role: 'member', displayName, joinedAt: new Date() });
}

export type SeedRecipe = {
  id: string;
  title: string;
  ingredients?: string[];
  steps?: string[];
  servings?: number | null;
  totalMinutes?: number | null;
  tags?: string[];
  favorite?: boolean;
  sourceUrl?: string | null;
  /** The recipe's "By" name, as an import keeps it. */
  sourceName?: string | null;
  /** Seconds before now, for the box's Recent order. */
  createdSecondsAgo?: number;
};

/** Writes a recipe as the Android app saves one (the web does not add recipes). */
export async function seedRecipe(hid: string, uid: string, r: SeedRecipe) {
  const now = new Date();
  await put(`households/${hid}/recipes/${r.id}`, {
    title: r.title,
    sourceUrl: r.sourceUrl ?? null,
    sourceName: r.sourceName ?? null,
    imageUrl: null,
    description: null,
    servings: r.servings ?? null,
    servingsText: null,
    prepMinutes: null,
    cookMinutes: null,
    totalMinutes: r.totalMinutes ?? null,
    // The app saves the parsed fields too; raw alone is how lines it could not parse are kept.
    ingredients: (r.ingredients ?? []).map((raw) => ({ raw, qty: null, unit: null, name: null, group: null })),
    steps: (r.steps ?? []).map((text) => ({ text, group: null })),
    notes: null,
    tags: r.tags ?? [],
    importMethod: r.sourceUrl ? 'web' : 'manual',
    favorite: r.favorite ?? false,
    rating: null,
    createdAt: new Date(now.getTime() - (r.createdSecondsAgo ?? 0) * 1000),
    createdBy: uid,
    updatedAt: now,
    updatedBy: uid,
  });
}

export type SeedMeal = {
  id: string;
  date: string;
  slot: 'breakfast' | 'lunch' | 'dinner';
  title: string;
  recipeId?: string | null;
  servings?: number | null;
  cooks?: string[];
  cooked?: boolean;
};

/** Writes a planned meal as the app would. */
export async function seedMeal(hid: string, uid: string, m: SeedMeal) {
  const now = new Date();
  await put(`households/${hid}/meals/${m.id}`, {
    date: m.date,
    slot: m.slot,
    position: 0,
    recipeId: m.recipeId ?? null,
    title: m.title,
    servings: m.servings ?? null,
    cooks: m.cooks ?? [],
    note: null,
    cookedAt: m.cooked ? now : null,
    cookedBy: m.cooked ? (m.cooks?.[0] ?? uid) : null,
    createdAt: now,
    createdBy: uid,
    updatedAt: now,
    updatedBy: uid,
  });
}

/** One line of Recent activity, written now. */
export async function seedActivity(
  hid: string,
  uid: string,
  actorName: string,
  { type, name }: { type: string; name: string },
) {
  await put(`households/${hid}/activity/a-${Date.now()}`, {
    type,
    actorUid: uid,
    actorName,
    params: { name },
    createdAt: new Date(),
  });
}

/** An account's id, from the Auth emulator (accounts:lookup with admin access). */
export async function uidOf(email: string): Promise<string> {
  const response = await fetch(
    'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/projects/demo-spoilnot/accounts:lookup',
    { method: 'POST', headers: ADMIN, body: JSON.stringify({ email: [email] }) },
  );
  const json = (await response.json()) as { users?: { localId: string }[] };
  const uid = json.users?.[0]?.localId;
  if (!uid) throw new Error(`No account ${email}`);
  return uid;
}

/**
 * Starts noting every row that shows another phone's highlight (`data-remote`, DESIGN 6.4) from now on, including
 * rows that arrive already highlighted, so a test can say none was highlighted however briefly. [highlightedRows]
 * reads the list and empties it.
 */
export async function recordHighlights(page: Page) {
  await page.evaluate(() => {
    const seen: string[] = [];
    const note = (el: Element) => {
      if (el.getAttribute('data-remote') === 'true') seen.push(el.getAttribute('data-testid') ?? el.tagName);
    };
    new MutationObserver((mutations) => {
      for (const m of mutations) {
        if (m.type === 'attributes') note(m.target as Element);
        m.addedNodes.forEach((n) => {
          if (!(n instanceof Element)) return;
          note(n);
          n.querySelectorAll('[data-remote]').forEach(note);
        });
      }
    }).observe(document.body, { subtree: true, childList: true, attributes: true, attributeFilter: ['data-remote'] });
    (window as unknown as { highlighted: string[] }).highlighted = seen;
  });
}

/** The rows highlighted since [recordHighlights] or the last call, waiting [settleMs] first for late highlights. */
export async function highlightedRows(page: Page, settleMs = 1000): Promise<string[]> {
  await page.waitForTimeout(settleMs);
  return page.evaluate(() => {
    const seen = (window as unknown as { highlighted: string[] }).highlighted;
    return seen.splice(0, seen.length);
  });
}

/**
 * The open screen has heard from the server: no Offline banner, and none waiting to show. The banner shows only
 * after 2 s on the phone's data (DESIGN 9.5), so its absence alone no longer says the server answered.
 */
export async function expectFromServer(page: Page, timeout = 15_000) {
  await expect(page.getByTestId('offline_waiting')).toHaveCount(0, { timeout });
  await expect(page.getByTestId('offline_banner')).toHaveCount(0, { timeout });
}
