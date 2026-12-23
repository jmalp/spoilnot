import { memo, useRef, useState } from 'react';
import { plural, str } from '../../core/i18n';
import {
  allLocations,
  DISCARD_REASONS,
  stepDelta,
  type DiscardReason,
  type Location,
  type StockBatch,
} from '../../domain/pantry/models';
import { autoExpiryForMove } from '../../domain/pantry/autoExpiry';
import { ShelfLife } from '../../domain/pantry/rules';
import { NeedsAttention, type OutItem, type PantryItem, type PurchaseItem } from '../../domain/pantry/items';
import type { LocalDate } from '../../domain/time';
import {
  Button,
  Dialog,
  Icon,
  IconButton,
  type IconName,
  Menu,
  MenuItem,
  Radio,
  SpoilNotChoiceChip,
  StatusTile,
  Switch,
  TextField,
} from '../kit';
import { useSwipe } from '../swipe';
import { useWide } from '../wide';
import { parseQuantity } from './ItemForm';
import {
  amountDescription,
  amountText,
  chipText,
  formatDate,
  formatQuantity,
  locationLabel,
  reasonLabel,
  rowAmount,
  statusIcon,
  statusText,
  tone,
  type StatusTone,
} from './labels';
import './pantry.css';

/** What can be done to one batch. Every swipe has a menu equivalent (DESIGN 5.2, 6.8). */
export type BatchActions = {
  onMinus: (b: StockBatch) => void;
  onPlus: (b: StockBatch) => void;
  onUseSome: (b: StockBatch) => void;
  onUsedUp: (b: StockBatch) => void;
  onUsedUpAndAdd: (b: StockBatch) => void;
  onThrowAway: (b: StockBatch) => void;
  onMove: (b: StockBatch) => void;
  /** Offered only while the batch is sealed. */
  onOpened: (b: StockBatch) => void;
  /** Quick snooze (+3 days) for expired or soon-expiring batches. */
  onStillGood: (b: StockBatch) => void;
};

/**
 * One purchase as a row of its group (DESIGN 19.5, 19.6; PantryItemRow in the app): the status tile, the name, the
 * status in words and the location, the amount. Tap to edit; long-press to multi-select; tap the amount for
 * inline -1/+1; swipe right to use up, left to throw away; the menu has the same actions plus one less, one more,
 * Still good (+3 days) and Move.
 */
export const PantryItemRow = memo(function PantryItemRow({
  item,
  today,
  actions,
  onOpen,
  highlight = false,
  selected = false,
  selectionMode = false,
  multiSelected = false,
  onToggleSelect,
  qtyExpanded = false,
  onToggleQty,
  quietBestBefore = false,
}: {
  item: PantryItem;
  today: LocalDate;
  actions: BatchActions;
  onOpen: (item: PantryItem) => void;
  /** Changed on another phone a moment ago (DESIGN 6.4). */
  highlight?: boolean;
  /** Open in the Edit pane beside the list in a wide window (DESIGN 18.9): outlined, and "current" to VoiceOver. */
  selected?: boolean;
  selectionMode?: boolean;
  multiSelected?: boolean;
  onToggleSelect?: (b: StockBatch, shiftKey?: boolean) => void;
  qtyExpanded?: boolean;
  onToggleQty?: (batchId: string | null) => void;
  quietBestBefore?: boolean;
}) {
  return item.kind === 'purchase' ? (
    <PurchaseRow
      item={item}
      today={today}
      actions={actions}
      onOpen={onOpen}
      highlight={highlight}
      selected={selected}
      selectionMode={selectionMode}
      multiSelected={multiSelected}
      onToggleSelect={onToggleSelect}
      qtyExpanded={qtyExpanded}
      onToggleQty={onToggleQty}
      quietBestBefore={quietBestBefore}
    />
  ) : (
    <OutRow item={item} onOpen={onOpen} />
  );
});

const LONG_PRESS_MS = 450;

