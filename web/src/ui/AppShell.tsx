import { lazy, Suspense, useCallback, useEffect, useMemo, useRef, useState, type CSSProperties } from 'react';
import {
  catchError,
  concatMap,
  distinctUntilChanged,
  firstValueFrom,
  map,
  of,
  switchMap,
  timeout,
  type Observable,
} from 'rxjs';
import { errorText } from '../core/errors';
import { useObservable } from '../core/hooks';
import { plural, str, type StringId } from '../core/i18n';
import { useNav } from '../core/NavProvider';
import { useHouseholdSession, usePreferences, useServices } from '../core/services';
import { DeepLinks, OPEN_ROUTE_MESSAGE } from '../core/deepLinks';
import { onUpdateReady, setUpdateRequired } from '../core/updates';
import { WEB_BUILD } from '../core/version';
import { shoppersAt } from '../domain/grocery/shoppers';
import { DEFAULT_QUERY, type PantryQuery } from '../domain/pantry/items';
import { DEFAULT_RECIPE_QUERY, type RecipeQuery } from '../domain/recipes/box';
import type { LocalDate } from '../domain/time';
import type { RecipeContent } from '../domain/recipes/models';
import { nextPrompt, updateRequired, type UpdatePrompt as Prompt } from '../domain/updates';
import { GroceriesScreen } from './grocery/GroceriesScreen';
import { HomeScreen } from './home/HomeScreen';
import { PlanScreen } from './plan/PlanScreen';
import { RecipesScreen } from './recipes/RecipesScreen';
import { PantryScreen } from './pantry/PantryScreen';
import { NotificationExplainer } from './notifications/NotificationExplainer';
import { useReminders, useTurnOnReminders } from './notifications/reminders';
import { closesOnLeave, top, type Route, type Tab } from '../core/navigation';
import {
  Icon,
  INDEFINITE,
  LONG_MS,
  NavigationBar,
  Progress,
  SnackbarProvider,
  useSnackbars,
  type IconName,
  type NavigationItem,
} from './kit';
import { EmptyState, PaneHint, RailSettingsButton, TabScaffold } from './Scaffold';
import { CommandPalette, type CommandPaletteHandlers } from './CommandPalette';
import { CookTimersProvider, FloatingTimerBar } from './recipes/cookTimers';
import { useKeyboardInset } from './keyboard';
import { useShortcuts } from './shortcuts';
import { useWide, wideLayout } from './wide';
import './shell.css';

const HouseholdSettingsScreen = lazy(() =>
  import('./household/HouseholdSettingsScreen').then((m) => ({ default: m.HouseholdSettingsScreen })),
);
const InsightsScreen = lazy(() => import('./insights/InsightsScreen').then((m) => ({ default: m.InsightsScreen })));
const CookModeScreen = lazy(() => import('./recipes/CookModeScreen').then((m) => ({ default: m.CookModeScreen })));
const RecipeDetailScreen = lazy(() =>
  import('./recipes/RecipeDetailScreen').then((m) => ({ default: m.RecipeDetailScreen })),
);
const RecipeEditScreen = lazy(() =>
  import('./recipes/RecipeEditScreen').then((m) => ({ default: m.RecipeEditScreen })),
);
const NotificationSettingsScreen = lazy(() =>
  import('./notifications/NotificationSettingsScreen').then((m) => ({ default: m.NotificationSettingsScreen })),
);
const AboutScreen = lazy(() => import('./settings/AboutScreen').then((m) => ({ default: m.AboutScreen })));
const SettingsScreen = lazy(() => import('./settings/SettingsScreen').then((m) => ({ default: m.SettingsScreen })));

/** The bottom-bar tabs in display order, with their icons (TopLevelDestination in the app). */
export const TAB_ITEMS: NavigationItem<Tab>[] = (
  [
    ['home', 'tab_home', 'home'],
    ['pantry', 'tab_pantry', 'kitchen'],
    ['plan', 'tab_plan', 'calendar_month'],
    ['recipes', 'tab_recipes', 'menu_book'],
    ['groceries', 'tab_shop', 'shopping_cart'],
  ] as const
).map(([id, label, icon]) => ({
  id,
  label: str(label as StringId),
  icon: `outlined/${icon}` as IconName,
  selectedIcon: `round/${icon}` as IconName,
}));

