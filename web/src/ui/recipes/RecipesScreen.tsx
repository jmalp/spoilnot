import { useMemo, useState } from 'react';
import { map } from 'rxjs';
import { messageId } from '../../core/errors';
import { useObservable, useToday } from '../../core/hooks';
import { plural, str } from '../../core/i18n';
import { useHouseholdSession, useServices } from '../../core/services';
import { retryLoading } from '../../domain/load';
import type { PantryData } from '../../domain/pantry/models';
import { NameKey } from '../../domain/pantry/rules';
import { MealWeek } from '../../domain/plan/week';
import { RecipeBox, type RecipeFilter, type RecipeQuery, type RecipeSort } from '../../domain/recipes/box';
import type { Recipe, RecipeContent } from '../../domain/recipes/models';
import { useFirstDay } from '../plan/components';
import {
  Button,
  Fab,
  Icon,
  IconButton,
  Menu,
  MenuItem,
  Progress,
  SearchField,
  SpoilNotFilterChip,
  useSnackbars,
} from '../kit';
import { EmptyState, LoadError, OfflineBanner, TabScaffold } from '../Scaffold';
import { useBottomCard } from '../BottomCard';
import { SHORTCUTS, shortcutProps } from '../shortcuts';
import { useWide } from '../wide';
import { AddRecipeSheet, PasteRecipeSheet } from './AddRecipeSheets';
import { RecipeCard } from './components';
import '../pantry/pantry.css';
import './recipes.css';

/**
 * The recipe box (DESIGN 5.5) in the 2026-11 look (19.7, 19.12): how many recipes above the title, the round search
 * field, Favorites and tag chips, sort, the cards with the letter in a leaf, and Add recipe (manual entry or pasting
 * recipe text / JSON-LD).
 */
const VIEW_KEY = 'spoilnot.recipesView';
const readViewMode = (): 'grid' | 'list' => {
  try {
    return localStorage.getItem(VIEW_KEY) === 'list' ? 'list' : 'grid';
  } catch {
    return 'grid';
  }
};

