import { useEffect, useMemo, useRef, useState, type PointerEvent, type ReactNode } from 'react';
import { catchError, firstValueFrom, of, timeout } from 'rxjs';
import { messageId } from '../../core/errors';
import { useObservable, useToday } from '../../core/hooks';
import { str } from '../../core/i18n';
import { useHouseholdSession, useServices } from '../../core/services';
import { retryLoading } from '../../domain/load';
import type { PantryData } from '../../domain/pantry/models';
import { MealWeek } from '../../domain/plan/week';
import { Cooking } from '../../domain/recipes/cooking';
import type { Recipe } from '../../domain/recipes/models';
import { Scaling } from '../../domain/recipes/parser';
import { StepTimers } from '../../domain/recipes/timers';
import { addDays } from '../../domain/time';
import { isLargeText } from '../../theme/textScale';
import { BottomSheet, Button, Icon, IconButton, Progress, RoundIconButton, WavyProgress, useSnackbars } from '../kit';
import { useFirstDay } from '../plan/components';
import { EmptyState } from '../Scaffold';
import { isTyping } from '../shortcuts';
import { IngredientChecklist, servingsLabel } from './components';
import { useCookTimers } from './cookTimers';
import { useIngredientPlaces } from './ingredientPlaces';
import { CookedSheet } from './RecipeSheets';
import { recipeWords } from './words';
import '../pantry/form.css';
import './recipes.css';

const NO_PANTRY: PantryData = { products: [], batches: [], fromCache: true };

/** Keeps the screen on while cooking (keepScreenOn in the app); iOS 16.4 and later have the Wake Lock API. */
function useScreenAwake() {
  useEffect(() => {
    let lock: WakeLockSentinel | null = null;
    let active = true;
    const request = () => {
      if (!('wakeLock' in navigator) || document.visibilityState !== 'visible') return;
      navigator.wakeLock.request('screen').then(
        (l) => {
          if (active) lock = l;
          else void l.release();
        },
        () => undefined,
      );
    };
    // The lock ends when the app goes to the background; take it again on return.
    const onVisible = () => {
      if (document.visibilityState === 'visible') request();
    };
    request();
    document.addEventListener('visibilitychange', onVisible);
    return () => {
      active = false;
      document.removeEventListener('visibilitychange', onVisible);
      void lock?.release();
    };
  }, []);
}

/** Cook mode (DESIGN 5.5, 19.12): the screen stays awake, large type, one step at a time, ingredients in a sheet. */
export function CookModeScreen({
  recipeId,
  servings,
  onBack,
}: {
  recipeId: string;
  servings: number | null;
  onBack: () => void;
}) {
  const { recipes } = useServices();
  const box = useObservable(recipes.box$, null);
  const recipe = box?.recipes.find((r) => r.id === recipeId) ?? null;
  useScreenAwake();
  return (
    <div className="sn-screen sn-screen--page sn-screen--inner-scroll" data-testid="screen_cook_mode">
      {recipe ? (
        <CookSteps recipe={recipe} servings={servings} onBack={onBack} />
      ) : (
        <>
          <header className="sn-cook__top">
            <RoundIconButton icon="round/arrow_back" label={str('back')} onClick={onBack} />
          </header>
          <div className="sn-centered">
            {box === null ? <Progress /> : <p className="t-body-large">{str('recipe_gone')}</p>}
          </div>
        </>
      )}
    </div>
  );
}

/** Highlights amounts, times and temperatures inside a step (DESIGN 20.13). */
function highlightStepText(text: string): ReactNode {
  const pattern =
    /\b\d+(?:[./]\d+)?\s*(?:cups?|tbsp|tsp|tablespoons?|teaspoons?|oz|lbs?|pounds?|g|kg|ml|l|liters?|cloves?|cans?|slices?|pinch(?:es)?|minutes?|mins?|hours?|hrs?|seconds?|secs?|°\s*[FC]|degrees?\s*[FC]?)\b/gi;
  const parts: ReactNode[] = [];
  let last = 0;
  for (const match of text.matchAll(pattern)) {
    const idx = match.index ?? 0;
    if (idx > last) parts.push(text.slice(last, idx));
    parts.push(
      <mark key={`${idx}_${match[0]}`} className="sn-cook__hl">
        {match[0]}
      </mark>,
    );
    last = idx + match[0].length;
  }
  if (last === 0) return text;
  if (last < text.length) parts.push(text.slice(last));
  return parts;
}

