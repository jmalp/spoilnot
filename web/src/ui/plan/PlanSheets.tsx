import { useId, useLayoutEffect, useRef, useState } from 'react';
import { plural, str } from '../../core/i18n';
import type { GroceryList } from '../../domain/grocery/models';
import type { Member } from '../../domain/household';
import type { Product } from '../../domain/pantry/models';
import { NameKey } from '../../domain/pantry/rules';
import {
  MEAL_SLOTS,
  MealPlanLimits,
  type MealSlot,
  type MealTemplate,
  type PlannedMeal,
} from '../../domain/plan/models';
import { MealWeek } from '../../domain/plan/week';
import type { MealGroceries } from '../../domain/plan/service';
import { RecipeBox, type RecipeFilter } from '../../domain/recipes/box';
import type { UseItUpSuggestion } from '../../domain/recipes/cooking';
import type { Recipe } from '../../domain/recipes/models';
import { Scaling } from '../../domain/recipes/parser';
import { RecipeGrocery, selectedByDefault, type GroceryCandidate } from '../../domain/recipes/service';
import { addDays, type LocalDate } from '../../domain/time';
import {
  BottomSheet,
  Button,
  ConnectedButtonGroup,
  CountStepper,
  Dialog,
  Icon,
  IconButton,
  ListGroup,
  SearchField,
  SpoilNotChoiceChip,
  SpoilNotFilterChip,
  TextField,
} from '../kit';
import { FormSheetColumn } from '../pantry/ItemForm';
import { CandidateRow, ListChips, RenameDialog, SelectAllRow } from '../recipes/RecipeSheets';
import { dayTitle, shortDate, shortDay, slotLabel } from './components';
import type { AddMealDraft, MealDraft } from './planDrafts';
import './plan.css';

/** Most recipes the picker lists at once; searching narrows it. */
const PICKER_LIMIT = 60;

/** "Who's cooking?": any number of members; the chips carry names, so the choice never depends on color. */
function CookPicker({
  members,
  myUid,
  cooks,
  onChange,
}: {
  members: Member[];
  myUid: string;
  cooks: string[];
  onChange: (cooks: string[]) => void;
}) {
  const labelId = useId();
  return (
    <div className="sn-field-group">
      <p className="sn-control-label t-button-medium" id={labelId}>
        {str('plan_whos_cooking')}
      </p>
      <div className="sn-chip-flow" role="group" aria-labelledby={labelId}>
        {members.map((m) => {
          const selected = cooks.includes(m.uid);
          return (
            <SpoilNotChoiceChip
              key={m.uid}
              label={m.uid === myUid ? str('plan_you') : m.displayName}
              selected={selected}
              data-testid={`plan_cook_${m.uid}`}
              onClick={() => onChange(selected ? cooks.filter((c) => c !== m.uid) : [...cooks, m.uid])}
            />
          );
        })}
      </div>
    </div>
  );
}

/** A week's days as chips in one row that scrolls to the chosen one; "Fri 30" is read as the whole date. */
function DayChips({ days, day, onPick }: { days: LocalDate[]; day: LocalDate; onPick: (day: LocalDate) => void }) {
  const row = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const node = row.current;
    const chosen = node?.querySelector<HTMLElement>('[aria-pressed="true"]');
    if (node && chosen) node.scrollLeft = chosen.offsetLeft - node.offsetLeft;
    // Only as the sheet opens: a tapped chip is already in view.
  }, []);
  return (
    <div className="sn-plan-day-chips" role="group" aria-label={str('plan_move_day')} ref={row}>
      {days.map((d) => (
        <SpoilNotChoiceChip
          key={d}
          label={shortDay(d)}
          aria-label={dayTitle(d)}
          selected={d === day}
          data-testid={`plan_add_day_${d}`}
          onClick={() => onPick(d)}
        />
      ))}
    </div>
  );
}

