import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { applyTextScale } from '../../theme/textScale';
import {
  ConnectedButtonGroup,
  DatePickerDialog,
  Dialog,
  IconButton,
  INDEFINITE,
  SelectField,
  SnackbarProvider,
  SpoilNotChoiceChip,
  SpoilNotFilterChip,
  TextField,
  UNDO_WINDOW_MS,
  useSnackbars,
} from '.';
import { BottomSheet, keyboardInset } from './BottomSheet';
import { Menu, MenuItem, positionMenu } from './Menu';
import { useSwipe } from '../swipe';

describe('kit', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => {
    cleanup();
    vi.useRealTimers();
  });

  it('a chosen filter says it is selected and draws no check mark: its filled shape shows it (DESIGN 20.6)', () => {
    const { container } = render(<SpoilNotFilterChip label="Fridge" selected onClick={() => {}} />);
    expect(screen.getByRole('button', { name: 'Fridge' })).toHaveAttribute('aria-pressed', 'true');
    expect(container.querySelector('svg')).toBeNull();
  });

  it('an icon button keeps its own look when its caller adds a class, or passes none', () => {
    render(
      <>
        <IconButton icon="round/mic" label="Voice" className={undefined} />
        <IconButton icon="round/clear" label="Plan" className="sn-rescue-card__plan" />
      </>,
    );
    expect(screen.getByRole('button', { name: 'Voice' })).toHaveClass('m3-icon-button');
    expect(screen.getByRole('button', { name: 'Plan' })).toHaveClass('m3-icon-button', 'sn-rescue-card__plan');
  });

  it('a chosen choice on a sheet or dialog keeps its check mark, in place of the icon it had', () => {
    const chip = (selected: boolean) => (
      <SpoilNotChoiceChip label="Garage" selected={selected} icon="outlined/place" onClick={() => {}} />
    );
    const { container, rerender } = render(chip(false));
    const unchosen = container.querySelector('svg')!.innerHTML;
    rerender(chip(true));
    expect(screen.getByRole('button', { name: 'Garage' })).toHaveAttribute('aria-pressed', 'true');
    expect(container.querySelectorAll('svg')).toHaveLength(1);
    expect(container.querySelector('svg')!.innerHTML).not.toBe(unchosen);
  });

  it('icon buttons are announced by their label', () => {
    render(<IconButton icon="round/arrow_back" label="Back" onClick={() => {}} />);
    expect(screen.getByRole('button', { name: 'Back' })).toBeInTheDocument();
  });

  it('a text field ties its label and error to the input', () => {
    render(<TextField label="Email" value="x" onValueChange={() => {}} error="Enter a valid email" />);
    const input = screen.getByLabelText('Email');
    expect(input).toHaveAttribute('aria-invalid', 'true');
    expect(input).toHaveAccessibleDescription('Enter a valid email');
  });

  it("a picker's label is read with the value chosen in it", () => {
    const names = { pcs: 'Pieces', kg: 'Kilograms' };
    render(
      <SelectField
        label="Unit"
        value="pcs"
        options={['pcs', 'kg'] as const}
        optionLabel={(u) => names[u]}
        onPick={() => {}}
      />,
    );
    expect(screen.getByRole('button', { name: 'Unit Pieces' })).toBeInTheDocument();
  });

  it('a snackbar closes from Dismiss without running its action, and the next one shows (DESIGN 20.6)', () => {
    const undo = vi.fn();
    function Trigger() {
      const snackbars = useSnackbars();
      return (
        <button
          onClick={() => {
            snackbars.showUndo('Removed Milk', undo);
            snackbars.show('Saved');
          }}
        >
          go
        </button>
      );
    }
    render(
      <SnackbarProvider>
        <Trigger />
      </SnackbarProvider>,
    );
    fireEvent.click(screen.getByText('go'));
    fireEvent.click(screen.getByRole('button', { name: 'Dismiss' }));
    expect(screen.getByRole('status')).toHaveTextContent('Saved');
    fireEvent.click(screen.getByRole('button', { name: 'Dismiss' }));
    expect(screen.queryByRole('status')).toBeNull();
    expect(undo).not.toHaveBeenCalled();
  });

  it('a connected group is radio buttons, joined, and a radio list at large text (it replaced Segmented)', () => {
    const onPick = vi.fn();
    const props = {
      label: 'Theme',
      options: ['system', 'light', 'dark'] as const,
      selected: 'light' as const,
      optionLabel: (o: string) => o.toUpperCase(),
      optionKey: (o: string) => o,
      onPick,
    };
    const { unmount } = render(<ConnectedButtonGroup {...props} />);
    expect(screen.getByRole('radiogroup', { name: 'Theme' })).toHaveAttribute('data-testid', 'connected_row');
    expect(screen.getByRole('radio', { name: 'LIGHT' })).toHaveAttribute('aria-checked', 'true');
    expect(screen.getByRole('radio', { name: 'DARK' })).toHaveAttribute('aria-checked', 'false');
    fireEvent.click(screen.getByRole('radio', { name: 'DARK' }));
    expect(onPick).toHaveBeenCalledWith('dark');
    unmount();
    applyTextScale(2);
    render(<ConnectedButtonGroup {...props} />);
    expect(screen.getByRole('radiogroup', { name: 'Theme' })).toHaveAttribute('data-testid', 'connected_list');
    expect(screen.getByRole('radio', { name: 'LIGHT' })).toHaveAttribute('aria-checked', 'true');
    fireEvent.click(screen.getByRole('radio', { name: 'SYSTEM' }));
    expect(onPick).toHaveBeenCalledWith('system');
    applyTextScale(1);
  });

  it('a snackbar with an action runs it once and stays 10 seconds', () => {
    const update = vi.fn();
    function Trigger() {
      const snackbars = useSnackbars();
      return <button onClick={() => snackbars.showAction('A new version is ready', 'Update', update)}>update</button>;
    }
    const { unmount } = render(
      <SnackbarProvider>
        <Trigger />
      </SnackbarProvider>,
    );
    fireEvent.click(screen.getByText('update'));
    act(() => vi.advanceTimersByTime(9_000));
    fireEvent.click(screen.getByRole('button', { name: 'Update' }));
    expect(update).toHaveBeenCalledTimes(1);
    expect(screen.queryByRole('status')).toBeNull();
    unmount();
  });

  it('a snackbar without a time limit stays until its action, and lets an Undo show first', () => {
    const update = vi.fn();
    const undo = vi.fn();
    function Trigger() {
      const snackbars = useSnackbars();
      return (
        <>
          <button onClick={() => snackbars.showAction('A new version is ready', 'Update', update, INDEFINITE)}>
            update
          </button>
          <button onClick={() => snackbars.showUndo('Removed Milk', undo)}>remove</button>
        </>
      );
    }
    render(
      <SnackbarProvider>
        <Trigger />
      </SnackbarProvider>,
    );
    fireEvent.click(screen.getByText('update'));
    act(() => vi.advanceTimersByTime(60 * 60 * 1000));
    expect(screen.getByRole('status')).toHaveTextContent('A new version is ready');
    // An Undo takes its place for its 8 seconds, then the prompt comes back.
    fireEvent.click(screen.getByText('remove'));
    expect(screen.getByRole('status')).toHaveTextContent('Removed Milk');
    act(() => vi.advanceTimersByTime(UNDO_WINDOW_MS));
    expect(screen.getByRole('status')).toHaveTextContent('A new version is ready');
    act(() => vi.advanceTimersByTime(60_000));
    fireEvent.click(screen.getByRole('button', { name: 'Update' }));
    expect(update).toHaveBeenCalledOnce();
    expect(undo).not.toHaveBeenCalled();
    expect(screen.queryByRole('status')).toBeNull();
  });

  it('a dialog dismisses on Escape', () => {
    const onDismiss = vi.fn();
    render(<Dialog title="Clear this week?" actions={null} onDismiss={onDismiss} />);
    fireEvent(screen.getByRole('dialog'), new Event('cancel', { cancelable: true }));
    expect(onDismiss).toHaveBeenCalled();
  });

  it('snackbars show one at a time; Undo stays 8 seconds and runs once', () => {
    const undo = vi.fn();
    function Trigger() {
      const snackbars = useSnackbars();
      return (
        <button
          onClick={() => {
            snackbars.showUndo('Removed Tacos from the plan', undo);
            snackbars.show('Saved');
          }}
        >
          go
        </button>
      );
    }
    render(
      <SnackbarProvider>
        <Trigger />
      </SnackbarProvider>,
    );
    fireEvent.click(screen.getByText('go'));
    expect(screen.getByRole('status')).toHaveTextContent('Removed Tacos from the plan');
    act(() => vi.advanceTimersByTime(UNDO_WINDOW_MS - 1));
    fireEvent.click(screen.getByRole('button', { name: 'Undo' }));
    expect(undo).toHaveBeenCalledOnce();
    expect(screen.getByRole('status')).toHaveTextContent('Saved');
  });

  /** One Undo snackbar, then 'Saved' queued after it. */
  function undoThenSaved() {
    function Trigger() {
      const snackbars = useSnackbars();
      return (
        <button
          onClick={() => {
            snackbars.showUndo('Recipe deleted', () => {});
            snackbars.show('Saved');
          }}
        >
          delete
        </button>
      );
    }
    const { container } = render(
      <SnackbarProvider>
        <Trigger />
      </SnackbarProvider>,
    );
    fireEvent.click(within(container).getByText('delete'));
    return () => within(container).getByRole('status');
  }

  it('the Undo timer waits while the snackbar has focus, then goes on with the time that was left (A11Y-02)', () => {
    const status = undoThenSaved();
    act(() => vi.advanceTimersByTime(3_000));
    act(() => screen.getByRole('button', { name: 'Undo' }).focus());
    act(() => vi.advanceTimersByTime(60_000));
    expect(status()).toHaveTextContent('Recipe deleted');
    expect(status()).toHaveAttribute('data-held', 'true');
    act(() => screen.getByRole('button', { name: 'Undo' }).blur());
    // 5 of the 8 seconds were left.
    act(() => vi.advanceTimersByTime(UNDO_WINDOW_MS - 3_000 - 1));
    expect(status()).toHaveTextContent('Recipe deleted');
    act(() => vi.advanceTimersByTime(1));
    expect(status()).toHaveTextContent('Saved');
  });

  it('the Undo timer waits while the pointer is over the snackbar', () => {
    const status = undoThenSaved();
    act(() => vi.advanceTimersByTime(6_000));
    fireEvent.pointerEnter(status());
    act(() => vi.advanceTimersByTime(30_000));
    expect(status()).toHaveTextContent('Recipe deleted');
    fireEvent.pointerLeave(status());
    act(() => vi.advanceTimersByTime(UNDO_WINDOW_MS - 6_000 - 1));
    expect(status()).toHaveTextContent('Recipe deleted');
    act(() => vi.advanceTimersByTime(1));
    expect(status()).toHaveTextContent('Saved');
  });

  it('a held snackbar that goes away does not hold the next one', () => {
    const status = undoThenSaved();
    act(() => screen.getByRole('button', { name: 'Undo' }).focus());
    fireEvent.click(screen.getByRole('button', { name: 'Undo' }));
    expect(status()).toHaveTextContent('Saved');
    expect(status()).not.toHaveAttribute('data-held');
    act(() => vi.advanceTimersByTime(4_000));
    expect(screen.queryByRole('status')).toBeNull();
  });
});

