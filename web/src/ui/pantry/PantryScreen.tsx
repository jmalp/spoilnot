import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { catchError, firstValueFrom, map, of, timeout } from 'rxjs';
import { messageId } from '../../core/errors';
import { useHeldWhileScrolling } from '../../core/holdWhileScrolling';
import { useLoadRetry, useObservable, useToday } from '../../core/hooks';
import { retryLoading } from '../../domain/load';
import { useRemoteChanges } from '../../core/remoteChanges';
import { plural, str, type StringId } from '../../core/i18n';
import { useNav } from '../../core/NavProvider';
import { useHouseholdSession, usePreferences, useServices } from '../../core/services';
import { pantryBlocks, type PantryHeading } from '../../domain/pantry/blocks';
import { useKeepUnchanged } from '../../core/keepUnchanged';
import {
  PantryItems,
  type PantryFilter,
  type PantryGrouping,
  type PantryItem,
  type PantryItemGroup,
  type PantryQuery,
  type PantrySort,
} from '../../domain/pantry/items';
import { checkEdit, itemEditOf, type ItemEditBase } from '../../domain/pantry/edit-watch';
import { stepDelta, type Location, type PantryData, type Product, type StockBatch } from '../../domain/pantry/models';
import { parsePantryQuickAdd } from '../../domain/pantry/quickAdd';
import type { Undo } from '../../domain/write';
import {
  Button,
  Fab,
  Icon,
  IconButton,
  Menu,
  MenuItem,
  PillField,
  Progress,
  SearchField,
  SpoilNotFilterChip,
  useSnackbars,
} from '../kit';
import { EmptyState, LoadError, OfflineBanner, PaneHint, TabScaffold } from '../Scaffold';
import { useBottomCard } from '../BottomCard';
import { SHORTCUTS, shortcutProps } from '../shortcuts';
import { useWide } from '../wide';
import { categoryLabel, locationIcon, locationLabel } from './labels';
import { AddItemSheet, EditItemSheet } from './ItemForm';
import { OpenedSheet } from './OpenedSheet';
import {
  ExpiredFoldRow,
  MoveDialog,
  PantryItemRow,
  ThrowAwayDialog,
  UseSomeDialog,
  type BatchActions,
} from './PantryRow';
import './pantry.css';

const PRIORITY_FILTERS: [PantryFilter, StringId][] = [
  ['needsAttention', 'filter_needs_attention'],
  ['all', 'pantry_filter_all'],
  ['autoRestock', 'pantry_filter_auto_restock'],
];
const LOCATION_FILTERS: [PantryFilter, StringId][] = [
  ['fridge', 'location_fridge'],
  ['freezer', 'location_freezer'],
  ['pantry', 'location_pantry'],
  ['other', 'location_other'],
];
const SECONDARY_FILTERS: [PantryFilter, StringId][] = [
  ['expired', 'filter_expired'],
  ['lowStock', 'filter_low_stock'],
];

/** The place a location filter shows, for its chip's icon; the others have none (DECISIONS 2026-11-16). */
const filterLocation = (filter: PantryFilter): Location | null =>
  filter === 'fridge' || filter === 'freezer' || filter === 'pantry' || filter === 'other' ? filter : null;

/** How long the Edit window waits for the member list to name who removed its item. */
const MEMBER_NAME_WAIT_MS = 3_000;

/** A pantry row's key, for keeping unchanged items across snapshots (review WEB-13). */
const itemKey = (item: PantryItem) => item.key;

/**
 * The Pantry tab (DESIGN 5.2, 19.12): how many rows the list has above the title, the search field, the filter chips
 * and one row per purchase, in two groups in the default view; swipe and menu actions with Undo.
 */
