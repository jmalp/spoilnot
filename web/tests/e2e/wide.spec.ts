// The layout for wide windows (DESIGN 18.9), on Safari on a Mac at 1440 by 900 (the desktop project): the rail in
// place of the bottom bar from 840 px with Settings at its foot, every tab's title in one place, sheets as centered
// dialogs, Recipes' list beside the open recipe and Pantry's beside Edit item, each pane a dashed card saying what goes
// there while nothing is open (closed with ×, the open row or card marked), Plan's whole week with quiet empty slots, Home's and Groceries'
// two columns, wrapping filter chips, the main actions in headers, the rows' swipe actions on hover, the "/" and N
// shortcuts, and the larger secondary text. Below 840 px the phone layout is drawn unchanged; the iPhone screenshots
// of screens.spec.ts are its check.
import { expect, test, type Locator, type Page } from '@playwright/test';
import {
  createHousehold,
  defaultListId,
  expectFromServer,
  expectDrawnAsSpecified,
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
  await expectDrawnAsSpecified(page);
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

/** Nothing has the focus: a key goes to the page, as after a click on its background. */
const blurAll = (page: Page) => page.evaluate(() => (document.activeElement as HTMLElement | null)?.blur());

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

  // At the breakpoint: an expandable rail down the left edge (224 px expanded, 84 px collapsed), before the screen
  // in the page (so Tab reaches it first), and the sheet a dialog clear of every edge, its handle a Close button.
  await page.setViewportSize({ width: 840, height: 900 });
  await expect.poll(async () => (await nav.boundingBox())?.height).toBe(900);
  bar = await box(nav);
  expect([bar.x, bar.y, bar.width]).toEqual([0, 0, 224]);
  expect(await page.evaluate(() => document.querySelector('.sn-shell')!.firstElementChild!.tagName)).toBe('NAV');
  let screen = await box(page.getByTestId('screen_pantry'));
  expect(screen.x).toBe(224);
  // Collapsing and re-expanding the rail toggles cleanly between 84 px and 224 px.
  await page.getByTestId('rail_toggle').click();
  await expect.poll(async () => Math.round((await nav.boundingBox())?.width ?? 0)).toBe(84);
  screen = await box(page.getByTestId('screen_pantry'));
  expect(screen.x).toBe(84);
  await page.getByTestId('rail_toggle').click();
  await expect.poll(async () => Math.round((await nav.boundingBox())?.width ?? 0)).toBe(224);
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

test('the rail: five tabs in order, the current one marked, reachable with Tab, Settings last', async ({ page }) => {
  await signedIn(page);
  const nav = page.getByRole('navigation');
  await expect(nav).toMatchAriaSnapshot(`
    - navigation:
      - button "Compact navigation"
      - button "Add item"
      - button "Home"
      - button "Pantry"
      - button "Plan"
      - button "Recipes"
      - button "Groceries"
      - button "Your Kitchen"
      - button "Open settings"
  `);
  await expect(tab(page, 'Home')).toHaveAttribute('aria-current', 'page');
  // Tab from the top of the page lands on the rail first, with the focus ring showing. Safari's Tab reaches only text
  // fields unless "Press Tab to highlight each item" is on; Option-Tab reaches every control (as in a11y.spec.ts).
  await page.evaluate(() => (document.activeElement as HTMLElement | null)?.blur());
  await page.keyboard.press('Alt+Tab');
  await expect(page.getByTestId('rail_toggle')).toBeFocused();
  await page.keyboard.press('Alt+Tab');
  await expect(page.getByTestId('rail_add_item')).toBeFocused();
  await page.keyboard.press('Alt+Tab');
  await expect(tab(page, 'Home')).toBeFocused();
  expect(await tab(page, 'Home').evaluate((el) => el.matches(':focus-visible'))).toBe(true);
  await page.keyboard.press('Alt+Tab');
  await expect(tab(page, 'Pantry')).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByTestId('screen_pantry')).toBeVisible();
  await expect(tab(page, 'Pantry')).toHaveAttribute('aria-current', 'page');
  await expect(tab(page, 'Home')).not.toHaveAttribute('aria-current', 'page');
  // After the last tab, Your Kitchen, then Settings.
  for (let i = 0; i < 3; i++) await page.keyboard.press('Alt+Tab');
  await expect(tab(page, 'Groceries')).toBeFocused();
  await page.keyboard.press('Alt+Tab');
  await expect(page.getByTestId('rail_insights')).toBeFocused();
  await page.keyboard.press('Alt+Tab');
  await expect(page.getByTestId('rail_settings')).toBeFocused();
  // Every tab is at least 48 px tall, and its label is not cut.
  for (const name of ['Home', 'Pantry', 'Plan', 'Recipes', 'Groceries']) {
    expect((await box(tab(page, name))).height).toBeGreaterThanOrEqual(48);
    const label = tab(page, name).locator('.m3-navigation-bar__label');
    expect(await label.evaluate((el) => el.scrollWidth <= el.clientWidth)).toBe(true);
  }
});