export function RecipesScreen({
  onOpenSettings,
  joinRequests,
  query,
  onQueryChange,
  onOpenRecipe,
  onCreateRecipe,
  selectedId = null,
}: {
  onOpenSettings: () => void;
  joinRequests: number;
  /** Kept by the shell, so search and chips survive leaving the tab, as the app's view model keeps them. */
  query: RecipeQuery;
  onQueryChange: (query: RecipeQuery) => void;
  onOpenRecipe: (id: string) => void;
  /** Opens the recipe creation form, optionally prefilled from pasted text or JSON-LD. */
  onCreateRecipe: (prefill?: RecipeContent) => void;
  /** The recipe open beside the list in a wide window (DESIGN 18.9). */
  selectedId?: string | null;
}) {
  const wideWindow = useWide();
  const me = useHouseholdSession();
  const { recipes, recipeService, mealPlan, pantry, clock } = useServices();
  const snackbars = useSnackbars();
  const today = useToday(clock);
  const weekStart = MealWeek.start(today, useFirstDay());
  const box = useObservable(recipes.box$, null);
  const loadFailed = useObservable(recipes.load.failed$, false);
  const pantryData = useObservable<PantryData | null>(
    useMemo(
      () => pantry.observe(me.householdId).pipe(retryLoading<PantryData | null>(undefined, null)),
      [pantry, me.householdId],
    ),
    null,
  );
  const planned = useObservable<ReadonlySet<string>>(
    useMemo(
      () =>
        mealPlan.observe(me.householdId, weekStart, MealWeek.end(weekStart)).pipe(
          map((p) => MealWeek.plannedFrom(p.meals, today)),
          retryLoading(undefined, new Set<string>()),
        ),
      [mealPlan, me.householdId, weekStart, today],
    ),
    new Set(),
  );
  const [addSheet, setAddSheet] = useState<'none' | 'choose' | 'paste'>('none');
  const [viewMode, setViewMode] = useState<'grid' | 'list'>(readViewMode);
  const toggleViewMode = () => {
    setViewMode((prev) => {
      const next = prev === 'grid' ? 'list' : 'grid';
      try {
        localStorage.setItem(VIEW_KEY, next);
      } catch {
        // Ignore storage restrictions.
      }
      return next;
    });
  };
  const actor = { uid: me.user.uid, name: me.displayName };

  const tags = box ? RecipeBox.tags(box.recipes) : [];
  // A tag chip whose last recipe was deleted falls back to All.
  const filter = query.filter;
  const stale = filter.kind === 'tag' && !tags.some((t) => NameKey.of(t) === NameKey.of(filter.tag));
  const shownQuery: RecipeQuery = stale ? { ...query, filter: { kind: 'all' } } : query;
  const stockMatches = useMemo(
    () => (box && pantryData ? RecipeBox.stockMatches(box.recipes, pantryData, today) : undefined),
    [box, pantryData, today],
  );
  const list = box ? RecipeBox.list(box.recipes, shownQuery, stockMatches) : [];
  const toggleFavorite = (recipe: Recipe) =>
    void recipeService
      .setFavorite(me.householdId, actor, recipe, !recipe.favorite)
      .catch((e: unknown) => snackbars.show(str(messageId(e))));
  const usingBottomCard = useBottomCard('recipes', {
    query: query.search,
    onQueryChange: (search) => onQueryChange({ ...query, search }),
    placeholder: str('recipe_search_compact'),
    clearLabel: str('action_clear_search'),
    actionLabel: str('recipe_add'),
    onActionClick: () => setAddSheet('choose'),
    fieldTestId: 'recipe_search',
    actionTestId: 'fab_add_recipe',
    hidden: !box || box.recipes.length === 0,
  });

  return (
    <TabScaffold
      title={str('tab_recipes')}
      // How many recipes the box holds (DESIGN 19.7).
      eyebrow={
        box && box.recipes.length > 0
          ? wideWindow
            ? plural('recipe_eyebrow_count', box.recipes.length, box.recipes.length)
            : str('recipe_eyebrow_saved_import', plural('recipe_eyebrow_count', box.recipes.length, box.recipes.length))
          : undefined
      }
      onOpenSettings={onOpenSettings}
      joinRequests={joinRequests}
      innerScroll
      testId="screen_recipes"
      actions={
        box && box.recipes.length > 0 ? (
          <>
            {wideWindow && (
              <IconButton
                icon={viewMode === 'grid' ? 'round/view_list' : 'round/grid_view'}
                label={str(viewMode === 'grid' ? 'web_recipes_view_list' : 'web_recipes_view_grid')}
                data-testid="recipe_view_toggle"
                onClick={toggleViewMode}
              />
            )}
            <SortMenu sort={query.sort} onSort={(sort) => onQueryChange({ ...query, sort })} />
            {wideWindow && (
              <Button
                icon="round/add"
                className="sn-header-action"
                data-testid="button_add_recipe"
                title={str('web_shortcut_tooltip', str('recipe_add'), SHORTCUTS.add)}
                {...shortcutProps(SHORTCUTS.add, true)}
                onClick={() => setAddSheet('choose')}
              >
                {str('recipe_add')}
              </Button>
            )}
          </>
        ) : undefined
      }
      fab={
        !wideWindow && !usingBottomCard && box && box.recipes.length > 0 ? (
          <Fab
            icon="round/add"
            label={str('recipe_add')}
            data-testid="fab_add_recipe"
            onClick={() => setAddSheet('choose')}
          />
        ) : undefined
      }
    >
      {loadFailed ? <LoadError onRetry={() => recipes.load.retry()} /> : <OfflineBanner offline={!!box?.fromCache} />}
      {box === null ? (
        <div className="sn-centered">{!loadFailed && <Progress />}</div>
      ) : box.recipes.length === 0 ? (
        <EmptyState icon="outlined/menu_book" message={str('web_recipes_empty')}>
          <Button
            primary
            data-testid="button_create_recipe"
            title={wideWindow ? str('web_shortcut_tooltip', str('recipe_add_manual'), SHORTCUTS.add) : undefined}
            {...shortcutProps(SHORTCUTS.add, wideWindow)}
            onClick={() => onCreateRecipe()}
          >
            {str('recipe_add_manual')}
          </Button>
          <Button
            variant="tonal"
            full
            large
            icon="round/content_paste"
            className="t-button-medium"
            data-testid="button_paste_recipe"
            onClick={() => setAddSheet('paste')}
          >
            {str('web_recipe_paste_title')}
          </Button>
        </EmptyState>
      ) : (
        <>
          {/* The page's round search field and the chips on the page (DESIGN 19.10), as on Pantry. */}
          {!usingBottomCard && (
            <div className="sn-pantry-search sn-pantry-search--look">
              <SearchField
                value={query.search}
                onValueChange={(search) => onQueryChange({ ...query, search })}
                placeholder={str('recipe_search')}
                clearLabel={str('action_clear_search')}
                testId="recipe_search"
                title={wideWindow ? str('web_shortcut_tooltip', str('recipe_search'), SHORTCUTS.search) : undefined}
                {...shortcutProps(SHORTCUTS.search, wideWindow)}
              />
            </div>
          )}
          <FilterRow
            selected={shownQuery.filter}
            tags={tags}
            onSelect={(f) => onQueryChange({ ...query, filter: f })}
          />
          {list.length === 0 && <p className="t-body-large sn-recipe-no-matches">{str('recipe_no_matches')}</p>}
          <div
            className={viewMode === 'list' ? 'sn-recipe-list' : 'sn-recipe-grid'}
            data-testid="recipe_grid"
            data-view={viewMode}
          >
            {list.map((recipe) => (
              <RecipeCard
                key={recipe.id}
                recipe={recipe}
                compact={viewMode === 'list'}
                onOpen={() => onOpenRecipe(recipe.id)}
                onToggleFavorite={() => toggleFavorite(recipe)}
                selected={recipe.id === selectedId}
                planned={planned.has(recipe.id)}
                stockMatch={stockMatches?.get(recipe.id) ?? null}
                showExpiring={shownQuery.filter.kind === 'expiring'}
              />
            ))}
          </div>
        </>
      )}
      {addSheet === 'choose' && (
        <AddRecipeSheet
          onManual={() => {
            setAddSheet('none');
            onCreateRecipe();
          }}
          onPaste={() => setAddSheet('paste')}
          onDismiss={() => setAddSheet('none')}
        />
      )}
      {addSheet === 'paste' && (
        <PasteRecipeSheet
          onParsed={(parsed) => {
            setAddSheet('none');
            onCreateRecipe(parsed);
          }}
          onDismiss={() => setAddSheet('none')}
        />
      )}
    </TabScaffold>
  );
}

