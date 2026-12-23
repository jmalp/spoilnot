// The meal planner on an iPhone (DESIGN 5.9, 18.8 W5), against the emulators.
import { expect, test, type Page } from '@playwright/test';
import {
  createHousehold,
  householdId,
  inDays,
  openApp,
  seedPantry,
  seedRecipe,
  signUp,
  uidOf,
  uniqueEmail,
} from './support';

// A long flow: room for slow machines.
test.setTimeout(90_000);

const tab = (page: Page, name: string) => page.getByRole('navigation').getByRole('button', { name }).click();
const status = (page: Page, text: string) => page.getByRole('status').filter({ hasText: text });

test('plan meals, change and cook one, move with Undo, copy and clear weeks, shop for the week, and Today on Home', async ({
  page,
}) => {
  const email = uniqueEmail('Sam');
  const household = `Plan ${Date.now()}`;
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  const hid = await householdId(household);
  const uid = await uidOf(email);
  await seedPantry(hid, uid, [{ id: 'eggs', name: 'Eggs', quantity: 6, expiry: inDays(20) }]);
  await seedRecipe(hid, uid, {
    id: 'tacos',
    title: 'Tacos',
    servings: 2,
    ingredients: ['2 eggs', '2 tortillas'],
    steps: ['Fry.'],
  });

  await tab(page, 'Plan');
  const today = inDays(0);
  const todayCard = page.getByTestId(`plan_day_${today}`);
  await expect(todayCard).toContainText('Today');

  // Tacos for dinner, cooked by me; Leftovers for lunch.
  await page.getByTestId(`plan_add_${today}_dinner`).click();
  const add = page.getByTestId('sheet_add_meal');
  await add.getByTestId(`plan_cook_${uid}`).click();
  await add.getByTestId('plan_pick_tacos').click();
  const tacos = todayCard.getByRole('button', { name: /Tacos/ });
  await expect(tacos).toContainText('2 servings');
  await expect(tacos).toContainText('You');
  await page.getByTestId(`plan_add_${today}_lunch`).click();
  await page.getByTestId('plan_other_field').fill('Leftovers');
  await page.getByTestId('plan_add_other').click();
  const leftovers = todayCard.getByRole('button', { name: /Leftovers/ });
  await expect(leftovers).toBeVisible();

  // Home shows tonight's dinner, which opens its recipe.
  await tab(page, 'Home');
  const todayHome = page.getByTestId('card_home_today');
  await todayHome.getByRole('button', { name: /^Tacos/ }).click();
  await expect(page.getByTestId('recipe_title')).toHaveText('Tacos');
  await page.getByRole('button', { name: 'Back' }).click();
  await tab(page, 'Plan');

  // Change the servings and note, then Cooked: 3 eggs come off the pantry (2 eggs for 2, scaled to 3).
  await tacos.click();
  await page.getByRole('button', { name: 'More servings' }).click();
  await expect(page.getByTestId('plan_servings')).toHaveText('3');
  await page.getByLabel('Note').fill('Double batch');
  await page.getByTestId('plan_save_meal').click();
  await expect(tacos).toContainText('3 servings');
  await tacos.click();
  await page.getByTestId('plan_cook_meal').click();
  const cooked = page.getByTestId('sheet_cooked');
  await expect(cooked.getByTestId('cook_amount_p-eggs')).toHaveValue('3');
  await cooked.getByTestId('recipe_cooked_use').click();
  await expect(status(page, 'Cooked Tacos')).toBeVisible();
  await expect(tacos).toContainText('Cooked');

  // Move Leftovers to another day of the week, then Undo.
  const dayButtons = page.getByTestId('plan_day_row').locator('[data-testid^="plan_day_button_"]');
  const firstDay = (await dayButtons.first().getAttribute('data-testid'))!.slice('plan_day_button_'.length);
  const target =
    firstDay !== today
      ? firstDay
      : (await dayButtons.nth(1).getAttribute('data-testid'))!.slice('plan_day_button_'.length);
  await leftovers.click();
  await page.getByTestId('plan_move_meal').click();
  await page.getByTestId(`plan_move_day_${target}`).click();
  await page.getByTestId('plan_move_confirm').click();
  await page.getByTestId(`plan_day_button_${target}`).click();
  await expect(page.getByTestId(`plan_day_${target}`)).toContainText('Leftovers');
  // Snackbars come one at a time: the Undo of this one.
  await status(page, 'Moved Leftovers').getByRole('button', { name: 'Undo' }).click();
  await page.getByTestId(`plan_day_button_${today}`).click();
  await expect(todayCard).toContainText('Leftovers');

  // Next week: copy last week (Cooked is not copied), shop for it, clear it with Undo.
  await page.getByTestId('plan_next_week').click();
  await expect(page.getByTestId('plan_this_week')).toBeVisible();
  await page.getByTestId('plan_menu').click();
  await page.getByTestId('plan_copy_last_week').click();
  await expect(status(page, 'Copied 2 meals from last week')).toBeVisible();
  const nextWeekToday = inDays(7);
  await page.getByTestId(`plan_day_button_${nextWeekToday}`).click();
  const nextWeek = page.getByTestId('plan_days');
  await expect(nextWeek).toContainText('Tacos');
  await expect(nextWeek).not.toContainText('Cooked');

  await page.getByTestId('plan_shop').click();
  const shop = page.getByTestId('sheet_week_grocery');
  await expect(shop).toContainText('Tacos');
  await expect(shop.getByTestId('candidate')).toHaveCount(2);
  await expect(shop.getByTestId('plan_add_items')).toHaveText('Add 1 item');
  await shop.getByTestId('plan_add_items').click();
  // Its "Added to Groceries" waits behind the copy's Undo; the Groceries tab shows the item at the end.
  await expect(shop).toHaveCount(0);

  await page.getByTestId('plan_menu').click();
  // No dialog: it clears at once, with Undo (after v1, one rule for confirmations, R13).
  await page.getByTestId('plan_clear_week').click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(nextWeek).not.toContainText('Tacos');
  await status(page, 'Cleared this week').getByRole('button', { name: 'Undo' }).click();
  await expect(nextWeek).toContainText('Tacos');
  await page.getByTestId('plan_this_week').click();
  await expect(page.getByTestId('plan_this_week')).toHaveCount(0);

  // What the plan did shows on the other tabs.
  await tab(page, 'Shop');
  await expect(page.getByTestId('grocery_list')).toContainText('Tortillas');
  await expect(page.getByTestId('grocery_list')).toContainText('Meal plan');
  await tab(page, 'Pantry');
  await expect(page.getByTestId('pantry_item_eggs')).toContainText('× 3');
});

