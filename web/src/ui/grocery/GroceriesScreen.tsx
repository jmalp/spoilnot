import { NameCase } from '../../domain/pantry/nameCase';
import { AddMany, type ManyLine } from '../../domain/grocery/addMany';
import { BuyHints } from '../../domain/grocery/buyHints';
import { AddManySheet, buyHintText } from './AddManySheet';
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { catchError, combineLatest, firstValueFrom, map, of, startWith, timeout } from 'rxjs';
import { useSessionDraft } from '../../core/drafts';
import { messageId } from '../../core/errors';
import { useHeldWhileScrolling } from '../../core/holdWhileScrolling';
import { useKeepUnchanged } from '../../core/keepUnchanged';
import { useLoadRetry, useObservable, useToday } from '../../core/hooks';
import { retryLoading } from '../../domain/load';
import { plural, str } from '../../core/i18n';
import { mergeSkippedGroceryKeys } from '../../core/preferences';
import { useRemoteChanges } from '../../core/remoteChanges';
import { useHouseholdSession, usePreferences, useServices } from '../../core/services';
import { ShoppingTrip, StoreOrder } from '../../domain/grocery/aisles';
import { GroceryRules, type GroceryItem, type GroceryList } from '../../domain/grocery/models';
import { RestockEngine } from '../../domain/grocery/restock';
import { watchShoppers, type StoreVisitors } from '../../domain/grocery/shoppers';
import {
  AddToPantryRules,
  canIncrease,
  GroceryLayout,
  parseQuickAdd,
  type PantryEntry,
  type QuickAdd,
  type QuickAddResult,
} from '../../domain/grocery/service';
import type { PantryData } from '../../domain/pantry/models';
import { NameKey } from '../../domain/pantry/rules';
import type { Undo } from '../../domain/write';
import {
  Button,
  Dialog,
  Fab,
  Icon,
  IconButton,
  LabelChip,
  Menu,
  MenuDivider,
  MenuItem,
  PillField,
  Progress,
  TextField,
  VoiceButton,
  WavyProgress,
  useSnackbars,
} from '../kit';
import { amountText, categoryLabel, unitLabel } from '../pantry/labels';
import { EmptyState, LoadError, OfflineBanner, PaneHint, TabScaffold } from '../Scaffold';
import { SHORTCUTS, shortcutProps } from '../shortcuts';
import { isLargeText } from '../../theme/textScale';
import { useWide } from '../wide';
import { AddToPantryDrafts, type AddToPantryDraft } from './addToPantryDrafts';
import { AddToPantrySheet, EditGroceryItemSheet } from './GroceryForms';
import { GroceryRow } from './GroceryRow';
import { ShoppersCard, shoppersTag } from './ShoppersPieces';
import { StoreLocationDialog } from './StoreLocationDialog';
import '../pantry/pantry.css';
import { LocationNotice, StoreHeader } from './StorePieces';
import './grocery.css';

const EMPTY_PANTRY: PantryData = { products: [], batches: [], fromCache: true };
const NO_ITEMS: GroceryItem[] = [];
/** An item's key, for keeping unchanged items across snapshots (review WEB-13). */
const itemId = (item: GroceryItem) => item.id;
/** Someone else's item is announced when it was added this recently. */
const ANNOUNCE_WITHIN_MS = 2 * 60_000;

type ListDialog = 'create' | 'rename' | 'delete';