const sameFilter = (a: RecipeFilter, b: RecipeFilter) =>
  a.kind === b.kind && (a.kind !== 'tag' || (b.kind === 'tag' && a.tag === b.tag));

/**
 * Favorites, then the user's tags (DESIGN 5.5). No All chip (after v1, R16), as on Pantry: everything is the default,
 * and tapping the chosen chip again goes back to it.
 */
function FilterRow({
  selected,
  tags,
  onSelect,
}: {
  selected: RecipeFilter;
  tags: string[];
  onSelect: (filter: RecipeFilter) => void;
}) {
  const chips: [
    RecipeFilter,
    string,
    'round/check_circle' | 'round/warning_amber' | 'round/star_border' | undefined,
  ][] = [
    [{ kind: 'all' }, str('recipe_filter_all'), undefined],
    [{ kind: 'ready' }, str('recipe_filter_ready'), 'round/check_circle'],
    [{ kind: 'expiring' }, str('recipe_filter_expiring'), 'round/warning_amber'],
    [{ kind: 'favorites' }, str('recipe_filter_favorites'), 'round/star_border'],
    ...tags.map((tag): [RecipeFilter, string, undefined] => [{ kind: 'tag', tag }, tag, undefined]),
  ];
  return (
    <div className="sn-filter-row sn-filter-row--look">
      {chips.map(([filter, label, icon]) => (
        <SpoilNotFilterChip
          key={label + filter.kind}
          label={label}
          selected={sameFilter(filter, selected)}
          icon={icon}
          onClick={() =>
            onSelect(filter.kind === 'all' ? { kind: 'all' } : sameFilter(filter, selected) ? { kind: 'all' } : filter)
          }
        />
      ))}
    </div>
  );
}

function SortMenu({ sort, onSort }: { sort: RecipeSort; onSort: (sort: RecipeSort) => void }) {
  const [open, setOpen] = useState(false);
  const options: [RecipeSort, string][] = [
    ['recent', str('recipe_sort_recent')],
    ['aToZ', str('recipe_sort_az')],
  ];
  return (
    <span className="sn-anchor">
      <IconButton icon="round/sort" label={str('recipe_sort')} onClick={() => setOpen(true)} />
      <Menu open={open} onDismiss={() => setOpen(false)}>
        {options.map(([option, label]) => (
          <MenuItem
            key={option}
            label={label}
            leading={
              option === sort ? (
                <Icon name="round/check" label={str('recipe_sort_selected')} />
              ) : (
                <span className="sn-menu-spacer" />
              )
            }
            onClick={() => {
              onSort(option);
              setOpen(false);
            }}
          />
        ))}
      </Menu>
    </span>
  );
}