export function PantryScreen({
  onOpenSettings,
  joinRequests,
  query,
  onQueryChange: setQuery,
  openBatchId = null,
  onBatchOpened,
  openAddOnMount = false,
  onAddOpened,
}: {
  onOpenSettings: () => void;
  joinRequests: number;
  /** Kept by the shell, so the filter and search survive leaving the tab, and Home's cards can set the filter. */
  query: PantryQuery;
  onQueryChange: (query: PantryQuery) => void;
  /** Optional batch id to open immediately in Edit (e.g. tapped from Home Needs attention). */
  openBatchId?: string | null;
  onBatchOpened?: () => void;
  /** Open Add item immediately (e.g. triggered from the Cmd+K command palette). */
  openAddOnMount?: boolean;
  onAddOpened?: () => void;
}) {
  const nav = useNav();
  const me = useHouseholdSession();
  const { pantry, pantryService, grocery, groceryService, clock, households } = useServices();
  const prefs = usePreferences();
  const snackbars = useSnackbars();
  const today = useToday(clock);
  // The household's shared pantry listeners (after v1, DESIGN 9.1).
  // "Couldn't load. Retry" (DESIGN 6.7): the listener listens again instead of spinning (after v1, WEB-10).
  const { load, failed } = useLoadRetry();
  const data = useObservable<PantryData | null>(
    useMemo(() => pantry.observe(me.householdId).pipe(retryLoading(load)), [pantry, me.householdId, load]),
    null,
  );
  const [throwing, setThrowing] = useState<StockBatch | null>(null);
  const [moving, setMoving] = useState<StockBatch | null>(null);
  const [opening, setOpening] = useState<StockBatch | null>(null);
  const [usingSome, setUsingSome] = useState<StockBatch | null>(null);
  // What the open Edit window compares with (after v1, DESIGN 9.2 and 9.4).
  const [editing, setEditing] = useState<ItemEditBase | null>(null);
  // An Out staple opens Add item for that product.
  const [adding, setAdding] = useState<{ prefill: Product | null } | null>(null);
  const actor = useMemo(() => ({ uid: me.user.uid, name: me.displayName }), [me]);
  const hid = me.householdId;

  // Invariant 1: delete batches that reached 0, whoever notices first.
  useEffect(() => {
    if (data) void pantryService.deleteEmptyBatches(me.householdId, actor, data).catch(() => undefined);
  }, [data, pantryService, me.householdId, actor]);

  // Open a specific batch requested from Home's Needs attention row once data has loaded.
  const [handledBatchId, setHandledBatchId] = useState<string | null>(null);
  if (openBatchId && openBatchId !== handledBatchId && data) {
    setHandledBatchId(openBatchId);
    const target = data.batches.find((b) => b.id === openBatchId && b.quantity > 0);
    if (target) {
      setEditing({
        batch: target,
        product: data.products.find((p) => p.id === target.productId) ?? null,
      });
    }
  }
  useEffect(() => {
    if (openBatchId && openBatchId === handledBatchId) onBatchOpened?.();
  }, [openBatchId, handledBatchId, onBatchOpened]);
  const [handledAdd, setHandledAdd] = useState(false);
  if (openAddOnMount && !handledAdd && data) {
    setHandledAdd(true);
    setEditing(null);
    setAdding({ prefill: null });
  } else if (!openAddOnMount && handledAdd) {
    setHandledAdd(false);
  }
  useEffect(() => {
    if (openAddOnMount && handledAdd) onAddOpened?.();
  }, [openAddOnMount, handledAdd, onAddOpened]);

  const act = useCallback(
    (
      work: () => Promise<Undo | null>,
      message?: (undo: Undo) => string,
      secondary?: { label: string; run: () => void },
    ) => {
      work().then(
        (undo) => {
          if (undo && message)
            snackbars.showUndo(message(undo), () => void pantryService.undo(hid, actor, undo), secondary);
        },
        (e: unknown) => snackbars.show(str(messageId(e))),
      );
    },
    [snackbars, pantryService, hid, actor],
  );
  // The newest pantry for handlers that run on a tap, so they keep their identity from snapshot to snapshot.
  const latest = useRef(data);
  useEffect(() => {
    latest.current = data;
  }, [data]);
  const cachedLists = useObservable(
    useMemo(() => grocery.observeCachedLists(hid).pipe(catchError(() => of([]))), [grocery, hid]),
    [],
  );
  const customLocations = useObservable(
    useMemo(
      () =>
        households.observeHousehold(hid).pipe(
          map((h) => h?.customLocations ?? []),
          catchError(() => of([] as string[])),
        ),
      [households, hid],
    ),
    [] as string[],
  );
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [selectToggle, setSelectToggle] = useState(false);
  const [bulkThrowing, setBulkThrowing] = useState(false);
  const [expandedQtyId, setExpandedQtyId] = useState<string | null>(null);
  const [listScrolled, setListScrolled] = useState(false);
  const [quickText, setQuickText] = useState('');
  const lastSelectedIdRef = useRef<string | null>(null);
  const visibleOrderRef = useRef<string[]>([]);
  const liveBatchIds = useMemo(
    () => new Set((data?.batches ?? []).filter((b) => b.quantity > 0).map((b) => b.id)),
    [data],
  );
  const activeSelected = useMemo(() => selectedIds.filter((id) => liveBatchIds.has(id)), [selectedIds, liveBatchIds]);
  const selectionMode = selectToggle || activeSelected.length > 0;
  const selectedBatches = useMemo(() => {
    const set = new Set(activeSelected);
    return (data?.batches ?? []).filter((b) => set.has(b.id) && b.quantity > 0);
  }, [activeSelected, data]);
  const clearSelection = useCallback(() => {
    setSelectedIds([]);
    setSelectToggle(false);
    lastSelectedIdRef.current = null;
  }, []);
  const toggleSelect = useCallback((b: StockBatch, shiftKey = false) => {
    setExpandedQtyId(null);
    const order = visibleOrderRef.current;
    const anchor = lastSelectedIdRef.current;
    if (shiftKey && anchor && order.includes(anchor) && order.includes(b.id)) {
      const a = order.indexOf(anchor);
      const c = order.indexOf(b.id);
      const [start, end] = a < c ? [a, c] : [c, a];
      const range = order.slice(start, end + 1);
      setSelectedIds((prev) => Array.from(new Set([...prev, ...range])));
      lastSelectedIdRef.current = b.id;
      return;
    }
    setSelectedIds((prev) => (prev.includes(b.id) ? prev.filter((id) => id !== b.id) : [...prev, b.id]));
    lastSelectedIdRef.current = b.id;
  }, []);
  useEffect(() => {
    if (!selectionMode) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') clearSelection();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [selectionMode, clearSelection]);
  const resolveTargetListId = useCallback(
    async (preferredListId: string | null = null) => {
      const lists = await firstValueFrom(
        grocery.observeLists(hid).pipe(
          timeout(MEMBER_NAME_WAIT_MS),
          catchError(() => of([])),
        ),
      );
      if (preferredListId && lists.some((l) => l.id === preferredListId)) return preferredListId;
      return (lists.find((l) => l.isDefault) ?? lists[0])?.id ?? null;
    },
    [grocery, hid],
  );
  // The same handlers across snapshots, so memoized rows skip what didn't change (review WEB-13).
  const actions: BatchActions = useMemo(
    () => ({
      onMinus: (b) =>
        act(
          () => pantryService.adjust(hid, actor, b, -stepDelta(b.unit)),
          () => str('undo_used_up', b.productName),
        ),
      onPlus: (b) => act(() => pantryService.adjust(hid, actor, b, stepDelta(b.unit))),
      onUseSome: setUsingSome,
      onUsedUp: (b) =>
        act(
          () => pantryService.usedUp(hid, actor, b),
          () => str('undo_used_up', b.productName),
        ),
      onUsedUpAndAdd: (b) =>
        act(
          async () => {
            const product = latest.current?.products.find((p) => p.id === b.productId) ?? null;
            const listId = await resolveTargetListId(product?.preferredListId ?? null);
            const quick = listId ? groceryService.quickAddBatchChanges(listId, actor, b, product) : null;
            return pantryService.usedUp(hid, actor, b, quick?.changes ?? [], quick?.undo ?? []);
          },
          () => str('undo_used_up_and_added', b.productName),
          { label: str('web_action_view_list'), run: () => nav.showRoot('groceries') },
        ),
      onThrowAway: setThrowing,
      onMove: setMoving,
      onOpened: setOpening,
      onStillGood: (b) =>
        act(
          () => pantryService.snooze(hid, actor, b, 3),
          () => str('undo_still_good', b.productName),
        ),
    }),
    [act, pantryService, groceryService, resolveTargetListId, hid, actor, nav],
  );
  const openAdd = useCallback((prefill: Product | null = null) => {
    setEditing(null);
    setAdding({ prefill });
  }, []);
  const onOpen = useCallback(
    (item: PantryItem) => {
      if (item.kind === 'purchase') {
        setAdding(null);
        setEditing({
          batch: item.batch,
          product: latest.current?.products.find((p) => p.id === item.batch.productId) ?? null,
        });
      } else {
        openAdd(item.product);
      }
    },
    [openAdd],
  );

  // Members' names, only while the Edit window is open (it names who changed its item).
  const editOpen = editing !== null;
  const members = useObservable<Map<string, string>>(
    useMemo(
      () =>
        editOpen
          ? households.observeMembers(hid).pipe(
              map((all) => new Map(all.map((m) => [m.uid, m.displayName]))),
              retryLoading(undefined, new Map<string, string>()),
            )
          : of(new Map<string, string>()),
      [households, hid, editOpen],
    ),
    new Map(),
  );
  const watch = editing && data ? checkEdit(editing, data, me.user.uid) : null;
  // The item is gone: close the window and say who removed it, unless it was this person. The sheet is hidden at
  // once (below); the window closes once the remover is known, and only once.
  const closing = useRef<ItemEditBase | null>(null);
  const removed = editing !== null && watch?.kind === 'removed' ? watch : null;
  useEffect(() => {
    if (!editing || !removed || closing.current === editing) return;
    closing.current = editing;
    void (async () => {
      const who = removed.byUid ?? (await pantry.removedBy(hid, editing.batch.id));
      setEditing((open) => (open === editing ? null : open));
      if (who === me.user.uid) return;
      // The member list starts with the window, so a removal right after opening it may come first: wait a moment.
      const name =
        who === null
          ? null
          : (members.get(who) ??
            (await firstValueFrom(
              households.observeMembers(hid).pipe(
                map((all) => all.find((m) => m.uid === who)?.displayName ?? null),
                timeout(MEMBER_NAME_WAIT_MS),
                catchError(() => of(null)),
              ),
            )));
      snackbars.show(name !== null ? str('edit_removed_by', name) : str('edit_removed'));
    })();
  }, [editing, removed, pantry, households, hid, me.user.uid, members, snackbars]);

  const all = useKeepUnchanged(
    useMemo(() => (data ? PantryItems.all(data.products, data.batches, today) : []), [data, today]),
    itemKey,
  );
  const groups = useMemo(() => PantryItems.group(all, query), [all, query]);
  const empty = data !== null && all.length === 0;
  // Once per change of the pantry, not on every render while the sheet is open (review PERF-08).
  const productsWithStock = useMemo(
    () => new Set(data?.batches.filter((b) => b.quantity > 0).map((b) => b.productId)),
    [data],
  );

  // In a wide window Edit item opens in a pane beside the list, which stays usable (DESIGN 18.9). Portaling it into
  // asideHost keeps EditItemSheet mounted (preserving unsaved edits) if the window resizes across 840 px.
  const wide = useWide();
  const autoRestockCount = useMemo(() => (data ? data.products.filter((p) => p.autoAddToGrocery).length : 0), [data]);
  const quickPreview = useMemo(
    () =>
      data && quickText.trim() !== ''
        ? parsePantryQuickAdd(quickText, today, data.products, productsWithStock, customLocations)
        : null,
    [data, quickText, today, productsWithStock, customLocations],
  );
  const bulkPillToolbar =
    selectionMode && activeSelected.length > 0 ? (
      <div className="sn-floating-pill-bar sn-pantry-bulk-pill" data-testid="pantry_selection_bar">
        <span className="sn-pantry-bulk-pill__count t-button-medium">
          {plural('pantry_selected_count', activeSelected.length, activeSelected.length)}
        </span>
        <button
          type="button"
          className="sn-pantry-bulk-pill__btn sn-pantry-bulk-pill__btn--surface m3-state"
          disabled={selectedBatches.length === 0}
          data-testid="bulk_used_up"
          onClick={() => {
            const batchList = selectedBatches;
            clearSelection();
            act(
              () => pantryService.usedUpAll(hid, actor, batchList),
              () => plural('undo_used_up_bulk', batchList.length, batchList.length),
            );
          }}
        >
          {str('action_used_up')}
        </button>
        <button
          type="button"
          className="sn-pantry-bulk-pill__btn sn-pantry-bulk-pill__btn--tonal m3-state"
          disabled={selectedBatches.length === 0}
          data-testid="bulk_move_freezer"
          onClick={() => {
            const movable = selectedBatches.filter((b) => b.location !== 'freezer');
            clearSelection();
            if (movable.length === 0) return;
            const autoExp = prefs.autoFreezeThawExpiry;
            act(
              () => pantryService.moveAll(hid, actor, movable, 'freezer', autoExp),
              () =>
                autoExp
                  ? str('pantry_bulk_frozen_expiry', movable.length)
                  : plural('undo_moved_bulk', movable.length, movable.length, locationLabel('freezer')),
            );
          }}
        >
          {str(prefs.autoFreezeThawExpiry ? 'pantry_bulk_freeze_short' : 'action_move_to_freezer')}
        </button>
        <button
          type="button"
          className="sn-pantry-bulk-pill__btn m3-state"
          disabled={selectedBatches.length === 0}
          data-testid="bulk_throw_away"
          onClick={() => setBulkThrowing(true)}
        >
          {str('action_throw_away')}
        </button>
        <button
          type="button"
          className="sn-pantry-bulk-pill__close m3-state"
          aria-label={str('action_clear_selection')}
          data-testid="selection_clear"
          onClick={clearSelection}
        >
          <Icon name="round/close" size={16} />
        </button>
      </div>
    ) : undefined;
  const usingBottomCard = useBottomCard('pantry', {
    query: query.search,
    onQueryChange: (search) => setQuery({ ...query, search }),
    placeholder: str('pantry_search'),
    clearLabel: str('action_cancel'),
    actionLabel: str('action_add_item'),
    onActionClick: () => openAdd(null),
    fieldTestId: 'pantry_search',
    actionTestId: 'fab_add_item',
    hidden: empty || selectionMode,
    replaceDock: bulkPillToolbar,
  });
  const [asideHost, setAsideHost] = useState<HTMLDivElement | null>(null);
  const showingEdit = Boolean(editing && data && watch?.kind !== 'removed');
  const showingAddInPane = Boolean(adding && data && wide && !empty);
  const dismissEdit = () => {
    const id = editing?.batch.id;
    setEditing(null);
    if (wide && id) {
      requestAnimationFrame(() => {
        document.querySelector<HTMLElement>(`[data-testid="pantry_item_${id}"] .sn-pantry-row__main`)?.focus();
      });
    }
  };
  const editSheet = showingEdit && editing && data && (
    <EditItemSheet
      key={editing.batch.id}
      batch={editing.batch}
      product={editing.product}
      base={itemEditOf(editing)}
      changed={watch?.kind === 'changed' ? watch.live : null}
      changedBy={watch?.kind === 'changed' && watch.byUid !== null ? (members.get(watch.byUid) ?? null) : null}
      onReviewed={setEditing}
      canChangeUnit={
        !data.batches.some(
          (b) => b.productId === editing.batch.productId && b.id !== editing.batch.id && b.quantity > 0,
        )
      }
      today={today}
      imperialFirst={me.units === 'imperial'}
      groceryLists={cachedLists}
      customLocations={customLocations}
      paneHost={wide && !empty ? asideHost : null}
      onDismiss={dismissEdit}
      onSave={(edit) => {
        const base = editing;
        act(
          async () => {
            const undo = await pantryService.editItem(hid, actor, base, edit, data);
            setEditing(null);
            return undo;
          },
          () => str('undo_used_up', base.batch.productName),
        );
      }}
    />
  );
  const aside =
    wide && data && !empty ? (
      <div className="sn-aside-slot" ref={setAsideHost}>
        {!showingEdit && !showingAddInPane && (
          <PaneHint icon="outlined/kitchen" message={str('web_pantry_pane_hint')} testId="pantry_pane_hint" />
        )}
      </div>
    ) : undefined;

  const submitQuickAdd = () => {
    if (!data || quickText.trim() === '') return;
    const draft = parsePantryQuickAdd(quickText, today, data.products, productsWithStock, customLocations);
    if (!draft) return;
    void pantryService.add(hid, actor, draft, data).then(
      (result) => {
        setQuickText('');
        snackbars.show(str(result.merged ? 'added_merged_message' : 'added_message', draft.name));
      },
      (e: unknown) => snackbars.show(str(messageId(e))),
    );
  };

  return (
    <TabScaffold
      title={str('tab_pantry')}
      eyebrow={
        data
          ? autoRestockCount > 0
            ? str('pantry_eyebrow_auto', plural('pantry_eyebrow_items', all.length, all.length), autoRestockCount)
            : plural('pantry_eyebrow_items', all.length, all.length)
          : undefined
      }
      onOpenSettings={onOpenSettings}
      joinRequests={joinRequests}
      innerScroll
      aside={aside}
      testId="screen_pantry"
      actions={
        <>
          {data && !empty && (
            <button
              type="button"
              className={`sn-header-select-pill m3-state ${selectionMode ? 'sn-header-select-pill--on' : ''}`}
              data-testid="button_select_items"
              onClick={() => (selectionMode ? clearSelection() : setSelectToggle(true))}
            >
              {str(selectionMode ? 'pantry_done' : 'pantry_select')}
            </button>
          )}
          <SortGroupMenu
            sort={query.sort}
            grouping={query.grouping}
            onSort={(sort) => setQuery({ ...query, sort })}
            onGroup={(grouping) => setQuery({ ...query, grouping })}
          />
          {/* In a wide window Add item is in the header, next to what it adds to, not floating (DESIGN 18.9). */}
          {wide && data && !empty && (
            <Button
              icon="round/add"
              className="sn-header-action"
              data-testid="button_add_item"
              title={str('web_shortcut_tooltip', str('action_add_item'), SHORTCUTS.add)}
              {...shortcutProps(SHORTCUTS.add, true)}
              onClick={() => openAdd(null)}
            >
              {str('action_add_item')}
            </Button>
          )}
        </>
      }
      fab={
        !wide && !usingBottomCard && data && !empty && !selectionMode ? (
          <Fab
            icon="round/add"
            label={str('action_add_item')}
            compact={listScrolled}
            data-testid="fab_add_item"
            onClick={() => openAdd(null)}
          />
        ) : undefined
      }
    >
      {failed ? <LoadError onRetry={() => load.retry()} /> : <OfflineBanner offline={!!data?.fromCache} />}
      {data === null ? (
        <div className="sn-centered">{!failed && <Progress />}</div>
      ) : empty ? (
        <div className="sn-pantry-empty">
          <span className="sn-pantry-empty__leaf" aria-hidden>
            <Icon name="outlined/kitchen" />
          </span>
          <p>{str('pantry_empty_body')}</p>
          <Button
            primary
            data-testid="button_add_first_item"
            title={wide ? str('web_shortcut_tooltip', str('action_add_first_item'), SHORTCUTS.add) : undefined}
            {...shortcutProps(SHORTCUTS.add, wide)}
            onClick={() => openAdd(null)}
          >
            {str('action_add_first_item')}
          </Button>
        </div>
      ) : (
        <>
          {!selectionMode && !usingBottomCard && (
            <div className={`sn-pantry-toolbar ${wide ? 'sn-pantry-toolbar--card' : ''}`}>
              <div className="sn-pantry-search sn-pantry-search--look">
                <SearchField
                  value={query.search}
                  onValueChange={(search) => setQuery({ ...query, search })}
                  placeholder={str('pantry_search')}
                  clearLabel={str('action_cancel')}
                  testId="pantry_search"
                  title={wide ? str('web_shortcut_tooltip', str('pantry_search'), SHORTCUTS.search) : undefined}
                  {...shortcutProps(SHORTCUTS.search, wide)}
                />
              </div>
              {wide && (
                <div className="sn-pantry-quick-add">
                  <PillField
                    value={quickText}
                    onValueChange={setQuickText}
                    placeholder={str('web_pantry_quick_add_placeholder')}
                    aria-label={str('web_pantry_quick_add_label')}
                    autoComplete="off"
                    data-testid="pantry_quick_add"
                    leadingIcon="round/bolt"
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault();
                        submitQuickAdd();
                      }
                    }}
                    trailing={
                      <button
                        type="button"
                        className="sn-pill-add m3-state"
                        aria-label={str('action_add_item')}
                        title={str('action_add_item')}
                        disabled={quickText.trim() === ''}
                        data-testid="pantry_quick_add_submit"
                        onClick={submitQuickAdd}
                      >
                        <Icon name="round/add" />
                      </button>
                    }
                  />
                </div>
              )}
              {wide && quickPreview && (
                <div className="sn-pantry-quick-preview" data-testid="pantry_quick_preview">
                  <span className="sn-status-pill sn-status-pill--fresh">{quickPreview.name}</span>
                  <span className="sn-status-pill sn-status-pill--no-date">× {quickPreview.quantity}</span>
                  <span className="sn-status-pill sn-status-pill--no-date">{locationLabel(quickPreview.location)}</span>
                  {quickPreview.expiryDate && (
                    <span className="sn-status-pill sn-status-pill--soon">{quickPreview.expiryDate}</span>
                  )}
                </div>
              )}
            </div>
          )}
          {!selectionMode && (
            <div className="sn-filter-row sn-filter-row--look">
              {/* No All chip: everything is the default, and tapping the chosen filter again goes back to it. */}
              {PRIORITY_FILTERS.map(([filter, label]) => {
                const isSelected = !query.customLocation && query.filter === filter;
                return (
                  <SpoilNotFilterChip
                    key={filter}
                    label={str(label)}
                    selected={isSelected}
                    icon={filter === 'autoRestock' ? 'round/autorenew' : undefined}
                    data-testid={`pantry_filter_${filter}`}
                    onClick={() =>
                      setQuery({
                        ...query,
                        filter: filter === 'all' ? 'all' : isSelected ? 'all' : filter,
                        customLocation: null,
                      })
                    }
                  />
                );
              })}
              {LOCATION_FILTERS.map(([filter, label]) => {
                const location = filterLocation(filter);
                const isSelected = !query.customLocation && query.filter === filter;
                return (
                  <SpoilNotFilterChip
                    key={filter}
                    label={str(label)}
                    selected={isSelected}
                    icon={location ? locationIcon(location) : undefined}
                    data-testid={`pantry_filter_${filter}`}
                    onClick={() => setQuery({ ...query, filter: isSelected ? 'all' : filter, customLocation: null })}
                  />
                );
              })}
              {customLocations.map((loc) => {
                const isSelected = query.customLocation === loc;
                return (
                  <SpoilNotFilterChip
                    key={`custom_${loc}`}
                    label={loc}
                    selected={isSelected}
                    icon="outlined/place"
                    data-testid={`pantry_filter_custom_${loc}`}
                    onClick={() => setQuery({ ...query, filter: 'all', customLocation: isSelected ? null : loc })}
                  />
                );
              })}
              {SECONDARY_FILTERS.map(([filter, label]) => {
                const isSelected = !query.customLocation && query.filter === filter;
                return (
                  <SpoilNotFilterChip
                    key={filter}
                    label={str(label)}
                    selected={isSelected}
                    icon={filter === 'autoRestock' ? 'round/autorenew' : undefined}
                    data-testid={`pantry_filter_${filter}`}
                    onClick={() => setQuery({ ...query, filter: isSelected ? 'all' : filter, customLocation: null })}
                  />
                );
              })}
            </div>
          )}
          <PantryList
            groups={groups}
            query={query}
            batches={data.batches}
            today={today}
            actions={actions}
            onOpen={onOpen}
            selectedId={wide && editing ? editing.batch.id : null}
            selectionMode={selectionMode}
            selectedIds={activeSelected}
            onToggleSelect={toggleSelect}
            onVisibleOrder={(ids) => {
              visibleOrderRef.current = ids;
            }}
            expandedQtyId={selectionMode ? null : expandedQtyId}
            onToggleQty={setExpandedQtyId}
            onScrolledChange={setListScrolled}
            quietBestBefore={prefs.quietBestBefore}
          />
          {!usingBottomCard && bulkPillToolbar && <div className="sn-pantry-bulk-float">{bulkPillToolbar}</div>}
        </>
      )}
      {adding && data && (
        <AddItemSheet
          products={data.products}
          productsWithStock={productsWithStock}
          today={today}
          imperialFirst={me.units === 'imperial'}
          prefill={adding.prefill}
          groceryLists={cachedLists}
          customLocations={customLocations}
          paneHost={wide && !empty ? asideHost : null}
          onDismiss={() => setAdding(null)}
          onSave={(draft) => {
            void pantryService.add(hid, actor, draft, data).then(
              (result) => {
                setAdding(null);
                snackbars.show(str(result.merged ? 'added_merged_message' : 'added_message', draft.name.trim()));
              },
              (e: unknown) => snackbars.show(str(messageId(e))),
            );
          }}
          onSaveAndAddAnother={(draft) => {
            void pantryService.add(hid, actor, draft, data).then(
              (result) => {
                snackbars.show(str(result.merged ? 'added_merged_message' : 'added_message', draft.name.trim()));
              },
              (e: unknown) => snackbars.show(str(messageId(e))),
            );
          }}
        />
      )}
      {editSheet}
      {bulkThrowing && selectedBatches.length > 0 && (
        <ThrowAwayDialog
          name=""
          titleOverride={plural('throw_away_bulk_title', selectedBatches.length, selectedBatches.length)}
          onReason={(reason) => {
            const batchList = selectedBatches;
            clearSelection();
            act(
              () => pantryService.throwAwayAll(hid, actor, batchList, reason),
              () => plural('undo_thrown_away_bulk', batchList.length, batchList.length),
            );
          }}
          onDismiss={() => setBulkThrowing(false)}
        />
      )}
      {throwing && (
        <ThrowAwayDialog
          name={throwing.productName}
          showAddToGrocery={data?.products.find((p) => p.id === throwing.productId)?.autoAddToGrocery !== true}
          onReason={(reason, addToList) =>
            act(
              async () => {
                const product = data?.products.find((p) => p.id === throwing.productId) ?? null;
                const listId = addToList ? await resolveTargetListId(product?.preferredListId ?? null) : null;
                const quick = listId ? groceryService.quickAddBatchChanges(listId, actor, throwing, product) : null;
                return pantryService.throwAway(hid, actor, throwing, reason, quick?.changes ?? [], quick?.undo ?? []);
              },
              () => str(addToList ? 'undo_thrown_away_and_added' : 'undo_thrown_away', throwing.productName),
              addToList ? { label: str('web_action_view_list'), run: () => nav.showRoot('groceries') } : undefined,
            )
          }
          onDismiss={() => setThrowing(null)}
        />
      )}
      {usingSome && (
        <UseSomeDialog
          batch={usingSome}
          onUse={(amount) =>
            act(
              () => pantryService.adjust(hid, actor, usingSome, -amount),
              () => str('undo_used_up', usingSome.productName),
            )
          }
          onDismiss={() => setUsingSome(null)}
        />
      )}
      {moving && (
        <MoveDialog
          batch={moving}
          today={today}
          customLocations={customLocations}
          autoFreezeThawExpiry={prefs.autoFreezeThawExpiry}
          onMove={(location, quantity, expiryDate) => {
            const expiryChanged = expiryDate !== moving.expiryDate;
            const msg =
              expiryChanged && location === 'freezer' && moving.location !== 'freezer'
                ? str('pantry_auto_frozen_expiry', moving.productName)
                : expiryChanged && moving.location === 'freezer' && location === 'fridge'
                  ? str('pantry_auto_thawed_expiry', moving.productName)
                  : str('undo_moved', moving.productName, locationLabel(location));
            act(
              () => pantryService.move(hid, actor, moving, location, quantity, expiryDate),
              () => msg,
            );
          }}
          onDismiss={() => setMoving(null)}
        />
      )}
      {opening && (
        <OpenedSheet
          batch={opening}
          rememberedDays={data?.products.find((p) => p.id === opening.productId)?.openedShelfLifeDays ?? null}
          today={today}
          onDismiss={() => setOpening(null)}
          onSave={(count, days) => {
            const product = data?.products.find((p) => p.id === opening.productId) ?? null;
            act(
              () => pantryService.markOpened(hid, actor, opening, count, days, product),
              () => str('undo_opened', opening.productName),
            );
            setOpening(null);
          }}
        />
      )}
    </TabScaffold>
  );
}