function PurchaseRow({
  item,
  today,
  actions,
  onOpen,
  highlight,
  selected,
  selectionMode,
  multiSelected,
  onToggleSelect,
  qtyExpanded,
  onToggleQty,
  quietBestBefore,
}: {
  item: PurchaseItem;
  today: LocalDate;
  actions: BatchActions;
  onOpen: (item: PantryItem) => void;
  highlight: boolean;
  selected: boolean;
  selectionMode: boolean;
  multiSelected: boolean;
  onToggleSelect?: (b: StockBatch, shiftKey?: boolean) => void;
  qtyExpanded: boolean;
  onToggleQty?: (batchId: string | null) => void;
  quietBestBefore: boolean;
}) {
  const batch = item.batch;
  const wide = useWide();
  const swipe = useSwipe(
    (direction) => (direction === 'right' ? actions.onUsedUp(batch) : actions.onThrowAway(batch)),
    {
      mouse: !wide && !selectionMode,
    },
  );
  const longPressTimer = useRef<number | null>(null);
  const longPressed = useRef(false);
  const cancelLongPress = () => {
    if (longPressTimer.current !== null) {
      window.clearTimeout(longPressTimer.current);
      longPressTimer.current = null;
    }
  };
  const amount = rowAmount(batch.quantity, batch.unit);
  const pillAmount = amount ?? `× ${formatQuantity(batch.quantity)}`;
  const location = locationLabel(batch.location);
  const isQuiet = quietBestBefore && batch.dateType === 'best_before' && item.status === 'expired';
  const displayTone: StatusTone = isQuiet ? 'no-date' : tone(item.status);
  const displayIcon = isQuiet ? 'round/check_circle' : statusIcon(item.status);
  const isAutoRestock = item.product?.autoAddToGrocery === true;
  const needsAttention = NeedsAttention.includes(item.status) && !isQuiet;
  const description =
    str(
      'row_description',
      item.name,
      amountDescription(batch.quantity, batch.unit),
      statusText(batch.expiryDate, batch.dateType, today, batch.estimated),
      location,
    ) + (batch.openedOn ? str('row_opened_suffix') : '');

  return (
    <div
      className={`sn-segment sn-pantry-row ${highlight ? 'sn-remote-highlight' : ''} ${selected ? 'sn-pantry-row--selected' : ''} ${multiSelected ? 'sn-pantry-row--multi-selected' : ''} ${qtyExpanded ? 'sn-pantry-row--qty-open' : ''}`}
      data-testid={`pantry_item_${batch.id}`}
      data-remote={highlight || undefined}
    >
      {!selectionMode && swipe.dx !== 0 && <SwipeBackground direction={swipe.dx > 0 ? 'usedUp' : 'throwAway'} />}
      <div
        className="sn-pantry-row__front"
        style={selectionMode ? undefined : swipe.style}
        {...(selectionMode ? {} : swipe.handlers)}
      >
        <button
          type="button"
          className="sn-pantry-row__main m3-state"
          aria-label={description}
          aria-current={selected ? 'true' : undefined}
          aria-pressed={selectionMode ? multiSelected : undefined}
          onPointerDown={(e) => {
            if (e.button !== 0 || !onToggleSelect) return;
            longPressed.current = false;
            cancelLongPress();
            longPressTimer.current = window.setTimeout(() => {
              longPressed.current = true;
              onToggleSelect(batch);
            }, LONG_PRESS_MS);
          }}
          onPointerMove={cancelLongPress}
          onPointerUp={cancelLongPress}
          onPointerCancel={cancelLongPress}
          onClick={(e) => {
            if (longPressed.current) {
              longPressed.current = false;
              return;
            }
            if (e.shiftKey && onToggleSelect) {
              e.preventDefault();
              onToggleSelect(batch, true);
              return;
            }
            if (selectionMode) {
              onToggleSelect?.(batch, false);
              return;
            }
            if (!swipe.wasDragged()) {
              onToggleQty?.(null);
              onOpen(item);
            }
          }}
        >
          <StatusTile tone={displayTone} icon={multiSelected ? 'round/check' : displayIcon} />
          <span className="sn-pantry-row__text">
            <NameLine name={item.name} low={item.isLow} pending={batch.pendingSync} />
            <StatusLine
              status={chipText(batch.expiryDate, batch.dateType, today, batch.estimated)}
              tone={displayTone}
              rest={[location, ...(batch.openedOn ? [str('pantry_opened')] : [])]}
              // From 1.5x text the amount joins the second line, so the name keeps the row's width (review A11Y-04).
              amount={amount}
              autoRestock={isAutoRestock}
              quiet={isQuiet}
            />
          </span>
          {selectionMode && <span className="sn-pantry-row__amount t-row-supporting">{pillAmount}</span>}
        </button>
        {!selectionMode && (
          <QuantityPill
            batch={batch}
            amount={pillAmount}
            expanded={qtyExpanded}
            onToggle={() => onToggleQty?.(qtyExpanded ? null : batch.id)}
            onMinus={() => actions.onMinus(batch)}
            onPlus={() => actions.onPlus(batch)}
          />
        )}
        {/* With a mouse there is no swipe: its two actions show on hover or focus in a wide window (DESIGN 18.9). */}
        {wide && !selectionMode && (
          <span className="sn-row-actions">
            <IconButton
              icon="round/done"
              label={str('home_used_up_item', item.name)}
              data-testid={`used_up_${batch.id}`}
              onClick={() => actions.onUsedUp(batch)}
            />
            <IconButton
              icon="round/delete_outline"
              label={str('web_row_throw_away', item.name)}
              data-testid={`throw_away_${batch.id}`}
              onClick={() => actions.onThrowAway(batch)}
            />
          </span>
        )}
        {!selectionMode && (
          <PurchaseMenu
            batch={batch}
            isStaple={item.product?.autoAddToGrocery === true}
            needsAttention={needsAttention}
            actions={actions}
            onSelect={onToggleSelect ? () => onToggleSelect(batch) : undefined}
          />
        )}
      </div>
    </div>
  );
}