/** The tabs, with Shop as the storefront and what is left to get while this phone is at a store (DESIGN 20.7). */
function useTabItems(): NavigationItem<Tab>[] {
  const { householdId } = useHouseholdSession();
  const { grocery, storeMode } = useServices();
  const left = useObservable(
    useMemo(
      () =>
        storeMode.stay$.pipe(
          map((stay) => stay?.listId ?? null),
          distinctUntilChanged(),
          switchMap((listId) =>
            listId === null
              ? of(null)
              : grocery.observeItems(householdId, listId).pipe(map((all) => all.filter((i) => !i.checked).length)),
          ),
        ),
      [grocery, storeMode, householdId],
    ),
    null,
  );
  return useMemo(
    () =>
      left === null
        ? TAB_ITEMS
        : TAB_ITEMS.map((item) =>
            item.id === 'groceries'
              ? {
                  ...item,
                  icon: 'outlined/storefront',
                  selectedIcon: 'round/storefront',
                  badge: left,
                  description: left === 0 ? str('store_tab_done') : plural('store_tab_left', left, left),
                }
              : item,
          ),
    [left],
  );
}

const RAIL_EXPANDED_KEY = 'spoilnot.railExpanded';
const readRailExpanded = (): boolean => {
  try {
    return localStorage.getItem(RAIL_EXPANDED_KEY) !== 'compact';
  } catch {
    return true;
  }
};

/**
 * The signed-in app (DESIGN 6.2): five tabs in a bottom navigation bar, each with its own back stack. In a wide window
 * the bar is an expandable Tactile Expressive navigation rail on the left (wide.css, DESIGN 18.9).
 */
