// Settings on an iPhone (DESIGN 5.6, 13.4, 18.8 W6a), against the emulators: appearance and units, export, Clear
// household data, About.
import { readFile } from 'node:fs/promises';
import { expect, test, type Page } from '@playwright/test';
import {
  createHousehold,
  defaultListId,
  householdId,
  inDays,
  openApp,
  PASSWORD,
  seedActivity,
  seedGroceries,
  seedPantry,
  signUp,
  uidOf,
  uniqueEmail,
} from './support';

test.setTimeout(60_000);

const tab = (page: Page, name: string) => page.getByRole('navigation').getByRole('button', { name }).click();
const openSettings = (page: Page) =>
  page
    .getByRole('button', { name: /Open settings/ })
    .first()
    .click();
const status = (page: Page, text: string) => page.getByRole('status').filter({ hasText: text });

test('a pushed screen: its title large in the page, then in the bar once it scrolls away (DESIGN 20.6)', async ({
  page,
}) => {
  await openApp(page);
  await signUp(page, 'Sam');
  await createHousehold(page, `Bars ${Date.now()}`);
  await openSettings(page);
  const heading = page.getByRole('heading', { name: 'Settings', exact: true });
  const inBar = page.getByTestId('bar_title');
  await expect(heading).toBeInViewport();
  await expect(inBar).toBeHidden();
  await page.getByTestId('screen_settings').evaluate((el) => el.scrollTo(0, el.scrollHeight));
  await expect(inBar).toBeVisible();
  await expect(inBar).toHaveText('Settings');
  // Back stays reachable, and the screen still has one heading of that name.
  await expect(page.getByRole('button', { name: 'Back' })).toBeInViewport();
  await expect(heading).toHaveCount(1);
});

test('theme, colors and units: chosen in Settings, kept after the app opens again', async ({ page }) => {
  await openApp(page);
  await signUp(page, 'Sam');
  await createHousehold(page, `Looks ${Date.now()}`);
  await openSettings(page);
  const root = page.locator('html');
  await expect(root).toHaveAttribute('data-mode', 'light');
  // The 2026-11 look (DESIGN 19.12): the account card with the initial, the rows as one button each with both lines,
  // and the groups' headings.
  await expect(page.getByTestId('card_account')).toContainText('Sam');
  await expect(page.getByTestId('card_account')).toContainText('Owner');
  await expect(page.getByTestId('row_household')).toHaveRole('button');
  await expect(page.getByTestId('row_household')).toHaveAccessibleName(/^Household Looks/);
  for (const heading of ['Settings', 'Smart automations', 'Appearance', 'Data']) {
    await expect(page.getByRole('heading', { name: heading, exact: true })).toBeVisible();
  }
  const quietSwitch = page.getByTestId('row_auto_quiet_best_before').getByRole('switch');
  await expect(quietSwitch).not.toBeChecked();
  await quietSwitch.click();
  await expect(quietSwitch).toBeChecked();

  const appearance = page.getByTestId('card_appearance');
  await appearance.getByRole('radio', { name: 'Dark' }).click();
  await expect(root).toHaveAttribute('data-mode', 'dark');
  const green = await root.evaluate((el) => el.style.getPropertyValue('--md-sys-color-primary'));
  await appearance.getByRole('radio', { name: 'Fiery Palette' }).click();
  await expect(appearance.getByRole('radio', { name: 'Fiery Palette' })).toHaveAttribute('aria-checked', 'true');
  await expect(root).not.toHaveAttribute('style', new RegExp(`--md-sys-color-primary: ${green}`));
  await appearance.getByRole('radio', { name: 'Metric' }).click();
  await expect(appearance.getByRole('radio', { name: 'Metric' })).toHaveAttribute('aria-checked', 'true');

  await page.reload();
  await expect(root).toHaveAttribute('data-mode', 'dark');
  // Reloading on /settings preserves the Settings screen (sub-route URL routing).
  await expect(page.getByTestId('screen_settings')).toBeVisible();
  await expect(appearance.getByRole('radio', { name: 'Fiery Palette' })).toHaveAttribute('aria-checked', 'true');
  // Units are on the profile, so every phone of the user has them.
  await expect(appearance.getByRole('radio', { name: 'Metric' })).toHaveAttribute('aria-checked', 'true');
  await appearance.getByRole('radio', { name: 'System' }).click();
  await expect(root).toHaveAttribute('data-mode', 'light');
});

