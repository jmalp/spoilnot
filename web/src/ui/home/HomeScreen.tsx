import { MealPlanGrocery } from '../../domain/plan/service';
import { useMemo, useState, type ReactNode } from 'react';
import { combineLatest, distinctUntilChanged, map, of, startWith, switchMap } from 'rxjs';
import { messageId } from '../../core/errors';
import { useLoadRetry, useNow, useObservable, useToday } from '../../core/hooks';
import { str } from '../../core/i18n';
import { useHouseholdSession, usePreferences, useServices } from '../../core/services';
import type { GroceryItem } from '../../domain/grocery/models';
import { watchShoppers } from '../../domain/grocery/shoppers';
import { ActivityFeed, HomeDashboard, type ActivityEvent, type HomeSummary } from '../../domain/home/models';
import type { Member } from '../../domain/household';
import { MonthTotals, type InsightsSummary } from '../../domain/insights/insights';
import { retryLoading } from '../../domain/load';
import { autoExpiryForMove } from '../../domain/pantry/autoExpiry';
import type { PantryFilter } from '../../domain/pantry/items';
import type { PantryData, StockBatch } from '../../domain/pantry/models';
import type { PlannedMeal } from '../../domain/plan/models';
import { ThawHints, type ThawHint } from '../../domain/plan/thaw';
import { MealWeek, PlanDays } from '../../domain/plan/week';
import { CookedPrompt } from '../../domain/plan/cookedPrompt';
import { Cooking, CookLines, UseItUp, type UseItUpSuggestion } from '../../domain/recipes/cooking';
import type { Recipe } from '../../domain/recipes/models';
import { addDays, plusMonths, yearMonthOf, type LocalDate } from '../../domain/time';
import { openCommandPalette } from '../CommandPalette';
import { StoresNow, type StoreNow } from '../grocery/ShoppersPieces';
import { insights$ } from '../insights/insightsStream';
import { percent } from '../insights/labels';
import { InstallCard } from '../install/InstallHelp';
import { FabMenu, Icon, useSnackbars } from '../kit';
import { useFirstDay } from '../plan/components';
import { LoadError, OfflineBanner, TabScaffold } from '../Scaffold';
import { useWide } from '../wide';
import { homeDate } from './labels';
import { NeedsAttentionCard } from './NeedsAttentionCard';
import { recipeWords } from '../recipes/words';
import { CookedQuestionCard, JoinRequestsCard, SkeletonCard, StartHereCard } from './pieces';
import { GroceriesRow, RecentActivity, RescueRecipes, UsedBeforeExpiringCard } from './sections';
import { TonightCard } from './TonightCard';
import './home.css';

/** DESIGN 5.6: the last 10 events. */
const RECENT = 10;

/** Where the Home cards lead. */
export type HomeNavigation = {
  openSettings: () => void;
  openPantry: (filter: PantryFilter, batchId?: string) => void;
  openPantryAdd: () => void;
  /** Shop with the cursor in Add an item. */
  addGroceryItem: () => void;
  /** Plan with Add meal open for today's dinner. */
  addMeal: () => void;
  /** Recipes with the ways to add one open. */
  addRecipe: () => void;
  openInsights: () => void;
  openGroceries: () => void;
  /** Shop, on this list. */
  openGroceryList: (listId: string) => void;
  openRecipe: (id: string) => void;
  openCookMode: (id: string) => void;
  openRecipes: () => void;
  openPlan: () => void;
  reviewJoinRequests: () => void;
  /** Asks for notifications, or opens Settings > Notifications when the system no longer asks (after v1, UX-02). */
  turnOnReminders: () => void;
};

/** Today's meals, all meals in the window (incl. tomorrow for thaw hints), and recipes planned from today on. */
type PlanToday = { meals: PlannedMeal[]; allMeals: PlannedMeal[]; planned: Set<string> };

