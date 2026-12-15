import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import * as nav from './navigation';
import type { NavState, Route, Tab } from './navigation';

type Navigator = {
  state: NavState;
  selectTab: (tab: Tab) => void;
  showRoot: (tab: Tab) => void;
  navigate: (route: Route) => void;
  replace: (route: Route) => void;
  /** Opens [route] beside a list in a wide window, replacing one of its kind already open (DESIGN 18.9). */
  openInPane: (route: Route) => void;
  /** Settings from the rail: pushed, or back to it if it is already open on this tab (DESIGN 18.9). */
  openSettings: () => void;
  back: () => void;
};

const Context = createContext<Navigator | null>(null);

export function useNav(): Navigator {
  const value = useContext(Context);
  if (!value) throw new Error('useNav outside NavProvider');
  return value;
}

/** The tab a URL path names (`/pantry`), for links from notifications; Home otherwise. */
export function tabFromPath(path: string): Tab {
  return nav.navFromPath(path).tab;
}

type HistoryEntry = { sn: true; idx: number; state: NavState };

function isHistoryEntry(value: unknown): value is HistoryEntry {
  if (!value || typeof value !== 'object') return false;
  const candidate = value as Partial<HistoryEntry>;
  return candidate.sn === true && typeof candidate.idx === 'number' && candidate.state != null;
}

function readInitialEntry(): { idx: number; state: NavState } {
  const existing = isHistoryEntry(history.state) ? history.state : null;
  return existing
    ? { idx: existing.idx, state: existing.state }
    : { idx: 0, state: nav.navFromPath(location.pathname, location.search) };
}

/**
 * Keeps the navigation state and browser history in step: each screen change encodes its sub-route in the URL
 * (so Cmd+R reloads and shared recipe links work) and stores its NavState snapshot in history.state (so both Browser
 * Back and Browser Forward restore the exact screen and tab stack).
 */
export function NavProvider({ children }: { children: ReactNode }) {
  const [initial] = useState(readInitialEntry);
  const [state, setState] = useState<NavState>(initial.state);
  const stateRef = useRef<NavState>(initial.state);
  const idxRef = useRef<number>(initial.idx);
  const historyStack = useRef<Map<number, NavState>>(new Map([[initial.idx, initial.state]]));
  const pendingBacks = useRef(0);

  // Stamp the initial history entry with our NavState while preserving any startup query (e.g. ?filter=expiring).
  useEffect(() => {
    const initial = stateRef.current;
    const targetPath = nav.routeToPath(initial);
    const keepQuery = location.search && !targetPath.includes('?') ? location.search : '';
    const entry: HistoryEntry = { sn: true, idx: idxRef.current, state: initial };
    history.replaceState(entry, '', `${targetPath}${keepQuery}`);
  }, []);

  useEffect(() => {
    const onPop = (event: PopStateEvent) => {
      if (pendingBacks.current > 0) {
        pendingBacks.current--;
        return;
      }
      const entry = isHistoryEntry(event.state) ? event.state : null;
      if (entry) {
        idxRef.current = entry.idx;
        historyStack.current.set(entry.idx, entry.state);
        stateRef.current = entry.state;
        setState(entry.state);
        return;
      }
      const parsed = nav.navFromPath(location.pathname, location.search);
      stateRef.current = parsed;
      setState(parsed);
    };
    window.addEventListener('popstate', onPop);
    return () => window.removeEventListener('popstate', onPop);
  }, []);

  const commit = useCallback((next: NavState, mode: 'push' | 'replace' | 'back') => {
    if (nav.navEqual(stateRef.current, next)) return;
    const url = nav.routeToPath(next);
    if (mode === 'replace') {
      const entry: HistoryEntry = { sn: true, idx: idxRef.current, state: next };
      historyStack.current.set(idxRef.current, next);
      history.replaceState(entry, '', url);
      stateRef.current = next;
      setState(next);
      return;
    }
    if (mode === 'back') {
      const prevIdx = idxRef.current - 1;
      const prev = historyStack.current.get(prevIdx);
      if (prev && nav.navEqual(prev, next)) {
        idxRef.current = prevIdx;
        stateRef.current = next;
        setState(next);
        pendingBacks.current++;
        history.back();
        return;
      }
    }
    const nextIdx = idxRef.current + 1;
    // Truncate any forward branch in our local mirror, matching browser pushState semantics.
    for (const key of historyStack.current.keys()) {
      if (key >= nextIdx) historyStack.current.delete(key);
    }
    idxRef.current = nextIdx;
    historyStack.current.set(nextIdx, next);
    const entry: HistoryEntry = { sn: true, idx: nextIdx, state: next };
    history.pushState(entry, '', url);
    stateRef.current = next;
    setState(next);
  }, []);

  const selectTab = useCallback((tab: Tab) => commit(nav.selectTab(stateRef.current, tab), 'push'), [commit]);
  const showRoot = useCallback((tab: Tab) => commit(nav.showRoot(stateRef.current, tab), 'push'), [commit]);
  const navigate = useCallback((route: Route) => commit(nav.navigate(stateRef.current, route), 'push'), [commit]);
  const replace = useCallback((route: Route) => commit(nav.replace(stateRef.current, route), 'replace'), [commit]);
  const openInPane = useCallback(
    (route: Route) => {
      const current = stateRef.current;
      const replacing = nav.top(current).name === route.name;
      commit(nav.openInPane(current, route), replacing ? 'replace' : 'push');
    },
    [commit],
  );
  const openSettings = useCallback(() => {
    const current = stateRef.current;
    const next = nav.openSettings(current);
    const shrinking = next.stacks[next.tab].length < current.stacks[current.tab].length;
    commit(next, shrinking ? 'back' : 'push');
  }, [commit]);
  const back = useCallback(() => {
    const next = nav.goBack(stateRef.current);
    if (next) commit(next, 'back');
  }, [commit]);

  const value = useMemo<Navigator>(
    () => ({ state, selectTab, showRoot, navigate, replace, openInPane, openSettings, back }),
    [state, selectTab, showRoot, navigate, replace, openInPane, openSettings, back],
  );
  return <Context.Provider value={value}>{children}</Context.Provider>;
}
