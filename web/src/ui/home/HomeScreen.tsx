import { useMemo, useState, type ReactNode } from 'react';
import { catchError, distinctUntilChanged, firstValueFrom, map, of, startWith, switchMap, timeout } from 'rxjs';
import { messageId } from '../../core/errors';
import { useLoadRetry, useNow, useObservable, useToday } from '../../core/hooks';
import { retryLoading } from '../../domain/load';
import { plural, str } from '../../core/i18n';
import { useHouseholdSession, usePreferences, useServices } from '../../core/services';
import type { GroceryItem } from '../../domain/grocery/models';
import { ActivityFeed, HomeDashboard, type ActivityEvent, type HomeSummary } from '../../domain/home/models';
import { MonthTotals, type InsightsSummary } from '../../domain/insights/insights';
import { autoExpiryForMove } from '../../domain/pantry/autoExpiry';
import { NeedsAttention, type PantryFilter, type PurchaseItem } from '../../domain/pantry/items';
import type { PantryData, StockBatch } from '../../domain/pantry/models';
import { Expiry } from '../../domain/pantry/rules';
import type { Member } from '../../domain/household';
import type { PlannedMeal } from '../../domain/plan/models';
import { ThawHints, type ThawHint } from '../../domain/plan/thaw';
import { MealWeek, PlanDays } from '../../domain/plan/week';
import { RecipeBox } from '../../domain/recipes/box';
import { UseItUp, type UseItUpSuggestion } from '../../domain/recipes/cooking';
import type { Recipe } from '../../domain/recipes/models';
import { durationText } from '../recipes/components';
import { CookedLabel, cookNames, dayTitle, slotLabel, useFirstDay } from '../plan/components';
import { PlanRecipeDialog } from '../plan/PlanSheets';
import { addDays, plusMonths, yearMonthOf, type LocalDate } from '../../domain/time';
import {
  Button,
  Checkbox,
  HighlightCard,
  Icon,
  IconButton,
  LabelChip,
  ListGroup,
  PillField,
  PlainCard,
  StatusTile,
  useSnackbars,
  type IconName,
} from '../kit';
import { ON_PRIMARY_RING, OnPrimaryLegend, UsageRing, WasteComparisonLine } from '../insights/Charts';
import { insights$ } from '../insights/insightsStream';
import { moodText, percent } from '../insights/labels';
import { chipText, formatQuantity, locationLabel, statusIcon, statusText, tone } from '../pantry/labels';
import { Badge, ThrowAwayDialog } from '../pantry/PantryRow';
import { InstallCard } from '../install/InstallHelp';
import { LoadError, OfflineBanner, TabScaffold, userInitials } from '../Scaffold';
import { useBottomCard } from '../BottomCard';
import { openCommandPalette } from '../CommandPalette';
import { useWide } from '../wide';
import { activityText, homeDate, relativeTime } from './labels';
import './home.css';

/** DESIGN 5.6: the last 10 events. */
const RECENT = 10;
/** How many rows a card lists before "See all". */
const CARD_ROWS = 4;

/** Where the Home cards lead. */
export type HomeNavigation = {
  openSettings: () => void;
  openPantry: (filter: PantryFilter, batchId?: string) => void;
  openPantryAdd?: () => void;
  openInsights: () => void;
  openGroceries: () => void;
  openRecipe: (id: string) => void;
  openCookMode?: (id: string) => void;
  openRecipes: () => void;
  openPlan: () => void;
  reviewJoinRequests: () => void;
  /** Asks for notifications, or opens Settings > Notifications when the system no longer asks (after v1, UX-02). */
  turnOnReminders: () => void;
};

/** Today's meals, all meals in the window (incl. tomorrow for thaw hints), and recipes planned from today on. */
type PlanToday = { meals: PlannedMeal[]; allMeals: PlannedMeal[]; planned: Set<string> };
const NO_PLAN: PlanToday = { meals: [], allMeals: [], planned: new Set() };

/**
 * The Home tab (DESIGN 5.6, 19.12): what needs attention, today's meals (5.9), this month's kitchen (5.7), Use it up,
 * the grocery list with what is running low, and recent activity.
 */
