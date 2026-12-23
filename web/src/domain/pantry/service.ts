// Pantry business rules (DESIGN 5.2, 8.5), ported from PantryService: each action builds a plan of changes from the
// current data and hands it to the HouseholdWriter, which writes it as one batch.
import { AppError } from '../../core/errors';
import { StatsChanges, type StatsChange } from '../insights/stats';
import {
  addDays,
  compareStrings,
  daysBetween,
  minDate,
  nullsLast,
  sortedWith,
  today as todayOf,
  type Clock,
  type LocalDate,
} from '../time';
import type { Actor, HouseholdChange, HouseholdWriter, Undo } from '../write';
import { itemEditOf, type ItemEditBase } from './edit-watch';
import {
  batchEditOf,
  datedEdit,
  isPantryChange,
  PantryLimits,
  type BatchEdit,
  type Category,
  type DateType,
  type DiscardReason,
  type Location,
  type PantryChange,
  type PantryData,
  type Product,
  type QuantityUnit,
  type StockBatch,
} from './models';
import { EmptyBatchCleanups } from './cleanups';
import { NameCase } from './nameCase';
import { autoExpiryForMove } from './autoExpiry';
import { Expiry, NameKey, ShelfLife } from './rules';
import { NeedsAttention } from './items';

/** What a person enters in the Add item sheet. */
export type StockDraft = {
  name: string;
  quantity: number;
  unit: QuantityUnit;
  expiryDate: LocalDate | null;
  dateType: DateType;
  location: Location;
  category: Category;
  minQuantity: number | null;
  autoAddToGrocery: boolean;
  buyQuantity: number | null;
  preferredListId?: string | null;
  /** expiryDate is an estimate: it is marked as one, and nothing is learned from it (DESIGN 5.2). */
  estimated?: boolean;
};

/** The Edit window: one purchase and its product together. */
export type ItemEdit = {
  name: string;
  quantity: number;
  unit: QuantityUnit;
  category: Category;
  expiryDate: LocalDate | null;
  location: Location;
  autoAddToGrocery: boolean;
  minQuantity: number | null;
  buyQuantity: number | null;
  preferredListId?: string | null;
  alwaysHave?: boolean;
};

/** Changes to a product from its detail screen. */
export type ProductEdit = {
  name: string;
  category: Category;
  defaultLocation: Location;
  unit: QuantityUnit;
  minQuantity: number | null;
  autoAddToGrocery: boolean;
  buyQuantity: number | null;
  typicalShelfLifeDays: number | null;
  preferredListId?: string | null;
};

export type AddResult = { productId: string; batchId: string; merged: boolean };
/** The writes for one added batch, plus the data as it will look afterwards, so several adds plan into one write. */
export type AddPlan = { changes: HouseholdChange[]; result: AddResult; after: PantryData };

/** The changes a pantry plan writes. */
type Change = PantryChange | StatsChange;

/** Quantities are numbers; amounts this close count as equal. */
const EPSILON = 1e-9;

const undoOf = (...changes: Change[]): Undo => ({ changes });

/** Used up within 0–3 days before expiry counts as "rescued in time". */
function isRescued(expiryDate: LocalDate | null, today: LocalDate): boolean {
  if (expiryDate === null || expiryDate < today) return false;
  return daysBetween(today, expiryDate) <= 3;
}

function requireName(name: string): void {
  if (name === '' || name.length > PantryLimits.MAX_NAME_LENGTH) throw new Error('Invalid name');
}

export class PantryService {
  constructor(
    private readonly writer: HouseholdWriter,
    private readonly clock: Clock,
    private readonly cleanups: EmptyBatchCleanups = new EmptyBatchCleanups(),
  ) {}

  private today(): LocalDate {
    return todayOf(this.clock);
  }

  private write(householdId: string, actor: Actor, changes: Change[]): Promise<void> {
    return this.writer.apply(householdId, actor, changes);
  }

  /**
   * Saves a new batch. Reuses the product with the same name key, keeps its unit (no conversion), and increments
   * an existing batch with the same product, date and location instead of duplicating it.
   */
  async add(householdId: string, actor: Actor, draft: StockDraft, data: PantryData): Promise<AddResult> {
    const plan = this.planAdd(draft, data);
    await this.writer.apply(householdId, actor, plan.changes);
    return plan.result;
  }

