import { useState } from 'react';
import { plural, str } from '../../core/i18n';
import { GroceryRules, type GroceryItem } from '../../domain/grocery/models';
import type { RestockReason } from '../../domain/grocery/restock';
import type { PantryEntry } from '../../domain/grocery/service';
import { CATEGORIES, stepDelta, unitMenu, type Category, type PantryData } from '../../domain/pantry/models';
import type { QuantityUnit } from '../../domain/pantry/models';
import type { LocalDate } from '../../domain/time';
import { BottomSheet, Button, Icon, LabelChip, SelectField, Switch, TextField } from '../kit';
import {
  ExpiryField,
  FormSheetColumn,
  Halves,
  LocationChoice,
  parseQuantity,
  QuantityStepper,
} from '../pantry/ItemForm';
import {
  amountDescription,
  amountText,
  categoryLabel,
  formatDate,
  formatQuantity,
  locationLabel,
  unitLabel,
} from '../pantry/labels';
import { AddToPantryDrafts, type AddToPantryDraft, type EntryEdit, type EntryLine } from './addToPantryDrafts';
import './grocery.css';

const valid = (line: EntryLine) => line.value.skip || (parseQuantity(line.value.quantity) ?? 0) > 0;

/**
 * Done shopping (DESIGN 5.3): one line per checked item summing up what will be added (amount, location, date from
 * the product's typical shelf life). Tapping a line opens its editor: quantity, unit, quick dates, location and Skip,
 * which removes the item without adding stock. Add all adds them in one write. What the person sets is kept in
 * [draft] by item id, so the current [items] can change under it (after v1, REL-08).
 */
export function AddToPantrySheet({
  items,
  pantry,
  today,
  imperialFirst,
  draft,
  rememberedSkipped = new Set(),
  customLocations = [],
  onDraft,
  onConfirm,
  onDismiss,
}: {
  items: GroceryItem[];
  pantry: PantryData;
  today: LocalDate;
  imperialFirst: boolean;
  draft: AddToPantryDraft;
  /** Normalized grocery nameKeys previously skipped on this device (pre-checked as Skip). */
  rememberedSkipped?: ReadonlySet<string>;
  customLocations?: readonly string[];
  onDraft: (change: (draft: AddToPantryDraft) => AddToPantryDraft) => void;
  onConfirm: (entries: PantryEntry[], skipped: GroceryItem[]) => void;
  onDismiss: () => void;
}) {
  // The current items with the edits kept for them: a check-off elsewhere adds a line and keeps the others.
  const lines = AddToPantryDrafts.lines(items, pantry, today, draft, rememberedSkipped);
  const count = lines.filter((l) => !l.value.skip).length;
  const label =
    count === 0
      ? str('grocery_remove_skipped')
      : count === lines.length && count > 1
        ? plural('grocery_add_all_to_pantry', count, count)
        : plural('grocery_add_to_pantry', count, count);
  const confirm = () => {
    if (!lines.every(valid)) {
      // Show what needs fixing.
      const wrong = lines.filter((l) => !valid(l)).map((l) => l.item.id);
      onDraft((d) => AddToPantryDrafts.setExpanded(d, wrong, true));
      return;
    }
    onConfirm(
      lines
        .filter((l) => !l.value.skip)
        .map((l) => ({
          item: l.item,
          quantity: parseQuantity(l.value.quantity)!,
          unit: l.value.unit,
          expiryDate: l.value.expiry,
          location: l.value.location,
          dateType: 'use_by',
          estimated: l.estimated,
        })),
      lines.filter((l) => l.value.skip).map((l) => l.item),
    );
  };
  return (
    <BottomSheet label={str('grocery_add_to_pantry_title')} onDismiss={onDismiss} testId="sheet_add_to_pantry">
      <FormSheetColumn
        look
        title={str('grocery_add_to_pantry_title')}
        supporting={
          <p className="t-body-medium c-on-surface-variant sn-grocery-reason">{str('grocery_add_to_pantry_help')}</p>
        }
        button={
          <Button primary onClick={confirm} data-testid="button_confirm_add_to_pantry">
            {label}
          </Button>
        }
      >
        <div className="sn-entries">
          {lines.map((line) => (
            <EntryRow
              key={line.item.id}
              line={line}
              today={today}
              imperialFirst={imperialFirst}
              customLocations={customLocations}
              onChange={(change) =>
                onDraft((d) => AddToPantryDrafts.setEdit(d, line.item.id, { ...line.value, ...change }))
              }
              onToggle={() => onDraft((d) => AddToPantryDrafts.setExpanded(d, [line.item.id], !line.expanded))}
            />
          ))}
        </div>
      </FormSheetColumn>
    </BottomSheet>
  );
}

