// Home and Insights on an iPhone (DESIGN 5.6, 5.7, 18.8 W2b; after v1 review B15), against the emulators.
import { expect, test, type Page } from '@playwright/test';
import {
  createHousehold,
  householdId,
  inDays,
  openApp,
  patchFields,
  seedMeal,
  seedPantry,
  seedRecipe,
  seedStats,
  signUp,
  uidOf,
  uniqueEmail,
} from './support';

const rows = (page: Page) => page.getByTestId('pantry_list').locator('[data-testid^="pantry_item_"]');
const tab = (page: Page, name: string) => page.getByRole('navigation').getByRole('button', { name }).click();
const goHome = (page: Page) => tab(page, 'Home');

/** This month and the one before, as 'YYYY-MM' in the browser's calendar. */
function months(): [string, string] {
  const now = new Date();
  const last = new Date(now.getFullYear(), now.getMonth() - 1, 1);
  const ym = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
  return [ym(now), ym(last)];
}

test('Needs attention, the Groceries row, Insights and Recent activity, from a new household on', async ({ page }) => {
  const email = uniqueEmail('Sam');
  const household = `Home ${Date.now()}`;
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);

  // A new household is told how to start, not that all is done (after v1, UX-07).
  await expect(page.getByTestId('card_home_attention')).toContainText(
    'Add food with its date, and what to use first shows here.',
  );
  const groceries = page.getByTestId('card_home_groceries');
  await expect(groceries).toContainText('Groceries · All caught up');
  await expect(groceries).toContainText(
    'Turn on Keep some in stock for food you always want at home, and it goes on the list when it runs low.',
  );
  await expect(page.getByTestId('card_home_activity')).toContainText('Changes by anyone in the household');

  // Add item's switch says what it does while off.
  await page.getByRole('navigation').getByRole('button', { name: 'Pantry' }).click();
  await page.getByRole('button', { name: 'Add your first item' }).click();
  const keep = page.getByRole('switch', { name: 'Keep some in stock' });
  await expect(keep).toHaveAccessibleDescription('Puts it on the grocery list when it runs low');
  await keep.click();
  await expect(page.getByTestId('switch_auto_add')).not.toContainText('Puts it on the grocery list');
  await expect(page.getByTestId('field_keep_at_least')).toBeVisible();
  await page.keyboard.press('Escape');
  await goHome(page);

  const hid = await householdId(household);
  const uid = await uidOf(email);
  const [thisMonth, lastMonth] = months();
  await seedPantry(hid, uid, [
    { id: 'yogurt', name: 'Yogurt', expiry: inDays(-2) },
    { id: 'cheese', name: 'Cheese', expiry: inDays(-5) },
    { id: 'milk', name: 'Milk', expiry: inDays(1) },
    { id: 'bread', name: 'Bread', expiry: inDays(0), category: 'bakery' },
    { id: 'rice', name: 'Rice', expiry: inDays(200), location: 'pantry' },
    // Running low: three out, two low.
    { id: 'oil', name: 'Olive oil', quantity: 0, min: 1, location: 'pantry' },
    { id: 'flour', name: 'Flour', quantity: 0, min: 1, location: 'pantry' },
    { id: 'sugar', name: 'Sugar', quantity: 0, min: 1, location: 'pantry' },
    { id: 'eggs', name: 'Eggs', quantity: 2, min: 6 },
    { id: 'butter', name: 'Butter', quantity: 1, min: 2 },
  ]);
  await seedStats(hid, uid, thisMonth, { used: 3, thrown: { expired: 1 }, byDay: { 1: 1 } });
  await seedStats(hid, uid, lastMonth, { used: 12, thrown: { expired: 4, spoiled: 1 }, byDay: { 3: 5 } });

  // Needs attention: what can still be used first, soonest first; the expired are one line (UX-01). See all counts
  // the whole set and opens Pantry's Needs attention filter, which lists the same purchases (R8).
  const attention = page.getByTestId('card_home_attention');
  await expect(attention.locator('.sn-home-row')).toHaveText([
    /Bread.*Today.*Fridge/,
    /Milk.*Tomorrow.*Fridge/,
    '2 expired items Review',
  ]);
  await expect(attention.getByTestId('home_see_all')).toHaveText('See all 4');
  await attention.getByRole('button', { name: 'See all 4 in Pantry' }).click();
  await expect(page.getByTestId('pantry_filter_needsAttention')).toHaveAttribute('aria-pressed', 'true');
  await expect(rows(page)).toHaveText([/Cheese/, /Yogurt/, /Bread/, /Milk/]);

  // One row for the grocery list with what is running low, out of stock first (R1, R2; DESIGN 20.8).
  await goHome(page);
  await expect(groceries).toContainText('Running low: Flour, Olive oil, Sugar, Butter and 1 more');
  await groceries.getByRole('button').click();
  await expect(page.getByTestId('screen_groceries')).toBeVisible();

  // This month's kitchen, then Insights with the month details.
  await goHome(page);
  const card = page.getByTestId('card_home_insights');
  // The whole card is one control, read once: its title and the month's sentence (DESIGN 20.8).
  await expect(card).toContainText('75%');
  await expect(card).toContainText('Used 3');
  await expect(card).toContainText('Thrown away 1');
  await expect(card).toHaveRole('button');
  await expect(card).toHaveAccessibleName('Used before expiring, This month: 3 used, 1 thrown away, 75% used.');
  await card.click();
  await expect(page.getByTestId('screen_insights')).toBeVisible();
  // The 2026-11 look (DESIGN 19.8): this month above the title, the month card's ring read once with its sentence,
  // the card's and the streak's titles as headings.
  const monthName = new Intl.DateTimeFormat(undefined, { month: 'long' }).format(new Date());
  await expect(page.getByTestId('screen_eyebrow')).toHaveText(monthName);
  const month = page.getByTestId('card_insights_month');
  await expect(month).toContainText('75%');
  await expect(month.getByRole('img')).toHaveAccessibleName('This month: 3 used, 1 thrown away, 75% used.');
  await expect(month.getByRole('heading', { name: 'Monthly goal progress' })).toBeVisible();
  await expect(page.getByTestId('card_insights_streak').getByRole('heading', { name: 'Streak' })).toBeVisible();
  const details = page.getByTestId('insights_month_details');
  await expect(details).toContainText('3 used · 1 thrown away · 75% used');
  await expect(page.getByTestId('month_bar_5')).toHaveAttribute('aria-selected', 'true');
  await page.getByTestId('month_bar_4').click();
  await expect(page.getByTestId('month_bar_4')).toHaveAttribute('aria-selected', 'true');
  await expect(details).toContainText('12 used · 5 thrown away · 71% used');
  await expect(details).toContainText('Thrown away: Expired 4, Spoiled 1');
  await expect(page.getByTestId('card_insights_reasons')).toContainText('Expired');
  await page.getByRole('button', { name: 'Back' }).click();

  // The check marks one used up, with Undo.
  await page.getByTestId('home_used_up_bread').click();
  await expect(attention).not.toContainText('Bread');
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(attention).toContainText('Bread');

  // Throwing something away shows in Recent activity, in this month's counts and in Needs attention.
  await page.getByRole('navigation').getByRole('button', { name: 'Pantry' }).click();
  await page.getByTestId('menu_yogurt').click();
  await page.getByRole('menuitem', { name: 'Throw away' }).click();
  await page.getByRole('dialog').getByText('Expired').click();
  await goHome(page);
  await expect(page.getByTestId('card_home_activity')).toContainText('You threw away Yogurt (expired)');
  await expect(page.getByTestId('card_home_activity')).toContainText('Just now');
  await expect(card).toContainText('Used 3');
  await expect(card).toContainText('Thrown away 2');
  await expect(page.getByTestId('home_attention_expired')).toHaveText('1 expired item Review');
  await expect(attention.getByRole('button', { name: 'See all 3 in Pantry' })).toBeVisible();

  // A tap on a row edits it in Pantry.
  await attention.getByRole('button', { name: /^Bread,/ }).click();
  await expect(page.getByTestId('sheet_edit_item').getByLabel('Name')).toHaveValue('Bread');
});