export function AppShell() {
  const nav = useNav();
  const route = top(nav.state);
  const { restock, storeMode } = useServices();
  const { householdId, user } = useHouseholdSession();
  const { uid } = user;
  // The restock engine runs on every phone while the household is on screen (DESIGN 9.6): it starts with the
  // session's shell, not at page load, and reads the cache only (after v1).
  useEffect(() => {
    restock.start();
    return () => restock.stop();
  }, [restock]);
  // Store mode follows the phone's location while the page is on screen (DESIGN 20.15). Opened on Home, as from the
  // Home Screen, Shop may open by itself at a store, until the first touch.
  const [fromLink] = useState(() => !['/', '/home'].includes(location.pathname));
  useEffect(() => {
    const stop = storeMode.start(householdId, uid, fromLink);
    const touched = () => storeMode.onUserInteraction();
    window.addEventListener('pointerdown', touched, true);
    window.addEventListener('keydown', touched, true);
    return () => {
      stop();
      window.removeEventListener('pointerdown', touched, true);
      window.removeEventListener('keydown', touched, true);
    };
  }, [storeMode, householdId, uid, fromLink]);
  // Ask the browser to keep IndexedDB persistent so iOS Safari / desktop browsers don't evict the offline cache.
  useEffect(() => {
    void navigator.storage?.persist?.().catch(() => undefined);
  }, []);
  // Reminders are explained on whichever tab is open (after v1, review UX-02), and Home says when they are off.
  const reminders = useReminders();
  const turnOn = useTurnOnReminders();
  // When the system no longer asks, Settings > Notifications says where to turn them on.
  const turnOnReminders = () => void turnOn(() => nav.navigate({ name: 'notifications' }));
  // In a wide window the rail comes first, so Tab reaches it before the screen, in the order it is drawn.
  const wide = useWide();
  const keyboard = useKeyboardInset(!wide);
  const [railExpanded, setRailExpanded] = useState<boolean>(readRailExpanded);
  const toggleRail = () => {
    setRailExpanded((prev) => {
      const next = !prev;
      try {
        localStorage.setItem(RAIL_EXPANDED_KEY, next ? 'expanded' : 'compact');
      } catch {
        // Ignore storage restrictions.
      }
      return next;
    });
  };
  const [railAddSignal, setRailAddSignal] = useState(0);
  const { keyboardShortcuts } = usePreferences();
  // "/", N, and 1–5 (DESIGN 18.9), opt-out in Settings for WCAG 2.1.4.
  useShortcuts(wide && keyboardShortcuts, nav.selectTab);
  const joinRequests = useJoinRequests();
  const householdName = useHouseholdName();
  const tabItems = useTabItems();
  const settingsOpen = closesOnLeave(route);
  const insightsOpen = route.name === 'insights';
  // In a wide window: expandable M3E rail with brand emblem, Add item button, Your Kitchen, and Settings profile.
  const railHeader = wide ? (
    <div className="sn-rail__top">
      <div className="sn-rail__brand">
        <span className="sn-rail__emblem" aria-hidden>
          S
        </span>
        {railExpanded && (
          <div className="sn-rail__brand-text">
            <span className="sn-rail__brand-name">{str('web_app_name')}</span>
            {householdName && <span className="sn-rail__brand-sub">{householdName}</span>}
          </div>
        )}
        <button
          type="button"
          className="sn-rail__toggle m3-state"
          aria-label={str(railExpanded ? 'rail_collapse' : 'rail_expand')}
          title={str(railExpanded ? 'rail_collapse' : 'rail_expand')}
          data-testid="rail_toggle"
          onClick={toggleRail}
        >
          <Icon name={railExpanded ? 'round/menu_open' : 'round/menu'} size={20} />
        </button>
      </div>
      <button
        type="button"
        className="sn-rail__add m3-state"
        aria-label={str('action_add_item')}
        title={str('action_add_item')}
        data-testid="rail_add_item"
        onClick={() => {
          setRailAddSignal((n) => n + 1);
          nav.showRoot('pantry');
        }}
      >
        <Icon name="round/add" size={20} />
        {railExpanded && <span>{str('action_add_item')}</span>}
      </button>
    </div>
  ) : undefined;
  const railFooter = wide ? (
    <div className="sn-rail__footer">
      <button
        type="button"
        className={`m3-navigation-bar__item sn-rail__kitchen ${insightsOpen ? 'sn-rail__kitchen--active' : ''}`}
        aria-current={insightsOpen ? 'page' : undefined}
        aria-label={str('rail_your_kitchen')}
        title={str('rail_your_kitchen')}
        data-testid="rail_insights"
        onClick={() => nav.navigate({ name: 'insights' })}
      >
        <span className="m3-navigation-bar__indicator m3-state">
          <Icon name="round/bar_chart" />
        </span>
        <span className="m3-navigation-bar__label">{str('rail_your_kitchen')}</span>
      </button>
      <RailSettingsButton
        joinRequests={joinRequests}
        selected={settingsOpen}
        expanded={railExpanded}
        onClick={nav.openSettings}
      />
    </div>
  ) : undefined;
  const tabs = (
    <NavigationBar
      items={tabItems}
      selected={wide && (settingsOpen || insightsOpen) ? null : nav.state.tab}
      onSelect={nav.selectTab}
      expanded={wide && railExpanded}
      header={railHeader}
      footer={railFooter}
    />
  );
  return (
    <div
      className={`sn-shell ${keyboard > 0 ? 'sn-shell--keyboard' : ''}`}
      style={{ '--sn-keyboard': `${keyboard}px` } as CSSProperties}
    >
      {wide && tabs}
      <div className="sn-shell__main">
        <SnackbarProvider>
          <CookTimersProvider>
            <Suspense
              fallback={
                <div className="sn-centered sn-full">
                  <Progress label={str('loading')} />
                </div>
              }
            >
              <Screen
                tab={nav.state.tab}
                route={route}
                reminders={{ off: reminders.offOnThisPhone, turnOn: turnOnReminders }}
                joinRequests={joinRequests}
                railAddSignal={railAddSignal}
              />
            </Suspense>
            <FloatingTimerBar
              hidden={route.name === 'cookMode'}
              onOpenRecipe={(id) => nav.navigate({ name: 'cookMode', id, servings: null })}
            />
            {reminders.ask && (
              <NotificationExplainer hour={reminders.hour} onTurnOn={turnOnReminders} onLater={reminders.later} />
            )}
            <UpdatePrompt />
            <WriteRefusals />
          </CookTimersProvider>
        </SnackbarProvider>
      </div>
      {!wide && route.name === 'root' && tabs}
    </div>
  );
}

