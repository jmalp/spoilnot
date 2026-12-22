import { useEffect, useMemo, useRef, useState, type ReactNode, type RefObject } from 'react';
import { filter, firstValueFrom, map, of, switchMap, take, timeout } from 'rxjs';
import { useSessionDraft } from '../../core/drafts';
import { messageId } from '../../core/errors';
import { useLoadRetry, useObservable, useToday } from '../../core/hooks';
import { retryLoading } from '../../domain/load';
import { plural, str } from '../../core/i18n';
import { useNav } from '../../core/NavProvider';
import { useHouseholdSession, useServices } from '../../core/services';
import type { GroceryItem, GroceryList } from '../../domain/grocery/models';
import type { Member } from '../../domain/household';
import type { PantryData } from '../../domain/pantry/models';
import { naturalOrder } from '../../domain/pantry/rules';
import {
  MEAL_SLOTS,
  type MealPlanData,
  type MealSlot,
  type MealTemplate,
  type PlannedMeal,
} from '../../domain/plan/models';
import { MealPlanGrocery } from '../../domain/plan/service';
import { planRescueWeek } from '../../domain/plan/rescue';
import { MealWeek, PlanDays, type PlanDay } from '../../domain/plan/week';
import { Cooking, UseItUp } from '../../domain/recipes/cooking';
import type { Recipe } from '../../domain/recipes/models';
import { addDays, daysBetween, sortedWith, type LocalDate } from '../../domain/time';
import type { Undo } from '../../domain/write';
import {
  Button,
  HighlightCard,
  Icon,
  IconButton,
  LabelChip,
  ListGroup,
  Menu,
  MenuItem,
  PlainCard,
  Progress,
  SearchField,
  SHORT_MS,
  useSnackbars,
} from '../kit';
import { CookedSheet } from '../recipes/RecipeSheets';
import { durationText } from '../recipes/components';
import { LoadError, OfflineBanner, TabScaffold } from '../Scaffold';
import { useBottomCard } from '../BottomCard';
import { useWide } from '../wide';
import { CookedLabel, cookNames, dayTitle, shortDate, shortWeekday, slotLabel, useFirstDay } from './components';
import {
  AddMealSheet,
  CopyPreviousWeekSheet,
  MealSheet,
  SaveTemplateDialog,
  WeekGrocerySheet,
  WeekTemplatesSheet,
} from './PlanSheets';
import { PlanDrafts, type PlanSheetDraft } from './planDrafts';
import '../recipes/recipes.css';
import './plan.css';
import { recipeWords } from '../recipes/words';

/** How long Copy last week waits for the server before using the phone's copy. */
const COPY_WAIT_MS = 5_000;
const NO_PANTRY: PantryData = { products: [], batches: [], fromCache: false };
const PLAN_DRAG_MIME = 'application/x-spoilnot-plan';

type PlanDragPayload = { kind: 'meal'; mealId: string } | { kind: 'recipe'; recipeId: string };

/**
 * The Plan tab (DESIGN 5.9): one week of meals, who cooks them, and adding, changing and removing meals; the week's
 * ingredients to a grocery list, Cooked, and Use it up in the picker. The pantry and grocery lists are listened to
 * only while a sheet that needs them is open.
 */