/**
 * Adding to a slot (DESIGN 5.9, 19.11, 20.11): the day and meal, who cooks, then something else typed in ("Leftovers") and added with its +, or
 * a saved recipe (searchable) added with a tap. Recipes that use food expiring soon come first, under Use it up; the
 * recipes are rows of a group on the field color. The slot, cooks and typed meal are the screen's [draft], kept
 * through a reload (after v1, REL-09).
 */
export function AddMealSheet({
  draft,
  days,
  onDraft,
  recipes,
  useItUp,
  members,
  myUid,
  onAddRecipe,
  onAddOther,
  onDismiss,
}: {
  draft: AddMealDraft;
  /** The draft's week, to pick another day from. */
  days: LocalDate[];
  onDraft: (change: Partial<AddMealDraft>) => void;
  recipes: Recipe[];
  useItUp: UseItUpSuggestion[];
  members: Member[];
  myUid: string;
  onAddRecipe: (recipe: Recipe, cooks: string[]) => void;
  onAddOther: (title: string, cooks: string[]) => void;
  onDismiss: () => void;
}) {
  const { date, slot, cooks, other } = draft;
  const setCooks = (picked: string[]) => onDraft({ cooks: picked });
  const setOther = (text: string) => onDraft({ other: text });
  const [search, setSearch] = useState('');
  const [filter, setFilter] = useState<RecipeFilter>({ kind: 'all' });
  const key = NameKey.of(search);
  const tags = RecipeBox.tags(recipes);
  const shown = RecipeBox.list(recipes, { search, filter, sort: 'aToZ' });
  const sameFilter = (a: RecipeFilter, b: RecipeFilter) =>
    a.kind === b.kind && (a.kind !== 'tag' || (b.kind === 'tag' && a.tag === b.tag));
  const title = str('plan_add_title', slotLabel(slot), dayTitle(date));
  const addOther = () => {
    if (other.trim() !== '') onAddOther(other, cooks);
  };
  return (
    <BottomSheet label={title} onDismiss={onDismiss} testId="sheet_add_meal">
      <div className="sn-form-sheet sn-form-sheet--look">
        <div className="sn-form-sheet__fields sn-plan-sheet">
          <h2 className="t-sheet-title">{title}</h2>
          {/* The day and the meal it opened on can still be changed (DESIGN 20.11). */}
          <DayChips days={days} day={date} onPick={(d) => onDraft({ date: d })} />
          <ConnectedButtonGroup
            label={str('plan_move_slot')}
            options={MEAL_SLOTS}
            selected={slot}
            optionLabel={slotLabel}
            optionKey={(s) => s}
            optionTestId={(s) => `plan_add_slot_${s}`}
            onPick={(s) => onDraft({ slot: s })}
          />
          <CookPicker members={members} myUid={myUid} cooks={cooks} onChange={setCooks} />
          {/* Something else, with its own + at the end of the field (DESIGN 19.10). */}
          <TextField
            label={str('plan_something_else')}
            placeholder={str('plan_something_else_hint')}
            value={other}
            onValueChange={(v) => setOther(v.slice(0, MealPlanLimits.TITLE))}
            autoCapitalize="sentences"
            enterKeyHint="done"
            data-testid="plan_other_field"
            onKeyDown={(e) => {
              if (e.key === 'Enter') addOther();
            }}
            trailing={
              <button
                type="button"
                className="sn-pill-add m3-state"
                aria-label={str('plan_add')}
                title={str('plan_add')}
                disabled={other.trim() === ''}
                data-testid="plan_add_other"
                onClick={addOther}
              >
                <Icon name="round/add" />
              </button>
            }
          />
          {useItUp.length > 0 && key === '' && filter.kind === 'all' && (
            <div className="sn-plan-sheet__group">
              <h3 className="t-group-heading c-primary sn-plan-sheet__heading">{str('plan_use_it_up')}</h3>
              <ListGroup data-testid="plan_use_it_up">
                {useItUp.map(({ recipe, uses }) => (
                  <button
                    key={recipe.id}
                    type="button"
                    className="sn-segment sn-plan-pick sn-plan-pick--two m3-state"
                    aria-description={str('plan_add')}
                    onClick={() => onAddRecipe(recipe, cooks)}
                  >
                    <span className="sn-plan-pick__text">
                      <span className="t-row-title sn-plan-pick__title">{recipe.content.title}</span>
                      <span className="t-row-supporting c-on-surface-variant">
                        {str('home_use_it_up_uses', uses.map((u) => u.product.name).join(', '))}
                      </span>
                    </span>
                    <Icon name="round/add" />
                  </button>
                ))}
              </ListGroup>
            </div>
          )}
          <div className="sn-plan-sheet__recipes">
            <SearchField
              value={search}
              onValueChange={setSearch}
              placeholder={str('plan_search_recipes')}
              clearLabel={str('action_clear_search')}
              testId="plan_recipe_search"
            />
            {recipes.length > 0 && (
              <div className="sn-chip-flow" data-testid="plan_recipe_filters">
                <SpoilNotFilterChip
                  label={str('recipe_filter_favorites')}
                  selected={filter.kind === 'favorites'}
                  data-testid="plan_filter_favorites"
                  onClick={() => setFilter(filter.kind === 'favorites' ? { kind: 'all' } : { kind: 'favorites' })}
                />
                {tags.slice(0, 8).map((tag) => {
                  const chip: RecipeFilter = { kind: 'tag', tag };
                  const active = sameFilter(filter, chip);
                  return (
                    <SpoilNotFilterChip
                      key={tag}
                      label={tag}
                      selected={active}
                      onClick={() => setFilter(active ? { kind: 'all' } : chip)}
                    />
                  );
                })}
              </div>
            )}
            {recipes.length === 0 ? (
              <p className="t-body-medium c-on-surface-variant">{str('web_plan_no_recipes')}</p>
            ) : shown.length === 0 ? (
              <p className="t-body-medium c-on-surface-variant">{str('plan_no_matches')}</p>
            ) : (
              <ListGroup>
                {shown.slice(0, PICKER_LIMIT).map((recipe) => (
                  <button
                    key={recipe.id}
                    type="button"
                    className="sn-segment sn-plan-pick m3-state"
                    aria-description={str('plan_add')}
                    data-testid={`plan_pick_${recipe.id}`}
                    onClick={() => onAddRecipe(recipe, cooks)}
                  >
                    <span className="sn-plan-pick__text">
                      <span className="t-row-title sn-plan-pick__title">{recipe.content.title}</span>
                    </span>
                    <Icon name="round/add" />
                  </button>
                ))}
              </ListGroup>
            )}
          </div>
        </div>
      </div>
    </BottomSheet>
  );
}

