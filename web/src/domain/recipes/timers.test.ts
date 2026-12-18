import { describe, expect, it } from 'vitest';
import { StepTimers } from './timers';

describe('StepTimers', () => {
  it('detects minutes, seconds, and hours in order', () => {
    expect(StepTimers.detect('Simmer for 15 minutes, then broil 45 seconds and rest 1 hr.')).toEqual([
      { label: '15 min', seconds: 900 },
      { label: '45 sec', seconds: 45 },
      { label: '1 hr', seconds: 3600 },
    ]);
  });

  it('detects combined hours + minutes without duplicates', () => {
    expect(StepTimers.detect('Roast for 1 hour 30 minutes until tender.')).toEqual([
      { label: '1 hr 30 min', seconds: 5400 },
    ]);
  });

  it('uses the lower bound for ranges so food is checked early', () => {
    expect(StepTimers.detect('Bake 10-12 minutes or 15 to 20 mins until golden.')).toEqual([
      { label: '10–12 min', seconds: 600 },
      { label: '15–20 min', seconds: 900 },
    ]);
  });

  it('handles fractions and ignores temperatures', () => {
    expect(StepTimers.detect('Chill 1.5 hours, or 1½ hrs.')).toEqual([{ label: '1 hr 30 min', seconds: 5400 }]);
    expect(StepTimers.detect('Preheat oven to 400 F and season with 2 tsp salt.')).toEqual([]);
  });

  it('formats countdowns', () => {
    expect(StepTimers.formatCountdown(0)).toBe('00:00');
    expect(StepTimers.formatCountdown(45)).toBe('00:45');
    expect(StepTimers.formatCountdown(900)).toBe('15:00');
    expect(StepTimers.formatCountdown(5405)).toBe('1:30:05');
  });
});