test("Settings is at the rail's foot, and every tab's title starts in the same place", async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  const settings = page.getByTestId('rail_settings');
  await expect(settings).toHaveAccessibleName('Open settings');
  await expect(settings).toContainText('Settings');
  const rail = await box(page.getByRole('navigation'));
  const button = await box(settings);
  expect(button.y + button.height).toBeGreaterThan(rail.y + rail.height - 100);
  const titles: number[] = [];
  for (const name of ['Home', 'Pantry', 'Plan', 'Recipes', 'Groceries']) {
    await tab(page, name).click();
    const title = page.getByRole('heading', { level: 1 }).first();
    await expect(title).toBeVisible();
    titles.push(Math.round((await box(title)).x));
    // No header has a Settings button of its own.
    await expect(page.locator('.sn-screen-header .sn-settings-button')).toHaveCount(0);
  }
  expect(new Set(titles).size).toBe(1);
  // It opens Settings on top of the current tab; pressed again, from one of Settings' screens, it goes back to
  // Settings instead of stacking another, and one Back returns to the tab.
  await settings.click();
  await expect(page.getByRole('heading', { name: 'Settings', exact: true, level: 1 })).toBeVisible();
  await page.getByTestId('row_about').click();
  await expect(page.getByRole('heading', { name: 'Settings', exact: true, level: 1 })).toHaveCount(0);
  await settings.click();
  await expect(page.getByRole('heading', { name: 'Settings', exact: true, level: 1 })).toBeVisible();
  await page.getByRole('button', { name: 'Back' }).click();
  await expect(page.getByTestId('screen_groceries')).toBeVisible();
});

