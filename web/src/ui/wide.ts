// The wide layout (DESIGN 18.9): windows at least 840 px wide, Material 3's expanded size, get a navigation rail and
// screens laid out for a computer. Narrower windows, iPhones among them, keep the phone layout unchanged. The width
// is the window's, not the device's: a phone turned sideways stays under it, a narrow browser window on a computer
// shows the phone layout. wide.css holds the same number in its media query (wide.test.ts checks they agree).
import { useSyncExternalStore } from 'react';
import type { Route, Tab } from '../core/navigation';

/** Material 3's expanded window size class starts here. */
export const WIDE_MIN_PX = 840;
export const WIDE_QUERY = `(min-width: ${WIDE_MIN_PX}px)`;

const query = () => (typeof matchMedia === 'function' ? matchMedia(WIDE_QUERY) : null);

function subscribe(onChange: () => void): () => void {
  const list = query();
  list?.addEventListener('change', onChange);
  return () => list?.removeEventListener('change', onChange);
}

const isWide = () => query()?.matches ?? false;

/** Whether the window is wide (DESIGN 18.9), following resizes. */
export function useWide(): boolean {
  return useSyncExternalStore(subscribe, isWide, () => false);
}

/**
 * How the current screen fills a wide window: 'grid' is the Recipes cards across the tabs' column while no recipe is
 * open; 'split' puts the list on the left and the open recipe on the right; 'full' is one screen, as on a phone. Edit
 * and Cook mode, and a recipe opened from another tab, stay full.
 */
export function wideLayout(tab: Tab, route: Route): 'grid' | 'split' | 'full' {
  if (tab !== 'recipes') return 'full';
  return route.name === 'root' ? 'grid' : route.name === 'recipe' ? 'split' : 'full';
}
