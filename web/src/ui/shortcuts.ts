// Keyboard shortcuts in a wide window (DESIGN 18.9): "/" puts the cursor in the screen's search field (Pantry,
// Recipes) or Groceries' quick add, "N" opens Add item on Pantry or Add recipe on Recipes. A control takes its key
// with data-shortcut (and says so with aria-keyshortcuts and its tooltip); a key does nothing while the user types in
// a field, holds a modifier, or has a dialog or sheet open, and nothing on a screen without its control.
import { useEffect } from 'react';
import type { Tab } from '../core/navigation';

/** The keys, as data-shortcut holds them and aria-keyshortcuts names them. */
export const SHORTCUTS = { search: '/', add: 'N' } as const;
export type Shortcut = (typeof SHORTCUTS)[keyof typeof SHORTCUTS];

const TAB_KEYS: Record<string, Tab> = {
  '1': 'home',
  '2': 'pantry',
  '3': 'plan',
  '4': 'recipes',
  '5': 'groceries',
};

/** Where a key would land text: a text field, a text area, a list box, or anything editable. */
export function isTyping(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) return false;
  if (target.isContentEditable || target instanceof HTMLTextAreaElement || target instanceof HTMLSelectElement) {
    return true;
  }
  return target instanceof HTMLInputElement && !NOT_TYPED.has(target.type);
}

const NOT_TYPED = new Set(['checkbox', 'radio', 'button', 'submit', 'reset', 'range', 'color', 'file', 'image']);

/** The shortcut [event] presses, if it is one: "/" or N (either case), with no Command, Control or Option. */
export function shortcutOf(event: Pick<KeyboardEvent, 'key' | 'metaKey' | 'ctrlKey' | 'altKey'>): Shortcut | null {
  if (event.metaKey || event.ctrlKey || event.altKey) return null;
  if (event.key === '/') return SHORTCUTS.search;
  if (event.key === 'n' || event.key === 'N') return SHORTCUTS.add;
  return null;
}

/** The tab [event] jumps to (1–5), with no modifier keys. */
export function tabShortcutOf(event: Pick<KeyboardEvent, 'key' | 'metaKey' | 'ctrlKey' | 'altKey'>): Tab | null {
  if (event.metaKey || event.ctrlKey || event.altKey) return null;
  return TAB_KEYS[event.key] ?? null;
}

/** Listens for the shortcuts while [enabled] (a wide window): "/" focuses, "N" clicks, "1"–"5" switch tabs. */
export function useShortcuts(enabled: boolean, onSelectTab?: (tab: Tab) => void) {
  useEffect(() => {
    if (!enabled) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.defaultPrevented || event.isComposing || event.repeat) return;
      if (isTyping(event.target)) return;
      // A dialog, sheet, menu, or focused side-pane handles its own keys.
      if (document.querySelector('dialog[open], [role="menu"]')) return;
      if (event.target instanceof HTMLElement && event.target.closest('.m3-sheet-pane')) return;
      const tab = onSelectTab ? tabShortcutOf(event) : null;
      if (tab && onSelectTab) {
        event.preventDefault();
        onSelectTab(tab);
        return;
      }
      const key = shortcutOf(event);
      if (!key) return;
      const control = document.querySelector<HTMLElement>(`[data-shortcut="${key}"]`);
      if (!control) return;
      event.preventDefault();
      if (key === SHORTCUTS.search) control.focus();
      else control.click();
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [enabled, onSelectTab]);
}

/** The attributes that give a control [key] in a wide window, and nothing on a phone. */
export const shortcutProps = (key: Shortcut, wide: boolean) =>
  wide ? { 'data-shortcut': key, 'aria-keyshortcuts': key } : {};