/**
 * Cook mode's page (DESIGN 20.13): Back, the recipe's name and the step it is on, a wavy bar, the step with its timers
 * under it, and Back, Ingredients and Next in a round toolbar at the bottom. A sideways swipe turns the page too.
 */
function CookSteps({ recipe, servings, onBack }: { recipe: Recipe; servings: number | null; onBack: () => void }) {
  const me = useHouseholdSession();
  const { pantry, pantryService, recipeService, mealPlan, mealPlanService, clock } = useServices();
  const snackbars = useSnackbars();
  const today = useToday(clock);
  const firstDay = useFirstDay();
  const hid = me.householdId;
  const actor = useMemo(() => ({ uid: me.user.uid, name: me.displayName }), [me]);
  const steps = recipe.content.steps;
  const [page, setPage] = useState(0);
  const [showIngredients, setShowIngredients] = useState(false);
  const [showCooked, setShowCooked] = useState(false);
  const [checked, setChecked] = useState<ReadonlySet<number>>(new Set());
  const {
    timers: allTimers,
    start: startCookTimer,
    toggle: toggleTimer,
    reset: resetTimer,
    snooze: snoozeTimer,
    dismiss: dismissTimer,
  } = useCookTimers();
  const timers = useMemo(() => allTimers.filter((t) => t.recipeId === recipe.id), [allTimers, recipe.id]);
  const detectedTimers = useMemo(() => steps.map((s) => StepTimers.detect(s.text)), [steps]);
  const start = useRef<{ x: number; y: number } | null>(null);
  const current = steps.length === 0 ? 0 : Math.min(page, steps.length - 1);
  const step = steps[current];
  const go = (to: number) => setPage(Math.max(0, Math.min(steps.length - 1, to)));
  // Arrow keys step through directions on a computer keyboard when no dialog/sheet is open.
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.defaultPrevented || event.metaKey || event.ctrlKey || event.altKey) return;
      if (isTyping(event.target) || document.querySelector('dialog[open], [role="menu"]')) return;
      if (event.key === 'ArrowRight' && steps.length > 0) {
        event.preventDefault();
        setPage((p) => Math.min(steps.length - 1, p + 1));
      } else if (event.key === 'ArrowLeft' && steps.length > 0) {
        event.preventDefault();
        setPage((p) => Math.max(0, p - 1));
      }
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [steps.length]);
  // A sideways swipe turns the page, like the app's pager.
  const down = (e: PointerEvent) => (start.current = { x: e.clientX, y: e.clientY });
  const up = (e: PointerEvent) => {
    const s = start.current;
    start.current = null;
    if (!s || steps.length === 0) return;
    const dx = e.clientX - s.x;
    if (Math.abs(dx) > 60 && Math.abs(dx) > Math.abs(e.clientY - s.y)) go(current + (dx < 0 ? 1 : -1));
  };
  const pantryData = useObservable<PantryData | null>(
    useMemo(
      () => (showCooked ? pantry.observe(hid).pipe(retryLoading(undefined, NO_PANTRY)) : of(null)),
      [showCooked, pantry, hid],
    ),
    null,
  );
  const canvas = useRef<HTMLDivElement>(null);
  // A timer just started can land under the fold on a small phone: the page scrolls to it.
  const shownTimers = useRef(timers.length);
  useEffect(() => {
    if (timers.length > shownTimers.current) canvas.current?.scrollTo({ top: canvas.current.scrollHeight });
    shownTimers.current = timers.length;
  }, [timers.length]);
  if (!step) {
    return (
      <>
        <header className="sn-cook__top">
          <div className="sn-cook__title-row">
            <RoundIconButton icon="round/arrow_back" label={str('back')} onClick={onBack} />
            <h1 className="t-row-title sn-cook__title">{recipe.content.title}</h1>
          </div>
        </header>
        <EmptyState icon="outlined/menu_book" message={str('cook_no_steps')} />
      </>
    );
  }
  const factor = Scaling.factor(recipe.content.servings, servings);
  const isLast = current >= steps.length - 1;
  const large = isLargeText();
  const finishCooking = (amounts: Map<string, number>, saveLeftovers: boolean, data: PantryData) => {
    void (async () => {
      try {
        const weekStart = MealWeek.start(today, firstDay);
        const plan = await firstValueFrom(
          mealPlan.observe(hid, weekStart, MealWeek.end(weekStart)).pipe(
            timeout(2_000),
            catchError(() => of(null)),
          ),
        );
        const todayMeal =
          plan?.meals.find((m) => m.date === today && m.recipeId === recipe.id && m.cookedAt === null) ?? null;
        let undo = null;
        if (todayMeal) {
          undo = await mealPlanService.cooked(hid, actor, todayMeal, recipe, amounts, data);
        } else if (amounts.size > 0) {
          const [event, removeEvent] = recipeService.cookedEvent(recipe);
          undo = await pantryService.use(hid, actor, amounts, data, [event], [removeEvent]);
        }
        setShowCooked(false);
        const leftoverName = str('leftover_name', recipe.content.title);
        if (saveLeftovers) {
          await pantryService.add(
            hid,
            actor,
            {
              name: leftoverName,
              quantity: 1,
              unit: 'pcs',
              expiryDate: addDays(today, 3),
              dateType: 'use_by',
              location: 'fridge',
              category: 'cooked',
              minQuantity: null,
              autoAddToGrocery: false,
              buyQuantity: null,
            },
            data,
          );
        }
        const message = saveLeftovers
          ? str('cook_saved_leftovers', leftoverName)
          : str('recipe_cooked_done', recipe.content.title);
        if (undo) snackbars.showUndo(message, () => void pantryService.undo(hid, actor, undo));
        else if (todayMeal || amounts.size > 0 || saveLeftovers) snackbars.show(message);
        onBack();
      } catch (e: unknown) {
        snackbars.show(str(messageId(e)));
      }
    })();
  };
  return (
    <div className="sn-cook">
      <header className="sn-cook__top">
        <div className="sn-cook__title-row">
          {/* This Back leaves cook mode; the one at the bottom turns the page (after v1, review A11Y-08). */}
          <RoundIconButton icon="round/arrow_back" label={str('back')} onClick={onBack} />
          <div className="sn-cook__title-col">
            <h1 className="t-row-title sn-cook__title">{recipe.content.title}</h1>
            {/* Said again as the page turns. */}
            <p
              className="t-row-supporting c-on-surface-variant sn-cook__progress"
              aria-live="polite"
              data-testid="cook_progress"
            >
              {str('cook_step_awake', current + 1, steps.length)}
            </p>
          </div>
        </div>
        <div aria-hidden>
          <WavyProgress
            progress={(current + 1) / steps.length}
            animate={false}
            color="var(--md-sys-color-primary)"
            trackColor="var(--md-sys-color-surface-container-highest)"
          />
        </div>
      </header>
      <div className="sn-cook__canvas" data-testid="cook_pager" ref={canvas} onPointerDown={down} onPointerUp={up}>
        <div className="sn-cook__step-body">
          {step.group && <h2 className="t-group-heading c-primary">{step.group}</h2>}
          <p className="t-step-text" data-testid="cook_step">
            {highlightStepText(step.text)}
          </p>
          {(detectedTimers[current]?.length ?? 0) > 0 && (
            <div className="sn-cook__timer-pills">
              {detectedTimers[current]!.map((t) => (
                <Button
                  key={`${t.seconds}_${t.label}`}
                  variant="tonal"
                  large
                  icon="round/timer"
                  className="t-button-medium"
                  data-testid={`cook_timer_pill_${t.seconds}`}
                  onClick={() => startCookTimer(recipe.id, recipe.content.title, current + 1, t)}
                >
                  {str('cook_timer_start', t.label)}
                </Button>
              ))}
            </div>
          )}
        </div>
        {timers.length > 0 && (
          <div className="sn-cook__active-timers" data-testid="cook_active_timers">
            {timers.map((t) => {
              const finished = t.remainingSeconds <= 0;
              const stepLabel = str('cook_timer_step_label', t.stepNumber, t.label);
              return (
                <div key={t.id} className="sn-cook__timer-card">
                  <div className="sn-cook__timer-top">
                    <div className="sn-cook__timer-info">
                      <span className="t-row-supporting">{stepLabel}</span>
                      <span
                        className="t-step-text sn-cook__timer-big"
                        role={finished ? 'alert' : undefined}
                        aria-label={finished ? str('cook_timer_done_announce', stepLabel) : undefined}
                      >
                        {finished ? str('cook_timer_done') : StepTimers.formatCountdown(t.remainingSeconds)}
                      </span>
                    </div>
                    <IconButton
                      icon="round/close"
                      label={str('cook_timer_dismiss')}
                      onClick={() => dismissTimer(t.id)}
                    />
                  </div>
                  <WavyProgress
                    progress={t.totalSeconds > 0 ? 1 - t.remainingSeconds / t.totalSeconds : 1}
                    animate={t.running && !finished}
                    label={stepLabel}
                  />
                  <div className="sn-cook__timer-actions">
                    {!finished && (
                      <Button
                        large
                        icon={t.running ? 'round/pause' : 'round/play_arrow'}
                        className="t-button-medium sn-cook__timer-pause"
                        aria-label={str(t.running ? 'cook_timer_pause' : 'cook_timer_resume')}
                        onClick={() => toggleTimer(t.id)}
                      >
                        {str(t.running ? 'cook_pause' : 'cook_resume')}
                      </Button>
                    )}
                    <Button
                      variant="text"
                      large
                      className="t-button-medium sn-cook__timer-more"
                      data-testid={`cook_timer_snooze_${t.id}`}
                      onClick={() => snoozeTimer(t.id, 60)}
                    >
                      {str('cook_timer_plus_1m')}
                    </Button>
                    <IconButton icon="round/replay" label={str('cook_timer_reset')} onClick={() => resetTimer(t.id)} />
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
      <div className="sn-cook__controls">
        <div className="sn-cook__toolbar">
          {large ? (
            <IconButton
              icon="round/arrow_back"
              label={str('recipe_step_previous_description')}
              disabled={current === 0}
              onClick={() => go(current - 1)}
            />
          ) : (
            <Button
              variant="text"
              large
              className="t-button-medium"
              disabled={current === 0}
              aria-label={str('recipe_step_previous_description')}
              onClick={() => go(current - 1)}
            >
              {str('recipe_step_previous')}
            </Button>
          )}
          <Button
            variant="tonal"
            large
            icon={large ? undefined : 'round/list'}
            className="t-button-medium"
            onClick={() => setShowIngredients(true)}
          >
            {str('recipe_ingredients')}
          </Button>
          <Button
            large
            className={`t-button-medium ${large ? 'sn-cook__next-icon' : ''}`}
            aria-label={isLast ? str('cook_done_cooked') : str('recipe_step_next')}
            data-testid={isLast ? 'cook_done' : 'cook_next'}
            onClick={() => (isLast ? setShowCooked(true) : go(current + 1))}
          >
            {large ? (
              <Icon name={isLast ? 'round/done' : 'round/arrow_forward'} />
            ) : (
              str(isLast ? 'cook_finish_short' : 'recipe_step_next')
            )}
          </Button>
        </div>
      </div>
      {showCooked && pantryData && (
        <CookedSheet
          lines={Cooking.lines(recipe, pantryData, recipeWords(), factor)}
          offerLeftovers
          onDismiss={() => setShowCooked(false)}
          onUse={(amounts, saveLeftovers) => finishCooking(amounts, saveLeftovers, pantryData)}
        />
      )}
      {showIngredients && (
        <CookIngredientsSheet
          recipe={recipe}
          servings={servings}
          checked={checked}
          onToggle={(index) => {
            const next = new Set(checked);
            if (next.has(index)) next.delete(index);
            else next.add(index);
            setChecked(next);
          }}
          onDismiss={() => setShowIngredients(false)}
        />
      )}
    </div>
  );
}

/** The ingredients for these servings, with where each one is, as on the recipe page (DESIGN 20.13). */
function CookIngredientsSheet({
  recipe,
  servings,
  checked,
  onToggle,
  onDismiss,
}: {
  recipe: Recipe;
  servings: number | null;
  checked: ReadonlySet<number>;
  onToggle: (index: number) => void;
  onDismiss: () => void;
}) {
  const where = useIngredientPlaces(recipe, servings);
  const c = recipe.content;
  const factor = Scaling.factor(c.servings, servings);
  const people = servingsLabel(servings ?? c.servings, c.servingsText);
  return (
    <BottomSheet label={str('recipe_ingredients')} onDismiss={onDismiss}>
      <div className="sn-form-sheet sn-form-sheet--look">
        <div className="sn-form-sheet__fields sn-cook__sheet">
          <div className="sn-form-sheet__title">
            <h2 className="t-sheet-title">{str('recipe_ingredients')}</h2>
            {people && <p className="t-body-medium c-on-surface-variant">{people}</p>}
          </div>
          <IngredientChecklist
            field
            lines={c.ingredients.map((i) => [i.group, Scaling.line(i.raw, factor, str('recipe_scaled_pinch'))])}
            checked={checked}
            onToggle={onToggle}
            {...where}
          />
        </div>
      </div>
    </BottomSheet>
  );
}
