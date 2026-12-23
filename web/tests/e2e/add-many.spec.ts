import { expect, test, type Page } from '@playwright/test';
import { createHousehold, openApp, signUp, uniqueEmail } from './support';

// "Add several items" (DESIGN 5.2, 5.3), with a microphone that says what each test tells it to.
const tab = (page: Page, name: string) => page.getByRole('navigation').getByRole('button', { name }).click();
const line = (page: Page, text: string) => page.getByTestId('many_line').filter({ hasText: text });
const status = (page: Page, text: string) => page.getByRole('status').filter({ hasText: text });

async function start(page: Page) {
  await page.addInitScript(() => {
    class Recognizer {
      onresult: ((e: unknown) => void) | null = null;
      onend: (() => void) | null = null;
      start() {
        const transcript = (window as unknown as { said: string }).said;
        setTimeout(() => {
          this.onresult?.({ results: [[{ transcript }]] });
          this.onend?.();
        }, 0);
      }
    }
    Object.assign(window, { SpeechRecognition: Recognizer, webkitSpeechRecognition: Recognizer });
  });
  await openApp(page);
  await signUp(page, 'Sam', uniqueEmail('Sam'));
  await createHousehold(page, `Many ${Date.now()}`);
}
const say = (page: Page, said: string) => page.evaluate((s) => Object.assign(window, { said: s }), said);

test.setTimeout(60_000);

test('a spoken sentence becomes a list to check, then goes on the list with one Undo', async ({ page }) => {
  await start(page);
  await tab(page, 'Shop');
  await expect(page.getByText('Your list is empty.', { exact: false })).toBeVisible();
  await say(page, 'so i would like to add to the list eggs, 2 breads, and, well I am not sure, maybe oil');
  await page.getByTestId('voice_input').click();

  const sheet = page.getByTestId('sheet_add_many');
  await expect(line(page, 'eggs').getByRole('checkbox')).toBeChecked();
  await expect(line(page, '2 breads').getByRole('checkbox')).toBeChecked();
  await expect(line(page, 'oil').getByRole('checkbox')).not.toBeChecked();
  await expect(line(page, 'oil')).toContainText('Not sure');

  // Saying more adds to it, and what was misheard can be changed.
  await say(page, 'um and some mill');
  await sheet.getByTestId('voice_input').click();
  await page.getByRole('button', { name: 'Change what mill is added as' }).click();
  await page.getByTestId('many_line_field').fill('milk');
  await page.getByRole('button', { name: 'Save' }).click();
  await page.getByTestId('add_many_confirm').click();

  await expect(status(page, 'Added 3 items to Groceries')).toBeVisible();
  const list = page.getByTestId('grocery_list');
  for (const name of ['Eggs', 'Breads', 'Milk']) await expect(list.getByText(name, { exact: true })).toBeVisible();
  await expect(list.getByText('Oil', { exact: true })).toHaveCount(0);
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(page.getByText('Your list is empty.', { exact: false })).toBeVisible();

  // One certain item only fills the field; several typed with commas open the sheet.
  await say(page, 'add milk please');
  await page.getByTestId('voice_input').click();
  await expect(page.getByTestId('grocery_quick_add')).toHaveValue('milk');
  await page.getByTestId('grocery_quick_add').press('Enter');
  await expect(list.getByText('Milk', { exact: true })).toBeVisible();
  await page.getByTestId('grocery_quick_add').fill('milk, rice');
  await page.getByTestId('grocery_quick_add').press('Enter');
  await expect(line(page, 'milk')).toContainText('Already on the list');
  await expect(line(page, 'milk').getByRole('checkbox')).not.toBeChecked();
  await page.getByTestId('add_many_confirm').click();
  await expect(status(page, 'Added 1 item to Groceries')).toBeVisible();
});

test('several items go straight into the pantry with their usual places and dates', async ({ page }) => {
  await start(page);
  await tab(page, 'Pantry');
  await page.getByRole('button', { name: 'Add your first item' }).click();
  await page.getByTestId('button_add_many').click();
  await say(page, 'two pounds of chicken spinach and rice');
  await page.getByTestId('sheet_add_many').getByTestId('voice_input').click();
  await expect(line(page, '2 lb chicken')).toContainText('2 lb · Fridge · expires ~');
  await expect(line(page, 'rice')).toContainText('1 · Pantry · No expiry date');
  await page.getByTestId('add_many_confirm').click();
  await expect(status(page, 'Added 3 items. Dates with ~ are estimates.')).toBeVisible();
  await expect(page.locator('main').getByText('Spinach', { exact: true }).first()).toBeVisible();
});
