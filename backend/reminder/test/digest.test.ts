import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { afterSend, buildDigest, buildDigestWithMeals, capBytes, cookingFor, DEFAULT_PREFS, MAX_BODY_BYTES, needsAttention, shorten, suggestUseItUp, type DigestRecipe, type Meal, dueAt, nextDigestAt, readPrefs, selectItems, stockWindow, type Batch, type UserDoc } from '../src/digest.ts';

const user = (over: Partial<UserDoc> = {}, prefs: Partial<UserDoc['prefs']> = {}): UserDoc => ({
  uid: 'u1',
  householdId: 'h1',
  timezone: 'America/New_York',
  locale: 'en',
  // This member chose 9 AM; the default is tested on its own.
  prefs: { ...DEFAULT_PREFS, digestMinutes: 9 * 60, ...prefs },
  lastDigestDate: null,
  lastExpiredThrough: null,
  ...over,
});

const batch = (productName: string, expiryDate: string, dateType: Batch['dateType'] = 'use_by', quantity = 1): Batch =>
  ({ productName, expiryDate, dateType, quantity, estimated: false });

/** Food whose date the app estimated (DESIGN 5.2). */
const guess = (productName: string, expiryDate: string): Batch => ({ ...batch(productName, expiryDate), estimated: true });

describe('who is due', () => {
  // 2026-10-12 is EDT (UTC-4): 13:00 UTC is 9:00 local.
  it('is due at or after the chosen time, before 22:00, once per local day', () => {
    assert.equal(dueAt(user(), new Date('2026-10-12T12:59:00Z')), null);
    assert.deepEqual(dueAt(user(), new Date('2026-10-12T13:07:00Z')), { date: '2026-10-12', minutesOfDay: 547 });
    assert.equal(dueAt(user({ lastDigestDate: '2026-10-12' }), new Date('2026-10-12T15:00:00Z')), null);
    assert.equal(dueAt(user(), new Date('2026-10-13T02:00:00Z')), null, '22:00 local is too late');
  });

  it('catches up after missed runs, until 22:00', () => {
    // The 9 AM run never happened; the next one at 4 PM still sends.
    assert.ok(dueAt(user({ lastDigestDate: '2026-10-11' }), new Date('2026-10-12T20:07:00Z')));
  });

  it('respects users on both sides of UTC independently', () => {
    const tokyo = user({ timezone: 'Asia/Tokyo' });
    assert.deepEqual(dueAt(tokyo, new Date('2026-10-12T00:30:00Z')), { date: '2026-10-12', minutesOfDay: 570 });
    // Same instant: 20:30 on 10-11 in New York, where that day's digest already went out.
    assert.equal(dueAt(user({ lastDigestDate: '2026-10-11' }), new Date('2026-10-12T00:30:00Z')), null);
  });

  it('is never due when switched off or without a household', () => {
    assert.equal(dueAt(user({}, { enabled: false }), new Date('2026-10-12T15:00:00Z')), null);
    assert.equal(dueAt(user({ householdId: null }), new Date('2026-10-12T15:00:00Z')), null);
  });

  it('works on the DST change days', () => {
    // 2026-11-01: 9:00 EST is 14:00 UTC; 13:30 UTC is 8:30 EST, not yet due.
    assert.equal(dueAt(user(), new Date('2026-11-01T13:30:00Z')), null);
    assert.ok(dueAt(user(), new Date('2026-11-01T14:07:00Z')));
    // 2026-03-08: 9:00 EDT is 13:00 UTC.
    assert.ok(dueAt(user(), new Date('2026-03-08T13:07:00Z')));
  });

  it('reads prefs with defaults', () => {
    // The same default as NotificationPrefsTest (Android) and notifications.test.ts (web).
    assert.equal(readPrefs(undefined).digestMinutes, 16 * 60);
    assert.deepEqual(readPrefs(undefined), DEFAULT_PREFS);
    assert.deepEqual(readPrefs({ stages: [3, 9, 0], expiredMode: 'bogus' }), { ...DEFAULT_PREFS, stages: [3, 0] });
  });
});