/** The Groceries tab (DESIGN 5.3). */
export function GroceriesScreen({
  onOpenSettings,
  joinRequests,
  listId,
  onSelectList,
  onOpenPantry,
  deepLink = null,
  startAdding = false,
  onStartedAdding,
  onDeepLinkConsumed,
}: {
  onOpenSettings: () => void;
  joinRequests: number;
  /** The chosen list, kept by the shell as the app's view model keeps it; null for the default list. */
  listId: string | null;
  onSelectList: (id: string | null) => void;
  onOpenPantry?: () => void;
  /** Opens with the cursor in Add an item (Home's floating button). */
  startAdding?: boolean;
  onStartedAdding?: () => void;
  deepLink?: { openCheckout?: boolean; quickAddItems?: string[] } | null;
  onDeepLinkConsumed?: () => void;
}) {
  const me = useHouseholdSession();
  const { grocery, groceryService, pantry, households, clock, preferences, storeMode } = useServices();
  const prefs = usePreferences();
  const rememberedSkipped = useMemo(() => new Set(prefs.skippedGroceryKeys), [prefs.skippedGroceryKeys]);
  const snackbars = useSnackbars();
  const today = useToday(clock);
  const hid = me.householdId;
  const actor = useMemo(() => ({ uid: me.user.uid, name: me.displayName }), [me]);

  // A failed listener keeps what it had and listens again, saying "Couldn't load. Retry" meanwhile (DESIGN 6.7): an
  // empty answer here left the tab loading when the quota ran out (after v1, WEB-04).
  const { load, failed: loadFailed } = useLoadRetry();
  const lists = useObservable<GroceryList[] | null>(
    useMemo(() => grocery.observeLists(hid).pipe(retryLoading(load)), [grocery, hid, load]),
    null,
  );
  const list = lists?.find((l) => l.id === listId) ?? lists?.find((l) => l.isDefault) ?? lists?.[0] ?? null;
  // null while loading; the list's items while it is visible (DESIGN 9.1), with the list they belong to: right after
  // a switch the old list's items still show until the new list's arrive.
  const shownListId = list?.id ?? null;
  const loaded = useObservable<{ listId: string; items: GroceryItem[] } | null>(
    useMemo(
      () =>
        shownListId
          ? grocery.observeItems(hid, shownListId).pipe(
              map((items) => ({ listId: shownListId, items })),
              retryLoading(load),
            )
          : of(null),
      [grocery, hid, shownListId, load],
    ),
    null,
  );
  const items = loaded?.items ?? null;
  const itemsListId = loaded?.listId ?? null;
  const pantryData = useObservable<PantryData>(
    useMemo(() => pantry.observe(hid).pipe(retryLoading(load, EMPTY_PANTRY)), [pantry, hid, load]),
    EMPTY_PANTRY,
  );
  const members = useObservable<Map<string, string>>(
    useMemo(
      () =>
        households.observeMembers(hid).pipe(
          map((all) => new Map(all.map((m) => [m.uid, m.displayName]))),
          retryLoading(undefined, new Map<string, string>()),
        ),
      [households, hid],
    ),
    new Map(),
  );
  const customLocations = useObservable<string[]>(
    useMemo(
      () =>
        households.observeHousehold(hid).pipe(
          map((h) => h?.customLocations ?? []),
          retryLoading(undefined, [] as string[]),
        ),
      [households, hid],
    ),
    [],
  );

  // Store mode (DESIGN 20.15) shows on the store's own list; only the phone's location starts and ends it.
  const stay = useObservable(storeMode.stay$, null);
  const store = stay !== null && stay.listId === list?.id ? stay : null;
  // Who shops where (DESIGN 20.16). While someone else shops this list and you don't, the cart is theirs.
  const myUid = me.user.uid;
  const shoppers = useObservable<StoreVisitors[]>(
    useMemo(
      () =>
        watchShoppers(households.observeMembers(hid), grocery.observeLists(hid), myUid, storeMode.stay$, clock).pipe(
          retryLoading<StoreVisitors[]>(undefined, []),
        ),
      [households, grocery, storeMode, clock, hid, myUid],
    ),
    [],
  );
  const othersHere = shoppers.find((s) => s.listId === list?.id && s.others.length > 0) ?? null;
  const cartIsTheirs = othersHere !== null && store === null;
  const access = useObservable(storeMode.access$, null);
  const locationOff = access === 'off' && prefs.autoGeofence && list?.storeLocation?.autoInStore === true;
  const turnOnLocation = () =>
    void storeMode.turnOnLocation().then((allowed) => {
      if (!allowed) snackbars.show(str('grocery_store_location_denied'));
    });

  const [text, setText] = useState('');
  const [cartOpen, setCartOpen] = useState(true);
  useEffect(() => {
    if (startAdding) onStartedAdding?.();
  }, [startAdding, onStartedAdding]);
  const [editingStore, setEditingStore] = useState(false);
  // The open Add to pantry sheet's draft, kept through a reload (after v1, REL-08); null while it is closed.
  const [many, setMany] = useState<ManyLine[] | null>(null);
  const [shopping, setShopping] = useSessionDraft<AddToPantryDraft | null>(
    `addToPantry.${hid}`,
    AddToPantryDrafts.parse,
    null,
  );
  // A sheet restored after a reload brings back its list, which the shell does not keep; a deleted list closes it.
  const restoring = useRef(shopping !== null);
  useEffect(() => {
    if (!restoring.current || lists === null) return;
    restoring.current = false;
    if (shopping === null || shopping.listId === list?.id) return;
    if (lists.some((l) => l.id === shopping.listId)) onSelectList(shopping.listId);
    else setShopping(null);
  }, [lists, list, shopping, onSelectList, setShopping]);
  const [editing, setEditing] = useState<GroceryItem | null>(null);
  const [moving, setMoving] = useState<GroceryItem | null>(null);
  const [dialog, setDialog] = useState<ListDialog | null>(null);
  const [duplicate, setDuplicate] = useState<{
    result: Extract<QuickAddResult, { kind: 'alreadyOnList' }>;
    text: string;
  } | null>(null);
  const [otherListDuplicate, setOtherListDuplicate] = useState<{
    otherList: GroceryList;
    existing: GroceryItem;
    text: string;
  } | null>(null);
  // This phone's shopping trip, for learning the store's aisle order.
  const [trip] = useState(() => new ShoppingTrip(() => clock.now()));

  // Items keep their object from snapshot to snapshot while their data is the same, so memoized rows skip (WEB-13).
  const shown = useKeepUnchanged(items ?? NO_ITEMS, itemId);
  const aisleOrder = list?.aisleOrder;
  const view = useMemo(() => {
    const layout = GroceryLayout.of(shown);
    return { ...layout, aisles: StoreOrder.sort(layout.aisles, aisleOrder ?? []) };
  }, [shown, aisleOrder]);
  // Why the aisles move, once per phone (after v1, UX-08): once this list has learned an order and has two aisles.
  const aisleHint = !usePreferences().aisleHintDone && (aisleOrder ?? []).length > 0 && view.aisles.length >= 2;
  // Rows another phone changed get a short highlight (DESIGN 6.4), told one list at a time: another list's rows are
  // not new (after v1, 2026-11-18; switching lists highlighted every row of both).
  const remote = useRemoteChanges(
    shown,
    (i) => i.id,
    (i) => i.pendingSync,
    (i) => ({ ...i, pendingSync: false }),
    itemsListId,
  );

  // "Sam added Eggs" when someone else adds to the list being viewed (DESIGN 9.2). Only items added in the last
  // minutes: a phone whose cache starts empty would otherwise announce every item already on the list.
  const known = useRef<{ listId: string; ids: Set<string> } | null>(null);
  useEffect(() => {
    if (items === null || itemsListId === null) return;
    const before = known.current;
    if (before && before.listId === itemsListId) {
      const recent = clock.now() - ANNOUNCE_WITHIN_MS;
      for (const item of items) {
        if (before.ids.has(item.id) || !item.createdBy || item.createdBy === me.user.uid) continue;
        if (item.createdAt !== null && item.createdAt < recent) continue;
        const who = members.get(item.createdBy);
        if (who) snackbars.show(str('grocery_someone_added', who, item.name));
      }
    }
    known.current = { listId: itemsListId, ids: new Set(items.map((i) => i.id)) };
  }, [items, itemsListId, members, me.user.uid, snackbars, clock]);

  const failed = (e: unknown) => snackbars.show(str(messageId(e)));
  const act = (work: () => Promise<unknown>) => void work().catch(failed);
  // What the rows' handlers need, read when tapped, so the handlers keep their identity across snapshots (WEB-13).
  const latest = useRef({ list, actor, hid, snackbars, groceryService, trip });
  useEffect(() => {
    latest.current = { list, actor, hid, snackbars, groceryService, trip };
  });
  /** A destructive action: its Undo is offered with [message]. */
  const productNames = pantryData.products.map((p) => p.name);
  const actUndo = (work: () => Promise<Undo | null>, message: string) =>
    void work().then((undo) => {
      if (undo) snackbars.showUndo(message, () => void groceryService.undo(hid, actor, undo));
    }, failed);

  // The list and its own items are both here: an add checks Already on the list against the list it goes to. Right
  // after a household is created its lists listener can wait for the creation to reach the server, and right after a
  // switch the old list's items still show (after v1, 2026-12-05).
  const ready = list !== null && itemsListId === list.id;
  // What was added before then, made once they are; the field keeps the text meanwhile. Before, it was dropped.
  const pendingAdd = useRef<string | null>(null);
  const quickAdd = (value: string, addAnyway = false) => {
    if (value.trim() === '') return;
    if (!ready) {
      pendingAdd.current = value;
      return;
    }
    void (async () => {
      try {
        if (!addAnyway && lists && lists.length > 1) {
          const parsed = parseQuickAdd(value);
          const key = NameKey.of(parsed.name);
          if (prefs.autoRouteStore && key !== '') {
            const product = pantryData.products.find((p) => p.nameKey === key) ?? null;
            const preferred =
              product?.preferredListId && product.preferredListId !== list.id
                ? (lists.find((l) => l.id === product.preferredListId) ?? null)
                : null;
            if (preferred) {
              const targetItems = await firstValueFrom(
                grocery.observeItems(hid, preferred.id).pipe(
                  timeout(1_500),
                  catchError(() => of([] as GroceryItem[])),
                ),
              );
              const routed = await groceryService.quickAdd(hid, actor, preferred.id, value, targetItems, pantryData, {
                addAnyway: false,
                listName: preferred.name,
              });
              if (routed.kind === 'added') {
                setText('');
                snackbars.show(str('grocery_auto_routed', parsed.name, preferred.name));
                return;
              }
              setOtherListDuplicate({ otherList: preferred, existing: routed.existing, text: value });
              return;
            }
          }
          const onCurrent = shown.some((i) => !i.checked && i.nameKey === key);
          if (!onCurrent && key !== '') {
            for (const other of lists.filter((l) => l.id !== list.id)) {
              const otherItems = await firstValueFrom(
                grocery.observeItems(hid, other.id).pipe(
                  timeout(1_500),
                  catchError(() => of([] as GroceryItem[])),
                ),
              );
              const match = otherItems.find((i) => !i.checked && i.nameKey === key);
              if (match) {
                setOtherListDuplicate({ otherList: other, existing: match, text: value });
                return;
              }
            }
          }
        }
        const result = await groceryService.quickAdd(hid, actor, list.id, value, shown, pantryData, {
          addAnyway,
          listName: list.name,
        });
        if (result.kind === 'added') {
          setText('');
          // Said only when there is something worth knowing; otherwise the new row is enough.
          const name = parseQuickAdd(value).name;
          const hint = BuyHints.of(name, pantryData, today);
          if (hint) {
            const shownName = NameCase.title(name);
            snackbars.showUndo(
              hint.thrown !== null
                ? str('grocery_added_thrown', shownName, String(hint.thrown))
                : str('grocery_added_have', shownName),
              () => void groceryService.undo(hid, actor, result.undo),
            );
          }
        } else setDuplicate({ result, text: value });
      } catch (e: unknown) {
        failed(e);
      }
    })();
  };
  const latestQuickAdd = useRef(quickAdd);
  useEffect(() => {
    latestQuickAdd.current = quickAdd;
  });
  useEffect(() => {
    const value = pendingAdd.current;
    if (value === null || !ready) return;
    pendingAdd.current = null;
    latestQuickAdd.current(value);
  }, [ready]);

  // Apply deep links (share-sheet quick-add items, or unpacking after leaving a store) once ready.
  useEffect(() => {
    if (!deepLink || !ready || !list) return;
    onDeepLinkConsumed?.();
    const { openCheckout, quickAddItems } = deepLink;
    const targetList = list;
    const currentItems = shown;
    void Promise.resolve().then(async () => {
      if (openCheckout) setShopping(AddToPantryDrafts.open(targetList.id));
      if (quickAddItems && quickAddItems.length > 0) {
        let added = 0;
        for (const raw of quickAddItems) {
          try {
            const res = await groceryService.quickAdd(hid, actor, targetList.id, raw, currentItems, pantryData, {
              addAnyway: false,
              listName: targetList.name,
            });
            if (res.kind === 'added') added++;
          } catch {
            // Skip invalid shared line and keep processing the rest.
          }
        }
        if (added > 0) snackbars.show(plural('grocery_added_many', added, added, targetList.name));
      }
    });
  }, [
    deepLink,
    ready,
    list,
    onDeepLinkConsumed,
    setShopping,
    shown,
    groceryService,
    hid,
    actor,
    pantryData,
    snackbars,
  ]);

  const toggle = useCallback((item: GroceryItem) => {
    const { list, actor, hid, snackbars, groceryService, trip } = latest.current;
    if (!list) return;
    void (async () => {
      await groceryService.setChecked(hid, actor, list.id, item, !item.checked);
      // Learn the store's aisle order from the order things go into the cart (DESIGN 5.3).
      if (!item.checked) {
        const aisle = item.category ?? 'other';
        const learned = StoreOrder.learn(list.aisleOrder, trip.checked(list.id, aisle), aisle);
        if (learned) await groceryService.setAisleOrder(hid, actor, list, learned);
      }
    })().catch((e: unknown) => snackbars.show(str(messageId(e))));
  }, []);
  const remove = useCallback((item: GroceryItem) => {
    const { list, actor, hid, snackbars, groceryService } = latest.current;
    if (!list) return;
    groceryService.delete(hid, actor, list.id, item).then(
      (undo) => {
        if (undo) {
          snackbars.showUndo(str('grocery_deleted', item.name), () => void groceryService.undo(hid, actor, undo));
        }
      },
      (e: unknown) => snackbars.show(str(messageId(e))),
    );
  }, []);

  const addedBy = (item: GroceryItem) =>
    item.createdBy && item.createdBy !== me.user.uid && item.source === 'manual'
      ? (members.get(item.createdBy) ?? null)
      : null;
  const checkedBy = (item: GroceryItem) =>
    item.checked && item.checkedBy && item.checkedBy !== me.user.uid ? (members.get(item.checkedBy) ?? null) : null;
  const hasOtherLists = (lists?.length ?? 0) > 1;
  // Each row gets only its own facts and the same handlers every time, so it redraws only when they change (WEB-13).
  const rowProps = (item: GroceryItem) => ({
    item,
    backInStock: RestockEngine.isBackInStock(item, pantryData),
    addedBy: addedBy(item),
    checkedBy: checkedBy(item),
    highlight: remote.has(item.id),
    inStoreMode: store !== null,
    onToggle: toggle,
    onDelete: remove,
    onEdit: setEditing,
    onMove: hasOtherLists ? setMoving : undefined,
  });
  // Worked out when what is typed or the list changes, not on every render (review PERF-04's web half).
  const suggestions = useMemo(() => GroceryLayout.suggestions(text, shown, pantryData), [text, shown, pantryData]);

  const checkedCount = view.inCart.length;
  const totalCount = shown.length;
  const unpacking = useRef(false);
  /** Adds the cart to the pantry; the message says how much, and has Undo and View in Pantry (LOGIC-10). */
  const unpack = async (entries: PantryEntry[], skipped: GroceryItem[]) => {
    if (!list || unpacking.current) return;
    unpacking.current = true;
    const added = entries.length;
    const message =
      added > 0 && skipped.length > 0
        ? str('grocery_added_skipped_summary', added, skipped.length)
        : added === 0
          ? str('grocery_skipped_removed')
          : plural(entries.some((e) => e.estimated) ? 'grocery_added_estimates' : 'grocery_added_count', added, added);
    try {
      const undo = await groceryService.addToPantry(hid, actor, list.id, entries, skipped, pantryData);
      preferences.set({
        skippedGroceryKeys: mergeSkippedGroceryKeys(
          prefs.skippedGroceryKeys,
          skipped.map((i) => i.nameKey),
          entries.map((e) => e.item.nameKey),
        ),
      });
      setShopping(null);
      if (undo) {
        snackbars.showUndo(
          message,
          () => void groceryService.undo(hid, actor, undo),
          added > 0 && onOpenPantry ? { label: str('grocery_view_in_pantry'), run: onOpenPantry } : undefined,
        );
      }
    } catch (e: unknown) {
      failed(e);
    } finally {
      unpacking.current = false;
    }
  };
  /** Unpack (DESIGN 5.3): in one tap, or with the sheet when an item needs a look. */
  const startUnpack = () => {
    if (!list) return;
    const plan = ready ? AddToPantryRules.withoutAsking(view.inCart, pantryData, today, rememberedSkipped) : null;
    if (plan) void unpack(plan.entries, plan.skipped);
    else setShopping(AddToPantryDrafts.open(list.id));
  };
  // In a wide window In cart stays pinned in a right-hand pane beside the 2-column aisles (with wavy progress & Unpack).
  const wide = useWide();
  const clearChecked = () =>
    list && actUndo(() => groceryService.clearChecked(hid, actor, list.id, shown), str('grocery_cleared'));
  const cartAside =
    wide && items !== null && items.length > 0 ? (
      <div className="sn-aside-slot">
        {checkedCount > 0 ? (
          <section
            className="sn-cart-pane"
            aria-label={plural('grocery_in_cart', checkedCount, checkedCount)}
            data-testid="groceries_cart_pane"
          >
            <div className="sn-cart-pane__header" data-testid="cart_header">
              <div className="sn-cart-pane__top">
                <div className="sn-cart-pane__lead">
                  <span className="sn-cart-pane__icon" aria-hidden>
                    <Icon name="round/shopping_cart" size={20} />
                  </span>
                  <div className="sn-cart-pane__titles">
                    <h2 className="sn-cart-header__heading">
                      <button
                        type="button"
                        className="sn-cart-header__toggle m3-state"
                        aria-expanded={cartOpen}
                        onClick={() => setCartOpen(!cartOpen)}
                      >
                        <span className="t-group-heading sn-cart-header__label">
                          {plural('grocery_in_cart', checkedCount, checkedCount)}
                        </span>
                        <Icon name={cartOpen ? 'round/expand_less' : 'round/expand_more'} />
                      </button>
                    </h2>
                    <span className="t-body-small c-on-surface-variant">
                      {str('grocery_in_store_progress', checkedCount, totalCount)}
                    </span>
                  </div>
                </div>
                {!cartIsTheirs && (
                  <Button variant="text" onClick={clearChecked} data-testid="button_clear_checked">
                    {str('grocery_clear_checked')}
                  </Button>
                )}
              </div>
              <WavyProgress
                progress={totalCount > 0 ? checkedCount / totalCount : 0}
                label={str('grocery_in_store_progress', checkedCount, totalCount)}
              />
              {!cartIsTheirs && (
                <Button full icon="outlined/kitchen" data-testid="button_add_to_pantry" onClick={startUnpack}>
                  {plural('grocery_unpack', checkedCount, checkedCount)}
                </Button>
              )}
            </div>
            {cartOpen && (
              <div className="sn-cart-pane__list">
                <div className="sn-group">
                  {view.inCart.map((item) => (
                    <GroceryRow key={item.id} {...rowProps(item)} />
                  ))}
                </div>
              </div>
            )}
          </section>
        ) : (
          <PaneHint
            icon="outlined/shopping_cart"
            message={str('web_groceries_cart_pane_hint')}
            testId="groceries_cart_hint"
          />
        )}
      </div>
    ) : undefined;
  const leftToBuy = shown.length - checkedCount;
  const toBuy =
    items === null
      ? undefined
      : leftToBuy === 0
        ? str('grocery_all_caught_up')
        : plural('grocery_eyebrow_to_buy', leftToBuy, leftToBuy);
  const setStore =
    list && !list.storeLocation ? (
      isLargeText() ? (
        <IconButton
          icon="round/location_on"
          label={str('grocery_set_store')}
          className="sn-set-store"
          data-testid="grocery_set_store"
          onClick={() => setEditingStore(true)}
        />
      ) : (
        <Button
          variant="tonal"
          icon="round/location_on"
          data-testid="grocery_set_store"
          onClick={() => setEditingStore(true)}
        >
          {str('grocery_set_store')}
        </Button>
      )
    ) : null;
  const listMenu = (
    <ListMenu
      lists={lists ?? []}
      current={list}
      toBuy={items !== null ? leftToBuy : null}
      shoppers={shoppers}
      onSelect={(l) => onSelectList(l.id)}
      onDialog={setDialog}
      onStoreLocation={list ? () => setEditingStore(true) : undefined}
      onResetAisles={
        list && list.aisleOrder.length > 0
          ? () => actUndo(() => groceryService.resetAisleOrder(hid, actor, list), str('grocery_aisles_reset'))
          : undefined
      }
      onAddMany={() => setMany([])}
      onCheckUnpack={
        list && checkedCount > 0 && !cartIsTheirs ? () => setShopping(AddToPantryDrafts.open(list.id)) : undefined
      }
    />
  );
  const quickAddField = (
    <QuickAddField
      text={text}
      onText={setText}
      suggestions={suggestions}
      onAdd={(value) => {
        if (AddMany.isMany(value)) {
          setMany(AddMany.typed(value, productNames));
          setText('');
        } else {
          quickAdd(value.slice(0, GroceryRules.MAX_NAME_LENGTH + 12));
        }
      }}
      onPasteMany={(value) => setMany(AddMany.typed(value, productNames))}
      onSpoken={(said) => {
        const lines = AddMany.spoken(said, productNames);
        // One certain item goes in the field, to look at before it is added.
        if (lines.length > 1 || lines.some((l) => l.unsure)) setMany(lines);
        else setText(lines[0]?.text ?? said.slice(0, GroceryRules.MAX_NAME_LENGTH));
      }}
      startAdding={startAdding}
    />
  );
  return (
    <TabScaffold
      header={
        store && list
          ? (settings) => (
              <StoreHeader
                storeName={store.storeName}
                listName={list.name}
                checkedCount={checkedCount}
                totalCount={totalCount}
                settings={settings}
              >
                {quickAddField}
              </StoreHeader>
            )
          : undefined
      }
      title={wide ? listMenu : str('tab_shop')}
      eyebrow={toBuy}
      actions={setStore}
      onOpenSettings={onOpenSettings}
      joinRequests={joinRequests}
      innerScroll
      testId="screen_groceries"
      wide
      aside={cartAside}
      fab={
        !wide && list && checkedCount > 0 && !cartIsTheirs ? (
          <Fab
            icon="outlined/kitchen"
            label={plural('grocery_unpack', checkedCount, checkedCount)}
            data-testid="fab_add_to_pantry"
            onClick={startUnpack}
          />
        ) : undefined
      }
    >
      {loadFailed ? (
        <LoadError onRetry={() => load.retry()} />
      ) : (
        <OfflineBanner offline={pantryData.fromCache && items !== null} />
      )}
      {!wide && !store && (
        <div className="sn-grocery-list-line">
          {listMenu}
          {toBuy && (
            <span className="t-row-supporting c-on-surface-variant" data-testid="grocery_to_buy">
              {toBuy}
            </span>
          )}
        </div>
      )}
      {!store && <div className="sn-grocery-toolbar">{quickAddField}</div>}
      {locationOff && <LocationNotice onTurnOn={turnOnLocation} />}
      {othersHere && (
        <ShoppersCard visitors={othersHere} inStore={store !== null} got={checkedCount} total={totalCount} />
      )}
      {items === null ? (
        <div className="sn-centered">{!loadFailed && <Progress />}</div>
      ) : items.length === 0 ? (
        <EmptyState icon="outlined/shopping_cart" message={str('grocery_empty')} />
      ) : wide && view.aisles.length === 0 && checkedCount > 0 ? (
        <EmptyState icon="round/check" message={plural('grocery_in_cart', checkedCount, checkedCount)} />
      ) : (
        <GroceryListView
          view={view}
          cartOpen={cartOpen}
          showCart={!wide}
          onToggleCart={() => setCartOpen(!cartOpen)}
          onClear={cartIsTheirs ? undefined : clearChecked}
          row={rowProps}
          aisleHint={aisleHint}
          onAisleHintDone={() => preferences.set({ aisleHintDone: true })}
        />
      )}
      {duplicate && (
        <Dialog
          title={str('grocery_already_title')}
          onDismiss={() => setDuplicate(null)}
          actions={
            <>
              <Button variant="text" onClick={() => setDuplicate(null)}>
                {str('action_cancel')}
              </Button>
              <Button
                variant="text"
                onClick={() => {
                  const typed = duplicate.text;
                  setDuplicate(null);
                  quickAdd(typed, true);
                }}
              >
                {str('grocery_add_anyway')}
              </Button>
              {canIncrease(duplicate.result.request, duplicate.result.existing) && (
                <Button
                  variant="text"
                  data-testid="button_increase"
                  onClick={() => {
                    const { existing, request } = duplicate.result;
                    setDuplicate(null);
                    if (list)
                      act(async () => {
                        await groceryService.increase(hid, actor, list.id, existing, request);
                        setText('');
                      });
                  }}
                >
                  {str('grocery_increase')}
                </Button>
              )}
            </>
          }
        >
          <p className="t-body-medium c-on-surface-variant">
            {alreadyBody(duplicate.result.request, duplicate.result.existing)}
          </p>
        </Dialog>
      )}
      {otherListDuplicate && list && (
        <Dialog
          title={str('grocery_other_list_title')}
          onDismiss={() => setOtherListDuplicate(null)}
          actions={
            <>
              <Button variant="text" onClick={() => setOtherListDuplicate(null)}>
                {str('action_cancel')}
              </Button>
              <Button
                variant="text"
                data-testid="grocery_other_list_add_anyway"
                onClick={() => {
                  const raw = otherListDuplicate.text;
                  setOtherListDuplicate(null);
                  quickAdd(raw, true);
                }}
              >
                {str('grocery_add_here_anyway')}
              </Button>
              <Button
                variant="text"
                data-testid="grocery_other_list_move"
                onClick={() => {
                  const match = otherListDuplicate;
                  setOtherListDuplicate(null);
                  actUndo(
                    async () => {
                      const undo = await groceryService.moveItem(
                        hid,
                        actor,
                        match.otherList.id,
                        list.id,
                        match.existing,
                      );
                      setText('');
                      return undo;
                    },
                    str('grocery_moved_to_list', match.existing.name, list.name),
                  );
                }}
              >
                {str('grocery_move_here')}
              </Button>
            </>
          }
        >
          <p className="t-body-medium c-on-surface-variant">
            {str('grocery_other_list_body', otherListDuplicate.existing.name, otherListDuplicate.otherList.name)}
          </p>
        </Dialog>
      )}
      {many && list && (
        <AddManySheet
          initial={many}
          products={productNames}
          onList={new Set(shown.filter((i) => !i.checked).map((i) => i.nameKey))}
          details={(value) => buyHintText(BuyHints.of(parseQuickAdd(value).name, pantryData, today))}
          onDismiss={() => setMany(null)}
          onAdd={(texts) => {
            void groceryService.addMany(hid, actor, list, texts, pantryData).then((undo) => {
              setMany(null);
              if (undo) {
                const count = undo.changes.length;
                snackbars.showUndo(
                  plural('grocery_added_many', count, count, list.name),
                  () => void groceryService.undo(hid, actor, undo),
                );
              }
            }, failed);
          }}
        />
      )}
      {shopping && list && shopping.listId === list.id && items !== null && (
        <AddToPantrySheet
          items={view.inCart}
          pantry={pantryData}
          today={today}
          imperialFirst={me.units === 'imperial'}
          draft={shopping}
          rememberedSkipped={rememberedSkipped}
          customLocations={customLocations}
          onDraft={(change) => setShopping((d) => (d === null ? d : change(d)))}
          onDismiss={() => setShopping(null)}
          onConfirm={(entries, skipped) => void unpack(entries, skipped)}
        />
      )}
      {editing && list && (
        <EditGroceryItemSheet
          item={editing}
          reason={RestockEngine.reason(editing, pantryData)}
          imperialFirst={me.units === 'imperial'}
          onDismiss={() => setEditing(null)}
          onSave={(edit) => {
            const item = editing;
            setEditing(null);
            act(() => groceryService.edit(hid, actor, list.id, item, edit, pantryData.products));
          }}
        />
      )}
      {moving && list && lists && (
        <Dialog
          title={str('grocery_move_dialog_title', moving.name)}
          onDismiss={() => setMoving(null)}
          actions={
            <Button variant="text" onClick={() => setMoving(null)}>
              {str('action_cancel')}
            </Button>
          }
        >
          <div className="sn-col" style={{ gap: '6px' }}>
            {lists
              .filter((target) => target.id !== list.id)
              .map((target) => (
                <Button
                  key={target.id}
                  variant="tonal"
                  data-testid={`move_to_list_${target.id}`}
                  onClick={() => {
                    const item = moving;
                    setMoving(null);
                    actUndo(
                      () => groceryService.moveItem(hid, actor, list.id, target.id, item),
                      str('grocery_moved_to_list', item.name, target.name),
                    );
                  }}
                >
                  {target.name}
                </Button>
              ))}
          </div>
        </Dialog>
      )}
      {editingStore && list && (
        <StoreLocationDialog
          onLocated={() => void storeMode.turnOnLocation()}
          list={list}
          onDismiss={() => setEditingStore(false)}
          onSave={(location) => {
            setEditingStore(false);
            actUndo(
              () => groceryService.setStoreLocation(hid, actor, list, location),
              str('grocery_store_saved', list.name),
            );
          }}
          onRemove={() => {
            setEditingStore(false);
            actUndo(() => groceryService.setStoreLocation(hid, actor, list, null), str('grocery_store_removed'));
          }}
        />
      )}
      {dialog && (
        <ListDialogs
          dialog={dialog}
          currentName={list?.name ?? ''}
          onDismiss={() => setDialog(null)}
          onCreate={(name) =>
            act(async () => {
              onSelectList(await groceryService.createList(hid, actor, name));
            })
          }
          onRename={(name) => list && act(() => groceryService.renameList(hid, actor, list, name))}
          onDelete={() =>
            list &&
            act(async () => {
              await groceryService.deleteList(hid, actor, list);
              onSelectList(null);
            })
          }
        />
      )}
    </TabScaffold>
  );
}