/**
 * Writes the server refused after the action returned, from any screen (after v1, review REL-13): reported once here,
 * whichever tab or screen is open, instead of by Pantry, Plan, Groceries and Recipes when they happened to be open. A
 * refusal that lost to another phone names who won (DESIGN 8.5), from one read of the member list.
 */
function WriteRefusals() {
  const snackbars = useSnackbars();
  const me = useHouseholdSession();
  const { writer, households } = useServices();
  useEffect(() => {
    const subscription = writer.errors$
      .pipe(
        concatMap(async (error) => {
          const winner = error.byUid !== null && error.byUid !== me.user.uid ? error.byUid : null;
          const name =
            winner === null
              ? undefined
              : await firstValueFrom(
                  households.observeMembers(me.householdId).pipe(
                    map((all) => all.find((m) => m.uid === winner)?.displayName),
                    timeout(MEMBER_NAME_WAIT_MS),
                    catchError(() => of(undefined)),
                  ),
                );
          return errorText(error, () => name, me.user.uid);
        }),
      )
      .subscribe((text) => snackbars.show(text));
    return () => subscription.unsubscribe();
  }, [writer, households, snackbars, me.householdId, me.user.uid]);
  return null;
}

type StoreMessageActions = {
  onShop: boolean;
  showList: (listId: string) => void;
  selectList: (listId: string) => void;
  unpack: (listId: string) => void;
};

/**
 * Store mode started or ended (DESIGN 20.15), said on any tab. Shop opens by itself only when the app just opened at
 * the store; otherwise the message has the button.
 */
function useStoreMessages(actions: StoreMessageActions) {
  const snackbars = useSnackbars();
  const { householdId, user } = useHouseholdSession();
  const { uid } = user;
  const { storeMode, grocery, households, preferences, clock } = useServices();
  const latest = useRef(actions);
  useEffect(() => {
    latest.current = actions;
  });
  useEffect(() => {
    const read = <T,>(source: Observable<T>) => firstValueFrom(source.pipe(timeout(CART_WAIT_MS)));
    /** True once on this phone: others in the household see this arrival, and nobody has said so yet. */
    const firstShared = async (): Promise<boolean> => {
      const { storeShareTold, shareStorePresence } = preferences.get();
      if (storeShareTold || !shareStorePresence) return false;
      const members = await read(households.observeMembers(householdId)).catch(() => []);
      if (!members.some((m) => m.uid !== uid)) return false;
      preferences.set({ storeShareTold: true });
      return true;
    };
    /** How many items the cart has, unless the store or the setting says not to ask or others still shop it. */
    const toUnpack = async (listId: string): Promise<number> => {
      if (!preferences.get().autoExitUnpack) return 0;
      try {
        const list = (await read(grocery.observeCachedLists(householdId))).find((l) => l.id === listId);
        if (!list?.storeLocation?.exitUnpack) return 0;
        const members = await read(households.observeMembers(householdId));
        if (shoppersAt(members, [list], uid, null, clock.now()).length > 0) return 0;
        return (await read(grocery.observeItems(householdId, listId))).filter((i) => i.checked).length;
      } catch {
        return 0;
      }
    };
    const subscription = storeMode.notices$
      .pipe(
        concatMap(async (notice) => ({
          notice,
          unpack: notice.event.kind === 'left' ? await toUnpack(notice.event.listId) : 0,
          shared: notice.event.kind === 'arrived' && !notice.quiet && (await firstShared()),
        })),
      )
      .subscribe(({ notice: { event, opensShop, quiet }, unpack, shared }) => {
        const { onShop, showList, selectList, unpack: openUnpack } = latest.current;
        if (event.kind === 'left') {
          const text = str('store_left', event.storeName);
          if (unpack === 0) snackbars.show(text);
          else snackbars.showAction(text, plural('store_unpack', unpack, unpack), () => openUnpack(event.listId));
          return;
        }
        // Shop shows the store's list, now and after leaving.
        if (opensShop) showList(event.listId);
        else selectList(event.listId);
        if (quiet) return;
        const text = str(shared ? 'store_arrived_shared' : 'store_arrived', event.storeName);
        if (opensShop || onShop) snackbars.show(text);
        else snackbars.showAction(text, str('store_open_list'), () => showList(event.listId));
      });
    return () => subscription.unsubscribe();
  }, [storeMode, grocery, households, preferences, clock, householdId, uid, snackbars]);
}

