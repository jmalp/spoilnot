// The Groceries tab on an iPhone (DESIGN 5.3, 9.6, 18.8 W3), against the emulators.
import { expect, test, type Page } from '@playwright/test';
import {
  closeOtherPhones,
  createHousehold,
  defaultListId,
  documentIds,
  highlightedRows,
  householdId,
  listIdNamed,
  newPhone,
  openApp,
  PASSWORD,
  recordHighlights,
  seedGroceries,
  seedPantry,
  signUp,
  uidOf,
  uniqueEmail,
  uniqueHouseholdName,
} from './support';

test.afterEach(closeOtherPhones);

const tab = (page: Page, name: string) => page.getByRole('navigation').getByRole('button', { name }).click();
const list = (page: Page) => page.getByTestId('grocery_list');
const row = (page: Page, name: string) =>
  list(page)
    .locator('[data-testid^="grocery_item_"]')
    .filter({ has: page.getByText(name, { exact: true }) });

async function add(page: Page, text: string) {
  await page.getByTestId('grocery_quick_add').fill(text);
  await page.getByTestId('grocery_quick_add').press('Enter');
  await expect(page.getByTestId('grocery_quick_add')).toHaveValue('');
}

async function groceriesOfNewHousehold(page: Page) {
  const email = uniqueEmail('Sam');
  const household = `Groceries ${Date.now()}`;
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  await tab(page, 'Shop');
  // The list has loaded (the switcher says Groceries even before).
  await expect(page.getByText('Your list is empty.', { exact: false })).toBeVisible();
  return { email, household };
}

// A long flow: room for slow machines.
test.setTimeout(60_000);