describe('when to read a user next (after v1, B25)', () => {
  const next = (u: UserDoc, now: string) => nextDigestAt(u, new Date(now))?.toISOString() ?? null;

  it('is now while due, and later today before the chosen time', () => {
    assert.equal(next(user(), '2026-10-12T13:07:00Z'), '2026-10-12T13:07:00.000Z');
    assert.equal(next(user(), '2026-10-12T12:59:00Z'), '2026-10-12T13:00:00.000Z');
    assert.equal(next(user({}, { digestMinutes: 21 * 60 }), '2026-10-12T13:07:00Z'), '2026-10-13T01:00:00.000Z');
  });

  it('is tomorrow once today is done or after 22:00', () => {
    assert.equal(next(user({ lastDigestDate: '2026-10-12' }), '2026-10-12T13:07:00Z'), '2026-10-13T13:00:00.000Z');
    assert.equal(next(user({ lastDigestDate: '2026-10-12' }), '2026-10-12T05:00:00Z'), '2026-10-13T13:00:00.000Z');
    // 22:07 in New York: today's chance is gone.
    assert.equal(next(user(), '2026-10-13T02:07:00Z'), '2026-10-13T13:00:00.000Z');
  });

  it('skips a later day already done, after a move west', () => {
    // Done on 10-13 in Tokyo, now in Los Angeles where it is still 10-12, 06:00: today at 9, then 10-14.
    const moved = user({ timezone: 'America/Los_Angeles', lastDigestDate: '2026-10-13' });
    assert.equal(next(moved, '2026-10-12T13:00:00Z'), '2026-10-12T16:00:00.000Z');
    assert.equal(next({ ...moved, lastDigestDate: '2026-10-13' }, '2026-10-13T05:30:00Z'), '2026-10-14T16:00:00.000Z');
  });

  it('crosses daylight saving days at the chosen local time', () => {
    // Done on 10-31 (EDT); the next 9:00 is EST.
    assert.equal(next(user({ lastDigestDate: '2026-10-31' }), '2026-10-31T13:07:00Z'), '2026-11-01T14:00:00.000Z');
    assert.equal(next(user({ lastDigestDate: '2026-03-07' }), '2026-03-07T14:07:00Z'), '2026-03-08T13:00:00.000Z');
  });

  it('is never for reminders off, no household, or a time from 22:00', () => {
    assert.equal(next(user({}, { enabled: false }), '2026-10-12T13:07:00Z'), null);
    assert.equal(next(user({ householdId: null }), '2026-10-12T13:07:00Z'), null);
    assert.equal(next(user({}, { digestMinutes: 22 * 60 }), '2026-10-12T13:07:00Z'), null);
  });

  it('reads odd stored times as dueAt does', () => {
    // Not a number, or before midnight: due from midnight. A fraction rounds up to the next minute.
    assert.equal(next(user({ lastDigestDate: '2026-10-12' }, { digestMinutes: Number.NaN }), '2026-10-12T13:07:00Z'), '2026-10-13T04:00:00.000Z');
    assert.equal(next(user({ lastDigestDate: '2026-10-12' }, { digestMinutes: -30 }), '2026-10-12T13:07:00Z'), '2026-10-13T04:00:00.000Z');
    assert.equal(next(user({}, { digestMinutes: 600.5 }), '2026-10-12T13:07:00Z'), '2026-10-12T14:01:00.000Z');
  });

  it('a missing or unknown time zone is UTC', () => {
    assert.equal(next(user({ timezone: null }), '2026-10-12T08:00:00Z'), '2026-10-12T09:00:00.000Z');
    assert.equal(next(user({ timezone: 'Mars/Olympus' }), '2026-10-12T08:00:00Z'), '2026-10-12T09:00:00.000Z');
  });

  it('is never later than the first time dueAt says due, minute by minute over a week', () => {
    for (const zone of ['America/New_York', 'Europe/Madrid', 'Asia/Tokyo', 'Asia/Kathmandu', 'UTC']) {
      for (const hour of [0, 5, 9, 21]) {
        let u = user({ timezone: zone }, { digestMinutes: hour * 60 + (hour === 0 ? 30 : 0) });
        let planned = nextDigestAt(u, new Date('2026-10-29T00:00:00Z'));
        for (let t = Date.parse('2026-10-29T00:00:00Z'); t < Date.parse('2026-11-04T00:00:00Z'); t += 5 * 60_000) {
          const now = new Date(t);
          const local = dueAt(u, now);
          if (!local) continue;
          assert.ok(planned && planned.getTime() <= t, `${zone} ${hour}: due at ${now.toISOString()}, planned ${planned?.toISOString()}`);
          u = { ...u, ...afterSend(local.date) };
          planned = nextDigestAt(u, now);
        }
      }
    }
  });
});

