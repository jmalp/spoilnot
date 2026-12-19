import { cleanup, render, renderHook } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SHORTCUTS, isTyping, shortcutOf, shortcutProps, useShortcuts } from './shortcuts';

const press = (key: string, init: KeyboardEventInit = {}, target: EventTarget = document.body) => {
  const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...init });
  target.dispatchEvent(event);
  return event;
};

/** A screen with a search field and an Add item button that take the shortcuts, and a plain text field. */
function Screen({ onAdd }: { onAdd: () => void }) {
  return (
    <>
      <input type="search" aria-label="Search" {...shortcutProps(SHORTCUTS.search, true)} />
      <button type="button" onClick={onAdd} {...shortcutProps(SHORTCUTS.add, true)}>
        Add item
      </button>
      <input type="text" aria-label="Note" />
      <input type="checkbox" aria-label="Eggs" />
    </>
  );
}

afterEach(() => {
  cleanup();
  document.body.innerHTML = '';
});

describe('keyboard shortcuts (DESIGN 18.9)', () => {
  it('reads "/" and N in either case, and nothing with Command, Control or Option', () => {
    expect(shortcutOf({ key: '/', metaKey: false, ctrlKey: false, altKey: false })).toBe('/');
    expect(shortcutOf({ key: 'n', metaKey: false, ctrlKey: false, altKey: false })).toBe('N');
    expect(shortcutOf({ key: 'N', metaKey: false, ctrlKey: false, altKey: false })).toBe('N');
    expect(shortcutOf({ key: 'n', metaKey: true, ctrlKey: false, altKey: false })).toBeNull();
    expect(shortcutOf({ key: '/', metaKey: false, ctrlKey: true, altKey: false })).toBeNull();
    expect(shortcutOf({ key: 'n', metaKey: false, ctrlKey: false, altKey: true })).toBeNull();
    expect(shortcutOf({ key: 'm', metaKey: false, ctrlKey: false, altKey: false })).toBeNull();
  });

  it('counts text fields, text areas, list boxes and editable text as typing, not checkboxes or buttons', () => {
    const make = <K extends keyof HTMLElementTagNameMap>(
      tag: K,
      setup: (el: HTMLElementTagNameMap[K]) => void = () => {},
    ) => {
      const el = document.createElement(tag);
      setup(el);
      return el;
    };
    expect(isTyping(make('input'))).toBe(true);
    expect(isTyping(make('input', (el) => (el.type = 'search')))).toBe(true);
    expect(isTyping(make('input', (el) => (el.type = 'number')))).toBe(true);
    expect(isTyping(make('textarea'))).toBe(true);
    expect(isTyping(make('select'))).toBe(true);
    const editable = make('div', (el) => (el.contentEditable = 'true'));
    Object.defineProperty(editable, 'isContentEditable', { value: true }); // jsdom does not compute it
    expect(isTyping(editable)).toBe(true);
    expect(isTyping(make('input', (el) => (el.type = 'checkbox')))).toBe(false);
    expect(isTyping(make('input', (el) => (el.type = 'radio')))).toBe(false);
    expect(isTyping(make('button'))).toBe(false);
    expect(isTyping(document.body)).toBe(false);
    expect(isTyping(null)).toBe(false);
  });

  it('"/" puts the cursor in the search field and N clicks Add item, the key not typed anywhere', () => {
    const onAdd = vi.fn();
    render(<Screen onAdd={onAdd} />);
    renderHook(() => useShortcuts(true));
    const slash = press('/');
    expect(document.activeElement).toBe(document.querySelector('input[type="search"]'));
    expect(slash.defaultPrevented).toBe(true);
    (document.activeElement as HTMLElement).blur();
    const n = press('n');
    expect(onAdd).toHaveBeenCalledTimes(1);
    expect(n.defaultPrevented).toBe(true);
    // From a checkbox (a ticked grocery row) the keys still work: nothing is typed there.
    const box = document.querySelector<HTMLInputElement>('input[type="checkbox"]')!;
    box.focus();
    press('N', {}, box);
    expect(onAdd).toHaveBeenCalledTimes(2);
  });

  it('does nothing while typing in a field, with a modifier, held down, or under a dialog', () => {
    const onAdd = vi.fn();
    render(<Screen onAdd={onAdd} />);
    renderHook(() => useShortcuts(true));
    const note = document.querySelector<HTMLInputElement>('input[type="text"]')!;
    note.focus();
    expect(press('/', {}, note).defaultPrevented).toBe(false);
    expect(press('n', {}, note).defaultPrevented).toBe(false);
    expect(document.activeElement).toBe(note);
    note.blur();
    press('n', { metaKey: true });
    press('n', { repeat: true });
    expect(onAdd).not.toHaveBeenCalled();
    const dialog = document.createElement('dialog');
    dialog.setAttribute('open', '');
    document.body.append(dialog);
    press('n');
    press('/');
    expect(onAdd).not.toHaveBeenCalled();
    expect(document.activeElement).toBe(document.body);
    dialog.remove();

    // Open popup menu blocks single-key shortcuts.
    const menu = document.createElement('div');
    menu.setAttribute('role', 'menu');
    document.body.append(menu);
    press('n');
    expect(onAdd).not.toHaveBeenCalled();
    menu.remove();

    // Focus inside Pantry's side Edit pane blocks page-level shortcuts.
    const pane = document.createElement('section');
    pane.className = 'm3-sheet-pane';
    const paneBtn = document.createElement('button');
    pane.append(paneBtn);
    document.body.append(pane);
    paneBtn.focus();
    press('n', {}, paneBtn);
    press('/', {}, paneBtn);
    expect(onAdd).not.toHaveBeenCalled();
    expect(document.activeElement).toBe(paneBtn);
  });

  it('does nothing in a narrow window, or on a screen without the control', () => {
    const onAdd = vi.fn();
    const screen = render(<Screen onAdd={onAdd} />);
    const { rerender } = renderHook(({ on }) => useShortcuts(on), { initialProps: { on: false } });
    expect(press('n').defaultPrevented).toBe(false);
    expect(onAdd).not.toHaveBeenCalled();
    rerender({ on: true });
    // Plan and Home have no search field or Add item: the keys are left alone.
    screen.rerender(<p>Plan</p>);
    expect(press('/').defaultPrevented).toBe(false);
    expect(press('n').defaultPrevented).toBe(false);
  });

  it('marks a control only in a wide window', () => {
    expect(shortcutProps(SHORTCUTS.search, false)).toEqual({});
    expect(shortcutProps(SHORTCUTS.add, true)).toEqual({ 'data-shortcut': 'N', 'aria-keyshortcuts': 'N' });
  });

  it('switches tabs with 1–5 when enabled and not typing', () => {
    const onTab = vi.fn();
    render(<Screen onAdd={vi.fn()} />);
    renderHook(() => useShortcuts(true, onTab));
    press('1');
    press('2');
    press('5');
    expect(onTab.mock.calls.map((c) => c[0])).toEqual(['home', 'pantry', 'groceries']);
    // Typing in an input does not switch tabs.
    const note = document.querySelector<HTMLInputElement>('input[type="text"]')!;
    note.focus();
    press('3', {}, note);
    expect(onTab).toHaveBeenCalledTimes(3);
  });
});
