import { useState, type ReactNode } from 'react';
import { plural, str } from '../../core/i18n';
import type { RecipeStockMatch } from '../../domain/recipes/box';
import type { Recipe } from '../../domain/recipes/models';
import { NameKey } from '../../domain/pantry/rules';
import { SourceUrl } from '../../domain/recipes/text';
import { Checkbox, Icon, LabelChip, ListGroup, RoundIconButton, type IconName } from '../kit';
import './recipes.css';

/** "1 hr 15 min", or null when the time is unknown. */
export function durationText(minutes: number | null): string | null {
  if (minutes === null) return null;
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h === 0) return str('recipe_minutes', m);
  if (m === 0) return str('recipe_hours', h);
  return str('recipe_hours_minutes', h, m);
}

export function servingsLabel(servings: number | null, text: string | null): string | null {
  if (servings !== null) return plural('recipe_servings', servings, servings);
  return text;
}

/** Java's String.hashCode, so a title keeps the same placeholder color as in the app. */
function hashCode(text: string): number {
  let h = 0;
  for (let i = 0; i < text.length; i++) h = (Math.imul(31, h) + text.charCodeAt(i)) | 0;
  return h;
}

const TONES = ['primary', 'secondary', 'tertiary'] as const;
const RECIPE_ICONS: readonly IconName[] = [
  'round/restaurant_menu',
  'round/soup_kitchen',
  'round/local_fire_department',
  'round/bolt',
  'round/schedule',
];

/**
 * A recipe's photo (Tactile Expressive, spoilnot-tactile-mobile & spoilnot-tactile-web). Without a photo, shows a
 * pastel container block with a vibrant primary circular culinary icon badge (zero leaf shapes, zero grey letters).
 */
export function RecipeImage({
  url,
  title,
  className,
  size = 'card',
}: {
  url: string | null;
  title: string | null;
  className?: string;
  size?: 'card' | 'header';
}) {
  const [failedUrl, setFailedUrl] = useState<string | null>(null);
  const failed = url !== null && failedUrl === url;
  const trimmed = title?.trim() ?? '';
  const hash = trimmed ? Math.abs(hashCode(NameKey.of(trimmed))) : 0;
  const tone = trimmed ? TONES[hash % TONES.length]! : 'none';
  const badgeIcon = RECIPE_ICONS[hash % RECIPE_ICONS.length]!;
  return (
    <div className={`sn-recipe-image sn-recipe-image--${tone} sn-recipe-image--${size} ${className ?? ''}`} aria-hidden>
      {url && !failed && SourceUrl.isWebUrl(url) ? (
        <img src={url} alt="" loading="lazy" referrerPolicy="no-referrer" onError={() => setFailedUrl(url)} />
      ) : trimmed ? (
        <span className="sn-recipe-leaf">
          <Icon name={badgeIcon} size={size === 'header' ? 38 : 26} />
        </span>
      ) : (
        <Icon name="outlined/menu_book" size={40} />
      )}
    </div>
  );
}

/**
 * A card in the recipe box (DESIGN 5.5, 19.8): a plain card with the photo or the letter in a leaf, the title and the
 * total time, and the favorite star in a round button over the picture.
 */