test('Recipes: the open recipe beside the list; another replaces it, Close (×) closes it', async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await tab(page, 'Recipes').click();
  await expect(page.getByTestId('recipe_card')).toHaveCount(2);
  // Nothing open: the pane beside the list is a dashed card saying what goes there.
  const hint = page.getByTestId('recipes_pane_hint');
  await expect(hint).toContainText('Choose a recipe to see it here.');
  await expect(hint).toHaveCSS('border-top-style', 'dashed');
  const list = await box(page.getByTestId('screen_recipes'));
  expect(list.width).toBeLessThanOrEqual(600);
  expect((await box(hint)).x).toBeGreaterThanOrEqual(list.x + list.width);
  // A search typed in the list stays when a recipe opens: the list is the same one, not drawn again.
  await page.getByTestId('recipe_search').fill('pan');
  await expect(page.getByTestId('recipe_card')).toHaveCount(1);
  await page.getByTestId('screen_recipes').evaluate((el) => (el.dataset.mark = 'kept'));
  const pancakes = page.getByRole('button', { name: 'Pancakes, Total 20 min', exact: true });
  await pancakes.click();
  await expect(page.getByTestId('recipe_title')).toHaveText('Pancakes');
  await expect(page.getByTestId('recipe_search')).toHaveValue('pan');
  await expect(page.locator('[data-testid="screen_recipes"][data-mark="kept"]')).toHaveCount(1);
  await page.getByTestId('recipe_search').fill('');
  // The list stays on screen, the card marked as the open one; the recipe takes the hint's place.
  await expect(pancakes).toHaveAttribute('aria-current', 'true');
  await expect(hint).toHaveCount(0);
  const detail = await box(page.getByTestId('screen_recipe_detail'));
  expect(detail.x).toBeGreaterThanOrEqual(list.x + list.width);
  await page.getByRole('button', { name: /^Weeknight chicken curry with rice/ }).click();
  await expect(page.getByTestId('recipe_title')).toHaveText('Weeknight chicken curry with rice');
  await expect(pancakes).not.toHaveAttribute('aria-current', 'true');
  // The pane closes with × in its corner, as Pantry's Edit pane and the dialogs do: no Back in it.
  const detailPane = page.getByTestId('screen_recipe_detail');
  await expect(detailPane.getByRole('button', { name: 'Back' })).toHaveCount(0);
  const close = detailPane.getByRole('button', { name: 'Close' });
  const [closeBox, editBox] = [await box(close), await box(page.getByTestId('recipe_edit'))];
  expect(closeBox.x).toBeGreaterThan(editBox.x);
  await close.click();
  await expect(page.getByTestId('screen_recipe_detail')).toHaveCount(0);
  await expect(hint).toBeVisible();
  // Edit takes the whole window, as on a phone, with Back; its Back returns to the two panes.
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
  // Until an item is chosen the pane beside the list is a dashed card saying what goes there.
  const hint = page.getByTestId('pantry_pane_hint');
  await expect(hint).toContainText('Choose an item to edit it here.');
  await expect(hint).toHaveCSS('border-top-style', 'dashed');
  expect((await box(hint)).x).toBeGreaterThan((await box(page.getByTestId('pantry_item_rice'))).x + 300);
  // The list is the same one once an item opens in the pane (its scroll and search stay).
  await page.locator('.sn-screen__content').evaluate((el) => (el.dataset.mark = 'kept'));
  await page.getByTestId('pantry_item_rice').click();
  const pane = page.getByRole('region', { name: 'Edit item' });
  await expect(pane).toBeVisible();
  await expect(page.locator('.sn-screen__content[data-mark="kept"]')).toHaveCount(1);
  await expect(pane.getByLabel('Name')).toHaveValue('Rice');
  // Not a modal: no dialog, and the list beside it takes clicks.
  await expect(page.locator('dialog[open]')).toHaveCount(0);
  const [list, side] = [await box(page.getByTestId('pantry_item_rice')), await box(pane)];
  expect(side.x).toBeGreaterThan(list.x + list.width);
  // The row in the pane is marked, outlined and "current" to VoiceOver; opening another moves the mark.
  const main = (id: string) => page.getByTestId(`pantry_item_${id}`).locator('.sn-pantry-row__main');
  await expect(main('rice')).toHaveAttribute('aria-current', 'true');
  await expect(page.getByTestId('pantry_item_rice')).toHaveClass(/sn-pantry-row--selected/);
  await expect(page.locator('[aria-current="true"]')).toHaveCount(1);
  await page.getByTestId('pantry_item_eggs').click();
  await expect(pane.getByLabel('Name')).toHaveValue('Eggs');
  await expect(main('eggs')).toHaveAttribute('aria-current', 'true');
  await expect(main('rice')).not.toHaveAttribute('aria-current');
  // Escape closes it; Save saves and closes it.
  await pane.getByLabel('Name').press('Escape');
  await expect(pane).toHaveCount(0);
  await expect(hint).toBeVisible();
  await expect(page.locator('[aria-current="true"]')).toHaveCount(0);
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
  // The first two aisles side by side, the third under the first, and In cart in the right-hand pane.
  const aisles = page.getByTestId('grocery_list').locator('section');
  await expect(aisles).toHaveCount(3);
  await expect(page.getByTestId('groceries_cart_pane')).toBeVisible();
  const [a, b, c] = [await box(aisles.nth(0)), await box(aisles.nth(1)), await box(aisles.nth(2))];
  expect(Math.round(b.y)).toBe(Math.round(a.y));
  expect(b.x).toBeGreaterThan(a.x + a.width - 1);
  expect(Math.round(c.x)).toBe(Math.round(a.x));
  // In cart sits in the sticky right-hand pane beside the two-column aisles.
  const cart = await box(page.getByTestId('groceries_cart_pane'));
  expect(cart.x).toBeGreaterThanOrEqual(b.x + b.width - 1);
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
    // The row's swipe actions on hover (the eyebrow's count and the rows are the same each run).
    await page.getByTestId('pantry_item_milk').hover();
    await expect(page.getByTestId('used_up_milk')).toBeVisible();
    await shot(page, `wide_pantry_hover_${suffix}`);
    await page.getByTestId('pantry_item_rice').click();
    await expect(page.getByRole('region', { name: 'Edit item' })).toBeVisible();
    await page.mouse.move(0, 899); // no hover on the row
    await shot(page, `wide_pantry_edit_${suffix}`);
    await page.keyboard.press('Escape');
    await page.getByTestId('button_add_item').click();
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

test("Pantry's filter chips wrap onto another row instead of running off the edge", async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await page.setViewportSize({ width: 1024, height: 768 });
  await tab(page, 'Pantry').click();
  await page.getByTestId('pantry_item_rice').click(); // the pane leaves the list less room
  const row = page.getByTestId('pantry_filter_fridge').locator('..');
  // Nothing to scroll sideways, and every chip inside the row.
  expect(await row.evaluate((el) => el.scrollWidth <= el.clientWidth)).toBe(true);
  const rowBox = await box(row);
  const chips = row.locator('[data-testid^="pantry_filter_"]');
  const tops = new Set<number>();
  for (const chip of await chips.all()) {
    const b = await box(chip);
    expect(b.x + b.width).toBeLessThanOrEqual(rowBox.x + rowBox.width + 0.5);
    tops.add(Math.round(b.y));
  }
  expect(tops.size).toBeGreaterThan(1);
  // The chips on the second row work as on the first.
  await page.getByTestId('pantry_filter_lowStock').click();
  await expect(page.getByTestId('pantry_filter_lowStock')).toHaveAttribute('aria-pressed', 'true');
  await expect(page.getByTestId('pantry_item_eggs')).toHaveCount(0);
});

