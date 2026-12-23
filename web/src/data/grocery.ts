// Grocery lists and items (feature/grocery/data in the app): the list names, changes-only item listeners and the
// writes of GroceryChange.
import {
  collection,
  deleteField,
  doc,
  getDocFromCache,
  getDocFromServer,
  getDocsFromServer,
  increment,
  serverTimestamp,
  type DocumentSnapshot,
  type Firestore,
  type WriteBatch,
} from 'firebase/firestore';
import { distinctUntilChanged, map, NEVER, switchMap, type Observable } from 'rxjs';
import { deepEqual } from '../core/deepEqual';
import {
  GroceryRules,
  isGroceryChange,
  itemSourceOf,
  STORE_LOCATION_DEFAULTS,
  type GroceryItem,
  type GroceryList,
  type GroceryRepository,
  type StoreLocation,
} from '../domain/grocery/models';
import { CATEGORIES, categoryOf, isPantryChange, unitOf, type Category } from '../domain/pantry/models';
import { lostRace, type AppError } from '../core/errors';
import { NameKey } from '../domain/pantry/rules';
import { compareStrings } from '../domain/time';
import type { Actor, HouseholdChange } from '../domain/write';
import { cachedLiveDocuments, changedFields, liveDocuments, Stamps, Tombstones, type SyncLog } from './delta-sync';
import type { FirebaseSdk } from './firebase';
import { mapped, querySnapshots, retryAfterOwnWrites } from './firestore-rx';
import { activity } from './pantry';
import type { ChangeMapper } from './writer';
import { capTo, ReadCaps } from '../domain/caps';
import { SharedByKey, STOP_TIMEOUT_MS } from '../domain/shared';
import { list as entries, mapEach, millis, num, str as text } from './fields';

export const lists = (hid: string) => `households/${hid}/groceryLists`;
export const items = (hid: string, listId: string) => `households/${hid}/groceryLists/${listId}/items`;

function parseStoreLocation(raw: unknown): StoreLocation | null {
  if (!raw || typeof raw !== 'object') return null;
  const m = raw as Record<string, unknown>;
  const lat = num(m.lat);
  const lng = num(m.lng);
  if (lat === null || lng === null || lat < -90 || lat > 90 || lng < -180 || lng > 180) return null;
  const rawRadius = num(m.radiusMeters);
  const radiusMeters =
    rawRadius !== null
      ? Math.max(
          STORE_LOCATION_DEFAULTS.minRadiusMeters,
          Math.min(STORE_LOCATION_DEFAULTS.maxRadiusMeters, Math.round(rawRadius)),
        )
      : STORE_LOCATION_DEFAULTS.radiusMeters;
  const name = capTo((text(m.name) ?? '').trim(), STORE_LOCATION_DEFAULTS.maxNameLength);
  return {
    ...(name ? { name } : {}),
    address: (text(m.address) ?? '').slice(0, 120),
    lat,
    lng,
    radiusMeters,
    autoInStore: m.autoInStore !== false,
    exitUnpack: m.exitUnpack !== false,
  };
}

export function toList(s: DocumentSnapshot): GroceryList {
  const order = entries(s.get('aisleOrder'));
  const storeLocation = parseStoreLocation(s.get('storeLocation'));
  return {
    id: s.id,
    name: capTo(text(s.get('name')) ?? '', ReadCaps.LIST_NAME),
    isDefault: s.get('isDefault') === true,
    aisleOrder: order.filter((c): c is Category => (CATEGORIES as readonly unknown[]).includes(c)),
    ...(storeLocation ? { storeLocation } : {}),
  };
}

/** The default list first, then by name. */
const toLists = (docs: DocumentSnapshot[]): GroceryList[] =>
  mapEach(docs, toList).sort(
    (a, b) => Number(b.isDefault) - Number(a.isDefault) || compareStrings(a.name.toLowerCase(), b.name.toLowerCase()),
  );

// New fields are optional on read with defaults (DESIGN 8.1); `checked` absent means false (DESIGN 8.2).
export function toItem(s: DocumentSnapshot): GroceryItem {
  const unit = s.get('unit');
  const category = s.get('category');
  return {
    id: s.id,
    name: capTo(text(s.get('name')) ?? '', ReadCaps.NAME),
    // Keys written before one whitespace definition (after v1, WEB-06) are normalised here, not migrated.
    nameKey: NameKey.of(text(s.get('nameKey')) ?? ''),
    quantity: num(s.get('quantity')),
    unit: typeof unit === 'string' ? unitOf(unit) : null,
    note: text(s.get('note')),
    category: typeof category === 'string' ? categoryOf(category) : null,
    checked: s.get('checked') === true,
    checkedBy: text(s.get('checkedBy')),
    source: itemSourceOf(s.get('source')),
    productId: text(s.get('productId')),
    recipeId: text(s.get('recipeId')),
    createdBy: text(s.get('createdBy')),
    createdAt: millis(s, 'createdAt'),
    pendingSync: s.metadata.hasPendingWrites,
    aliasOf: text(s.get('aliasOf')),
  };
}

