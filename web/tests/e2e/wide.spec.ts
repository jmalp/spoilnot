// The layout for wide windows (DESIGN 18.9), on Safari on a Mac at 1440 by 900 (the desktop project): the rail in
// place of the bottom bar from 840 px, sheets as centered dialogs, Recipes and Pantry with a pane beside the list,
// Plan's whole week, Home's and Groceries' two columns. Below 840 px the phone layout is drawn unchanged; the iPhone
// screenshots of screens.spec.ts are its check.
import { expect, test, type Locator, type Page } from '@playwright/test';
import {
  createHousehold,
  defaultListId,
  expectFromServer,
  householdId,
  inDays,
  openApp,
  seedGroceries,
  seedMeal,
  seedMember,
  seedPantry,
  seedRecipe,
  signUp,
  uidOf,
  uniqueEmail,
} from './support';

test.setTimeout(150_000);

type Box = { x: number; y: number; width: number; height: number };
const box = async (locator: Locator): Promise<Box> => (await locator.boundingBox())!;

/** Screenshots are compared on the Mac only, as in screens.spec.ts: Linux WebKit draws fonts differently. */
async function shot(page: Page, name: string, mask: Locator[] = []) {
  if (process.env.CI) return;
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(400); // a dialog's fade-in, a tab's ripple
  await expect(page).toHaveScreenshot(`${name}.png`, { mask });
}

/** Signs up on a new household, with Safari's reminder explanation answered: a Mac's Safari can ask (Home's line
 *  says reminders are off instead). */
async function signedIn(page: Page, { dark = false } = {}) {
  await page.addInitScript(() => localStorage.setItem('spoilnot.notificationExplainerShown', 'true'));
  await openApp(page, { dark });
  const email = uniqueEmail('Sam');
  await signUp(page, 'Sam', email);
  const household = `The Smiths wide ${Date.now()}`;
  await createHousehold(page, household);
  return { hid: await householdId(household), uid: await uidOf(email) };
}

async function seedKitchen(hid: string, uid: string) {
  await seedPantry(hid, uid, [
    { id: 'cheese', name: 'Cheese', expiry: inDays(-3) },
    { id: 'milk', name: 'Milk', expiry: inDays(1) },
    { id: 'yogurt', name: 'Greek yogurt', quantity: 6, expiry: inDays(2) },
    { id: 'eggs', name: 'Eggs', quantity: 12, expiry: inDays(6), location: 'fridge' },
    { id: 'rice', name: 'Rice', quantity: 500, unit: 'g', expiry: null, location: 'pantry', min: 200 },
  ]);
  await seedMember(hid, 'u-jordan', 'Jordan');
  await seedRecipe(hid, uid, {
    id: 'curry',
    title: 'Weeknight chicken curry with rice',
    totalMinutes: 75,
    favorite: true,
  });
  await seedRecipe(hid, uid, {
    id: 'pancakes',
    title: 'Pancakes',
    servings: 4,
    totalMinutes: 20,
    tags: ['Breakfast'],
    ingredients: ['3 large eggs', 'Salt to taste', '1 extra large onion, diced'],
    steps: ['Whisk the eggs.', 'Fry in a hot pan.'],
    createdSecondsAgo: 60,
  });
  await seedGroceries(hid, uid, await defaultListId(hid), [
    { id: 'g-eggs', name: 'Eggs', quantity: 2, category: 'dairy', createdBy: 'u-jordan' },
    { id: 'flour', name: 'Flour', quantity: 2, category: 'pantry_staples', source: 'recipe' },
    { id: 'tortillas', name: 'Tortillas', quantity: 2, category: 'bakery', source: 'meal_plan' },
    { id: 'bread', name: 'Bread', quantity: 2, category: 'bakery', checked: true },
  ]);
}

const tab = (page: Page, name: string) => page.getByRole('navigation').getByRole('button', { name, exact: true });