describe('what is in the digest', () => {
  const today = '2026-10-12';
  const stock = [
    batch('Milk', '2026-10-12'),
    batch('Yogurt', '2026-10-13'),
    batch('Eggs', '2026-10-14'),
    batch('Cheese', '2026-10-15'),
    batch('Ham', '2026-10-16'),
    batch('Soup', '2026-10-10'),
    batch('Bread', '2026-10-11', 'best_before'),
    batch('Gone', '2026-10-13', 'use_by', 0),
  ];

  it('picks stages 3, 2, 1, 0 and expired, skipping empty batches and later dates', () => {
    const items = selectItems(user(), today, stock);
    assert.deepEqual(items.map((i) => [i.name, i.stage]).sort(), [
      ['Bread', 'expired'], ['Cheese', 3], ['Eggs', 2], ['Milk', 0], ['Soup', 'expired'], ['Yogurt', 1],
    ].sort());
  });

  it('starts from the one Needs attention set the apps show (R8): expired or within 3 days, in stock', () => {
    // The same cases as NeedsAttentionTest (Android) and items.test.ts (web).
    const set = needsAttention(today, stock);
    assert.deepEqual(set.map((a) => [a.batch.productName, a.days]).sort(), [
      ['Bread', -1], ['Cheese', 3], ['Eggs', 2], ['Milk', 0], ['Soup', -2], ['Yogurt', 1],
    ].sort());
    // A day later Milk has expired and Ham comes within 3 days.
    assert.deepEqual(needsAttention('2026-10-13', stock).map((a) => a.batch.productName).sort(),
      ['Bread', 'Cheese', 'Eggs', 'Ham', 'Milk', 'Soup', 'Yogurt']);
    // With every stage on and expired reported every day, the digest names exactly the set.
    const everything = user({}, { expiredMode: 'daily' });
    assert.deepEqual(selectItems(everything, today, stock).map((i) => i.name).sort(), set.map((a) => a.batch.productName).sort());
  });

  it('respects a subset of stages', () => {
    const items = selectItems(user({}, { stages: [1] }), today, stock);
    assert.deepEqual(items.map((i) => i.name).sort(), ['Bread', 'Soup', 'Yogurt']);
  });

  it('reports expired items once by default, every day in daily mode, never in never mode', () => {
    const reported = user({ lastExpiredThrough: '2026-10-11' });
    assert.deepEqual(selectItems(reported, today, stock).filter((i) => i.stage === 'expired'), []);
    const daily = user({ lastExpiredThrough: '2026-10-11' }, { expiredMode: 'daily' });
    assert.equal(selectItems(daily, today, stock).filter((i) => i.stage === 'expired').length, 2);
    assert.equal(selectItems(user({}, { expiredMode: 'never' }), today, stock).filter((i) => i.stage === 'expired').length, 0);
    // Something that expired after the last report is still reported once.
    const partly = user({ lastExpiredThrough: '2026-10-10' });
    assert.deepEqual(selectItems(partly, today, stock).filter((i) => i.stage === 'expired').map((i) => i.name), ['Bread']);
  });

  it('records the day and the expired items reported up to yesterday', () => {
    assert.deepEqual(afterSend('2027-01-01'), { lastDigestDate: '2027-01-01', lastExpiredThrough: '2026-12-31' });
  });

  it('loads 14 days back and 3 days ahead of every due member', () => {
    assert.deepEqual(stockWindow(['2026-10-13', '2026-10-12']), { lo: '2026-09-28', hi: '2026-10-16' });
  });
});

