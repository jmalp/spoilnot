import { str } from '../../core/i18n';
import type { Member } from '../../domain/household';
import type { PantryData, StockBatch } from '../../domain/pantry/models';
import type { PlannedMeal } from '../../domain/plan/models';
import type { ThawHint } from '../../domain/plan/thaw';
import { RecipeBox } from '../../domain/recipes/box';
import { UseItUp } from '../../domain/recipes/cooking';
import type { Recipe } from '../../domain/recipes/models';
import type { LocalDate } from '../../domain/time';
import { Button, Icon, ListGroup } from '../kit';
import { cookNames, slotLabel } from '../plan/components';
import { durationText } from '../recipes/components';
import type { HomeNavigation } from './HomeScreen';
import { ColorCard } from './pieces';

/**
 * Tonight (DESIGN 5.9, 20.8): today's dinner, or its last other meal, with who cooks, Cook now and View recipe. With
 * nothing planned it offers to plan. What to thaw for tomorrow is here too, and in a wide window the day's other meals.
 */
export function TonightCard({
  wide,
  meals,
  recipes,
  pantry,
  today,
  thawHints,
  members,
  myUid,
  navigation,
  onMoveToFridge,
}: {
  wide: boolean;
  meals: PlannedMeal[];
  recipes: Recipe[];
  pantry: PantryData | null;
  today: LocalDate;
  thawHints: ThawHint[];
  members: Member[];
  myUid: string;
  navigation: HomeNavigation;
  onMoveToFridge: (batch: StockBatch) => void;
}) {
  const featured = meals.find((m) => m.slot === 'dinner') ?? meals.at(-1);
  const others = wide ? meals.filter((m) => m !== featured) : [];
  const openMeal = (meal: PlannedMeal) =>
    meal.recipeId ? navigation.openRecipe(meal.recipeId) : navigation.openPlan();
  const cooks = featured ? cookNames(featured.cooks, members, myUid) : [];
  const recipe = recipes.find((r) => r.id === featured?.recipeId);
  return (
    <ColorCard color="tertiary" testId="card_home_today">
      <div className="sn-tonight__eyebrow">
        <h2 className="t-row-supporting sn-tonight__slot">
          <Icon name="round/restaurant" size={18} />
          {!featured || featured.slot === 'dinner'
            ? str('home_tonight_dinner')
            : str('home_today_featured', slotLabel(featured.slot))}
        </h2>
        {cooks.length > 0 && (
          <span className="sn-tonight__cooks">
            <span className="visually-hidden">{str('home_today_cooking', cooks.join(', '))}</span>
            {cooks.map((name) => (
              <span key={name} className="sn-tonight__cook t-chip-label" aria-hidden>
                {name}
              </span>
            ))}
          </span>
        )}
      </div>
      {featured ? (
        <>
          <button
            type="button"
            className="sn-tonight__meal m3-state"
            data-testid="home_today_meal"
            onClick={() => openMeal(featured)}
          >
            <span className="t-section-title sn-home-row__name">{featured.title}</span>
            {featured.cookedAt !== null ? (
              <span className="t-row-supporting sn-tonight__cooked">
                <Icon name="round/check_circle" size={18} />
                {str(featured.slot === 'dinner' ? 'home_tonight_cooked' : 'plan_cooked')}
              </span>
            ) : (
              recipe && <span className="t-row-supporting">{aboutRecipe(recipe, pantry, today)}</span>
            )}
          </button>
          {featured.recipeId && (
            <div className="sn-tonight__actions">
              {featured.cookedAt === null && (
                <Button
                  icon="round/play_arrow"
                  className="t-button-medium"
                  onClick={() => navigation.openCookMode(featured.recipeId!)}
                >
                  {str('home_cook_now')}
                </Button>
              )}
              <Button
                className="t-button-medium sn-tonight__view"
                onClick={() => navigation.openRecipe(featured.recipeId!)}
              >
                {str('home_view_recipe')}
              </Button>
            </div>
          )}
        </>
      ) : (
        <>
          <span className="t-section-title">{str('home_tonight_none')}</span>
          <span className="t-row-supporting">{str('home_tonight_none_body')}</span>
          <div className="sn-tonight__actions">
            <Button className="t-button-medium" data-testid="home_plan_tonight" onClick={navigation.addMeal}>
              {str('tab_plan')}
            </Button>
          </div>
        </>
      )}
      {others.length > 0 && (
        <ListGroup nested className="sn-tonight__group">
          {others.map((meal) => (
            <button
              key={meal.id}
              type="button"
              className="sn-segment sn-tonight__other m3-state"
              data-testid="home_other_meal"
              onClick={() => openMeal(meal)}
            >
              <span className="t-row-title">
                {str('home_today_meal_description', slotLabel(meal.slot), meal.title)}
              </span>
              <OtherMealDetails meal={meal} cooks={cookNames(meal.cooks, members, myUid)} />
            </button>
          ))}
        </ListGroup>
      )}
      {thawHints.length > 0 && (
        <ListGroup nested className="sn-tonight__group" data-testid="card_home_thaw">
          {thawHints.map((hint) => (
            <div key={hint.product.id} className="sn-segment sn-thaw-row" data-testid={`home_thaw_${hint.product.id}`}>
              <span className="c-primary">
                <Icon name="round/ac_unit" />
              </span>
              <span className="sn-home-row__beside">
                <span className="t-row-supporting">{str('home_thaw_hint', hint.product.name, hint.mealTitle)}</span>
                <Button
                  variant="text"
                  large
                  className="t-button-medium"
                  data-testid={`home_thaw_move_${hint.product.id}`}
                  onClick={() => onMoveToFridge(hint.batch)}
                >
                  {str('home_thaw_move_fridge')}
                </Button>
              </span>
            </div>
          ))}
        </ListGroup>
      )}
    </ColorCard>
  );
}

function OtherMealDetails({ meal, cooks }: { meal: PlannedMeal; cooks: string[] }) {
  const details = [
    ...(cooks.length > 0 ? [str('home_today_cooking', cooks.join(', '))] : []),
    ...(meal.cookedAt !== null ? [str('plan_cooked')] : []),
  ];
  return details.length > 0 && <span className="t-row-supporting c-on-surface-variant">{details.join(' · ')}</span>;
}

/** "30 min · Uses Milk · 5/8 stocked". */
function aboutRecipe(recipe: Recipe, pantry: PantryData | null, today: LocalDate): string {
  const { totalMinutes, prepMinutes, cookMinutes } = recipe.content;
  const time = durationText(totalMinutes ?? ((prepMinutes ?? 0) + (cookMinutes ?? 0) || null));
  const expiring = pantry && UseItUp.suggestions([recipe], pantry, today)[0]?.uses[0]?.product.name;
  const match = pantry && RecipeBox.stockMatches([recipe], pantry, today).get(recipe.id);
  return [
    time,
    expiring && str('home_tonight_uses', expiring),
    match && match.total > 0 && str('home_tonight_stocked', match.matched, match.total),
  ]
    .filter(Boolean)
    .join(' · ');
}