export function HomeScreen({
  navigation,
  joinRequests,
  remindersOff = false,
}: {
  navigation: HomeNavigation;
  joinRequests: number;
  /** The member wants reminders and this phone blocks them (DESIGN 5.4, 5.6). */
  remindersOff?: boolean;
}) {
  const me = useHouseholdSession();
  const {
    pantry,
    pantryService,
    grocery,
    groceryService,
    activity,
    stats,
    recipes,
    mealPlan,
    mealPlanService,
    households,
    clock,
  } = useServices();
  const snackbars = useSnackbars();
  const prefs = usePreferences();
  const wide = useWide();
  const today = useToday(clock);
  const firstDay = useFirstDay();
  const hid = me.householdId;
  const actor = useMemo(() => ({ uid: me.user.uid, name: me.displayName }), [me]);
  const [planningRecipe, setPlanningRecipe] = useState<Recipe | null>(null);
  const [throwing, setThrowing] = useState<StockBatch | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [bellPreviewOpen, setBellPreviewOpen] = useState(false);
  useBottomCard('home', {
    query: searchQuery,
    onQueryChange: setSearchQuery,
    placeholder: str('home_search_compact'),
    clearLabel: str('action_clear_search'),
    actionLabel: str('action_add_item'),
    onActionClick: () => (navigation.openPantryAdd ? navigation.openPantryAdd() : navigation.openPantry('all')),
    fieldTestId: 'home_search',
    actionTestId: 'home_quick_add',
  });
  // "Couldn't load. Retry" (DESIGN 6.7): Home's listeners listen again instead of spinning (after v1, WEB-10).
  const { load, failed: loadFailed } = useLoadRetry();
  const data = useObservable<PantryData | null>(
    useMemo(() => pantry.observe(hid).pipe(retryLoading(load)), [pantry, hid, load]),
    null,
  );
  const recent = useObservable<ActivityEvent[]>(
    useMemo(() => activity.observeRecent(hid, RECENT).pipe(retryLoading(load), startWith([])), [activity, hid, load]),
    [],
  );
  // The default list and its items, plus list names and any store with an armed geofence for Auto-Store.
  const defaultGrocery = useObservable<{
    list: { id: string; name: string } | null;
    items: GroceryItem[];
    armedStoreNames: string[];
    listNames: Record<string, string>;
  }>(
    useMemo(
      () =>
        grocery.observeLists(hid).pipe(
          map((lists) => {
            const def = lists.find((l) => l.isDefault) ?? lists[0] ?? null;
            const armed = lists.filter((l) => l.storeLocation?.autoInStore).map((l) => l.name);
            const listNames: Record<string, string> = {};
            for (const l of lists) listNames[l.id] = l.name;
            return { list: def ? { id: def.id, name: def.name } : null, armedStoreNames: armed, listNames };
          }),
          distinctUntilChanged(
            (a, b) =>
              a.list?.id === b.list?.id &&
              a.list?.name === b.list?.name &&
              a.armedStoreNames.join(',') === b.armedStoreNames.join(',') &&
              Object.keys(a.listNames).length === Object.keys(b.listNames).length,
          ),
          switchMap(({ list: def, armedStoreNames, listNames }) =>
            def === null
              ? of({ list: null, items: [] as GroceryItem[], armedStoreNames, listNames })
              : grocery
                  .observeItems(hid, def.id)
                  .pipe(map((items) => ({ list: def, items, armedStoreNames, listNames }))),
          ),
          retryLoading(load),
          startWith({ list: null, items: [] as GroceryItem[], armedStoreNames: [], listNames: {} }),
        ),
      [grocery, hid, load],
    ),
    { list: null, items: [], armedStoreNames: [], listNames: {} },
  );
  const groceryItems = defaultGrocery.items;
  const defaultList = defaultGrocery.list;
  const armedStoreName = defaultGrocery.armedStoreNames.length > 0 ? defaultGrocery.armedStoreNames.join(' & ') : null;
  const groceryListNames = defaultGrocery.listNames;
  // Current + previous month (at most 2 tiny docs) so the Home hero card shows month-over-month waste delta.
  const insights = useObservable<InsightsSummary | null>(
    useMemo(() => insights$(stats, hid, of(today), (d) => plusMonths(yearMonthOf(d), -1)), [stats, hid, today]),
    null,
  );
  const box = useObservable(recipes.box$, null);
  // The same week window as the Plan tab, extended to tomorrow on the last day of the week so thaw hints work.
  const weekStart = MealWeek.start(today, firstDay);
  const weekEnd = MealWeek.end(weekStart);
  const tomorrow = addDays(today, 1);
  const queryEnd = tomorrow > weekEnd ? tomorrow : weekEnd;
  const week = useObservable<PlanToday>(
    useMemo(
      () =>
        mealPlan.observe(hid, weekStart, queryEnd).pipe(
          map((plan) => ({
            meals: PlanDays.meals(MealWeek.build(weekStart, plan.meals, today).find((d) => d.isToday)!),
            allMeals: plan.meals,
            planned: MealWeek.plannedFrom(plan.meals, today),
          })),
          retryLoading(load),
        ),
      [mealPlan, hid, weekStart, queryEnd, today, load],
    ),
    NO_PLAN,
  );
  const members = useObservable<Member[]>(
    useMemo(() => households.observeMembers(hid).pipe(retryLoading<Member[]>(undefined, [])), [households, hid]),
    [],
  );
  // Authors are named from the member list (by actorUid), not by the name stored with the event.
  const named = useMemo(
    () => ActivityFeed.named(recent, new Map(members.map((m) => [m.uid, m.displayName]))),
    [recent, members],
  );
  const summary = data ? HomeDashboard.summary(data, groceryItems, named, today) : null;
  // Saved recipes that use food expiring soon, but not those already planned this week (DESIGN 5.6).
  const useItUp = data && box ? UseItUp.suggestions(box.recipes, data, today, week.planned) : [];
  const thawHints = data && box ? ThawHints.forTomorrow(week.allMeals, box.recipes, data, today) : [];
  const moveToFridge = (batch: StockBatch) => {
    const adjusted = autoExpiryForMove(batch, 'fridge', today, prefs.autoFreezeThawExpiry);
    const expiryChanged = adjusted.adjustment !== 'unchanged';
    void pantryService.move(hid, actor, batch, 'fridge', batch.quantity, adjusted.expiryDate).then(
      (undo) => {
        if (undo) {
          snackbars.showUndo(
            str(expiryChanged ? 'home_thaw_moved_auto' : 'home_thaw_moved', batch.productName),
            () => void pantryService.undo(hid, actor, undo),
          );
        }
      },
      (e: unknown) => snackbars.show(str(messageId(e))),
    );
  };
  const searchMatches = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return [];
    const results: { id: string; title: string; kind: 'pantry' | 'recipe' | 'grocery' }[] = [];
    for (const b of data?.batches ?? []) {
      if (b.quantity > 0 && b.productName.toLowerCase().includes(q)) {
        results.push({ id: b.id, title: b.productName, kind: 'pantry' });
        if (results.filter((r) => r.kind === 'pantry').length >= 4) break;
      }
    }
    for (const r of box?.recipes ?? []) {
      if (r.content.title.toLowerCase().includes(q)) {
        results.push({ id: r.id, title: r.content.title, kind: 'recipe' });
        if (results.filter((x) => x.kind === 'recipe').length >= 4) break;
      }
    }
    for (const g of groceryItems) {
      if (!g.checked && g.name.toLowerCase().includes(q)) {
        results.push({ id: g.id, title: g.name, kind: 'grocery' });
        if (results.filter((x) => x.kind === 'grocery').length >= 4) break;
      }
    }
    return results;
  }, [searchQuery, data, box, groceryItems]);
  const usedUpBatch = (batch: StockBatch) => {
    void pantryService.usedUp(hid, actor, batch).then(
      (undo) => {
        if (undo) {
          snackbars.showUndo(str('undo_used_up', batch.productName), () => void pantryService.undo(hid, actor, undo));
        }
      },
      (e: unknown) => snackbars.show(str(messageId(e))),
    );
  };
  const snoozeBatch = (batch: StockBatch) => {
    void pantryService.snooze(hid, actor, batch, 3).then(
      (undo) => {
        if (undo) {
          snackbars.showUndo(
            str('undo_still_good', batch.productName),
            () => void pantryService.undo(hid, actor, undo),
          );
        }
      },
      (e: unknown) => snackbars.show(str(messageId(e))),
    );
  };
  const toggleGroceryItem = (item: GroceryItem) => {
    if (!defaultList) return;
    void groceryService
      .setChecked(hid, actor, defaultList.id, item, !item.checked)
      .catch((e: unknown) => snackbars.show(str(messageId(e))));
  };
  const quickAddGrocery = async (raw: string): Promise<boolean> => {
    if (!defaultList || !data || raw.trim() === '') return false;
    try {
      const result = await groceryService.quickAdd(hid, actor, defaultList.id, raw, groceryItems, data, {
        listName: defaultList.name,
      });
      if (result.kind === 'alreadyOnList') {
        snackbars.show(str('grocery_already_title'));
        return false;
      }
      return true;
    } catch (e: unknown) {
      snackbars.show(str(messageId(e)));
      return false;
    }
  };
  const rescuedShare = insights ? MonthTotals.usedShare(insights.current) : null;
  return (
    <TabScaffold
      title={str('tab_home')}
      eyebrow={homeDate(today)}
      onOpenSettings={navigation.openSettings}
      joinRequests={joinRequests}
      testId="screen_home"
      wide
      actions={
        wide ? (
          <div className="sn-home-header-actions">
            <button
              type="button"
              className="sn-cmd-pill m3-state"
              data-testid="home_quick_jump"
              onClick={openCommandPalette}
            >
              <Icon name="round/search" size={18} />
              <span className="sn-cmd-pill__text">{str('home_quick_jump_placeholder')}</span>
              <kbd className="sn-cmd-pill__kbd">⌘K</kbd>
            </button>
            {rescuedShare !== null && (
              <button
                type="button"
                className="sn-rescued-pill m3-state"
                data-testid="home_rescued_pill"
                onClick={navigation.openInsights}
              >
                <Icon name="round/emoji_events" size={16} />
                <span>{str('home_rescued_badge', percent(rescuedShare))}</span>
              </button>
            )}
          </div>
        ) : (
          <button
            type="button"
            className="sn-home-bell-btn m3-state"
            aria-label={str('home_bell_preview')}
            title={str('home_bell_preview')}
            aria-expanded={bellPreviewOpen}
            data-testid="home_bell_preview"
            onClick={() => setBellPreviewOpen((open) => !open)}
          >
            <Icon name="round/notifications" size={18} />
          </button>
        )
      }
    >
      {loadFailed ? <LoadError onRetry={() => load.retry()} /> : <OfflineBanner offline={!!data?.fromCache} />}
      {!wide && bellPreviewOpen && (
        <MorningDigestPreviewCard
          urgentItem={summary?.attention.usable[0] ?? null}
          thawHint={thawHints[0] ?? null}
          today={today}
          onUsedUp={(batch) => {
            setBellPreviewOpen(false);
            usedUpBatch(batch);
          }}
          onSnooze={(batch) => {
            setBellPreviewOpen(false);
            snoozeBatch(batch);
          }}
          onMoveToFridge={(batch) => {
            setBellPreviewOpen(false);
            moveToFridge(batch);
          }}
          onClose={() => setBellPreviewOpen(false)}
        />
      )}
      <div className={`sn-home ${wide ? 'sn-home--wide' : ''}`}>
        <InstallCard />
        {joinRequests > 0 && <JoinRequestsCard count={joinRequests} onReview={navigation.reviewJoinRequests} />}
        {searchQuery.trim() !== '' && (
          <HomeSearchResultsCard
            matches={searchMatches}
            onOpenPantryItem={(id) => {
              setSearchQuery('');
              navigation.openPantry('all', id);
            }}
            onOpenRecipe={(id) => {
              setSearchQuery('');
              navigation.openRecipe(id);
            }}
            onOpenGroceries={() => {
              setSearchQuery('');
              navigation.openGroceries();
            }}
          />
        )}
        {summary === null ? (
          !loadFailed &&
          (wide ? (
            <HomeColumns
              left={[0, 1].map((i) => (
                <SkeletonCard key={i} />
              ))}
              right={[2, 3].map((i) => (
                <SkeletonCard key={i} />
              ))}
            />
          ) : (
            Array.from({ length: 4 }, (_, i) => <SkeletonCard key={i} />)
          ))
        ) : (
          <HomeCards
            wide={wide}
            summary={summary}
            pantryData={data}
            recipes={box?.recipes ?? []}
            recipesEmpty={box !== null && box.recipes.length === 0}
            today={today}
            myUid={me.user.uid}
            navigation={navigation}
            insights={insights}
            useItUp={useItUp}
            todayMeals={week.meals}
            thawHints={thawHints}
            members={members}
            remindersOff={remindersOff}
            onPlanRecipe={setPlanningRecipe}
            onMoveToFridge={moveToFridge}
            onUsedUp={usedUpBatch}
            onStillGood={snoozeBatch}
            onThrowAway={setThrowing}
            groceryItems={groceryItems}
            groceryListNames={groceryListNames}
            defaultListName={defaultList?.name ?? str('tab_groceries')}
            armedStoreName={armedStoreName}
            canQuickAddGrocery={defaultList !== null && data !== null}
            onToggleGrocery={toggleGroceryItem}
            onQuickAddGrocery={quickAddGrocery}
          />
        )}
      </div>
      {throwing && (
        <ThrowAwayDialog
          name={throwing.productName}
          onReason={(reason) => {
            const target = throwing;
            void pantryService.throwAway(hid, actor, target, reason).then(
              (undo) => {
                if (undo) {
                  snackbars.showUndo(
                    str('undo_thrown_away', target.productName),
                    () => void pantryService.undo(hid, actor, undo),
                  );
                }
              },
              (e: unknown) => snackbars.show(str(messageId(e))),
            );
          }}
          onDismiss={() => setThrowing(null)}
        />
      )}
      {planningRecipe && (
        <PlanRecipeDialog
          title={planningRecipe.content.title}
          weekStart={weekStart}
          today={today}
          onDismiss={() => setPlanningRecipe(null)}
          onPlan={(date, slot) => {
            const recipe = planningRecipe;
            setPlanningRecipe(null);
            void (async () => {
              try {
                const start = MealWeek.start(date, firstDay);
                const plan = await firstValueFrom(
                  mealPlan.observe(hid, start, MealWeek.end(start)).pipe(
                    timeout(2_000),
                    catchError(() => of(null)),
                  ),
                );
                const inSlot = plan?.meals.filter((m) => m.date === date && m.slot === slot) ?? [];
                await mealPlanService.addRecipe(hid, actor, date, slot, recipe, [], inSlot);
                snackbars.show(str('plan_add_title', slotLabel(slot), dayTitle(date)));
              } catch (e: unknown) {
                snackbars.show(str(messageId(e)));
              }
            })();
          }}
        />
      )}
    </TabScaffold>
  );
}

