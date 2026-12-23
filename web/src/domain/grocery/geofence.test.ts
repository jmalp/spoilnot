import { describe, expect, it } from 'vitest';
import { distanceMeters, parseSharedGroceryText } from './geofence';

describe('StoreGeofence', () => {
  it('computes accurate Haversine distance', () => {
    expect(distanceMeters(37.7749, -122.4194, 37.7749, -122.4194)).toBeLessThan(0.01);
    const d = distanceMeters(37.7749, -122.4194, 37.7758, -122.4194);
    expect(d).toBeGreaterThan(90);
    expect(d).toBeLessThan(110);
  });

  it('parses shared plain-text grocery lists and skips URLs', () => {
    expect(parseSharedGroceryText('https://example.com/recipe')).toEqual([]);
    expect(parseSharedGroceryText('- 2 lb chicken\n• oat milk, cilantro')).toEqual([
      '2 lb chicken',
      'oat milk',
      'cilantro',
    ]);
    expect(parseSharedGroceryText('1,5 kg flour, eggs')).toEqual(['1,5 kg flour', 'eggs']);
  });
});
