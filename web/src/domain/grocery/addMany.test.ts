import { expect, test } from 'vitest';
import { AddMany, lineKey, type ManyLine } from './addMany';

const texts = (lines: ManyLine[]) => lines.map((l) => l.text);

test('commas and lines are several items', () => {
  expect(AddMany.isMany('milk, eggs')).toBe(true);
  expect(AddMany.isMany('milk\neggs')).toBe(true);
  expect(AddMany.isMany('1,5 kg rice')).toBe(false);
  expect(AddMany.isMany('mac and cheese')).toBe(false);
});

test('typed items keep their words and split at "and"', () => {
  expect(texts(AddMany.typed('Milk chocolate, 2 lb Chicken, eggs and bread', []))).toEqual([
    'Milk chocolate',
    '2 lb Chicken',
    'eggs',
    'bread',
  ]);
  expect(texts(AddMany.typed('Rice and peas, milk', ['rice and peas']))).toEqual(['Rice and peas', 'milk']);
  expect(texts(AddMany.typed('milk and eggs', []))).toEqual(['milk', 'eggs']);
});

test('spoken items become lines the quick add reads', () => {
  const lines = AddMany.spoken('half a pound of ham and maybe 2% milk', []);
  expect(lines).toEqual([
    { text: '0.5 lb ham', unsure: false },
    { text: '2% milk', unsure: true },
  ]);
  expect(lines.map(lineKey)).toEqual(['ham', '2% milk']);
});

test('saying more adds new items and new amounts', () => {
  const lines = AddMany.spoken('milk and eggs', []);
  expect(texts(AddMany.merge(lines, AddMany.spoken('two milks bread and eggs', [])))).toEqual([
    'milk',
    'eggs',
    '2 milks',
    'bread',
  ]);
  expect(texts(AddMany.merge(lines, AddMany.spoken('three milk', [])))).toEqual(['3 milk', 'eggs']);
});