test('the bottom bar becomes a rail at 840 px, and sheets become dialogs', async ({ page }) => {
  await signedIn(page);
  const nav = page.getByRole('navigation');
  // One pixel under the breakpoint: the phone's bar across the bottom, the Add item sheet from the bottom edge.
  await page.setViewportSize({ width: 839, height: 900 });
  await expect.poll(async () => (await nav.boundingBox())?.width).toBe(839);
  let bar = await box(nav);
  expect(bar.y + bar.height).toBe(900);
  expect(bar.height).toBeLessThan(100);
  await tab(page, 'Pantry').click();
  await page.getByTestId('button_add_first_item').click();
  await expect(page.getByTestId('sheet_add_item')).toBeVisible();
  await page.waitForTimeout(500); // its slide-in
  let sheet = await box(page.getByTestId('sheet_add_item'));
  expect(Math.round(sheet.y + sheet.height)).toBe(900);
  // Its handle is the drag handle, named for the sheet as on the iPhone.
  await expect(page.getByTestId('sheet_add_item').locator('.m3-sheet__handle')).toHaveAccessibleName('Add item');
  await page.keyboard.press('Escape');

  // At the breakpoint: a rail down the left edge, before the screen in the page (so Tab reaches it first), and the
  // sheet a dialog clear of every edge, its handle a Close button.
  await page.setViewportSize({ width: 840, height: 900 });
  await expect.poll(async () => (await nav.boundingBox())?.height).toBe(900);
  bar = await box(nav);
  expect([bar.x, bar.y, bar.width]).toEqual([0, 0, 96]);
  expect(await page.evaluate(() => document.querySelector('.sn-shell')!.firstElementChild!.tagName)).toBe('NAV');
  const screen = await box(page.getByTestId('screen_pantry'));
  expect(screen.x).toBe(96);
  await page.getByTestId('button_add_first_item').click();
  const dialog = page.getByTestId('sheet_add_item');
  await expect(dialog).toBeVisible();
  await page.waitForTimeout(300); // its fade-in
  sheet = await box(dialog);
  expect(sheet.y).toBeGreaterThan(24);
  expect(sheet.y + sheet.height).toBeLessThan(900 - 24);
  expect(Math.abs(sheet.x + sheet.width / 2 - 420)).toBeLessThan(2);
  await dialog.getByRole('button', { name: 'Close' }).click();
  await expect(dialog).toHaveCount(0);

  // And back: the bar returns when the window narrows again.
  await page.setViewportSize({ width: 600, height: 900 });
  await expect.poll(async () => (await nav.boundingBox())?.width).toBe(600);
});

test('the rail: five tabs in order, the current one marked, reachable with Tab', async ({ page }) => {
  await signedIn(page);
  const nav = page.getByRole('navigation');
  await expect(nav).toMatchAriaSnapshot(`
    - navigation:
      - button "Home"
      - button "Pantry"
      - button "Plan"
      - button "Recipes"
      - button "Groceries"
  `);
  await expect(tab(page, 'Home')).toHaveAttribute('aria-current', 'page');
  // Tab from the top of the page lands on the rail first, with the focus ring showing. Safari's Tab reaches only text
  // fields unless "Press Tab to highlight each item" is on; Option-Tab reaches every control (as in a11y.spec.ts).
  await page.evaluate(() => (document.activeElement as HTMLElement | null)?.blur());
  await page.keyboard.press('Alt+Tab');
  await expect(tab(page, 'Home')).toBeFocused();
  expect(await tab(page, 'Home').evaluate((el) => el.matches(':focus-visible'))).toBe(true);
  await page.keyboard.press('Alt+Tab');
  await expect(tab(page, 'Pantry')).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByTestId('screen_pantry')).toBeVisible();
  await expect(tab(page, 'Pantry')).toHaveAttribute('aria-current', 'page');
  await expect(tab(page, 'Home')).not.toHaveAttribute('aria-current', 'page');
  // Every tab is at least 48 px tall, and its label is not cut.
  for (const name of ['Home', 'Pantry', 'Plan', 'Recipes', 'Groceries']) {
    expect((await box(tab(page, name))).height).toBeGreaterThanOrEqual(48);
    const label = tab(page, name).locator('.m3-navigation-bar__label');
    expect(await label.evaluate((el) => el.scrollWidth <= el.clientWidth)).toBe(true);
  }
});