/**
 * A planned meal (DESIGN 5.9, 19.11): servings as a stepper, who cooks and a note, then Save; Cooked, Move, its recipe
 * as tonal buttons, and removing it (with Undo).
 */
export function MealSheet({
  meal,
  draft,
  onDraft,
  members,
  myUid,
  recipeExists,
  recipeServings,
  weekDays,
  onSave,
  onCook,
  onNotCooked,
  onMove,
  onOpenRecipe,
  onRemove,
  onDismiss,
}: {
  meal: PlannedMeal;
  /** Servings, cooks and note as changed so far, kept through a reload (after v1, REL-09). */
  draft: MealDraft;
  onDraft: (change: Partial<MealDraft>) => void;
  members: Member[];
  myUid: string;
  recipeExists: boolean;
  /** The planned recipe's own servings, so the stepper can reach them (after v1, LOGIC-13). */
  recipeServings: number | null;
  weekDays: LocalDate[];
  onSave: (servings: number | null, cooks: string[], note: string | null) => void;
  onCook: () => void;
  onNotCooked: () => void;
  onMove: (date: LocalDate, slot: MealSlot) => void;
  onOpenRecipe: () => void;
  onRemove: () => void;
  onDismiss: () => void;
}) {
  const { servings, cooks, note } = draft;
  const setServings = (count: number | null) => onDraft({ servings: count });
  const maxServings = Scaling.maxServings(recipeServings, meal.servings);
  const setCooks = (picked: string[]) => onDraft({ cooks: picked });
  const setNote = (text: string) => onDraft({ note: text });
  const [moving, setMoving] = useState(false);
  const cookedBy =
    meal.cookedBy === null
      ? null
      : meal.cookedBy === myUid
        ? str('plan_you')
        : (members.find((m) => m.uid === meal.cookedBy)?.displayName ?? null);
  return (
    <>
      <BottomSheet label={meal.title} onDismiss={onDismiss} testId="sheet_meal">
        <div className="sn-form-sheet sn-form-sheet--look">
          <div className="sn-form-sheet__fields sn-plan-sheet">
            <div className="sn-plan-sheet__title">
              <h2 className="t-sheet-title">{meal.title}</h2>
              <p className="t-body-medium c-on-surface-variant">
                {str('plan_add_title', slotLabel(meal.slot), dayTitle(meal.date))}
              </p>
            </div>
            <div className="sn-stepper-field">
              <p className="sn-stepper-field__label t-button-medium">{str('plan_servings_label')}</p>
              {/* A stepper (DESIGN 19.9): − below the least servings leaves them unset. */}
              <CountStepper
                value={servings === null ? str('plan_servings_unset') : String(servings)}
                minusLabel={str('plan_fewer')}
                plusLabel={str('plan_more')}
                onMinus={() =>
                  setServings(servings === null || servings <= MealPlanLimits.MIN_SERVINGS ? null : servings - 1)
                }
                onPlus={() => setServings(Math.min(maxServings, (servings ?? 0) + 1))}
                minusDisabled={servings === null}
                plusDisabled={(servings ?? 0) >= maxServings}
                valueTestId="plan_servings"
              />
            </div>
            <CookPicker members={members} myUid={myUid} cooks={cooks} onChange={setCooks} />
            <TextField
              label={str('plan_note')}
              value={note}
              onValueChange={(v) => setNote(v.slice(0, MealPlanLimits.NOTE))}
              autoCapitalize="sentences"
              enterKeyHint="done"
            />
            <div className="sn-plan-sheet__actions">
              {meal.cookedAt !== null && (
                <div className="sn-cooked-row">
                  <span className="c-primary">
                    <Icon name="round/check_circle" size={20} />
                  </span>
                  <span className="t-row-title">{cookedBy ? str('plan_cooked_by', cookedBy) : str('plan_cooked')}</span>
                  <Button
                    variant="text"
                    large
                    className="t-button-medium"
                    data-testid="plan_not_cooked"
                    onClick={onNotCooked}
                  >
                    {str('plan_not_cooked')}
                  </Button>
                </div>
              )}
              {/* Side by side; under each other from 1.5x text (plan.css). */}
              <div className="sn-plan-sheet__tonal">
                {meal.cookedAt === null && (
                  <Button
                    variant="tonal"
                    large
                    className="t-button-medium"
                    data-testid="plan_cook_meal"
                    onClick={onCook}
                  >
                    {str('plan_cooked')}
                  </Button>
                )}
                <Button
                  variant="tonal"
                  large
                  className="t-button-medium"
                  data-testid="plan_move_meal"
                  onClick={() => setMoving(true)}
                >
                  {str('plan_move')}
                </Button>
                {recipeExists && (
                  <Button
                    variant="tonal"
                    large
                    className="t-button-medium"
                    data-testid="plan_open_recipe"
                    onClick={onOpenRecipe}
                  >
                    {str('plan_recipe')}
                  </Button>
                )}
              </div>
              <Button primary data-testid="plan_save_meal" onClick={() => onSave(servings, cooks, note)}>
                {str('plan_save')}
              </Button>
              <Button
                variant="text"
                full
                large
                danger
                className="t-button-medium"
                data-testid="plan_remove_meal"
                onClick={onRemove}
              >
                {str('plan_remove')}
              </Button>
            </div>
          </div>
        </div>
      </BottomSheet>
      {moving && (
        <MoveDialog
          meal={meal}
          days={weekDays}
          onMove={(date, slot) => {
            setMoving(false);
            onMove(date, slot);
          }}
          onDismiss={() => setMoving(false)}
        />
      )}
    </>
  );
}

