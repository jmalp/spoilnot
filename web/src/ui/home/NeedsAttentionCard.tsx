import { plural, str } from '../../core/i18n';
import type { HomeSummary } from '../../domain/home/models';
import { NeedsAttention, type PurchaseItem } from '../../domain/pantry/items';
import type { StockBatch } from '../../domain/pantry/models';
import { Expiry } from '../../domain/pantry/rules';
import type { LocalDate } from '../../domain/time';
import { Button, Icon, IconButton, ListGroup, StatusTile } from '../kit';
import { amountDescription, chipText, locationLabel, rowAmount, statusIcon, statusText, tone } from '../pantry/labels';
import { StatusLine } from '../pantry/PantryRow';
import type { HomeNavigation } from './HomeScreen';
import { CalmCard, ColorCard } from './pieces';

/** How many purchases that can still be used the card lists (DESIGN 20.8). */
const ATTENTION_ROWS = 2;

/**
 * Needs attention (DESIGN 5.6, 20.8): the two most urgent purchases that can still be used, then the expired folded
 * into one row. With nothing to list it is a compact plain card that says so, or tells a new household how to start.
 */
export function NeedsAttentionCard({
  summary,
  today,
  navigation,
  remindersOff,
  onUsedUp,
}: {
  summary: HomeSummary;
  today: LocalDate;
  navigation: HomeNavigation;
  remindersOff: boolean;
  onUsedUp: (batch: StockBatch) => void;
}) {
  const { usable, expired } = summary.attention;
  const size = NeedsAttention.size(summary.attention);
  // What reminders would tell, and the phone that blocks them, belong together: a line, not another banner.
  const reminders = remindersOff && <RemindersOffLine onTurnOn={navigation.turnOnReminders} />;
  if (size === 0) {
    return (
      <CalmCard
        title={str('home_attention')}
        message={summary.pantryEmpty ? str('home_attention_start') : str('home_attention_none')}
        // A new household has nothing done yet: no check mark (after v1, UX-07).
        icon={summary.pantryEmpty ? 'round/kitchen' : 'round/check_circle'}
        testId="card_home_attention"
        footer={reminders}
      />
    );
  }
  // "See 1" beside the one item shown says nothing (UX-18).
  const allShown = expired.length === 0 && usable.length <= ATTENTION_ROWS;
  return (
    <ColorCard color="primary" testId="card_home_attention">
      <div className="sn-attention__header">
        <h2 className="t-card-title">{str('home_attention')}</h2>
        <Button
          variant="text"
          large
          className="t-button-medium sn-home-color__text-button"
          aria-label={allShown ? undefined : plural('home_see_all', size, size)}
          data-testid="home_see_all"
          onClick={() => navigation.openPantry('needsAttention')}
        >
          {allShown ? str('home_open_pantry') : str('home_see_all_count', size)}
        </Button>
      </div>
      <ListGroup nested>
        {usable.slice(0, ATTENTION_ROWS).map((item) => (
          <AttentionRow
            key={item.key}
            item={item}
            today={today}
            onEdit={() => navigation.openPantry('needsAttention', item.batch.id)}
            onUsedUp={() => onUsedUp(item.batch)}
          />
        ))}
        {expired.length > 0 && (
          <button
            type="button"
            className="sn-segment sn-home-row sn-home-row--expired m3-state"
            data-testid="home_attention_expired"
            onClick={() => navigation.openPantry('expired')}
          >
            <StatusTile tone="expired" icon="round/delete_outline" nested />
            <span className="sn-home-row__beside">
              <span className="t-row-title">{plural('pantry_expired_count', expired.length, expired.length)}</span>{' '}
              <span className="t-button-medium c-primary">{str('action_review')}</span>
            </span>
          </button>
        )}
      </ListGroup>
      {reminders}
    </ColorCard>
  );
}

/** One purchase: its status, place and amount in one line, and a check button for Used up. A tap edits it. */
function AttentionRow({
  item,
  today,
  onEdit,
  onUsedUp,
}: {
  item: PurchaseItem;
  today: LocalDate;
  onEdit: () => void;
  onUsedUp: () => void;
}) {
  const { batch } = item;
  const status = Expiry.of(batch.expiryDate, today);
  const location = locationLabel(batch.location);
  const amount = rowAmount(batch.quantity, batch.unit);
  return (
    <div className="sn-segment sn-home-attention-row" data-testid="home_attention_row">
      <button
        type="button"
        className="sn-home-row m3-state"
        aria-label={str(
          'row_description',
          item.name,
          amountDescription(batch.quantity, batch.unit),
          statusText(batch.expiryDate, batch.dateType, today, batch.estimated),
          location,
        )}
        onClick={onEdit}
      >
        <StatusTile tone={tone(status)} icon={statusIcon(status)} nested />
        <span className="sn-home-row__text">
          <span className="t-row-title sn-home-row__name">{item.name}</span>
          <StatusLine
            status={chipText(batch.expiryDate, batch.dateType, today, batch.estimated)}
            tone={tone(status)}
            rest={[location, ...(amount ? [amount] : [])]}
          />
        </span>
      </button>
      <IconButton
        icon="round/check"
        label={str('home_used_up_item', item.name)}
        data-testid={`home_used_up_${batch.id}`}
        onClick={onUsedUp}
      />
    </div>
  );
}

/**
 * "Reminders are off on this phone · Turn on" (after v1, review UX-02): the member wants reminders and this phone
 * blocks them. Said in words with an icon, not by color. Turn on takes the card's text color on the colored card.
 */
function RemindersOffLine({ onTurnOn }: { onTurnOn: () => void }) {
  return (
    <div className="sn-home-reminders" data-testid="home_reminders_off">
      <Icon name="round/notifications_off" />
      <span className="t-body-medium sn-home-reminders__text">{str('home_reminders_off')}</span>
      <Button
        variant="text"
        large
        className="t-button-medium sn-home-color__text-button"
        onClick={onTurnOn}
        data-testid="home_reminders_turn_on"
      >
        {str('home_reminders_turn_on')}
      </Button>
    </div>
  );
}
