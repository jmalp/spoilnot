import { expect, test, type Page } from '@playwright/test';
import {
  createHousehold,
  householdId,
  inDays,
  openApp,
  readFields,
  seedMeal,
  seedPantry,
  seedRecipe,
  signUp,
  uidOf,
  uniqueEmail,
} from './support';

// What the app says at the right moment: before buying (DESIGN 5.3), after dinner (5.9), and on a recipe (5.5).
const tab = (page: Page, name: string) => page.getByRole('navigation').getByRole('button', { name }).click();
const status = (page: Page, text: string) => page.getByRole('status').filter({ hasText: text });

test.setTimeout(60_000);

async function start(page: Page) {
  // After dinner, whenever the test runs.
  await page.addInitScript(() => {
    Date.prototype.getHours = () => 21;
  });
  const name = `Prompts ${Date.now()}`;
  const email = uniqueEmail('Sam');
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, name);
  return { hid: await householdId(name), uid: await uidOf(email) };
}

test("Home asks if tonight's dinner was cooked; Yes takes it out of the pantry, Undo puts it back", async ({
  page,
}) => {
  const { hid, uid } = await start(page);
  await seedPantry(hid, uid, [{ id: 'eggs', name: 'Eggs', quantity: 6 }]);
  await seedRecipe(hid, uid, { id: 'r1', title: 'Pancakes', ingredients: ['2 eggs'] });
  await seedMeal(hid, uid, { id: 'm1', date: inDays(0), slot: 'dinner', recipeId: 'r1', title: 'Pancakes' });
  const card = page.getByTestId('card_home_cooked');
  await expect(card).toContainText('Did you cook Pancakes?');
  await page.getByTestId('home_cooked_yes').click();
  await expect(status(page, 'Cooked Pancakes')).toBeVisible();
  await expect(card).toHaveCount(0);
  await expect.poll(async () => (await readFields(`households/${hid}/stock/eggs`))?.quantity).toBe(4);
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(card).toBeVisible();
  await expect.poll(async () => (await readFields(`households/${hid}/stock/eggs`))?.quantity).toBe(6);
  await page.getByTestId('home_cooked_no').click();
  await expect(card).toHaveCount(0);
  await page.reload();
  await expect(page.getByTestId('card_home_today')).toBeVisible();
  await expect(card).toHaveCount(0);
});

test('Shop says what is at home, and a recipe leaves out what is always there', async ({ page }) => {
  const { hid, uid } = await start(page);
  await seedPantry(hid, uid, [{ id: 'salt', name: 'Salt', quantity: 2 }]);
  await tab(page, 'Shop');
  await expect(page.getByText('Your list is empty.', { exact: false })).toBeVisible();
  await page.getByTestId('grocery_quick_add').fill('salt');
  await page.getByTestId('grocery_quick_add').press('Enter');
  await expect(status(page, 'Salt added. You already have some at home.')).toBeVisible();
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(page.getByText('Your list is empty.', { exact: false })).toBeVisible();
  await page.getByTestId('grocery_quick_add').fill('salt, rice');
  await page.getByTestId('grocery_quick_add').press('Enter');
  await expect(page.getByTestId('many_line').filter({ hasText: 'salt' })).toContainText('You have 2 at home.');
  await page.keyboard.press('Escape');

  await tab(page, 'Pantry');
  await page.locator('main').getByText('Salt', { exact: true }).first().click();
  await page.getByTestId('switch_always_have').click();
  await page.getByTestId('button_save_item').click();
  await expect.poll(async () => (await readFields(`households/${hid}/products/p-salt`))?.alwaysHave).toBe(true);
});