describe('digest text', () => {
  const today = '2026-10-12';

  it('one item reads as a sentence', () => {
    assert.equal(buildDigest(selectItems(user(), today, [batch('Milk', '2026-10-13')]))?.title, 'Milk expires tomorrow');
    assert.equal(buildDigest(selectItems(user(), today, [batch('Milk', '2026-10-12')]))?.title, 'Milk expires today');
    assert.equal(buildDigest(selectItems(user(), today, [batch('Milk', '2026-10-15')]))?.title, 'Milk expires in 3 days');
    assert.equal(buildDigest(selectItems(user(), today, [batch('Milk', '2026-10-10')]))?.title, 'Milk has expired. Throw it away');
  });

  it('best-before items use softer wording', () => {
    assert.equal(buildDigest(selectItems(user(), today, [batch('Bread', '2026-10-11', 'best_before')]))?.title, 'Bread is past its best before date');
    assert.equal(buildDigest(selectItems(user(), today, [batch('Rice', '2026-10-13', 'best_before')]))?.title, 'Rice is best before tomorrow');
    const both = buildDigest(selectItems(user(), today, [batch('Bread', '2026-10-11', 'best_before'), batch('Milk', '2026-10-11')]));
    assert.equal(both?.body, 'Throw away: Milk. Past best before: Bread.');
  });

  it('an estimated date that passed asks to check the food, never to throw it away', () => {
    assert.deepEqual(buildDigest(selectItems(user(), today, [guess('Spinach', '2026-10-11')])),
      { title: 'Spinach may have expired. Check it', body: 'Check if still good: Spinach.' });
    assert.deepEqual(
      buildDigest(selectItems(user(), today, [
        batch('Bread', '2026-10-11', 'best_before'), guess('Spinach', '2026-10-11'), batch('Milk', '2026-10-11'), batch('Eggs', '2026-10-13'),
      ])),
      { title: '4 items need attention', body: 'Throw away: Milk. Check if still good: Spinach. Past best before: Bread. Tomorrow: Eggs.' },
    );
    // Before the date the text is the usual one.
    assert.equal(buildDigest(selectItems(user(), today, [guess('Spinach', '2026-10-13')]))?.title, 'Spinach expires tomorrow');
  });

  it('a typed and an estimated date of one product are both named, in any order', () => {
    const stock = [batch('Milk', '2026-10-11'), guess('Milk', '2026-10-10')];
    const expected = { title: 'Milk has expired. Throw it away', body: 'Throw away: Milk. Check if still good: Milk.' };
    assert.deepEqual(buildDigest(selectItems(user(), today, stock)), expected);
    assert.deepEqual(buildDigest(selectItems(user(), today, [...stock].reverse())), expected);
  });

  it('several items: a count, then lines in order with up to three names', () => {
    const digest = buildDigest(selectItems(user(), today, [
      batch('Milk', '2026-10-10'),
      batch('Yogurt', '2026-10-13'),
      batch('Eggs', '2026-10-13'),
      batch('Kale', '2026-10-14'),
      batch('Ham', '2026-10-15'),
      batch('Peas', '2026-10-14'),
      batch('Corn', '2026-10-15'),
    ]));
    assert.equal(digest?.title, '7 items need attention');
    assert.equal(digest?.body, 'Throw away: Milk. Tomorrow: Yogurt, Eggs. In 2 to 3 days: Kale, Ham, Peas +1 more.');
  });

  it('the example from DESIGN 5.4', () => {
    const digest = buildDigest(selectItems(user(), today, [
      batch('Milk', '2026-10-11'), batch('Yogurt', '2026-10-13'), batch('Eggs', '2026-10-13'),
    ]));
    assert.deepEqual(digest, { title: '3 items need attention', body: 'Throw away: Milk. Tomorrow: Yogurt, Eggs.' });
  });

  it('two batches of one product count once', () => {
    const digest = buildDigest(selectItems(user(), today, [batch('Milk', '2026-10-13'), batch('Milk', '2026-10-13')]));
    assert.equal(digest?.title, 'Milk expires tomorrow');
  });

  it('one product with batches in different stages is still one sentence, for its most urgent batch', () => {
    const twoDays = buildDigest(selectItems(user(), today, [batch('Milk', '2026-10-12'), batch('Milk', '2026-10-13')]));
    assert.deepEqual(twoDays, { title: 'Milk expires today', body: 'Today: Milk. Tomorrow: Milk.' });
    const expiredBoth = buildDigest(selectItems(user(), today, [
      batch('Milk', '2026-10-11', 'best_before'), batch('Milk', '2026-10-10'),
    ]));
    assert.equal(expiredBoth?.title, 'Milk has expired. Throw it away');
    const later = buildDigest(selectItems(user(), today, [batch('Milk', '2026-10-15'), batch('Milk', '2026-10-11', 'best_before')]));
    assert.equal(later?.title, 'Milk is past its best before date');
    // Two names are two items, whatever the number of batches.
    const two = buildDigest(selectItems(user(), today, [batch('Milk', '2026-10-12'), batch('Milk', '2026-10-13'), batch('Eggs', '2026-10-13')]));
    assert.equal(two?.title, '2 items need attention');
  });

  it('long names are cut to 80 characters and the body to 1,000 bytes', () => {
    const long = 'Ä'.repeat(5000);
    const one = buildDigest(selectItems(user(), today, [batch(long, '2026-10-13')]))!;
    assert.equal(one.title, `${'Ä'.repeat(79)}… expires tomorrow`);
    const many = buildDigest(selectItems(user(), today, Array.from({ length: 20 }, (_, i) =>
      batch(`${i} ${'é'.repeat(200)}`, `2026-10-${String(10 + (i % 6)).padStart(2, '0')}`))))!;
    assert.ok(new TextEncoder().encode(many.body).length <= MAX_BODY_BYTES);
    assert.ok(many.body.endsWith('…'));
    assert.equal(many.title, '20 items need attention');
    const meals = buildDigestWithMeals([], [{ date: today, slot: 'dinner', position: 0, title: long, cooks: ['u1'], cooked: false }])!;
    assert.equal(meals.title, `You're cooking ${'Ä'.repeat(79)}… for dinner`);
    assert.ok(new TextEncoder().encode(meals.body).length <= MAX_BODY_BYTES);
  });

  it('cuts between characters', () => {
    assert.equal(shorten('Milk'), 'Milk');
    assert.equal(shorten('🥛'.repeat(81)), `${'🥛'.repeat(79)}…`);
    assert.equal(capBytes('short'), 'short');
    const cut = capBytes('🥛'.repeat(300));
    assert.ok(new TextEncoder().encode(cut).length <= MAX_BODY_BYTES);
    assert.equal(cut, `${'🥛'.repeat(249)}…`);
  });

  it('suggests a matching Use it up recipe for usable expiring items only', () => {
    const recipes: DigestRecipe[] = [
      { title: 'Pancakes', ingredients: ['1 cup milk', '2 eggs'], favorite: false },
      { title: 'Omelette', ingredients: ['3 eggs', '1 tbsp butter'], favorite: true },
    ];
    const twoItems = selectItems(user(), today, [batch('Milk', '2026-10-13'), batch('Eggs', '2026-10-13')]);
    assert.equal(suggestUseItUp(twoItems, recipes)?.title, 'Pancakes');
    const oneItem = selectItems(user(), today, [batch('Eggs', '2026-10-13')]);
    assert.equal(suggestUseItUp(oneItem, recipes)?.title, 'Omelette');
    const expiredOnly = selectItems(user(), today, [batch('Milk', '2026-10-10')]);
    assert.equal(suggestUseItUp(expiredOnly, recipes), null);
    const digest = buildDigestWithMeals(twoItems, [], suggestUseItUp(twoItems, recipes));
    assert.equal(digest?.body, 'Tomorrow: Milk, Eggs. Use it up: try Pancakes.');
  });

  it('nothing to report means no digest', () => {
    assert.equal(buildDigest([]), null);
    assert.equal(buildDigest(selectItems(user(), today, [batch('Rice', '2027-01-01')])), null);
  });
});