function headingText(heading: PantryHeading): string {
  switch (heading.kind) {
    case 'useFirst':
      return str('pantry_use_first');
    case 'everythingElse':
      return str('pantry_everything_else');
    case 'location':
      return locationLabel(heading.location);
    case 'category':
      return categoryLabel(heading.category);
  }
}

/**
 * The list as groups of rows (DESIGN 19.5, 19.12): Use first and Everything else in the default view, a group per
 * location or category when grouped. A change from another phone waits while the list scrolls (DESIGN 6.4, WEB-11).
 * A new search, filter, sort or grouping replaces the rows at once: rows have no fade or slide on the web.
 */
function PantryList({
  groups,
  query,
  batches,
  today,
  actions,
  onOpen,
  selectedId,
  selectionMode = false,
  selectedIds = [],
  onToggleSelect,
  onVisibleOrder,
  expandedQtyId = null,
  onToggleQty,
  quietBestBefore = false,
  onScrolledChange,
}: {
  groups: PantryItemGroup[];
  query: PantryQuery;
  batches: StockBatch[];
  today: string;
  actions: BatchActions;
  onOpen: (item: PantryItem) => void;
  /** The batch open in the Edit pane (DESIGN 18.9). */
  selectedId: string | null;
  selectionMode?: boolean;
  selectedIds?: readonly string[];
  onToggleSelect?: (b: StockBatch, shiftKey?: boolean) => void;
  onVisibleOrder?: (ids: string[]) => void;
  expandedQtyId?: string | null;
  onToggleQty?: (batchId: string | null) => void;
  quietBestBefore?: boolean;
  onScrolledChange?: (scrolled: boolean) => void;
}) {
  const selectedSet = useMemo(() => new Set(selectedIds), [selectedIds]);
  const [scroller, setScroller] = useState<HTMLDivElement | null>(null);
  useEffect(() => {
    if (!scroller || !onScrolledChange) return;
    let scrolled = scroller.scrollTop > 24;
    onScrolledChange(scrolled);
    const onScroll = () => {
      const next = scrolled ? scroller.scrollTop > 8 : scroller.scrollTop > 24;
      if (next !== scrolled) {
        scrolled = next;
        onScrolledChange(scrolled);
      }
    };
    scroller.addEventListener('scroll', onScroll, { passive: true });
    return () => {
      scroller.removeEventListener('scroll', onScroll);
      onScrolledChange(false);
    };
  }, [scroller, onScrolledChange]);
  // The rows are held with the query that picked them and every batch, so all of them change at once (Android's
  // ShownRows).
  const rows = useMemo(() => ({ groups, query, batches }), [groups, query, batches]);
  const { groups: shown, query: shownQuery, batches: allBatches } = useHeldWhileScrolling(rows, scroller);
  const [showExpired, setShowExpired] = useState(false);
  // Rows another phone changed get a short highlight (DESIGN 6.4). Told from every batch, not the rows shown: a row
  // that a wider search or filter brings back isn't new (after v1, 2026-11-17; it was highlighted as if another
  // phone had added it).
  const remote = useRemoteChanges(
    allBatches,
    (b) => b.id,
    (b) => b.pendingSync,
    (b) => ({ ...b, pendingSync: false }),
  );
  const blocks = useMemo(() => pantryBlocks(shown, shownQuery, showExpired), [shown, shownQuery, showExpired]);
  useEffect(() => {
    if (!onVisibleOrder) return;
    const ids: string[] = [];
    for (const block of blocks) {
      for (const line of block.lines) {
        if (line.kind === 'item' && line.item.kind === 'purchase') ids.push(line.item.batch.id);
      }
    }
    onVisibleOrder(ids);
  }, [blocks, onVisibleOrder]);
  // A new search, filter, sort or grouping starts the list at the top (owner, 2026-11-21), as on Android. Otherwise
  // the list keeps its place, and with nothing in Use first the default view and a filtered one share row keys, so a
  // filter taken off left the list on the filtered list's first row.
  const listQuery = useRef(shownQuery);
  useLayoutEffect(() => {
    if (listQuery.current === shownQuery) return;
    listQuery.current = shownQuery;
    scroller?.scrollTo({ top: 0 });
  }, [shownQuery, scroller]);
  if (shown.length === 0) return <EmptyState icon="round/search" message={str('pantry_no_matches')} />;
  return (
    <div className="sn-pantry-list sn-pantry-list--look" data-testid="pantry_list" ref={setScroller}>
      {blocks.map((block) => {
        const heading = block.heading ? headingText(block.heading) : null;
        return (
          <section key={block.key} className="sn-pantry-block" aria-label={heading ?? undefined}>
            {heading && <h2 className="sn-pantry-heading t-group-heading">{heading}</h2>}
            <div className="sn-group">
              {block.lines.map((line) =>
                line.kind === 'folded' ? (
                  <ExpiredFoldRow
                    key={line.key}
                    count={line.count}
                    shown={showExpired}
                    onToggle={() => setShowExpired(!showExpired)}
                  />
                ) : (
                  <PantryItemRow
                    key={line.key}
                    item={line.item}
                    today={today}
                    actions={actions}
                    onOpen={onOpen}
                    highlight={remote.has(line.key)}
                    selected={line.item.kind === 'purchase' && line.item.batch.id === selectedId}
                    selectionMode={selectionMode}
                    multiSelected={line.item.kind === 'purchase' && selectedSet.has(line.item.batch.id)}
                    onToggleSelect={onToggleSelect}
                    qtyExpanded={line.item.kind === 'purchase' && line.item.batch.id === expandedQtyId}
                    onToggleQty={onToggleQty}
                    quietBestBefore={quietBestBefore}
                  />
                ),
              )}
            </div>
          </section>
        );
      })}
    </div>
  );
}