test('Recipes: the open recipe beside the list; another replaces it, Back closes it', async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await tab(page, 'Recipes').click();
  await expect(page.getByTestId('recipe_card')).toHaveCount(2);
  await expect(page.getByTestId('recipes_pane_hint')).toContainText('Choose a recipe to see it here.');
  const pancakes = page.getByRole('button', { name: 'Pancakes, Total 20 min', exact: true });
  await pancakes.click();
  await expect(page.getByTestId('recipe_title')).toHaveText('Pancakes');
  // The list stays on screen, the card marked as the open one.
  await expect(page.getByTestId('screen_recipes')).toBeVisible();
  await expect(pancakes).toHaveAttribute('aria-current', 'true');
  const list = await box(page.getByTestId('screen_recipes'));
  const detail = await box(page.getByTestId('screen_recipe_detail'));
  expect(detail.x).toBeGreaterThanOrEqual(list.x + list.width);
  await page.getByRole('button', { name: /^Weeknight chicken curry with rice/ }).click();
  await expect(page.getByTestId('recipe_title')).toHaveText('Weeknight chicken curry with rice');
  await expect(pancakes).not.toHaveAttribute('aria-current', 'true');
  // Back closes the pane instead of going back to Pancakes.
  await page.getByRole('button', { name: 'Back' }).click();
  await expect(page.getByTestId('screen_recipe_detail')).toHaveCount(0);
  await expect(page.getByTestId('recipes_pane_hint')).toBeVisible();
  // Edit takes the whole window, as on a phone; its Back returns to the two panes.
  await pancakes.click();
  await page.getByTestId('recipe_edit').click();
  await expect(page.getByTestId('screen_recipe_edit')).toBeVisible();
  await expect(page.getByTestId('screen_recipes')).toHaveCount(0);
  await page.getByRole('button', { name: 'Back' }).click();
  await expect(page.getByTestId('recipe_title')).toHaveText('Pancakes');
  await expect(page.getByTestId('screen_recipes')).toBeVisible();
});

test('Pantry: Edit item opens beside the list, which stays usable', async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await tab(page, 'Pantry').click();
  await expect(page.getByTestId('pantry_item_rice')).toBeVisible();
  await expect(page.getByTestId('pantry_pane_hint')).toContainText('Choose an item to edit it here.');
  await page.getByTestId('pantry_item_rice').click();
  const pane = page.getByRole('region', { name: 'Edit item' });
  await expect(pane).toBeVisible();
  await expect(pane.getByLabel('Name')).toHaveValue('Rice');
  // Not a modal: no dialog, and the list beside it takes clicks.
  await expect(page.locator('dialog[open]')).toHaveCount(0);
  const [list, side] = [await box(page.getByTestId('pantry_item_rice')), await box(pane)];
  expect(side.x).toBeGreaterThan(list.x + list.width);
  // The Add item button stays clear of the pane.
  const fab = await box(page.getByTestId('fab_add_item'));
  expect(fab.x + fab.width).toBeLessThanOrEqual(side.x);
  await page.getByTestId('pantry_item_eggs').click();
  await expect(pane.getByLabel('Name')).toHaveValue('Eggs');
  // Escape closes it; Save saves and closes it.
  await pane.getByLabel('Name').press('Escape');
  await expect(pane).toHaveCount(0);
  await expect(page.getByTestId('pantry_pane_hint')).toBeVisible();
  await page.getByTestId('pantry_item_eggs').click();
  await pane.getByLabel('Name').fill('Free-range eggs');
  await pane.getByRole('button', { name: 'Save' }).click();
  await expect(pane).toHaveCount(0);
  await expect(page.getByTestId('pantry_item_eggs')).toContainText(/Free-range eggs/i);
  // Close (×) closes it too.
  await page.getByTestId('pantry_item_rice').click();
  await pane.getByRole('button', { name: 'Close' }).click();
  await expect(pane).toHaveCount(0);
});

test('Plan shows the whole week side by side; Home and Groceries use two columns', async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  // Home: Needs attention on the left, the grocery list on the right.
  await expect(page.getByTestId('card_home_attention')).toBeVisible();
  const left = await box(page.getByTestId('home_column_left'));
  const right = await box(page.getByTestId('home_column_right'));
  expect(right.x).toBeGreaterThan(left.x + left.width);
  await expect(page.getByTestId('home_column_left').getByTestId('card_home_attention')).toBeVisible();
  await expect(page.getByTestId('home_column_right').getByTestId('card_home_groceries')).toBeVisible();

  await tab(page, 'Plan').click();
  await expect(page.getByTestId('plan_days')).toBeVisible();
  await expect(page.getByTestId('plan_day_row')).toBeHidden();
  const days = page.getByTestId('plan_days').locator('[data-testid^="plan_day_"]');
  await expect(days).toHaveCount(7);
  const tops = new Set<number>();
  for (const day of await days.all()) tops.add(Math.round((await box(day)).y));
  expect(tops.size).toBe(1); // one row of seven columns

  await tab(page, 'Groceries').click();
  await expect(page.getByTestId('grocery_item_tortillas')).toBeVisible();
  // The first two aisles side by side, the third under the first.
  const aisles = page.getByTestId('grocery_list').locator('section');
  await expect(aisles).toHaveCount(4); // three aisles and In cart
  const [a, b, c] = [await box(aisles.nth(0)), await box(aisles.nth(1)), await box(aisles.nth(2))];
  expect(Math.round(b.y)).toBe(Math.round(a.y));
  expect(b.x).toBeGreaterThan(a.x + a.width - 1);
  expect(Math.round(c.x)).toBe(Math.round(a.x));
  // In cart spans both columns.
  const cart = await box(aisles.nth(3));
  expect(Math.round(cart.width)).toBe(Math.round(b.x + b.width - a.x));
});