test('quick add sorts into aisles, check-offs learn the store order, and the cart goes to the pantry', async ({
  page,
}) => {
  await groceriesOfNewHousehold(page);

  // Typed names get a guessed aisle; a quantity in front is read as one.
  await add(page, '2 bananas');
  // Typed names are saved with every word capitalized (DESIGN 8.1, 2026-11-21): "bananas" shows as "Bananas".
  await add(page, 'Greek yogurt');
  await add(page, 'batteries');
  await expect(list(page).getByRole('heading')).toHaveText(['Produce', 'Dairy and eggs', 'Other']);
  await expect(row(page, 'Bananas')).toContainText('× 2');

  // The same name again asks first, saying how much (after v1, UX-18); Add more adds to it.
  await add(page, 'BANANAS').catch(() => undefined);
  await expect(page.getByRole('dialog')).toContainText(
    'Add 1 more to the 2 on the list, or add it as a separate item?',
  );
  await page.getByTestId('button_increase').click();
  await expect(row(page, 'Bananas')).toContainText('× 3');

  // Checking off moves items to the cart; yogurt before bananas teaches this store's order.
  await row(page, 'Greek Yogurt').getByRole('checkbox').click();
  await row(page, 'Bananas').getByRole('checkbox').click();
  await expect(page.getByTestId('cart_header')).toContainText('In cart (2)');
  await add(page, 'milk');
  await add(page, 'apples');
  // Aisle headers in sentence case, as written (after v1, UX-18); the cart header is a heading too (after v1, A11Y-09).
  await expect(list(page).getByRole('heading')).toHaveText(['Dairy and eggs', 'Produce', 'Other', 'In cart (2)']);
  await expect(list(page).getByRole('heading').first()).toHaveCSS('text-transform', 'none');
  await expect(page.getByTestId('cart_header').locator('.sn-cart-header__label')).toHaveCSS('text-transform', 'none');

  // The list has learned an order: once, under the first aisle, why the aisles move (after v1, UX-08).
  const hint = page.getByTestId('grocery_aisle_hint');
  await expect(hint).toContainText('Aisles follow the order you shop in.');
  await expect(list(page).locator('section').first().getByTestId('grocery_aisle_hint')).toBeVisible();
  await page.getByTestId('grocery_aisle_hint_ok').click();
  await expect(hint).toHaveCount(0);
  await page.reload();
  await expect(row(page, 'Milk')).toBeVisible();
  await expect(hint).toHaveCount(0);

  // Add to pantry: one line each; skip the batteries.
  await row(page, 'Batteries').getByRole('checkbox').click();
  // The sheet follows the cart while open (after v1, REL-08); opening it once the cart shows the batteries keeps this
  // test's order of events plain.
  await expect(page.getByTestId('cart_header')).toContainText('In cart (3)');
  await page.getByTestId('fab_add_to_pantry').click();
  const sheet = page.getByTestId('sheet_add_to_pantry');
  await expect(sheet.locator('[data-testid^="entry_"]').filter({ hasText: 'bananas' })).toContainText(
    '3 · Fridge · No expiry date',
  );
  const batteries = sheet.locator('[data-testid^="entry_"]').filter({ hasText: 'batteries' });
  await batteries.getByRole('button').first().click();
  await batteries.getByRole('switch').check();
  await expect(sheet.getByTestId('button_confirm_add_to_pantry')).toHaveText('Add 2 to pantry');
  await sheet.getByTestId('button_confirm_add_to_pantry').click();
  await expect(page.getByRole('status').filter({ hasText: 'Added 2 · 1 skipped' })).toBeVisible();
  await expect(page.getByTestId('cart_header')).toHaveCount(0);

  // Undo puts the three items back in the cart and takes the purchases off (after v1, LOGIC-10); then again.
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(page.getByTestId('cart_header')).toContainText('In cart (3)');
  await tab(page, 'Pantry');
  await expect(page.getByTestId('pantry_list')).toHaveCount(0);
  await tab(page, 'Shop');
  await expect(page.getByTestId('cart_header')).toContainText('In cart (3)');
  await page.getByTestId('fab_add_to_pantry').click();
  // Non-food items skipped previously are remembered on this device and pre-skipped on next unpack.
  const again = sheet.locator('[data-testid^="entry_"]').filter({ hasText: 'batteries' });
  await expect(again).toContainText('Skipped');
  // Expanded rows also offer a full calendar DatePicker.
  const bananas = sheet.locator('[data-testid^="entry_"]').filter({ hasText: 'bananas' });
  await bananas.getByRole('button').first().click();
  await bananas.locator('[data-testid^="entry_expiry_"]').click();
  await page.getByRole('dialog').getByRole('button', { name: 'Cancel' }).click();
  await sheet.getByTestId('button_confirm_add_to_pantry').click();
  await expect(page.getByTestId('cart_header')).toHaveCount(0);
  await expect(row(page, 'Batteries')).toHaveCount(0);

  await tab(page, 'Pantry');
  await expect(page.getByTestId('pantry_list')).toContainText('Greek Yogurt');
  await expect(page.getByTestId('pantry_list')).toContainText('Bananas');

  // Home counts what is left to buy.
  await tab(page, 'Home');
  await expect(page.getByTestId('card_home_groceries')).toContainText('Groceries · 2 to buy');

  // Increase quantity only adds in the same unit (after v1, LOGIC-08).
  await tab(page, 'Shop');
  // Quick add needs the list loaded.
  await expect(row(page, 'Milk')).toBeVisible();
  await add(page, '500g rice');
  await expect(row(page, 'Rice')).toContainText('500 g');
  await add(page, '2 kg rice').catch(() => undefined);
  await expect(page.getByRole('dialog')).toContainText('Rice is already on the list as 500 g.');
  await expect(page.getByTestId('button_increase')).toHaveCount(0);
  await page.getByRole('dialog').getByRole('button', { name: 'Cancel' }).click();
});