export function PlanScreen({
  onOpenSettings,
  joinRequests,
  weekOffset,
  onWeekOffset,
  onOpenRecipe,
}: {
  onOpenSettings: () => void;
  joinRequests: number;
  /** Weeks from this one (0 = this week), kept by the shell as the app's view model keeps it. */
  weekOffset: number;
  onWeekOffset: (offset: number) => void;
  onOpenRecipe: (id: string) => void;
}) {
  const nav = useNav();
  const me = useHouseholdSession();
  const { mealPlan, mealPlanService, pantry, households, recipes, clock } = useServices();
  const snackbars = useSnackbars();
  const wide = useWide();
  const today = useToday(clock);
  const hid = me.householdId;
  const actor = useMemo(() => ({ uid: me.user.uid, name: me.displayName }), [me]);
  const firstDay = useFirstDay();
  const thisWeek = MealWeek.start(today, firstDay);
  const start = addDays(thisWeek, weekOffset * 7);

  // "Couldn't load. Retry" (DESIGN 6.7): the week listens again instead of spinning (after v1, WEB-10).
  const { load, failed: loadFailed } = useLoadRetry();
  // Tagged with its week: the last week's data stays on screen until the new week's first answer.
  const plan = useObservable<(MealPlanData & { start: LocalDate }) | null>(
    useMemo(
      () =>
        mealPlan.observe(hid, start, MealWeek.end(start)).pipe(
          map((data) => ({ ...data, start })),
          retryLoading(load),
        ),
      [mealPlan, hid, start, load],
    ),
    null,
  );
  const members = useObservable<Member[]>(
    useMemo(
      () =>
        households.observeMembers(hid).pipe(
          map((all) => sortedWith(all, (a, b) => naturalOrder(a.displayName, b.displayName))),
          retryLoading(undefined, [] as Member[]),
        ),
      [households, hid],
    ),
    [],
  );
  const box = useObservable(recipes.box$, null);
  const recipeList = useMemo(
    () => sortedWith(box?.recipes ?? [], (a, b) => naturalOrder(a.content.title, b.content.title)),
    [box],
  );
  const days = plan ? MealWeek.build(start, plan.meals, today) : [];
  const canShop = MealPlanGrocery.toShop(days, recipeList).length > 0;
  const weekMeals = days.flatMap(PlanDays.meals);
  const openDinnerCount = days.filter((d) => d.slots.dinner.length === 0).length;

  // Add meal or a meal's sheet, with what was picked in it, kept through a reload (after v1, REL-09).
  const [sheet, setSheet] = useSessionDraft<PlanSheetDraft | null>(`plan.${hid}`, PlanDrafts.parse, null);
  const adding = sheet?.kind === 'add' ? sheet : null;
  const openMealId = sheet?.kind === 'meal' ? sheet.mealId : null;
  const closeSheet = () => setSheet(null);
  const editSheet = <T extends PlanSheetDraft>(change: Partial<T>) =>
    setSheet((d) => (d === null ? d : ({ ...d, ...change } as PlanSheetDraft)));
  // A sheet restored after a reload opens on its own week, which the shell does not keep.
  const restoring = useRef(sheet !== null);
  useEffect(() => {
    if (!restoring.current) return;
    restoring.current = false;
    if (sheet === null) return;
    const week = MealWeek.start(sheet.date, firstDay);
    if (week !== start) onWeekOffset(daysBetween(thisWeek, week) / 7);
  }, [sheet, firstDay, start, thisWeek, onWeekOffset]);
  const [cookingId, setCookingId] = useState<string | null>(null);
  const daysList = useRef<HTMLDivElement>(null);
  const [shopping, setShopping] = useState(false);
  const [pickingCopyWeek, setPickingCopyWeek] = useState(false);
  const [savingTemplate, setSavingTemplate] = useState(false);
  const [browsingTemplates, setBrowsingTemplates] = useState(false);
  const [recipeDrawerOpen, setRecipeDrawerOpen] = useState(false);
  const [drawerSearch, setDrawerSearch] = useState('');
  const [planSearch, setPlanSearch] = useState('');
  const [selectedDateState, setSelectedDateState] = useState<LocalDate | null>(null);
  const weekDates = useMemo(() => MealWeek.days(start), [start]);
  const defaultFocusDate = useMemo(
    () => (weekDates.includes(today) ? today : (weekDates[0] ?? today)),
    [weekDates, today],
  );
  const selectedDate =
    selectedDateState && weekDates.includes(selectedDateState) ? selectedDateState : defaultFocusDate;
  useBottomCard('plan', {
    query: planSearch,
    onQueryChange: setPlanSearch,
    placeholder: str('plan_search_meals'),
    clearLabel: str('action_clear_search'),
    actionLabel: str('plan_add'),
    onActionClick: () => setSheet(PlanDrafts.addMeal(selectedDate, 'dinner')),
    fieldTestId: 'plan_search',
    actionTestId: 'plan_quick_add',
  });
  const [dragging, setDragging] = useState<PlanDragPayload | null>(null);
  const [dropSlotKey, setDropSlotKey] = useState<string | null>(null);
  const templates = useObservable<MealTemplate[]>(
    useMemo(
      () =>
        browsingTemplates && mealPlan.observeTemplates
          ? mealPlan.observeTemplates(hid).pipe(retryLoading<MealTemplate[]>(undefined, []))
          : of([]),
      [browsingTemplates, mealPlan, hid],
    ),
    [],
  );
  const findMeal = (id: string | null) => (id === null ? null : (weekMeals.find((m) => m.id === id) ?? null));
  const openMeal = findMeal(openMealId);
  const recipeOf = (meal: PlannedMeal) => recipeList.find((r) => r.id === meal.recipeId) ?? null;

  const failed = (e: unknown) => snackbars.show(str(messageId(e)));
  const act = (work: () => Promise<unknown>) => void work().catch(failed);
  const withUndo = (work: () => Promise<Undo | null>, message: string) =>
    void work().then((undo) => {
      if (undo) snackbars.showUndo(message, () => void mealPlanService.undo(hid, actor, undo));
    }, failed);
  const slotMeals = (date: LocalDate, slot: MealSlot) => days.find((d) => d.date === date)?.slots[slot] ?? [];

  const handleDropOnSlot = (date: LocalDate, slot: MealSlot, payload: PlanDragPayload | null) => {
    setDragging(null);
    setDropSlotKey(null);
    if (!payload) return;
    if (payload.kind === 'meal') {
      const meal = weekMeals.find((m) => m.id === payload.mealId);
      if (!meal || (meal.date === date && meal.slot === slot)) return;
      withUndo(
        () => mealPlanService.move(hid, actor, meal, date, slot, slotMeals(date, slot)),
        str('plan_moved', meal.title),
      );
      return;
    }
    const recipe = recipeList.find((r) => r.id === payload.recipeId);
    if (!recipe) return;
    act(async () => {
      await mealPlanService.addRecipe(hid, actor, date, slot, recipe, [], slotMeals(date, slot));
      snackbars.show(str('plan_add_title', slotLabel(slot), dayTitle(date)));
    });
  };

  const filteredDrawerRecipes = useMemo(() => {
    const q = drawerSearch.trim().toLowerCase();
    if (!q) return recipeList;
    return recipeList.filter((r) => r.content.title.toLowerCase().includes(q));
  }, [recipeList, drawerSearch]);

  const recipeAside =
    wide && recipeDrawerOpen ? (
      <section
        className="sn-plan-drawer"
        aria-label={str('web_plan_drag_recipe_drawer')}
        data-testid="plan_recipe_drawer"
      >
        <div className="sn-plan-drawer__header">
          <h2 className="t-card-title">{str('web_plan_drag_recipe_drawer')}</h2>
          <IconButton icon="round/close" label={str('web_close')} onClick={() => setRecipeDrawerOpen(false)} />
        </div>
        <p className="t-body-small c-on-surface-variant sn-plan-drawer__hint">{str('web_plan_drag_hint')}</p>
        <SearchField
          value={drawerSearch}
          onValueChange={setDrawerSearch}
          placeholder={str('recipe_search')}
          clearLabel={str('action_clear_search')}
          testId="plan_drawer_search"
        />
        <div className="sn-plan-drawer__list">
          {filteredDrawerRecipes.map((recipe) => {
            const time = durationText(recipe.content.totalMinutes);
            return (
              <div
                key={recipe.id}
                className="sn-plan-drawer__item"
                draggable
                data-testid={`plan_drawer_recipe_${recipe.id}`}
                onDragStart={(e) => {
                  const payload: PlanDragPayload = { kind: 'recipe', recipeId: recipe.id };
                  setDragging(payload);
                  e.dataTransfer.effectAllowed = 'copy';
                  e.dataTransfer.setData(PLAN_DRAG_MIME, JSON.stringify(payload));
                  e.dataTransfer.setData('text/plain', recipe.content.title);
                }}
                onDragEnd={() => {
                  setDragging(null);
                  setDropSlotKey(null);
                }}
              >
                <span className="c-on-surface-variant sn-plan-drawer__grip" aria-hidden>
                  <Icon name="round/drag_indicator" size={18} />
                </span>
                <span className="sn-plan-drawer__text">
                  <span className="t-row-title sn-plan-drawer__title">{recipe.content.title}</span>
                  {time && <span className="t-body-small c-on-surface-variant">{time}</span>}
                </span>
              </div>
            );
          })}
        </div>
      </section>
    ) : undefined;

  const copyPreviousWeek = (weeksAgo: number) => {
    if (!plan || weeksAgo < 1) return;
    // Previous week from the server when it answers within a few seconds, otherwise from the phone's copy.
    const from = addDays(start, -7 * weeksAgo);
    const week = mealPlan.observe(hid, from, MealWeek.end(from));
    act(async () => {
      const previous = await firstValueFrom(
        week.pipe(
          filter((d) => !d.fromCache),
          timeout({ first: COPY_WAIT_MS, with: () => week.pipe(take(1)) }),
        ),
      );
      const copied = await mealPlanService.copyWeek(hid, actor, previous.meals, from, start, weekMeals);
      if (!copied) {
        const emptyKey = weeksAgo === 1 ? 'plan_copy_none' : 'plan_copy_week_none';
        const alreadyKey = weeksAgo === 1 ? 'plan_copy_already' : 'plan_copy_week_already';
        snackbars.show(str(previous.meals.length === 0 ? emptyKey : alreadyKey));
      } else {
        const key = weeksAgo === 1 ? 'plan_copied_meals' : 'plan_copied_meals_generic';
        snackbars.showUndo(plural(key, copied[0], copied[0]), () => void mealPlanService.undo(hid, actor, copied[1]));
      }
    });
  };
  const copyLastWeek = () => copyPreviousWeek(1);

  const autoFillRescueWeek = () => {
    if (!plan) return;
    act(async () => {
      const pantrySnapshot = await firstValueFrom(
        pantry.observe(hid).pipe(timeout({ first: COPY_WAIT_MS, with: () => of(NO_PANTRY) })),
      );
      const assignments = planRescueWeek(days, recipeList, pantrySnapshot, today);
      if (assignments.length === 0) {
        snackbars.show(str('plan_rescue_none'));
        return;
      }
      const res = await mealPlanService.addRecipes(
        hid,
        actor,
        assignments.map((a) => ({ date: a.date, recipe: a.recipe })),
        'dinner',
        weekMeals,
      );
      if (res) {
        snackbars.showUndo(
          plural('plan_rescue_filled', res[0], res[0]),
          () => void mealPlanService.undo(hid, actor, res[1]),
        );
      }
    });
  };

  const saveWeekTemplate = (name: string) => {
    if (weekMeals.length === 0) return;
    act(async () => {
      const saved = await mealPlanService.saveTemplate(hid, actor, name, start, weekMeals);
      if (saved) snackbars.show(str('plan_template_saved', saved.name));
    });
  };

  const applyWeekTemplate = (template: MealTemplate) => {
    act(async () => {
      const applied = await mealPlanService.applyTemplate(hid, actor, template, start, weekMeals);
      if (!applied) snackbars.show(str('plan_template_already'));
      else
        snackbars.showUndo(
          plural('plan_template_applied', applied[0], applied[0], template.name),
          () => void mealPlanService.undo(hid, actor, applied[1]),
        );
    });
  };

  const deleteWeekTemplate = (template: MealTemplate) =>
    withUndo(() => mealPlanService.deleteTemplate(hid, actor, template), str('plan_template_deleted', template.name));

  const cook = (meal: PlannedMeal) => {
    // A recipe meal opens the sheet of what it used; a meal without a saved recipe is marked cooked at once.
    if (recipeOf(meal)) setCookingId(meal.id);
    else
      withUndo(
        () => mealPlanService.cooked(hid, actor, meal, null, new Map(), NO_PANTRY),
        str('plan_cooked_done', meal.title),
      );
  };

  const rangeLabel = str('plan_week_range', shortDate(start), shortDate(MealWeek.end(start)));
  const eyebrowText = weekOffset === 0 ? str('plan_eyebrow_this_week') : undefined;
  return (
    <TabScaffold
      title={str('tab_plan')}
      eyebrow={eyebrowText}
      onOpenSettings={onOpenSettings}
      joinRequests={joinRequests}
      innerScroll
      testId="screen_plan"
      wide
      aside={recipeAside}
      actions={
        <>
          {recipeList.length > 0 && (
            <Button
              variant={wide ? 'tonal' : 'filled'}
              icon="round/auto_awesome"
              className="sn-plan-header-pill"
              data-testid="plan_rescue_week"
              onClick={autoFillRescueWeek}
            >
              {str('plan_rescue_week')}
            </Button>
          )}
          {wide && recipeList.length > 0 && (
            <Button
              variant={recipeDrawerOpen ? 'tonal' : 'outlined'}
              icon="outlined/menu_book"
              className="sn-plan-header-pill"
              data-testid="plan_recipes_drawer_toggle"
              onClick={() => setRecipeDrawerOpen((o) => !o)}
            >
              {str('web_plan_drag_recipe_drawer')}
            </Button>
          )}
          {canShop && (
            <Button
              variant={wide ? 'filled' : 'tonal'}
              icon="round/add_shopping_cart"
              className="sn-plan-header-pill"
              aria-label={str('plan_shop')}
              data-testid="plan_shop"
              onClick={() => setShopping(true)}
            >
              {str('plan_shop_short')}
            </Button>
          )}
          <PlanMenu
            canClear={weekMeals.length > 0}
            onCopy={copyLastWeek}
            onCopyOther={() => setPickingCopyWeek(true)}
            onSaveTemplate={() => setSavingTemplate(true)}
            onOpenTemplates={() => setBrowsingTemplates(true)}
            // Undo, no dialog (after v1, R13 and DESIGN 6.1).
            onClear={() => withUndo(() => mealPlanService.clear(hid, actor, weekMeals), str('plan_cleared'))}
          />
        </>
      }
    >
      {loadFailed ? <LoadError onRetry={() => load.retry()} /> : <OfflineBanner offline={!!plan?.fromCache} />}
      {/* The week bar and the row of days stay above the days while they scroll (DESIGN 19.12). */}
      <div className="sn-plan-controls">
        {wide ? (
          <>
            <WeekSwitcher
              start={start}
              onPrevious={() => onWeekOffset(weekOffset - 1)}
              onNext={() => onWeekOffset(weekOffset + 1)}
            />
            {weekOffset !== 0 && (
              <Button
                variant="text"
                large
                className="sn-week-this t-button-medium"
                data-testid="plan_this_week"
                onClick={() => onWeekOffset(0)}
              >
                {str('plan_this_week')}
              </Button>
            )}
          </>
        ) : (
          <div className="sn-week-inline">
            <IconButton
              icon="round/keyboard_arrow_left"
              label={str('plan_previous_week')}
              data-testid="plan_previous_week"
              onClick={() => onWeekOffset(weekOffset - 1)}
            />
            <span className="t-chip-label sn-week-inline__range" data-testid="plan_week_range">
              {rangeLabel}
            </span>
            {weekOffset !== 0 && (
              <button
                type="button"
                className="sn-week-inline__today m3-state"
                data-testid="plan_this_week"
                onClick={() => onWeekOffset(0)}
              >
                {str('plan_today')}
              </button>
            )}
            <IconButton
              icon="round/keyboard_arrow_right"
              label={str('plan_next_week')}
              data-testid="plan_next_week"
              onClick={() => onWeekOffset(weekOffset + 1)}
            />
          </div>
        )}
        <DayRow
          dates={weekDates}
          today={today}
          selected={!wide ? selectedDate : null}
          onPick={(date) => {
            if (!wide) setSelectedDateState(date);
            else showDay(daysList.current, date);
          }}
        />
        {!wide && plan !== null && openDinnerCount > 0 && recipeList.length > 0 && weekMeals.length > 0 && (
          <div className="sn-plan-rescue-banner" data-testid="plan_open_nights_banner">
            <span className="t-body-small sn-plan-rescue-banner__text">
              <strong>{plural('plan_open_nights', openDinnerCount, openDinnerCount)}</strong>
              {' · '}
              {str('plan_open_nights_hint')}
            </span>
            <button type="button" className="sn-plan-rescue-banner__btn m3-state" onClick={autoFillRescueWeek}>
              {str('plan_fill_short')}
            </button>
          </div>
        )}
      </div>
      {plan === null ? (
        <div className="sn-centered">{!loadFailed && <Progress />}</div>
      ) : (
        <PlanDaysList
          days={
            planSearch.trim()
              ? days.filter((d) =>
                  PlanDays.meals(d).some((m) => m.title.toLowerCase().includes(planSearch.trim().toLowerCase())),
                )
              : !wide
                ? days.filter((d) => d.date === selectedDate)
                : days
          }
          compact={!wide}
          members={members}
          myUid={me.user.uid}
          recipeIds={new Set(recipeList.map((r) => r.id))}
          onAdd={(date, slot) => setSheet(PlanDrafts.addMeal(date, slot))}
          onOpen={(meal) => setSheet(PlanDrafts.meal(meal))}
          loaded={plan.start === start}
          allEmpty={plan.start === start && days.every(PlanDays.isEmpty)}
          onCopyLastWeek={copyLastWeek}
          onRescueWeek={recipeList.length > 0 ? autoFillRescueWeek : undefined}
          onBrowseTemplates={!wide ? () => setBrowsingTemplates(true) : undefined}
          listRef={daysList}
          draggable={wide}
          dragging={dragging}
          dropSlotKey={dropSlotKey}
          onDragStartMeal={(meal) => setDragging({ kind: 'meal', mealId: meal.id })}
          onDragEnd={() => {
            setDragging(null);
            setDropSlotKey(null);
          }}
          onDragHoverSlot={setDropSlotKey}
          onDropSlot={handleDropOnSlot}
        />
      )}
      {adding && (
        <AddMealSheetFor
          planned={MealWeek.plannedFrom(weekMeals, today)}
          draft={adding}
          onDraft={editSheet}
          recipes={recipeList}
          members={members}
          myUid={me.user.uid}
          onDismiss={closeSheet}
          onAddRecipe={(recipe, cooks) => {
            closeSheet();
            act(() =>
              mealPlanService.addRecipe(
                hid,
                actor,
                adding.date,
                adding.slot,
                recipe,
                cooks,
                slotMeals(adding.date, adding.slot),
              ),
            );
          }}
          onAddOther={(title, cooks) => {
            closeSheet();
            act(() =>
              mealPlanService.addOther(
                hid,
                actor,
                adding.date,
                adding.slot,
                title,
                cooks,
                slotMeals(adding.date, adding.slot),
              ),
            );
          }}
        />
      )}
      {openMeal && sheet?.kind === 'meal' && (
        <MealSheet
          key={openMeal.id}
          meal={openMeal}
          draft={sheet}
          onDraft={editSheet}
          members={members}
          myUid={me.user.uid}
          recipeExists={recipeOf(openMeal) !== null}
          recipeServings={recipeOf(openMeal)?.content.servings ?? null}
          weekDays={MealWeek.days(start)}
          onDismiss={closeSheet}
          onSave={(servings, cooks, note) => {
            closeSheet();
            act(() => mealPlanService.update(hid, actor, openMeal, servings, cooks, note));
          }}
          onCook={() => {
            closeSheet();
            cook(openMeal);
          }}
          onNotCooked={() => {
            closeSheet();
            act(() => mealPlanService.notCooked(hid, actor, openMeal));
          }}
          onMove={(date, slot) => {
            closeSheet();
            withUndo(
              () => mealPlanService.move(hid, actor, openMeal, date, slot, slotMeals(date, slot)),
              str('plan_moved', openMeal.title),
            );
          }}
          onOpenRecipe={() => {
            closeSheet();
            if (openMeal.recipeId) onOpenRecipe(openMeal.recipeId);
          }}
          onRemove={() => {
            closeSheet();
            withUndo(() => mealPlanService.remove(hid, actor, openMeal), str('plan_removed', openMeal.title));
          }}
        />
      )}
      {cookingId && findMeal(cookingId) && recipeOf(findMeal(cookingId)!) && (
        <CookedSheetFor
          meal={findMeal(cookingId)!}
          recipe={recipeOf(findMeal(cookingId)!)!}
          onDismiss={() => setCookingId(null)}
          onDone={(meal, recipe, amounts, pantry) => {
            setCookingId(null);
            withUndo(
              () => mealPlanService.cooked(hid, actor, meal, recipe, amounts, pantry),
              str('plan_cooked_done', meal.title),
            );
          }}
        />
      )}
      {shopping && (
        <WeekGroceryFor
          days={days}
          recipes={recipeList}
          onDismiss={() => setShopping(false)}
          onAdded={(listName) => {
            setShopping(false);
            snackbars.showAction(
              str('recipe_added_to_list', listName),
              str('web_action_view_list'),
              () => nav.showRoot('groceries'),
              SHORT_MS,
            );
          }}
        />
      )}
      {pickingCopyWeek && (
        <CopyPreviousWeekSheet
          weekStart={start}
          onChoose={(weeksAgo) => {
            setPickingCopyWeek(false);
            copyPreviousWeek(weeksAgo);
          }}
          onDismiss={() => setPickingCopyWeek(false)}
        />
      )}
      {savingTemplate && (
        <SaveTemplateDialog
          onSave={(name) => {
            setSavingTemplate(false);
            saveWeekTemplate(name);
          }}
          onDismiss={() => setSavingTemplate(false)}
        />
      )}
      {browsingTemplates && (
        <WeekTemplatesSheet
          templates={templates}
          onApply={(tpl) => {
            setBrowsingTemplates(false);
            applyWeekTemplate(tpl);
          }}
          onDelete={deleteWeekTemplate}
          onDismiss={() => setBrowsingTemplates(false)}
        />
      )}
    </TabScaffold>
  );
}

