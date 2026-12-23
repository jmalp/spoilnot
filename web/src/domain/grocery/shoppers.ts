// Who in the household is shopping where (DESIGN 20.16), ported from Shoppers.kt.
import { combineLatest, distinctUntilChanged, map, timer, type Observable } from 'rxjs';
import { deepEqual } from '../../core/deepEqual';
import type { Member } from '../household';
import type { Clock } from '../time';
import { storeNameOr, type GroceryList } from './models';
import type { StoreStay } from './storeMode';

/** Who is at the store of the list [listId] now; [others] are the other members' names, in order. */
export type StoreVisitors = { listId: string; storeName: string; you: boolean; others: string[] };

/** A phone looks at its location only while the app is open, so an older visit is probably over. */
const HIDE_AFTER = 2 * 60 * 60_000;

/** One entry per store, yours first. Your own comes from [stay], this phone's store mode, not from the data. */
export function shoppersAt(
  members: readonly Member[],
  lists: readonly GroceryList[],
  myUid: string,
  stay: StoreStay | null,
  now: number,
): StoreVisitors[] {
  const byName = (a: string, b: string) => a.localeCompare(b, undefined, { sensitivity: 'base' });
  return lists
    .map((list) => ({
      listId: list.id,
      storeName: list.storeLocation ? storeNameOr(list.storeLocation, list.name) : list.name,
      you: stay?.listId === list.id,
      others: members
        .filter((m) => m.uid !== myUid && m.atStore?.listId === list.id)
        .filter((m) => now - m.atStore!.since.getTime() < HIDE_AFTER)
        .map((m) => m.displayName)
        .sort(byName),
    }))
    .filter((at) => at.you || at.others.length > 0)
    .sort((a, b) => Number(b.you) - Number(a.you) || byName(a.storeName, b.storeName));
}

/** [shoppersAt], kept current: a visit also ends by getting old. */
export function watchShoppers(
  members$: Observable<Member[]>,
  lists$: Observable<GroceryList[]>,
  myUid: string,
  stay$: Observable<StoreStay | null>,
  clock: Clock,
): Observable<StoreVisitors[]> {
  return combineLatest([members$, lists$, stay$, timer(0, 60_000)]).pipe(
    map(([members, lists, stay]) => shoppersAt(members, lists, myUid, stay, clock.now())),
    distinctUntilChanged(deepEqual),
  );
}