export class FirestoreGroceryRepository implements GroceryRepository {
  /** One pair of item listeners per list and phone, shared by every screen (after v1, DESIGN 9.1). */
  private readonly sharedItems: SharedByKey<string, GroceryItem[]>;

  constructor(
    private readonly sdk: FirebaseSdk,
    private readonly log: SyncLog,
    stopTimeoutMs: number = STOP_TIMEOUT_MS,
    /** Emits while the page is off screen: the listeners then stop without waiting (domain/shared). */
    stopAtOnce$: Observable<unknown> = NEVER,
  ) {
    this.sharedItems = new SharedByKey(stopTimeoutMs, stopAtOnce$);
  }

  observeLists(householdId: string): Observable<GroceryList[]> {
    return this.sdk.instance$.pipe(
      switchMap((db) => querySnapshots(collection(db, lists(householdId))).pipe(retryAfterOwnWrites(db))),
      map((snapshot) => toLists(snapshot.docs)),
      distinctUntilChanged(deepEqual),
    );
  }

  observeCachedLists(householdId: string): Observable<GroceryList[]> {
    return this.sdk.instance$.pipe(
      switchMap((db) => cachedLiveDocuments(collection(db, lists(householdId)))),
      map(toLists),
      distinctUntilChanged(deepEqual),
    );
  }

  // Changes-only listeners (DESIGN 9.8); each item keeps its pending-sync flag from the cache.
  observeItems(householdId: string, listId: string): Observable<GroceryItem[]> {
    return this.sharedItems.get(items(householdId, listId), () =>
      this.sdk.instance$.pipe(
        switchMap((db) => liveDocuments(db, collection(db, items(householdId, listId)), this.log)),
        map((live) => mapEach(live.documents, toItem)),
        distinctUntilChanged(deepEqual),
      ),
    );
  }

  async isCached(householdId: string, listId: string, itemId: string): Promise<boolean> {
    try {
      const snapshot = await getDocFromCache(doc(this.sdk.current, items(householdId, listId), itemId));
      return snapshot.exists() && !Tombstones.is(snapshot);
    } catch {
      return false; // not in the cache at all
    }
  }

  async itemIds(householdId: string, listId: string): Promise<string[]> {
    const snapshot = await mapped(getDocsFromServer(collection(this.sdk.current, items(householdId, listId))));
    return snapshot.docs.map((d) => d.id);
  }
}

/** Every field written explicitly, nulls included (DESIGN 8.1). */
const itemFields = (item: GroceryItem) => ({
  name: item.name,
  nameKey: item.nameKey,
  quantity: item.quantity,
  unit: item.unit,
  note: item.note,
  category: item.category,
  checked: item.checked,
  checkedBy: item.checkedBy,
  checkedAt: null,
  source: item.source,
  productId: item.productId,
  recipeId: item.recipeId,
  aliasOf: item.aliasOf,
});

/** The items a refusal reads at most to find the one another phone removed first. */
const MAX_ITEMS_READ = 10;