function PlanMenu({
  canClear,
  onCopy,
  onCopyOther,
  onSaveTemplate,
  onOpenTemplates,
  onClear,
}: {
  canClear: boolean;
  onCopy: () => void;
  onCopyOther: () => void;
  onSaveTemplate: () => void;
  onOpenTemplates: () => void;
  onClear: () => void;
}) {
  const [open, setOpen] = useState(false);
  return (
    <span className="sn-anchor">
      <IconButton
        icon="round/more_vert"
        label={str('plan_more_actions')}
        data-testid="plan_menu"
        onClick={() => setOpen(true)}
      />
      <Menu open={open} onDismiss={() => setOpen(false)}>
        <MenuItem
          label={str('plan_copy_last_week')}
          testId="plan_copy_last_week"
          onClick={() => {
            setOpen(false);
            onCopy();
          }}
        />
        <MenuItem
          label={str('plan_copy_other_week')}
          testId="plan_copy_other_week"
          onClick={() => {
            setOpen(false);
            onCopyOther();
          }}
        />
        <MenuItem
          label={str('plan_templates')}
          testId="plan_templates"
          onClick={() => {
            setOpen(false);
            onOpenTemplates();
          }}
        />
        <MenuItem
          label={str('plan_save_template')}
          testId="plan_save_template"
          disabled={!canClear}
          onClick={() => {
            setOpen(false);
            onSaveTemplate();
          }}
        />
        <MenuItem
          label={str('plan_clear_week')}
          testId="plan_clear_week"
          disabled={!canClear}
          onClick={() => {
            setOpen(false);
            onClear();
          }}
        />
      </Menu>
    </span>
  );
}