/**
 * Already on the list: "Add 2 more to the 6 on the list…" (after v1, UX-18); amounts in another unit aren't added
 * together (no conversion, DESIGN 2; LOGIC-08). An item without an amount counts as 1.
 */
function alreadyBody(request: QuickAdd, existing: GroceryItem): string {
  if (canIncrease(request, existing) || existing.unit === null) {
    return str(
      'grocery_already_more',
      amountText(request.quantity ?? 1, request.unit ?? existing.unit),
      amountText(existing.quantity ?? 1, existing.unit),
    );
  }
  const amount = existing.quantity === null ? unitLabel(existing.unit) : amountText(existing.quantity, existing.unit);
  return str('grocery_already_other_unit', existing.name, amount);
}

function GroceryListView({
  view,
  cartOpen,
  showCart = true,
  onToggleCart,
  onClear,
  row,
  addToPantry,
  aisleHint,
  onAisleHintDone,
}: {
  view: ReturnType<typeof GroceryLayout.of>;
  cartOpen: boolean;
  showCart?: boolean;
  onToggleCart: () => void;
  /** Absent while the cart is someone else's. */
  onClear?: () => void;
  row: (item: GroceryItem) => Parameters<typeof GroceryRow>[0];
  /** In a wide window, Add to pantry after Clear cart (DESIGN 18.9). */
  addToPantry?: ReactNode;
  aisleHint: boolean;
  onAisleHintDone: () => void;
}) {
  // Another phone's change waits while the list moves under the finger (DESIGN 6.4, review WEB-11).
  const [scroller, setScroller] = useState<HTMLDivElement | null>(null);
  const shown = useHeldWhileScrolling(view, scroller);
  const inCart = shown.inCart;
  return (
    <div className="sn-pantry-list sn-pantry-list--look sn-grocery-list" data-testid="grocery_list" ref={setScroller}>
      {shown.aisles.map(([category, rows], index) => {
        const label = categoryLabel(category);
        return (
          <section key={category} className="sn-pantry-block" aria-label={label}>
            {/* Pinned while its rows scroll; VoiceOver's rotor jumps from aisle to aisle (A11Y-09). */}
            <h2 className="sn-pantry-heading sn-aisle-header t-group-heading">{label}</h2>
            {/* Under the first aisle's heading, once: why the aisles move (after v1, UX-08). */}
            {index === 0 && aisleHint && <AisleHint onDone={onAisleHintDone} />}
            <div className="sn-group">
              {rows.map((item) => (
                <GroceryRow key={item.id} {...row(item)} />
              ))}
            </div>
          </section>
        );
      })}
      {showCart && inCart.length > 0 && (
        <section
          className="sn-pantry-block sn-cart-block"
          aria-label={plural('grocery_in_cart', inCart.length, inCart.length)}
        >
          <div className="sn-cart-header" data-testid="cart_header">
            {/* A heading, so VoiceOver's rotor jumps to it like the aisles, with expanded or collapsed (A11Y-09). */}
            <h2 className="sn-cart-header__heading">
              <button
                type="button"
                className="sn-cart-header__toggle m3-state"
                aria-expanded={cartOpen}
                onClick={onToggleCart}
              >
                <span className="t-group-heading sn-cart-header__label">
                  {plural('grocery_in_cart', inCart.length, inCart.length)}
                </span>
                <Icon name={cartOpen ? 'round/expand_less' : 'round/expand_more'} />
              </button>
            </h2>
            {onClear && (
              <Button variant="text" onClick={onClear} data-testid="button_clear_checked">
                {str('grocery_clear_checked')}
              </Button>
            )}
            {addToPantry}
          </div>
          {cartOpen && (
            <div className="sn-group">
              {inCart.map((item) => (
                <GroceryRow key={item.id} {...row(item)} />
              ))}
            </div>
          )}
        </section>
      )}
    </div>
  );
}