  /**
   * The plan behind add, without writing it. `productId` is the product the addition is for when it is known (a
   * grocery item's link, after v1, LOGIC-03): it is used while it exists, even under another name, before the name.
   */
  planAdd(draft: StockDraft, data: PantryData, productId: string | null = null): AddPlan {
    const name = NameCase.of(draft.name);
    requireName(name);
    if (!(draft.quantity > 0)) throw new Error('Quantity must be above 0');
    const key = NameKey.of(name);
    const existing =
      (productId === null ? undefined : data.products.find((p) => p.id === productId)) ??
      data.products.find((p) => p.nameKey === key);
    // An estimate says nothing about how long the food really keeps.
    const learned = draft.estimated ? null : draft.expiryDate;
    const changes: Change[] = [];
    let product: Product;
    if (!existing) {
      const recent = ShelfLife.record([], this.today(), learned);
      const byLocation = ShelfLife.recordByLocation(undefined, draft.location, this.today(), learned);
      product = {
        id: this.writer.newId(),
        name,
        nameKey: key,
        category: draft.category,
        defaultLocation: draft.location,
        unit: draft.unit,
        minQuantity: draft.minQuantity,
        autoAddToGrocery: draft.minQuantity !== null && draft.autoAddToGrocery,
        buyQuantity: draft.minQuantity !== null ? draft.buyQuantity : null,
        restockArmed: true,
        typicalShelfLifeDays: ShelfLife.median(recent),
        recentShelfLifeDays: recent,
        shelfLifeByLocation: byLocation,
        createdAt: null,
        lastAddedQuantity: draft.quantity,
        aliases: [],
        openedShelfLifeDays: null,
        ...(draft.preferredListId ? { preferredListId: draft.preferredListId } : {}),
      };
      changes.push({ type: 'pantry.createProduct', product });
    } else {
      const recent = ShelfLife.record(existing.recentShelfLifeDays, this.today(), learned);
      const byLocation = ShelfLife.recordByLocation(
        existing.shelfLifeByLocation,
        draft.location,
        this.today(),
        learned,
      );
      const hasStock = data.batches.some((b) => b.productId === existing.id && b.quantity > 0);
      // The unit is fixed once a product has stock (invariant 3).
      const unit = hasStock ? existing.unit : draft.unit;
      const updated = withKeepAtLeast(
        {
          ...existing,
          unit,
          recentShelfLifeDays: recent,
          shelfLifeByLocation: byLocation,
          typicalShelfLifeDays: ShelfLife.median(recent) ?? existing.typicalShelfLifeDays,
          // An amount in another unit would be meaningless in this one.
          lastAddedQuantity: unit === draft.unit ? draft.quantity : existing.lastAddedQuantity,
          ...(draft.preferredListId !== undefined ? { preferredListId: draft.preferredListId } : {}),
        },
        draft.minQuantity,
        draft.autoAddToGrocery,
        draft.buyQuantity,
        existing,
      );
      if (JSON.stringify(updated) !== JSON.stringify(existing))
        changes.push({ type: 'pantry.updateProduct', product: updated, before: existing });
      product = updated;
    }

    // An opened batch keeps to itself: new, sealed stock is not added to it.
    const target = data.batches.find(
      (b) =>
        b.productId === product.id &&
        b.expiryDate === draft.expiryDate &&
        b.location === draft.location &&
        b.quantity > 0 &&
        b.openedOn === null,
    );
    let batches = data.batches;
    let batchId: string;
    if (target) {
      changes.push({ type: 'pantry.addToBatch', batchId: target.id, delta: draft.quantity });
      batches = batches.map((b) => (b.id === target.id ? { ...b, quantity: b.quantity + draft.quantity } : b));
      batchId = target.id;
    } else {
      batchId = this.writer.newId();
      const batch: StockBatch = {
        id: batchId,
        productId: product.id,
        productName: product.name,
        unit: product.unit,
        category: product.category,
        quantity: draft.quantity,
        expiryDate: draft.expiryDate,
        dateType: draft.dateType,
        location: draft.location,
        createdAt: null,
        pendingSync: false,
        openedOn: null,
        ...(draft.estimated && draft.expiryDate !== null ? { estimated: true } : {}),
      };
      changes.push({ type: 'pantry.createBatch', batch });
      batches = [...batches, batch];
    }
    changes.push({
      type: 'pantry.logEvent',
      eventId: this.writer.newId(),
      eventType: 'added',
      productId: product.id,
      name: product.name,
      quantity: draft.quantity,
      reason: null,
    });
    return {
      changes,
      result: { productId: product.id, batchId, merged: target !== undefined },
      after: { ...data, products: [...data.products.filter((p) => p.id !== product.id), product], batches },
    };
  }

