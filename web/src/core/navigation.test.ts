// Ported from TabNavigatorTest.
import { describe, expect, it } from 'vitest';
import {
  depth,
  goBack,
  initialNav,
  navEqual,
  navFromPath,
  navigate,
  openInPane,
  openSettings,
  routeToPath,
  selectTab,
  showRoot,
  top,
  type NavState,
} from './navigation';

const recipe = (id: string) => ({ name: 'recipe', id }) as const;
const settings = { name: 'settings' } as const;
const householdSettings = { name: 'householdSettings' } as const;

describe('navigation', () => {
  it('starts on Home showing only its root', () => {
    const s = initialNav();
    expect(s.tab).toBe('home');
    expect(top(s)).toEqual({ name: 'root' });
    expect(depth(s)).toBe(0);
  });

  it('another tab is shown on top of Home', () => {
    const s = selectTab(initialNav(), 'pantry');
    expect(s.tab).toBe('pantry');
    expect(depth(s)).toBe(1);
  });

  it('each tab keeps its own back stack across tab switches', () => {
    let s = navigate(selectTab(initialNav(), 'pantry'), recipe('r1'));
    s = selectTab(s, 'groceries');
    expect(top(s)).toEqual({ name: 'root' });
    s = selectTab(s, 'pantry');
    expect(top(s)).toEqual(recipe('r1'));
  });

  it('reselecting the current tab pops it to its root', () => {
    let s = navigate(navigate(selectTab(initialNav(), 'pantry'), recipe('r1')), recipe('r2'));
    s = selectTab(s, 'pantry');
    expect(s.stacks.pantry).toEqual([{ name: 'root' }]);
  });

  it('back pops within a tab, then returns to Home, then leaves the app', () => {
    let s: NavState | null = navigate(selectTab(initialNav(), 'pantry'), recipe('r1'));
    s = goBack(s)!;
    expect([s.tab, top(s)]).toEqual(['pantry', { name: 'root' }]);
    s = goBack(s)!;
    expect(s.tab).toBe('home');
    expect(goBack(s)).toBeNull();
  });

  it('showRoot switches to a tab and pops it to its root', () => {
    let s = navigate(selectTab(initialNav(), 'pantry'), recipe('r1'));
    s = selectTab(s, 'home');
    s = showRoot(s, 'pantry');
    expect(s.tab).toBe('pantry');
    expect(s.stacks.pantry).toEqual([{ name: 'root' }]);
  });

  it('leaving a tab closes Settings on it but keeps other screens', () => {
    let s = selectTab(initialNav(), 'pantry');
    s = navigate(navigate(navigate(s, recipe('r1')), settings), householdSettings);
    s = navigate(navigate(selectTab(s, 'groceries'), settings), { name: 'about' });
    s = selectTab(s, 'pantry');
    expect(s.stacks.pantry).toEqual([{ name: 'root' }, recipe('r1')]);
    expect(s.stacks.groceries).toEqual([{ name: 'root' }]);
    // Leaving through Back to Home closes it as well.
    s = navigate(s, settings);
    s = goBack(goBack(goBack(s)!)!)!;
    expect(s.tab).toBe('home');
    s = showRoot(navigate(s, settings), 'pantry');
    expect(s.stacks.home).toEqual([{ name: 'root' }]);
  });

  it('openInPane replaces the recipe open beside the list, so Back closes the pane (DESIGN 18.9)', () => {
    let s = selectTab(initialNav(), 'recipes');
    s = openInPane(s, recipe('r1'));
    s = openInPane(s, recipe('r2'));
    expect(s.stacks.recipes).toEqual([{ name: 'root' }, recipe('r2')]);
    s = goBack(s)!;
    expect([s.tab, top(s)]).toEqual(['recipes', { name: 'root' }]);
    // Anything else is pushed as usual.
    s = openInPane(openInPane(s, recipe('r1')), { name: 'recipeEdit', id: 'r1' });
    expect(s.stacks.recipes).toEqual([{ name: 'root' }, recipe('r1'), { name: 'recipeEdit', id: 'r1' }]);
  });

  it("openSettings pushes Settings once: from one of its screens it goes back to it (the rail's button, DESIGN 18.9)", () => {
    let s = openInPane(selectTab(initialNav(), 'recipes'), recipe('r1'));
    s = openSettings(s);
    expect(s.stacks.recipes).toEqual([{ name: 'root' }, recipe('r1'), settings]);
    expect(openSettings(s)).toEqual(s);
    s = openSettings(navigate(s, householdSettings));
    expect(s.stacks.recipes).toEqual([{ name: 'root' }, recipe('r1'), settings]);
  });

  it('encodes and parses sub-route URLs so reloads and shared links restore the screen', () => {
    const cases: [NavState, string][] = [
      [initialNav('pantry'), '/pantry'],
      [navigate(initialNav('home'), { name: 'insights' }), '/insights'],
      [navigate(initialNav('home'), settings), '/settings'],
      [navigate(navigate(initialNav('home'), settings), householdSettings), '/settings/household'],
      [navigate(navigate(initialNav('home'), settings), { name: 'notifications' }), '/settings/notifications'],
      [navigate(navigate(initialNav('home'), settings), { name: 'about' }), '/settings/about'],
      [navigate(initialNav('recipes'), { name: 'recipeCreate' }), '/recipes/new'],
      [navigate(initialNav('recipes'), recipe('r1')), '/recipes/r1'],
      [navigate(navigate(initialNav('recipes'), recipe('r1')), { name: 'recipeEdit', id: 'r1' }), '/recipes/r1/edit'],
      [
        navigate(navigate(initialNav('recipes'), recipe('r1')), { name: 'cookMode', id: 'r1', servings: 6 }),
        '/recipes/r1/cook?servings=6',
      ],
      [
        navigate(navigate(initialNav('recipes'), recipe('r1')), { name: 'cookMode', id: 'r1', servings: null }),
        '/recipes/r1/cook',
      ],
    ];
    for (const [state, path] of cases) {
      expect(routeToPath(state)).toBe(path);
      const [pathname, search] = path.split('?');
      const parsed = navFromPath(pathname!, search ? `?${search}` : '');
      expect(navEqual(parsed, state)).toBe(true);
    }
    expect(navEqual(navFromPath('/unknown'), initialNav('home'))).toBe(true);
  });
});