/** "Oct 26 – Nov 1" between Previous and Next week, on a round bar of the row color (DESIGN 19.12). */
function WeekSwitcher({ start, onPrevious, onNext }: { start: LocalDate; onPrevious: () => void; onNext: () => void }) {
  return (
    <div className="sn-week-bar">
      <IconButton
        icon="round/keyboard_arrow_left"
        label={str('plan_previous_week')}
        data-testid="plan_previous_week"
        onClick={onPrevious}
      />
      <h2 className="t-section-title sn-week-bar__range" data-testid="plan_week_range">
        {str('plan_week_range', shortDate(start), shortDate(MealWeek.end(start)))}
      </h2>
      <IconButton
        icon="round/keyboard_arrow_right"
        label={str('plan_next_week')}
        data-testid="plan_next_week"
        onClick={onNext}
      />
    </div>
  );
}

/**
 * The week's days as buttons (DESIGN 19.12; the row of days in the app), in the week's order: the weekday's short
 * name over the day of the month, today's filled. Each is named in full for VoiceOver ("Saturday, Nov 14, today")
 * and shows that day. From 1.5× text the row scrolls sideways instead of shrinking (plan.css).
 */
function DayRow({
  dates,
  today,
  selected,
  onPick,
}: {
  dates: LocalDate[];
  today: LocalDate;
  selected: LocalDate | null;
  onPick: (date: LocalDate) => void;
}) {
  return (
    <div className="sn-day-row" data-testid="plan_day_row">
      {dates.map((date) => {
        const isToday = date === today;
        const isSelected = selected !== null ? date === selected : isToday;
        const title = dayTitle(date);
        return (
          <button
            key={date}
            type="button"
            className={`sn-day-button m3-state ${isSelected ? 'sn-day-button--today' : isToday ? 'sn-day-button--today-hint' : ''}`}
            aria-label={isToday ? str('plan_day_today', title) : title}
            aria-description={str('plan_show_day')}
            aria-pressed={selected !== null ? isSelected : undefined}
            data-testid={`plan_day_button_${date}`}
            onClick={() => onPick(date)}
          >
            <span className="t-chip-label sn-day-button__weekday" aria-hidden>
              {shortWeekday(date)}
            </span>
            <span className="t-section-title sn-day-button__number" aria-hidden>
              {Number(date.slice(8, 10))}
            </span>
          </button>
        );
      })}
    </div>
  );
}