/**
 * Home's two columns in a wide window (DESIGN 18.9): what needs doing on the left (Needs attention, today's meals, Use
 * it up), the household's state on the right (Your kitchen, the grocery list, Recent activity). Each column keeps the
 * phone's order, and VoiceOver reads the left one first.
 */
function HomeColumns({ left, right }: { left: ReactNode; right: ReactNode }) {
  return (
    <>
      <div className="sn-home__column" data-testid="home_column_left">
        {left}
      </div>
      <div className="sn-home__column" data-testid="home_column_right">
        {right}
      </div>
    </>
  );
}

function HomeCards({
  wide,
  summary,
  pantryData,
  recipes,
  recipesEmpty,
  today,
  myUid,
  navigation,
  insights,
  useItUp,
  todayMeals,
  thawHints,
  members,
  remindersOff,
  onPlanRecipe,
  onMoveToFridge,
  onUsedUp,
  onStillGood,
  onThrowAway,
  groceryItems,
  groceryListNames,
  defaultListName,
  armedStoreName,
  canQuickAddGrocery,
  onToggleGrocery,
  onQuickAddGrocery,
}: {
  wide: boolean;
  summary: HomeSummary;
  pantryData: PantryData | null;
  recipes: Recipe[];
  recipesEmpty: boolean;
  today: LocalDate;
  myUid: string;
  navigation: HomeNavigation;
  insights: InsightsSummary | null;
  useItUp: UseItUpSuggestion[];
  todayMeals: PlannedMeal[];
  thawHints: ThawHint[];
  members: Member[];
  remindersOff: boolean;
  onPlanRecipe: (recipe: Recipe) => void;
  onMoveToFridge: (batch: StockBatch) => void;
  onUsedUp: (batch: StockBatch) => void;
  onStillGood: (batch: StockBatch) => void;
  onThrowAway: (batch: StockBatch) => void;
  groceryItems: GroceryItem[];
  groceryListNames: Record<string, string>;
  defaultListName: string;
  armedStoreName: string | null;
  canQuickAddGrocery: boolean;
  onToggleGrocery: (item: GroceryItem) => void;
  onQuickAddGrocery: (raw: string) => Promise<boolean>;
}) {
  const { clock } = useServices();
  const now = useNow(clock);
  const startHere =
    summary.pantryEmpty && summary.groceryCount === 0 && recipesEmpty ? (
      <StartHereCard navigation={navigation} />
    ) : null;
  const attention = (
    <NeedsAttentionCard
      wide={wide}
      summary={summary}
      groceryListNames={groceryListNames}
      defaultListName={defaultListName}
      today={today}
      navigation={navigation}
      remindersOff={remindersOff}
      onUsedUp={onUsedUp}
      onStillGood={onStillGood}
      onThrowAway={onThrowAway}
    />
  );
  const thawCard = thawHints.length > 0 && todayMeals.length === 0 && (
    <ThawHintsCard hints={thawHints} onOpenPlan={navigation.openPlan} onMoveToFridge={onMoveToFridge} />
  );
  const todayMealsCard = todayMeals.length > 0 && (
    <TodaySection
      wide={wide}
      meals={todayMeals}
      recipes={recipes}
      pantryData={pantryData}
      today={today}
      thawHints={thawHints}
      members={members}
      myUid={myUid}
      onOpenPlan={navigation.openPlan}
      onOpenRecipe={navigation.openRecipe}
      onCookRecipe={(id) => (navigation.openCookMode ? navigation.openCookMode(id) : navigation.openRecipe(id))}
      onMoveToFridge={onMoveToFridge}
    />
  );
  const kitchen = insights && <KitchenCard wide={wide} insights={insights} onOpen={navigation.openInsights} />;
  const useItUpCard = useItUp.length > 0 && (
    <UseItUpCard
      suggestions={useItUp}
      today={today}
      onOpen={navigation.openRecipe}
      onBrowseAll={navigation.openRecipes}
      onPlan={onPlanRecipe}
    />
  );
  const groceries = (
    <GroceryCard
      wide={wide}
      summary={summary}
      items={groceryItems}
      armedStoreName={armedStoreName}
      canQuickAdd={canQuickAddGrocery}
      onToggleItem={onToggleGrocery}
      onQuickAdd={onQuickAddGrocery}
      onOpen={navigation.openGroceries}
    />
  );
  const activity = (
    <HomePlainCard
      title={str('home_recent_activity')}
      icon="round/history"
      testId="card_home_activity"
      calm={summary.recent.length === 0 ? str('home_activity_none') : undefined}
    >
      <div className="sn-activity-list">
        {summary.recent.map((event) => {
          const who = event.actorUid === myUid ? str('activity_you') : event.actorName;
          const badge = userInitials(who) ?? '•';
          return (
            <div key={event.id} className="sn-activity">
              <span className="sn-activity__avatar" aria-hidden>
                {badge}
              </span>
              <span className="t-body-medium sn-activity__text">{activityText(event, myUid)}</span>
              {event.createdAt !== null && (
                <span className="t-body-small c-on-surface-variant sn-activity__time">
                  {relativeTime(event.createdAt, now)}
                </span>
              )}
            </div>
          );
        })}
      </div>
    </HomePlainCard>
  );
  if (wide) {
    return (
      <HomeColumns
        left={
          <>
            {startHere}
            {todayMealsCard}
            {thawCard}
            {attention}
            {useItUpCard}
          </>
        }
        right={
          <>
            {kitchen}
            {groceries}
            {activity}
          </>
        }
      />
    );
  }
  return (
    <>
      {startHere}
      {kitchen}
      {todayMealsCard}
      {thawCard}
      {attention}
      {useItUpCard}
      {groceries}
      {activity}
    </>
  );
}