describe('BottomSheet', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => {
    cleanup();
    vi.useRealTimers();
  });

  it('a drag down that dismisses takes the focus out of the field at once, so the keyboard leaves with the sheet', () => {
    const capture = HTMLElement.prototype.setPointerCapture;
    HTMLElement.prototype.setPointerCapture = () => {};
    // jsdom 31.2+ implements matchMedia at its default 1024 px width; force narrow (phone) mode to test drag-dismiss.
    vi.stubGlobal('matchMedia', () => ({
      matches: false,
      addEventListener: () => {},
      removeEventListener: () => {},
    }));
    try {
      const onDismiss = vi.fn();
      render(
        <BottomSheet label="Add item" onDismiss={onDismiss}>
          <input aria-label="Name" />
        </BottomSheet>,
      );
      const field = screen.getByLabelText('Name');
      act(() => field.focus());
      expect(field).toHaveFocus();
      const handle = screen.getByRole('button', { name: 'Add item' });
      fireEvent.pointerDown(handle, { pointerId: 1, clientY: 100 });
      fireEvent.pointerMove(handle, { pointerId: 1, clientY: 600 });
      fireEvent.pointerUp(handle, { pointerId: 1, clientY: 600 });
      // Still sliding away (200 ms), but the field has let go of the focus already.
      expect(field).not.toHaveFocus();
      expect(onDismiss).not.toHaveBeenCalled();
      act(() => vi.advanceTimersByTime(200));
      expect(onDismiss).toHaveBeenCalledTimes(1);
    } finally {
      vi.unstubAllGlobals();
      HTMLElement.prototype.setPointerCapture = capture;
    }
  });
});