function PlanDaysList({
  days,
  compact = false,
  members,
  myUid,
  recipeIds,
  onAdd,
  onOpen,
  loaded,
  allEmpty,
  onCopyLastWeek,
  onRescueWeek,
  onBrowseTemplates,
  listRef,
  draggable = false,
  dragging = null,
  dropSlotKey = null,
  onDragStartMeal,
  onDragEnd,
  onDragHoverSlot,
  onDropSlot,
}: {
  days: PlanDay[];
  compact?: boolean;
  members: Member[];
  myUid: string;
  recipeIds: Set<string>;
  onAdd: (date: LocalDate, slot: MealSlot) => void;
  onOpen: (meal: PlannedMeal) => void;
  /** The meals are the shown week's, not the last week's while the new one loads. */
  loaded: boolean;
  allEmpty?: boolean;
  onCopyLastWeek: () => void;
  onRescueWeek?: () => void;
  onBrowseTemplates?: () => void;
  listRef: RefObject<HTMLDivElement | null>;
  draggable?: boolean;
  dragging?: PlanDragPayload | null;
  dropSlotKey?: string | null;
  onDragStartMeal?: (meal: PlannedMeal) => void;
  onDragEnd?: () => void;
  onDragHoverSlot?: (key: string | null) => void;
  onDropSlot?: (date: LocalDate, slot: MealSlot, payload: PlanDragPayload | null) => void;
}) {
  const firstDate = days[0]?.date;
  // An empty week says how to fill it, with Copy last week out of the ⋮ menu too (after v1, UX-15).
  const empty = allEmpty ?? (loaded && days.every(PlanDays.isEmpty));
  // This week opens on today, not on the first day; an empty one at its sentence.
  useEffect(() => {
    const node = listRef.current;
    if (!node || !loaded) return;
    if (compact) {
      node.scrollTop = 0;
      return;
    }
    const today = empty ? null : node.querySelector<HTMLElement>('[data-today]');
    node.scrollTop = today ? dayTop(node, today) : 0;
    // Once per week, when its meals arrive: the first meal added to an empty week must not move the list.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [firstDate, loaded, compact]);
  return (
    <div className="sn-plan-days" data-testid="plan_days" ref={listRef}>
      {empty && <EmptyWeek onCopyLastWeek={onCopyLastWeek} onRescueWeek={onRescueWeek} />}
      {days.map((day) => (
        <DayCard
          key={day.date}
          day={day}
          compact={compact}
          members={members}
          myUid={myUid}
          recipeIds={recipeIds}
          onAdd={(slot) => onAdd(day.date, slot)}
          onOpen={onOpen}
          draggable={draggable}
          dragging={dragging}
          dropSlotKey={dropSlotKey}
          onDragStartMeal={onDragStartMeal}
          onDragEnd={onDragEnd}
          onDragHoverSlot={onDragHoverSlot}
          onDropSlot={onDropSlot}
        />
      ))}
      {onBrowseTemplates && (
        <div className="sn-plan-templates-card" data-testid="plan_templates_card">
          <div className="sn-plan-templates-card__text">
            <span className="t-row-title">{str('plan_templates_card_title')}</span>
            <span className="t-body-small c-on-surface-variant">{str('plan_templates_card_sub')}</span>
          </div>
          <button type="button" className="sn-plan-rescue-banner__btn m3-state" onClick={onBrowseTemplates}>
            {str('plan_browse_short')}
          </button>
        </div>
      )}
    </div>
  );
}

/** Where [day] starts in [list]'s content, less the list's 12 px of padding, so it shows at the top. */
const dayTop = (list: HTMLElement, day: HTMLElement) => day.offsetTop - list.offsetTop - 12;

/** Scrolls [list] to the card of [date]: a jump when the phone reduces motion. The last days go as far as it goes. */
function showDay(list: HTMLElement | null, date: LocalDate) {
  const day = list?.querySelector<HTMLElement>(`[data-day="${date}"]`);
  if (!list || !day) return;
  const reduce = typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches;
  list.scrollTo({ top: dayTop(list, day), behavior: reduce ? 'auto' : 'smooth' });
}

/** "Nothing planned this week…" with Rescue Week & Copy last week (after v1, UX-15), on a plain card. */
function EmptyWeek({ onCopyLastWeek, onRescueWeek }: { onCopyLastWeek: () => void; onRescueWeek?: () => void }) {
  return (
    <PlainCard className="sn-plan-empty" data-testid="plan_week_empty">
      <p className="t-body-large">{str('plan_week_empty')}</p>
      <div className="sn-start-here__actions">
        {onRescueWeek && (
          <Button
            variant="tonal"
            large
            icon="round/auto_awesome"
            className="t-button-medium"
            data-testid="plan_empty_rescue"
            onClick={onRescueWeek}
          >
            {str('plan_rescue_week')}
          </Button>
        )}
        <Button
          variant="tonal"
          large
          className="t-button-medium"
          data-testid="plan_empty_copy"
          onClick={onCopyLastWeek}
        >
          {str('plan_copy_last_week')}
        </Button>
      </div>
    </PlainCard>
  );
}

/**
 * One day (DESIGN 5.9, 19.8): today is the highlight card with a Today badge, never color alone; any other day is a
 * heading over a group of rows, a past day's heading in onSurfaceVariant. Each slot is a row with + to add to it, or
 * its meals, the first of them carrying the +.
 */
function readDragPayload(dt: DataTransfer, fallback: PlanDragPayload | null): PlanDragPayload | null {
  try {
    const raw = dt.getData(PLAN_DRAG_MIME);
    if (raw) {
      const parsed = JSON.parse(raw) as PlanDragPayload;
      if (parsed && (parsed.kind === 'meal' || parsed.kind === 'recipe')) return parsed;
    }
  } catch {
    // Fall back to in-memory drag state when DataTransfer is restricted.
  }
  return fallback;
}

function DayCard({
  day,
  compact = false,
  members,
  myUid,
  recipeIds,
  onAdd,
  onOpen,
  draggable = false,
  dragging = null,
  dropSlotKey = null,
  onDragStartMeal,
  onDragEnd,
  onDragHoverSlot,
  onDropSlot,
}: {
  day: PlanDay;
  compact?: boolean;
  members: Member[];
  myUid: string;
  recipeIds: Set<string>;
  onAdd: (slot: MealSlot) => void;
  onOpen: (meal: PlannedMeal) => void;
  draggable?: boolean;
  dragging?: PlanDragPayload | null;
  dropSlotKey?: string | null;
  onDragStartMeal?: (meal: PlannedMeal) => void;
  onDragEnd?: () => void;
  onDragHoverSlot?: (key: string | null) => void;
  onDropSlot?: (date: LocalDate, slot: MealSlot, payload: PlanDragPayload | null) => void;
}) {
  const title = dayTitle(day.date);
  const slotDropProps = (slot: MealSlot) => {
    const key = `${day.date}:${slot}`;
    if (!draggable) return { isDropTarget: false, handlers: {} };
    return {
      isDropTarget: dropSlotKey === key,
      handlers: {
        onDragOver: (e: React.DragEvent) => {
          e.preventDefault();
          e.dataTransfer.dropEffect = dragging?.kind === 'recipe' ? 'copy' : 'move';
          if (dropSlotKey !== key) onDragHoverSlot?.(key);
        },
        onDragLeave: (e: React.DragEvent) => {
          if (!e.currentTarget.contains(e.relatedTarget as Node | null) && dropSlotKey === key) {
            onDragHoverSlot?.(null);
          }
        },
        onDrop: (e: React.DragEvent) => {
          e.preventDefault();
          onDropSlot?.(day.date, slot, readDragPayload(e.dataTransfer, dragging));
        },
      },
    };
  };
  const rows = (
    <ListGroup nested={day.isToday || compact}>
      {MEAL_SLOTS.flatMap((slot) => {
        const add = compact ? (
          <button
            type="button"
            className="sn-plan-circle-btn m3-state"
            aria-label={str('plan_add_to', slotLabel(slot), title)}
            data-testid={`plan_add_${day.date}_${slot}`}
            onClick={() => onAdd(slot)}
          >
            <Icon name="round/add" size={18} />
          </button>
        ) : (
          <IconButton
            icon="round/add"
            label={str('plan_add_to', slotLabel(slot), title)}
            data-testid={`plan_add_${day.date}_${slot}`}
            onClick={() => onAdd(slot)}
          />
        );
        const meals = day.slots[slot];
        const drop = slotDropProps(slot);
        if (meals.length === 0) {
          return [
            <div
              key={slot}
              className={`sn-segment sn-plan-slot ${drop.isDropTarget ? 'sn-plan-drop-target' : ''}`}
              data-testid={`plan_slot_${day.date}_${slot}`}
              {...drop.handlers}
            >
              <div className="sn-plan-slot__text">
                <span className="t-label-large sn-plan-slot__name">{slotLabel(slot)}</span>
                {compact && <span className="t-body-small sn-plan-slot__empty">{str('plan_nothing_planned')}</span>}
              </div>
              {add}
            </div>,
          ];
        }
        return meals.map((meal, i) => (
          <MealRow
            key={meal.id}
            meal={meal}
            compact={compact}
            names={cookNames(meal.cooks, members, myUid)}
            deleted={meal.recipeId !== null && !recipeIds.has(meal.recipeId)}
            add={
              compact ? (
                <button
                  type="button"
                  className="sn-plan-circle-btn m3-state"
                  aria-label={str('plan_open_meal')}
                  onClick={() => onOpen(meal)}
                >
                  <Icon name="round/chevron_right" size={18} />
                </button>
              ) : i === 0 ? (
                add
              ) : null
            }
            onOpen={() => onOpen(meal)}
            draggable={draggable}
            dropTarget={i === 0 && drop.isDropTarget}
            dropHandlers={drop.handlers}
            onDragStartMeal={onDragStartMeal}
            onDragEnd={onDragEnd}
          />
        ));
      })}
    </ListGroup>
  );
  if (day.isToday) {
    return (
      <HighlightCard className="sn-plan-today" data-testid={`plan_day_${day.date}`} data-day={day.date} data-today>
        <div className="sn-plan-today__header">
          <h2 className="t-card-title">{title}</h2>
          <span className="sn-plan-today__badge t-chip-label">{str('plan_today')}</span>
        </div>
        {rows}
      </HighlightCard>
    );
  }
  if (compact) {
    return (
      <section className="sn-plan-focused-day" data-testid={`plan_day_${day.date}`} data-day={day.date}>
        <div className="sn-plan-today__header">
          <h2 className={`t-card-title ${day.isPast ? 'c-on-surface-variant' : ''}`}>{title}</h2>
        </div>
        {rows}
      </section>
    );
  }
  return (
    <section className="sn-plan-day" data-testid={`plan_day_${day.date}`} data-day={day.date}>
      <h2 className={`t-section-title sn-plan-day__title ${day.isPast ? 'c-on-surface-variant' : ''}`}>{title}</h2>
      {rows}
    </section>
  );
}

/**
 * A planned meal (DESIGN 5.9, 19.5): its slot over its title, then the servings, who cooks and Cooked. The row is one
 * button read as one sentence ("Dinner: Tacos, 4 servings, cooking: Sam, Cooked"); [add], the slot's +, is its own.
 */
function MealRow({
  meal,
  compact = false,
  names,
  deleted,
  add,
  onOpen,
  draggable = false,
  dropTarget = false,
  dropHandlers = {},
  onDragStartMeal,
  onDragEnd,
}: {
  meal: PlannedMeal;
  compact?: boolean;
  names: string[];
  deleted: boolean;
  add: ReactNode;
  onOpen: () => void;
  draggable?: boolean;
  dropTarget?: boolean;
  dropHandlers?: Record<string, unknown>;
  onDragStartMeal?: (meal: PlannedMeal) => void;
  onDragEnd?: () => void;
}) {
  const details = [
    deleted ? str('plan_recipe_deleted') : null,
    meal.servings !== null ? plural('plan_servings', meal.servings, meal.servings) : null,
  ].filter((d): d is string => d !== null);
  const cooked = meal.cookedAt !== null;
  const sentence = [
    str('home_today_meal_description', slotLabel(meal.slot), meal.title),
    ...details,
    names.length > 0 ? str('home_today_cooking', names.join(', ')) : null,
    cooked ? str('plan_cooked') : null,
  ]
    .filter((p): p is string => p !== null)
    .join(', ');
  return (
    <div
      className={`sn-segment sn-plan-meal ${compact ? 'sn-plan-meal--compact' : ''} ${draggable ? 'sn-plan-meal--draggable' : ''} ${dropTarget ? 'sn-plan-drop-target' : ''}`}
      draggable={draggable}
      onDragStart={
        draggable
          ? (e) => {
              const payload: PlanDragPayload = { kind: 'meal', mealId: meal.id };
              onDragStartMeal?.(meal);
              e.dataTransfer.effectAllowed = 'move';
              e.dataTransfer.setData(PLAN_DRAG_MIME, JSON.stringify(payload));
              e.dataTransfer.setData('text/plain', meal.title);
            }
          : undefined
      }
      onDragEnd={draggable ? onDragEnd : undefined}
      {...dropHandlers}
    >
      <button
        type="button"
        className="sn-plan-meal__main m3-state"
        aria-label={sentence}
        aria-description={str('plan_open_meal')}
        data-testid={`plan_meal_${meal.id}`}
        onClick={onOpen}
      >
        <span className="t-row-supporting c-on-surface-variant" aria-hidden>
          {slotLabel(meal.slot)}
        </span>
        <span className="t-row-title sn-plan-meal__title" aria-hidden>
          {meal.title}
        </span>
        {(details.length > 0 || names.length > 0 || cooked) && (
          <span className="sn-plan-meal__details" aria-hidden>
            {details.length > 0 && <span className="t-row-supporting c-on-surface-variant">{details.join(' · ')}</span>}
            {names.map((name) => (
              <LabelChip key={name} text={name} icon="round/person" kind="person" />
            ))}
            {cooked && <CookedLabel />}
          </span>
        )}
      </button>
      {add}
    </div>
  );
}

/**
 * The add sheet with the pantry for Use it up, leaving out the recipes the shown week already plans from today on
 * ([planned], UX-05); shown once the pantry has loaded, so it opens at its full height.
 */
function AddMealSheetFor({
  planned,
  ...props
}: Omit<Parameters<typeof AddMealSheet>[0], 'useItUp'> & { planned: ReadonlySet<string> }) {
  const me = useHouseholdSession();
  const { pantry, clock } = useServices();
  const today = useToday(clock);
  const data = useObservable<PantryData | null>(
    useMemo(() => pantry.observe(me.householdId).pipe(retryLoading(undefined, NO_PANTRY)), [pantry, me.householdId]),
    null,
  );
  if (data === null) return null;
  return <AddMealSheet {...props} useItUp={UseItUp.suggestions(props.recipes, data, today, planned)} />;
}

/** The Cooked sheet for a recipe meal: the pantry products it uses, at the meal's servings. */
function CookedSheetFor({
  meal,
  recipe,
  onDismiss,
  onDone,
}: {
  meal: PlannedMeal;
  recipe: Recipe;
  onDismiss: () => void;
  onDone: (meal: PlannedMeal, recipe: Recipe, amounts: Map<string, number>, pantry: PantryData) => void;
}) {
  const me = useHouseholdSession();
  const { pantry } = useServices();
  const data = useObservable<PantryData | null>(
    useMemo(() => pantry.observe(me.householdId).pipe(retryLoading(undefined, NO_PANTRY)), [pantry, me.householdId]),
    null,
  );
  if (data === null) return null;
  return (
    <CookedSheet
      lines={Cooking.lines(recipe, data, recipeWords(), MealPlanGrocery.factor(meal, recipe))}
      markCooked
      onDismiss={onDismiss}
      onUse={(amounts) => onDone(meal, recipe, amounts, data)}
    />
  );
}

/** The week's ingredients with the lists, items and pantry it reads while open; shown once loaded. */
function WeekGroceryFor({
  days,
  recipes,
  onDismiss,
  onAdded,
}: {
  days: PlanDay[];
  recipes: Recipe[];
  onDismiss: () => void;
  onAdded: (listName: string) => void;
}) {
  const me = useHouseholdSession();
  const { grocery, pantry, recipeService, clock } = useServices();
  const today = useToday(clock);
  const snackbars = useSnackbars();
  const hid = me.householdId;
  const [chosenList, setChosenList] = useState<string | null>(null);
  const lists = useObservable<GroceryList[] | null>(
    useMemo(() => grocery.observeLists(hid).pipe(retryLoading<GroceryList[]>(undefined, [])), [grocery, hid]),
    null,
  );
  const list = lists?.find((l) => l.id === chosenList) ?? lists?.find((l) => l.isDefault) ?? lists?.[0] ?? null;
  const listId = list?.id ?? null;
  const items = useObservable<GroceryItem[] | null>(
    useMemo(
      () =>
        of(listId).pipe(
          switchMap((id) => (id === null ? of([]) : grocery.observeItems(hid, id))),
          retryLoading<GroceryItem[]>(undefined, []),
        ),
      [grocery, hid, listId],
    ),
    null,
  );
  const data = useObservable<PantryData | null>(
    useMemo(() => pantry.observe(hid).pipe(retryLoading(undefined, NO_PANTRY)), [pantry, hid]),
    null,
  );
  // Shown once loaded: a sheet that grows after it opens keeps its first resting place and hides its button.
  if (lists === null || items === null || data === null) return null;
  const sections = MealPlanGrocery.sections(MealPlanGrocery.toShop(days, recipes), data, items, recipeWords(), today);
  return (
    <WeekGrocerySheet
      lists={lists}
      listId={listId}
      sections={sections}
      products={data.products}
      onChooseList={setChosenList}
      onDismiss={onDismiss}
      onAdd={(chosen) => {
        if (!list) return;
        recipeService
          .addItems(
            hid,
            { uid: me.user.uid, name: me.displayName },
            list.id,
            chosen,
            data,
            list.name,
            'meal_plan',
            str('plan_shop_from'),
          )
          .then(
            (count) => (count > 0 ? onAdded(list.name) : onDismiss()),
            (e: unknown) => snackbars.show(str(messageId(e))),
          );
      }}
    />
  );
}