function HomeSearchResultsCard({
  matches,
  onOpenPantryItem,
  onOpenRecipe,
  onOpenGroceries,
}: {
  matches: { id: string; title: string; kind: 'pantry' | 'recipe' | 'grocery' }[];
  onOpenPantryItem: (id: string) => void;
  onOpenRecipe: (id: string) => void;
  onOpenGroceries: () => void;
}) {
  return (
    <HomePlainCard
      title={str('home_search_placeholder')}
      icon="round/search"
      testId="card_home_search_results"
      calm={matches.length === 0 ? str('home_search_no_matches') : undefined}
    >
      <ListGroup nested>
        {matches.map((m) => (
          <button
            key={`${m.kind}_${m.id}`}
            type="button"
            className="sn-segment sn-home-row sn-home-row--nested sn-home-row--button m3-state"
            onClick={() => {
              if (m.kind === 'pantry') onOpenPantryItem(m.id);
              else if (m.kind === 'recipe') onOpenRecipe(m.id);
              else onOpenGroceries();
            }}
          >
            <Icon
              name={
                m.kind === 'pantry'
                  ? 'round/kitchen'
                  : m.kind === 'recipe'
                    ? 'round/restaurant_menu'
                    : 'round/shopping_cart'
              }
            />
            <span className="sn-home-row__text">
              <span className="t-row-title sn-home-row__name">{m.title}</span>
              <span className="t-row-supporting c-on-surface-variant">
                {str(m.kind === 'pantry' ? 'tab_pantry' : m.kind === 'recipe' ? 'tab_recipes' : 'tab_groceries')}
              </span>
            </span>
            <Icon name="round/chevron_right" />
          </button>
        ))}
      </ListGroup>
    </HomePlainCard>
  );
}

/** Reminder to thaw freezer-only items needed for tomorrow's planned meals, with 1-tap Move to Fridge. */
function ThawHintsCard({
  hints,
  onOpenPlan,
  onMoveToFridge,
}: {
  hints: ThawHint[];
  onOpenPlan: () => void;
  onMoveToFridge: (batch: StockBatch) => void;
}) {
  return (
    <HomePlainCard title={str('home_thaw_title')} icon="round/ac_unit" testId="card_home_thaw">
      <ListGroup className="sn-group--nested">
        {hints.map((hint) => (
          <div key={hint.product.id} className="sn-segment sn-thaw-row" data-testid={`home_thaw_${hint.product.id}`}>
            <button type="button" className="sn-thaw-row__open m3-state" onClick={onOpenPlan}>
              <span className="t-row-title">{str('home_thaw_hint', hint.product.name, hint.mealTitle)}</span>
            </button>
            <Button
              variant="text"
              className="t-button-medium"
              data-testid={`home_thaw_move_${hint.product.id}`}
              onClick={() => onMoveToFridge(hint.batch)}
            >
              {str('home_thaw_move_fridge')}
            </Button>
          </div>
        ))}
      </ListGroup>
    </HomePlainCard>
  );
}

/** Quick-start actions for a brand-new empty household. */
function StartHereCard({ navigation }: { navigation: HomeNavigation }) {
  return (
    <HomePlainCard title={str('home_start_here_title')} icon="round/add" testId="card_home_start_here">
      <p className="t-body-medium c-on-surface-variant sn-start-here__body">{str('home_start_here_body')}</p>
      <div className="sn-start-here__actions">
        <Button variant="tonal" icon="round/add" onClick={() => navigation.openPantry('all')}>
          {str('action_add_item')}
        </Button>
        <Button variant="tonal" icon="round/list_alt" onClick={navigation.openGroceries}>
          {str('tab_groceries')}
        </Button>
        <Button variant="tonal" icon="outlined/menu_book" onClick={navigation.openRecipes}>
          {str('tab_recipes')}
        </Button>
      </div>
    </HomePlainCard>
  );
}

/**
 * Needs attention (DESIGN 5.6, 19.8): the highlight card, its count in a badge, what can still be used first and the
 * expired folded into one row, as in Pantry (after v1, UX-01). With nothing to show it is a compact plain card that
 * says so, or for a new household how to start (UX-07).
 */
function NeedsAttentionCard({
  wide,
  summary,
  groceryListNames,
  defaultListName,
  today,
  navigation,
  remindersOff,
  onUsedUp,
  onStillGood,
  onThrowAway,
}: {
  wide: boolean;
  summary: HomeSummary;
  groceryListNames: Record<string, string>;
  defaultListName: string;
  today: LocalDate;
  navigation: HomeNavigation;
  remindersOff: boolean;
  onUsedUp: (batch: StockBatch) => void;
  onStillGood: (batch: StockBatch) => void;
  onThrowAway: (batch: StockBatch) => void;
}) {
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const attention = summary.attention;
  const size = NeedsAttention.size(attention);
  // What reminders would tell, and the phone that blocks them, belong together: a line, not another banner.
  const reminders = remindersOff ? <RemindersOffLine onTurnOn={navigation.turnOnReminders} /> : undefined;
  if (size === 0) {
    return (
      <CalmCard
        title={str('home_attention')}
        message={summary.pantryEmpty ? str('home_attention_start') : str('home_attention_none')}
        // A new household has nothing done yet: no check mark (after v1, UX-07).
        icon={summary.pantryEmpty ? 'round/kitchen' : 'round/check_circle'}
        testId="card_home_attention"
        footer={reminders}
      />
    );
  }
  const allShown = attention.expired.length === 0 && attention.usable.length <= CARD_ROWS;
  return (
    <section className="sn-attention-section" data-testid="card_home_attention">
      <div className="sn-attention-section__header">
        <div className="sn-attention-section__title-wrap">
          <h2 className="t-section-title">{str('home_attention')}</h2>
          <span className="sn-status-pill sn-status-pill--urgent" aria-hidden>
            {size}
          </span>
        </div>
        <Button
          variant="text"
          className="t-button-medium sn-attention-section__see-all"
          aria-label={allShown ? str('home_open_pantry') : plural('home_see_all', size, size)}
          onClick={() => navigation.openPantry('needsAttention')}
        >
          {wide ? (allShown ? str('home_open_pantry') : plural('home_see_all', size, size)) : str('home_see_all_short')}
        </Button>
      </div>
      <ListGroup>
        {/* What can still be used comes first; the expired are one row, as in Pantry (after v1, UX-01). */}
        {attention.usable.slice(0, CARD_ROWS).map((item) => {
          const restockStore =
            item.product?.autoAddToGrocery === true
              ? ((item.product.preferredListId ? groceryListNames[item.product.preferredListId] : null) ??
                defaultListName)
              : null;
          return (
            <AttentionRow
              key={item.key}
              wide={wide}
              expanded={!wide && expandedId === item.batch.id}
              item={item}
              restockStore={restockStore}
              today={today}
              onToggleExpand={() => setExpandedId((prev) => (prev === item.batch.id ? null : item.batch.id))}
              onClick={() => navigation.openPantry('needsAttention', item.batch.id)}
              onUsedUp={() => {
                setExpandedId(null);
                onUsedUp(item.batch);
              }}
              onStillGood={() => {
                setExpandedId(null);
                onStillGood(item.batch);
              }}
              onThrowAway={() => {
                setExpandedId(null);
                onThrowAway(item.batch);
              }}
            />
          );
        })}
        {attention.expired.length > 0 && (
          <ExpiredRow count={attention.expired.length} onClick={() => navigation.openPantry('expired')} />
        )}
      </ListGroup>
      {reminders}
    </section>
  );
}