test("an empty week says how to fill it, and its Copy last week copies or says there's nothing", async ({ page }) => {
  await openApp(page);
  await signUp(page, 'Sam');
  await createHousehold(page, `Empty week ${Date.now()}`);

  // This week, empty: the sentence and its button come first, and the list opens there, not on today (UX-15).
  await tab(page, 'Plan');
  const empty = page.getByTestId('plan_week_empty');
  await expect(empty).toHaveText(/Nothing planned this week\. Tap \+ on a meal, or copy last week's meals\./);
  await expect(empty.getByTestId('plan_empty_copy')).toHaveText('Copy last week');
  await expect(page.getByTestId('plan_days')).toHaveJSProperty('scrollTop', 0);

  // Last week has nothing: the button says so.
  await page.getByTestId('plan_empty_copy').click();
  await expect(status(page, 'Last week has no meals to copy')).toBeVisible();

  // The first meal: the sentence goes.
  const today = inDays(0);
  await page.getByTestId(`plan_add_${today}_dinner`).click();
  await page.getByTestId('plan_other_field').fill('Soup');
  await page.getByTestId('plan_add_other').click();
  await expect(page.getByTestId(`plan_day_${today}`)).toContainText('Soup');
  await expect(empty).toHaveCount(0);

  // Next week is empty: Copy last week brings Soup over, with Undo.
  await page.getByTestId('plan_next_week').click();
  await expect(empty).toBeVisible();
  await page.getByTestId('plan_empty_copy').click();
  await expect(status(page, 'Copied 1 meal from last week')).toBeVisible();
  await page.getByTestId(`plan_day_button_${inDays(7)}`).click();
  await expect(page.getByTestId('plan_days')).toContainText('Soup');
  await expect(empty).toHaveCount(0);
  await status(page, 'Copied 1 meal from last week').getByRole('button', { name: 'Undo' }).click();
  await expect(empty).toBeVisible();

  // Back on this week, which has a meal: no sentence.
  await page.getByTestId('plan_this_week').click();
  await expect(page.getByTestId(`plan_day_${today}`)).toContainText('Soup');
  await expect(empty).toHaveCount(0);
});

test('"This week" under the title, and the row of days names each day in full and shows the day tapped', async ({
  page,
}) => {
  await openApp(page);
  await signUp(page, 'Sam');
  await createHousehold(page, `Day row ${Date.now()}`);
  await tab(page, 'Plan');
  const thisWeek = page.getByTestId('screen_subtitle');
  await expect(thisWeek).toHaveText('This week');

  // Seven buttons in the week's order; today's says so, and each says what a tap does (DESIGN 19.12).
  const today = inDays(0);
  const buttons = page.getByTestId('plan_day_row').getByRole('button');
  await expect(buttons).toHaveCount(7);
  const todayButton = page.getByTestId(`plan_day_button_${today}`);
  await expect(todayButton).toHaveAccessibleName(/, today$/);
  await expect(todayButton).toHaveAttribute('aria-description', 'Show this day');
  // Named like its day's heading ("Monday, Nov 16"), which is today's card's.
  const name = (await todayButton.getAttribute('aria-label'))!.replace(/, today$/, '');
  await expect(page.getByTestId(`plan_day_${today}`).getByRole('heading')).toHaveText(name);

  // A tap switches the focused day card cleanly.
  const third = (await buttons.nth(2).getAttribute('data-testid'))!.slice('plan_day_button_'.length);
  await buttons.nth(2).click();
  await expect(page.getByTestId(`plan_day_${third}`)).toBeVisible();

  // Another week keeps the weekday, says which it is, has no today, and offers This week (DESIGN 20.11).
  await page.getByTestId('plan_next_week').click();
  await expect(thisWeek).toHaveText('Next week');
  await expect(page.getByTestId('plan_this_week')).toHaveText('This week');
  await expect(buttons.nth(2)).toHaveAttribute('aria-pressed', 'true');
  await expect(page.getByTestId('plan_day_row').getByRole('button', { name: /, today$/ })).toHaveCount(0);
  await page.getByTestId('plan_next_week').click();
  await expect(thisWeek).toHaveText('In 2 weeks');

  // Leaving the tab and coming back shows today again.
  await tab(page, 'Shop');
  await tab(page, 'Plan');
  await expect(thisWeek).toHaveText('This week');
  await expect(todayButton).toHaveAttribute('aria-pressed', 'true');
  await expect(page.getByTestId(`plan_day_${today}`)).toBeVisible();
});

test('Add meal can change its day and meal, and Plan shows where it landed; open dinners count from today', async ({
  page,
}) => {
  const email = uniqueEmail('Sam');
  const household = `Landing ${Date.now()}`;
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  await seedRecipe(await householdId(household), await uidOf(email), {
    id: 'tacos',
    title: 'Tacos',
    servings: 2,
    ingredients: ['2 eggs'],
    steps: ['Fry.'],
  });
  await tab(page, 'Plan');
  // Next week, where every day is still to come.
  await page.getByTestId('plan_next_week').click();
  const days = page.getByTestId('plan_day_row').locator('[data-testid^="plan_day_button_"]');
  const dates = await days.evaluateAll((all) =>
    all.map((b) => b.getAttribute('data-testid')!.slice('plan_day_button_'.length)),
  );
  await days.nth(3).click();
  await page.getByTestId('fab_add_meal').click();
  const sheet = page.getByTestId('sheet_add_meal');
  await expect(sheet.getByTestId(`plan_add_day_${dates[3]}`)).toHaveAttribute('aria-pressed', 'true');
  await sheet.getByTestId(`plan_add_day_${dates[5]}`).click();
  await sheet.getByTestId('plan_add_slot_breakfast').click();
  await expect(sheet.getByRole('heading').first()).toContainText('Breakfast');
  await sheet.getByTestId('plan_pick_tacos').click();
  await expect(page.getByTestId(`plan_day_${dates[5]}`)).toContainText('Tacos');
  await expect(days.nth(5)).toHaveAttribute('aria-pressed', 'true');
  await expect(page.getByTestId('plan_open_dinners')).toContainText('7 open dinners');

  // This week the days that are over don't count.
  await page.getByTestId('plan_this_week').click();
  const today = inDays(0);
  await page.getByTestId(`plan_add_${today}_lunch`).click();
  await page.getByTestId('plan_other_field').fill('Soup');
  await page.getByTestId('plan_add_other').click();
  const position = await days.evaluateAll(
    (all, id) => all.findIndex((b) => b.getAttribute('data-testid') === id),
    `plan_day_button_${today}`,
  );
  const left = 7 - position;
  await expect(page.getByTestId('plan_open_dinners')).toContainText(
    `${left} open ${left === 1 ? 'dinner' : 'dinners'} this week`,
  );
});