/**
 * The Home tab (DESIGN 5.6, 20.8): what needs attention, tonight's meal (5.9), this month's share used (5.7), rescue
 * recipes, the grocery list in a row, and recent activity.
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
    mealPlanService,
    preferences,
    pantry,
    pantryService,
    grocery,
    activity,
    stats,
    recipes,
    mealPlan,
    households,
    storeMode,
    clock,
  } = useServices();
  const snackbars = useSnackbars();
  const prefs = usePreferences();
  const wide = useWide();
  const today = useToday(clock);
  const firstDay = useFirstDay();
  const hid = me.householdId;
  const actor = useMemo(() => ({ uid: me.user.uid, name: me.displayName }), [me]);
  const [addOpen, setAddOpen] = useState(false);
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
  const groceryItems = useObservable<GroceryItem[]>(
    useMemo(
      () =>
        grocery.observeLists(hid).pipe(
          map((lists) => (lists.find((l) => l.isDefault) ?? lists[0])?.id),
          distinctUntilChanged(),
          switchMap((id) => (id === undefined ? of([]) : grocery.observeItems(hid, id))),
          retryLoading(load),
          startWith([]),
        ),
      [grocery, hid, load],
    ),
    [],
  );
  // Current + previous month (at most 2 tiny docs) as Your kitchen reads them.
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
  // Yesterday too, for "Did you cook this?" on the week's first morning.
  const yesterday = addDays(today, -1);
  const queryStart = yesterday < weekStart ? yesterday : weekStart;
  // Null until it has loaded, so Tonight doesn't offer to plan a dinner that is planned.
  const week = useObservable<PlanToday | null>(
    useMemo(
      () =>
        mealPlan.observe(hid, queryStart, queryEnd).pipe(
          map((plan) => ({
            meals: PlanDays.meals(MealWeek.build(weekStart, plan.meals, today).find((d) => d.isToday)!),
            allMeals: plan.meals,
            planned: MealWeek.plannedFrom(plan.meals, today),
          })),
          retryLoading(load),
        ),
      [mealPlan, hid, weekStart, queryStart, queryEnd, today, load],
    ),
    null,
  );
  const members = useObservable<Member[]>(
    useMemo(() => households.observeMembers(hid).pipe(retryLoading<Member[]>(undefined, [])), [households, hid]),
    [],
  );
  // The stores someone is at now (DESIGN 20.16). A list's items are read only while someone shops it.
  const myUid = me.user.uid;
  const stores = useObservable<StoreNow[]>(
    useMemo(
      () =>
        watchShoppers(households.observeMembers(hid), grocery.observeLists(hid), myUid, storeMode.stay$, clock).pipe(
          switchMap((visits) =>
            visits.length === 0
              ? of([])
              : combineLatest(
                  visits.map((visitors) =>
                    grocery.observeItems(hid, visitors.listId).pipe(
                      map((items): StoreNow => ({ visitors, left: items.filter((i) => !i.checked).length })),
                      startWith<StoreNow>({ visitors, left: null }),
                    ),
                  ),
                ),
          ),
          retryLoading<StoreNow[]>(undefined, []),
        ),
      [households, grocery, storeMode, clock, hid, myUid],
    ),
    [],
  );
  // Authors are named from the member list (by actorUid), not by the name stored with the event.
  const named = useMemo(
    () => ActivityFeed.named(recent, new Map(members.map((m) => [m.uid, m.displayName]))),
    [recent, members],
  );
  const summary = data ? HomeDashboard.summary(data, groceryItems, named, today) : null;
  // Saved recipes that use food expiring soon, but not those already planned this week (DESIGN 5.6).
  const useItUp = data && box ? UseItUp.suggestions(box.recipes, data, today, week?.planned) : [];
  const thawHints = data && box ? ThawHints.forTomorrow(week?.allMeals ?? [], box.recipes, data, today) : [];
  const hour = new Date(useNow(clock)).getHours();
  const asked =
    data && box && week
      ? CookedPrompt.meal(
          week.allMeals,
          new Set(box.recipes.map((r) => r.id)),
          new Set(prefs.notCookedMeals),
          today,
          hour,
        )
      : null;
  const askedRecipe = asked && box?.recipes.find((r) => r.id === asked.recipeId);
  const cooked = (meal: PlannedMeal, recipe: Recipe, pantryNow: PantryData) => {
    const amounts = new Map(
      Cooking.lines(recipe, pantryNow, recipeWords(), MealPlanGrocery.factor(meal, recipe))
        .filter(CookLines.selectedByDefault)
        .map((l) => [l.product.id, CookLines.defaultAmount(l)]),
    );
    void mealPlanService.cooked(hid, actor, meal, recipe, amounts, pantryNow).then(
      (undo) =>
        snackbars.showUndo(str('plan_cooked_done', meal.title), () => void pantryService.undo(hid, actor, undo)),
      (e: unknown) => snackbars.show(str(messageId(e))),
    );
  };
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
  const rescuedShare = insights ? MonthTotals.usedShare(insights.current) : null;
  return (
    <TabScaffold
      title={str('tab_home')}
      eyebrow={homeDate(today)}
      onOpenSettings={navigation.openSettings}
      joinRequests={joinRequests}
      testId="screen_home"
      wide
      fab={
        wide ? undefined : (
          <FabMenu
            open={addOpen}
            onOpenChange={setAddOpen}
            label={str('home_add')}
            testId="fab_home_add"
            actions={[
              {
                label: str('home_add_pantry_item'),
                icon: 'outlined/kitchen',
                testId: 'home_add_pantry_item',
                onClick: navigation.openPantryAdd,
              },
              {
                label: str('home_add_grocery_item'),
                icon: 'outlined/shopping_cart',
                testId: 'home_add_grocery_item',
                onClick: navigation.addGroceryItem,
              },
              {
                label: str('home_add_meal'),
                icon: 'outlined/calendar_month',
                testId: 'home_add_meal',
                onClick: navigation.addMeal,
              },
              {
                label: str('home_add_recipe'),
                icon: 'outlined/menu_book',
                testId: 'home_add_recipe',
                onClick: navigation.addRecipe,
              },
            ]}
          />
        )
      }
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
        ) : undefined
      }
    >
      {loadFailed ? <LoadError onRetry={() => load.retry()} /> : <OfflineBanner offline={!!data?.fromCache} />}
      <div className={`sn-home ${wide ? 'sn-home--wide' : ''}`}>
        {stores.length > 0 && <StoresNow stores={stores} onOpenList={navigation.openGroceryList} />}
        <InstallCard />
        {joinRequests > 0 && <JoinRequestsCard count={joinRequests} onReview={navigation.reviewJoinRequests} />}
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
          <>
            {asked && askedRecipe && data && (
              <CookedQuestionCard
                title={asked.title}
                onYes={() => cooked(asked, askedRecipe, data)}
                onNo={() => preferences.set({ notCookedMeals: [...prefs.notCookedMeals.slice(-9), asked.id] })}
              />
            )}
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
              todayMeals={week?.meals ?? null}
              thawHints={thawHints}
              members={members}
              remindersOff={remindersOff}
              onMoveToFridge={moveToFridge}
              onUsedUp={usedUpBatch}
            />
          </>
        )}
      </div>
    </TabScaffold>
  );
}

/**
 * Home's two columns in a wide window (DESIGN 18.9): what needs doing on the left (Needs attention, Tonight,
 * Rescue recipes), the household's state on the right (Used before expiring, Groceries, Recent activity). Each column keeps the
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
  onMoveToFridge,
  onUsedUp,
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
  /** Null until the plan has loaded. */
  todayMeals: PlannedMeal[] | null;
  thawHints: ThawHint[];
  members: Member[];
  remindersOff: boolean;
  onMoveToFridge: (batch: StockBatch) => void;
  onUsedUp: (batch: StockBatch) => void;
}) {
  const startHere = summary.pantryEmpty && summary.groceryCount === 0 && recipesEmpty && (
    <StartHereCard navigation={navigation} />
  );
  const attention = (
    <NeedsAttentionCard
      summary={summary}
      today={today}
      navigation={navigation}
      remindersOff={remindersOff}
      onUsedUp={onUsedUp}
    />
  );
  const tonight = todayMeals && (
    <TonightCard
      wide={wide}
      meals={todayMeals}
      recipes={recipes}
      pantry={pantryData}
      today={today}
      thawHints={thawHints}
      members={members}
      myUid={myUid}
      navigation={navigation}
      onMoveToFridge={onMoveToFridge}
    />
  );
  const used = insights && <UsedBeforeExpiringCard insights={insights} onOpen={navigation.openInsights} />;
  const rescue = useItUp.length > 0 && (
    <RescueRecipes suggestions={useItUp} today={today} onOpen={navigation.openRecipe} />
  );
  const groceries = <GroceriesRow summary={summary} onOpen={navigation.openGroceries} />;
  const activity = <RecentActivity events={summary.recent} myUid={myUid} />;
  return (
    <>
      {startHere}
      {wide ? (
        <HomeColumns
          left={
            <>
              {attention}
              {tonight}
              {rescue}
            </>
          }
          right={
            <>
              {used}
              {groceries}
              {activity}
            </>
          }
        />
      ) : (
        <>
          {attention}
          {tonight}
          {used}
          {rescue}
          {groceries}
          {activity}
        </>
      )}
    </>
  );
}