/**
 * Move a meal to another day (including previous or next weeks) or another slot (DESIGN 5.9, 19.11): the title in
 * the dialog title style, and the choices as chips with a check on the dialog's row color.
 */
function MoveDialog({
  meal,
  days,
  onMove,
  onDismiss,
}: {
  meal: PlannedMeal;
  days: LocalDate[];
  onMove: (date: LocalDate, slot: MealSlot) => void;
  onDismiss: () => void;
}) {
  const [weekShift, setWeekShift] = useState(0);
  const [day, setDay] = useState(meal.date);
  const [slot, setSlot] = useState(meal.slot);
  const shownDays = weekShift === 0 ? days : MealWeek.days(addDays(days[0]!, weekShift * 7));
  const dayId = useId();
  const slotId = useId();
  return (
    <Dialog
      title={str('plan_move_title', meal.title)}
      onDismiss={onDismiss}
      actions={
        <>
          <Button variant="text" className="t-button-medium" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button
            variant="text"
            className="t-button-medium"
            disabled={day === meal.date && slot === meal.slot}
            data-testid="plan_move_confirm"
            onClick={() => onMove(day, slot)}
          >
            {str('plan_move')}
          </Button>
        </>
      }
    >
      <div className="sn-plan-move">
        <div className="sn-field-group">
          <div className="sn-plan-move__week-row">
            <p className="sn-control-label t-button-medium" id={dayId}>
              {str('plan_move_day')}
            </p>
            <span className="sn-plan-move__week-arrows">
              <IconButton
                icon="round/chevron_left"
                label={str('plan_move_prev_week')}
                data-testid="plan_move_prev_week"
                onClick={() => setWeekShift((w) => w - 1)}
              />
              <IconButton
                icon="round/chevron_right"
                label={str('plan_move_next_week')}
                data-testid="plan_move_next_week"
                onClick={() => setWeekShift((w) => w + 1)}
              />
            </span>
          </div>
          <div className="sn-chip-flow" role="group" aria-labelledby={dayId}>
            {/* "Fri 30" keeps the week to two rows; VoiceOver reads the whole date. */}
            {shownDays.map((date) => (
              <SpoilNotChoiceChip
                key={date}
                label={shortDay(date)}
                aria-label={dayTitle(date)}
                selected={date === day}
                data-testid={`plan_move_day_${date}`}
                onClick={() => setDay(date)}
              />
            ))}
          </div>
        </div>
        <div className="sn-field-group">
          <p className="sn-control-label t-button-medium" id={slotId}>
            {str('plan_move_slot')}
          </p>
          <div className="sn-chip-flow" role="group" aria-labelledby={slotId}>
            {MEAL_SLOTS.map((s) => (
              <SpoilNotChoiceChip
                key={s}
                label={slotLabel(s)}
                selected={s === slot}
                data-testid={`plan_move_slot_${s}`}
                onClick={() => setSlot(s)}
              />
            ))}
          </div>
        </div>
      </div>
    </Dialog>
  );
}

