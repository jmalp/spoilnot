import { describe, expect, it } from 'vitest';
import { SCHEMES, THEME_IDS } from './tokens.generated';
import { applyTheme, isThemeId, themeVariables } from './theme';

describe('theme', () => {
  it('has the Android themes in Settings order, each with every role in light and dark', () => {
    expect(THEME_IDS).toEqual([
      'spoilnot',
      'fiery',
      'summer_fun',
      'enchanted_forest',
      'watermelon_sorbet',
      'contrast_pop',
    ]);
    const roles = Object.keys(SCHEMES.spoilnot.light).sort();
    expect(roles).toHaveLength(36);
    for (const id of THEME_IDS) {
      expect(Object.keys(SCHEMES[id].light).sort()).toEqual(roles);
      expect(Object.keys(SCHEMES[id].dark).sort()).toEqual(roles);
    }
  });

  it('exposes Material 3 roles and status colors as CSS variables', () => {
    const vars = themeVariables('spoilnot', false);
    expect(vars['--md-sys-color-primary']).toBe('#226a4c');
    expect(vars['--md-sys-color-surface-container-highest']).toBe('#dee4de');
    expect(vars['--sn-status-no-date']).toBe('#404943');
    applyTheme('spoilnot', true);
    expect(document.documentElement.style.getPropertyValue('--md-sys-color-primary')).toBe('#8ed5b0');
    expect(document.documentElement.dataset.mode).toBe('dark');
    expect(isThemeId('wallpaper')).toBe(false);
  });

  it('sets the page and row surfaces from different roles in light and dark (DESIGN 19.2)', () => {
    const light = themeVariables('spoilnot', false);
    expect(light['--sn-surface-page']).toBe(light['--md-sys-color-surface-container-low']);
    expect(light['--sn-surface-row']).toBe(light['--md-sys-color-surface-container-lowest']);
    expect(light['--sn-surface-tile']).toBe(light['--md-sys-color-surface-container']);
    const dark = themeVariables('spoilnot', true);
    expect(dark['--sn-surface-page']).toBe(dark['--md-sys-color-surface']);
    expect(dark['--sn-surface-row']).toBe(dark['--md-sys-color-surface-container']);
    expect(dark['--sn-surface-nested-row']).toBe(dark['--md-sys-color-surface-container-low']);
    expect(dark['--sn-surface-field']).toBe(dark['--md-sys-color-surface-container-high']);
    expect(light['--sn-surface-dialog-row']).toBe(light['--md-sys-color-surface-container-lowest']);
    expect(dark['--sn-surface-dialog-row']).toBe(dark['--md-sys-color-surface-container-highest']);
  });

  const luminance = (hex: string) => {
    const channel = (i: number) => {
      const c = parseInt(hex.slice(i, i + 2), 16) / 255;
      return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
    };
    return 0.2126 * channel(1) + 0.7152 * channel(3) + 0.0722 * channel(5);
  };
  const contrast = (a: string, b: string) => {
    const [high, low] = [luminance(a), luminance(b)].sort((x, y) => y - x) as [number, number];
    return (high + 0.05) / (low + 0.05);
  };
  const cases = THEME_IDS.flatMap((id) =>
    [false, true].map((dark) => ({ name: `${id} ${dark ? 'dark' : 'light'}`, vars: themeVariables(id, dark) })),
  );
  /** A theme's color by its name without the prefix: a role ('on-surface') or a surface ('row'). */
  const color = (vars: Record<string, string>, name: string) => {
    const value = vars[`--md-sys-color-${name}`] ?? vars[`--sn-surface-${name}`];
    expect(value, name).toBeDefined();
    return value!;
  };

  it('keeps rows lighter than the page, fields than a sheet and choices than a dialog, in every theme', () => {
    for (const id of THEME_IDS) {
      for (const dark of [false, true]) {
        const vars = themeVariables(id, dark);
        const name = `${id} ${dark ? 'dark' : 'light'}`;
        expect(luminance(vars['--sn-surface-row']!), name).toBeGreaterThan(luminance(vars['--sn-surface-page']!));
        // Fields stand off a sheet, and a dialog's choices off the dialog (step 3).
        expect(luminance(vars['--sn-surface-field']!), name).toBeGreaterThan(
          luminance(vars['--md-sys-color-surface-container-low']!),
        );
        expect(luminance(vars['--sn-surface-dialog-row']!), name).toBeGreaterThan(
          luminance(vars['--md-sys-color-surface-container-high']!),
        );
      }
    }
  });

  // Without their outlines, only the color tells a field or a chip from what is under it (DESIGN 20.3).
  it('keeps a field or chip apart from the row, sheet or dialog it is on, in every theme', () => {
    const pairs: [piece: string, under: string][] = [
      ['inset', 'row'],
      ['field', 'surface-container-low'],
      ['dialog-row', 'surface-container-high'],
    ];
    const failures = cases.flatMap(({ name, vars }) =>
      pairs.flatMap(([piece, under]) => {
        const ratio = contrast(color(vars, piece), color(vars, under));
        return ratio > 1.05 ? [] : [`${name}: ${piece} on ${under} is ${ratio.toFixed(2)}`];
      }),
    );
    expect(failures).toEqual([]);
  });

  it("keeps the redesign's words readable on their containers, in every theme (DESIGN 20.4)", () => {
    const pairs: [text: string, under: string][] = [
      // A selected row, whose status words take the line's color, and the stepper's buttons and person button.
      ['on-surface', 'secondary-container'],
      ['on-surface-variant', 'secondary-container'],
      ['on-secondary-container', 'secondary-container'],
      // A chosen filter or connected button, a filter that isn't chosen, the FAB.
      ['on-primary', 'primary'],
      ['on-surface-variant', 'row'],
      ['on-primary-container', 'primary-container'],
      ['on-tertiary-container', 'tertiary-container'],
      // The offline notice, a menu and a pushed screen's bar, the snackbar and its Undo.
      ['on-surface', 'surface-container-highest'],
      ['on-surface', 'surface-container'],
      ['primary', 'surface-container'],
      ['inverse-on-surface', 'inverse-surface'],
      ['inverse-primary', 'inverse-surface'],
      // A field's label inside the box, focused or wrong, and a destructive text button.
      ['on-surface-variant', 'field'],
      ['primary', 'field'],
      ['error', 'field'],
      ['error', 'row'],
      ['on-surface', 'inset'],
      ['on-surface-variant', 'inset'],
      ['primary', 'inset'],
      ['on-surface', 'dialog-row'],
      ['on-surface-variant', 'dialog-row'],
    ];
    const failures = cases.flatMap(({ name, vars }) =>
      pairs.flatMap(([text, under]) => {
        const ratio = contrast(color(vars, text), color(vars, under));
        return ratio >= 4.5 ? [] : [`${name}: ${text} on ${under} is ${ratio.toFixed(2)}`];
      }),
    );
    expect(failures).toEqual([]);
  });
});