describe('meals in the digest (after v1, DESIGN 5.9)', () => {
  const today = '2026-10-12';
  const meal = (title: string, slot: Meal['slot'], over: Partial<Meal> = {}): Meal =>
    ({ date: today, slot, position: 0, title, cooks: ['u1'], cooked: false, ...over });

  it('picks today\'s uncooked meals the user cooks, breakfast first', () => {
    const meals = [
      meal('Tacos', 'dinner'),
      meal('Pancakes', 'breakfast'),
      meal('Soup', 'lunch', { cooked: true }),
      meal('Salad', 'lunch', { cooks: ['u2'] }),
      meal('Curry', 'dinner', { date: '2026-10-13' }),
    ];
    const morning = { date: today, minutesOfDay: 9 * 60 };
    assert.deepEqual(cookingFor(user(), morning, meals).map((m) => m.title), ['Pancakes', 'Tacos']);
    assert.deepEqual(cookingFor(user({}, { cooking: false }), morning, meals), []);
  });

  it('leaves out breakfast from 11 AM and lunch from 3 PM, local time; dinner always stays', () => {
    const day: Meal[] = (['breakfast', 'lunch', 'dinner'] as const).map((slot) => (
      { date: today, slot, position: 0, title: slot, cooks: ['u1'], cooked: false }));
    const at = (minutesOfDay: number) => cookingFor(user(), { date: today, minutesOfDay }, day).map((m) => m.slot);
    assert.deepEqual(at(10 * 60 + 59), ['breakfast', 'lunch', 'dinner']);
    assert.deepEqual(at(11 * 60), ['lunch', 'dinner']);
    assert.deepEqual(at(14 * 60 + 59), ['lunch', 'dinner']);
    assert.deepEqual(at(15 * 60), ['dinner']);
    assert.deepEqual(at(21 * 60 + 59), ['dinner']);
  });

  it('adds a line after the food, or makes its own digest', () => {
    const items = selectItems(user(), today, [batch('Milk', '2026-10-13')]);
    assert.deepEqual(buildDigestWithMeals(items, [meal('Tacos', 'dinner')]), {
      title: 'Milk expires tomorrow',
      body: 'Tomorrow: Milk. You\'re cooking: Tacos (dinner).',
      mealsOnly: false,
    });
    assert.deepEqual(buildDigestWithMeals([], [meal('Tacos', 'dinner')]), {
      title: 'You\'re cooking Tacos for dinner', body: 'You\'re cooking: Tacos (dinner).', mealsOnly: true,
    });
    assert.equal(buildDigestWithMeals([], [meal('A', 'lunch'), meal('B', 'dinner')])?.title, 'You\'re cooking 2 meals today');
    assert.equal(buildDigestWithMeals([], []), null);
  });

  it('reads the cooking pref with a default of on', () => {
    assert.equal(readPrefs({}).cooking, true);
    assert.equal(readPrefs({ cooking: false }).cooking, false);
  });
});
