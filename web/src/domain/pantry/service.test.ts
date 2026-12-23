// Ported from PantryServiceTest.
import { EMPTY } from 'rxjs';
import { AppError } from '../../core/errors';
import { beforeEach, describe, expect, it } from 'vitest';
import type { StatsChange } from '../insights/stats';
import { addDays } from '../time';
import type { HouseholdChange, HouseholdWriter } from '../write';
import { batch, FIXED_CLOCK, product, TODAY } from './fixtures';
import { itemEditOf, rebaseEdit } from './edit-watch';
import {
  batchEditOf,
  type PantryChange,
  type PantryData,
  type Product,
  type QuantityUnit,
  type StockBatch,
} from './models';
import { PantryService, type ItemEdit, type ProductEdit, type StockDraft } from './service';

class RecordingWriter implements HouseholdWriter {
  last: HouseholdChange[] = [];
  private next = 0;
  readonly errors$ = EMPTY;
  newId = () => `id${this.next++}`;
  apply = async (_h: string, _a: unknown, changes: HouseholdChange[]) => {
    this.last = changes;
  };
}

const actor = { uid: 'u1', name: 'Sam' };
const MONTH = '2026-10';
const data = (products: Product[] = [], batches: StockBatch[] = []): PantryData => ({
  products,
  batches,
  fromCache: false,
});
const draft = ({
  name = 'Milk',
  quantity = 1,
  inDays = 7 as number | null,
  location = 'fridge' as const as StockDraft['location'],
  unit = 'pcs' as QuantityUnit,
  min = null as number | null,
} = {}): StockDraft => ({
  name,
  quantity,
  unit,
  expiryDate: inDays === null ? null : addDays(TODAY, inDays),
  dateType: 'use_by',
  location,
  category: 'dairy',
  minQuantity: min,
  autoAddToGrocery: true,
  buyQuantity: null,
});
const ofType = <T extends PantryChange['type']>(changes: HouseholdChange[], type: T) =>
  changes.filter((c): c is Extract<PantryChange, { type: T }> => c.type === type);

