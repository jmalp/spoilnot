import { useEffect, useMemo, useRef, useState, type PointerEvent } from 'react';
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
import { StepTimers, type DetectedTimer } from '../../domain/recipes/timers';
import { addDays } from '../../domain/time';
import { BottomSheet, Icon, IconButton, Progress, RoundIconButton, useSnackbars } from '../kit';
import { AddItemSheet, type InitialItem } from '../pantry/ItemForm';
import { useFirstDay } from '../plan/components';
import { EmptyState } from '../Scaffold';
import { isTyping } from '../shortcuts';
import { IngredientChecklist, StepLeaf } from './components';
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

/** A running, paused or finished timer started from a recipe step in Cook Mode. */
type ActiveCookTimer = {
  id: string;
  stepNumber: number;
  label: string;
  totalSeconds: number;
  remainingSeconds: number;
  running: boolean;
  endAt: number;
  chimed: boolean;
};

/** Gentle 3-note chime via Web Audio API (CSP-safe, no external audio asset). */
function playWebChime() {
  try {
    const AudioCtx =
      window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const notes = [587.33, 739.99, 880]; // D5, F#5, A5
    notes.forEach((freq, idx) => {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      osc.frequency.value = freq;
      const start = ctx.currentTime + idx * 0.14;
      gain.gain.setValueAtTime(0.001, start);
      gain.gain.exponentialRampToValueAtTime(0.18, start + 0.02);
      gain.gain.exponentialRampToValueAtTime(0.001, start + 0.35);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(start);
      osc.stop(start + 0.36);
    });
    window.setTimeout(() => void ctx.close().catch(() => undefined), 1000);
  } catch {
    // Ignore audio context errors in restricted environments.
  }
}

/** More steps than this draw their bars closer together. */
const MANY_STEPS = 12;

