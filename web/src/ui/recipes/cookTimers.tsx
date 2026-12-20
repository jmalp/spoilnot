import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { str } from '../../core/i18n';
import { useServices } from '../../core/services';
import { StepTimers, type DetectedTimer } from '../../domain/recipes/timers';
import { Button, IconButton } from '../kit';

/** A running, paused or finished timer started from a recipe step in Cook Mode, persisted across tabs. */
export type ActiveCookTimer = {
  id: string;
  recipeId: string;
  recipeTitle: string;
  stepNumber: number;
  label: string;
  totalSeconds: number;
  remainingSeconds: number;
  running: boolean;
  endAt: number;
  chimed: boolean;
};

export type CookTimersApi = {
  timers: readonly ActiveCookTimer[];
  start: (recipeId: string, recipeTitle: string, stepNumber: number, detected: DetectedTimer) => void;
  toggle: (id: string) => void;
  reset: (id: string) => void;
  snooze: (id: string, extraSeconds?: number) => void;
  dismiss: (id: string) => void;
};

const Context = createContext<CookTimersApi | null>(null);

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

export function CookTimersProvider({
  children,
  nowFn,
}: {
  children: ReactNode;
  /** Optional clock override for tests. */
  nowFn?: () => number;
}) {
  const { clock } = useServices();
  const nowRef = useRef<() => number>(nowFn ?? (() => clock.now()));
  useEffect(() => {
    nowRef.current = nowFn ?? (() => clock.now());
  }, [clock, nowFn]);

  const [timers, setTimers] = useState<ActiveCookTimer[]>([]);
  const anyRunning = timers.some((t) => t.running);

  useEffect(() => {
    if (!anyRunning) return;
    const interval = window.setInterval(() => {
      const now = nowRef.current();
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
  }, [anyRunning]);

  const start = useCallback((recipeId: string, recipeTitle: string, stepNumber: number, detected: DetectedTimer) => {
    const id = `${recipeId}_${stepNumber}_${detected.seconds}_${detected.label}`;
    const now = nowRef.current();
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
          recipeId,
          recipeTitle,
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
  }, []);

  const toggle = useCallback((id: string) => {
    const now = nowRef.current();
    setTimers((prev) =>
      prev.map((item) => {
        if (item.id !== id || item.remainingSeconds <= 0) return item;
        return item.running
          ? { ...item, running: false }
          : { ...item, running: true, endAt: now + item.remainingSeconds * 1000 };
      }),
    );
  }, []);

  const reset = useCallback((id: string) => {
    setTimers((prev) =>
      prev.map((item) =>
        item.id === id ? { ...item, remainingSeconds: item.totalSeconds, running: false, chimed: false } : item,
      ),
    );
  }, []);

  const snooze = useCallback((id: string, extraSeconds = 60) => {
    const now = nowRef.current();
    setTimers((prev) =>
      prev.map((item) => {
        if (item.id !== id) return item;
        const nextRemaining = Math.max(0, item.remainingSeconds) + extraSeconds;
        return {
          ...item,
          remainingSeconds: nextRemaining,
          running: true,
          endAt: now + nextRemaining * 1000,
          chimed: false,
        };
      }),
    );
  }, []);

  const dismiss = useCallback((id: string) => {
    setTimers((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const api = useMemo<CookTimersApi>(
    () => ({ timers, start, toggle, reset, snooze, dismiss }),
    [timers, start, toggle, reset, snooze, dismiss],
  );
  return <Context.Provider value={api}>{children}</Context.Provider>;
}

export function useCookTimers(): CookTimersApi {
  const value = useContext(Context);
  if (!value) throw new Error('useCookTimers outside CookTimersProvider');
  return value;
}

/**
 * Compact floating pill shown while active Cook Mode timers exist outside Cook Mode, so leaving a recipe to check
 * Pantry or Groceries never stops or hides a running timer.
 */
export function FloatingTimerBar({
  hidden,
  onOpenRecipe,
}: {
  hidden: boolean;
  onOpenRecipe: (recipeId: string) => void;
}) {
  const { timers, toggle, snooze, dismiss } = useCookTimers();
  if (hidden || timers.length === 0) return null;
  // Prioritize any finished timer first, then the soonest-finishing active timer.
  const primary =
    timers.find((t) => t.remainingSeconds <= 0) ??
    [...timers].sort((a, b) => a.remainingSeconds - b.remainingSeconds)[0]!;
  const finished = primary.remainingSeconds <= 0;
  const extraCount = timers.length - 1;
  return (
    <div
      className={`sn-floating-timer ${finished ? 'sn-floating-timer--done' : ''}`}
      data-testid="floating_cook_timer"
      role={finished ? 'alert' : 'region'}
      aria-live={finished ? 'assertive' : undefined}
      aria-label={str('web_cook_timer_open', primary.recipeTitle)}
    >
      <button type="button" className="sn-floating-timer__main m3-state" onClick={() => onOpenRecipe(primary.recipeId)}>
        <span
          className={`sn-floating-timer__dot ${primary.running && !finished ? 'sn-floating-timer__dot--live' : ''}`}
          aria-hidden
        />
        <span className="sn-floating-timer__title t-button-medium">{primary.recipeTitle}</span>
        <span className="sn-floating-timer__time t-button-medium">
          {finished ? str('cook_timer_done') : StepTimers.formatCountdown(primary.remainingSeconds)}
        </span>
        {extraCount > 0 && (
          <span className="sn-floating-timer__more t-row-supporting">{str('web_cook_timer_more', extraCount)}</span>
        )}
      </button>
      {finished ? (
        <Button
          variant="tonal"
          className="sn-floating-timer__snooze"
          data-testid="floating_timer_snooze"
          onClick={() => snooze(primary.id, 60)}
        >
          {str('web_cook_timer_snooze')}
        </Button>
      ) : (
        <IconButton
          icon={primary.running ? 'round/pause' : 'round/play_arrow'}
          label={str(primary.running ? 'cook_timer_pause' : 'cook_timer_resume')}
          onClick={() => toggle(primary.id)}
        />
      )}
      <IconButton
        icon="round/close"
        label={str('cook_timer_dismiss')}
        data-testid="floating_timer_dismiss"
        onClick={() => dismiss(primary.id)}
      />
    </div>
  );
}
