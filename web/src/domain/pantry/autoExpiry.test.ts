import { describe, expect, it } from 'vitest';
import { autoExpiryForMove } from './autoExpiry';

const TODAY = '2026-12-20';

describe('autoExpiryForMove', () => {
  it('extends short expiry to +90 days when moving to freezer', () => {
    const res = autoExpiryForMove({ location: 'fridge', expiryDate: '2026-12-22' }, 'freezer', TODAY);
    expect(res).toEqual({ expiryDate: '2027-03-20', adjustment: 'extendedFreeze' });
  });

  it('keeps expiry already longer than +90 days when freezing', () => {
    const res = autoExpiryForMove({ location: 'fridge', expiryDate: '2027-06-01' }, 'freezer', TODAY);
    expect(res).toEqual({ expiryDate: '2027-06-01', adjustment: 'unchanged' });
  });

  it('tightens expiry to +3 days when thawing from freezer to fridge', () => {
    const res = autoExpiryForMove({ location: 'freezer', expiryDate: '2027-02-01' }, 'fridge', TODAY);
    expect(res).toEqual({ expiryDate: '2026-12-23', adjustment: 'tightenedThaw' });
  });

  it('leaves expiry unchanged when disabled', () => {
    const res = autoExpiryForMove({ location: 'freezer', expiryDate: '2027-02-01' }, 'fridge', TODAY, false);
    expect(res).toEqual({ expiryDate: '2027-02-01', adjustment: 'unchanged' });
  });
});
