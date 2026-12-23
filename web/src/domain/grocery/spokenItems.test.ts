import { readFileSync } from 'node:fs';
import { expect, test } from 'vitest';
import { spokenItems, type SpokenItem } from './spokenItems';

const show = (i: SpokenItem) =>
  (i.unsure ? '?' : '') + [i.quantity, i.unit, i.name.toLowerCase()].filter((p) => p !== null).join(' ');

const phrases = readFileSync('../app/src/test/resources/spoken-items.txt', 'utf8')
  .split('\n')
  .filter((l) => l.trim() !== '' && !l.startsWith('#'))
  .map((l) => l.split('=>').map((p) => p.trim()) as [string, string]);

test.each(phrases)('"%s" is %s', (said, expected) => {
  expect(spokenItems(said).map(show).join(' | ')).toBe(expected);
});

test("the household's own names are not cut", () => {
  expect(spokenItems('rice milk eggs', ['Rice milk']).map((i) => i.name)).toEqual(['rice milk', 'eggs']);
});