/** The amount ("× 3", "500 g") as plain text with a 48 px target (DESIGN 20.9), which expands inline into − and +. */
function QuantityPill({
  batch,
  amount,
  expanded,
  onToggle,
  onMinus,
  onPlus,
}: {
  batch: StockBatch;
  amount: string;
  expanded: boolean;
  onToggle: () => void;
  onMinus: () => void;
  onPlus: () => void;
}) {
  if (expanded) {
    return (
      <span className="sn-pantry-row__amount sn-qty-stepper" data-testid={`qty_stepper_${batch.id}`}>
        <IconButton
          icon="round/remove"
          label={str('action_minus_one')}
          data-testid={`qty_minus_${batch.id}`}
          onClick={onMinus}
        />
        <button type="button" className="sn-qty-stepper__val t-row-title" onClick={onToggle}>
          {amount}
        </button>
        <IconButton
          icon="round/add"
          label={str('action_plus_one')}
          data-testid={`qty_plus_${batch.id}`}
          onClick={onPlus}
        />
      </span>
    );
  }
  return (
    <button
      type="button"
      className="sn-pantry-row__amount sn-qty-pill t-row-supporting m3-state"
      aria-label={`${amount}, ${str('pantry_adjust_quantity', batch.productName)}`}
      data-testid={`qty_pill_${batch.id}`}
      onClick={onToggle}
    >
      {amount}
    </button>
  );
}

/** A staple with nothing left: "Out" in the Expired color, words and tile (DESIGN 19.6). */
function OutRow({ item, onOpen }: { item: OutItem; onOpen: (item: PantryItem) => void }) {
  const product = item.product;
  return (
    <div className="sn-segment sn-pantry-row" data-testid={`pantry_item_out_${product.id}`}>
      <div className="sn-pantry-row__front">
        <button
          type="button"
          className="sn-pantry-row__main sn-pantry-row__main--out m3-state"
          aria-label={str('row_description_out', product.name)}
          onClick={() => onOpen(item)}
        >
          <StatusTile tone="expired" icon="round/remove_circle_outline" />
          <span className="sn-pantry-row__text">
            <NameLine name={product.name} low={false} pending={false} />
            <StatusLine status={str('badge_out')} tone="expired" rest={[locationLabel(product.defaultLocation)]} />
          </span>
        </button>
      </div>
    </div>
  );
}

/** A no-break space: a second line wraps only after a "·", never inside a part ("× 2", "500 g"). */
const NBSP = ' ';

/**
 * "Tomorrow · Fridge · Opened": the status in its color and heavier, then the rest (DESIGN 19.6). No date reads like
 * the rest of the line. [amount] shows here only from 1.5x text (CSS), where it leaves the end of the row.
 */
