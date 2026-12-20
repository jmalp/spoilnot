// Where a notification tap or OS share/deep-link lands (DESIGN 10.2), ported from DeepLink.parse.
import type { PantryFilter } from '../domain/pantry/items';

export type DeepLink =
  | { tab: 'pantry'; filter: PantryFilter; openAdd?: boolean }
  | { tab: 'plan' }
  | {
      tab: 'groceries';
      listId?: string | null;
      inStore?: boolean;
      openCheckout?: boolean;
      quickAddItems?: string[];
    };

/** Splits shared plain text ("milk, eggs\ncilantro") into up to 20 cleaned grocery item lines. */
export function parseSharedGroceryText(raw: string | null | undefined): string[] {
  if (!raw) return [];
  const trimmed = raw.trim();
  if (!trimmed) return [];
  return trimmed
    .split(/[\r\n,;]+/)
    .map((line) =>
      line
        .replace(/^\s*[-*•]\s*/, '')
        .replace(/^\s*\d+[.)]\s*/, '')
        .trim(),
    )
    .filter((line) => line.length > 0 && !/^https?:\/\//i.test(line))
    .slice(0, 20);
}

export const DeepLinks = {
  /**
   * A digest about food: the Pantry tab filtered to Needs attention. The path keeps its old name, so the released web
   * app, which opens Expiring soon, still understands it (after v1, R8).
   */
  PANTRY_EXPIRING: '/pantry?filter=expiring',
  PANTRY_ADD: '/pantry/add',
  /** A digest with only today's meals: the Plan tab. */
  PLAN: '/plan',
  GROCERIES: '/groceries',

  parse(route: string | null | undefined): DeepLink | null {
    if (!route) return null;
    if (route === DeepLinks.PANTRY_EXPIRING) return { tab: 'pantry', filter: 'needsAttention' };
    if (route === DeepLinks.PANTRY_ADD) return { tab: 'pantry', filter: 'all', openAdd: true };
    if (route === DeepLinks.PLAN) return { tab: 'plan' };
    if (route === DeepLinks.GROCERIES) return { tab: 'groceries' };
    if (route.startsWith(`${DeepLinks.GROCERIES}?`)) {
      const params = new URLSearchParams(route.slice(DeepLinks.GROCERIES.length + 1));
      const store = params.get('store')?.trim() || null;
      const inStore = params.get('inStore') === '1' || params.get('inStore')?.toLowerCase() === 'true';
      const openCheckout = params.get('checkout') === '1' || params.get('checkout')?.toLowerCase() === 'true';
      const addRaw = params.get('add') || params.get('text') || params.get('title');
      const quickAddItems = parseSharedGroceryText(addRaw);
      return { tab: 'groceries', listId: store, inStore, openCheckout, quickAddItems };
    }
    return null;
  },
};

/** The message the service worker sends an open window when a notification is tapped. */
export const OPEN_ROUTE_MESSAGE = 'spoilnot.openRoute';