  /**
   * +1 or -1, always an increment, so presses on two phones add up (after v1, DESIGN 9.4). A -1 that takes this
   * phone's copy to 0 takes what the copy has left, counts the purchase as used for Insights and can be undone. It
   * doesn't delete the batch: whichever phone sees it at 0 on the server does (8.5 invariant 1), so an addition another
   * member made meanwhile is kept.
   */
  async adjust(householdId: string, actor: Actor, batch: StockBatch, delta: number): Promise<Undo | null> {
    if (batch.quantity + delta > 0) {
      await this.write(householdId, actor, [{ type: 'pantry.addToBatch', batchId: batch.id, delta }]);
      return null;
    }
    return this.takeTheRest(householdId, actor, batch, batch.quantity);
  }

  /** Takes [amount] off [batch], which this phone's copy says is all of it; Undo puts it back. */
  private async takeTheRest(householdId: string, actor: Actor, batch: StockBatch, amount: number): Promise<Undo> {
    const today = this.today();
    const rescued = isRescued(batch.expiryDate, today);
    const counted = StatsChanges.usedUp(today, 1, rescued);
    const changes: Change[] = [{ type: 'pantry.addToBatch', batchId: batch.id, delta: -amount }, counted];
    const undo: Change[] = [
      { type: 'pantry.addToBatch', batchId: batch.id, delta: amount, revive: true },
      StatsChanges.undo(counted),
    ];
    if (rescued && batch.productId) {
      changes.push({ type: 'pantry.countRescued', productId: batch.productId, delta: 1 });
      undo.push({ type: 'pantry.countRescued', productId: batch.productId, delta: -1 });
    }
    await this.write(householdId, actor, changes);
    return { changes: undo };
  }

  /** Deletes the batch and counts it as used for Insights (DESIGN 5.7). Undo restores it, the count, and [undoExtra]. */
  async usedUp(
    householdId: string,
    actor: Actor,
    batch: StockBatch,
    extra: HouseholdChange[] = [],
    undoExtra: HouseholdChange[] = [],
  ): Promise<Undo> {
    return (await this.usedUpAll(householdId, actor, [batch], extra, undoExtra))!;
  }

  /** Marks [batches] used up in one action with one Undo. Null when empty. */
  async usedUpAll(
    householdId: string,
    actor: Actor,
    batches: StockBatch[],
    extra: HouseholdChange[] = [],
    undoExtra: HouseholdChange[] = [],
  ): Promise<Undo | null> {
    if (batches.length === 0) return null;
    const today = this.today();
    const changes: HouseholdChange[] = [];
    const undo: HouseholdChange[] = [];
    const rescuedPerProduct = new Map<string, number>();
    for (const batch of batches) {
      const rescued = isRescued(batch.expiryDate, today);
      const counted = StatsChanges.usedUp(today, 1, rescued);
      const del: PantryChange = { type: 'pantry.deleteBatch', batchId: batch.id };
      const restore: PantryChange = { type: 'pantry.restoreBatch', batch };
      changes.push(del, counted);
      undo.push(restore, StatsChanges.undo(counted));
      if (rescued && batch.productId) {
        rescuedPerProduct.set(batch.productId, (rescuedPerProduct.get(batch.productId) ?? 0) + 1);
      }
    }
    for (const [productId, delta] of rescuedPerProduct) {
      changes.push({ type: 'pantry.countRescued', productId, delta } as PantryChange);
      undo.push({ type: 'pantry.countRescued', productId, delta: -delta } as PantryChange);
    }
    changes.push(...extra);
    undo.push(...undoExtra);
    await this.writer.apply(householdId, actor, changes);
    return { changes: undo };
  }