test('the main actions sit in headers: Add item beside Sort, Add to pantry beside Clear cart', async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await tab(page, 'Pantry').click();
  await expect(page.getByTestId('pantry_item_rice')).toBeVisible();
  // No floating button: Add item is the header's last action, after Sort and group, so Tab reaches it there.
  await expect(page.getByTestId('fab_add_item')).toHaveCount(0);
  const actions = page.locator('.sn-screen-header__actions');
  await expect(actions.getByTestId('button_add_item')).toHaveText('Add item');
  expect(
    await actions.evaluate((el) =>
      Array.from(el.querySelectorAll('button')).map(
        (b) => b.getAttribute('data-testid') ?? b.getAttribute('aria-label'),
      ),
    ),
  ).toEqual(['button_select_items', 'Sort and group', 'button_add_item']);
  await page.getByTestId('button_add_item').click();
  await expect(page.getByTestId('sheet_add_item')).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(page.getByTestId('sheet_add_item')).toHaveCount(0);

  await tab(page, 'Groceries').click();
  await expect(page.getByTestId('grocery_item_tortillas')).toBeVisible();
  await expect(page.getByTestId('fab_add_to_pantry')).toHaveCount(0);
  // In cart's header: the heading, Clear cart, then Add 1 to pantry.
  const header = page.getByTestId('cart_header');
  expect(
    await header.evaluate((el) => Array.from(el.querySelectorAll('button')).map((b) => b.textContent?.trim())),
  ).toEqual(['In cart (1)', 'Clear cart', 'Add 1 to pantry']);
  await header.getByTestId('button_add_to_pantry').click();
  await expect(page.getByTestId('sheet_add_to_pantry')).toContainText('Bread');
  await page.keyboard.press('Escape');
  await expect(page.getByTestId('sheet_add_to_pantry')).toHaveCount(0);
  // Ticking another item counts it; with the cart empty the button goes with the header.
  await page.getByTestId('grocery_item_tortillas').getByRole('checkbox').click();
  await expect(header.getByTestId('button_add_to_pantry')).toHaveText('Add 2 to pantry');
  await header.getByTestId('button_clear_checked').click();
  await expect(page.getByTestId('cart_header')).toHaveCount(0);
});