export function StatusLine({
  status,
  tone,
  rest,
  amount = null,
  autoRestock = false,
  quiet = false,
}: {
  status: string;
  tone: StatusTone;
  rest: string[];
  amount?: string | null;
  autoRestock?: boolean;
  quiet?: boolean;
}) {
  const part = (text: string) => `${NBSP}· ${text.replaceAll(' ', NBSP)}`;
  return (
    <span className="sn-pantry-row__second t-row-supporting">
      <span className={tone === 'no-date' ? undefined : `t-row-status sn-tone--${tone}`}>{status}</span>
      {rest.map(part).join('')}
      {amount && <span className="sn-pantry-row__amount-inline">{part(amount)}</span>}
      {autoRestock && (
        <span className="sn-pantry-inline-chip sn-pantry-inline-chip--auto">
          <Icon name="round/autorenew" size={11} />
          {str('pantry_badge_auto_restock')}
        </span>
      )}
      {quiet && <span className="sn-pantry-inline-chip sn-pantry-inline-chip--quiet">{str('pantry_badge_quiet')}</span>}
    </span>
  );
}

function NameLine({ name, low, pending }: { name: string; low: boolean; pending: boolean }) {
  return (
    <span className="sn-pantry-row__name">
      <span className="t-row-title sn-pantry-row__name-text">{name}</span>
      {low && <Badge text={str('badge_low')} />}
      {pending && (
        <span className="c-on-surface-variant">
          <Icon name="round/cloud_off" size={16} label={str('pending_sync')} />
        </span>
      )}
    </span>
  );
}

/** Small pill such as Low. */
export function Badge({ text, hidden = false }: { text: string; hidden?: boolean }) {
  return (
    <span className="sn-badge t-label-medium" aria-hidden={hidden || undefined}>
      {text}
    </span>
  );
}

function PurchaseMenu({
  batch,
  isStaple,
  needsAttention,
  actions,
  onSelect,
}: {
  batch: StockBatch;
  isStaple: boolean;
  needsAttention: boolean;
  actions: BatchActions;
  onSelect?: () => void;
}) {
  const [open, setOpen] = useState(false);
  const delta = stepDelta(batch.unit);
  const useLabel =
    batch.unit === 'pcs' ? str('action_use_one') : str('action_use_amount', amountText(delta, batch.unit));
  const addLabel =
    batch.unit === 'pcs' ? str('action_add_one') : str('action_add_amount', amountText(delta, batch.unit));
  const entries: {
    label: string;
    icon: IconName;
    run: (b: StockBatch) => void;
    shown?: boolean;
    destructive?: boolean;
  }[] = [
    { label: useLabel, icon: 'round/remove', run: actions.onMinus },
    { label: addLabel, icon: 'round/add', run: actions.onPlus },
    { label: str('action_use_some'), icon: 'round/donut_large', run: actions.onUseSome },
    { label: str('action_still_good'), icon: 'round/schedule', run: actions.onStillGood, shown: needsAttention },
    {
      label: str('action_mark_opened'),
      icon: 'outlined/kitchen',
      run: actions.onOpened,
      shown: batch.openedOn === null,
    },
    { label: str('action_used_up'), icon: 'round/check', run: actions.onUsedUp },
    {
      label: str('action_used_up_and_add'),
      icon: 'round/add_shopping_cart',
      run: actions.onUsedUpAndAdd,
      shown: !isStaple,
    },
    { label: str('action_throw_away'), icon: 'round/delete_outline', run: actions.onThrowAway, destructive: true },
    { label: str('action_move'), icon: 'round/arrow_forward', run: actions.onMove },
    { label: str('action_select'), icon: 'round/checklist', run: () => onSelect?.(), shown: onSelect !== undefined },
  ];
  return (
    <span className="sn-anchor sn-pantry-row__menu">
      <IconButton
        icon="round/more_vert"
        label={str('batch_options')}
        onClick={() => setOpen(true)}
        data-testid={`menu_${batch.id}`}
      />
      <Menu open={open} onDismiss={() => setOpen(false)}>
        {entries
          .filter(({ shown }) => shown !== false)
          .map(({ label, icon, run, destructive }) => (
            <MenuItem
              key={label}
              label={label}
              leading={<Icon name={icon} />}
              destructive={destructive}
              onClick={() => {
                setOpen(false);
                run(batch);
              }}
            />
          ))}
      </Menu>
    </span>
  );
}