/** Pick a day (across weeks) and meal slot to schedule [title] on the meal plan. */
export function PlanRecipeDialog({
  title,
  weekStart,
  today,
  onPlan,
  onDismiss,
}: {
  title: string;
  weekStart: LocalDate;
  today: LocalDate;
  onPlan: (date: LocalDate, slot: MealSlot) => void;
  onDismiss: () => void;
}) {
  const [weekShift, setWeekShift] = useState(0);
  const [day, setDay] = useState<LocalDate>(today);
  const [slot, setSlot] = useState<MealSlot>('dinner');
  const shownDays = MealWeek.days(addDays(weekStart, weekShift * 7));
  const dayId = useId();
  const slotId = useId();
  return (
    <Dialog
      title={str('action_plan_recipe')}
      onDismiss={onDismiss}
      actions={
        <>
          <Button variant="text" className="t-button-medium" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button
            variant="text"
            className="t-button-medium"
            data-testid="plan_recipe_confirm"
            onClick={() => onPlan(day, slot)}
          >
            {str('plan_add')}
          </Button>
        </>
      }
    >
      <div className="sn-plan-move">
        <p className="t-body-medium c-on-surface-variant">{title}</p>
        <div className="sn-field-group">
          <div className="sn-plan-move__week-row">
            <p className="sn-control-label t-button-medium" id={dayId}>
              {str('plan_move_day')}
            </p>
            <span className="sn-plan-move__week-arrows">
              <IconButton
                icon="round/chevron_left"
                label={str('plan_move_prev_week')}
                onClick={() => setWeekShift((w) => w - 1)}
              />
              <IconButton
                icon="round/chevron_right"
                label={str('plan_move_next_week')}
                onClick={() => setWeekShift((w) => w + 1)}
              />
            </span>
          </div>
          <div className="sn-chip-flow" role="group" aria-labelledby={dayId}>
            {shownDays.map((date) => (
              <SpoilNotChoiceChip
                key={date}
                label={shortDay(date)}
                aria-label={dayTitle(date)}
                selected={date === day}
                data-testid={`plan_recipe_day_${date}`}
                onClick={() => setDay(date)}
              />
            ))}
          </div>
        </div>
        <div className="sn-field-group">
          <p className="sn-control-label t-button-medium" id={slotId}>
            {str('plan_move_slot')}
          </p>
          <div className="sn-chip-flow" role="group" aria-labelledby={slotId}>
            {MEAL_SLOTS.map((s) => (
              <SpoilNotChoiceChip
                key={s}
                label={slotLabel(s)}
                selected={s === slot}
                data-testid={`plan_recipe_slot_${s}`}
                onClick={() => setSlot(s)}
              />
            ))}
          </div>
        </div>
      </div>
    </Dialog>
  );
}