test('lists, edit, swipe and clear with Undo, low-stock restock, and another phone adding', async ({
  page,
  browser,
}) => {
  const { email, household } = await groceriesOfNewHousehold(page);

  // A second list for another store.
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByRole('menuitem', { name: 'New list' }).click();
  await page.getByTestId('field_list_name').fill('Costco');
  await page.getByTestId('button_save_list').click();
  await expect(page.getByTestId('grocery_list_switcher')).toHaveAccessibleName('List: Costco');
  await add(page, 'paper towels');
  await expect(page.getByTestId('grocery_to_buy')).toHaveText('1 to buy');
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByRole('menuitem', { name: 'Groceries' }).click();
  await expect(page.getByText('Your list is empty.', { exact: false })).toBeVisible();
  // The picker says what is left to buy on every list (DESIGN 20.14).
  await expect(page.getByTestId('grocery_to_buy')).toHaveText('All caught up');
  await page.getByTestId('grocery_list_switcher').click();
  await expect(page.getByRole('menuitem', { name: 'Costco · 1', exact: true })).toBeVisible();
  await expect(page.getByRole('menuitem', { name: 'Groceries · 0', exact: true })).toBeVisible();
  await page.keyboard.press('Escape');

  // Edit renames and sets a note; a left swipe deletes with Undo; Clear cart has Undo too.
  await add(page, 'beans');
  await row(page, 'Beans').getByRole('button', { name: 'Options for Beans' }).click();
  await page.getByRole('menuitem', { name: 'Edit' }).click();
  const edit = page.getByTestId('sheet_edit_grocery_item');
  await edit.getByLabel('Name').fill('Black beans');
  await edit.getByLabel('Notes').fill('the big can');
  await edit.getByTestId('button_save_grocery_item').click();
  await expect(row(page, 'Black Beans')).toContainText('the big can');

  // Swipes (after v1, UX-10): what each does shows under the row while it moves.
  const swipe = async (name: string, from: number, to: number, label: string) => {
    const box = (await row(page, name).boundingBox())!;
    await page.mouse.move(box.x + box.width * from, box.y + box.height / 2);
    await page.mouse.down();
    await page.mouse.move(box.x + box.width * to, box.y + box.height / 2, { steps: 8 });
    await expect(row(page, name).getByTestId('grocery_swipe')).toHaveText(label);
    await page.mouse.up();
  };
  // Left deletes, with Undo.
  await swipe('Black Beans', 0.8, 0.05, 'Delete');
  const removed = page.getByRole('status').filter({ hasText: 'Black Beans removed' });
  await expect(removed).toBeVisible();
  // The 8-second Undo waits while the snackbar has focus (after v1, A11Y-02), as for someone tabbing to it.
  await removed.getByRole('button', { name: 'Undo' }).focus();
  await page.waitForTimeout(9_000);
  await expect(removed).toBeVisible();
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(row(page, 'Black Beans')).toBeVisible();
  // Right checks off, and in the cart puts it back.
  await swipe('Black Beans', 0.15, 0.9, 'Check off');
  await expect(page.getByTestId('cart_header')).toContainText('In cart (1)');
  await expect(row(page, 'Black Beans').getByRole('checkbox')).toBeChecked();
  await swipe('Black Beans', 0.15, 0.9, 'Back to list');
  await expect(page.getByTestId('cart_header')).toHaveCount(0);
  await expect(row(page, 'Black Beans').getByRole('checkbox')).not.toBeChecked();

  await row(page, 'Black Beans').getByRole('checkbox').click();
  await expect(page.getByTestId('button_clear_checked')).toHaveText('Clear cart');
  await page.getByTestId('button_clear_checked').click();
  await expect(row(page, 'Black Beans')).toHaveCount(0);
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(page.getByTestId('cart_header')).toContainText('In cart (1)');

  // A staple below Keep at least lands on the default list once (the restock engine, DESIGN 9.6).
  const hid = await householdId(household);
  const uid = await uidOf(email);
  await seedPantry(hid, uid, [{ id: 'oil', name: 'Olive oil', quantity: 0, min: 1, location: 'pantry' }]);
  // Seeded as another phone would write it, so this page's engine waits 5 s before adding it (DESIGN 9.6).
  await expect(row(page, 'Olive oil')).toContainText('Added automatically', { timeout: 15_000 });
  // Edit says why (after v1, UX-08).
  await row(page, 'Olive oil').getByRole('button', { name: 'Options for Olive oil' }).click();
  await page.getByRole('menuitem', { name: 'Edit' }).click();
  await expect(page.getByTestId('grocery_auto_reason')).toHaveText(
    'Added automatically: you have 0 and keep at least 1.',
  );
  await page.keyboard.press('Escape');
  await expect(page.getByTestId('sheet_edit_grocery_item')).toHaveCount(0);
  // Stock coming back shows one line, "Back in stock · Remove", instead of two badges.
  await seedPantry(hid, uid, [{ id: 'oil', name: 'Olive oil', quantity: 2, min: 1, location: 'pantry' }]);
  await expect(row(page, 'Olive oil')).toContainText('Back in stock');
  await expect(row(page, 'Olive oil')).not.toContainText('Added automatically');
  await row(page, 'Olive oil')
    .getByRole('button', { name: "Remove Olive oil from the list, it's back in stock" })
    .click();
  await expect(row(page, 'Olive oil')).toHaveCount(0);

  // Another phone on the account adds an item: it shows here with a short highlight.
  const other = await (await newPhone(browser)).newPage();
  await openApp(other);
  await other.getByRole('button', { name: 'Sign in' }).click();
  await other.getByLabel('Email').fill(email);
  await other.getByLabel('Password', { exact: true }).fill(PASSWORD);
  await other.getByRole('button', { name: 'Sign in' }).click();
  await tab(other, 'Shop');
  await expect(other.getByTestId('cart_header')).toContainText('In cart (1)');
  await add(other, 'eggs');
  await expect(row(page, 'Eggs')).toHaveAttribute('data-remote', 'true');
  await expect(row(page, 'Eggs')).not.toHaveAttribute('data-remote', 'true', { timeout: 4000 });

  // Deleting the second list leaves the default one.
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByRole('menuitem', { name: 'Costco' }).click();
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByRole('menuitem', { name: 'Delete list' }).click();
  await page.getByTestId('confirm').click();
  await expect(page.getByTestId('grocery_list_switcher')).toHaveAccessibleName('List: Groceries');
});

