// The cases both apps must agree on (after v1, B21). Android's ParityCasesTest reads the same file; a case that
// fails here or there is a difference between the two apps.
import { describe, expect, it } from 'vitest';
import { guessAisle } from './grocery/aisles';
import { parseQuickAdd } from './grocery/service';
import { Amounts } from './pantry/amounts';
import { product } from './pantry/fixtures';
import { NameKey } from './pantry/rules';
import { TEST_WORDS } from './recipes/fixtures';
import { IngredientParser, Scaling } from './recipes/parser';
import { ProductLink } from './recipes/shopping';
import { currentStay, next, NO_STORE, opened, type StoreModeStep } from './grocery/storeMode';
import cases from './parity-cases.json';

const differ = <T>(rows: T[], wrong: (row: T) => string | null) => rows.map(wrong).filter((w) => w !== null);

describe('parity with Android', () => {
  it('name keys and clean names', () => {
    expect(
      differ(cases.nameKey, (c) => {
        const got = [NameKey.of(c.name), NameKey.clean(c.name)];
        return got[0] === c.key && got[1] === c.clean ? null : `${JSON.stringify(c.name)} -> ${JSON.stringify(got)}`;
      }),
    ).toEqual([]);
  });

  it('quick add', () => {
    expect(
      differ(cases.quickAdd, (c) => {
        const p = parseQuickAdd(c.text);
        const same = p.name === c.name && p.quantity === c.quantity && p.unit === c.unit;
        return same ? null : `${JSON.stringify(c.text)} -> ${JSON.stringify(p)}`;
      }),
    ).toEqual([]);
  });

  it('ingredient lines', () => {
    expect(
      differ(cases.ingredient, (c) => {
        const p = IngredientParser.parse(c.raw);
        const same = p.qty === c.qty && p.unit === c.unit && p.name === c.name;
        return same ? null : `${JSON.stringify(c.raw)} -> ${p.qty} ${p.unit} ${p.name}`;
      }),
    ).toEqual([]);
  });

  it('scaled lines', () => {
    expect(
      differ(cases.scale, (c) => {
        const got = Scaling.line(c.raw, c.factor, TEST_WORDS.pinch);
        return got === c.line ? null : `${JSON.stringify(c.raw)} × ${c.factor} -> ${JSON.stringify(got)}`;
      }),
    ).toEqual([]);
  });

  it('ingredient links', () => {
    expect(
      differ(cases.link, (c) => {
        const linked = ProductLink.find(c.line, [product('p', { name: c.product })]) !== null;
        return linked === c.linked ? null : `${c.line} / ${c.product} -> ${linked}`;
      }),
    ).toEqual([]);
  });

  it('aisle guesses', () => {
    expect(
      differ(cases.aisle, (c) => {
        const got = guessAisle(c.name);
        return got === c.aisle ? null : `${c.name} -> ${got}`;
      }),
    ).toEqual([]);
  });

  it('typed amounts', () => {
    expect(
      differ(cases.amountParse, (c) => {
        const got = Amounts.parse(c.text);
        return got === c.value ? null : `${JSON.stringify(c.text)} -> ${got}`;
      }),
    ).toEqual([]);
  });

  it('shown amounts', () => {
    expect(
      differ(cases.amountFormat, (c) => {
        const got = Amounts.format(c.value);
        return got === c.text ? null : `${c.value} -> ${got}`;
      }),
    ).toEqual([]);
  });

  it('store mode', () => {
    // North in meters and seconds from the start.
    const START = Date.parse('2026-12-23T15:00:00Z');
    const at = (seconds: number) => START + seconds * 1000;
    const point = (north = 0) => ({ lat: 37.7749 + ((north / 6_371_000) * 180) / Math.PI, lng: -122.4194 });
    expect(
      differ(cases.storeMode as StoreModeCase[], (c) => {
        const places = c.places.map((p) => ({
          listId: p.id,
          name: p.id,
          location: { ...point(p.north), radiusMeters: p.radius ?? 150 },
          isDefault: p.isDefault ?? false,
          isOpen: p.isOpen ?? false,
          toBuy: p.toBuy ?? 0,
        }));
        const end = c.steps.reduce<StoreModeStep>(
          ({ state, events }, s) => {
            if (s.open !== undefined) return { state: opened(state, at(s.open)), events };
            const fix = { ...point(s.north), accuracyMeters: s.accuracy ?? 20, at: at(s.at!) };
            const step = next(state, fix, places, at(s.now ?? s.at!));
            return { state: step.state, events: [...events, ...step.events] };
          },
          { state: NO_STORE, events: [] },
        );
        const got = JSON.stringify([
          end.events.map((e) => `${e.kind} ${e.listId}`),
          currentStay(end.state)?.listId ?? null,
        ]);
        return got === JSON.stringify([c.events, c.in]) ? null : `${c.name} -> ${got}`;
      }),
    ).toEqual([]);
  });
});

type StoreModeCase = {
  name: string;
  places: {
    id: string;
    north?: number;
    radius?: number;
    isDefault?: boolean;
    isOpen?: boolean;
    toBuy?: number;
  }[];
  steps: { open?: number; north?: number; at?: number; accuracy?: number; now?: number }[];
  events: string[];
  in: string | null;
};