/**
 * Cook mode's page (DESIGN 19.12): Back and the recipe's name with "Step 1 of 2" as a chip, a bar per step, the step
 * on a card with its number in a leaf, and Back, Ingredients and Next joined at the bottom. A sideways swipe turns the
 * page too.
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
  const [leftover, setLeftover] = useState<{ initial: InitialItem; pantry: PantryData } | null>(null);
  const [checked, setChecked] = useState<ReadonlySet<number>>(new Set());
  const [timers, setTimers] = useState<ActiveCookTimer[]>([]);
  const detectedTimers = useMemo(() => steps.map((s) => StepTimers.detect(s.text)), [steps]);
  const anyRunning = timers.some((t) => t.running);

  useEffect(() => {
    if (!anyRunning) return;
    const interval = window.setInterval(() => {
      const now = clock.now();
      let shouldChime = false;
      setTimers((prev) =>
        prev.map((t) => {
          if (!t.running) return t;
          const rem = Math.max(0, Math.ceil((t.endAt - now) / 1000));
          if (rem <= 0) {
            if (!t.chimed) shouldChime = true;
            return { ...t, remainingSeconds: 0, running: false, chimed: true };
          }
          return rem !== t.remainingSeconds ? { ...t, remainingSeconds: rem } : t;
        }),
      );
      if (shouldChime) playWebChime();
    }, 500);
    return () => window.clearInterval(interval);
  }, [anyRunning, clock]);

  const startTimer = (stepNumber: number, detected: DetectedTimer) => {
    const id = `${stepNumber}_${detected.seconds}_${detected.label}`;
    const now = clock.now();
    setTimers((prev) => {
      const idx = prev.findIndex((t) => t.id === id);
      if (idx >= 0) {
        return prev.map((t, i) => {
          if (i !== idx) return t;
          if (t.remainingSeconds <= 0) {
            return {
              ...t,
              remainingSeconds: detected.seconds,
              running: true,
              endAt: now + detected.seconds * 1000,
              chimed: false,
            };
          }
          if (!t.running) {
            return { ...t, running: true, endAt: now + t.remainingSeconds * 1000 };
          }
          return t;
        });
      }
      return [
        ...prev,
        {
          id,
          stepNumber,
          label: detected.label,
          totalSeconds: detected.seconds,
          remainingSeconds: detected.seconds,
          running: true,
          endAt: now + detected.seconds * 1000,
          chimed: false,
        },
      ];
    });
  };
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
  const progress = str('recipe_step_of', current + 1, steps.length);
  const isLast = current >= steps.length - 1;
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
        const message = str('recipe_cooked_done', recipe.content.title);
        if (undo) snackbars.showUndo(message, () => void pantryService.undo(hid, actor, undo));
        else if (todayMeal || amounts.size > 0) snackbars.show(message);
        if (saveLeftovers) {
          setLeftover({
            initial: {
              name: str('leftover_name', recipe.content.title),
              category: 'cooked',
              location: 'fridge',
              expiry: addDays(today, 3),
            },
            pantry: data,
          });
        } else {
          onBack();
        }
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
          <h1 className="t-row-title sn-cook__title">{recipe.content.title}</h1>
          {/* Said again as the page turns (it was a line above the step). */}
          <span className="sn-cook__chip t-button-medium" aria-live="polite">
            {progress}
          </span>
        </div>
        {/* A bar per step, named so VoiceOver says "Step 1 of 3" rather than a bare percentage (after v1, A11Y-12). */}
        <div
          className={`sn-cook__bars ${steps.length > MANY_STEPS ? 'sn-cook__bars--many' : ''}`}
          role="progressbar"
          aria-label={progress}
          aria-valuetext={progress}
          aria-valuemin={1}
          aria-valuemax={steps.length}
          aria-valuenow={current + 1}
        >
          {steps.map((_, index) => (
            <span key={index} className={index <= current ? 'sn-cook__bar--done' : undefined} />
          ))}
        </div>
      </header>
      <div className="sn-cook__step" data-testid="cook_pager" onPointerDown={down} onPointerUp={up}>
        {/* The chip says the step; the leaf is a picture of it. */}
        <span aria-hidden>
          <StepLeaf number={current + 1} large />
        </span>
        {step.group && <h2 className="t-group-heading c-primary">{step.group}</h2>}
        <p className="sn-cook__text" data-testid="cook_step">
          {step.text}
        </p>
        {(detectedTimers[current]?.length ?? 0) > 0 && (
          <div className="sn-cook__timer-pills">
            {detectedTimers[current]!.map((t) => (
              <button
                key={`${t.seconds}_${t.label}`}
                type="button"
                className="sn-cook__timer-pill m3-state t-button-medium"
                aria-label={str('cook_timer_start', t.label)}
                data-testid={`cook_timer_pill_${t.seconds}`}
                onClick={() => startTimer(current + 1, t)}
              >
                <Icon name="round/timer" size={18} />
                {t.label}
              </button>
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
              <div
                key={t.id}
                className={`sn-cook__timer-bar ${finished ? 'sn-cook__timer-bar--done' : ''}`}
                role={finished ? 'alert' : undefined}
                aria-live={finished ? 'assertive' : undefined}
              >
                <Icon name={finished ? 'round/notifications_active' : 'round/timer'} size={20} />
                <div className="sn-cook__timer-info">
                  <span className="t-row-supporting">{stepLabel}</span>
                  <span className="t-section-title sn-cook__timer-time">
                    {finished ? str('cook_timer_done') : StepTimers.formatCountdown(t.remainingSeconds)}
                  </span>
                </div>
                {!finished && (
                  <IconButton
                    icon={t.running ? 'round/pause' : 'round/play_arrow'}
                    label={str(t.running ? 'cook_timer_pause' : 'cook_timer_resume')}
                    onClick={() =>
                      setTimers((prev) =>
                        prev.map((item) =>
                          item.id !== t.id
                            ? item
                            : item.running
                              ? { ...item, running: false }
                              : { ...item, running: true, endAt: clock.now() + item.remainingSeconds * 1000 },
                        ),
                      )
                    }
                  />
                )}
                <IconButton
                  icon="round/replay"
                  label={str('cook_timer_reset')}
                  onClick={() =>
                    setTimers((prev) =>
                      prev.map((item) =>
                        item.id === t.id
                          ? { ...item, remainingSeconds: item.totalSeconds, running: false, chimed: false }
                          : item,
                      ),
                    )
                  }
                />
                <IconButton
                  icon="round/close"
                  label={str('cook_timer_dismiss')}
                  onClick={() => setTimers((prev) => prev.filter((item) => item.id !== t.id))}
                />
              </div>
            );
          })}
        </div>
      )}
      <div className="sn-cook__controls">
        <button
          type="button"
          className="sn-cook-button sn-cook-button--back m3-state t-button-medium"
          disabled={current === 0}
          aria-label={str('recipe_step_previous_description')}
          onClick={() => go(current - 1)}
        >
          <Icon name="round/arrow_back" size={20} />
          {str('recipe_step_previous')}
        </button>
        <button
          type="button"
          className="sn-cook-button sn-cook-button--ingredients m3-state t-button-medium"
          onClick={() => setShowIngredients(true)}
        >
          <Icon name="round/list" size={20} />
          {str('recipe_ingredients')}
        </button>
        {isLast ? (
          <button
            type="button"
            className="sn-cook-button sn-cook-button--next m3-state t-button-large"
            onClick={() => setShowCooked(true)}
            data-testid="cook_done"
          >
            {str('cook_done_cooked')}
            <Icon name="round/done" size={22} />
          </button>
        ) : (
          <button
            type="button"
            className="sn-cook-button sn-cook-button--next m3-state t-button-large"
            onClick={() => go(current + 1)}
            data-testid="cook_next"
          >
            {str('recipe_step_next')}
            <Icon name="round/arrow_forward" size={22} />
          </button>
        )}
      </div>
      {showCooked && pantryData && (
        <CookedSheet
          lines={Cooking.lines(recipe, pantryData, recipeWords(), factor)}
          offerLeftovers
          onDismiss={() => setShowCooked(false)}
          onUse={(amounts, saveLeftovers) => finishCooking(amounts, saveLeftovers, pantryData)}
        />
      )}
      {leftover && (
        <AddItemSheet
          products={leftover.pantry.products}
          productsWithStock={new Set(leftover.pantry.batches.filter((b) => b.quantity > 0).map((b) => b.productId))}
          today={today}
          imperialFirst={me.units === 'imperial'}
          prefill={null}
          initial={leftover.initial}
          onDismiss={() => {
            setLeftover(null);
            onBack();
          }}
          onSave={(draft) => {
            void pantryService.add(hid, actor, draft, leftover.pantry).then(
              (result) => {
                setLeftover(null);
                snackbars.show(str(result.merged ? 'added_merged_message' : 'added_message', draft.name.trim()));
                onBack();
              },
              (e: unknown) => snackbars.show(str(messageId(e))),
            );
          }}
        />
      )}
      {showIngredients && (
        <BottomSheet label={str('recipe_ingredients')} onDismiss={() => setShowIngredients(false)}>
          <div className="sn-form-sheet sn-form-sheet--look">
            <div className="sn-form-sheet__fields sn-cook__sheet">
              <h2 className="t-sheet-title">{str('recipe_ingredients')}</h2>
              <IngredientChecklist
                field
                lines={recipe.content.ingredients.map((i) => [
                  i.group,
                  Scaling.line(i.raw, factor, str('recipe_scaled_pinch')),
                ])}
                checked={checked}
                onToggle={(index) => {
                  const next = new Set(checked);
                  if (next.has(index)) next.delete(index);
                  else next.add(index);
                  setChecked(next);
                }}
              />
            </div>
          </div>
        </BottomSheet>
      )}
    </div>
  );
}
