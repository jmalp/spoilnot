// Add item and the Edit window on an iPhone (DESIGN 5.2, 18.8 W2b), against the emulators.
import { expect, test } from '@playwright/test';
import { createHousehold, householdId, inDays, openApp, seedPantry, signUp, uidOf, uniqueEmail } from './support';

// A long flow: room for slow machines.
test.setTimeout(60_000);

test('add an item, add the same again (merged), fill from a known product, pick a date, edit to zero with Undo', async ({
  page,
}) => {
  const email = uniqueEmail('Sam');
  const household = `Forms ${Date.now()}`;
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  await page.getByRole('navigation').getByRole('button', { name: 'Pantry' }).click();

  // The empty pantry offers its button; the form adds 6 Greek yogurts for a week in the fridge.
  await page.getByTestId('button_add_first_item').click();
  const sheet = page.getByTestId('sheet_add_item');
  await sheet.getByLabel('Name').fill('Greek yogurt'); // saved as "Greek Yogurt" (DESIGN 8.1)
  await sheet.getByLabel('Quantity').fill('6');
  await sheet.getByTestId(`date_chip_${inDays(7)}`).click();
  await expect(sheet.getByTestId('field_expiry')).toContainText('In 7 days');
  await sheet.getByTestId('button_save_item').click();
  await expect(page.getByRole('status').filter({ hasText: 'Greek Yogurt added' })).toBeVisible();
  const yogurt = page
    .getByTestId('pantry_list')
    .locator('[data-testid^="pantry_item_"]')
    .filter({ hasText: 'Greek Yogurt' });
  await expect(yogurt).toContainText('× 6');

  // The same product, date and place adds to that purchase.
  await page.getByTestId('fab_add_item').click();
  await sheet.getByLabel('Name').fill('greek YOGURT');
  await sheet.getByTestId(`date_chip_${inDays(7)}`).click();
  await sheet.getByTestId('button_save_item').click();
  await expect(yogurt).toContainText('× 7');

  // A known product fills the form from its name; the date picker sets a date.
  await seedPantry(await householdId(household), await uidOf(email), [
    {
      id: 'rice',
      name: 'Basmati rice',
      quantity: 0,
      min: 1,
      unit: 'g',
      location: 'pantry',
      category: 'pantry_staples',
    },
  ]);
  await page.getByTestId('fab_add_item').click();
  await sheet.getByLabel('Name').fill('basm');
  await page.getByRole('menuitem', { name: 'Basmati rice' }).click();
  await expect(sheet.getByTestId('location_pantry')).toHaveAttribute('aria-checked', 'true');
  await expect(sheet.getByTestId('field_unit')).toHaveText('g');
  await sheet.getByTestId('field_expiry').click();
  await page
    .getByRole('dialog')
    .getByRole('button', { name: /^(Mon|Tue|Wed|Thu|Fri|Sat|Sun)/ })
    .nth(20)
    .click();
  await page.getByTestId('date_ok').click();
  await sheet.getByTestId('button_save_item').click();
  await expect(page.getByTestId('pantry_list')).toContainText('Basmati rice');

  // Edit to 0 uses the purchase up, with Undo.
  await yogurt.locator('.sn-pantry-row__main').click();
  const edit = page.getByTestId('sheet_edit_item');
  await edit.getByLabel('Quantity').fill('0');
  await edit.getByTestId('button_save_item').click();
  await expect(yogurt).toHaveCount(0);
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(yogurt).toContainText('× 7');

  // Save & add another + category-smart default location + context-aware quick-date chips.
  await page.getByTestId('fab_add_item').click();
  await sheet.getByLabel('Name').fill('Frozen peas');
  await expect(sheet.getByTestId('location_freezer')).toHaveAttribute('aria-checked', 'true');
  await expect(sheet.getByRole('radio', { name: '+3 months' })).toBeVisible();
  await sheet.getByRole('radio', { name: '+3 months' }).click();
  await sheet.getByTestId('button_save_and_add_another').click();
  await expect(sheet).toBeVisible();
  await expect(sheet.getByLabel('Name')).toHaveValue('');
  await sheet.getByLabel('Name').fill('Spaghetti');
  await expect(sheet.getByTestId('location_pantry')).toHaveAttribute('aria-checked', 'true');
  await expect(sheet.getByRole('radio', { name: '+6 months' })).toBeVisible();
  await sheet.getByTestId('button_save_item').click();
  await expect(sheet).toHaveCount(0);
  await expect(page.getByTestId('pantry_list')).toContainText('Frozen Peas');
  await expect(page.getByTestId('pantry_list')).toContainText('Spaghetti');
});

test('the pairs of Add item are equal halves, and Keep some in stock scrolls its two steppers into view', async ({
  page,
}) => {
  await openApp(page);
  await signUp(page, 'Sam', uniqueEmail('Sam'));
  await createHousehold(page, `Halves ${Date.now()}`);
  await page.getByRole('navigation').getByRole('button', { name: 'Pantry' }).click();
  await page.getByTestId('button_add_first_item').click();
  const sheet = page.getByTestId('sheet_add_item');
  await sheet.getByLabel('Name').fill('Coffee');
  await expect(sheet.getByTestId('field_preferred_list')).toHaveText('Groceries');

  // A short window, so the two don't fit under the switch without a scroll.
  await page.setViewportSize({ width: 390, height: 560 });
  await sheet.getByRole('switch', { name: 'Keep some in stock' }).click();
  const keep = sheet.getByLabel('Keep at least');
  const buy = sheet.getByLabel('Buy', { exact: true });
  await expect(keep).toBeInViewport({ ratio: 1 });
  await expect(buy).toBeInViewport({ ratio: 1 });
  const button = (await sheet.getByTestId('button_save_item').boundingBox())!;
  const halves = await sheet.locator('.sn-stepper-field:has(.sn-stepper-field__label)').evaluateAll((fields) =>
    fields.map((field) => {
      const box = field.getBoundingClientRect();
      const label = document.createRange();
      label.selectNodeContents(field.querySelector('.sn-stepper-field__label')!);
      const name = label.getBoundingClientRect();
      const stepper = field.querySelector('.sn-joined-stepper')!.getBoundingClientRect();
      return {
        left: box.left,
        right: box.right,
        bottom: box.bottom,
        offCenter: Math.abs((name.left + name.right) / 2 - (stepper.left + stepper.right) / 2),
      };
    }),
  );
  expect(halves).toHaveLength(2);
  expect(Math.abs(halves[0]!.right - halves[0]!.left - (halves[1]!.right - halves[1]!.left))).toBeLessThanOrEqual(1);
  expect(Math.abs(halves[1]!.left - halves[0]!.right - 8)).toBeLessThanOrEqual(1);
  for (const half of halves) {
    expect(half.offCenter).toBeLessThanOrEqual(1);
    expect(half.bottom).toBeLessThanOrEqual(button.y);
  }

  // The amounts step like the quantity, and can be typed.
  const step = (field: string, name: string) =>
    sheet.locator('.sn-stepper-field', { has: page.getByTestId(field) }).getByRole('button', { name });
  await step('field_keep_at_least', 'Add 1').click();
  await expect(keep).toHaveValue('1');
  await buy.fill('0.5');
  await sheet.getByTestId('button_save_item').click();
  await expect(page.getByTestId('pantry_list')).toContainText('Coffee');
});