  /**
   * Quick snooze ("Still good (+3 days)"): extends an expired or soon-expiring batch's expiry date by [days] from
   * today (when already expired) or from its current expiry date (when still in the future). Returns Undo.
   */
  async snooze(householdId: string, actor: Actor, batch: StockBatch, days = 3): Promise<Undo> {
    return this.snoozeEach(householdId, actor, [batch], days);
  }

  /**
   * Still good for several batches in one write: those that need attention, as on a row; the others keep their dates.
   * Null when none does. The Undo has one change for each batch extended.
   */
  async snoozeAll(householdId: string, actor: Actor, batches: StockBatch[], days = 3): Promise<Undo | null> {
    const today = this.today();
    const due = batches.filter((b) => NeedsAttention.includes(Expiry.of(b.expiryDate, today)));
    return due.length === 0 ? null : this.snoozeEach(householdId, actor, due, days);
  }

  private async snoozeEach(householdId: string, actor: Actor, batches: StockBatch[], days: number): Promise<Undo> {
    const today = this.today();
    const edits = batches.map((batch) => {
      const base = batch.expiryDate && batch.expiryDate >= today ? batch.expiryDate : today;
      const before = batchEditOf(batch);
      const after: BatchEdit = datedEdit(before, addDays(base, days));
      return { batchId: batch.id, before, after };
    });
    await this.write(
      householdId,
      actor,
      edits.map((e) => ({ type: 'pantry.updateBatch', ...e })),
    );
    return undoOf(
      ...edits.map((e) => ({
        type: 'pantry.updateBatch' as const,
        batchId: e.batchId,
        before: e.after,
        after: e.before,
      })),
    );
  }

  /**
   * Marks [count] of [batch] opened today, to be used within [days] (DESIGN 5.2). The date only ever moves earlier.
   * Opening part of a batch (pieces or weight/volume) splits those into a batch of their own; otherwise the whole
   * batch is opened. [product] remembers [days]. Undo puts the batch back as it was (the remembered days stay).
   */
  async markOpened(
    householdId: string,
    actor: Actor,
    batch: StockBatch,
    count: number,
    days: number,
    product: Product | null,
  ): Promise<Undo> {
    if (!(days >= 1 && days <= PantryLimits.MAX_OPENED_DAYS)) throw new Error('Invalid days');
    const opened = this.today();
    const byDays = addDays(opened, days);
    const expiry = batch.expiryDate ? minDate(batch.expiryDate, byDays) : byDays;
    const changes: Change[] = [];
    const undo: Change[] = [];
    if (count > 0 && count < batch.quantity - EPSILON) {
      const part: StockBatch = {
        ...batch,
        id: this.writer.newId(),
        quantity: count,
        expiryDate: expiry,
        openedOn: opened,
        createdAt: null,
      };
      changes.push(
        { type: 'pantry.addToBatch', batchId: batch.id, delta: -count },
        { type: 'pantry.createBatch', batch: part },
      );
      undo.push(
        { type: 'pantry.deleteBatch', batchId: part.id },
        { type: 'pantry.addToBatch', batchId: batch.id, delta: count },
      );
    } else {
      changes.push({ type: 'pantry.markOpened', batchId: batch.id, openedOn: opened, expiryDate: expiry });
      undo.push({
        type: 'pantry.markOpened',
        batchId: batch.id,
        openedOn: batch.openedOn,
        expiryDate: batch.expiryDate,
      });
    }
    if (product && product.openedShelfLifeDays !== days) {
      changes.push({ type: 'pantry.setOpenedShelfLife', productId: product.id, days });
    }
    await this.writer.apply(householdId, actor, changes);
    return { changes: undo };
  }