export function RecipeCard({
  recipe,
  onOpen,
  onToggleFavorite,
  selected = false,
  planned = false,
  stockMatch = null,
  showExpiring = false,
  compact = false,
}: {
  recipe: Recipe;
  onOpen: () => void;
  onToggleFavorite: () => void;
  /** Open in the pane beside the list (a wide window, DESIGN 18.9): outlined, and "current" for VoiceOver. */
  selected?: boolean;
  /** Planned from today through the end of the current week. */
  planned?: boolean;
  stockMatch?: RecipeStockMatch | null;
  showExpiring?: boolean;
  /** Compact horizontal list row instead of a photo grid card. */
  compact?: boolean;
}) {
  const time = durationText(recipe.content.totalMinutes);
  return (
    <div
      className={`sn-recipe-card ${compact ? 'sn-recipe-card--list' : ''} ${selected ? 'sn-recipe-card--selected' : ''}`}
      data-testid="recipe_card"
    >
      <button
        type="button"
        className="sn-recipe-card__open m3-state"
        aria-current={selected ? 'true' : undefined}
        data-recipe-id={recipe.id}
        onClick={onOpen}
        // "Spinach and feta omelette, Total 15 min": the title and the time as one sentence (after v1, review A11Y-07).
        aria-label={time ? `${recipe.content.title}, ${str('recipe_total_time', time)}` : recipe.content.title}
      >
        <RecipeImage url={recipe.content.imageUrl} title={recipe.content.title} className="sn-recipe-card__image" />
        <span className="sn-recipe-card__text">
          <span className="t-row-title sn-recipe-card__title">{recipe.content.title}</span>
          {/* The time row's space is kept, so cards side by side match (after v1). */}
          <span
            className="sn-recipe-card__time t-row-supporting c-on-surface-variant"
            aria-label={time ? str('recipe_total_time', time) : undefined}
          >
            {time && (
              <>
                <Icon name="round/schedule" size={16} />
                {time}
              </>
            )}
            {planned && <LabelChip text={str('recipe_planned_badge')} icon="round/calendar_month" kind="source" />}
          </span>
          {stockMatch && stockMatch.total > 0 && (
            <span
              className={`sn-recipe-card__readiness t-chip-label ${stockMatch.ready ? 'c-primary' : 'c-on-surface-variant'}`}
            >
              {stockMatch.ready
                ? str('recipe_ready_to_cook')
                : plural('recipe_missing_items', stockMatch.missing, stockMatch.missing)}
            </span>
          )}
          {showExpiring && stockMatch && stockMatch.expiring > 0 && (
            <span className="sn-status-pill sn-status-pill--urgent sn-recipe-card__stock">
              <Icon name="round/warning_amber" size={14} />
              {plural('recipe_uses_expiring', stockMatch.expiring, stockMatch.expiring)}
            </span>
          )}
        </span>
      </button>
      <FavoriteToggle favorite={recipe.favorite} onToggle={onToggleFavorite} className="sn-recipe-card__star" />
    </div>
  );
}

/**
 * The favorite star in a round button (DESIGN 19.7): one name and its state ("Favorite, selected"), as a label that
 * flipped with the state said it twice (review A11Y-08).
 */
export function FavoriteToggle({
  favorite,
  onToggle,
  className,
  testId,
}: {
  favorite: boolean;
  onToggle: () => void;
  className?: string;
  testId?: string;
}) {
  return (
    <RoundIconButton
      icon={favorite ? 'round/star' : 'round/star_border'}
      label={str('recipe_favorite_toggle')}
      aria-pressed={favorite}
      className={className}
      data-testid={testId}
      onClick={onToggle}
    />
  );
}

/**
 * Lines in their groups (DESIGN 19.5): each group under its heading, its lines as rows of a group. [lines] are
 * (group, line); [row] draws a line with its index in [lines]. [field] draws the rows on the field color (a sheet).
 */
export function GroupedRows<T>({
  lines,
  row,
  field = false,
}: {
  lines: [string | null, T][];
  row: (index: number, line: T) => ReactNode;
  field?: boolean;
}) {
  const groups: { group: string | null; items: [number, T][] }[] = [];
  lines.forEach(([group, line], index) => {
    const last = groups[groups.length - 1];
    if (!last || last.group !== group) groups.push({ group, items: [] });
    groups[groups.length - 1]!.items.push([index, line]);
  });
  return (
    <div className="sn-recipe-groups">
      {groups.map(({ group, items }, i) => (
        <div key={i} className="sn-recipe-groups__group">
          {group !== null && <h3 className="t-group-heading c-primary sn-recipe-group">{group}</h3>}
          <ListGroup className={field ? 'sn-group--field' : undefined}>
            {items.map(([index, line]) => row(index, line))}
          </ListGroup>
        </div>
      ))}
    </div>
  );
}

/**
 * Ingredient lines as a checklist (DESIGN 19.5): rows of a group with a checkbox, under each ingredient group's
 * heading; tapping a line ticks it off. [field] on a sheet.
 */