test("Plan's week: quiet empty slots, whole meal names, the arrows by the dates, today marked", async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await tab(page, 'Plan').click();
  await expect(page.getByTestId('plan_days')).toBeVisible();
  await expectFromServer(page);
  // Today is the highlight card with its Today badge, in words, not color alone.
  const today = page.getByTestId('plan_days').locator('[data-today]');
  await expect(today).toHaveCount(1);
  await expect(today).toContainText('Today');
  const date = (await today.getAttribute('data-day'))!;
  await seedMeal(hid, uid, {
    id: 'curry-today',
    date,
    slot: 'dinner',
    title: 'Weeknight chicken curry with rice',
    recipeId: 'curry',
    servings: 4,
  });
  const meal = page.getByTestId('plan_meal_curry-today');
  await expect(meal).toBeVisible();
  // The whole name shows, nothing cut off with "…".
  const title = meal.locator('.sn-plan-meal__title');
  expect(await title.evaluate((el) => el.scrollHeight <= el.clientHeight + 1)).toBe(true);
  // The slot's + sits up by the slot's name, not beside the name: the name has the card's width.
  const add = page.getByTestId(`plan_add_${date}_dinner`);
  expect((await box(add)).y + (await box(add)).height).toBeLessThanOrEqual((await box(title)).y + 1);
  // An empty slot is an outline on the page, a planned meal a row on the row color.
  const background = (locator: Locator) => locator.evaluate((el) => getComputedStyle(el).backgroundColor);
  const empty = page.getByTestId(`plan_add_${date}_breakfast`).locator('..');
  expect(await background(empty)).toBe('rgba(0, 0, 0, 0)');
  expect(await empty.evaluate((el) => getComputedStyle(el).borderTopStyle)).toBe('dashed');
  expect(await background(meal.locator('..'))).not.toBe('rgba(0, 0, 0, 0)');
  // The week's arrows either side of its dates, not at the window's edges.
  const [previous, range, next] = [
    await box(page.getByTestId('plan_previous_week')),
    await box(page.getByTestId('plan_week_range')),
    await box(page.getByTestId('plan_next_week')),
  ];
  expect(range.x - (previous.x + previous.width)).toBeLessThan(24);
  expect(next.x - (range.x + range.width)).toBeLessThan(24);
  expect(next.x).toBeLessThan(600);
  // On another week Go to this week follows them on the same line, and the arrows stay where they were.
  await page.getByTestId('plan_next_week').click();
  const thisWeek = page.getByTestId('plan_this_week');
  await expect(thisWeek).toBeVisible();
  expect(
    Math.abs((await box(thisWeek)).y + (await box(thisWeek)).height / 2 - (next.y + next.height / 2)),
  ).toBeLessThan(8);
  expect(Math.round((await box(page.getByTestId('plan_next_week'))).x)).toBe(Math.round(next.x));
});

test("with a mouse, a row's swipe actions show on hover and on focus, named for the row, with Undo", async ({
  page,
}) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await tab(page, 'Pantry').click();
  await expect(page.getByTestId('pantry_item_milk')).toBeVisible();
  await expectFromServer(page);
  const milk = page.getByTestId('pantry_item_milk');
  const usedUp = milk.getByRole('button', { name: 'Used up: Milk', exact: true });
  const throwAway = milk.getByRole('button', { name: 'Throw away: Milk', exact: true });
  // Folded away is a zero-width strip that clips its buttons.
  const shown = (button: Locator) =>
    button.evaluate((el) => el.closest('.sn-row-actions')!.getBoundingClientRect().width > 0);
  // Folded away until pointed at.
  await page.mouse.move(0, 899);
  expect(await shown(usedUp)).toBe(false);
  await milk.hover();
  await expect.poll(() => shown(usedUp)).toBe(true);
  expect(await shown(throwAway)).toBe(true);
  // Only the row pointed at.
  expect(await shown(page.getByTestId('used_up_rice'))).toBe(false);
  // Used up: as the right swipe, with Undo.
  await usedUp.click();
  await expect(milk).toHaveCount(0);
  await page.getByRole('status').filter({ hasText: 'Milk used up' }).getByRole('button', { name: 'Undo' }).click();
  await expect(milk).toBeVisible();
  // Throw away: as the left swipe, it asks why.
  await page.getByTestId('pantry_item_cheese').hover();
  await page.getByTestId('throw_away_cheese').click();
  await page.getByRole('dialog').getByText('Spoiled').click();
  await expect(page.getByTestId('pantry_item_cheese')).toHaveCount(0);
  await expect(page.getByRole('status').filter({ hasText: 'Cheese thrown away' })).toBeVisible();

  // The keyboard reaches them after the row, and they show while they have the focus.
  await page.mouse.move(0, 899);
  const rice = page.getByTestId('pantry_item_rice');
  await rice.locator('.sn-pantry-row__main').focus();
  await page.keyboard.press('Alt+Tab');
  await expect(page.getByTestId('qty_pill_rice')).toBeFocused();
  await page.keyboard.press('Alt+Tab');
  await expect(page.getByTestId('used_up_rice')).toBeFocused();
  expect(await shown(page.getByTestId('used_up_rice'))).toBe(true);
  await page.keyboard.press('Alt+Tab');
  await expect(page.getByTestId('throw_away_rice')).toBeFocused();
  await page.keyboard.press('Alt+Tab');
  await expect(page.getByTestId('menu_rice')).toBeFocused();

  // Groceries: Delete, the left swipe (the right one is the row's own click), with Undo.
  await tab(page, 'Groceries').click();
  const flour = page.getByTestId('grocery_item_flour');
  await expect(flour).toBeVisible();
  await flour.hover();
  const del = flour.getByRole('button', { name: 'Delete Flour', exact: true });
  await expect.poll(() => shown(del)).toBe(true);
  await del.click();
  await expect(flour).toHaveCount(0);
  // Its own snackbar's Undo (Cheese's may still be showing before it).
  await page.getByRole('status').filter({ hasText: 'Flour removed' }).getByRole('button', { name: 'Undo' }).click();
  await expect(flour).toBeVisible();
});