  /**
   * Takes [amounts] (product id to amount) off the pantry in one write ("I cooked this"): the batch that expires
   * first goes first, a batch taken to 0 is used up and counted, and [extra] is written with it. One Undo puts
   * everything and [undoExtra] back. Null when there is nothing to take.
   */
  async use(
    householdId: string,
    actor: Actor,
    amounts: Map<string, number>,
    data: PantryData,
    extra: HouseholdChange[] = [],
    undoExtra: HouseholdChange[] = [],
  ): Promise<Undo | null> {
    const changes: Change[] = [];
    const undo: Change[] = [];
    for (const [productId, amount] of amounts) {
      let left = amount;
      const batches = sortedWith(
        data.batches.filter((b) => b.productId === productId && b.quantity > 0),
        (a, b) => nullsLast(compareStrings)(a.expiryDate, b.expiryDate),
        (a, b) => nullsLast((x: number, y: number) => x - y)(a.createdAt, b.createdAt),
      );
      for (const batch of batches) {
        if (left <= EPSILON) break;
        if (left >= batch.quantity - EPSILON) {
          const today = this.today();
          const rescued = isRescued(batch.expiryDate, today);
          const counted = StatsChanges.usedUp(today, 1, rescued);
          changes.push({ type: 'pantry.deleteBatch', batchId: batch.id }, counted);
          undo.push({ type: 'pantry.restoreBatch', batch }, StatsChanges.undo(counted));
          if (rescued && batch.productId) {
            changes.push({ type: 'pantry.countRescued', productId: batch.productId, delta: 1 });
            undo.push({ type: 'pantry.countRescued', productId: batch.productId, delta: -1 });
          }
          left -= batch.quantity;
        } else {
          changes.push({ type: 'pantry.addToBatch', batchId: batch.id, delta: -left });
          undo.push({ type: 'pantry.addToBatch', batchId: batch.id, delta: left });
          left = 0;
        }
      }
    }
    if (changes.length === 0) return null;
    await this.writer.apply(householdId, actor, [...changes, ...extra]);
    return { changes: [...undo, ...undoExtra] };
  }

  /** Deletes the batch, logs why (DESIGN 5.2) and counts it. Undo restores the batch, the log entry, the count, and [undoExtra]. */
  async throwAway(
    householdId: string,
    actor: Actor,
    batch: StockBatch,
    reason: DiscardReason,
    extra: HouseholdChange[] = [],
    undoExtra: HouseholdChange[] = [],
  ): Promise<Undo> {
    return (await this.throwAwayAll(householdId, actor, [batch], reason, extra, undoExtra))!;
  }

  /** Throws [batches] away in one write, each logged, counted once. One Undo puts them all back. */
  async throwAwayAll(
    householdId: string,
    actor: Actor,
    batches: StockBatch[],
    reason: DiscardReason,
    extra: HouseholdChange[] = [],
    undoExtra: HouseholdChange[] = [],
  ): Promise<Undo | null> {
    if (batches.length === 0) return null;
    const changes: HouseholdChange[] = [];
    const undo: HouseholdChange[] = [];
    const today = this.today();
    const thrownPerProduct = new Map<string, number>();
    for (const batch of batches) {
      const eventId = this.writer.newId();
      const del: PantryChange = { type: 'pantry.deleteBatch', batchId: batch.id };
      const log: PantryChange = {
        type: 'pantry.logEvent',
        eventId,
        eventType: 'discarded',
        productId: batch.productId,
        name: batch.productName,
        quantity: batch.quantity,
        reason,
      };
      const counted = StatsChanges.thrownAway(today, reason, 1, batch.category);
      const restore: PantryChange = { type: 'pantry.restoreBatch', batch };
      const delEvent: PantryChange = { type: 'pantry.deleteEvent', eventId };
      changes.push(del, log, counted);
      undo.push(restore, delEvent, StatsChanges.undo(counted));
      if (batch.productId) thrownPerProduct.set(batch.productId, (thrownPerProduct.get(batch.productId) ?? 0) + 1);
    }
    for (const [productId, delta] of thrownPerProduct) {
      const bump: PantryChange = { type: 'pantry.countThrown', productId, delta, on: today };
      const unbump: PantryChange = { type: 'pantry.countThrown', productId, delta: -delta, on: today };
      changes.push(bump);
      undo.push(unbump);
    }
    changes.push(...extra);
    undo.push(...undoExtra);
    await this.writer.apply(householdId, actor, changes);
    return { changes: undo };
  }