/** What a line of "Add several items" adds to the pantry: "2 · Fridge · expires ~Oct 26". */
export const pantryEntrySummary = (e: PantryEntry, today: LocalDate): string =>
  str(
    'grocery_entry_summary',
    amountText(e.quantity, e.unit),
    locationLabel(e.location),
    entryDate({ expiry: e.expiryDate, estimated: e.estimated ?? false }, today),
  );

/** "expires Oct 26"; while it is the app's estimate "expires ~Oct 26", or spoken "expires Oct 26, estimated". */
function entryDate(d: { expiry: LocalDate | null; estimated: boolean }, today: LocalDate, spoken = false): string {
  if (d.expiry === null) return str('status_no_date');
  const date = formatDate(d.expiry, today);
  const text = str('grocery_entry_expires', d.estimated && !spoken ? str('chip_estimated', date) : date);
  return d.estimated && spoken ? str('status_estimated', text) : text;
}

/** "2 · Fridge · expires Oct 26", "Skipped" or the problem, for one line of the sheet. */
function summary(d: EntryEdit & { estimated: boolean }, today: LocalDate): string {
  if (d.skip) return str('grocery_entry_skipped');
  const quantity = parseQuantity(d.quantity);
  if (quantity === null || quantity <= 0) return str('error_quantity');
  const date = entryDate(d, today);
  return str('grocery_entry_summary', amountText(quantity, d.unit), locationLabel(d.location), date);
}

/**
 * The line for VoiceOver, one sentence (after v1, review A11Y-07): "Apples, 6 pieces, Fridge, expires Nov 23", or with
 * "Skipped" or the problem in place of the details.
 */
function entryDescription(d: EntryEdit & { item: { name: string }; estimated: boolean }, today: LocalDate): string {
  const quantity = parseQuantity(d.quantity);
  if (d.skip || quantity === null || quantity <= 0) return `${d.item.name}, ${summary(d, today)}`;
  return str(
    'row_description',
    d.item.name,
    amountDescription(quantity, d.unit),
    locationLabel(d.location),
    entryDate(d, today, true),
  );
}

function EntryRow({
  line,
  today,
  imperialFirst,
  customLocations = [],
  onChange,
  onToggle,
}: {
  line: EntryLine;
  today: LocalDate;
  imperialFirst: boolean;
  customLocations?: readonly string[];
  onChange: (change: Partial<EntryEdit>) => void;
  onToggle: () => void;
}) {
  const id = line.item.id;
  const draft = {
    ...line.value,
    item: line.item,
    expanded: line.expanded,
    unitLocked: line.unitLocked,
    estimated: line.estimated,
  };
  const quantity = parseQuantity(draft.quantity);
  return (
    <div className="sn-entry" data-testid={`entry_${id}`}>
      <button
        type="button"
        className="sn-entry__summary m3-state"
        aria-expanded={draft.expanded}
        aria-label={`${entryDescription(draft, today)}. ${str(draft.expanded ? 'grocery_entry_done' : 'grocery_entry_edit')}`}
        onClick={onToggle}
      >
        <span className="sn-entry__text">
          <span className="sn-entry__name-row">
            <span className="t-row-title">{draft.item.name}</span>
            {line.unsure && !draft.skip && <LabelChip text={str('grocery_check_chip')} kind="source" />}
            {line.remembered && !draft.skip && <LabelChip text={str('grocery_remembered_chip')} kind="person" />}
          </span>
          <span className={`t-row-supporting ${valid(line) ? 'c-on-surface-variant' : 'c-error'}`}>
            {summary(draft, today)}
          </span>
        </span>
        <Icon name={draft.expanded ? 'round/expand_less' : 'round/expand_more'} />
      </button>
      {draft.expanded && (
        <div className="sn-entry__editor">
          <label className="sn-entry__skip">
            <span className="t-body-medium c-on-surface-variant sn-entry__skip-help">{str('grocery_skip_help')}</span>
            <span className="t-row-title">{str('grocery_skip')}</span>
            <Switch
              checked={draft.skip}
              onCheckedChange={(skip) => onChange({ skip })}
              data-testid={`entry_skip_${id}`}
            />
          </label>
          {!draft.skip && (
            <>
              {/* The same stepper and unit as Add item (DESIGN 20.10). */}
              <Halves>
                <QuantityStepper
                  value={draft.quantity}
                  onChange={(q) => onChange({ quantity: q })}
                  error={quantity === null || quantity <= 0 ? str('error_quantity') : undefined}
                  step={stepDelta(draft.unit)}
                  testId={`entry_quantity_${id}`}
                />
                <SelectField
                  label={str('field_unit')}
                  value={draft.unit}
                  options={unitMenu(imperialFirst)}
                  optionLabel={unitLabel}
                  onPick={(unit) => onChange({ unit })}
                  disabled={draft.unitLocked}
                  supportingText={draft.unitLocked ? str('unit_locked_short') : undefined}
                />
              </Halves>
              {/* Calendar date picker + context-aware quick dates (same as Add item). */}
              <ExpiryField
                value={draft.expiry}
                today={today}
                location={draft.location}
                category={line.category}
                onChange={(expiry) => onChange({ expiry })}
                testId={`entry_expiry_${id}`}
              />
              <LocationChoice
                selected={draft.location}
                customLocations={customLocations}
                onPick={(location) => onChange({ location })}
              />
            </>
          )}
        </div>
      )}
    </div>
  );
}