/** Firestore writes for GroceryChange (GroceryChangeMapper). */
export const groceryMapper: ChangeMapper = {
  /**
   * The rules refuse an item created under a deleted list, and a second tombstone on an item (DESIGN 8.5): Add to
   * pantry or a removal on two phones, or an add as another member deletes the list. Reads the list, then up to
   * MAX_ITEMS_READ of the removed items, from the server.
   */
  async whyRefused(db: Firestore, hid: string, chunk: HouseholdChange[]): Promise<AppError | null> {
    const listExists = async (listId: string) => (await getDocFromServer(doc(db, lists(hid), listId))).exists();
    const changes = chunk.filter(isGroceryChange);
    const added = changes.find((c) => c.type === 'grocery.createItem' || c.type === 'grocery.restoreItem');
    if (added && 'listId' in added && !(await listExists(added.listId))) return lostRace('listDeleted');
    const removed = changes
      .flatMap((c) => (c.type === 'grocery.deleteItem' && c.tombstone ? [c] : []))
      .slice(0, MAX_ITEMS_READ);
    for (const change of removed) {
      const snapshot = await getDocFromServer(doc(db, items(hid, change.listId), change.itemId));
      if (!snapshot.exists()) {
        if (!(await listExists(change.listId))) return lostRace('listDeleted');
        continue;
      }
      if (Tombstones.is(snapshot)) {
        return lostRace(chunk.some(isPantryChange) ? 'addedToPantry' : 'removed', text(snapshot.get('updatedBy')));
      }
    }
    return null;
  },
  write(batch: WriteBatch, db: Firestore, hid: string, actor: Actor, change: HouseholdChange): boolean {
    if (!isGroceryChange(change)) return false;
    const list = (id: string) => doc(db, lists(hid), id);
    const item = (listId: string, id: string) => doc(db, items(hid, listId), id);
    const stamp = Stamps.updated(actor);
    switch (change.type) {
      case 'grocery.createList':
        batch.set(list(change.list.id), {
          name: change.list.name,
          isDefault: change.list.isDefault,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        break;
      case 'grocery.renameList':
        batch.update(list(change.listId), { name: change.name, updatedAt: serverTimestamp() });
        break;
      case 'grocery.setAisleOrder':
        batch.update(list(change.listId), { aisleOrder: change.order, updatedAt: serverTimestamp() });
        break;
      case 'grocery.setStoreLocation':
        batch.update(list(change.listId), {
          storeLocation: change.storeLocation
            ? {
                // Left out when empty, so Undo writes a store from before names back as it was.
                ...(change.storeLocation.name ? { name: change.storeLocation.name } : {}),
                address: change.storeLocation.address,
                lat: change.storeLocation.lat,
                lng: change.storeLocation.lng,
                radiusMeters: change.storeLocation.radiusMeters,
                autoInStore: change.storeLocation.autoInStore,
                exitUnpack: change.storeLocation.exitUnpack,
              }
            : null,
          updatedAt: serverTimestamp(),
        });
        break;
      case 'grocery.deleteList':
        batch.delete(list(change.listId));
        break;
      case 'grocery.createItem':
        batch.set(item(change.listId, change.item.id), {
          ...itemFields(change.item),
          ...Stamps.created(actor),
          ...stamp,
        });
        break;
      // Undo removes the tombstone and nothing else (DESIGN 8.6): checked, who checked it, its creator and fields a
      // newer app added stay as the server has them.
      case 'grocery.restoreItem':
        batch.set(item(change.listId, change.item.id), Tombstones.restore(actor), { merge: true });
        break;
      case 'grocery.updateItem': {
        const changed = changedFields(change.before, change.after);
        if (Object.keys(changed).length > 0) batch.update(item(change.listId, change.itemId), { ...changed, ...stamp });
        break;
      }
      case 'grocery.renameItem':
        batch.update(item(change.listId, change.itemId), {
          name: change.name,
          nameKey: change.nameKey,
          productId: change.productId,
          ...stamp,
        });
        break;
      case 'grocery.addToItem':
        batch.update(item(change.listId, change.itemId), { quantity: increment(change.delta), ...stamp });
        break;
      case 'grocery.setChecked':
        batch.update(item(change.listId, change.itemId), {
          checked: change.checked,
          checkedBy: change.checked ? actor.uid : null,
          checkedAt: change.checked ? serverTimestamp() : null,
          ...stamp,
        });
        break;
      // A tombstone, so other phones' change listeners see the deletion (DESIGN 9.8).
      case 'grocery.deleteItem':
        if (change.tombstone) batch.set(item(change.listId, change.itemId), Tombstones.fields(actor), { merge: true });
        else batch.delete(item(change.listId, change.itemId));
        break;
      case 'grocery.logEvent':
        batch.set(doc(db, activity(hid), change.eventId), {
          type: change.event,
          actorUid: actor.uid,
          actorName: actor.name,
          params: { name: change.name, listName: change.listName, count: change.count },
          createdAt: serverTimestamp(),
        });
        break;
      case 'grocery.upsertLowStock': {
        // Merge-write. A live item keeps its `checked` (one already in the cart stays checked); a new item, or a
        // tombstone coming back (one left by Add to pantry is still checked), starts unchecked (DESIGN 9.6). No
        // createdBy: the rules would refuse a second phone's identical write naming another creator, so two phones
        // writing the same item at once both succeed (a tombstone keeps its old creator).
        const fields = {
          name: change.name,
          nameKey: change.nameKey,
          unit: change.unit,
          category: change.category,
          source: 'low_stock',
          productId: change.productId,
          quantity: change.quantity,
          // Coming back after being removed: no longer a tombstone.
          [Tombstones.FIELD]: deleteField(),
          ...stamp,
        };
        const created = change.writeCreated
          ? {
              createdAt: serverTimestamp(),
              note: null,
              recipeId: null,
              aliasOf: null,
              checked: false,
              checkedBy: null,
              checkedAt: null,
            }
          : {};
        batch.set(
          item(change.listId, GroceryRules.lowStockItemId(change.productId)),
          { ...fields, ...created },
          {
            merge: true,
          },
        );
        break;
      }
    }
    return true;
  },
};