for (const dark of [false, true]) {
  const suffix = dark ? 'dark' : 'light';
  test(`wide screens ${suffix}`, async ({ page }) => {
    const { hid, uid } = await signedIn(page, { dark });
    await seedKitchen(hid, uid);
    await expect(page.getByTestId('card_home_groceries')).toContainText('3');
    await expect(page.locator('[data-remote]')).toHaveCount(0);
    // Home's line above the title is today's date (DESIGN 19.7).
    await shot(page, `wide_home_${suffix}`, [page.getByTestId('screen_eyebrow')]);

    await tab(page, 'Pantry').click();
    await expect(page.getByTestId('pantry_item_rice')).toBeVisible();
    await expect(page.locator('[data-remote]')).toHaveCount(0);
    await shot(page, `wide_pantry_${suffix}`);
    await page.getByTestId('pantry_item_rice').click();
    await expect(page.getByRole('region', { name: 'Edit item' })).toBeVisible();
    await page.mouse.move(0, 899); // no hover on the row
    await shot(page, `wide_pantry_edit_${suffix}`);
    await page.keyboard.press('Escape');
    await page.getByTestId('fab_add_item').click();
    await expect(page.getByTestId('sheet_add_item')).toBeVisible();
    await shot(page, `wide_add_item_${suffix}`);
    await page.keyboard.press('Escape');

    await tab(page, 'Recipes').click();
    await expect(page.getByTestId('recipe_card')).toHaveCount(2);
    await shot(page, `wide_recipes_${suffix}`);
    await page.getByRole('button', { name: 'Pancakes, Total 20 min', exact: true }).click();
    await expect(page.getByTestId('recipe_title')).toHaveText('Pancakes');
    await page.mouse.move(0, 899);
    await shot(page, `wide_recipe_open_${suffix}`);

    await tab(page, 'Groceries').click();
    await expect(page.getByTestId('grocery_item_tortillas')).toBeVisible();
    await expect(page.locator('[data-remote]')).toHaveCount(0);
    await shot(page, `wide_groceries_${suffix}`);

    // Plan: next week, so the layout does not change with the weekday; the dates are masked.
    await tab(page, 'Plan').click();
    await expect(page.getByTestId('plan_week_empty')).toBeVisible();
    await expectFromServer(page);
    await page.getByTestId('plan_next_week').click();
    await expect(page.getByTestId('plan_this_week')).toBeVisible();
    const listed = page.getByTestId('plan_days').locator('[data-testid^="plan_day_"]');
    const first = (await listed.first().getAttribute('data-testid'))!.slice(9);
    const second = (await listed.nth(1).getAttribute('data-testid'))!.slice(9);
    await seedMeal(hid, uid, {
      id: 'm1',
      date: first,
      slot: 'breakfast',
      title: 'Pancakes',
      recipeId: 'pancakes',
      servings: 2,
      cooks: ['u-jordan'],
    });
    await seedMeal(hid, uid, {
      id: 'm2',
      date: first,
      slot: 'dinner',
      title: 'Weeknight chicken curry with rice',
      recipeId: 'curry',
      servings: 4,
      cooks: [uid],
    });
    await seedMeal(hid, uid, { id: 'm3', date: second, slot: 'lunch', title: 'Leftovers' });
    await expect(page.getByTestId('plan_days')).toContainText('Leftovers');
    await expect(page.locator('[data-remote]')).toHaveCount(0);
    await shot(page, `wide_plan_${suffix}`, [page.getByTestId('plan_week_range'), page.locator('.sn-plan-day__title')]);
  });
}
