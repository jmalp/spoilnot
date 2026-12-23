import { useCallback, useEffect, useLayoutEffect, useRef, useState, type ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { ripple } from './ripple';

/** Viewport margin kept around a floating menu. */
const VIEWPORT_MARGIN = 8;
const MIN_MENU_HEIGHT = 96;

export type Rect = { top: number; bottom: number; left: number; right: number; width: number; height: number };
export type MenuPosition = { top: number; left: number; maxHeight: number };

/**
 * Places a fixed-position menu under [anchor], flipping above it when there is not enough room below and more room
 * above, and clamping horizontally inside [viewport]. Pure so kit.test.tsx can verify edge cases.
 */
export function positionMenu(
  anchor: Rect,
  menu: { width: number; height: number },
  viewport: { width: number; height: number },
  align: 'start' | 'end',
): MenuPosition {
  const below = viewport.height - anchor.bottom - VIEWPORT_MARGIN;
  const above = anchor.top - VIEWPORT_MARGIN;
  const openBelow = menu.height <= below || below >= above;
  const available = openBelow ? below : above;
  const maxHeight = Math.max(MIN_MENU_HEIGHT, Math.floor(available));
  const drawnHeight = Math.min(menu.height, maxHeight);
  const rawTop = openBelow ? anchor.bottom : anchor.top - drawnHeight;
  const top = Math.max(
    VIEWPORT_MARGIN,
    Math.min(rawTop, Math.max(VIEWPORT_MARGIN, viewport.height - drawnHeight - VIEWPORT_MARGIN)),
  );
  const rawLeft = align === 'start' ? anchor.left : anchor.right - menu.width;
  const maxLeft = Math.max(VIEWPORT_MARGIN, viewport.width - menu.width - VIEWPORT_MARGIN);
  const left = Math.max(VIEWPORT_MARGIN, Math.min(rawLeft, maxLeft));
  return { top, left, maxHeight };
}

/**
 * A DropdownMenu anchored to its parent element, rendered in a portal with fixed viewport positioning so ancestor
 * `overflow: hidden` containers (swipeable rows, sheets, expandable entries) never clip it. Inside a modal `<dialog>`,
 * it portals into that dialog so it stays in the browser's Top Layer above `::backdrop`.
 */
export function Menu({
  open,
  onDismiss,
  children,
  align = 'end',
  focusFirst = true,
  minWidth,
}: {
  open: boolean;
  onDismiss: () => void;
  children: ReactNode;
  /** The edge of the anchor the menu lines up with. */
  align?: 'start' | 'end';
  /**
   * Moves focus to the first item, as a menu opened from a button does. Suggestions under a text field
   * (ExposedDropdownMenu) leave focus in the field, so typing goes on.
   */
  focusFirst?: boolean;
  /** Optional minimum width in px (used by suggestion menus under text fields). */
  minWidth?: number;
}) {
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  const menuRef = useRef<HTMLDivElement>(null);
  const returnFocusRef = useRef<HTMLElement | null>(null);
  const markerRef = useCallback((node: HTMLSpanElement | null) => {
    setAnchor(node?.parentElement ?? null);
  }, []);

  const portalTarget = open && anchor ? (anchor.closest('dialog') ?? document.body) : null;

  useLayoutEffect(() => {
    if (!open || !anchor) return;
    const menu = menuRef.current;
    if (!menu) return;
    const update = () => {
      const a = anchor.getBoundingClientRect();
      const m = menu.getBoundingClientRect();
      const viewport = {
        width: window.innerWidth || document.documentElement.clientWidth || 1024,
        height: window.innerHeight || document.documentElement.clientHeight || 768,
      };
      const pos = positionMenu(a, { width: m.width || (minWidth ?? 112), height: m.height || 48 }, viewport, align);
      menu.style.top = `${pos.top}px`;
      menu.style.left = `${pos.left}px`;
      menu.style.maxHeight = `${pos.maxHeight}px`;
      menu.style.visibility = 'visible';
    };
    update();
    window.addEventListener('resize', update);
    document.addEventListener('scroll', update, true);
    return () => {
      window.removeEventListener('resize', update);
      document.removeEventListener('scroll', update, true);
    };
  }, [open, anchor, align, minWidth, children]);

  useEffect(() => {
    if (!open || !portalTarget) return;
    returnFocusRef.current =
      focusFirst && document.activeElement instanceof HTMLElement ? document.activeElement : null;
    if (focusFirst) menuRef.current?.querySelector<HTMLElement>('button[role="menuitem"]:not(:disabled)')?.focus();
  }, [open, portalTarget, focusFirst]);

  useEffect(() => {
    if (!open || !portalTarget) return;
    const items = () =>
      Array.from(menuRef.current?.querySelectorAll<HTMLElement>('button[role="menuitem"]:not(:disabled)') ?? []);

    const outside = (event: Event) => {
      const target = event.target as Node | null;
      if (!target) return;
      if (menuRef.current?.contains(target)) return;
      // Typing or moving the cursor inside a suggestion field keeps its menu open.
      if (!focusFirst && anchor?.contains(target)) return;
      onDismiss();
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        event.stopPropagation();
        const trigger = returnFocusRef.current;
        onDismiss();
        trigger?.focus();
        return;
      }
      if (event.key === 'Tab') {
        const trigger = returnFocusRef.current;
        onDismiss();
        if (focusFirst && trigger && !event.shiftKey) {
          // Let default Tab advance from the trigger if focus was inside the menu.
          trigger.focus();
        }
        return;
      }
      if (!focusFirst) return;
      const list = items();
      if (list.length === 0) return;
      const current = list.indexOf(document.activeElement as HTMLElement);
      if (event.key === 'ArrowDown') {
        event.preventDefault();
        list[(current + 1 + list.length) % list.length]?.focus();
      } else if (event.key === 'ArrowUp') {
        event.preventDefault();
        list[(current - 1 + list.length) % list.length]?.focus();
      } else if (event.key === 'Home') {
        event.preventDefault();
        list[0]?.focus();
      } else if (event.key === 'End') {
        event.preventDefault();
        list[list.length - 1]?.focus();
      }
    };
    document.addEventListener('pointerdown', outside, true);
    document.addEventListener('keydown', onKeyDown, true);
    return () => {
      document.removeEventListener('pointerdown', outside, true);
      document.removeEventListener('keydown', onKeyDown, true);
    };
  }, [open, portalTarget, anchor, onDismiss, focusFirst]);

  return (
    <>
      <span ref={markerRef} style={{ display: 'none' }} aria-hidden />
      {portalTarget &&
        createPortal(
          <div
            ref={menuRef}
            className="m3-menu"
            role="menu"
            style={{
              top: 0,
              left: 0,
              minWidth: minWidth ? `${minWidth}px` : undefined,
              visibility: 'hidden',
            }}
          >
            {children}
          </div>,
          portalTarget,
        )}
    </>
  );
}

export function MenuItem({
  label,
  onClick,
  disabled,
  leading,
  trailing,
  destructive = false,
  testId,
}: {
  label: string;
  onClick: () => void;
  disabled?: boolean;
  /** A leading icon, such as the check on the chosen sort. */
  leading?: React.ReactNode;
  /** After the label, such as who is at a list's store. */
  trailing?: React.ReactNode;
  /** Throw away: its icon and words in the error color (DESIGN 20.9). */
  destructive?: boolean;
  testId?: string;
}) {
  return (
    <button
      type="button"
      role="menuitem"
      className={`m3-menu__item m3-state ${destructive ? 'm3-menu__item--destructive' : ''}`}
      disabled={disabled}
      data-testid={testId}
      onClick={onClick}
      onPointerDown={ripple}
    >
      {leading}
      {label}
      {trailing}
    </button>
  );
}

/** A divider between groups of menu items. */
export function MenuDivider() {
  return <hr className="m3-menu__divider" />;
}