/** How long "You left …" waits to know what is in the cart. */
const CART_WAIT_MS = 1_500;

/** How long a refusal's message waits for the member list to name who won. */
const MEMBER_NAME_WAIT_MS = 3_000;

/**
 * A new version is ready (DESIGN 18.5): Update reloads into it; otherwise it starts with the next launch. When
 * config/app.minWebBuild is newer than this build, the prompt stays until Update is tapped.
 */
function UpdatePrompt() {
  const snackbars = useSnackbars();
  const { appConfig } = useServices();
  const required = useObservable(
    useMemo(() => appConfig.observe().pipe(map((config) => updateRequired(config, WEB_BUILD))), [appConfig]),
    false,
  );
  const [apply, setApply] = useState<{ run: () => void } | null>(null);
  // What was shown for the waiting version (a new one starts again).
  const shown = useRef<{ run: () => void; prompt: Prompt } | null>(null);
  useEffect(() => onUpdateReady((run) => setApply({ run })), []);
  useEffect(() => {
    setUpdateRequired(required);
    return () => setUpdateRequired(false);
  }, [required]);
  useEffect(() => {
    const before = apply && shown.current?.run === apply.run ? shown.current.prompt : null;
    const prompt = nextPrompt(apply !== null, required, before);
    if (!apply || !prompt) return;
    shown.current = { run: apply.run, prompt };
    snackbars.showAction(
      str('web_update_ready'),
      str('web_update_reload'),
      apply.run,
      prompt === 'require' ? INDEFINITE : LONG_MS,
    );
  }, [apply, required, snackbars]);
  return null;
}

/** The owner's avatar carries a badge while someone waits for approval (DESIGN 5.1). */
function useJoinRequests(): number {
  const me = useHouseholdSession();
  const { households } = useServices();
  return useObservable(
    useMemo(
      () =>
        me.role === 'owner'
          ? households
              .observeJoinRequests(me.householdId)
              .pipe(map((all) => all.filter((r) => r.status === 'pending').length))
          : of(0),
      [households, me.householdId, me.role],
    ),
    0,
  );
}

/** Household name for the desktop expanded navigation rail brand subtitle. */
function useHouseholdName(): string | null {
  const me = useHouseholdSession();
  const { households } = useServices();
  return useObservable(
    useMemo(
      () =>
        households.observeHousehold(me.householdId).pipe(
          map((h) => h?.name ?? null),
          catchError(() => of(null)),
        ),
      [households, me.householdId],
    ),
    null,
  );
}