/** The swipe's tint, icon and words, in the row's shape: right is Used up, left is Throw away (DESIGN 19.6). */
function SwipeBackground({ direction }: { direction: 'usedUp' | 'throwAway' }) {
  const usedUp = direction === 'usedUp';
  return (
    <div className={`sn-swipe sn-swipe--${direction}`} aria-hidden>
      <Icon name={usedUp ? 'round/done' : 'round/delete_outline'} />
      <span className="t-button-medium">{str(usedUp ? 'action_used_up' : 'action_throw_away')}</span>
    </div>
  );
}

/**
 * "65 expired items" with Show or Hide: the expired backlog folded into one row of its group, the first of Use first
 * in the default view (after v1, DESIGN 19.12).
 */
export function ExpiredFoldRow({ count, shown, onToggle }: { count: number; shown: boolean; onToggle: () => void }) {
  return (
    <div className="sn-segment sn-pantry-fold" data-testid="pantry_expired_header">
      <StatusTile tone="expired" icon="round/delete_outline" />
      <span className="sn-pantry-fold__text t-row-title">{plural('pantry_expired_count', count, count)}</span>
      <Button variant="text" onClick={onToggle} data-testid="pantry_expired_toggle">
        {str(shown ? 'pantry_expired_hide' : 'pantry_expired_show')}
      </Button>
    </div>
  );
}

/** Throw away asks for a reason (DESIGN 5.2), with an optional switch to add the item to the grocery list. */
export function ThrowAwayDialog({
  name,
  showAddToGrocery = false,
  titleOverride,
  onReason,
  onDismiss,
}: {
  name: string;
  showAddToGrocery?: boolean;
  titleOverride?: string;
  onReason: (r: DiscardReason, addToGrocery: boolean) => void;
  onDismiss: () => void;
}) {
  const [addToGrocery, setAddToGrocery] = useState(false);
  return (
    <Dialog
      title={titleOverride ?? str('throw_away_title', name)}
      onDismiss={onDismiss}
      actions={
        <Button variant="text" onClick={onDismiss}>
          {str('action_cancel')}
        </Button>
      }
    >
      <div className="sn-dialog-body">
        <div role="radiogroup" className="sn-group sn-group--dialog sn-choices">
          {DISCARD_REASONS.map((reason) => (
            <label key={reason} className="sn-segment sn-choice t-body-large">
              <Radio
                name="choice"
                checked={false}
                onCheckedChange={() => {
                  onReason(reason, addToGrocery);
                  onDismiss();
                }}
              />
              {reasonLabel(reason)}
            </label>
          ))}
        </div>
        {showAddToGrocery && (
          <label className="sn-switch-row" data-testid="throw_away_add_to_list">
            <span className="t-body-medium">{str('throw_away_add_to_list')}</span>
            <Switch checked={addToGrocery} onCheckedChange={setAddToGrocery} />
          </label>
        )}
      </div>
    </Dialog>
  );
}

/** Use a custom amount of a batch (e.g. 150 g of a 500 g bag), with quick ¼ and ½ chips. */
export function UseSomeDialog({
  batch,
  onUse,
  onDismiss,
}: {
  batch: StockBatch;
  onUse: (amount: number) => void;
  onDismiss: () => void;
}) {
  const [input, setInput] = useState('');
  const [submitted, setSubmitted] = useState(false);
  const parsed = parseQuantity(input);
  const bad = parsed === null || parsed <= 0 || parsed > batch.quantity + 1e-6;
  const round = (n: number) => Math.round(n * 1000) / 1000;
  const quarter = round(batch.quantity / 4);
  const half = round(batch.quantity / 2);
  const confirm = () => {
    setSubmitted(true);
    if (bad) return;
    onUse(parsed!);
    onDismiss();
  };
  return (
    <Dialog
      title={str('use_some_title', batch.productName)}
      onDismiss={onDismiss}
      actions={
        <>
          <Button variant="text" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button variant="text" onClick={confirm} data-testid="button_use_some_confirm">
            {str('use_some_confirm')}
          </Button>
        </>
      }
    >
      <div className="sn-dialog-body">
        <TextField
          label={str('use_some_field')}
          value={input}
          onValueChange={setInput}
          inputMode="decimal"
          supportingText={str('move_amount_of', amountText(batch.quantity, batch.unit))}
          error={submitted && bad ? str('error_quantity') : undefined}
          data-testid="field_use_some"
          data-autofocus
        />
        <div className="sn-dialog-chips">
          <SpoilNotChoiceChip
            label={`¼ (${amountText(quarter, batch.unit)})`}
            selected={parsed === quarter}
            onClick={() => setInput(formatQuantity(quarter))}
            data-testid="chip_use_quarter"
          />
          <SpoilNotChoiceChip
            label={`½ (${amountText(half, batch.unit)})`}
            selected={parsed === half}
            onClick={() => setInput(formatQuantity(half))}
            data-testid="chip_use_half"
          />
        </div>
      </div>
    </Dialog>
  );
}