/**
 * One purchase that can still be used (Tactile Expressive, DESIGN 19.6): crisp outlined segmented row with circular
 * status badge, 2nd line metadata (location · qty · Auto → Store), right-aligned status pill, tap-to-expand inline
 * action tray on mobile, and always-visible inline Used up / +3d / Throw controls on desktop.
 */
function AttentionRow({
  wide,
  expanded,
  item,
  restockStore,
  today,
  onToggleExpand,
  onClick,
  onUsedUp,
  onStillGood,
  onThrowAway,
}: {
  wide: boolean;
  expanded: boolean;
  item: PurchaseItem;
  restockStore: string | null;
  today: LocalDate;
  onToggleExpand: () => void;
  onClick: () => void;
  onUsedUp: () => void;
  onStillGood: () => void;
  onThrowAway: () => void;
}) {
  const { expiryDate, dateType } = item.batch;
  const status = Expiry.of(expiryDate, today);
  const statusTone = tone(status);
  const statusChip = chipText(expiryDate, dateType, today);
  const metaParts = [
    locationLabel(item.batch.location),
    `× ${formatQuantity(item.batch.quantity)}`,
    ...(restockStore ? [str('home_auto_restock_store', restockStore)] : []),
  ];
  const metaLine = metaParts.join(' · ');
  const rowContent = (
    <>
      <span className="visually-hidden">{`${item.name}, ${statusText(expiryDate, dateType, today)}`}</span>
      <StatusTile tone={statusTone} icon={statusIcon(status)} nested />
      <span className="sn-home-row__text sn-home-row--trailing" aria-hidden>
        <span className="sn-home-row__name-col">
          <span className="sn-home-row__title-line">
            <span className="t-row-title sn-home-row__name">{item.name}</span>
            {restockStore && (
              <span className="c-primary sn-home-row__auto-icon">
                <Icon name="round/autorenew" size={14} />
              </span>
            )}
          </span>
          <span className="t-body-small c-on-surface-variant sn-home-row__meta">{metaLine}</span>
        </span>
        <span
          className={`sn-status-pill sn-status-pill--${statusTone} sn-home-status`}
          data-testid="home_attention_status"
        >
          {statusChip}
        </span>
      </span>
    </>
  );
  if (!wide) {
    if (!expanded) {
      return (
        <button
          type="button"
          className="sn-segment sn-home-row sn-home-row--nested sn-home-row--button m3-state"
          data-testid="home_attention_row"
          onClick={onToggleExpand}
        >
          {rowContent}
        </button>
      );
    }
    return (
      <div className="sn-segment sn-segment--open sn-home-attention-expanded" data-testid="home_attention_row">
        <button
          type="button"
          className="sn-home-row sn-home-row--nested sn-home-row--button sn-home-attention-wrap__main m3-state"
          onClick={onToggleExpand}
        >
          {rowContent}
        </button>
        <div className="sn-home-attention-tray">
          <button
            type="button"
            className="sn-home-tray-btn sn-home-tray-btn--primary m3-state"
            data-testid={`home_used_up_${item.batch.id}`}
            onClick={onUsedUp}
          >
            {str(restockStore ? 'home_used_up_restock' : 'action_used_up')}
          </button>
          <button
            type="button"
            className="sn-home-tray-btn sn-home-tray-btn--tonal m3-state"
            data-testid={`home_snooze_${item.batch.id}`}
            onClick={onStillGood}
          >
            {str('home_attention_snooze_short')}
          </button>
          <button
            type="button"
            className="sn-home-tray-btn sn-home-tray-btn--danger m3-state"
            data-testid={`home_throw_away_${item.batch.id}`}
            onClick={onThrowAway}
          >
            {str('home_attention_throw_short')}
          </button>
          <IconButton icon="round/chevron_right" label={item.name} onClick={onClick} />
        </div>
      </div>
    );
  }
  return (
    <div className="sn-segment sn-home-attention-wrap sn-home-attention-wrap--inline" data-testid="home_attention_row">
      <button
        type="button"
        className="sn-home-row sn-home-row--nested sn-home-row--button sn-home-attention-wrap__main m3-state"
        onClick={onClick}
      >
        {rowContent}
      </button>
      <div className="sn-home-inline-actions">
        <button
          type="button"
          className="sn-home-inline-pill sn-home-inline-pill--primary m3-state"
          aria-label={str('web_row_used_up', item.name)}
          data-testid={`home_used_up_${item.batch.id}`}
          onClick={onUsedUp}
        >
          {str('action_used_up')}
        </button>
        <button
          type="button"
          className="sn-home-inline-pill m3-state"
          aria-label={str('web_home_snooze_item', item.name)}
          data-testid={`home_snooze_${item.batch.id}`}
          onClick={onStillGood}
        >
          {str('home_attention_snooze_short')}
        </button>
        <IconButton
          icon="round/delete_outline"
          label={str('web_row_throw_away', item.name)}
          data-testid={`home_throw_away_${item.batch.id}`}
          onClick={onThrowAway}
        />
      </div>
    </div>
  );
}

/** "3 expired items to throw away or check": the expired folded into the last row (after v1, UX-01). */
function ExpiredRow({ count, onClick }: { count: number; onClick: () => void }) {
  return (
    <button
      type="button"
      className="sn-segment sn-home-row sn-home-row--nested sn-home-row--button m3-state"
      data-testid="home_attention_expired"
      onClick={onClick}
    >
      <StatusTile tone="expired" icon="round/delete_outline" nested />
      {/* A sentence, not a name: shown whole at any text size, as in the app. */}
      <span className="t-row-title sn-home-row__sentence">{plural('home_attention_expired', count, count)}</span>
    </button>
  );
}

/**
 * Hero Tonight / Today's Meal card (Tactile Expressive, spoilnot-tactile-mobile & spoilnot-tactile-web): primaryContainer
 * hero card featuring today's dinner (or first meal) with Cook now / View recipe actions, inline Thaw hint strip, and
 * compact pills for any additional planned meals today.
 */