function Screen({
  tab,
  route,
  reminders,
  joinRequests,
  railAddSignal,
}: {
  tab: Tab;
  route: Route;
  reminders: { off: boolean; turnOn: () => void };
  joinRequests: number;
  railAddSignal: number;
}) {
  const nav = useNav();
  const { showRoot } = nav;
  const wide = useWide();
  const { recipes } = useServices();
  // Observe the box only when on the Recipes tab in a wide window so an empty box hides the "Choose a recipe" card
  // without starting extra listeners on other tabs.
  const splitCandidate = wide && wideLayout(tab, route) === 'split';
  const recipeBox = useObservable(
    useMemo(() => (splitCandidate ? recipes.box$ : of(null)), [splitCandidate, recipes]),
    null,
  );
  const initialLink = useMemo(() => DeepLinks.parse(location.pathname + location.search), []);
  // The Pantry tab's search and filter live here, as its view model outlives the screen in the app.
  const [pantryQuery, setPantryQuery] = useState<PantryQuery>(() =>
    initialLink?.tab === 'pantry' ? { ...DEFAULT_QUERY, filter: initialLink.filter } : DEFAULT_QUERY,
  );
  const [groceryDeepLink, setGroceryDeepLink] = useState<{
    openCheckout?: boolean;
    quickAddItems?: string[];
  } | null>(() =>
    initialLink?.tab === 'groceries' && (initialLink.openCheckout || (initialLink.quickAddItems?.length ?? 0) > 0)
      ? {
          openCheckout: initialLink.openCheckout,
          quickAddItems: initialLink.quickAddItems,
        }
      : null,
  );
  const { preferences, storeMode } = useServices();
  const [groceryListId, setGroceryListIdState] = useState<string | null>(() =>
    initialLink?.tab === 'groceries' && initialLink.listId
      ? initialLink.listId
      : preferences.get().selectedGroceryListId,
  );
  const setGroceryListId = useCallback(
    (id: string | null) => {
      setGroceryListIdState(id);
      preferences.set({ selectedGroceryListId: id });
    },
    [preferences],
  );
  // Strip a consumed notification deep-link query once on mount so reload doesn't re-apply it, without touching
  // sub-route query params like cook mode's ?servings=.
  useEffect(() => {
    if (location.search && DeepLinks.parse(location.pathname + location.search)) {
      history.replaceState(history.state, '', location.pathname);
    }
  }, []);
  // A digest tapped while the app is open: the service worker passes its route on (DESIGN 18.4).
  useEffect(() => {
    const worker = navigator.serviceWorker;
    if (!worker) return;
    const onMessage = (event: MessageEvent) => {
      const message = event.data as { type?: unknown; route?: unknown } | null;
      if (message?.type !== OPEN_ROUTE_MESSAGE) return;
      const link = DeepLinks.parse(typeof message.route === 'string' ? message.route : null);
      if (!link) return;
      if (link.tab === 'pantry') setPantryQuery((q) => ({ ...q, filter: link.filter }));
      if (link.tab === 'groceries') {
        if (link.listId) setGroceryListId(link.listId);
        if (link.inStore && link.listId) void storeMode.arrivedByNotification(link.listId);
        if (link.openCheckout || (link.quickAddItems?.length ?? 0) > 0) {
          setGroceryDeepLink({
            openCheckout: link.openCheckout,
            quickAddItems: link.quickAddItems,
          });
        }
      }
      storeMode.onUserInteraction();
      showRoot(link.tab);
    };
    worker.addEventListener('message', onMessage);
    return () => worker.removeEventListener('message', onMessage);
  }, [showRoot, setGroceryListId, storeMode]);
  useEffect(() => {
    if (initialLink?.tab === 'groceries' && initialLink.inStore && initialLink.listId) {
      void storeMode.arrivedByNotification(initialLink.listId);
    }
  }, [storeMode, initialLink]);
  useStoreMessages({
    onShop: tab === 'groceries' && route.name === 'root',
    showList: (listId) => {
      setGroceryListId(listId);
      showRoot('groceries');
    },
    selectList: setGroceryListId,
    unpack: (listId) => {
      setGroceryListId(listId);
      setGroceryDeepLink({ openCheckout: true });
      showRoot('groceries');
    },
  });
  const [pantryOpenBatchId, setPantryOpenBatchId] = useState<string | null>(null);
  const [pantryOpenAdd, setPantryOpenAdd] = useState<boolean>(
    () => initialLink?.tab === 'pantry' && Boolean(initialLink.openAdd),
  );
  const lastRailAddRef = useRef(railAddSignal);
  useEffect(() => {
    if (railAddSignal !== lastRailAddRef.current) {
      lastRailAddRef.current = railAddSignal;
      setPantryOpenAdd(true);
    }
  }, [railAddSignal]);
  const [recipeQuery, setRecipeQuery] = useState<RecipeQuery>(DEFAULT_RECIPE_QUERY);
  const [recipeDraft, setRecipeDraft] = useState<RecipeContent | null>(null);
  // The day Plan shows, null for today; leaving the tab forgets it, so Plan opens on today again (DESIGN 20.11).
  const [planDay, setPlanDay] = useState<LocalDate | null>(null);
  if (planDay !== null && tab !== 'plan') setPlanDay(null);
  // What Home's floating button was asked to add on another tab, until that tab has opened its way to add it.
  const [adding, setAdding] = useState<'meal' | 'recipe' | 'groceryItem' | null>(null);
  const onStartedAdding = useCallback(() => setAdding(null), []);
  // A recipe opens on the tab it was tapped in (RecipeDetailRoute(id, currentTab) in the app).
  const openRecipe = (id: string) => nav.navigate({ name: 'recipe', id });
  const createRecipe = (prefill?: RecipeContent) => {
    setRecipeDraft(prefill ?? null);
    nav.navigate({ name: 'recipeCreate' });
  };
  const openSettings = () => nav.navigate({ name: 'settings' });
  const commandHandlers: CommandPaletteHandlers = {
    onSelectTab: nav.selectTab,
    onAddPantryItem: () => {
      setPantryOpenAdd(true);
      nav.showRoot('pantry');
    },
    onOpenPantryBatch: (batchId) => {
      setPantryQuery(DEFAULT_QUERY);
      setPantryOpenBatchId(batchId);
      nav.showRoot('pantry');
    },
    onOpenRecipe: openRecipe,
    onCreateRecipe: () => createRecipe(),
    onOpenGroceryList: (listId) => {
      setGroceryListId(listId);
      nav.showRoot('groceries');
    },
    onOpenInsights: () => nav.navigate({ name: 'insights' }),
    onOpenSettings: openSettings,
    onOpenNotifications: () => nav.navigate({ name: 'notifications' }),
    onOpenHousehold: () => nav.navigate({ name: 'householdSettings' }),
  };
  const withPalette = (content: React.ReactNode) => (
    <>
      {content}
      <CommandPalette enabled={wide} handlers={commandHandlers} />
    </>
  );
  const closeRecipePane = (id: string) => {
    nav.back();
    requestAnimationFrame(() => {
      const cards = document.querySelectorAll<HTMLElement>('[data-recipe-id]');
      for (const card of cards) {
        if (card.dataset.recipeId === id) {
          card.focus();
          break;
        }
      }
    });
  };
  const recipeDetail = (id: string, inPane = false) => (
    <RecipeDetailScreen
      key={id}
      recipeId={id}
      onBack={inPane ? () => closeRecipePane(id) : nav.back}
      inPane={inPane}
      onEdit={() => nav.navigate({ name: 'recipeEdit', id })}
      onCook={(servings) => nav.navigate({ name: 'cookMode', id, servings })}
    />
  );
  const recipesList = (selectedId: string | null, onOpen: (id: string) => void) => (
    <RecipesScreen
      onOpenSettings={openSettings}
      joinRequests={joinRequests}
      query={recipeQuery}
      onQueryChange={setRecipeQuery}
      onOpenRecipe={onOpen}
      onCreateRecipe={createRecipe}
      selectedId={selectedId}
      startAdding={adding === 'recipe'}
      onStartedAdding={onStartedAdding}
    />
  );
  // A wide window shows the Recipes list and the open recipe side by side (DESIGN 18.9), except when the box is
  // completely empty (hide the "Choose a recipe" card when there are none to choose).
  const recipesEmpty = recipeBox !== null && recipeBox.recipes.length === 0;
  if (splitCandidate && !(recipesEmpty && route.name === 'root')) {
    const open = route.name === 'recipe' ? route.id : null;
    return withPalette(
      <div className="sn-split" data-testid="recipes_split">
        <div className="sn-split__list">{recipesList(open, (id) => nav.openInPane({ name: 'recipe', id }))}</div>
        <div className="sn-split__detail">
          {open !== null ? (
            recipeDetail(open, true)
          ) : (
            <PaneHint icon="outlined/menu_book" message={str('web_recipes_pane_hint')} testId="recipes_pane_hint" />
          )}
        </div>
      </div>,
    );
  }
  if (route.name === 'settings') {
    return withPalette(
      <SettingsScreen
        onBack={nav.back}
        onOpenHousehold={() => nav.navigate({ name: 'householdSettings' })}
        onOpenNotifications={() => nav.navigate({ name: 'notifications' })}
        onOpenKitchen={() => nav.navigate({ name: 'insights' })}
        onOpenAbout={() => nav.navigate({ name: 'about' })}
      />,
    );
  }
  if (route.name === 'notifications') return withPalette(<NotificationSettingsScreen onBack={nav.back} />);
  if (route.name === 'householdSettings') return withPalette(<HouseholdSettingsScreen onBack={nav.back} />);
  if (route.name === 'about') return withPalette(<AboutScreen onBack={nav.back} />);
  if (route.name === 'insights') return withPalette(<InsightsScreen onBack={nav.back} />);
  if (route.name === 'recipe') return withPalette(recipeDetail(route.id));
  if (route.name === 'recipeCreate') {
    return withPalette(
      <RecipeEditScreen
        recipeId={null}
        initialContent={recipeDraft}
        onBack={() => {
          setRecipeDraft(null);
          nav.back();
        }}
        onCreated={(id) => {
          setRecipeDraft(null);
          nav.replace({ name: 'recipe', id });
        }}
        onOpenExisting={(id) => {
          setRecipeDraft(null);
          nav.replace({ name: 'recipe', id });
        }}
      />,
    );
  }
  if (route.name === 'recipeEdit') {
    return withPalette(<RecipeEditScreen key={route.id} recipeId={route.id} onBack={nav.back} />);
  }
  if (route.name === 'cookMode') {
    return withPalette(
      <CookModeScreen key={route.id} recipeId={route.id} servings={route.servings} onBack={nav.back} />,
    );
  }
  if (tab === 'home') {
    return withPalette(
      <HomeScreen
        joinRequests={joinRequests}
        remindersOff={reminders.off}
        navigation={{
          openSettings,
          turnOnReminders: reminders.turnOn,
          // A Home card opens the Pantry tab at its root with its filter (DeepLink.Pantry in the app).
          openPantry: (filter, batchId) => {
            setPantryQuery((q) => ({ ...q, filter }));
            if (batchId) setPantryOpenBatchId(batchId);
            nav.showRoot('pantry');
          },
          openPantryAdd: () => {
            setPantryOpenAdd(true);
            nav.showRoot('pantry');
          },
          addGroceryItem: () => {
            setAdding('groceryItem');
            nav.showRoot('groceries');
          },
          addMeal: () => {
            setAdding('meal');
            nav.showRoot('plan');
          },
          addRecipe: () => {
            setAdding('recipe');
            nav.showRoot('recipes');
          },
          openInsights: () => nav.navigate({ name: 'insights' }),
          openGroceries: () => nav.showRoot('groceries'),
          openGroceryList: (listId) => {
            setGroceryListId(listId);
            nav.showRoot('groceries');
          },
          openRecipe,
          openCookMode: (id) => nav.navigate({ name: 'cookMode', id, servings: null }),
          openRecipes: () => nav.showRoot('recipes'),
          openPlan: () => nav.showRoot('plan'),
          reviewJoinRequests: () => nav.navigate({ name: 'householdSettings' }),
        }}
      />,
    );
  }
  if (tab === 'pantry') {
    return withPalette(
      <PantryScreen
        onOpenSettings={openSettings}
        joinRequests={joinRequests}
        query={pantryQuery}
        onQueryChange={setPantryQuery}
        openBatchId={pantryOpenBatchId}
        onBatchOpened={() => setPantryOpenBatchId(null)}
        openAddOnMount={pantryOpenAdd}
        onAddOpened={() => setPantryOpenAdd(false)}
      />,
    );
  }
  if (tab === 'plan') {
    return withPalette(
      <PlanScreen
        onOpenSettings={openSettings}
        joinRequests={joinRequests}
        chosenDay={planDay}
        onChooseDay={setPlanDay}
        onOpenRecipe={openRecipe}
        startAdding={adding === 'meal'}
        onStartedAdding={onStartedAdding}
      />,
    );
  }
  if (tab === 'recipes') return withPalette(recipesList(null, openRecipe));
  if (tab === 'groceries') {
    return withPalette(
      <GroceriesScreen
        onOpenSettings={openSettings}
        joinRequests={joinRequests}
        listId={groceryListId}
        onSelectList={setGroceryListId}
        onOpenPantry={() => nav.showRoot('pantry')}
        deepLink={groceryDeepLink}
        onDeepLinkConsumed={() => setGroceryDeepLink(null)}
        startAdding={adding === 'groceryItem'}
        onStartedAdding={onStartedAdding}
      />,
    );
  }
  const item = TAB_ITEMS.find((t) => t.id === tab)!;
  return withPalette(
    <TabScaffold title={item.label} onOpenSettings={openSettings} joinRequests={joinRequests} testId={`screen_${tab}`}>
      <EmptyState icon={item.selectedIcon} message={str('web_coming_soon')} />
    </TabScaffold>,
  );
}