test("switching lists highlights none of the other list's rows; another phone's item on it still is", async ({
  page,
}) => {
  const { email, household } = await groceriesOfNewHousehold(page);
  const hid = await householdId(household);
  const uid = await uidOf(email);
  await seedGroceries(hid, uid, await defaultListId(hid), [
    { id: 'milk', name: 'milk', category: 'dairy' },
    { id: 'bread', name: 'bread', category: 'bakery' },
  ]);
  // Seeded as another phone would write them: highlighted for a moment, which the test waits out.
  await expect(row(page, 'bread')).toHaveAttribute('data-remote', 'true');
  await expect(row(page, 'bread')).not.toHaveAttribute('data-remote', 'true', { timeout: 4000 });
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByRole('menuitem', { name: 'New list' }).click();
  await page.getByTestId('field_list_name').fill('Costco');
  await page.getByTestId('button_save_list').click();
  await expect(page.getByTestId('grocery_list_switcher')).toHaveAccessibleName('List: Costco');
  await add(page, 'paper towels');
  await add(page, 'rice');

  // Another list's rows are not new (after v1, 2026-11-18, DESIGN 6.4): the tracker follows one list at a time.
  await recordHighlights(page);
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByRole('menuitem', { name: 'Groceries' }).click();
  await expect(row(page, 'milk')).toBeVisible();
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByRole('menuitem', { name: 'Costco' }).click();
  await expect(row(page, 'Rice')).toBeVisible();
  expect(await highlightedRows(page)).toEqual([]);

  // Another phone adding to the list shown is still highlighted.
  await seedGroceries(hid, uid, await listIdNamed(hid, 'Costco'), [{ id: 'eggs', name: 'eggs', category: 'dairy' }]);
  await expect(row(page, 'eggs')).toHaveAttribute('data-remote', 'true');
});

test("Groceries' title and Settings button sit where Pantry's do (owner, 2026-11-21)", async ({ page }) => {
  await groceriesOfNewHousehold(page);
  const title = page.locator('.sn-screen-header__title');
  const settings = page.locator('.sn-screen-header .sn-settings-button');
  const groceriesTitle = (await title.boundingBox())!;
  const groceriesSettings = (await settings.boundingBox())!;
  await tab(page, 'Pantry');
  await expect(title).toHaveText('Pantry');
  const pantryTitle = (await title.boundingBox())!;
  const pantrySettings = (await settings.boundingBox())!;
  expect(Math.abs(groceriesTitle.y + groceriesTitle.height - (pantryTitle.y + pantryTitle.height))).toBeLessThan(1);
  expect(Math.abs(groceriesSettings.y - pantrySettings.y)).toBeLessThan(1);
});