  /**
   * Moves all or part of [batch] to [location], optionally updating its expiration date (e.g. when freezing or
   * thawing). Partial moves split [quantity] into a new batch at [location]. Returns Undo.
   */
  async move(
    householdId: string,
    actor: Actor,
    batch: StockBatch,
    location: Location,
    quantity: number = batch.quantity,
    expiryDate: LocalDate | null = batch.expiryDate,
  ): Promise<Undo | null> {
    if (!(quantity > 0)) throw new Error('Quantity must be above 0');
    const splits = quantity < batch.quantity - EPSILON;
    if (splits) {
      const part: StockBatch = {
        ...batch,
        id: this.writer.newId(),
        quantity,
        location,
        expiryDate,
        createdAt: null,
        ...(batch.estimated ? { estimated: expiryDate === batch.expiryDate } : {}),
      };
      await this.write(householdId, actor, [
        { type: 'pantry.addToBatch', batchId: batch.id, delta: -quantity },
        { type: 'pantry.createBatch', batch: part },
      ]);
      return undoOf(
        { type: 'pantry.deleteBatch', batchId: part.id },
        { type: 'pantry.addToBatch', batchId: batch.id, delta: quantity },
      );
    }
    const before = batchEditOf(batch);
    const after: BatchEdit = { ...datedEdit(before, expiryDate), location };
    if (before.location === after.location && before.expiryDate === after.expiryDate) return null;
    await this.write(householdId, actor, [{ type: 'pantry.updateBatch', batchId: batch.id, before, after }]);
    return undoOf({ type: 'pantry.updateBatch', batchId: batch.id, before: after, after: before });
  }

  /** Moves all [batches] not already at [location] to [location] in one action with one Undo. */
  async moveAll(
    householdId: string,
    actor: Actor,
    batches: StockBatch[],
    location: Location,
    autoExpiry = false,
  ): Promise<Undo | null> {
    const changes: Change[] = [];
    const undo: Change[] = [];
    const today = this.today();
    for (const batch of batches) {
      if (batch.location === location) continue;
      const before = batchEditOf(batch);
      const nextExpiry = autoExpiryForMove(batch, location, today, autoExpiry).expiryDate;
      const after: BatchEdit = { ...datedEdit(before, nextExpiry), location };
      changes.push({ type: 'pantry.updateBatch', batchId: batch.id, before, after });
      undo.push({ type: 'pantry.updateBatch', batchId: batch.id, before: after, after: before });
    }
    if (changes.length === 0) return null;
    await this.write(householdId, actor, changes);
    return { changes: undo };
  }

  /**
   * Product settings and rename (product detail). A rename is copied to every batch in the same write; the unit
   * cannot change while there is stock; raising Keep at least re-arms the restock engine (DESIGN 9.6).
   */
  async updateProduct(
    householdId: string,
    actor: Actor,
    product: Product,
    edit: ProductEdit,
    data: PantryData,
  ): Promise<void> {
    const name = NameCase.of(edit.name);
    requireName(name);
    const key = NameKey.of(name);
    if (data.products.some((p) => p.id !== product.id && p.nameKey === key)) throw new AppError('conflict');
    const batches = data.batches.filter((b) => b.productId === product.id);
    const unit = batches.some((b) => b.quantity > 0) ? product.unit : edit.unit;
    const raised =
      edit.minQuantity !== null && (product.minQuantity === null || edit.minQuantity > product.minQuantity);
    const updated: Product = {
      ...product,
      name,
      nameKey: key,
      category: edit.category,
      defaultLocation: edit.defaultLocation,
      unit,
      minQuantity: edit.minQuantity,
      autoAddToGrocery: edit.minQuantity !== null && edit.autoAddToGrocery,
      buyQuantity: edit.minQuantity !== null ? edit.buyQuantity : null,
      restockArmed: product.restockArmed || raised,
      typicalShelfLifeDays: edit.typicalShelfLifeDays,
      ...(edit.preferredListId !== undefined ? { preferredListId: edit.preferredListId } : {}),
    };
    const changes: PantryChange[] = [];
    if (JSON.stringify(updated) !== JSON.stringify(product))
      changes.push({ type: 'pantry.updateProduct', product: updated, before: product });
    if (updated.name !== product.name || updated.unit !== product.unit || updated.category !== product.category) {
      for (const b of batches) {
        changes.push({
          type: 'pantry.syncBatchProduct',
          batchId: b.id,
          name: updated.name,
          unit: updated.unit,
          category: updated.category,
        });
      }
    }
    await this.writer.apply(householdId, actor, changes);
  }