describe('keyboardInset (WEB-14)', () => {
  it('is the part of the page under the keyboard', () => {
    // iPhone 15 portrait: 844 px tall, the keyboard leaves 508.
    expect(keyboardInset({ height: 844, offsetTop: 0, scale: 1 }, 844)).toBe(0);
    expect(keyboardInset({ height: 508, offsetTop: 0, scale: 1 }, 844)).toBe(336);
    // Safari scrolled the visual viewport down to the field: the keyboard still covers the bottom 336 px.
    expect(keyboardInset({ height: 508, offsetTop: 100, scale: 1 }, 844)).toBe(236);
  });

  it('is 0 while pinch-zoomed and never negative', () => {
    expect(keyboardInset({ height: 422, offsetTop: 0, scale: 2 }, 844)).toBe(0);
    expect(keyboardInset({ height: 900, offsetTop: 0, scale: 1 }, 844)).toBe(0);
  });
});

describe('Menu', () => {
  afterEach(cleanup);

  it('positions below when room fits, flips above near the bottom edge, and clamps horizontally', () => {
    const viewport = { width: 400, height: 600 };
    const below = positionMenu(
      { top: 100, bottom: 140, left: 300, right: 348, width: 48, height: 40 },
      { width: 200, height: 150 },
      viewport,
      'end',
    );
    expect(below.top).toBe(140);
    expect(below.left).toBe(148);

    const flipped = positionMenu(
      { top: 520, bottom: 560, left: 300, right: 348, width: 48, height: 40 },
      { width: 200, height: 200 },
      viewport,
      'end',
    );
    expect(flipped.top).toBe(320);

    const clamped = positionMenu(
      { top: 100, bottom: 140, left: 4, right: 52, width: 48, height: 40 },
      { width: 200, height: 100 },
      viewport,
      'end',
    );
    expect(clamped.left).toBe(8);
  });

  it('renders in a portal outside overflow: hidden rows, supports arrow keys, and returns focus on Escape', () => {
    const onClose = vi.fn();
    function ToggleHarness({ open }: { open: boolean }) {
      return (
        <div data-testid="row" style={{ overflow: 'hidden' }}>
          <span className="sn-anchor">
            <button type="button" data-testid="trigger">
              Options
            </button>
            <Menu open={open} onDismiss={onClose}>
              <MenuItem label="First" onClick={() => {}} />
              <MenuItem label="Second" onClick={() => {}} />
              <MenuItem label="Third" onClick={() => {}} />
            </Menu>
          </span>
        </div>
      );
    }
    const view = render(<ToggleHarness open={false} />);
    const btn = screen.getByTestId('trigger');
    act(() => btn.focus());
    view.rerender(<ToggleHarness open={true} />);

    const menu = screen.getByRole('menu');
    expect(screen.getByTestId('row').contains(menu)).toBe(false);
    expect(document.body.contains(menu)).toBe(true);
    expect(screen.getByRole('menuitem', { name: 'First' })).toHaveFocus();

    fireEvent.keyDown(document, { key: 'ArrowDown' });
    expect(screen.getByRole('menuitem', { name: 'Second' })).toHaveFocus();
    fireEvent.keyDown(document, { key: 'End' });
    expect(screen.getByRole('menuitem', { name: 'Third' })).toHaveFocus();
    fireEvent.keyDown(document, { key: 'Home' });
    expect(screen.getByRole('menuitem', { name: 'First' })).toHaveFocus();
    fireEvent.keyDown(document, { key: 'ArrowUp' });
    expect(screen.getByRole('menuitem', { name: 'Third' })).toHaveFocus();

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(onClose).toHaveBeenCalledTimes(1);
    expect(btn).toHaveFocus();
  });
});

