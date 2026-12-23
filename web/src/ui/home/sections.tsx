import { useNow } from '../../core/hooks';
import { plural, str } from '../../core/i18n';
import { useServices } from '../../core/services';
import type { ActivityEvent, HomeSummary } from '../../domain/home/models';
import { MonthTotals, type InsightsSummary } from '../../domain/insights/insights';
import type { UseItUpSuggestion } from '../../domain/recipes/cooking';
import type { LocalDate } from '../../domain/time';
import { percent } from '../insights/labels';
import { GroupHeading, Icon, ListGroup, WavyProgress, type IconName } from '../kit';
import { chipText } from '../pantry/labels';
import { activityText, relativeTime } from './labels';

/** How many suggestions, products running low and lines of activity Home lists (DESIGN 20.8). */
const RESCUE_ROWS = 2;
const LOW_NAMES = 4;
const ACTIVITY_LINES = 3;

/**
 * Used before expiring (DESIGN 5.7, 20.8): this month's percentage, its counts and a wavy bar. The whole card opens
 * Your kitchen and is read once, with the month's numbers in a sentence.
 */
export function UsedBeforeExpiringCard({ insights, onOpen }: { insights: InsightsSummary; onOpen: () => void }) {
  const month = insights.current;
  const thrown = MonthTotals.thrown(month);
  const share = MonthTotals.usedShare(month);
  const description =
    share === null ? str('insights_ring_empty') : str('insights_ring_description', month.used, thrown, percent(share));
  return (
    <button
      type="button"
      className="sn-used-card m3-state"
      data-testid="card_home_insights"
      aria-label={`${str('home_used_title')}, ${description}`}
      aria-description={str('insights_see')}
      onClick={onOpen}
    >
      <span className="sn-home-row__beside">
        <span className="sn-used-card__text">
          <span className="t-row-title">{str('home_used_title')}</span>
          <span className="t-row-supporting c-on-surface-variant">
            {share === null ? str('insights_ring_empty') : str('home_used_counts', month.used, thrown)}
          </span>
        </span>
        {share !== null && <span className="t-accent-number c-primary">{str('insights_percent', percent(share))}</span>}
      </span>
      {/* Still: Home is open for long stretches, and a wave that never rests keeps the phone drawing. */}
      {share !== null && (
        <span className="c-primary" aria-hidden>
          <WavyProgress progress={share} animate={false} trackColor="var(--md-sys-color-surface-container-highest)" />
        </span>
      )}
    </button>
  );
}

/** Rescue recipes (DESIGN 5.6 Use it up, 20.8): up to two saved recipes that use what expires soon. */
export function RescueRecipes({
  suggestions,
  today,
  onOpen,
}: {
  suggestions: UseItUpSuggestion[];
  today: LocalDate;
  onOpen: (id: string) => void;
}) {
  return (
    <section data-testid="card_home_use_it_up">
      <GroupHeading text={str('home_rescue_recipes_title')} />
      <ListGroup>
        {suggestions.slice(0, RESCUE_ROWS).map(({ recipe, uses }) => (
          <LinkRow
            key={recipe.id}
            icon="round/restaurant"
            accent
            title={recipe.content.title}
            supporting={str(
              'home_use_it_up_uses',
              uses
                .map(
                  (u) =>
                    `${u.product.name} (${chipText(u.batch.expiryDate, u.batch.dateType, today, u.batch.estimated)})`,
                )
                .join(', '),
            )}
            action={str('home_use_it_up_open')}
            onClick={() => onOpen(recipe.id)}
          />
        ))}
      </ListGroup>
    </section>
  );
}

/**
 * The default grocery list in one row (DESIGN 20.8): what is left to buy and what is running low. While nothing is
 * kept in stock yet it says how to start (after v1, UX-07).
 */
export function GroceriesRow({ summary, onOpen }: { summary: HomeSummary; onOpen: () => void }) {
  const names = summary.lowStock.slice(0, LOW_NAMES).map((row) => row.name);
  const more = summary.lowStock.length - LOW_NAMES;
  const low = names.join(', ') + (more > 0 ? ` ${plural('home_running_low_more', more, more)}` : '');
  return (
    <ListGroup data-testid="card_home_groceries">
      <LinkRow
        icon="outlined/shopping_cart"
        title={
          summary.groceryCount === 0
            ? str('home_groceries_compact_empty')
            : str('home_groceries_compact_title', summary.groceryCount)
        }
        supporting={low ? str('home_running_low_names', low) : summary.noStaples ? str('home_grocery_start') : null}
        action={str('home_open_list')}
        onClick={onOpen}
      />
    </ListGroup>
  );
}

/** A row that leads somewhere: an icon in a circle, a title, a line under it and an arrow. */
function LinkRow({
  icon,
  accent = false,
  title,
  supporting,
  action,
  onClick,
}: {
  icon: IconName;
  /** The circle on primaryContainer instead of secondaryContainer. */
  accent?: boolean;
  title: string;
  supporting: string | null;
  /** What a tap does, for VoiceOver. */
  action: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      className="sn-segment sn-home-row sn-home-row--link m3-state"
      data-testid="home_link_row"
      aria-description={action}
      onClick={onClick}
    >
      <span className={`sn-home-row__icon ${accent ? 'sn-home-row__icon--accent' : ''}`} aria-hidden>
        <Icon name={icon} />
      </span>
      <span className="sn-home-row__text">
        <span className="t-row-title sn-home-row__name">{title}</span>
        {supporting && <span className="t-row-supporting c-on-surface-variant">{supporting}</span>}
      </span>
      <span className="c-on-surface-variant">
        <Icon name="round/chevron_right" />
      </span>
    </button>
  );
}

/** Recent activity (DESIGN 5.6, 20.8): the three newest events, on the page. */
export function RecentActivity({ events, myUid }: { events: ActivityEvent[]; myUid: string }) {
  const { clock } = useServices();
  const now = useNow(clock);
  return (
    <section data-testid="card_home_activity">
      <GroupHeading text={str('home_recent_activity')} />
      {events.length === 0 && (
        <p className="t-row-supporting c-on-surface-variant sn-activity__none">{str('home_activity_none')}</p>
      )}
      {events.slice(0, ACTIVITY_LINES).map((event) => (
        <div key={event.id} className="sn-activity">
          <span className="c-on-surface-variant">
            <Icon name="round/history" size={20} />
          </span>
          <span className="sn-home-row__beside">
            <span className="t-row-supporting">{activityText(event, myUid)}</span>{' '}
            {event.createdAt !== null && (
              <span className="t-chip-label c-on-surface-variant">{relativeTime(event.createdAt, now)}</span>
            )}
          </span>
        </div>
      ))}
    </section>
  );
}
