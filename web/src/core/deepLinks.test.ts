import { describe, expect, it } from 'vitest';
import { DeepLinks, parseSharedGroceryText } from './deepLinks';

describe('DeepLinks', () => {
  it('parses notification and shortcut routes', () => {
    expect(DeepLinks.parse('/pantry?filter=expiring')).toEqual({ tab: 'pantry', filter: 'needsAttention' });
    expect(DeepLinks.parse('/pantry/add')).toEqual({ tab: 'pantry', filter: 'all', openAdd: true });
    expect(DeepLinks.parse('/plan')).toEqual({ tab: 'plan' });
    expect(DeepLinks.parse('/groceries')).toEqual({ tab: 'groceries' });
    expect(DeepLinks.parse('/unknown')).toBeNull();
  });

  it('parses grocery store geofence, checkout, and share-target quick-add links', () => {
    expect(DeepLinks.parse('/groceries?store=costco&inStore=1')).toEqual({
      tab: 'groceries',
      listId: 'costco',
      inStore: true,
      openCheckout: false,
      quickAddItems: [],
    });
    expect(DeepLinks.parse('/groceries?store=costco&checkout=true')).toEqual({
      tab: 'groceries',
      listId: 'costco',
      inStore: false,
      openCheckout: true,
      quickAddItems: [],
    });
    expect(DeepLinks.parse('/groceries?text=-%20Milk%0A2.%20Eggs,%20Cilantro')).toEqual({
      tab: 'groceries',
      listId: null,
      inStore: false,
      openCheckout: false,
      quickAddItems: ['Milk', 'Eggs', 'Cilantro'],
    });
  });

  it('strips bullets, numbering, and URLs from shared grocery text', () => {
    expect(parseSharedGroceryText('• Apples\n1) Bread\nhttps://example.com\n- Oat milk')).toEqual([
      'Apples',
      'Bread',
      'Oat milk',
    ]);
  });
});
