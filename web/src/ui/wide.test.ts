import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { act, renderHook } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { WIDE_MIN_PX, WIDE_QUERY, useWide, wideLayout } from './wide';

/** A matchMedia whose answer the test changes, telling listeners as a resized window does. */
function fakeWindow(width: number) {
  const listeners = new Set<() => void>();
  const state = { width };
  vi.stubGlobal('matchMedia', (q: string) => ({
    get matches() {
      expect(q).toBe(WIDE_QUERY);
      return state.width >= WIDE_MIN_PX;
    },
    addEventListener: (_: string, l: () => void) => listeners.add(l),
    removeEventListener: (_: string, l: () => void) => listeners.delete(l),
  }));
  return {
    resize(to: number) {
      state.width = to;
      listeners.forEach((l) => l());
    },
    listeners,
  };
}

describe('wide layout (DESIGN 18.9)', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('starts at 840 px, as the stylesheet does', () => {
    expect(WIDE_MIN_PX).toBe(840);
    // Every rule of the wide layout is in this one query, so nothing in it reaches a narrower window.
    // Inside it, only the mouse-or-touch queries of the rows' hover actions (round 2).
    const css = readFileSync(join('src', 'ui', 'wide.css'), 'utf8').replace(/\/\*[\s\S]*?\*\//g, '');
    const top: string[] = [];
    const nested: string[] = [];
    let depth = 0;
    for (const [i, char] of [...css].entries()) {
      if (char === '{') {
        const media = /@media ([^{;}]+)$/.exec(css.slice(0, i));
        if (media) (depth === 0 ? top : nested).push(media[1]!.trim());
        depth++;
      } else if (char === '}') depth--;
    }
    expect(top.length).toBeGreaterThan(0);
    expect(new Set(top)).toEqual(new Set([WIDE_QUERY]));
    expect(new Set(nested)).toEqual(new Set(['(hover: hover)', '(hover: none)']));
  });

  it('useWide follows the window across the breakpoint', () => {
    const window = fakeWindow(839);
    const { result, unmount } = renderHook(() => useWide());
    expect(result.current).toBe(false);
    act(() => window.resize(840));
    expect(result.current).toBe(true);
    act(() => window.resize(393));
    expect(result.current).toBe(false);
    unmount();
    expect(window.listeners.size).toBe(0);
  });

  it('is narrow where the browser has no matchMedia', () => {
    vi.stubGlobal('matchMedia', undefined);
    const { result } = renderHook(() => useWide());
    expect(result.current).toBe(false);
  });

  it('lays Recipes out as a grid with nothing open, split with a recipe open, and nothing else', () => {
    expect(wideLayout('recipes', { name: 'root' })).toBe('grid');
    expect(wideLayout('recipes', { name: 'recipe', id: 'r1' })).toBe('split');
    expect(wideLayout('recipes', { name: 'recipeEdit', id: 'r1' })).toBe('full');
    expect(wideLayout('recipes', { name: 'cookMode', id: 'r1', servings: null })).toBe('full');
    expect(wideLayout('recipes', { name: 'settings' })).toBe('full');
    expect(wideLayout('plan', { name: 'recipe', id: 'r1' })).toBe('full');
    expect(wideLayout('pantry', { name: 'root' })).toBe('full');
  });
});
