import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { ServicesProvider, type Services } from '../../core/services';
import { CookTimersProvider, FloatingTimerBar, useCookTimers } from './cookTimers';

function TestHost({ hidden, onOpen }: { hidden: boolean; onOpen: (id: string) => void }) {
  const { start } = useCookTimers();
  return (
    <>
      <button type="button" onClick={() => start('r1', 'Pasta', 1, { label: '2 sec', seconds: 2 })}>
        Start
      </button>
      <FloatingTimerBar hidden={hidden} onOpenRecipe={onOpen} />
    </>
  );
}

describe('CookTimersProvider + FloatingTimerBar', () => {
  afterEach(() => vi.useRealTimers());

  it('counts down, finishes, snoozes +1 min, opens recipe, and dismisses', () => {
    vi.useFakeTimers();
    let now = 1_000_000;
    const onOpen = vi.fn();
    const services = { clock: { now: () => now } } as unknown as Services;
    render(
      <ServicesProvider services={services}>
        <CookTimersProvider nowFn={() => now}>
          <TestHost hidden={false} onOpen={onOpen} />
        </CookTimersProvider>
      </ServicesProvider>,
    );

    expect(screen.queryByTestId('floating_cook_timer')).toBeNull();
    fireEvent.click(screen.getByText('Start'));
    expect(screen.getByTestId('floating_cook_timer')).toHaveTextContent('0:02');
    expect(screen.getByTestId('floating_cook_timer')).toHaveTextContent('Pasta');

    // Tapping the main pill navigates back to Cook Mode for that recipe.
    fireEvent.click(screen.getByText('Pasta'));
    expect(onOpen).toHaveBeenCalledWith('r1');

    // Advance 2.5 seconds -> finishes and exposes +1 min snooze.
    act(() => {
      now += 2_500;
      vi.advanceTimersByTime(1_000);
    });
    expect(screen.getByTestId('floating_cook_timer')).toHaveTextContent('Timer done!');
    fireEvent.click(screen.getByTestId('floating_timer_snooze'));
    expect(screen.getByTestId('floating_cook_timer')).toHaveTextContent('1:00');

    // Dismiss removes the floating pill.
    fireEvent.click(screen.getByTestId('floating_timer_dismiss'));
    expect(screen.queryByTestId('floating_cook_timer')).toBeNull();
  });
});