export function IngredientChecklist({
  lines,
  checked,
  onToggle,
  field = false,
  missingIndices,
  addedStores,
  onAddSingle,
}: {
  lines: [string | null, string][];
  checked: ReadonlySet<number>;
  onToggle: (index: number) => void;
  field?: boolean;
  missingIndices?: ReadonlySet<number>;
  addedStores?: ReadonlyMap<number, string>;
  onAddSingle?: (index: number) => void;
}) {
  return (
    <GroupedRows
      lines={lines}
      field={field}
      row={(index, line) => {
        const isMissing = !!onAddSingle && !!missingIndices?.has(index);
        const addedStore = addedStores?.get(index) ?? null;
        const isAdded = addedStore !== null;
        if (!isMissing) {
          return (
            <label
              key={index}
              className={`sn-segment sn-checklist__line m3-state ${checked.has(index) ? 'sn-checklist__line--done' : ''}`}
            >
              <Checkbox checked={checked.has(index)} onCheckedChange={() => onToggle(index)} />
              <span className="t-body-large sn-checklist__text">{line}</span>
            </label>
          );
        }
        return (
          <div
            key={index}
            className={`sn-segment sn-checklist__row ${checked.has(index) ? 'sn-checklist__line--done' : ''}`}
          >
            <label className="sn-checklist__line sn-checklist__toggle m3-state">
              <Checkbox checked={checked.has(index)} onCheckedChange={() => onToggle(index)} />
              <span className="t-body-large sn-checklist__text">{line}</span>
            </label>
            <button
              type="button"
              className={`sn-status-pill sn-auto-list-pill m3-state ${isAdded ? 'sn-status-pill--fresh' : 'sn-status-pill--urgent'}`}
              aria-label={isAdded ? str('recipe_ingredient_on_list') : str('recipe_add_ingredient_to_list', line)}
              disabled={isAdded}
              data-testid={`recipe_add_single_${index}`}
              onClick={() => !isAdded && onAddSingle(index)}
            >
              {isAdded ? (
                <>
                  <Icon name="round/check" size={14} />
                  {str('recipe_added_store_pill', addedStore)}
                </>
              ) : (
                str('recipe_auto_list_pill')
              )}
            </button>
          </div>
        );
      }}
    />
  );
}

/**
 * The steps (DESIGN 19.12): rows of a group, each with its number in a leaf, under each step group's heading. [steps]
 * are (group, text); each row is read as one, "1, Whisk the eggs".
 */
export function StepList({ steps }: { steps: [string | null, string][] }) {
  return (
    <GroupedRows
      lines={steps}
      row={(index, text) => (
        <div key={index} className="sn-segment sn-recipe-step">
          <StepLeaf number={index + 1} />
          <span className="t-body-large sn-recipe-step__text">{text}</span>
        </div>
      )}
    />
  );
}

/** A step's number in a leaf (DESIGN 19.3): 34 px in the list, 64 px ([large]) in cook mode. */
export function StepLeaf({ number, large = false }: { number: number; large?: boolean }) {
  return <span className={`sn-step-leaf ${large ? 'sn-step-leaf--large' : ''}`}>{number}</span>;
}

/** A fact about a recipe as a pill on the row color (DESIGN 19.12): the total time, the servings. */
export function InfoPill({ label, icon }: { label: string; icon: IconName }) {
  return (
    <span className="sn-info-pill t-button-medium">
      <Icon name={icon} size={18} />
      {label}
    </span>
  );
}

/** A section's heading on a recipe (Ingredients, Steps, Notes), with what sits beside it ([children]). */
export function SectionTitle({
  text,
  level = 2,
  children,
}: {
  text: string;
  /** In a split pane the recipe title is an h2, so its sections are h3 for a clean heading outline. */
  level?: 2 | 3;
  children?: React.ReactNode;
}) {
  const Heading = level === 3 ? 'h3' : 'h2';
  return (
    <div className="sn-recipe-section">
      <Heading className="t-section-title sn-recipe-section__title">{text}</Heading>
      {children}
    </div>
  );
}