describe('useSwipe', () => {
  afterEach(cleanup);

  it('aborts on pointercancel instead of firing the swipe action, and ignores mouse when mouse=false', () => {
    const capture = HTMLElement.prototype.setPointerCapture;
    HTMLElement.prototype.setPointerCapture = () => {};
    try {
      const onSwipe = vi.fn();
      function Row({ mouse }: { mouse: boolean }) {
        const swipe = useSwipe(onSwipe, { mouse });
        return (
          <div data-testid="row" {...swipe.handlers} style={swipe.style}>
            Milk
          </div>
        );
      }
      const { rerender } = render(<Row mouse={true} />);
      const row = screen.getByTestId('row');
      Object.defineProperty(row, 'offsetWidth', { value: 400, configurable: true });

      fireEvent.pointerDown(row, { pointerId: 1, pointerType: 'touch', clientX: 40, clientY: 20 });
      fireEvent.pointerMove(row, { pointerId: 1, pointerType: 'touch', clientX: 300, clientY: 20 });
      fireEvent.pointerCancel(row, { pointerId: 1, pointerType: 'touch' });
      expect(onSwipe).not.toHaveBeenCalled();

      rerender(<Row mouse={false} />);
      fireEvent.pointerDown(row, { pointerId: 2, pointerType: 'mouse', button: 0, clientX: 40, clientY: 20 });
      fireEvent.pointerMove(row, { pointerId: 2, pointerType: 'mouse', clientX: 300, clientY: 20 });
      fireEvent.pointerUp(row, { pointerId: 2, pointerType: 'mouse' });
      expect(onSwipe).not.toHaveBeenCalled();
    } finally {
      HTMLElement.prototype.setPointerCapture = capture;
    }
  });
});

describe('DatePickerDialog', () => {
  afterEach(cleanup);

  it('respects weekStart and uses valid ARIA row/columnheader/gridcell roles', () => {
    render(
      <DatePickerDialog
        value="2026-10-15"
        today="2026-10-15"
        weekStart="monday"
        locale="en-US"
        onPick={() => {}}
        onDismiss={() => {}}
      />,
    );
    expect(screen.getByRole('dialog', { name: 'Select date' })).toBeInTheDocument();
    const headers = screen.getAllByRole('columnheader');
    expect(headers).toHaveLength(7);
    expect(headers[0]).toHaveAccessibleName('Monday');
    expect(headers[6]).toHaveAccessibleName('Sunday');
    expect(screen.getAllByRole('row').length).toBeGreaterThanOrEqual(5);
    expect(screen.getAllByRole('gridcell').length).toBeGreaterThanOrEqual(28);
  });
});