  /**
   * The Edit window: the purchase's quantity, date and location, and its product's name, unit, category and restock
   * settings, in one write. Only what the person changed from [base] (what the window opened with) is written, a
   * changed quantity as an increment of the difference, so a change another member made meanwhile stays (after v1,
   * DESIGN 9.4). A quantity of 0 takes what the window opened with off the purchase and can be undone.
   */
  async editItem(
    householdId: string,
    actor: Actor,
    base: ItemEditBase,
    edit: ItemEdit,
    data: PantryData,
  ): Promise<Undo | null> {
    if (edit.quantity <= 0) return this.takeTheRest(householdId, actor, base.batch, base.batch.quantity);
    const changes = this.planEdit(base, edit, data);
    if (changes.length > 0) await this.writer.apply(householdId, actor, changes);
    return null;
  }

  /** The unit can change only when this is the product's only purchase (no unit conversion, DESIGN 2). */
  planEdit(base: ItemEditBase, edit: ItemEdit, data: PantryData): HouseholdChange[] {
    // An edit also saves an older name in capitals (NameCase): "black beans" becomes "Black Beans".
    const name = NameCase.of(edit.name);
    requireName(name);
    const key = NameKey.of(name);
    const batch = base.batch;
    const was = itemEditOf(base);
    const renamed = name !== NameKey.clean(was.name);
    if (renamed && data.products.some((p) => p.id !== batch.productId && p.nameKey === key))
      throw new AppError('nameTaken');
    const changes: PantryChange[] = [];

    const delta = edit.quantity - was.quantity;
    if (delta !== 0) changes.push({ type: 'pantry.addToBatch', batchId: batch.id, delta });
    const before = batchEditOf(batch);
    const after: BatchEdit = {
      ...datedEdit(before, edit.expiryDate !== was.expiryDate ? edit.expiryDate : before.expiryDate),
      location: edit.location !== was.location ? edit.location : before.location,
    };
    if (after.expiryDate !== before.expiryDate || after.location !== before.location)
      changes.push({ type: 'pantry.updateBatch', batchId: batch.id, before, after });

    // The product as this phone has it now; only the fields the person changed are set on it.
    const product = data.products.find((p) => p.id === batch.productId) ?? null;
    const others = data.batches.filter((b) => b.productId === batch.productId && b.id !== batch.id && b.quantity > 0);
    const unitChanged = edit.unit !== was.unit && others.length === 0;
    const categoryChanged = edit.category !== was.category;
    const keepChanged =
      edit.autoAddToGrocery !== was.autoAddToGrocery ||
      edit.minQuantity !== was.minQuantity ||
      edit.buyQuantity !== was.buyQuantity;
    let updated: Product | null = product;
    if (product) {
      let p: Product = product;
      if (renamed) p = { ...p, name, nameKey: key };
      if (unitChanged) p = { ...p, unit: edit.unit };
      if (categoryChanged) p = { ...p, category: edit.category };
      if (edit.preferredListId !== undefined && (edit.preferredListId ?? null) !== (was.preferredListId ?? null)) {
        p = { ...p, preferredListId: edit.preferredListId };
      }
      if (edit.alwaysHave !== undefined && edit.alwaysHave !== (was.alwaysHave ?? false)) {
        p = { ...p, alwaysHave: edit.alwaysHave };
      }
      if (keepChanged) {
        // An older staple (Keep at least without automatic add, from before the beta) keeps its Keep at least while
        // the switch stays off: the form never showed it (DECISIONS 2026-11-09).
        const keepOlder = !product.autoAddToGrocery && product.minQuantity !== null && !edit.autoAddToGrocery;
        const min = keepOlder ? product.minQuantity : edit.autoAddToGrocery ? edit.minQuantity : null;
        const raised = min !== null && (product.minQuantity === null || min > product.minQuantity);
        p = {
          ...p,
          minQuantity: min,
          autoAddToGrocery: !keepOlder && min !== null,
          buyQuantity: keepOlder ? product.buyQuantity : min !== null ? edit.buyQuantity : null,
          restockArmed: product.restockArmed || raised,
        };
      }
      if (JSON.stringify(p) !== JSON.stringify(product))
        changes.push({ type: 'pantry.updateProduct', product: p, before: product });
      updated = p;
    }
    // Every purchase carries a copy of the product's name, unit and category (invariant 2).
    if (renamed || unitChanged || categoryChanged) {
      const copyName = updated?.name ?? name;
      const copyUnit = updated?.unit ?? (unitChanged ? edit.unit : batch.unit);
      const copyCategory = updated?.category ?? edit.category;
      for (const b of [...others, batch])
        changes.push({
          type: 'pantry.syncBatchProduct',
          batchId: b.id,
          name: copyName,
          unit: copyUnit,
          category: copyCategory,
        });
    }
    return changes;
  }