test('"/" goes to the search field or quick add, N opens Add item, never while typing; listed in About', async ({
  page,
}) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await tab(page, 'Pantry').click();
  await expect(page.getByTestId('pantry_item_rice')).toBeVisible();
  const search = page.getByTestId('pantry_search');
  // The controls say their keys: the tooltip, and to VoiceOver.
  await expect(search).toHaveAttribute('aria-keyshortcuts', '/');
  await expect(search).toHaveAttribute('title', 'Search pantry (/)');
  await expect(page.getByTestId('button_add_item')).toHaveAttribute('aria-keyshortcuts', 'N');
  await expect(page.getByTestId('button_add_item')).toHaveAttribute('title', 'Add item (N)');

  // "/" puts the cursor in the search, without typing a "/".
  await blurAll(page);
  await page.keyboard.press('/');
  await expect(search).toBeFocused();
  await expect(search).toHaveValue('');
  // Typing there types: neither "n" nor "/" is taken from a field.
  await page.keyboard.type('n/');
  await expect(search).toHaveValue('n/');
  await expect(page.getByTestId('sheet_add_item')).toHaveCount(0);
  await search.fill('');
  await search.blur();
  // N opens Add item; in its fields the keys type.
  await page.keyboard.press('n');
  const sheet = page.getByTestId('sheet_add_item');
  await expect(sheet).toBeVisible();
  const name = sheet.getByLabel('Name');
  await name.focus();
  await page.keyboard.type('Naan/');
  await expect(name).toHaveValue('Naan/');
  // Inside the side pane, "/" doesn't steal focus to search; Escape closes the pane.
  await sheet.getByRole('button', { name: 'Add item' }).focus();
  await page.keyboard.press('/');
  await expect(search).not.toBeFocused();
  await page.keyboard.press('Escape');
  await expect(sheet).toHaveCount(0);
  // With Command held, N is the browser's, not Add item.
  await blurAll(page);
  await page.keyboard.press('Meta+n');
  await expect(sheet).toHaveCount(0);

  // Groceries: "/" is the quick add.
  await tab(page, 'Groceries').click();
  await expect(page.getByTestId('grocery_item_tortillas')).toBeVisible();
  await blurAll(page);
  await page.keyboard.press('/');
  await expect(page.getByTestId('grocery_quick_add')).toBeFocused();
  await expect(page.getByTestId('grocery_quick_add')).toHaveAttribute('title', 'Add an item (/)');
  // Recipes: its search, and N opens Add recipe in the header beside the pane.
  await tab(page, 'Recipes').click();
  await expect(page.getByTestId('recipe_card')).toHaveCount(2);
  await expect(page.getByTestId('button_add_recipe')).toBeVisible();
  await blurAll(page);
  await page.keyboard.press('/');
  await expect(page.getByTestId('recipe_search')).toBeFocused();
  await blurAll(page);
  await page.keyboard.press('n');
  await expect(page.getByTestId('sheet_add_recipe')).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(page.getByTestId('sheet_add_recipe')).toHaveCount(0);
  // Plan has neither: the keys do nothing there.
  await tab(page, 'Plan').click();
  await expect(page.getByTestId('plan_days')).toBeVisible();
  await blurAll(page);
  await page.keyboard.press('n');
  await expect(page.locator('dialog[open]')).toHaveCount(0);

  // Settings > About lists them.
  await page.getByTestId('rail_settings').click();
  await page.getByTestId('row_about').click();
  const card = page.getByTestId('about_shortcuts');
  await expect(card).toContainText('Keyboard shortcuts');
  await expect(card).toContainText('/Search Pantry or Recipes, or add to Groceries');
  await expect(card).toContainText('NAdd an item to Pantry');

  // A phone-sized window has none: no keys, no card.
  await page.setViewportSize({ width: 600, height: 900 });
  await expect(card).toHaveCount(0);
});