function TodaySection({
  wide,
  meals,
  recipes,
  pantryData,
  today,
  thawHints,
  members,
  myUid,
  onOpenPlan,
  onOpenRecipe,
  onCookRecipe,
  onMoveToFridge,
}: {
  wide: boolean;
  meals: PlannedMeal[];
  recipes: Recipe[];
  pantryData: PantryData | null;
  today: LocalDate;
  thawHints: ThawHint[];
  members: Member[];
  myUid: string;
  onOpenPlan: () => void;
  onOpenRecipe: (id: string) => void;
  onCookRecipe: (id: string) => void;
  onMoveToFridge: (batch: StockBatch) => void;
}) {
  const featured = meals.find((m) => m.slot === 'dinner') ?? meals[0]!;
  const firstThaw = thawHints[0] ?? null;
  const featuredLabel =
    featured.slot === 'dinner' ? str('home_tonight_dinner') : str('home_today_featured', slotLabel(featured.slot));
  const linkedRecipe = featured.recipeId ? (recipes.find((r) => r.id === featured.recipeId) ?? null) : null;
  const featuredMeta = useMemo(() => {
    const parts: string[] = [];
    const time = durationText(linkedRecipe?.content.totalMinutes ?? null);
    if (time) parts.push(time);
    if (linkedRecipe && pantryData) {
      const useHit = UseItUp.suggestions([linkedRecipe], pantryData, today, new Set())[0];
      if (useHit && useHit.uses.length > 0) {
        parts.push(str('home_tonight_uses', useHit.uses[0]!.product.name));
      }
      const match = RecipeBox.stockMatches([linkedRecipe], pantryData, today).get(linkedRecipe.id);
      if (match && match.total > 0) {
        parts.push(str('home_tonight_stocked', match.matched, match.total));
      }
    }
    if (parts.length === 0) {
      const cooks = cookNames(featured.cooks, members, myUid);
      if (cooks.length > 0) parts.push(str('home_today_cooking', cooks.join(', ')));
    }
    return parts.join(' · ');
  }, [linkedRecipe, pantryData, today, featured.cooks, members, myUid]);

  if (!wide) {
    const cooks = cookNames(featured.cooks, members, myUid);
    const description = [
      str('home_today_meal_description', slotLabel(featured.slot), featured.title),
      cooks.length > 0 ? str('home_today_cooking', cooks.join(', ')) : null,
      featured.cookedAt !== null ? str('plan_cooked') : null,
    ]
      .filter((part) => part !== null)
      .join(', ');
    return (
      <HighlightCard className="sn-today-hero sn-today-hero--compact" data-testid="card_home_today">
        <div className="sn-today-hero__top">
          <span className="t-chip-label sn-today-hero__eyebrow">{featuredLabel}</span>
          {firstThaw ? (
            <span className="sn-today-hero__thaw-pill">
              <Icon name="round/ac_unit" size={14} />
              <span>{str('home_tonight_thaw_pill', firstThaw.product.name)}</span>
            </span>
          ) : (
            <Button variant="text" className="t-button-medium sn-today-hero__open-plan" onClick={onOpenPlan}>
              {str('home_today_open')}
            </Button>
          )}
        </div>
        <button
          type="button"
          className="sn-today-meal sn-today-meal--button sn-today-meal--featured m3-state"
          data-testid="home_today_meal"
          onClick={() => (featured.recipeId ? onOpenRecipe(featured.recipeId) : onOpenPlan())}
        >
          <span className="visually-hidden">{description}</span>
          <span className="t-section-title sn-home-row__name" aria-hidden>
            {featured.title}
          </span>
          {featuredMeta && (
            <span className="t-body-small sn-today-hero__meta" aria-hidden>
              {featuredMeta}
            </span>
          )}
        </button>
        <div className="sn-today-hero__actions">
          {firstThaw && (
            <button
              type="button"
              className="sn-today-hero__surface-btn m3-state t-button-medium"
              data-testid={`home_thaw_move_${firstThaw.product.id}`}
              onClick={() => onMoveToFridge(firstThaw.batch)}
            >
              {str('home_thaw_move_fridge')}
            </button>
          )}
          {featured.recipeId && (
            <Button
              icon="round/play_arrow"
              className="t-button-medium"
              onClick={() => onCookRecipe(featured.recipeId!)}
            >
              {str('home_cook_now')}
            </Button>
          )}
          {!firstThaw && featured.recipeId && (
            <button
              type="button"
              className="sn-today-hero__surface-btn m3-state t-button-medium"
              onClick={() => onOpenRecipe(featured.recipeId!)}
            >
              {str('home_view_recipe')}
            </button>
          )}
        </div>
      </HighlightCard>
    );
  }
  return (
    <HighlightCard className="sn-today-hero" data-testid="card_home_today">
      <div className="sn-today-hero__top">
        <div className="sn-today-hero__lead">
          <span className="sn-today-hero__flame" aria-hidden>
            <Icon name="round/local_fire_department" size={22} />
          </span>
          <div className="sn-today-hero__eyebrow-row">
            <span className="t-chip-label sn-today-hero__eyebrow">{featuredLabel}</span>
          </div>
        </div>
        <Button variant="text" className="t-button-medium sn-today-hero__open-plan" onClick={onOpenPlan}>
          {str('home_today_open')}
        </Button>
      </div>

      <div className="sn-today-hero__meals">
        {meals.map((meal) => {
          const isFeatured = meal.id === featured.id;
          const cooks = cookNames(meal.cooks, members, myUid);
          const description = [
            str('home_today_meal_description', slotLabel(meal.slot), meal.title),
            cooks.length > 0 ? str('home_today_cooking', cooks.join(', ')) : null,
            meal.cookedAt !== null ? str('plan_cooked') : null,
          ]
            .filter((part) => part !== null)
            .join(', ');
          return (
            <button
              key={meal.id}
              type="button"
              className={`sn-today-meal sn-today-meal--button m3-state ${isFeatured ? 'sn-today-meal--featured' : 'sn-today-meal--secondary'}`}
              data-testid="home_today_meal"
              onClick={() => (meal.recipeId ? onOpenRecipe(meal.recipeId) : onOpenPlan())}
            >
              <span className="visually-hidden">{description}</span>
              <span className="sn-today-meal__slot t-chip-label" aria-hidden>
                {slotLabel(meal.slot)}
              </span>
              <span
                className={isFeatured ? 't-section-title sn-home-row__name' : 't-row-title sn-home-row__name'}
                aria-hidden
              >
                {meal.title}
              </span>
              {(cooks.length > 0 || meal.cookedAt !== null) && (
                <span className="sn-today-meal__details" aria-hidden>
                  {cooks.map((name) => (
                    <LabelChip key={name} text={name} icon="round/person" kind="person" />
                  ))}
                  {meal.cookedAt !== null && <CookedLabel />}
                </span>
              )}
            </button>
          );
        })}
      </div>

      <div className="sn-today-hero__actions">
        {featured.recipeId && (
          <Button icon="round/play_arrow" className="t-button-medium" onClick={() => onCookRecipe(featured.recipeId!)}>
            {str('home_cook_now')}
          </Button>
        )}
        {featured.recipeId && (
          <button
            type="button"
            className="sn-today-hero__surface-btn m3-state t-button-medium"
            onClick={() => onOpenRecipe(featured.recipeId!)}
          >
            {str('home_view_recipe')}
          </button>
        )}
      </div>

      {thawHints.length > 0 && (
        <div className="sn-today-hero__thaw-strips" data-testid="card_home_thaw">
          {thawHints.map((hint) => (
            <div
              key={hint.product.id}
              className="sn-today-hero__thaw-strip"
              data-testid={`home_thaw_${hint.product.id}`}
            >
              <span className="sn-today-hero__thaw-icon" aria-hidden>
                <Icon name="round/ac_unit" size={18} />
              </span>
              <span className="t-body-medium sn-today-hero__thaw-text">
                {str('home_thaw_hint', hint.product.name, hint.mealTitle)}
              </span>
              <Button
                className="t-button-medium"
                data-testid={`home_thaw_move_${hint.product.id}`}
                onClick={() => onMoveToFridge(hint.batch)}
              >
                {str('home_thaw_move_fridge')}
              </Button>
            </div>
          ))}
        </div>
      )}
    </HighlightCard>
  );
}

/**
 * Your kitchen this month (Tactile Expressive, DESIGN 5.7, 19.8): primary hero metric card directly on Home with
 * oversized %, live ring, and translucent bottom comparison strip linking to Insights.
 */
function KitchenCard({ wide, insights, onOpen }: { wide: boolean; insights: InsightsSummary; onOpen: () => void }) {
  const month = insights.current;
  const thrown = MonthTotals.thrown(month);
  const share = MonthTotals.usedShare(month);
  const pctStr = share !== null ? str('insights_percent', percent(share)) : '';
  const description =
    share === null ? str('insights_ring_empty') : str('insights_ring_description', month.used, thrown, percent(share));
  return (
    <button
      type="button"
      className="sn-kitchen-card m3-state"
      data-testid="card_home_insights"
      aria-label={`${str('home_kitchen_used_before_expiring')}, ${description}`}
      aria-description={str('insights_see')}
      onClick={onOpen}
    >
      <span className="sn-kitchen-card__top">
        <span className="sn-kitchen-card__text" aria-hidden>
          <span className="sn-kitchen-card__eyebrow t-row-supporting">
            <Icon name="round/emoji_events" size={15} />
            <span>{str('home_kitchen_used_before_expiring')}</span>
          </span>
          {share === null ? (
            <span className="t-body-medium">{moodText(insights.mood)}</span>
          ) : (
            <>
              <span className="t-accent-number">{pctStr}</span>
              <OnPrimaryLegend used={month.used} thrown={thrown} />
            </>
          )}
        </span>
        <UsageRing
          used={month.used}
          thrown={thrown}
          centerText={wide ? pctStr : ''}
          description={description}
          size={wide ? 86 : 78}
          small
          colors={ON_PRIMARY_RING}
        />
      </span>
      <span className="sn-kitchen-card__strip" aria-hidden>
        <span className="sn-kitchen-card__strip-left">
          {insights.wasteComparison ? (
            <WasteComparisonLine cmp={insights.wasteComparison} currentMonth={month.month} />
          ) : share !== null ? (
            <span>{moodText(insights.mood)}</span>
          ) : (
            <span>{str('insights_see')}</span>
          )}
        </span>
        <span className="sn-kitchen-card__strip-right">{str('home_kitchen_insights_link')}</span>
      </span>
    </button>
  );
}