test("Use it up leaves out recipes planned this week, on Home and in Plan's picker, with Week starts on", async ({
  page,
}) => {
  const email = uniqueEmail('Sam');
  const household = `Use it up ${Date.now()}`;
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  const hid = await householdId(household);
  const uid = await uidOf(email);

  // Monday weeks on an en-US iPhone: Home listens to Plan's week, not the region's (after v1, WEB-08).
  await page
    .getByRole('button', { name: /Open settings/ })
    .first()
    .click();
  await page.getByTestId('week_start').click();
  await page.getByRole('menuitem', { name: 'Monday' }).click();
  await expect(page.getByTestId('week_start')).toHaveText('Monday');
  await page.getByRole('button', { name: 'Back' }).click();

  await seedPantry(hid, uid, [{ id: 'milk', name: 'Milk', expiry: inDays(1) }]);
  await seedRecipe(hid, uid, { id: 'pancakes', title: 'Pancakes', ingredients: ['2 cups milk', '1 egg'] });
  await seedRecipe(hid, uid, { id: 'shake', title: 'Milkshake', ingredients: ['1 cup milk', '2 scoops ice cream'] });
  const useItUp = page.getByTestId('card_home_use_it_up');
  await expect(useItUp.getByRole('button')).toHaveText([/Milkshake/, /Pancakes/]);

  // Pancakes on the last day of Plan's week: on a Monday-first week, a Sunday (or today, on a Sunday).
  await tab(page, 'Plan');
  const dayButtons = page.getByTestId('plan_day_row').locator('[data-testid^="plan_day_button_"]');
  await expect(dayButtons).toHaveCount(7);
  const first = (await dayButtons.first().getAttribute('data-testid'))!.slice('plan_day_button_'.length);
  const last = (await dayButtons.last().getAttribute('data-testid'))!.slice('plan_day_button_'.length);
  expect(new Date(`${first}T12:00:00Z`).getUTCDay()).toBe(1);
  await seedMeal(hid, uid, { id: 'm1', date: last, slot: 'dinner', title: 'Pancakes', recipeId: 'pancakes' });
  await page.getByTestId(`plan_day_button_${last}`).click();
  await expect(page.getByTestId('plan_days')).toContainText('Pancakes');

  // The picker leaves it out for this week…
  const today = inDays(0);
  await page.getByTestId(`plan_day_button_${today}`).click();
  await page.getByTestId(`plan_add_${today}_lunch`).click();
  const picker = page.getByTestId('plan_use_it_up');
  await expect(picker.getByRole('button')).toHaveText([/Milkshake/]);
  await page.keyboard.press('Escape');
  await expect(page.getByTestId('sheet_add_meal')).toHaveCount(0);

  // …and suggests it for next week, which doesn't plan it.
  await page.getByTestId('plan_next_week').click();
  await expect(page.getByTestId('plan_week_empty')).toBeVisible();
  const nextFirst = (await dayButtons.first().getAttribute('data-testid'))!.slice('plan_day_button_'.length);
  await page.getByTestId(`plan_add_${nextFirst}_lunch`).click();
  await expect(picker.getByRole('button')).toHaveText([/Milkshake/, /Pancakes/]);
  await page.keyboard.press('Escape');

  // Home's card leaves it out too.
  await goHome(page);
  await expect(useItUp.getByRole('button')).toHaveText([/Milkshake/]);
});