describe('PantryService', () => {
  let repo: RecordingWriter;
  let service: PantryService;
  beforeEach(() => {
    repo = new RecordingWriter();
    service = new PantryService(repo, FIXED_CLOCK);
  });

  it('opening a whole batch shortens its date, remembers the days and undoes', async () => {
    const undo = await service.markOpened('h', actor, batch('m1', 'milk', { inDays: 20 }), 1, 5, product('milk'));
    expect(repo.last).toEqual([
      { type: 'pantry.markOpened', batchId: 'm1', openedOn: TODAY, expiryDate: addDays(TODAY, 5) },
      { type: 'pantry.setOpenedShelfLife', productId: 'milk', days: 5 },
    ]);
    expect(undo.changes).toEqual([
      { type: 'pantry.markOpened', batchId: 'm1', openedOn: null, expiryDate: addDays(TODAY, 20) },
    ]);
  });

  it('opening never moves the date later, and a remembered number of days is not written again', async () => {
    const milk = { ...product('milk'), openedShelfLifeDays: 7 };
    await service.markOpened('h', actor, batch('m1', 'milk', { inDays: 2 }), 1, 7, milk);
    expect(repo.last).toEqual([
      { type: 'pantry.markOpened', batchId: 'm1', openedOn: TODAY, expiryDate: addDays(TODAY, 2) },
    ]);
    await service.markOpened('h', actor, batch('m2', 'milk', { inDays: null }), 1, 7, milk);
    expect(repo.last).toEqual([
      { type: 'pantry.markOpened', batchId: 'm2', openedOn: TODAY, expiryDate: addDays(TODAY, 7) },
    ]);
  });

  it('opening some of a batch in pieces moves them to their own batch', async () => {
    const undo = await service.markOpened('h', actor, batch('y1', 'yogurt', { quantity: 6, inDays: 14 }), 1, 3, null);
    const part = ofType(repo.last, 'pantry.createBatch')[0]!.batch;
    expect(repo.last[0]).toEqual({ type: 'pantry.addToBatch', batchId: 'y1', delta: -1 });
    expect([part.quantity, part.openedOn, part.expiryDate]).toEqual([1, TODAY, addDays(TODAY, 3)]);
    expect(undo.changes).toEqual([
      { type: 'pantry.deleteBatch', batchId: part.id },
      { type: 'pantry.addToBatch', batchId: 'y1', delta: 1 },
    ]);
  });

  it('new stock is not added to an opened batch', async () => {
    const opened = { ...batch('m1', 'milk', { inDays: 7 }), openedOn: TODAY };
    await service.add('h', actor, draft({ inDays: 7 }), data([product('milk')], [opened]));
    expect(ofType(repo.last, 'pantry.createBatch')).toHaveLength(1);
    expect(ofType(repo.last, 'pantry.addToBatch')).toHaveLength(0);
  });

  it('using takes the batch that expires first, uses up whole batches and undoes everything', async () => {
    const soon = batch('e1', 'egg', { quantity: 2, inDays: 2 });
    const later = batch('e2', 'egg', { quantity: 6, inDays: 9 });
    const noDate = batch('e3', 'egg', { inDays: null });
    const extra: PantryChange = { type: 'pantry.deleteEvent', eventId: 'x' };
    const undo = await service.use(
      'h',
      actor,
      new Map([['egg', 5]]),
      data([product('egg')], [later, noDate, soon]),
      [extra],
      [extra],
    );
    expect(repo.last).toEqual([
      { type: 'pantry.deleteBatch', batchId: 'e1' },
      { type: 'stats.countUsedUp', month: MONTH, counter: MONTH, delta: 1, rescued: true } satisfies StatsChange,
      { type: 'pantry.countRescued', productId: 'egg', delta: 1 },
      { type: 'pantry.addToBatch', batchId: 'e2', delta: -3 },
      extra,
    ]);
    expect(undo!.changes).toEqual([
      { type: 'pantry.restoreBatch', batch: soon },
      { type: 'stats.countUsedUp', month: MONTH, counter: MONTH, delta: -1, rescued: true },
      { type: 'pantry.countRescued', productId: 'egg', delta: -1 },
      { type: 'pantry.addToBatch', batchId: 'e2', delta: 3 },
      extra,
    ]);
  });

  it('using more than there is takes it all, and nothing to take writes nothing', async () => {
    await service.use('h', actor, new Map([['milk', 3]]), data([product('milk')], [batch('m1', 'milk')]));
    expect(repo.last[0]).toEqual({ type: 'pantry.deleteBatch', batchId: 'm1' });
    const before = repo.last;
    expect(await service.use('h', actor, new Map([['milk', 1]]), data([product('milk')]))).toBeNull();
    expect(repo.last).toBe(before);
  });

  it("each add remembers its amount on the product, in the product's unit only", async () => {
    await service.add('h', actor, draft({ name: 'Onions', quantity: 3, unit: 'lb' }), data());
    expect(ofType(repo.last, 'pantry.createProduct')[0]!.product.lastAddedQuantity).toBe(3);
    const onions = { ...product('onions', { name: 'Onions', unit: 'lb' }), lastAddedQuantity: 3 };
    await service.add('h', actor, draft({ name: 'Onions', quantity: 2, unit: 'lb' }), data([onions]));
    expect(ofType(repo.last, 'pantry.updateProduct')[0]!.product.lastAddedQuantity).toBe(2);
    // With stock the unit stays pounds, so an amount in pieces is not remembered.
    await service.add('h', actor, draft({ name: 'Onions', quantity: 5 }), data([onions], [batch('o1', 'onions')]));
    const updated = ofType(repo.last, 'pantry.updateProduct')[0]?.product ?? onions;
    expect(updated.lastAddedQuantity).toBe(3);
  });

  it('a new name creates a product, a batch and an added event', async () => {
    const result = await service.add('h', actor, draft({ name: '  Greek   yogurt ' }), data());
    const created = ofType(repo.last, 'pantry.createProduct')[0]!.product;
    expect([
      created.name,
      created.nameKey,
      created.recentShelfLifeDays,
      created.typicalShelfLifeDays,
      created.restockArmed,
    ]).toEqual(['Greek Yogurt', 'greek yogurt', [7], 7, true]);
    const newBatch = ofType(repo.last, 'pantry.createBatch')[0]!.batch;
    expect(newBatch.productId).toBe(created.id);
    expect(repo.last[2]!.type).toBe('pantry.logEvent');
    expect(result.merged).toBe(false);
  });

  it('the same name in any case reuses the product', async () => {
    await service.add('h', actor, draft({ name: 'MILK', inDays: 9 }), data([product('milk', { recent: [5] })]));
    const update = ofType(repo.last, 'pantry.updateProduct')[0]!.product;
    expect([update.id, update.recentShelfLifeDays, update.typicalShelfLifeDays]).toEqual(['milk', [5, 9], 7]);
    expect(ofType(repo.last, 'pantry.createProduct')).toHaveLength(0);
  });

  it('same product, date and location increments instead of duplicating', async () => {
    const result = await service.add(
      'h',
      actor,
      draft({ quantity: 3 }),
      data([product('milk')], [batch('m1', 'milk', { quantity: 2, inDays: 7 })]),
    );
    expect(ofType(repo.last, 'pantry.addToBatch')).toEqual([{ type: 'pantry.addToBatch', batchId: 'm1', delta: 3 }]);
    expect([result.merged, result.batchId]).toEqual([true, 'm1']);
  });

  it('a different date or location is a new batch', async () => {
    const existing = batch('m1', 'milk', { inDays: 7 });
    await service.add('h', actor, draft({ inDays: 8 }), data([product('milk')], [existing]));
    expect(ofType(repo.last, 'pantry.createBatch')).toHaveLength(1);
    await service.add('h', actor, draft({ location: 'freezer' }), data([product('milk')], [existing]));
    expect(ofType(repo.last, 'pantry.createBatch')).toHaveLength(1);
  });

  it('the unit stays fixed while the product has stock', async () => {
    await service.add('h', actor, draft({ unit: 'l', inDays: 8 }), data([product('milk')], [batch('m1', 'milk')]));
    expect(ofType(repo.last, 'pantry.createBatch')[0]!.batch.unit).toBe('pcs');
    await service.add('h', actor, draft({ unit: 'l' }), data([product('milk')]));
    expect(ofType(repo.last, 'pantry.createBatch')[0]!.batch.unit).toBe('l');
  });

  it('minus one at one is an increment that counts the purchase used, and undo takes both back', async () => {
    // SYNC-04: never a tombstone, so another member's addition meanwhile is kept; a phone that sees 0 on the server
    // removes the batch (invariant 1), and Undo also brings it back from there.
    const b = batch('m1', 'milk');
    const undo = await service.adjust('h', actor, b, -1);
    expect(repo.last).toEqual([
      { type: 'pantry.addToBatch', batchId: 'm1', delta: -1 },
      { type: 'stats.countUsedUp', month: MONTH, counter: MONTH, delta: 1 },
    ]);
    await service.undo('h', actor, undo!);
    expect(repo.last).toEqual([
      { type: 'pantry.addToBatch', batchId: 'm1', delta: 1, revive: true },
      { type: 'stats.countUsedUp', month: MONTH, counter: MONTH, delta: -1 },
    ]);
  });

  it('minus one on less than one takes what is left, so the copy reaches 0 and not below', async () => {
    const undo = await service.adjust('h', actor, batch('r1', 'rice', { quantity: 0.25 }), -1);
    expect(repo.last[0]).toEqual({ type: 'pantry.addToBatch', batchId: 'r1', delta: -0.25 });
    expect(undo!.changes[0]).toEqual({ type: 'pantry.addToBatch', batchId: 'r1', delta: 0.25, revive: true });
  });

  it('plus and minus one use increments', async () => {
    expect(await service.adjust('h', actor, batch('m1', 'milk', { quantity: 2 }), -1)).toBeNull();
    expect(repo.last).toEqual([{ type: 'pantry.addToBatch', batchId: 'm1', delta: -1 }]);
    await service.adjust('h', actor, batch('m1', 'milk', { quantity: 2 }), 1);
    expect(repo.last).toEqual([{ type: 'pantry.addToBatch', batchId: 'm1', delta: 1 }]);
  });

  it('throw away deletes, logs the reason, and undo reverses both', async () => {
    const b = batch('m1', 'milk', { quantity: 2 });
    const undo = await service.throwAway('h', actor, b, 'spoiled');
    const event = ofType(repo.last, 'pantry.logEvent')[0]!;
    expect(repo.last[0]).toEqual({ type: 'pantry.deleteBatch', batchId: 'm1' });
    expect([event.eventType, event.reason, event.quantity]).toEqual(['discarded', 'spoiled', 2]);
    const counted: StatsChange = {
      type: 'stats.countThrownAway',
      month: MONTH,
      counter: MONTH,
      day: 12,
      reason: 'spoiled',
      category: 'dairy',
      date: '2026-10-12',
      delta: 1,
    };
    expect(repo.last[2]).toEqual(counted);
    expect(repo.last[3]).toEqual({ type: 'pantry.countThrown', productId: 'milk', delta: 1, on: TODAY });
    expect(undo.changes).toEqual([
      { type: 'pantry.restoreBatch', batch: b },
      { type: 'pantry.deleteEvent', eventId: event.eventId },
      { ...counted, delta: -1 },
      { type: 'pantry.countThrown', productId: 'milk', delta: -1, on: TODAY },
    ]);
  });

  it('throwing away several is one plan, counted per batch category, and one undo', async () => {
    const a = batch('m1', 'milk', { inDays: -1 });
    const b = batch('y1', 'yogurt', { inDays: -3 });
    const undo = await service.throwAwayAll('h', actor, [a, b], 'expired');
    expect(ofType(repo.last, 'pantry.deleteBatch').map((c) => c.batchId)).toEqual(['m1', 'y1']);
    expect(ofType(repo.last, 'pantry.logEvent').filter((e) => e.reason === 'expired')).toHaveLength(2);
    expect(repo.last.filter((c) => c.type === 'stats.countThrownAway')).toHaveLength(2);
    expect(ofType(repo.last, 'pantry.countThrown')).toEqual([
      { type: 'pantry.countThrown', productId: 'milk', delta: 1, on: TODAY },
      { type: 'pantry.countThrown', productId: 'yogurt', delta: 1, on: TODAY },
    ]);
    expect(ofType(undo!.changes, 'pantry.restoreBatch').map((c) => c.batch)).toEqual([a, b]);
    expect(undo!.changes.filter((c) => c.type === 'stats.countThrownAway')).toHaveLength(2);
    expect(await service.throwAwayAll('h', actor, [], 'expired')).toBeNull();
  });

  it('editing to zero takes what the window opened with, moving sets the location only', async () => {
    const b = batch('m1', 'milk', { quantity: 2 });
    const base = { batch: b, product: null };
    const undo = await service.editItem('h', actor, base, { ...itemEditOf(base), quantity: 0 }, data([], [b]));
    expect(repo.last).toEqual([
      { type: 'pantry.addToBatch', batchId: 'm1', delta: -2 },
      { type: 'stats.countUsedUp', month: MONTH, counter: MONTH, delta: 1 },
    ]);
    expect(undo!.changes).toEqual([
      { type: 'pantry.addToBatch', batchId: 'm1', delta: 2, revive: true },
      { type: 'stats.countUsedUp', month: MONTH, counter: MONTH, delta: -1 },
    ]);
    await service.move('h', actor, b, 'freezer');
    const move = ofType(repo.last, 'pantry.updateBatch')[0]!;
    expect(move.before).toEqual(batchEditOf(b));
    expect(move.after).toEqual({ ...batchEditOf(b), location: 'freezer' });
    repo.last = [];
    await service.move('h', actor, b, b.location);
    expect(repo.last).toEqual([]);
  });

  it("Always have this is saved on the product, and a review keeps the person's own choice", async () => {
    const salt = product('salt');
    const base = { batch: batch('s1', 'salt'), product: salt };
    const was = itemEditOf(base);
    const on = { ...was, alwaysHave: true };
    await service.editItem('h', actor, base, on, data([salt], [base.batch]));
    expect(repo.last).toEqual([{ type: 'pantry.updateProduct', product: { ...salt, alwaysHave: true }, before: salt }]);
    expect(rebaseEdit(on, was, was).alwaysHave).toBe(true);
    expect(rebaseEdit(was, was, on).alwaysHave).toBe(true);
  });

  it("the edit window writes only what changed, so another member's use stays (SYNC-03)", async () => {
    // Review 04's p05: Alice opens Milk x3; Bob uses 2; Alice changes only the date and saves.
    const milk = product('milk');
    const opened = batch('m1', 'milk', { quantity: 3 });
    const base = { batch: opened, product: milk };
    const now = data([milk], [{ ...opened, quantity: 1, updatedBy: 'bob' }]);
    expect(
      await service.editItem('h', actor, base, { ...itemEditOf(base), expiryDate: addDays(TODAY, 9) }, now),
    ).toBeNull();
    expect(repo.last).toEqual([
      {
        type: 'pantry.updateBatch',
        batchId: 'm1',
        before: batchEditOf(opened),
        after: { ...batchEditOf(opened), expiryDate: addDays(TODAY, 9) },
      },
    ]);
    // A changed quantity is the difference: "3 to 2" takes 1 off whatever the server has.
    await service.editItem('h', actor, base, { ...itemEditOf(base), quantity: 2 }, now);
    expect(repo.last).toEqual([{ type: 'pantry.addToBatch', batchId: 'm1', delta: -1 }]);
    // Nothing changed: nothing is written.
    repo.last = [];
    await service.editItem('h', actor, base, itemEditOf(base), now);
    expect(repo.last).toEqual([]);
  });

  it("the edit window leaves product fields it didn't change as the phone has them now", () => {
    // Opened with Keep at least 2 and armed; meanwhile Bob raised it to 5 and the engine disarmed it. Alice renames.
    const opened = product('milk', { min: 2 });
    const now: Product = { ...opened, minQuantity: 5, restockArmed: false, updatedBy: 'bob' };
    const b1 = batch('m1', 'milk');
    const base = { batch: b1, product: opened };
    const changes = service.planEdit(base, { ...itemEditOf(base), name: 'Whole milk' }, data([now], [b1]));
    expect(ofType(changes, 'pantry.updateProduct')).toEqual([
      { type: 'pantry.updateProduct', product: { ...now, name: 'Whole Milk', nameKey: 'whole milk' }, before: now },
    ]);
    expect(ofType(changes, 'pantry.syncBatchProduct').map((c) => c.batchId)).toEqual(['m1']);
  });

  const productEdit = (p: Product, { name = p.name, unit = p.unit, min = p.minQuantity } = {}): ProductEdit => ({
    name,
    category: p.category,
    defaultLocation: p.defaultLocation,
    unit,
    minQuantity: min,
    autoAddToGrocery: true,
    buyQuantity: null,
    typicalShelfLifeDays: p.typicalShelfLifeDays,
  });

  it('renaming a product updates all its batches in the same write', async () => {
    const milk = product('milk');
    const batches = [1, 2, 3].map((n) => batch(`m${n}`, 'milk', { inDays: n })).concat(batch('o1', 'oat'));
    await service.updateProduct('h', actor, milk, productEdit(milk, { name: 'Whole milk' }), data([milk], batches));
    expect(ofType(repo.last, 'pantry.updateProduct')[0]!.product.nameKey).toBe('whole milk');
    expect(ofType(repo.last, 'pantry.syncBatchProduct').map((c) => c.batchId)).toEqual(['m1', 'm2', 'm3']);
  });

  it("a rename onto another product's name is a conflict", async () => {
    const milk = product('milk');
    const oat = product('oat', { name: 'Oat milk' });
    await expect(
      service.updateProduct('h', actor, milk, productEdit(milk, { name: 'oat MILK' }), data([milk, oat])),
    ).rejects.toMatchObject({
      kind: 'conflict',
    });
    expect(repo.last).toEqual([]);
  });

  it('the unit can only change without stock, and raising keep at least re-arms restock', async () => {
    const milk = { ...product('milk', { min: 1 }), restockArmed: false };
    await service.updateProduct(
      'h',
      actor,
      milk,
      productEdit(milk, { unit: 'l', min: 2 }),
      data([milk], [batch('m1', 'milk')]),
    );
    const updated = ofType(repo.last, 'pantry.updateProduct')[0]!.product;
    expect([updated.unit, updated.restockArmed]).toEqual(['pcs', true]);
    await service.updateProduct('h', actor, milk, productEdit(milk, { unit: 'l', min: 1 }), data([milk]));
    const again = ofType(repo.last, 'pantry.updateProduct')[0]!.product;
    expect([again.unit, again.restockArmed]).toEqual(['l', false]); // the same minimum does not re-arm
  });

  it('clearing keep at least turns automatic add off', async () => {
    const milk = product('milk', { min: 2 });
    await service.updateProduct('h', actor, milk, productEdit(milk, { min: null }), data([milk]));
    const updated = ofType(repo.last, 'pantry.updateProduct')[0]!.product;
    expect([updated.minQuantity, updated.autoAddToGrocery]).toEqual([null, false]);
  });

  it('empty batches are deleted unless a local write is pending', async () => {
    const batches = [
      batch('a', 'milk', { quantity: 0 }),
      { ...batch('b', 'milk', { quantity: 0 }), pendingSync: true },
      batch('c', 'milk'),
    ];
    await service.deleteEmptyBatches('h', actor, data([], batches));
    expect(repo.last).toEqual([{ type: 'pantry.deleteBatch', batchId: 'a' }]);
  });

  it('a clean-up the server refused is quiet and is not tried again (REL-11)', async () => {
    const quiet: HouseholdChange[][] = [];
    const refusing: HouseholdWriter = {
      newId: () => 'id',
      errors$: EMPTY,
      apply: async () => {
        throw new Error('apply is not used for the clean-up');
      },
      applyQuietly: async (_h, _a, changes, onAnswer) => {
        quiet.push(changes);
        onAnswer(new AppError('permissionDenied'));
      },
    };
    const own = new PantryService(refusing, FIXED_CLOCK);
    const negative = data([], [batch('neg', 'milk', { quantity: -3 })]);
    await own.deleteEmptyBatches('h', actor, negative);
    // The rules rolled it back, so the data shows it again: no second write.
    await own.deleteEmptyBatches('h', actor, negative);
    expect(quiet).toEqual([[{ type: 'pantry.deleteBatch', batchId: 'neg' }]]);
  });

  /** The Edit window opened on `b` with the product as `d` has it. */
  const planEdit = (b: StockBatch, edit: ItemEdit, d: PantryData) =>
    service.planEdit({ batch: b, product: d.products.find((p) => p.id === b.productId) ?? null }, edit, d);

  const itemEdit = ({
    name = 'Milk',
    quantity = 2,
    unit = 'pcs' as QuantityUnit,
    autoAdd = false,
    min = null as number | null,
    buy = null as number | null,
  } = {}): ItemEdit => ({
    name,
    quantity,
    unit,
    category: 'dairy',
    expiryDate: addDays(TODAY, 4),
    location: 'freezer',
    autoAddToGrocery: autoAdd,
    minQuantity: min,
    buyQuantity: buy,
  });

  it('the edit window changes the purchase and its product in one write, keeping its date type', () => {
    const b1 = { ...batch('b1', 'milk'), dateType: 'best_before' as const };
    const changes = planEdit(
      b1,
      itemEdit({ name: 'Oat milk', autoAdd: true, min: 2, buy: 4 }),
      data([product('milk')], [b1]),
    );
    expect(ofType(changes, 'pantry.updateBatch')[0]!.after).toEqual({
      expiryDate: addDays(TODAY, 4),
      dateType: 'best_before',
      location: 'freezer',
    });
    expect(ofType(changes, 'pantry.addToBatch')).toEqual([{ type: 'pantry.addToBatch', batchId: 'b1', delta: 1 }]);
    const p = ofType(changes, 'pantry.updateProduct')[0]!.product;
    expect([p.name, p.minQuantity, p.autoAddToGrocery, p.buyQuantity, p.restockArmed]).toEqual([
      'Oat Milk',
      2,
      true,
      4,
      true,
    ]);
    expect(ofType(changes, 'pantry.syncBatchProduct').map((c) => c.batchId)).toEqual(['b1']);
  });

  it('turning auto-add off clears Keep at least and Buy quantity', () => {
    const rice = { ...product('rice', { min: 5 }), buyQuantity: 10 };
    const b1 = batch('b1', 'rice');
    const p = ofType(
      planEdit(b1, itemEdit({ name: 'Rice', min: 5, buy: 10 }), data([rice], [b1])),
      'pantry.updateProduct',
    )[0]!.product;
    expect([p.minQuantity, p.autoAddToGrocery, p.buyQuantity]).toEqual([null, false, null]);
  });

  it('an older staple (Keep at least without automatic add) keeps it when edited with the switch off', () => {
    // LOGIC-05: products from before the beta can have Keep at least with automatic add off; the form never shows it.
    const flour = { ...product('flour', { min: 2 }), autoAddToGrocery: false, buyQuantity: 3 };
    const b1 = batch('b1', 'flour');
    const kept = ofType(
      planEdit(b1, itemEdit({ name: 'Flour', quantity: 1 }), data([flour], [b1])),
      'pantry.updateProduct',
    );
    expect(kept).toEqual([]); // the product did not change at all
    const renamed = ofType(
      planEdit(b1, itemEdit({ name: 'Bread flour' }), data([flour], [b1])),
      'pantry.updateProduct',
    )[0]!.product;
    expect([renamed.minQuantity, renamed.autoAddToGrocery, renamed.buyQuantity]).toEqual([2, false, 3]);
    // Turning the switch on uses the form's values as for any product.
    const on = ofType(
      planEdit(b1, itemEdit({ name: 'Flour', autoAdd: true, min: 4 }), data([flour], [b1])),
      'pantry.updateProduct',
    )[0]!.product;
    expect([on.minQuantity, on.autoAddToGrocery, on.buyQuantity]).toEqual([4, true, null]);
  });

  it("the unit changes only when this is the product's only purchase", () => {
    const rice = product('rice');
    const only = data([rice], [batch('b1', 'rice')]);
    const two = data([rice], [batch('b1', 'rice'), batch('b2', 'rice')]);
    const kg = itemEdit({ name: 'Rice', unit: 'kg' });
    expect(ofType(planEdit(only.batches[0]!, kg, only), 'pantry.updateProduct')[0]!.product.unit).toBe('kg');
    expect(
      ofType(planEdit(two.batches[0]!, kg, two), 'pantry.updateProduct').every((c) => c.product.unit === 'pcs'),
    ).toBe(true);
  });

  it("a rename onto another product's name is refused", () => {
    const d = data([product('milk'), product('eggs')], [batch('b1', 'milk')]);
    expect(() => planEdit(d.batches[0]!, itemEdit({ name: 'eggs' }), d)).toThrow(
      expect.objectContaining({ kind: 'nameTaken' }),
    );
  });

  it('partial move splits into a new batch with updated expiry and one undo', async () => {
    const chicken = { ...batch('c1', 'chicken', { quantity: 1000, location: 'fridge' }), unit: 'g' as const };
    const undo = await service.move('h', actor, chicken, 'freezer', 500, '2027-01-12');
    expect(ofType(repo.last, 'pantry.addToBatch')).toEqual([{ type: 'pantry.addToBatch', batchId: 'c1', delta: -500 }]);
    const created = ofType(repo.last, 'pantry.createBatch')[0]!.batch;
    expect([created.quantity, created.location, created.expiryDate]).toEqual([500, 'freezer', '2027-01-12']);
    expect(undo!.changes).toEqual([
      { type: 'pantry.deleteBatch', batchId: created.id },
      { type: 'pantry.addToBatch', batchId: 'c1', delta: 500 },
    ]);
  });

  it('markOpened splits weight/volume batches when opening part of the batch', async () => {
    const milk = { ...batch('m1', 'milk', { quantity: 1000 }), unit: 'ml' as const };
    const undo = await service.markOpened('h', actor, milk, 250, 5, null);
    expect(ofType(repo.last, 'pantry.addToBatch')).toEqual([{ type: 'pantry.addToBatch', batchId: 'm1', delta: -250 }]);
    const created = ofType(repo.last, 'pantry.createBatch')[0]!.batch;
    expect([created.quantity, created.openedOn]).toEqual([250, TODAY]);
    expect(undo.changes).toHaveLength(2);
  });

  it('still good for several batches moves only the dates that need attention, with one undo', async () => {
    const expired = batch('e1', 'milk', { inDays: -4 });
    const soon = batch('s1', 'yogurt', { inDays: 2 });
    const later = batch('l1', 'eggs', { inDays: 20 });
    const undo = await service.snoozeAll('h', actor, [expired, soon, later, batch('n1', 'rice', { inDays: null })]);
    const dates = (changes: HouseholdChange[]) =>
      ofType(changes, 'pantry.updateBatch').map((c) => [c.batchId, c.after.expiryDate]);
    expect(dates(repo.last)).toEqual([
      ['e1', '2026-10-15'],
      ['s1', '2026-10-17'],
    ]);
    expect(dates(undo!.changes)).toEqual([
      ['e1', expired.expiryDate],
      ['s1', soon.expiryDate],
    ]);
    expect(await service.snoozeAll('h', actor, [later])).toBeNull();
  });

  it('snooze extends expired batches from today and expiring batches from expiry with undo', async () => {
    const expired = batch('e1', 'milk', { inDays: -4 });
    const undoExpired = await service.snooze('h', actor, expired, 3);
    const up1 = ofType(repo.last, 'pantry.updateBatch')[0]!;
    expect(up1.after.expiryDate).toBe('2026-10-15');
    expect(ofType(undoExpired.changes, 'pantry.updateBatch')[0]!.after.expiryDate).toBe(expired.expiryDate);

    const soon = batch('s1', 'yogurt', { inDays: 2 });
    await service.snooze('h', actor, soon, 3);
    expect(ofType(repo.last, 'pantry.updateBatch')[0]!.after.expiryDate).toBe('2026-10-17');
  });

  it('usedUpAll and moveAll apply in bulk with one undo and skip batches already at target', async () => {
    const a = batch('a', 'milk', { location: 'fridge' });
    const b = batch('b', 'eggs', { location: 'freezer' });
    const undoMove = await service.moveAll('h', actor, [a, b], 'freezer');
    expect(ofType(repo.last, 'pantry.updateBatch').map((c) => c.batchId)).toEqual(['a']);
    expect(ofType(undoMove!.changes, 'pantry.updateBatch')[0]!.after.location).toBe('fridge');

    const undoUsed = await service.usedUpAll('h', actor, [a, b]);
    expect(ofType(repo.last, 'pantry.deleteBatch').map((c) => c.batchId)).toEqual(['a', 'b']);
    expect(ofType(undoUsed!.changes, 'pantry.restoreBatch')).toHaveLength(2);
  });
});