/**
 * Move all or part of a batch to another location; freezing or thawing offers to update the expiration date
 * (default +3 months when freezing, +3 days when thawing).
 */
export function MoveDialog({
  batch,
  today,
  customLocations = [],
  autoFreezeThawExpiry = true,
  onMove,
  onDismiss,
}: {
  batch: StockBatch;
  today: LocalDate;
  customLocations?: readonly string[];
  autoFreezeThawExpiry?: boolean;
  onMove: (location: Location, quantity: number, expiryDate: LocalDate | null) => void;
  onDismiss: () => void;
}) {
  const options = allLocations(customLocations).filter((l) => l !== batch.location);
  const [target, setTarget] = useState<Location>(options[0]!);
  const [amountInput, setAmountInput] = useState(() => formatQuantity(batch.quantity));
  const [updateExpiry, setUpdateExpiry] = useState(autoFreezeThawExpiry);
  const [submitted, setSubmitted] = useState(false);
  const autoRes = autoExpiryForMove(batch, target, today, true);
  const suggested =
    autoRes.adjustment !== 'unchanged'
      ? autoRes.expiryDate
      : ShelfLife.moveSuggestedExpiry(batch.location, target, today);
  const parsedAmount = parseQuantity(amountInput);
  const amountBad = parsedAmount === null || parsedAmount <= 0 || parsedAmount > batch.quantity + 1e-6;
  const confirm = () => {
    setSubmitted(true);
    if (amountBad) return;
    const expiry = suggested !== null && updateExpiry ? suggested : batch.expiryDate;
    onMove(target, parsedAmount!, expiry);
    onDismiss();
  };
  const expiryHint =
    suggested === null
      ? null
      : updateExpiry
        ? str(target === 'freezer' ? 'move_freeze_hint' : 'move_thaw_hint', formatDate(suggested, today))
        : batch.expiryDate !== null
          ? str('move_keeps_expiry', formatDate(batch.expiryDate, today))
          : str('move_keeps_no_expiry');
  return (
    <Dialog
      title={str('move_title')}
      onDismiss={onDismiss}
      actions={
        <>
          <Button variant="text" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button variant="text" onClick={confirm} data-testid="button_move_confirm">
            {str('action_move')}
          </Button>
        </>
      }
    >
      <div className="sn-dialog-body">
        <div role="radiogroup" className="sn-group sn-group--dialog sn-choices">
          {options.map((option) => (
            <label key={option} className="sn-segment sn-choice t-body-large" data-testid={`move_to_${option}`}>
              <Radio name="move-location" checked={target === option} onCheckedChange={() => setTarget(option)} />
              {locationLabel(option)}
            </label>
          ))}
        </div>
        <TextField
          label={str('move_amount_field')}
          value={amountInput}
          onValueChange={setAmountInput}
          inputMode="decimal"
          supportingText={str('move_amount_of', amountText(batch.quantity, batch.unit))}
          error={submitted && amountBad ? str('error_quantity') : undefined}
          data-testid="move_amount"
        />
        {suggested !== null && (
          <label className="sn-switch-row" data-testid="move_update_expiry">
            <span className="sn-switch-row__text">
              <span className="t-body-medium">{str('move_update_expiry')}</span>
              {expiryHint && <span className="t-body-small c-on-surface-variant">{expiryHint}</span>}
            </span>
            <Switch checked={updateExpiry} onCheckedChange={setUpdateExpiry} />
          </label>
        )}
      </div>
    </Dialog>
  );
}
