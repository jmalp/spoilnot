// The app's navigation (DESIGN 6.2), ported from TabNavigator: five tabs, each with its own back stack. Back pops
// within a tab, then returns to Home, then leaves the app. Pure functions over an immutable state, for React.

export const TABS = ['home', 'pantry', 'plan', 'recipes', 'groceries'] as const;
export type Tab = (typeof TABS)[number];
export const START: Tab = 'home';

/** A screen. Each tab's stack starts with its root; pushed screens are added as milestones need them. */
export type Route =
  | { name: 'root' }
  | { name: 'settings' }
  | { name: 'householdSettings' }
  | { name: 'about' }
  | { name: 'notifications' }
  | { name: 'insights' }
  | { name: 'recipe'; id: string }
  | { name: 'recipeCreate' }
  | { name: 'recipeEdit'; id: string }
  | { name: 'cookMode'; id: string; servings: number | null };

export type NavState = { tab: Tab; stacks: Record<Tab, Route[]> };

/** Screens that close when their tab is left, like Settings and its screens in the app. */
export const closesOnLeave = (route: Route) =>
  route.name === 'settings' ||
  route.name === 'householdSettings' ||
  route.name === 'about' ||
  route.name === 'notifications';

export function initialNav(tab: Tab = START): NavState {
  const stacks = Object.fromEntries(TABS.map((t) => [t, [{ name: 'root' }]])) as Record<Tab, Route[]>;
  return { tab, stacks };
}

/** The current screen. */
export function top(state: NavState): Route {
  const stack = state.stacks[state.tab];
  return stack[stack.length - 1]!;
}

/** How many Back presses lead out of the app: the stack above the root, plus one for a tab other than Home. */
export function depth(state: NavState): number {
  return state.stacks[state.tab].length - 1 + (state.tab === START ? 0 : 1);
}

function withStack(state: NavState, tab: Tab, stack: Route[]): NavState {
  return { ...state, stacks: { ...state.stacks, [tab]: stack } };
}

function leave(state: NavState, tab: Tab): NavState {
  const stack = [...state.stacks[tab]];
  while (stack.length > 1 && closesOnLeave(stack[stack.length - 1]!)) stack.pop();
  return withStack(state, tab, stack);
}

const rootOnly = (state: NavState, tab: Tab) => withStack(state, tab, state.stacks[tab].slice(0, 1));

/** Selecting the current tab again pops it to its root; selecting another tab restores its stack. */
export function selectTab(state: NavState, tab: Tab): NavState {
  if (tab === state.tab) return rootOnly(state, tab);
  return { ...leave(state, state.tab), tab };
}

/** Shows [tab] at its root, for example when a notification opens the filtered Pantry list. */
export function showRoot(state: NavState, tab: Tab): NavState {
  const popped = rootOnly(state, tab);
  return tab === state.tab ? popped : { ...leave(popped, state.tab), tab };
}

export function navigate(state: NavState, route: Route): NavState {
  return withStack(state, state.tab, [...state.stacks[state.tab], route]);
}

/** Replaces the current screen. */
export function replace(state: NavState, route: Route): NavState {
  const stack = state.stacks[state.tab];
  return withStack(state, state.tab, [...(stack.length > 1 ? stack.slice(0, -1) : stack), route]);
}

/**
 * Opens [route] in the detail pane of a wide window (DESIGN 18.9): another recipe replaces the one open beside the
 * list, so Back closes the pane instead of stepping through every recipe looked at.
 */
export function openInPane(state: NavState, route: Route): NavState {
  return top(state).name === route.name ? replace(state, route) : navigate(state, route);
}

/**
 * Opens Settings from the rail in a wide window (DESIGN 18.9), where its button stays on screen: on top of the current
 * tab, or back to it when Settings or one of its screens is already open there, so it never stacks twice.
 */
