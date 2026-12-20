import { describe, expect, it } from 'vitest';
import type { GroceryList } from './models';
import { distanceMeters, matchingStore, parseSharedGroceryText } from './geofence';

const costco: GroceryList = {
  id: 'costco',
  name: 'Costco',
  isDefault: false,
  aisleOrder: [],
  storeLocation: {
    address: '1240 Market Way',
    lat: 37.7749,
    lng: -122.4194,
    radiusMeters: 120,
    autoInStore: true,
    exitUnpack: true,
  },
};

const tj: GroceryList = {
  id: 'tj',
  name: "Trader Joe's",
  isDefault: false,
  aisleOrder: [],
  storeLocation: {
    address: '480 Oak Ave',
    lat: 37.7812,
    lng: -122.411,
    radiusMeters: 100,
    autoInStore: true,
    exitUnpack: true,
  },
};

describe('StoreGeofence', () => {
  it('computes accurate Haversine distance', () => {
    expect(distanceMeters(37.7749, -122.4194, 37.7749, -122.4194)).toBeLessThan(0.01);
    const d = distanceMeters(37.7749, -122.4194, 37.7758, -122.4194);
    expect(d).toBeGreaterThan(90);
    expect(d).toBeLessThan(110);
  });

  it('matches armed store inside radius only when items remain', () => {
    const counts = new Map([
      ['costco', 2],
      ['tj', 0],
    ]);
    expect(matchingStore(37.775, -122.4194, [costco, tj], counts)?.id).toBe('costco');
    expect(matchingStore(37.7812, -122.411, [costco, tj], counts)).toBeNull();
    expect(matchingStore(37.7, -122.4, [costco, tj], counts)).toBeNull();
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
