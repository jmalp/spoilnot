import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { ExpiryField } from './ItemForm';
import { formatDate } from './labels';

// How a date reads (DESIGN 5.2), as PantryDatesTest in the app: with its day whenever it is this year or within six
// months, so food bought in late December doesn't all read "Jan 2027" (review UI-01); the month and year only for
// dates further off. The date field always shows the full date.
const december21 = '2026-12-21';

afterEach(cleanup);

describe('formatDate', () => {
  it('keeps the day of a date early next year', () => {
    expect(formatDate('2027-01-04', december21)).toBe('Jan 4');
    expect(formatDate('2027-01-21', december21)).toBe('Jan 21');
    expect(formatDate('2027-06-21', december21)).toBe('Jun 21');
  });

  it('shows the month and year of a date in another year more than six months off', () => {
    expect(formatDate('2027-06-22', december21)).toBe('Jun 2027');
    expect(formatDate('2027-08-14', december21)).toBe('Aug 2027');
  });

  it('shows the day of a date this year however far off', () => {
    expect(formatDate('2026-11-20', '2026-01-05')).toBe('Nov 20');
  });
});

describe('ExpiryField', () => {
  const field = (value: string) => render(<ExpiryField value={value} today={december21} onChange={() => {}} />);

  it('is read with its label and its value', () => {
    field('2026-12-24');
    expect(screen.getByRole('button', { name: 'Expiration date Dec 24, 2026 · Expires in 3 days' })).toBeTruthy();
  });

  it('shows a far-off date with its day and year', () => {
    field('2027-08-14');
    expect(screen.getByText('Aug 14, 2027')).toBeTruthy();
  });

  it('shows the full date once when its status is the date', () => {
    field('2027-01-04');
    expect(screen.getByText('Jan 4, 2027')).toBeTruthy();
  });

  it('shows the full date and a status in words', () => {
    field('2026-12-24');
    expect(screen.getByText('Dec 24, 2026 · Expires in 3 days')).toBeTruthy();
  });
});