/** "Aisles follow the order you shop in…" with Got it, shown once per phone (after v1, UX-08). */
function AisleHint({ onDone }: { onDone: () => void }) {
  return (
    <div className="sn-aisle-hint" data-testid="grocery_aisle_hint">
      <Icon name="round/swap_vert" size={20} />
      <span className="t-body-medium sn-aisle-hint__text">{str('grocery_aisle_hint')}</span>
      <Button variant="text" onClick={onDone} data-testid="grocery_aisle_hint_ok">
        {str('grocery_aisle_hint_ok')}
      </Button>
    </div>
  );
}

/**
 * The quick-add field stays at the top (DESIGN 5.3, 19.10): the page's round field with a filled + at its end;
 * typing suggests pantry products and names already used.
 */
function QuickAddField({
  text,
  onText,
  suggestions,
  onAdd,
  onPasteMany,
  onSpoken,
  startAdding,
}: {
  text: string;
  onText: (t: string) => void;
  suggestions: string[];
  onAdd: (value: string) => void;
  /** Pasted text of several lines, which a field would join. */
  onPasteMany: (value: string) => void;
  onSpoken: (said: string) => void;
  /** Puts the cursor in the field when the tab opens. */
  startAdding: boolean;
}) {
  const [open, setOpen] = useState(false);
  const wide = useWide();
  const add = (value: string) => {
    setOpen(false);
    onAdd(value);
  };
  return (
    <div className="sn-quick-add sn-anchor">
      <PillField
        placeholder={str('grocery_quick_add')}
        leadingIcon={wide ? undefined : 'round/add'}
        autoFocus={startAdding}
        value={text}
        onValueChange={(v) => {
          onText(v);
          setOpen(true);
        }}
        autoCapitalize="words"
        autoComplete="off"
        enterKeyHint="done"
        maxLength={AddMany.MAX_TEXT_LENGTH}
        onPaste={(e) => {
          const pasted = e.clipboardData.getData('text');
          if (!AddMany.isMany(pasted) || !pasted.trim().includes('\n')) return;
          e.preventDefault();
          onPasteMany(pasted.slice(0, AddMany.MAX_TEXT_LENGTH));
        }}
        data-testid="grocery_quick_add"
        title={wide ? str('web_shortcut_tooltip', str('grocery_quick_add'), SHORTCUTS.search) : undefined}
        {...shortcutProps(SHORTCUTS.search, wide)}
        onKeyDown={(e) => {
          if (e.key === 'Enter') {
            e.preventDefault();
            add(text);
          }
        }}
        trailing={
          !wide && text === '' ? (
            <VoiceButton onText={onSpoken} />
          ) : (
            <button
              type="button"
              className="sn-pill-add m3-state"
              aria-label={str('grocery_add_to_list')}
              title={str('grocery_add_to_list')}
              disabled={text.trim() === ''}
              onClick={() => add(text)}
            >
              <Icon name="round/add" />
            </button>
          )
        }
      />
      <Menu
        open={open && suggestions.length > 0}
        onDismiss={() => setOpen(false)}
        align="start"
        focusFirst={false}
        minWidth={200}
      >
        {suggestions.map((name) => (
          <MenuItem key={name} label={name} onClick={() => add(name)} />
        ))}
      </Menu>
    </div>
  );
}