/** "Dinner · Thursday, Oct 29 · 4 servings". */
const mealWhen = (meal: PlannedMeal) =>
  [
    str('plan_add_title', slotLabel(meal.slot), dayTitle(meal.date)),
    meal.servings !== null ? plural('plan_servings', meal.servings, meal.servings) : null,
  ]
    .filter((p): p is string => p !== null)
    .join(' · ');

/**
 * "Add to grocery list" for the week: the ingredients of each recipe still to cook, under the meal they are for,
 * chosen the same way as from one recipe, each meal's a group of rows (DESIGN 19.5). Items land with the badge Meal
 * plan.
 */
export function WeekGrocerySheet({
  lists,
  listId,
  sections,
  products,
  onChooseList,
  onAdd,
  onDismiss,
}: {
  lists: GroceryList[];
  listId: string | null;
  sections: MealGroceries[];
  products: Product[];
  onChooseList: (id: string) => void;
  onAdd: (chosen: GroceryCandidate[]) => void;
  onDismiss: () => void;
}) {
  // Choices and renames by "mealId/line"; lines not touched follow their default.
  const [choices, setChoices] = useState<Record<string, boolean>>({});
  const [renames, setRenames] = useState<Record<string, string>>({});
  const [excludedDays, setExcludedDays] = useState<ReadonlySet<LocalDate>>(new Set());
  const [editing, setEditing] = useState<string | null>(null);
  const availableDays = [...new Set(sections.map((s) => s.meal.date))].sort();
  const filteredSections = sections.filter((s) => !excludedDays.has(s.meal.date));
  const shown = filteredSections.map((section) => ({
    section,
    lines: section.candidates.map((c, i): [string, GroceryCandidate] => {
      const k = `${section.meal.id}/${i}`;
      return [k, renames[k] !== undefined ? RecipeGrocery.rename(c, renames[k], products) : c];
    }),
  }));
  const all = shown.flatMap((s) => s.lines);
  const selected = (k: string, c: GroceryCandidate) => choices[k] ?? selectedByDefault(c);
  const chosen = all.filter(([k, c]) => selected(k, c)).map(([, c]) => c);
  const count = RecipeGrocery.merge(chosen).length;
  const allChosen = all.length > 0 && all.every(([k, c]) => selected(k, c));
  const editingCandidate = editing === null ? null : (all.find(([k]) => k === editing)?.[1] ?? null);
  return (
    <>
      <BottomSheet label={str('plan_shop_title')} onDismiss={onDismiss} testId="sheet_week_grocery">
        <FormSheetColumn
          look
          title={str('plan_shop_title')}
          button={
            <Button
              primary
              data-testid="plan_add_items"
              // A button for nothing says what to do instead (after v1, UX-18: it read "Add 0 items").
              disabled={count === 0}
              onClick={() => count > 0 && onAdd(chosen)}
            >
              {count > 0 ? plural('recipe_add_items', count, count) : str('recipe_add_none')}
            </Button>
          }
        >
          <ListChips lists={lists} listId={listId} onChoose={onChooseList} />
          {availableDays.length > 1 && (
            <div className="sn-field-group">
              <p className="t-row-supporting c-on-surface-variant">{str('plan_shop_days_label')}</p>
              <div className="sn-list-chips">
                {availableDays.map((day) => {
                  const included = !excludedDays.has(day);
                  return (
                    <SpoilNotChoiceChip
                      key={day}
                      label={shortDay(day)}
                      aria-label={dayTitle(day)}
                      selected={included}
                      data-testid={`plan_shop_day_${day}`}
                      onClick={() =>
                        setExcludedDays((prev) => {
                          const next = new Set(prev);
                          if (included) next.add(day);
                          else next.delete(day);
                          return next;
                        })
                      }
                    />
                  );
                })}
              </div>
            </div>
          )}
          {sections.length === 0 ? (
            <p className="t-body-large">{str('plan_shop_none')}</p>
          ) : shown.length === 0 ? (
            <p className="t-body-large">{str('plan_shop_no_days')}</p>
          ) : (
            <>
              <SelectAllRow
                all={allChosen}
                onAll={(chosenAll) => setChoices(Object.fromEntries(all.map(([k]) => [k, chosenAll])))}
              />
              {shown.map(({ section, lines }) => (
                <div key={section.meal.id} className="sn-week-section">
                  <div className="sn-week-section__head">
                    <h3 className="t-group-heading c-primary">{section.recipe.content.title}</h3>
                    <span className="t-row-supporting c-on-surface-variant">{mealWhen(section.meal)}</span>
                  </div>
                  <ListGroup className="sn-group--field">
                    {lines.map(([k, candidate]) => (
                      <CandidateRow
                        key={k}
                        candidate={candidate}
                        selected={selected(k, candidate)}
                        onChange={(v) => setChoices({ ...choices, [k]: v })}
                        onEdit={() => setEditing(k)}
                      />
                    ))}
                  </ListGroup>
                </div>
              ))}
            </>
          )}
        </FormSheetColumn>
      </BottomSheet>
      {editing !== null && editingCandidate && (
        <RenameDialog
          candidate={editingCandidate}
          products={products}
          onSave={(name) => {
            setRenames({ ...renames, [editing]: name });
            setChoices({ ...choices, [editing]: true });
            setEditing(null);
          }}
          onDismiss={() => setEditing(null)}
        />
      )}
    </>
  );
}