export function openSettings(state: NavState): NavState {
  const stack = state.stacks[state.tab];
  const at = stack.findIndex((r) => r.name === 'settings');
  return at < 0 ? navigate(state, { name: 'settings' }) : withStack(state, state.tab, stack.slice(0, at + 1));
}

/** Null when there is nothing left to pop, so the browser should handle Back. */
export function goBack(state: NavState): NavState | null {
  const stack = state.stacks[state.tab];
  if (stack.length > 1) return withStack(state, state.tab, stack.slice(0, -1));
  if (state.tab !== START) return { ...leave(state, state.tab), tab: START };
  return null;
}

/** Structural equality for two navigation states (used to avoid redundant history pushes and match back entries). */
export function navEqual(a: NavState, b: NavState): boolean {
  if (a.tab !== b.tab) return false;
  for (const tab of TABS) {
    const sa = a.stacks[tab];
    const sb = b.stacks[tab];
    if (sa.length !== sb.length) return false;
    for (let i = 0; i < sa.length; i++) {
      const ra = sa[i]!;
      const rb = sb[i]!;
      if (ra.name !== rb.name) return false;
      if ('id' in ra && 'id' in rb && ra.id !== rb.id) return false;
      if (ra.name === 'cookMode' && rb.name === 'cookMode' && ra.servings !== rb.servings) return false;
    }
  }
  return true;
}

/** Encodes the top screen of [state] as a shareable, reload-safe URL path (plus query for cook-mode servings). */
export function routeToPath(state: NavState): string {
  const route = top(state);
  switch (route.name) {
    case 'root':
      return `/${state.tab}`;
    case 'settings':
      return '/settings';
    case 'householdSettings':
      return '/settings/household';
    case 'notifications':
      return '/settings/notifications';
    case 'about':
      return '/settings/about';
    case 'insights':
      return '/insights';
    case 'recipe':
      return `/recipes/${encodeURIComponent(route.id)}`;
    case 'recipeCreate':
      return '/recipes/new';
    case 'recipeEdit':
      return `/recipes/${encodeURIComponent(route.id)}/edit`;
    case 'cookMode': {
      const base = `/recipes/${encodeURIComponent(route.id)}/cook`;
      return route.servings !== null ? `${base}?servings=${route.servings}` : base;
    }
  }
}

/** Parses a URL path (and optional search string) into an initial navigation state so reloads and links preserve the screen. */
export function navFromPath(pathname: string, search = ''): NavState {
  const parts = pathname.split('/').filter(Boolean);
  const first = parts[0] ?? '';
  if (first === 'settings') {
    const base = navigate(initialNav(START), { name: 'settings' });
    if (parts[1] === 'household') return navigate(base, { name: 'householdSettings' });
    if (parts[1] === 'notifications') return navigate(base, { name: 'notifications' });
    if (parts[1] === 'about') return navigate(base, { name: 'about' });
    return base;
  }
  if (first === 'insights') return navigate(initialNav(START), { name: 'insights' });
  if (first === 'recipes' && parts[1]) {
    if (parts[1] === 'new') return navigate(initialNav('recipes'), { name: 'recipeCreate' });
    let id = parts[1];
    try {
      id = decodeURIComponent(parts[1]);
    } catch {
      // Keep raw segment if percent-encoding is malformed.
    }
    const base = navigate(initialNav('recipes'), { name: 'recipe', id });
    if (parts[2] === 'edit') return navigate(base, { name: 'recipeEdit', id });
    if (parts[2] === 'cook') {
      const raw = new URLSearchParams(search).get('servings');
      const parsed = raw !== null && /^\d+$/.test(raw) ? Number(raw) : null;
      const servings = parsed !== null && parsed >= 1 && parsed <= 1000 ? parsed : null;
      return navigate(base, { name: 'cookMode', id, servings });
    }
    return base;
  }
  if ((TABS as readonly string[]).includes(first)) return initialNav(first as Tab);
  return initialNav(START);
}