/** What is left to buy on each of the other lists, by id. Read only while [open]: each list is a listener (DESIGN 9.1). */
function useOtherCounts(lists: GroceryList[], currentId: string | null, open: boolean): Map<string, number> {
  const { grocery } = useServices();
  const hid = useHouseholdSession().householdId;
  return useObservable<Map<string, number>>(
    useMemo(() => {
      const others = open ? lists.filter((l) => l.id !== currentId) : [];
      if (others.length === 0) return of(new Map<string, number>());
      return combineLatest(
        others.map((l) =>
          grocery.observeItems(hid, l.id).pipe(
            map((items): number | null => items.filter((i) => !i.checked).length),
            retryLoading<number | null>(undefined, null),
            startWith(null),
          ),
        ),
      ).pipe(
        map(
          (counts) =>
            new Map(others.flatMap((l, i) => (counts[i] === null ? [] : [[l.id, counts[i]!] as [string, number]]))),
        ),
      );
    }, [lists, currentId, open, grocery, hid]),
    new Map(),
  );
}

/**
 * The list picker (DESIGN 5.3, 20.14): every list with what is left to buy on it, then what can be done with the open
 * one.
 */
function ListMenu({
  lists,
  current,
  toBuy,
  shoppers,
  onSelect,
  onDialog,
  onStoreLocation,
  onResetAisles,
  onCheckUnpack,
  onAddMany,
}: {
  lists: GroceryList[];
  current: GroceryList | null;
  /** What is left on the open list; null while it loads. */
  toBuy: number | null;
  shoppers: StoreVisitors[];
  onSelect: (list: GroceryList) => void;
  onDialog: (dialog: ListDialog) => void;
  onStoreLocation?: () => void;
  onResetAisles?: () => void;
  onCheckUnpack?: () => void;
  onAddMany: () => void;
}) {
  const [open, setOpen] = useState(false);
  const otherCounts = useOtherCounts(lists, current?.id ?? null, open);
  const name = current?.name ?? str('tab_groceries');
  const pick = (action: () => void) => () => {
    setOpen(false);
    action();
  };
  return (
    <span className="sn-anchor sn-list-switcher-anchor">
      <button
        type="button"
        className="sn-list-switcher m3-state"
        aria-label={str('grocery_list_switcher', name)}
        aria-haspopup="menu"
        aria-expanded={open}
        data-testid="grocery_list_switcher"
        onClick={() => setOpen(true)}
      >
        <span className="sn-list-switcher__name">{name}</span>
        <Icon name="round/arrow_drop_down" />
      </button>
      <Menu open={open} onDismiss={() => setOpen(false)} align="start">
        {lists.map((list) => {
          const isCurrent = list.id === current?.id;
          const others = shoppers.find((s) => s.listId === list.id)?.others ?? [];
          const count = isCurrent ? toBuy : (otherCounts.get(list.id) ?? null);
          return (
            <MenuItem
              key={list.id}
              label={count === null ? list.name : str('grocery_list_count', list.name, count)}
              trailing={others.length > 0 && <LabelChip text={shoppersTag(others)} />}
              leading={<Icon name={isCurrent ? 'round/check' : 'outlined/shopping_cart'} />}
              onClick={pick(() => onSelect(list))}
            />
          );
        })}
        <MenuDivider />
        <MenuItem
          label={str('grocery_new_list')}
          leading={<Icon name="round/add" />}
          onClick={pick(() => onDialog('create'))}
        />
        <MenuItem
          label={str('grocery_rename_list')}
          leading={<Icon name="round/edit" />}
          onClick={pick(() => onDialog('rename'))}
        />
        {onStoreLocation && (
          <MenuItem
            label={str('grocery_store_location')}
            leading={<Icon name="round/location_on" />}
            testId="grocery_store_location"
            onClick={pick(onStoreLocation)}
          />
        )}
        {onResetAisles && (
          <MenuItem
            label={str('grocery_reset_aisles')}
            leading={<Icon name="round/swap_vert" />}
            onClick={pick(onResetAisles)}
          />
        )}
        <MenuItem
          label={str('add_many_title')}
          leading={<Icon name="round/mic" />}
          testId="menu_add_many"
          onClick={pick(onAddMany)}
        />
        {onCheckUnpack && (
          <MenuItem
            label={str('grocery_check_unpack')}
            leading={<Icon name="outlined/kitchen" />}
            testId="menu_check_unpack"
            onClick={pick(onCheckUnpack)}
          />
        )}
        {current && !current.isDefault && (
          <MenuItem
            label={str('grocery_delete_list')}
            leading={<Icon name="round/delete_outline" />}
            destructive
            onClick={pick(() => onDialog('delete'))}
          />
        )}
      </Menu>
    </span>
  );
}

