import { useMemo, useState } from 'react';
import { catchError, distinctUntilChanged, firstValueFrom, map, of, switchMap, timeout } from 'rxjs';
import { messageId } from '../../core/errors';
import { useObservable, useToday } from '../../core/hooks';
import { str } from '../../core/i18n';
import { useNav } from '../../core/NavProvider';
import { useHouseholdSession, usePreferences, useServices } from '../../core/services';
import type { GroceryItem, GroceryList } from '../../domain/grocery/models';
import { retryLoading } from '../../domain/load';
import type { PantryData } from '../../domain/pantry/models';
import { NameKey } from '../../domain/pantry/rules';
import type { Recipe } from '../../domain/recipes/models';
import { Scaling } from '../../domain/recipes/parser';
import { ingredientPlaces } from '../../domain/recipes/place';
import { RecipeGrocery } from '../../domain/recipes/service';
import { useSnackbars } from '../kit';
import { recipeWords } from './words';

type DefaultList = { list: GroceryList; items: GroceryItem[] };

/**
 * Where each of [recipe]'s ingredients is (DESIGN 20.12), from the pantry and the default grocery list, both read
 * while this is on screen (DESIGN 9.1), and adding one of them to the list with Undo.
 */
export function useIngredientPlaces(recipe: Recipe | null, servings: number | null) {
  const nav = useNav();
  const me = useHouseholdSession();
  const { recipeService, pantry, grocery, clock } = useServices();
  const prefs = usePreferences();
  const snackbars = useSnackbars();
  const today = useToday(clock);
  const hid = me.householdId;
  const actor = useMemo(() => ({ uid: me.user.uid, name: me.displayName }), [me]);
  const pantryData = useObservable<PantryData | null>(
    useMemo(() => pantry.observe(hid).pipe(retryLoading<PantryData | null>(undefined, null)), [pantry, hid]),
    null,
  );
  const defaultList = useObservable<DefaultList | null>(
    useMemo(
      () =>
        grocery.observeLists(hid).pipe(
          map((lists) => lists.find((l) => l.isDefault) ?? lists[0] ?? null),
          distinctUntilChanged((a, b) => a?.id === b?.id && a?.name === b?.name),
          switchMap((list) =>
            list === null ? of(null) : grocery.observeItems(hid, list.id).pipe(map((items) => ({ list, items }))),
          ),
          retryLoading<DefaultList | null>(undefined, null),
        ),
      [grocery, hid],
    ),
    null,
  );
  // The list an ingredient went to on this visit when it is not the default one (Smart Store Routing).
  const [addedStores, setAddedStores] = useState<ReadonlyMap<number, string>>(new Map());
  const places = useMemo(
    () =>
      recipe && pantryData
        ? ingredientPlaces(recipe, pantryData, defaultList?.items ?? [], recipeWords(), today)
        : null,
    [recipe, pantryData, defaultList, today],
  );

  const addSingle = async (r: Recipe, index: number) => {
    if (!pantryData) return;
    try {
      const lists = await firstValueFrom(
        grocery.observeLists(hid).pipe(
          timeout(2_000),
          catchError(() => of([] as GroceryList[])),
        ),
      );
      const factor = Scaling.factor(r.content.servings, servings);
      const candidate = RecipeGrocery.candidates(r, pantryData, [], recipeWords(), factor, today)[index];
      if (!candidate) return;
      const product = pantryData.products.find((p) => p.nameKey === NameKey.of(candidate.name));
      const preferred =
        prefs.autoRouteStore && product?.preferredListId
          ? lists.find((l) => l.id === product.preferredListId)
          : undefined;
      const list = preferred ?? lists.find((l) => l.isDefault) ?? lists[0];
      if (!list) return;
      const added = await recipeService.addSingleIngredient(hid, actor, list.id, r, candidate, pantryData, list.name);
      if (!added) return;
      const [itemName, undo] = added;
      const elsewhere = list.id !== defaultList?.list.id;
      if (elsewhere) setAddedStores((prev) => new Map(prev).set(index, list.name));
      snackbars.showUndo(
        str('recipe_added_ingredient_to_list', itemName, list.name),
        () => {
          setAddedStores((prev) => new Map([...prev].filter(([i]) => i !== index)));
          void recipeService.undo(hid, actor, undo);
        },
        { label: str('web_action_view_list'), run: () => nav.showRoot('groceries') },
      );
    } catch (e: unknown) {
      snackbars.show(str(messageId(e)));
    }
  };

  return {
    places,
    listName: defaultList?.list.name ?? null,
    addedStores,
    onAddSingle: (index: number) => {
      if (recipe) void addSingle(recipe, index);
    },
  };
}