test('secondary text is darker than on a phone, and the eyebrow and rail labels larger', async ({ page }) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);
  await tab(page, 'Pantry').click();
  await expect(page.getByTestId('pantry_item_eggs')).toBeVisible();
  const style = (locator: Locator) =>
    locator.evaluate((el) => ({ size: getComputedStyle(el).fontSize, color: getComputedStyle(el).color }));
  const second = page.getByTestId('pantry_item_eggs').locator('.sn-pantry-row__second');
  const eyebrow = page.getByTestId('screen_eyebrow');
  const label = tab(page, 'Plan').locator('.m3-navigation-bar__label');
  const wide = [await style(second), await style(eyebrow), await style(label)];
  expect(wide.map((s) => s.size)).toEqual(['14px', '16px', '14px']);
  await page.setViewportSize({ width: 839, height: 900 });
  await expect.poll(async () => (await style(eyebrow)).size).toBe('14px');
  const narrow = [await style(second), await style(eyebrow), await style(label)];
  // A row's second line is 14 px on a phone too (DESIGN 20.2).
  expect(narrow.map((s) => s.size)).toEqual(['14px', '14px', '12px']);
  // Darker on the light theme's page: further from it, nearer onSurface.
  const lightness = (color: string) => {
    const [r, g, b] = color.match(/[\d.]+/g)!.map(Number);
    return 0.2126 * r! + 0.7152 * g! + 0.0722 * b!;
  };
  for (let i = 0; i < 3; i++) expect(lightness(wide[i]!.color)).toBeLessThan(lightness(narrow[i]!.color));
});