  undo(householdId: string, actor: Actor, undo: Undo): Promise<void> {
    return this.writer.apply(householdId, actor, undo.changes);
  }

  /**
   * The Undo of a plan of additions (after v1, LOGIC-10: Add to pantry): the products and batches it created go as
   * tombstones, an amount added to an existing batch comes off again as an increment, a product it updated gets back
   * the fields it changed (only those, DESIGN 9.4), and its activity events are removed. An alias it taught an
   * existing product stays. Changes that are not additions are ignored.
   */
  undoAdditions(changes: readonly HouseholdChange[]): PantryChange[] {
    const pantry = changes.filter(isPantryChange);
    const createdProducts = new Set(pantry.flatMap((c) => (c.type === 'pantry.createProduct' ? [c.product.id] : [])));
    const createdBatches = new Set(pantry.flatMap((c) => (c.type === 'pantry.createBatch' ? [c.batch.id] : [])));
    // The first "before" and the last "after" of each product, when one plan updated it more than once.
    const products = new Map<string, { before: Product; after: Product }>();
    const added = new Map<string, number>();
    const undo: PantryChange[] = [];
    for (const c of pantry) {
      switch (c.type) {
        case 'pantry.createBatch':
          undo.push({ type: 'pantry.deleteBatch', batchId: c.batch.id });
          break;
        case 'pantry.addToBatch':
          if (!createdBatches.has(c.batchId)) added.set(c.batchId, (added.get(c.batchId) ?? 0) + c.delta);
          break;
        case 'pantry.updateProduct':
          if (!createdProducts.has(c.product.id)) {
            const was = products.get(c.product.id);
            products.set(c.product.id, { before: was?.before ?? c.before, after: c.product });
          }
          break;
        case 'pantry.logEvent':
          undo.push({ type: 'pantry.deleteEvent', eventId: c.eventId });
          break;
        default:
          break;
      }
    }
    for (const [batchId, delta] of added) undo.push({ type: 'pantry.addToBatch', batchId, delta: -delta });
    for (const { before, after } of products.values())
      undo.push({ type: 'pantry.updateProduct', product: before, before: after });
    // Products last, after the batches that point at them.
    for (const productId of createdProducts) undo.push({ type: 'pantry.deleteProduct', productId });
    return undo;
  }

  /**
   * Batches at 0 or below are hidden and deleted by whichever client notices first (DESIGN 8.5, invariant 1). It is
   * background work nobody asked for, so a refusal isn't shown, and a batch whose clean-up the server refused isn't
   * tried again by this page (after v1, review REL-11: a batch the rules wouldn't let go was retried several times a
   * second with a message each time). A batch whose clean-up hasn't been answered isn't tried twice.
   */
  async deleteEmptyBatches(householdId: string, actor: Actor, data: PantryData): Promise<void> {
    const empty = this.cleanups.toTry(data.batches.filter((b) => b.quantity <= 0 && !b.pendingSync).map((b) => b.id));
    if (empty.length === 0) return;
    const changes = empty.map((batchId): PantryChange => ({ type: 'pantry.deleteBatch', batchId }));
    const answered = (refusal: AppError | null) => this.cleanups.answered(empty, refusal !== null);
    if (this.writer.applyQuietly) {
      await this.writer.applyQuietly(householdId, actor, changes, answered);
    } else {
      await this.writer.apply(householdId, actor, changes);
      answered(null);
    }
  }
}

/** The sheet only sets Keep at least; leaving it empty keeps what the product already has. */
function withKeepAtLeast(
  product: Product,
  min: number | null,
  autoAdd: boolean,
  buy: number | null,
  before: Product,
): Product {
  if (min === null) return product;
  const raised = before.minQuantity === null || min > before.minQuantity;
  return {
    ...product,
    minQuantity: min,
    autoAddToGrocery: autoAdd,
    buyQuantity: buy,
    restockArmed: product.restockArmed || raised,
  };
}
