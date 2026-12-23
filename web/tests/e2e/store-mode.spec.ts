// Store mode (DESIGN 20.15): only the phone's location starts and ends it.
import { expect, test, type Page } from '@playwright/test';
import {
  createHousehold,
  defaultListId,
  householdId,
  openApp,
  patchFields,
  seedGroceries,
  signUp,
  uidOf,
  uniqueEmail,
  uniqueHouseholdName,
} from './support';

test.setTimeout(60_000);

const HERE = { latitude: 40, longitude: -74 };
const HOME = { latitude: 40.1, longitude: -74 };
const header = (page: Page) => page.getByTestId('store_header');
const shot = (page: Page, name: string) =>
  expect(page).toHaveScreenshot(`${name}.png`, { animations: 'disabled', caret: 'hide' });

async function shopper(page: Page, dark = false) {
  const email = uniqueEmail('Sam');
  const household = uniqueHouseholdName('Store');
  await openApp(page, { dark });
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  const hid = await householdId(household);
  const listId = await defaultListId(hid);
  await seedGroceries(hid, await uidOf(email), listId, [
    { id: 'eggs', name: 'Eggs', quantity: 12, category: 'dairy' },
    { id: 'bread', name: 'Bread', category: 'bakery' },
    { id: 'milk', name: 'Milk', quantity: 2, category: 'dairy', checked: true },
  ]);
  return { hid, listId };
}

test('a store saved on the spot starts store mode, and leaving offers to unpack', async ({ page, context }) => {
  await shopper(page);
  await page.getByTestId('tab_groceries').click();
  await expect(page.getByTestId('grocery_to_buy')).toContainText('2');
  await expect(page.getByTestId('store_location_notice')).toHaveCount(0);

  // Save needs a place and a name.
  await context.grantPermissions(['geolocation']);
  await context.setGeolocation(HERE);
  await page.getByTestId('grocery_set_store').click();
  const sheet = page.getByTestId('sheet_store_location');
  await expect(sheet.getByTestId('store_radius_150')).toHaveAttribute('aria-checked', 'true');
  await sheet.getByTestId('store_use_current_location').click();
  await expect(sheet.getByTestId('store_location_coords')).toBeVisible();
  await expect(sheet.getByTestId('store_location_save')).toBeDisabled();
  await sheet.getByTestId('store_location_name').fill('Corner Market');
  await page.waitForTimeout(400); // the sheet's slide-in
  await shot(page, 'store_sheet_light');
  await sheet.getByTestId('store_location_save').click();
  await expect(sheet).toHaveCount(0);

  await expect(header(page)).toContainText('In store · Corner Market');
  await expect(header(page)).toContainText('1 of 3 in cart');
  await expect(page.getByTestId('grocery_list_switcher')).toHaveCount(0);

  // The other tabs work as always, and Shop's icon says what is left.
  await page.getByTestId('tab_pantry').click();
  await expect(page.getByTestId('tab_groceries')).toHaveAccessibleName('Shop, in store, 2 left');
  await page.waitForTimeout(500);

  // Read back from the server after a reload, then gone: the message has the way to unpack.
  await context.setGeolocation(HOME);
  await page.reload();
  await expect(page.getByText('You left Corner Market')).toBeVisible({ timeout: 15_000 });
  await expect(page.getByTestId('tab_groceries')).toHaveAccessibleName('Shop');
  await page.getByRole('button', { name: 'Unpack 1' }).click();
  await expect(page.getByTestId('sheet_add_to_pantry')).toBeVisible();
});

test('opened at a store the app opens on its list, and without a location Shop says so', async ({ page, context }) => {
  const { hid, listId } = await shopper(page);
  await patchFields(`households/${hid}/groceryLists/${listId}`, {
    storeLocation: {
      name: 'Corner Market',
      address: '',
      lat: 40,
      lng: -74,
      radiusMeters: 150,
      autoInStore: true,
      exitUnpack: true,
    },
    updatedAt: new Date(),
  });
  await page.getByTestId('tab_groceries').click();
  await expect(page.getByTestId('store_location_notice')).toContainText("Location is off, so store mode can't start");
  await expect(page.getByTestId('grocery_item_eggs')).toBeVisible();
  await shot(page, 'store_location_off_light');

  await context.grantPermissions(['geolocation']);
  await context.setGeolocation(HERE);
  await page.getByTestId('tab_home').click();
  await page.reload();
  await expect(header(page)).toContainText('In store · Corner Market', { timeout: 15_000 });
  await expect(page.getByText("You're at Corner Market")).toBeVisible();
  await expect(page.getByText("You're at Corner Market")).toHaveCount(0, { timeout: 10_000 });
  for (const dark of [false, true]) {
    await page.emulateMedia({ colorScheme: dark ? 'dark' : 'light' });
    await shot(page, `store_mode_${dark ? 'dark' : 'light'}`);
  }
  await page.getByTestId('tab_pantry').click();
  await expect(page.getByTestId('tab_groceries')).toContainText('2');
  await shot(page, 'store_tab_dark');
});