test('Tonight offers to plan, then shows the dinner with its recipe, and says when it is cooked', async ({ page }) => {
  const email = uniqueEmail('Sam');
  const household = `Tonight ${Date.now()}`;
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  const hid = await householdId(household);
  const uid = await uidOf(email);
  const tonight = page.getByTestId('card_home_today');
  await expect(tonight).toContainText('Nothing planned tonight');
  await tonight.getByRole('button', { name: 'Plan' }).click();
  await expect(page.getByTestId('sheet_add_meal')).toBeVisible();
  await page.keyboard.press('Escape');
  await goHome(page);

  await seedPantry(hid, uid, [
    { id: 'milk', name: 'Milk', expiry: inDays(1) },
    { id: 'chicken', name: 'Chicken', expiry: inDays(60), location: 'freezer' },
  ]);
  await seedRecipe(hid, uid, {
    id: 'soup',
    title: 'Milk soup',
    totalMinutes: 30,
    ingredients: ['2 cups milk', '1 leek'],
    steps: ['Boil.'],
  });
  await seedRecipe(hid, uid, { id: 'curry', title: 'Curry', ingredients: ['1 chicken'] });
  await seedMeal(hid, uid, {
    id: 'd',
    date: inDays(0),
    slot: 'dinner',
    title: 'Milk soup',
    recipeId: 'soup',
    cooks: [uid],
  });
  await seedMeal(hid, uid, { id: 'b', date: inDays(0), slot: 'breakfast', title: 'Porridge' });
  await seedMeal(hid, uid, { id: 'c', date: inDays(1), slot: 'dinner', title: 'Curry', recipeId: 'curry' });
  await expect(tonight.getByTestId('home_today_meal')).toHaveText('Milk soup30 min · Uses Milk · 1/2 stocked');
  await expect(tonight).toContainText('cooking: You');
  // The day's other meals are in Plan on a phone.
  await expect(tonight).not.toContainText('Porridge');

  // Tomorrow's chicken moves to the fridge from here, with Undo.
  await tonight.getByTestId('home_thaw_move_p-chicken').click();
  await expect(tonight).not.toContainText('Thaw Chicken');
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(tonight).toContainText("Thaw Chicken for tomorrow's Curry");

  await tonight.getByRole('button', { name: 'Cook now' }).click();
  await expect(page.locator('.sn-cook__controls')).toBeVisible();
  await page.goBack();
  await tonight.getByRole('button', { name: 'View recipe' }).click();
  await expect(page.getByTestId('recipe_title')).toHaveText('Milk soup');
  await page.getByRole('button', { name: 'Back' }).click();

  await patchFields(`households/${hid}/meals/d`, { cookedAt: new Date() });
  await expect(tonight).toContainText("Tonight's dinner is cooked");
  await expect(tonight.getByRole('button', { name: 'Cook now' })).toHaveCount(0);
});