/**
 * Rescue recipes / "Use it up" (Tactile Expressive, DESIGN 5.6, 19.8): crisp outlined 2-column cards with circular
 * culinary icon badges and 1-tap Plan button.
 */
function UseItUpCard({
  suggestions,
  today,
  onOpen,
  onBrowseAll,
  onPlan,
}: {
  suggestions: UseItUpSuggestion[];
  today: LocalDate;
  onOpen: (id: string) => void;
  onBrowseAll: () => void;
  onPlan: (recipe: Recipe) => void;
}) {
  return (
    <section className="sn-rescue-section" data-testid="card_home_use_it_up">
      <div className="sn-attention-section__header">
        <h2 className="t-section-title">{str('home_rescue_recipes_title')}</h2>
        <Button variant="text" className="t-button-medium sn-attention-section__see-all" onClick={onBrowseAll}>
          {str('home_browse_recipes')}
        </Button>
      </div>
      <div className="sn-rescue-grid">
        {suggestions.map(({ recipe, uses }) => (
          <div key={recipe.id} className="sn-rescue-card">
            <button
              type="button"
              className="sn-use-it-up sn-rescue-card__main m3-state"
              aria-description={str('home_use_it_up_open')}
              onClick={() => onOpen(recipe.id)}
            >
              <span className="sn-rescue-card__top">
                <span className="sn-rescue-card__icon" aria-hidden>
                  <Icon name="round/restaurant_menu" size={20} />
                </span>
                <span className="sn-status-pill sn-status-pill--urgent">{str('recipe_filter_expiring')}</span>
              </span>
              <span className="sn-use-it-up__text">
                <span className="t-row-title sn-home-row__name">{recipe.content.title}</span>
                <span className="t-row-supporting c-on-surface-variant">
                  {str(
                    'home_use_it_up_uses',
                    uses
                      .map((u) => `${u.product.name} (${chipText(u.batch.expiryDate, u.batch.dateType, today)})`)
                      .join(', '),
                  )}
                </span>
              </span>
            </button>
            <IconButton
              icon="round/calendar_month"
              label={str('action_plan_recipe')}
              className="sn-rescue-card__plan"
              data-testid={`home_plan_${recipe.id}`}
              onClick={() => onPlan(recipe)}
            />
          </div>
        ))}
      </div>
    </section>
  );
}

/**
 * The grocery list: what is left to buy, and what is running low (after v1, R1 and R2: Low stock was its own card,
 * though every low product is already on the list). A household with no Keep some in stock yet is told how to start.
 */
function GroceryCard({
  wide,
  summary,
  items,
  armedStoreName,
  canQuickAdd,
  onToggleItem,
  onQuickAdd,
  onOpen,
}: {
  wide: boolean;
  summary: HomeSummary;
  items: GroceryItem[];
  armedStoreName: string | null;
  canQuickAdd: boolean;
  onToggleItem: (item: GroceryItem) => void;
  onQuickAdd: (raw: string) => Promise<boolean>;
  onOpen: () => void;
}) {
  const [quickText, setQuickText] = useState('');
  const more = summary.lowStock.length - CARD_ROWS;
  const unchecked = useMemo(() => items.filter((i) => !i.checked).slice(0, CARD_ROWS), [items]);
  const submitQuickAdd = () => {
    if (quickText.trim() === '') return;
    void onQuickAdd(quickText).then((added) => {
      if (added) setQuickText('');
    });
  };
  if (!wide) {
    const title =
      summary.groceryCount === 0
        ? str('home_groceries_compact_empty')
        : str('home_groceries_compact_title', summary.groceryCount);
    const subtitle = armedStoreName
      ? str('home_auto_store_armed', armedStoreName)
      : summary.groceryCount === 0
        ? str('home_grocery_empty')
        : unchecked.length > 0
          ? unchecked.map((i) => i.name).join(', ')
          : str('home_groceries_tap_hint');
    return (
      <PlainCard className="sn-home-grocery-compact" data-testid="card_home_groceries">
        <button
          type="button"
          className="sn-home-grocery-compact__row m3-state"
          aria-label={str('home_open_list')}
          onClick={onOpen}
        >
          <span className="sn-home-grocery-compact__pin" aria-hidden>
            <Icon name="round/location_on" size={18} />
          </span>
          <span className="sn-home-grocery-compact__text">
            <span className="sn-home-grocery-compact__head">
              <span className="t-row-title">{title}</span>
              {armedStoreName && (
                <span className="sn-status-pill sn-status-pill--fresh">{str('home_auto_store_badge')}</span>
              )}
            </span>
            <span className="t-body-small c-on-surface-variant sn-home-grocery-compact__sub">{subtitle}</span>
          </span>
          <Icon name="round/chevron_right" size={18} />
        </button>
        {summary.lowStock.length > 0 ? (
          <div className="sn-home-low sn-home-low--compact" data-testid="home_running_low">
            <h3 className="t-row-supporting c-on-surface-variant">{str('home_running_low')}</h3>
            {summary.lowStock.slice(0, CARD_ROWS).map((row) => {
              const badge = str(row.isOut ? 'badge_out' : 'badge_low');
              return (
                <div key={row.productId} className="sn-home-row sn-home-row--trailing" data-testid="home_low_row">
                  <span className="visually-hidden">{`${row.name}, ${badge}`}</span>
                  <span className="t-body-large sn-home-row__name" aria-hidden>
                    {row.name}
                  </span>
                  <Badge text={badge} hidden />
                </div>
              );
            })}
            {more > 0 && (
              <span className="t-body-medium c-on-surface-variant">{plural('home_running_low_more', more, more)}</span>
            )}
          </div>
        ) : (
          summary.noStaples && (
            <span
              className="t-body-medium c-on-surface-variant sn-home-grocery-compact__start"
              data-testid="home_grocery_start"
            >
              {str('home_grocery_start')}
            </span>
          )
        )}
      </PlainCard>
    );
  }
  return (
    <HomePlainCard
      title={str('home_grocery_list')}
      icon="round/list_alt"
      testId="card_home_groceries"
      action={[str('home_open_list'), onOpen]}
    >
      {armedStoreName && (
        <div className="sn-home-autostore">
          <LabelChip text={str('home_auto_store_badge')} icon="round/location_on" kind="person" />
          <span className="t-row-supporting c-on-surface-variant">{str('home_auto_store_armed', armedStoreName)}</span>
        </div>
      )}
      <span className="t-body-large">
        {summary.groceryCount === 0
          ? str('home_grocery_empty')
          : plural('home_grocery_count', summary.groceryCount, summary.groceryCount)}
      </span>
      {wide && unchecked.length > 0 && (
        <div className="sn-home-grocery-preview" data-testid="home_grocery_preview">
          {unchecked.map((item) => (
            <label key={item.id} className="sn-home-grocery-item m3-state" data-testid={`home_grocery_item_${item.id}`}>
              <Checkbox checked={item.checked} onCheckedChange={() => onToggleItem(item)} />
              <span className="t-body-large sn-home-grocery-item__name">{item.name}</span>
            </label>
          ))}
        </div>
      )}
      {wide && canQuickAdd && (
        <div className="sn-home-grocery-add">
          <PillField
            value={quickText}
            onValueChange={setQuickText}
            placeholder={str('web_home_quick_add_placeholder')}
            autoComplete="off"
            data-testid="home_grocery_quick_add"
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
                aria-label={str('grocery_add_to_list')}
                title={str('grocery_add_to_list')}
                disabled={quickText.trim() === ''}
                onClick={submitQuickAdd}
              >
                <Icon name="round/add" />
              </button>
            }
          />
        </div>
      )}
      {summary.lowStock.length > 0 ? (
        <div className="sn-home-low" data-testid="home_running_low">
          <h3 className="t-row-supporting c-on-surface-variant">{str('home_running_low')}</h3>
          {summary.lowStock.slice(0, CARD_ROWS).map((row) => {
            const badge = str(row.isOut ? 'badge_out' : 'badge_low');
            // One sentence for VoiceOver, "Olive oil, Low", the badge under the name from 1.5x text (A11Y-04, A11Y-07).
            return (
              <div key={row.productId} className="sn-home-row sn-home-row--trailing" data-testid="home_low_row">
                <span className="visually-hidden">{`${row.name}, ${badge}`}</span>
                <span className="t-body-large sn-home-row__name" aria-hidden>
                  {row.name}
                </span>
                <Badge text={badge} hidden />
              </div>
            );
          })}
          {more > 0 && (
            <span className="t-body-medium c-on-surface-variant">{plural('home_running_low_more', more, more)}</span>
          )}
        </div>
      ) : (
        summary.noStaples && (
          <span className="t-body-medium c-on-surface-variant" data-testid="home_grocery_start">
            {str('home_grocery_start')}
          </span>
        )
      )}
    </HomePlainCard>
  );
}