function ListDialogs({
  dialog,
  currentName,
  onDismiss,
  onCreate,
  onRename,
  onDelete,
}: {
  dialog: ListDialog;
  currentName: string;
  onDismiss: () => void;
  onCreate: (name: string) => void;
  onRename: (name: string) => void;
  onDelete: () => void;
}) {
  const [name, setName] = useState(dialog === 'rename' ? currentName : '');
  if (dialog === 'delete') {
    return (
      <Dialog
        title={str('grocery_delete_list_title', currentName)}
        onDismiss={onDismiss}
        actions={
          <>
            <Button variant="text" onClick={onDismiss}>
              {str('action_cancel')}
            </Button>
            <Button
              variant="text"
              data-testid="confirm"
              onClick={() => {
                onDelete();
                onDismiss();
              }}
            >
              {str('action_delete')}
            </Button>
          </>
        }
      >
        <p className="t-body-medium c-on-surface-variant">{str('grocery_delete_list_body')}</p>
      </Dialog>
    );
  }
  const valid = name.trim() !== '' && name.trim().length <= GroceryRules.MAX_LIST_NAME_LENGTH;
  const save = () => {
    if (!valid) return;
    if (dialog === 'create') onCreate(name);
    else onRename(name);
    onDismiss();
  };
  return (
    <Dialog
      title={str(dialog === 'create' ? 'grocery_new_list' : 'grocery_rename_list')}
      onDismiss={onDismiss}
      actions={
        <>
          <Button variant="text" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button variant="text" disabled={!valid} onClick={save} data-testid="button_save_list">
            {str('action_save')}
          </Button>
        </>
      }
    >
      <TextField
        label={str('grocery_list_name')}
        value={name}
        onValueChange={setName}
        autoCapitalize="sentences"
        enterKeyHint="done"
        onKeyDown={(e) => {
          if (e.key === 'Enter') save();
        }}
        data-testid="field_list_name"
      />
    </Dialog>
  );
}