/** Picks any previous week (1–4 weeks back) to copy into the current week. */
export function CopyPreviousWeekSheet({
  weekStart,
  onChoose,
  onDismiss,
}: {
  weekStart: LocalDate;
  onChoose: (weeksAgo: number) => void;
  onDismiss: () => void;
}) {
  const options = [1, 2, 3, 4];
  return (
    <BottomSheet label={str('plan_copy_other_title')} onDismiss={onDismiss} testId="sheet_copy_previous_week">
      <div className="sn-form-sheet sn-form-sheet--look">
        <div className="sn-form-sheet__fields sn-plan-sheet">
          <h2 className="t-sheet-title">{str('plan_copy_other_title')}</h2>
          <ListGroup className="sn-group--field">
            {options.map((weeksAgo) => {
              const from = addDays(weekStart, -7 * weeksAgo);
              const to = MealWeek.end(from);
              const subtitle =
                weeksAgo === 1 ? str('plan_copy_week_ago_1') : plural('plan_copy_weeks_ago', weeksAgo, weeksAgo);
              return (
                <button
                  key={weeksAgo}
                  type="button"
                  className="sn-segment sn-plan-template-row m3-state"
                  data-testid={`plan_copy_week_${weeksAgo}`}
                  onClick={() => onChoose(weeksAgo)}
                >
                  <span className="sn-plan-template-row__text">
                    <span className="t-row-title">{str('plan_week_range', shortDate(from), shortDate(to))}</span>
                    <span className="t-row-supporting c-on-surface-variant">{subtitle}</span>
                  </span>
                </button>
              );
            })}
          </ListGroup>
        </div>
      </div>
    </BottomSheet>
  );
}

