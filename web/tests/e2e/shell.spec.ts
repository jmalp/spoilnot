// The app shell in WebKit on an iPhone (DESIGN 18.8, W0): five tabs with their own stacks, Settings from the
// avatar and Back. Screenshots are in screens.spec.ts.
import { expect, test } from '@playwright/test';
import { closeOtherPhones, memberWithHousehold } from './support';

test.afterEach(closeOtherPhones);

const tabs = ['Home', 'Pantry', 'Plan', 'Recipes', 'Shop'];

test('five tabs in the Android order; each tab opens its screen and Back returns to Home', async ({ browser }) => {
  const page = await memberWithHousehold(browser, 'Sam');
  const nav = page.getByRole('navigation');
  for (const [i, name] of tabs.entries()) await expect(nav.getByRole('button').nth(i)).toHaveText(name);
  await expect(nav.getByRole('button', { name: 'Home' })).toHaveAttribute('aria-current', 'page');

  await nav.getByRole('button', { name: 'Pantry' }).click();
  await expect(page.getByRole('heading', { name: 'Pantry' })).toBeVisible();
  await expect(page).toHaveURL(/\/pantry$/);
  await expect(nav.getByRole('button', { name: 'Pantry' })).toHaveAttribute('aria-current', 'page');

  // Settings opens on top of the tab; Back closes it, then returns to Home (TabNavigator).
  await page.getByRole('button', { name: 'Open settings' }).click();
  await expect(page.getByRole('heading', { name: 'Settings' })).toBeVisible();
  await page.goBack();
  await expect(page.getByRole('heading', { name: 'Pantry' })).toBeVisible();
  await page.goBack();
  await expect(page.getByRole('heading', { name: 'Home', exact: true })).toBeVisible();
});

test('the in-app back button and a link to a tab', async ({ browser }) => {
  const page = await memberWithHousehold(browser, 'Sam');
  await page.goto('/plan');
  await expect(page.getByRole('heading', { name: 'Plan' })).toBeVisible();
  await page.getByRole('button', { name: 'Open settings' }).click();
  await page.getByRole('button', { name: 'Back' }).click();
  await expect(page.getByRole('heading', { name: 'Plan' })).toBeVisible();
});

test('every tab has its name as a heading', async ({ browser }) => {
  const page = await memberWithHousehold(browser, 'Sam');
  for (const name of tabs) {
    await page.getByRole('navigation').getByRole('button', { name }).click();
    await expect(page.getByRole('heading', { level: 1, name, exact: true })).toBeVisible();
  }
});

test("Home's add menu closes with X, Escape and a tap outside", async ({ browser }) => {
  const page = await memberWithHousehold(browser, 'Sam');
  const button = page.getByTestId('fab_home_add');
  const choice = page.getByTestId('home_add_meal');
  const closers = [
    () => button.click(),
    () => page.keyboard.press('Escape'),
    () => page.getByTestId('fab_menu_outside').click({ position: { x: 20, y: 200 } }),
  ];
  for (const close of closers) {
    await expect(button).toHaveAccessibleName('Add');
    await button.click();
    await expect(choice).toBeVisible();
    await expect(button).toHaveAccessibleName('Close');
    await close();
    await expect(choice).toHaveCount(0);
  }
});

test("each choice in Home's add menu goes where it says", async ({ browser }) => {
  const page = await memberWithHousehold(browser, 'Sam');
  const choose = async (choice: string) => {
    await page.goto('/home');
    await page.getByTestId('fab_home_add').click();
    await page.getByTestId(choice).click();
  };

  await choose('home_add_pantry_item');
  await expect(page.getByTestId('sheet_add_item')).toBeVisible();

  await choose('home_add_grocery_item');
  await expect(page.getByTestId('screen_groceries')).toBeVisible();
  await expect(page.getByTestId('grocery_quick_add')).toBeFocused();

  await choose('home_add_recipe');
  await expect(page.getByTestId('screen_recipes')).toBeVisible();
  await expect(page.getByTestId('button_create_recipe')).toBeVisible(); // An empty box has the ways on the page.

  await choose('home_add_meal');
  await expect(page.getByTestId('screen_plan')).toBeVisible();
  await expect(page.getByTestId('sheet_add_meal')).toBeVisible();
});

test('the keyboard covers the tab bar, and the screen ends above it', async ({ browser }) => {
  const page = await memberWithHousehold(browser, 'Sam');
  await page.getByRole('navigation').getByRole('button', { name: 'Shop' }).click();
  // The emulated iPhone has no on-screen keyboard: shrink the visual viewport as one does.
  const setKeyboard = (px: number) =>
    page.evaluate((covered) => {
      const viewport = window.visualViewport!;
      Object.defineProperty(viewport, 'height', { configurable: true, value: window.innerHeight - covered });
      viewport.dispatchEvent(new Event('resize'));
    }, px);
  const screen = page.getByTestId('screen_groceries');
  const viewportHeight = await page.evaluate(() => window.innerHeight);
  await setKeyboard(336);
  await expect(page.getByRole('navigation')).toBeHidden();
  await expect
    .poll(async () => {
      const box = (await screen.boundingBox())!;
      return Math.round(box.y + box.height);
    })
    .toBe(viewportHeight - 336);
  await setKeyboard(0);
  await expect(page.getByRole('navigation')).toBeVisible();
});