/**
 * A plain card (DESIGN 19.8): the row surface with 24 px corners, an icon and a title, its content, and a filled
 * button at the end. With nothing to show ([calm]) it is one compact row instead (after v1).
 */
function HomePlainCard({
  title,
  icon,
  testId,
  action,
  calm,
  children,
}: {
  title: string;
  icon: IconName;
  testId: string;
  action?: [string, () => void];
  calm?: string;
  children?: ReactNode;
}) {
  if (calm !== undefined) return <CalmCard title={title} message={calm} icon={icon} testId={testId} />;
  return (
    <PlainCard data-testid={testId}>
      <div className="sn-home-card">
        <div className="sn-home-card__header">
          <span className="c-primary">
            <Icon name={icon} />
          </span>
          <h2 className="t-section-title">{title}</h2>
        </div>
        {children}
        {action && (
          <Button large className="sn-card-button" onClick={action[1]}>
            {action[0]}
          </Button>
        )}
      </div>
    </PlainCard>
  );
}

/** Nothing to show: a compact plain card with an icon, the title and one line (after v1). */
function CalmCard({
  title,
  message,
  icon,
  testId,
  footer,
}: {
  title: string;
  message: string;
  icon: IconName;
  testId: string;
  /** A last line under the card's row. */
  footer?: ReactNode;
}) {
  return (
    <PlainCard data-testid={testId}>
      <div className="sn-home-calm">
        <span className="c-primary">
          <Icon name={icon} />
        </span>
        <div className="sn-home-calm__text">
          <h2 className="t-row-title">{title}</h2>
          <span className="t-body-medium c-on-surface-variant">{message}</span>
        </div>
      </div>
      {footer && <div className="sn-home-calm__footer">{footer}</div>}
    </PlainCard>
  );
}

/**
 * "Reminders are off on this phone · Turn on" (after v1, review UX-02): the member wants reminders and this phone
 * blocks them. Said in words with an icon, not by color. Turn on takes the card's text color on the highlight card.
 */
function RemindersOffLine({ onTurnOn }: { onTurnOn: () => void }) {
  return (
    <div className="sn-home-reminders" data-testid="home_reminders_off">
      <Icon name="round/notifications_off" />
      <span className="t-body-medium sn-home-reminders__text">{str('home_reminders_off')}</span>
      <Button
        variant="text"
        large
        className="sn-home-reminders__turn-on t-button-medium"
        onClick={onTurnOn}
        data-testid="home_reminders_turn_on"
      >
        {str('home_reminders_turn_on')}
      </Button>
    </div>
  );
}

/** Shown to the owner while someone is waiting for approval (DESIGN 5.6). */
function JoinRequestsCard({ count, onReview }: { count: number; onReview: () => void }) {
  return (
    <section className="sn-home-join" data-testid="card_home_join_requests">
      {/* From 1.5x text the button goes under the sentence; beside it, the sentence broke one syllable per line and
          Review ran out of its button (after v1, review A11Y-04). */}
      <div className="sn-home-join__row">
        <span className="sn-home-join__text">
          <Icon name="round/group_add" />
          <span className="t-row-title">{plural('home_join_requests', count, count)}</span>
        </span>
        <Button large className="sn-card-button" onClick={onReview}>
          {str('action_review')}
        </Button>
      </div>
    </section>
  );
}

/** Floating Morning Digest Quick-Actions preview card opened from Home's Bell icon (spoilnot-tactile-mobile). */
function MorningDigestPreviewCard({
  urgentItem,
  thawHint,
  today,
  onUsedUp,
  onSnooze,
  onMoveToFridge,
  onClose,
}: {
  urgentItem: PurchaseItem | null;
  thawHint: ThawHint | null;
  today: LocalDate;
  onUsedUp: (batch: StockBatch) => void;
  onSnooze: (batch: StockBatch) => void;
  onMoveToFridge: (batch: StockBatch) => void;
  onClose: () => void;
}) {
  const parts: string[] = [];
  if (urgentItem) {
    parts.push(`${urgentItem.name} (${chipText(urgentItem.batch.expiryDate, urgentItem.batch.dateType, today)})`);
  }
  if (thawHint) {
    parts.push(str('home_tonight_thaw_pill', thawHint.product.name));
  }
  return (
    <div
      className="sn-digest-preview"
      role="region"
      aria-label={str('home_bell_digest_title')}
      data-testid="home_digest_preview"
    >
      <div className="sn-digest-preview__top">
        <span className="sn-digest-preview__badge" aria-hidden>
          S
        </span>
        <div className="sn-digest-preview__text">
          <div className="t-row-title">{str('home_bell_digest_title')}</div>
          <div className="t-body-small c-on-surface-variant">
            {parts.length > 0 ? parts.join(' · ') : str('home_bell_digest_empty')}
          </div>
        </div>
        <IconButton icon="round/close" label={str('web_close')} onClick={onClose} />
      </div>
      {(urgentItem || thawHint) && (
        <div className="sn-digest-preview__actions">
          {urgentItem && (
            <>
              <button
                type="button"
                className="sn-home-tray-btn sn-home-tray-btn--primary m3-state"
                onClick={() => onUsedUp(urgentItem.batch)}
              >
                {`${str('action_used_up')} ${urgentItem.name}`}
              </button>
              <button
                type="button"
                className="sn-home-tray-btn sn-home-tray-btn--tonal m3-state"
                onClick={() => onSnooze(urgentItem.batch)}
              >
                {str('home_attention_snooze_short')}
              </button>
            </>
          )}
          {thawHint && (
            <button
              type="button"
              className="sn-home-tray-btn sn-digest-preview__thaw m3-state"
              onClick={() => onMoveToFridge(thawHint.batch)}
            >
              {str('home_thaw_move_fridge')}
            </button>
          )}
        </div>
      )}
    </div>
  );
}

/** Shown on the first load only (DESIGN 6.7); still when reduce motion is on. */
function SkeletonCard() {
  return (
    <PlainCard data-testid="home_skeleton">
      <div className="sn-skeleton" aria-hidden>
        <span style={{ width: '40%', height: 20 }} />
        <span style={{ width: '90%', height: 16 }} />
        <span style={{ width: '70%', height: 16 }} />
      </div>
    </PlainCard>
  );
}