/** Prompts for a name to save the displayed week as a reusable household template. */
export function SaveTemplateDialog({ onSave, onDismiss }: { onSave: (name: string) => void; onDismiss: () => void }) {
  const [name, setName] = useState('');
  const trimmed = name.trim();
  return (
    <Dialog
      title={str('plan_save_template')}
      onDismiss={onDismiss}
      actions={
        <>
          <Button variant="text" className="t-button-medium" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button
            variant="text"
            className="t-button-medium"
            disabled={!trimmed}
            data-testid="plan_template_save_confirm"
            onClick={() => trimmed && onSave(trimmed)}
          >
            {str('plan_save')}
          </Button>
        </>
      }
    >
      <TextField
        label={str('plan_template_name_label')}
        placeholder={str('plan_template_name_hint')}
        value={name}
        onValueChange={(v) => setName(v.slice(0, MealPlanLimits.TEMPLATE_NAME))}
        autoFocus
        data-testid="plan_template_name_field"
      />
    </Dialog>
  );
}

/** Lists saved household week templates to apply to the current week or delete. */
export function WeekTemplatesSheet({
  templates,
  onApply,
  onDelete,
  onDismiss,
}: {
  templates: MealTemplate[];
  onApply: (template: MealTemplate) => void;
  onDelete: (template: MealTemplate) => void;
  onDismiss: () => void;
}) {
  return (
    <BottomSheet label={str('plan_templates')} onDismiss={onDismiss} testId="sheet_week_templates">
      <div className="sn-form-sheet sn-form-sheet--look">
        <div className="sn-form-sheet__fields sn-plan-sheet">
          <h2 className="t-sheet-title">{str('plan_templates')}</h2>
          {templates.length === 0 ? (
            <p className="t-body-large c-on-surface-variant">{str('plan_template_empty')}</p>
          ) : (
            <ListGroup className="sn-group--field">
              {templates.map((tpl) => (
                <div key={tpl.id} className="sn-segment sn-plan-template-row" data-testid={`plan_template_${tpl.id}`}>
                  <div className="sn-plan-template-row__text">
                    <span className="t-row-title">{tpl.name}</span>
                    <span className="t-row-supporting c-on-surface-variant">
                      {plural('plan_template_meal_count', tpl.meals.length, tpl.meals.length)}
                    </span>
                  </div>
                  <Button variant="tonal" className="t-button-medium" onClick={() => onApply(tpl)}>
                    {str('plan_template_apply')}
                  </Button>
                  <IconButton
                    icon="round/delete_outline"
                    label={str('plan_template_delete', tpl.name)}
                    onClick={() => onDelete(tpl)}
                  />
                </div>
              ))}
            </ListGroup>
          )}
        </div>
      </div>
    </BottomSheet>
  );
}