function SortGroupMenu({
  sort,
  grouping,
  onSort,
  onGroup,
}: {
  sort: PantrySort;
  grouping: PantryGrouping;
  onSort: (s: PantrySort) => void;
  onGroup: (g: PantryGrouping) => void;
}) {
  const [open, setOpen] = useState(false);
  const check = (on: boolean) => <span className="sn-menu-check">{on && <Icon name="round/check" />}</span>;
  return (
    <span className="sn-anchor">
      <IconButton icon="round/sort" label={str('sort_and_group')} onClick={() => setOpen(true)} />
      <Menu open={open} onDismiss={() => setOpen(false)}>
        <p className="sn-menu-header t-label-medium">{str('sort_title')}</p>
        {(
          [
            ['soonestExpiry', 'sort_soonest'],
            ['name', 'sort_name'],
            ['recentlyAdded', 'sort_recent'],
          ] as const
        ).map(([value, label]) => (
          <MenuItem key={value} label={str(label)} leading={check(sort === value)} onClick={() => onSort(value)} />
        ))}
        <hr className="sn-divider" />
        <p className="sn-menu-header t-label-medium">{str('group_title')}</p>
        {(
          [
            ['none', 'group_none'],
            ['location', 'group_location'],
            ['category', 'group_category'],
          ] as const
        ).map(([value, label]) => (
          <MenuItem key={value} label={str(label)} leading={check(grouping === value)} onClick={() => onGroup(value)} />
        ))}
      </Menu>
    </span>
  );
}