/** Name (after v1), quantity, unit, note and aisle of one item. */
export function EditGroceryItemSheet({
  item,
  reason = null,
  imperialFirst,
  onSave,
  onDismiss,
}: {
  item: GroceryItem;
  /** Why the app put it here (after v1, UX-08): the row says only "Added automatically". */
  reason?: RestockReason | null;
  imperialFirst: boolean;
  onSave: (edit: {
    name: string;
    quantity: number | null;
    unit: QuantityUnit | null;
    note: string | null;
    category: Category | null;
  }) => void;
  onDismiss: () => void;
}) {
  const [name, setName] = useState(item.name);
  const [quantity, setQuantity] = useState(item.quantity === null ? '' : formatQuantity(item.quantity));
  const [unit, setUnit] = useState<QuantityUnit>(item.unit ?? 'pcs');
  const [note, setNote] = useState(item.note ?? '');
  const [category, setCategory] = useState<Category>(item.category ?? 'other');
  const qty = quantity.trim() === '' ? null : parseQuantity(quantity);
  const qtyError = quantity.trim() !== '' && (qty === null || qty <= 0) ? str('error_quantity') : undefined;
  return (
    <BottomSheet label={str('grocery_edit_item', item.name)} onDismiss={onDismiss} testId="sheet_edit_grocery_item">
      <FormSheetColumn
        look
        title={str('grocery_edit_item', item.name)}
        supporting={
          reason && (
            <p className="t-body-medium c-on-surface-variant sn-grocery-reason" data-testid="grocery_auto_reason">
              {reasonText(reason)}
            </p>
          )
        }
        button={
          <Button
            primary
            data-testid="button_save_grocery_item"
            onClick={() => {
              if (qtyError || name.trim() === '') return;
              onSave({ name, quantity: qty, unit: qty !== null ? unit : null, note, category });
            }}
          >
            {str('action_save')}
          </Button>
        }
      >
        <TextField
          label={str('field_name')}
          value={name}
          onValueChange={(v) => setName(v.slice(0, GroceryRules.MAX_NAME_LENGTH))}
          error={name.trim() === '' ? str('error_name_required') : undefined}
          autoCapitalize="words"
          enterKeyHint="next"
        />
        <Halves>
          <TextField
            label={str('field_quantity')}
            value={quantity}
            onValueChange={setQuantity}
            error={qtyError}
            inputMode="decimal"
            enterKeyHint="next"
          />
          <SelectField
            label={str('field_unit')}
            value={unit}
            options={unitMenu(imperialFirst)}
            optionLabel={unitLabel}
            onPick={setUnit}
          />
        </Halves>
        <SelectField
          label={str('field_category')}
          value={category}
          options={CATEGORIES}
          optionLabel={categoryLabel}
          onPick={setCategory}
        />
        <TextField
          label={str('field_notes')}
          value={note}
          onValueChange={(v) => setNote(v.slice(0, GroceryRules.MAX_NOTE_LENGTH))}
          autoCapitalize="sentences"
        />
      </FormSheetColumn>
    </BottomSheet>
  );
}

/** "Added automatically: you have 0 and keep at least 2." (after v1, UX-08) */
function reasonText(reason: RestockReason): string {
  return reason.kind === 'low'
    ? str('grocery_auto_reason', amountText(reason.have, reason.unit), amountText(reason.keepAtLeast, reason.unit))
    : str('grocery_auto_reason_gone');
}
