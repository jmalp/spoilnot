import { describe, expect, it } from 'vitest';
import type { Member } from '../household';
import type { GroceryList } from './models';
import { shoppersAt, type StoreVisitors } from './shoppers';
import type { StoreStay } from './storeMode';

const NOW = Date.parse('2026-12-23T15:00:00Z');
const list = (id: string, name: string, storeName?: string): GroceryList => ({
  id,
  name,
  isDefault: false,
  aisleOrder: [],
  ...(storeName && {
    storeLocation: {
      name: storeName,
      address: '',
      lat: 1,
      lng: 1,
      radiusMeters: 150,
      autoInStore: true,
      exitUnpack: true,
    },
  }),
});
const LISTS = [list('g', 'Groceries', 'Corner Market'), list('c', 'Costco')];
const member = (name: string, listId?: string, minutesAgo = 5): Member => ({
  uid: name.toLowerCase(),
  displayName: name,
  role: 'member',
  joinedAt: null,
  ...(listId && { atStore: { listId, since: new Date(NOW - minutesAgo * 60_000) } }),
});
const HERE: StoreStay = { listId: 'g', storeName: 'Corner Market', enteredAt: NOW, seenAt: NOW };
const at = (members: Member[], stay: StoreStay | null = null, lists = LISTS) =>
  shoppersAt(members, lists, 'sam', stay, NOW).map((s: StoreVisitors) => [s.storeName, s.you, s.others]);

describe('shoppersAt (ShoppersTest in the app)', () => {
  it('is empty with nobody at a store', () => expect(at([member('Sam'), member('Jordan')])).toEqual([]));

  it('puts everyone at one store in one row, by name', () => {
    const names = ['Taylor', 'alex', 'Jordan', 'Robin', 'Casey'];
    expect(at(names.map((n) => member(n, 'c')))).toEqual([
      ['Costco', false, ['alex', 'Casey', 'Jordan', 'Robin', 'Taylor']],
    ]);
  });

  it('has your store first, then by the store name', () => {
    const lists = [...LISTS, list('b', 'Bakery')];
    expect(at([member('Jordan', 'c'), member('Taylor', 'b')], HERE, lists)).toEqual([
      ['Corner Market', true, []],
      ['Bakery', false, ['Taylor']],
      ['Costco', false, ['Jordan']],
    ]);
  });

  it('has you and someone else in one row', () =>
    expect(at([member('Jordan', 'g')], HERE)).toEqual([['Corner Market', true, ['Jordan']]]));

  it('leaves out your own visit in the data, an old one and a deleted list', () => {
    expect(at([member('Sam', 'c')])).toEqual([]);
    expect(at([member('Jordan', 'c', 119)])).toHaveLength(1);
    expect(at([member('Jordan', 'c', 121)])).toEqual([]);
    expect(at([member('Jordan', 'gone')])).toEqual([]);
  });
});