test('export downloads the household as JSON, then the owner clears its data with the password', async ({ page }) => {
  const email = uniqueEmail('Sam');
  const household = `Clear ${Date.now()}`;
  await openApp(page);
  await signUp(page, 'Sam', email);
  await createHousehold(page, household);
  const hid = await householdId(household);
  const uid = await uidOf(email);
  await seedPantry(hid, uid, [{ id: 'milk', name: 'Milk', expiry: inDays(3) }]);
  await seedGroceries(hid, uid, await defaultListId(hid), [{ id: 'bread', name: 'Bread' }]);
  await seedActivity(hid, uid, 'Sam', { type: 'stock_added', name: 'Milk' });
  await tab(page, 'Pantry');
  await expect(page.getByTestId('pantry_list')).toContainText('Milk');

  await openSettings(page);
  const downloading = page.waitForEvent('download');
  await page.getByTestId('button_export').click();
  const download = await downloading;
  expect(download.suggestedFilename()).toMatch(/^spoilnot-export-\d{4}-\d{2}-\d{2}\.json$/);
  const json = JSON.parse(await readFile((await download.path())!, 'utf8'));
  expect(json).toMatchObject({ format: 'spoilnot-export', formatVersion: 1, appVersion: 'web dev' });
  expect(json.household.name).toBe(household);
  expect(json.products.map((p: { name: string }) => p.name)).toEqual(['Milk']);
  expect(json.groceryLists[0].items.map((i: { name: string }) => i.name)).toEqual(['Bread']);
  // After v1 (2026-11-11): the person's own profile and the activity log.
  expect(json.profile).toMatchObject({ id: uid, displayName: 'Sam' });
  expect(json.activity.map((a: { type: string }) => a.type)).toContain('stock_added');
  await expect(status(page, 'Export saved')).toBeVisible();

  // Offline it reads nothing from the phone's copy: "You're offline", and no file.
  let downloads = 0;
  page.on('download', () => downloads++);
  await page.context().setOffline(true);
  await page.getByTestId('button_export').click();
  await expect(status(page, "You're offline")).toBeVisible();
  await page.context().setOffline(false);
  expect(downloads).toBe(0);

  // Are you sure, then the password: a wrong one is refused.
  await page.getByTestId('button_clear_household').click();
  await expect(page.getByRole('dialog')).toContainText(`Everything in ${household} is deleted`);
  await page.getByTestId('clear_household_yes').click();
  await page.getByLabel('Password', { exact: true }).fill('not-the-password');
  await page.getByTestId('clear_household_confirm').click();
  await expect(page.getByRole('dialog')).toContainText(/password/i);
  await expect(page.getByRole('dialog').getByRole('status')).not.toBeEmpty();
  await page.getByLabel('Password', { exact: true }).fill(PASSWORD);
  await page.getByTestId('clear_household_confirm').click();
  await expect(status(page, 'Household data cleared')).toBeVisible();
  await expect(page.getByRole('dialog')).toHaveCount(0);

  // Everything is gone for every member; the household stays, and Recent activity starts from the reset.
  await page.getByRole('button', { name: 'Back' }).click();
  await tab(page, 'Pantry');
  await expect(page.getByTestId('button_add_first_item')).toBeVisible();
  await tab(page, 'Shop');
  await expect(page.getByTestId('screen_groceries')).not.toContainText('Bread');
  await tab(page, 'Home');
  await expect(page.getByTestId('card_home_activity')).toContainText("You cleared the household's data");
});

test('Settings opens Your kitchen, and Sign out asks first', async ({ page }) => {
  await openApp(page);
  await signUp(page, 'Sam');
  await createHousehold(page, `Kitchen ${Date.now()}`);
  await openSettings(page);
  await page.getByTestId('row_kitchen').click();
  await expect(page.getByTestId('screen_insights')).toBeVisible();
  await page.getByRole('button', { name: 'Back' }).click();

  await page.getByRole('button', { name: 'Sign out' }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog).toContainText('Sign out?');
  await dialog.getByRole('button', { name: 'Cancel' }).click();
  await expect(page.getByTestId('screen_settings')).toBeVisible();
  await page.getByRole('button', { name: 'Sign out' }).click();
  await page.getByTestId('sign_out_confirm').click();
  await expect(page.getByTestId('screen_welcome')).toBeVisible();
});

test('About shows the build, the privacy summary and the open source licenses', async ({ page }) => {
  await openApp(page);
  await signUp(page, 'Sam');
  await createHousehold(page, `About ${Date.now()}`);
  await openSettings(page);
  await page.getByTestId('row_about').click();
  await expect(page.getByTestId('about_version')).toHaveText('Spoil Not for iPhone');
  await expect(page.getByTestId('about_build')).toHaveText('Build 4 (dev)');
  await expect(page.getByTestId('screen_about')).toContainText('no crash reports');
  const react = page.getByTestId('licenses').getByRole('button', { name: /^react 19/ });
  await expect(react).toContainText('MIT');
  await react.click();
  await expect(page.getByRole('dialog')).toContainText('Permission is hereby granted');
  await page.getByRole('dialog').getByRole('button', { name: 'OK' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  // Going back from About and Settings returns cleanly to Home.
  await page.getByRole('button', { name: 'Back' }).click();
  await page.getByRole('button', { name: 'Back' }).click();
  await expect(page.getByTestId('screen_home')).toBeVisible();
});