/** Firestore's listen channel: while it is blocked no listener hears from the server; writes still go. */
const LISTEN = /google\.firestore\.v1\.Firestore\/Listen\//;

test('an item added before the list has loaded is added once it has (after v1, 2026-12-05)', async ({ page }) => {
  // A phone with nothing of the household's lists: signed out (which clears this browser's copy) and in again, on
  // Pantry, the tab in the address.
  const email = uniqueEmail('Sam');
  const household = uniqueHouseholdName('Groceries');
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  const hid = await householdId(household);
  const items = `households/${hid}/groceryLists/${await defaultListId(hid)}/items`;
  await tab(page, 'Pantry');
  await page
    .getByRole('button', { name: /Open settings/ })
    .first()
    .click();
  await page.getByRole('button', { name: 'Sign out' }).click();
  await page.getByTestId('sign_out_confirm').click();
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password', { exact: true }).fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByTestId('screen_pantry')).toBeVisible();

  // No answer from the server yet, as right after a household is created, when its listeners wait for the creation to
  // reach the server (the CSP preview test's flake): Groceries is still loading.
  await page.route(LISTEN, (route) => route.abort('internetdisconnected'));
  await tab(page, 'Shop');
  await expect(page.getByTestId('screen_groceries').getByRole('progressbar')).toBeVisible();
  await page.getByTestId('grocery_quick_add').fill('Eggs');
  await page.getByTestId('grocery_quick_add').press('Enter');
  // Held, with the text still in the field; before, it was dropped and the field kept the text for nothing.
  await page.waitForTimeout(1_000);
  await expect(page.getByTestId('grocery_quick_add')).toHaveValue('Eggs');
  expect(await documentIds(items)).toEqual([]);

  // Added once the list and its items are here, once.
  await page.unroute(LISTEN);
  await expect(page.getByTestId('grocery_quick_add')).toHaveValue('', { timeout: 15_000 });
  await expect(row(page, 'Eggs')).toBeVisible();
  await expect.poll(() => documentIds(items)).toHaveLength(1);
});

test('In-Store Mode wavy progress and Store location geofence sheet', async ({ page }) => {
  await groceriesOfNewHousehold(page);
  await add(page, 'milk');
  await add(page, 'bread');
  await expect(row(page, 'Milk')).toBeVisible();

  // Toggle In-Store Mode on, check off one item, verify wavy progress banner, then leave.
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByTestId('grocery_in_store_toggle').click();
  const banner = page.getByTestId('grocery_in_store_banner');
  await expect(banner).toBeVisible();
  await expect(banner).toContainText('0 of 2 in cart');
  await row(page, 'Milk').getByRole('checkbox').click();
  await expect(banner).toContainText('1 of 2 in cart');
  await page.getByTestId('grocery_in_store_leave').click();
  await expect(banner).toHaveCount(0);

  // A list without a store offers Set store; its sheet has the address and radius controls.
  await page.getByTestId('grocery_set_store').click();
  const sheet = page.getByTestId('sheet_store_location');
  await expect(sheet).toBeVisible();
  await expect(sheet.getByTestId('store_use_current_location')).toBeVisible();
  await expect(sheet.getByTestId('store_radius_150')).toHaveAttribute('aria-checked', 'true');

  // Save needs a place and a name.
  await page.context().grantPermissions(['geolocation']);
  await page.context().setGeolocation({ latitude: 40, longitude: -74 });
  await sheet.getByTestId('store_use_current_location').click();
  await expect(sheet.getByTestId('store_location_coords')).toBeVisible();
  await expect(sheet.getByTestId('store_location_save')).toBeDisabled();
  await sheet.getByTestId('store_location_name').fill('Corner Market');
  await sheet.getByTestId('store_location_save').click();
  await expect(sheet).toHaveCount(0);

  // Read back from the server after a reload: the rules took the name.
  await page.waitForTimeout(500);
  await page.reload();
  await page.getByTestId('grocery_list_switcher').click();
  await page.getByTestId('grocery_store_location').click();
  await expect(sheet.getByTestId('store_location_name')).toHaveValue('Corner Market');
});