test('wide accessibility, sub-route URLs, Forward/Back, resize draft preservation and shortcuts opt-out', async ({
  page,
}) => {
  const { hid, uid } = await signedIn(page);
  // Empty Recipes hides the "Choose a recipe" side card.
  await tab(page, 'Recipes').click();
  await expect(page.getByTestId('recipes_pane_hint')).toHaveCount(0);

  await seedKitchen(hid, uid);
  await expect(page.getByTestId('recipe_card')).toHaveCount(2);
  const pancakes = page.getByRole('button', { name: 'Pancakes, Total 20 min', exact: true });
  await pancakes.click();
  await expect(page.getByTestId('recipe_title')).toHaveText('Pancakes');
  // Split view has exactly one <main> and one <h1> (no duplicate landmarks/headings).
  await expect(page.locator('main')).toHaveCount(1);
  await expect(page.locator('h1')).toHaveCount(1);
  await expect(page).toHaveURL(/\/recipes\/pancakes$/);

  // Reloading on a sub-route preserves the open recipe, and Back/Forward work in both directions.
  await page.reload();
  await expect(page.getByTestId('recipe_title')).toHaveText('Pancakes');
  await expect(page).toHaveURL(/\/recipes\/pancakes$/);
  await page.keyboard.press('Escape');
  await expect(page.getByTestId('screen_recipe_detail')).toHaveCount(0);
  await expect(pancakes).toBeFocused();
  await expect(page).toHaveURL(/\/recipes$/);
  await page.goBack();
  await expect(page.getByTestId('recipe_title')).toHaveText('Pancakes');
  await page.goForward();
  await expect(page.getByTestId('screen_recipe_detail')).toHaveCount(0);

  // Cook mode supports Left/Right Arrow key step navigation.
  await pancakes.click();
  await page.getByTestId('recipe_cook').click();
  await expect(page.getByTestId('cook_step')).toContainText('Whisk the eggs.');
  await page.keyboard.press('ArrowRight');
  await expect(page.getByTestId('cook_step')).toContainText('Fry in a hot pan.');
  await page.keyboard.press('ArrowLeft');
  await expect(page.getByTestId('cook_step')).toContainText('Whisk the eggs.');
  await page.getByRole('button', { name: 'Back', exact: true }).click();

  // Pantry Edit preserves unsaved draft across a window resize past 840 px.
  await tab(page, 'Pantry').click();
  await page.getByTestId('pantry_item_rice').click();
  const pane = page.getByRole('region', { name: 'Edit item' });
  await pane.getByLabel('Name').fill('Jasmine rice');
  await page.setViewportSize({ width: 600, height: 900 });
  await expect(page.getByTestId('sheet_edit_item').getByLabel('Name')).toHaveValue('Jasmine rice');
  await page.setViewportSize({ width: 1440, height: 900 });
  await expect(page.getByRole('region', { name: 'Edit item' }).getByLabel('Name')).toHaveValue('Jasmine rice');
  await page.keyboard.press('Escape');
  await expect(page.getByTestId('pantry_item_rice').locator('.sn-pantry-row__main')).toBeFocused();

  // Settings in the rail shows aria-current="page", desktop About says Spoil Not Web, and shortcuts can be toggled off.
  const railSettings = page.getByTestId('rail_settings');
  await railSettings.click();
  await expect(railSettings).toHaveAttribute('aria-current', 'page');
  await expect(page).toHaveURL(/\/settings$/);
  await page.getByTestId('row_about').click();
  await expect(page.getByTestId('about_version')).toContainText('Spoil Not Web, build');
  await page.getByRole('button', { name: 'Back' }).click();
  await page.getByTestId('switch_keyboard_shortcuts').click();
  await page.getByRole('button', { name: 'Back' }).click();
  await blurAll(page);
  await page.keyboard.press('n');
  await expect(page.getByTestId('sheet_add_item')).toHaveCount(0);
});

test('desktop UX upgrades: Pantry quick-add, Recipes compact list, Plan Recipes drawer, Cmd+K and 1-5 tabs', async ({
  page,
}) => {
  const { hid, uid } = await signedIn(page);
  await seedKitchen(hid, uid);

  // Number keys 1-5 switch tabs cleanly.
  await blurAll(page);
  await page.keyboard.press('2');
  await expect(page.getByTestId('screen_pantry')).toBeVisible();
  await expect(page.getByTestId('pantry_item_rice')).toBeVisible();

  // Pantry inline quick-add parses qty, location, and expiry.
  const quick = page.getByTestId('pantry_quick_add');
  await quick.fill('2 oats pantry +14d');
  await quick.press('Enter');
  await expect(page.getByTestId('pantry_list')).toContainText('Oats');

  // Plan collapsible Recipes drawer opens with searchable draggable recipes.
  await blurAll(page);
  await page.keyboard.press('3');
  await expect(page.getByTestId('screen_plan')).toBeVisible();
  await page.getByTestId('plan_recipes_drawer_toggle').click();
  await expect(page.getByTestId('plan_recipe_drawer')).toBeVisible();
  await expect(page.getByTestId('plan_drawer_recipe_pancakes')).toBeVisible();

  // Recipes compact list toggle switches between grid and list views.
  await blurAll(page);
  await page.keyboard.press('4');
  await expect(page.getByTestId('recipe_grid')).toHaveAttribute('data-view', 'grid');
  await page.getByTestId('recipe_view_toggle').click();
  await expect(page.getByTestId('recipe_grid')).toHaveAttribute('data-view', 'list');
  await page.getByTestId('recipe_view_toggle').click();
  await expect(page.getByTestId('recipe_grid')).toHaveAttribute('data-view', 'grid');

  // Cmd+K / Ctrl+K opens Quick jump, finds a recipe, and navigates straight to it.
  await blurAll(page);
  await page.keyboard.press('Control+k');
  await expect(page.getByTestId('command_palette')).toBeVisible();
  await page.getByTestId('command_input').fill('pancakes');
  await page.keyboard.press('Enter');
  await expect(page.getByTestId('command_palette')).toHaveCount(0);
  await expect(page.getByTestId('screen_recipe_detail')).toContainText('Pancakes');
});
