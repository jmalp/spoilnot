// Automatic expiry adjustment when moving a batch between Fridge and Freezer (AutoExpiry in the app).
import { addDays, type LocalDate } from '../time';
import type { Location, StockBatch } from './models';

export const FREEZE_AUTO_DAYS = 90;
export const THAW_AUTO_DAYS = 3;

export type AutoExpiryAdjustment = 'extendedFreeze' | 'tightenedThaw' | 'unchanged';

export type AutoExpiryResult = { expiryDate: LocalDate | null; adjustment: AutoExpiryAdjustment };

export function autoExpiryForMove(
  batch: Pick<StockBatch, 'location' | 'expiryDate'>,
  target: Location,
  today: LocalDate,
  enabled = true,
): AutoExpiryResult {
  if (!enabled || batch.location === target) {
    return { expiryDate: batch.expiryDate, adjustment: 'unchanged' };
  }
  if (target === 'freezer' && batch.location !== 'freezer') {
    const frozen = addDays(today, FREEZE_AUTO_DAYS);
    const next = batch.expiryDate && batch.expiryDate > frozen ? batch.expiryDate : frozen;
    return {
      expiryDate: next,
      adjustment: next !== batch.expiryDate ? 'extendedFreeze' : 'unchanged',
    };
  }
  if (batch.location === 'freezer' && target === 'fridge') {
    const thawed = addDays(today, THAW_AUTO_DAYS);
    const next = batch.expiryDate && batch.expiryDate < thawed ? batch.expiryDate : thawed;
    return {
      expiryDate: next,
      adjustment: next !== batch.expiryDate ? 'tightenedThaw' : 'unchanged',
    };
  }
  return { expiryDate: batch.expiryDate, adjustment: 'unchanged' };
}
