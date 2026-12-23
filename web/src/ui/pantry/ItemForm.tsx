import { useEffect, useId, useRef, useState, type ReactNode, type Ref } from 'react';
import { str, type StringId } from '../../core/i18n';
import {
  CATEGORIES,
  defaultLocationFor,
  isBuiltinLocation,
  LOCATIONS,
  PantryLimits,
  stepDelta,
  unitMenu,
  type Category,
  type Location,
  type Product,
  type QuantityUnit,
  type StockBatch,
} from '../../domain/pantry/models';
import { guessCategoryForNewProduct } from '../../domain/grocery/aisles';
import { FoodLife } from '../../domain/grocery/foodLife';
import type { GroceryList } from '../../domain/grocery/models';
import { Amounts } from '../../domain/pantry/amounts';
import { NameKey, ShelfLife } from '../../domain/pantry/rules';
import { itemEditOf, rebaseEdit, type ItemEditBase } from '../../domain/pantry/edit-watch';
import type { ItemEdit, StockDraft } from '../../domain/pantry/service';
import { addDays, addMonths, type LocalDate } from '../../domain/time';
import { isLargeText } from '../../theme/textScale';
import {
  BottomSheet,
  Button,
  ConnectedButtonGroup,
  DatePickerDialog,
  Icon,
  Menu,
  MenuItem,
  SelectField,
  SpoilNotChoiceChip,
  StepButton,
  Switch,
  TextField,
} from '../kit';
import { FieldMessage } from '../kit/TextField';
import {
  categoryLabel,
  formatDate,
  formatFullDate,
  formatQuantity,
  locationLabel,
  statusText,
  unitLabel,
} from './labels';
import './form.css';

/** Parses a typed quantity; accepts "1,5" as well as "1.5", and the phone's own digits (Amounts). */
export const parseQuantity = (text: string): number | null => Amounts.parse(text);

type FormState = {
  name: string;
  quantity: string;
  unit: QuantityUnit;
  category: Category;
  /** Category was picked by hand, so the aisle guess no longer changes it (after v1, UX-09). */
  categoryChosen?: boolean;
  /** Location was picked by hand (or filled from an existing product), so category changes no longer move it. */
  locationChosen?: boolean;
  /** Expiry was set or cleared by hand, so changing location no longer overwrites it with a shelf-life suggestion. */
  expiryEdited?: boolean;
  expiry: LocalDate | null;
  location: Location;
  autoAdd: boolean;
  keepAtLeast: string;
  buyQuantity: string;
  preferredListId: string | null;
  /** Always have this; only the Edit window shows it. */
  alwaysHave?: boolean;
  submitted: boolean;
};

const emptyForm = (): FormState => ({
  name: '',
  quantity: '1',
  unit: 'pcs',
  category: 'other',
  categoryChosen: false,
  locationChosen: false,
  expiryEdited: false,
  expiry: null,
  location: 'fridge',
  autoAdd: false,
  keepAtLeast: '',
  buyQuantity: '',
  preferredListId: null,
  submitted: false,
});

function fillFrom(form: FormState, product: Product, today: LocalDate): FormState {
  const days = ShelfLife.suggestDays(product, product.defaultLocation);
  return {
    ...form,
    name: product.name,
    unit: product.unit,
    location: product.defaultLocation,
    category: product.category,
    categoryChosen: true,
    locationChosen: true,
    expiryEdited: false,
    expiry: days !== null ? addDays(today, days) : form.expiry,
    autoAdd: product.autoAddToGrocery,
    keepAtLeast: product.minQuantity !== null ? formatQuantity(product.minQuantity) : '',
    buyQuantity: product.buyQuantity !== null ? formatQuantity(product.buyQuantity) : '',
    preferredListId: product.preferredListId ?? null,
  };
}

const optional = (text: string) => (text.trim() === '' ? null : parseQuantity(text));
const cleanName = (form: FormState) => NameKey.clean(form.name);
const nameOk = (form: FormState) => cleanName(form) !== '' && cleanName(form).length <= PantryLimits.MAX_NAME_LENGTH;
/** With auto-add on, Keep at least is required and above 0. */
const minOk = (form: FormState) => !form.autoAdd || (optional(form.keepAtLeast) ?? 0) > 0;
const buyOk = (form: FormState) =>
  !form.autoAdd || form.buyQuantity.trim() === '' || (optional(form.buyQuantity) ?? 0) > 0;

export type InitialItem = {
  name: string;
  category: Category;
  location: Location;
  expiry: LocalDate | null;
};

/**
 * The Add item sheet (DESIGN 5.2). Choosing an existing product fills unit, category, location, the expiry date from
 * its typical shelf life, and its grocery settings; [prefill] opens it for a product, such as an Out staple, and
 * [initial] seeds a fresh item (e.g. leftovers after cooking).
 */
export function AddItemSheet({
  products,
  productsWithStock,
  today,
  imperialFirst,
  prefill,
  initial = null,
  groceryLists = [],
  customLocations = [],
  paneHost = null,
  onSave,
  onSaveAndAddAnother,
  onAddMany,
  onDismiss,
}: {
  products: Product[];
  productsWithStock: Set<string>;
  today: LocalDate;
  imperialFirst: boolean;
  prefill: Product | null;
  initial?: InitialItem | null;
  groceryLists?: GroceryList[];
  customLocations?: readonly string[];
  paneHost?: HTMLElement | null;
  onSave: (draft: StockDraft) => void;
  /** Optional rapid-entry action: saves the item, resets the form, and keeps the sheet open. */
  onSaveAndAddAnother?: (draft: StockDraft) => void;
  /** Opens "Add several items" instead. */
  onAddMany?: () => void;
  onDismiss: () => void;
}) {
  const [form, setForm] = useState<FormState>(() => {
    if (prefill) return fillFrom(emptyForm(), prefill, today);
    if (initial) {
      return {
        ...emptyForm(),
        name: initial.name,
        category: initial.category,
        location: initial.location,
        expiry: initial.expiry,
        categoryChosen: true,
        locationChosen: true,
        expiryEdited: initial.expiry !== null,
      };
    }
    return emptyForm();
  });
  const nameRef = useRef<HTMLInputElement>(null);
  const match = products.find((p) => p.nameKey === NameKey.of(form.name));
  const unitLockedTo = match && productsWithStock.has(match.id) ? match.unit : null;
  // A new name takes the aisle Groceries would guess (after v1, UX-09) and its default storage location, until either
  // is picked by hand; a product chosen from the suggestions brings its own.
  const setGuessing = (next: FormState) => {
    const isNew = !products.some((p) => p.nameKey === NameKey.of(next.name));
    if (next.name !== form.name && !next.categoryChosen && isNew) {
      const category = guessCategoryForNewProduct(next.name, products);
      setForm({
        ...next,
        category,
        location: next.locationChosen ? next.location : defaultLocationFor(category),
      });
      return;
    }
    if (next.category !== form.category && !next.locationChosen && isNew) {
      setForm({ ...next, location: defaultLocationFor(next.category) });
      return;
    }
    if (next.location !== form.location && match && !next.expiryEdited) {
      const days = ShelfLife.suggestDays(match, next.location);
      if (days !== null) {
        setForm({ ...next, expiry: addDays(today, days) });
        return;
      }
    }
    setForm(next);
  };
  const submit = (addAnother: boolean) => {
    const qty = parseQuantity(form.quantity);
    setForm({ ...form, submitted: true });
    if (!nameOk(form) || qty === null || qty <= 0 || !minOk(form) || !buyOk(form)) return;
    const draft: StockDraft = {
      name: cleanName(form),
      quantity: qty,
      unit: unitLockedTo ?? form.unit,
      expiryDate: form.expiry,
      dateType: 'use_by',
      location: form.location,
      category: form.category,
      minQuantity: form.autoAdd ? optional(form.keepAtLeast) : null,
      autoAddToGrocery: form.autoAdd,
      buyQuantity: form.autoAdd ? optional(form.buyQuantity) : null,
      preferredListId: form.preferredListId,
    };
    if (addAnother && onSaveAndAddAnother) {
      onSaveAndAddAnother(draft);
      setForm(emptyForm());
      requestAnimationFrame(() => nameRef.current?.focus());
    } else {
      onSave(draft);
    }
  };
  return (
    <BottomSheet label={str('add_item_title')} onDismiss={onDismiss} testId="sheet_add_item" paneHost={paneHost}>
      <FormSheetColumn
        look
        title={str('add_item_title')}
        button={
          <div className="sn-form-sheet__buttons">
            <Button primary onClick={() => submit(false)} data-testid="button_save_item">
              {str('action_add_item')}
            </Button>
            {prefill === null && onSaveAndAddAnother && (
              <Button variant="text" full large onClick={() => submit(true)} data-testid="button_save_and_add_another">
                {str('action_save_and_add_another')}
              </Button>
            )}
          </div>
        }
      >
        {prefill === null && onAddMany && (
          <Button variant="text" large className="t-button-medium" onClick={onAddMany} data-testid="button_add_many">
            <Icon name="round/mic" />
            {str('add_many_title')}
          </Button>
        )}
        <ItemFields
          form={form}
          setForm={setGuessing}
          products={products}
          today={today}
          imperialFirst={imperialFirst}
          unitLockedTo={unitLockedTo}
          groceryLists={groceryLists}
          customLocations={customLocations}
          onChooseProduct={(p) => setForm(fillFrom(form, p, today))}
          allowZero={false}
          // The keyboard opens on Name (after v1, UX-09), except for a product chosen beforehand (an Out row).
          focusName={prefill === null}
          nameInputRef={nameRef}
        />
      </FormSheetColumn>
    </BottomSheet>
  );
}

/**
 * The Edit window, the same form as Add: the purchase's quantity, date and location, and its product's name, unit,
 * category and grocery settings. The unit can change only when this is the product's only purchase.
 */
/**
 * The Edit window on `batch` and its `product`, as it compares with them (`base`, DESIGN 9.4). When someone else
 * changed the item (`changed`, the item as it is now), it keeps the draft and says so (9.2); Review shows the item as
 * it is now with this person's changes kept, and hands `changed` to `onReviewed`.
 */
export function EditItemSheet({
  batch,
  product,
  canChangeUnit,
  today,
  imperialFirst,
  groceryLists = [],
  customLocations = [],
  onSave,
  onDismiss,
  base = itemEditOf({ batch, product }),
  changed = null,
  changedBy = null,
  onReviewed = () => undefined,
  paneHost = null,
}: {
  batch: StockBatch;
  product: Product | null;
  canChangeUnit: boolean;
  today: LocalDate;
  imperialFirst: boolean;
  groceryLists?: GroceryList[];
  customLocations?: readonly string[];
  onSave: (edit: ItemEdit) => void;
  onDismiss: () => void;
  base?: ItemEdit;
  changed?: ItemEditBase | null;
  changedBy?: string | null;
  onReviewed?: (live: ItemEditBase) => void;
  paneHost?: HTMLElement | null;
}) {
  const [form, setForm] = useState<FormState>({
    name: product?.name ?? batch.productName,
    quantity: formatQuantity(batch.quantity),
    unit: product?.unit ?? batch.unit,
    category: product?.category ?? batch.category,
    categoryChosen: true,
    locationChosen: true,
    expiry: batch.expiryDate,
    location: batch.location,
    autoAdd: product?.autoAddToGrocery === true,
    keepAtLeast: product?.minQuantity != null ? formatQuantity(product.minQuantity) : '',
    buyQuantity: product?.buyQuantity != null ? formatQuantity(product.buyQuantity) : '',
    preferredListId: product?.preferredListId ?? null,
    alwaysHave: product?.alwaysHave === true,
    submitted: false,
  });
  const save = () => {
    const qty = parseQuantity(form.quantity);
    setForm({ ...form, submitted: true });
    if (!nameOk(form) || qty === null || qty < 0 || !minOk(form) || !buyOk(form)) return;
    onSave({
      name: cleanName(form),
      quantity: qty,
      unit: form.unit,
      category: form.category,
      expiryDate: form.expiry,
      location: form.location,
      autoAddToGrocery: form.autoAdd,
      minQuantity: form.autoAdd ? optional(form.keepAtLeast) : null,
      buyQuantity: form.autoAdd ? optional(form.buyQuantity) : null,
      preferredListId: form.preferredListId,
      alwaysHave: form.alwaysHave === true,
    });
  };
  const title = str('edit_item_title', product?.name ?? batch.productName);
  return (
    <BottomSheet label={title} onDismiss={onDismiss} testId="sheet_edit_item" paneHost={paneHost}>
      <FormSheetColumn
        look
        title={title}
        button={
          <Button primary onClick={save} data-testid="button_save_item">
            {str('action_save')}
          </Button>
        }
      >
        {changed && (
          <ChangedNotice
            text={changedBy !== null ? str('edit_changed_by', changedBy) : str('edit_changed')}
            onReview={() => {
              setForm(review(form, base, changed));
              onReviewed(changed);
            }}
          />
        )}
        <ItemFields
          form={form}
          setForm={setForm}
          products={[]}
          today={today}
          imperialFirst={imperialFirst}
          unitLockedTo={canChangeUnit ? null : (product?.unit ?? batch.unit)}
          groceryLists={groceryLists}
          customLocations={customLocations}
          onChooseProduct={() => undefined}
          allowZero
        />
        <AlwaysHaveRow checked={form.alwaysHave === true} onChange={(alwaysHave) => setForm({ ...form, alwaysHave })} />
      </FormSheetColumn>
    </BottomSheet>
  );
}

/** "Sam changed this item." with Review (DESIGN 9.2); the words say it, not a color (6.8). */
function ChangedNotice({ text, onReview }: { text: string; onReview: () => void }) {
  return (
    <div className="sn-form__notice" role="status" data-testid="notice_item_changed">
      <Icon name="round/sync" size={20} />
      <span className="sn-form__notice-text">{text}</span>
      <Button variant="text" onClick={onReview} data-testid="button_review_changes">
        {str('action_review')}
      </Button>
    </div>
  );
}

/**
 * Review: the fields the person didn't touch take the item's values as they are now (`live`); the ones they changed
 * keep theirs, and a changed quantity keeps its difference (rebaseEdit).
 */
function review(form: FormState, base: ItemEdit, live: ItemEditBase): FormState {
  const now = itemEditOf(live);
  const qty = parseQuantity(form.quantity);
  const draft: ItemEdit = {
    name: form.name,
    quantity: qty ?? base.quantity,
    unit: form.unit,
    category: form.category,
    expiryDate: form.expiry,
    location: form.location,
    autoAddToGrocery: form.autoAdd,
    minQuantity: form.autoAdd ? optional(form.keepAtLeast) : null,
    buyQuantity: form.autoAdd ? optional(form.buyQuantity) : null,
    preferredListId: form.preferredListId,
    alwaysHave: form.alwaysHave === true,
  };
  const rebased = rebaseEdit(draft, base, now);
  const keepUntouched =
    draft.autoAddToGrocery === base.autoAddToGrocery &&
    draft.minQuantity === base.minQuantity &&
    draft.buyQuantity === base.buyQuantity;
  return {
    ...form,
    name: rebased.name,
    quantity: qty !== null ? formatQuantity(rebased.quantity) : form.quantity,
    unit: rebased.unit,
    category: rebased.category,
    expiry: rebased.expiryDate,
    location: rebased.location,
    preferredListId: rebased.preferredListId ?? null,
    alwaysHave: rebased.alwaysHave === true,
    ...(keepUntouched
      ? {
          autoAdd: now.autoAddToGrocery,
          keepAtLeast: live.product?.minQuantity != null ? formatQuantity(live.product.minQuantity) : '',
          buyQuantity: live.product?.buyQuantity != null ? formatQuantity(live.product.buyQuantity) : '',
        }
      : {}),
  };
}

/**
 * Scrollable fields with the save button pinned below them, so saving never needs a scroll. With [look], a sheet of
 * the 2026-11 look (DESIGN 19.11, step 3): the title in the sheet title style, 20 px from the sides, 18 px between
 * fields; the other sheets take it with their steps.
 */
export function FormSheetColumn({
  title,
  button,
  children,
  supporting,
  look = false,
}: {
  title: string;
  button: ReactNode;
  children: ReactNode;
  /** A line right under the title (DESIGN 20.6). */
  supporting?: ReactNode;
  look?: boolean;
}) {
  return (
    <div className={`sn-form-sheet ${look ? 'sn-form-sheet--look' : ''}`}>
      <div className="sn-form-sheet__fields">
        <div className="sn-form-sheet__title">
          <h2 className={look ? 't-sheet-title' : 't-headline-small'}>{title}</h2>
          {supporting}
        </div>
        {children}
      </div>
      <div className="sn-form-sheet__button">{button}</div>
    </div>
  );
}

/** Name, quantity, unit, date, location, category, and Add to grocery list automatically. */
function ItemFields({
  form,
  setForm,
  products,
  today,
  imperialFirst,
  unitLockedTo,
  groceryLists = [],
  customLocations = [],
  onChooseProduct,
  allowZero,
  focusName = false,
  nameInputRef,
}: {
  form: FormState;
  setForm: (f: FormState) => void;
  products: Product[];
  today: LocalDate;
  imperialFirst: boolean;
  unitLockedTo: QuantityUnit | null;
  groceryLists?: GroceryList[];
  customLocations?: readonly string[];
  onChooseProduct: (p: Product) => void;
  allowZero: boolean;
  focusName?: boolean;
  nameInputRef?: Ref<HTMLInputElement>;
}) {
  const set = (patch: Partial<FormState>) => setForm({ ...form, ...patch });
  const name = cleanName(form);
  const nameError = !form.submitted
    ? undefined
    : name === ''
      ? str('error_name_required')
      : name.length > PantryLimits.MAX_NAME_LENGTH
        ? str('error_name_80')
        : undefined;
  const qty = parseQuantity(form.quantity);
  const qtyBad = qty === null || (allowZero ? qty < 0 : qty <= 0);
  const effectiveUnit = unitLockedTo ?? form.unit;
  const suggestedDays =
    form.expiry === null && !allowZero ? FoodLife.days(form.name, form.category, form.location) : null;
  return (
    <>
      <NameField
        value={form.name}
        onChange={(v) => set({ name: v })}
        products={products}
        error={nameError}
        onChoose={onChooseProduct}
        focus={focusName}
        inputRef={nameInputRef}
      />
      <Halves>
        <QuantityStepper
          value={form.quantity}
          onChange={(v) => set({ quantity: v })}
          error={form.submitted && qtyBad ? str('error_quantity') : undefined}
          step={stepDelta(effectiveUnit)}
        />
        <SelectField
          label={str('field_unit')}
          value={effectiveUnit}
          options={unitMenu(imperialFirst)}
          optionLabel={unitLabel}
          onPick={(unit) => set({ unit })}
          disabled={unitLockedTo !== null}
          supportingText={unitLockedTo !== null ? str('unit_locked_short') : undefined}
          testId="field_unit"
        />
      </Halves>
      <ExpiryField
        value={form.expiry}
        today={today}
        location={form.location}
        category={form.category}
        suggestedDays={suggestedDays}
        onChange={(expiry) => set({ expiry, expiryEdited: true })}
      />
      <LocationChoice
        selected={form.location}
        customLocations={customLocations}
        onPick={(location) => set({ location, locationChosen: true })}
      />
      {/* Usually filled in from the product or the name, so they come after what changes every time. */}
      <Halves>
        <SelectField
          label={str('field_category')}
          value={form.category}
          options={CATEGORIES}
          optionLabel={categoryLabel}
          onPick={(category) => set({ category, categoryChosen: true })}
          testId="field_category"
        />
        <DefaultListField
          preferredListId={form.preferredListId}
          groceryLists={groceryLists}
          onPick={(preferredListId) => set({ preferredListId })}
        />
      </Halves>
      <KeepInStockFields form={form} set={set} step={stepDelta(effectiveUnit)} />
    </>
  );
}

/**
 * Two controls that belong together, each half of the row (DESIGN 20.10). Stacked from 1.5x text, and where half the
 * row is too narrow for a stepper (form.css).
 */
export function Halves({ children }: { children: ReactNode }) {
  return <div className={`sn-halves ${isLargeText() ? 'sn-halves--stacked' : ''}`}>{children}</div>;
}

/**
 * The list Keep some in stock and Low stock add the product to (DESIGN 20.10), shown also with one list. The
 * household's default list is stored as null, so the product follows the default when it changes.
 */
function DefaultListField({
  preferredListId,
  groceryLists,
  onPick,
}: {
  preferredListId: string | null;
  groceryLists: GroceryList[];
  onPick: (listId: string | null) => void;
}) {
  const others = groceryLists.filter((l) => !l.isDefault);
  return (
    <SelectField
      label={str('field_preferred_list')}
      value={others.find((l) => l.id === preferredListId)?.id ?? ''}
      options={['', ...others.map((l) => l.id)]}
      optionLabel={(id) =>
        groceryLists.find((l) => (id === '' ? l.isDefault : l.id === id))?.name ?? str('tab_groceries')
      }
      onPick={(id) => onPick(id === '' ? null : id)}
      testId="field_preferred_list"
    />
  );
}

/**
 * Keep some in stock (DESIGN 20.10): a switch row, and while it is on Keep at least and Buy, which scroll into view
 * when it is turned on. An empty Buy means "not set" (the restock rule then works the amount out).
 */
function KeepInStockFields({
  form,
  set,
  step,
}: {
  form: FormState;
  set: (patch: Partial<FormState>) => void;
  step: number;
}) {
  const id = useId();
  const steppers = useRef<HTMLDivElement>(null);
  const turnedOn = useRef(false);
  useEffect(() => {
    if (form.autoAdd && turnedOn.current) steppers.current?.scrollIntoView({ block: 'nearest' });
    turnedOn.current = false;
  }, [form.autoAdd]);
  return (
    <>
      <label className="sn-switch-row sn-switch-row--card" data-testid="switch_auto_add">
        <span className="sn-switch-row__text">
          <span className="t-row-title" id={`${id}-auto-add`}>
            {str('field_auto_add')}
          </span>
          <span className="t-row-supporting c-on-surface-variant" id={`${id}-auto-add-help`}>
            {str('field_auto_add_help')}
          </span>
        </span>
        <Switch
          checked={form.autoAdd}
          aria-labelledby={`${id}-auto-add`}
          aria-describedby={`${id}-auto-add-help`}
          onCheckedChange={(autoAdd) => {
            turnedOn.current = autoAdd;
            set({ autoAdd });
          }}
        />
      </label>
      {form.autoAdd && (
        <div ref={steppers}>
          <Halves>
            <QuantityStepper
              label={str('field_keep_at_least')}
              showLabel
              value={form.keepAtLeast}
              onChange={(keepAtLeast) => set({ keepAtLeast })}
              error={form.submitted && !minOk(form) ? str('error_keep_at_least') : undefined}
              step={step}
              // It has to be above 0, so − stops at the last amount that is.
              belowStep={form.keepAtLeast}
              testId="field_keep_at_least"
            />
            <QuantityStepper
              label={str('field_buy_quantity')}
              showLabel
              value={form.buyQuantity}
              onChange={(buyQuantity) => set({ buyQuantity })}
              error={form.submitted && !buyOk(form) ? str('error_number') : undefined}
              step={step}
              belowStep=""
              testId="field_buy_quantity"
            />
          </Halves>
        </div>
      )}
    </>
  );
}

/** "Always have this" (DESIGN 5.2): recipes leave the product unticked. */
function AlwaysHaveRow({ checked, onChange }: { checked: boolean; onChange: (on: boolean) => void }) {
  const id = useId();
  return (
    <label className="sn-switch-row sn-switch-row--card" data-testid="switch_always_have">
      <span className="sn-switch-row__text">
        <span className="t-row-title" id={id}>
          {str('field_always_have')}
        </span>
        <span className="t-row-supporting c-on-surface-variant" id={`${id}-help`}>
          {str('field_always_have_help')}
        </span>
      </span>
      <Switch checked={checked} aria-labelledby={id} aria-describedby={`${id}-help`} onCheckedChange={onChange} />
    </label>
  );
}

/** Name with suggestions from existing products, case-insensitive (DESIGN 5.2). */
function NameField({
  value,
  onChange,
  products,
  error,
  onChoose,
  focus = false,
  inputRef,
}: {
  value: string;
  onChange: (v: string) => void;
  products: Product[];
  error?: string;
  onChoose: (p: Product) => void;
  /** Takes the focus when the sheet opens (BottomSheet's data-autofocus). */
  focus?: boolean;
  inputRef?: Ref<HTMLInputElement>;
}) {
  const [open, setOpen] = useState(false);
  const key = NameKey.of(value);
  const suggestions =
    key === ''
      ? []
      : products
          .filter((p) => p.nameKey.includes(key) && p.nameKey !== key)
          .sort((a, b) => Number(!a.nameKey.startsWith(key)) - Number(!b.nameKey.startsWith(key)))
          .slice(0, 5);
  return (
    <div className="sn-anchor sn-name-field">
      <TextField
        inputRef={inputRef}
        label={str('field_name')}
        value={value}
        onValueChange={(v) => {
          onChange(v);
          setOpen(true);
        }}
        autoCapitalize="words"
        autoComplete="off"
        error={error}
        data-testid="field_name"
        data-autofocus={focus || undefined}
      />
      <Menu
        open={open && suggestions.length > 0}
        onDismiss={() => setOpen(false)}
        align="start"
        focusFirst={false}
        minWidth={200}
      >
        {suggestions.map((p) => (
          <MenuItem
            key={p.id}
            label={p.name}
            onClick={() => {
              onChoose(p);
              setOpen(false);
            }}
          />
        ))}
      </Menu>
    </div>
  );
}

/**
 * Quantity as a stepper (DESIGN 20.6): − and + joined to the typed amount, as wide as its half of the row. Its name is
 * read, and written above it with [showLabel]; next to the Unit field its value stands where Unit's label does.
 * Decimals allowed (5.2). [belowStep] is what − leaves when nothing would be left.
 */
export function QuantityStepper({
  value,
  onChange,
  error,
  step = 1,
  belowStep = '0',
  label = str('field_quantity'),
  showLabel = false,
  testId = 'field_quantity',
}: {
  value: string;
  onChange: (v: string) => void;
  error?: string;
  step?: number;
  belowStep?: string;
  label?: string;
  showLabel?: boolean;
  testId?: string;
}) {
  const id = useId();
  const round = (n: number) => Math.round(n * 1000) / 1000;
  const minus = () => {
    const amount = parseQuantity(value);
    if (amount === null) return;
    const less = round(amount - step);
    onChange(less > 0 ? formatQuantity(less) : belowStep);
  };
  return (
    <div className={`sn-stepper-field sn-stepper-field--fill ${error ? 'sn-stepper-field--error' : ''}`}>
      <label className={showLabel ? 'sn-stepper-field__label t-button-medium' : 'visually-hidden'} htmlFor={id}>
        {label}
      </label>
      <div className="sn-joined-stepper">
        <StepButton icon="round/remove" label={str('action_minus_one')} start onClick={minus} />
        <input
          id={id}
          className="sn-joined-stepper__value t-field-text"
          value={value}
          onChange={(event) => onChange(event.target.value)}
          inputMode="decimal"
          autoComplete="off"
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? `${id}-error` : undefined}
          data-testid={testId}
        />
        <StepButton
          icon="round/add"
          label={str('action_plus_one')}
          onClick={() => onChange(formatQuantity(round((parseQuantity(value) ?? 0) + step)))}
        />
      </div>
      <FieldMessage id={error ? `${id}-error` : undefined} error={error} />
    </div>
  );
}

/**
 * The expiration date (DESIGN 5.2, 19.10): a picker that looks like a field, with the date and its status, then the
 * quick dates.
 */
export function ExpiryField({
  value,
  today,
  location = 'fridge',
  category = 'other',
  suggestedDays = null,
  onChange,
  testId = 'field_expiry',
}: {
  value: LocalDate | null;
  today: LocalDate;
  location?: Location;
  category?: Category;
  suggestedDays?: number | null;
  onChange: (d: LocalDate | null) => void;
  testId?: string;
}) {
  const [picking, setPicking] = useState(false);
  const labelId = useId();
  const valueId = useId();
  // The date in full; far-off dates' status is the date itself, so it shows once ("Jan 4, 2027", not
  // "Jan 4, 2027 · Jan 4"), and the day stays readable for a date next year (review UI-01).
  const status = value ? statusText(value, 'use_by', today) : null;
  const text = value
    ? status === formatDate(value, today)
      ? formatFullDate(value)
      : `${formatFullDate(value)} · ${status}`
    : str('status_no_date');
  const suggestedDate = suggestedDays !== null ? addDays(today, suggestedDays) : null;
  return (
    <div className="sn-field-group">
      {/* A picker that looks like a field: its label inside, above the date, and read with it (DESIGN 20.6). */}
      <button
        type="button"
        className="sn-date-button m3-state"
        aria-labelledby={`${labelId} ${valueId}`}
        onClick={() => setPicking(true)}
        data-testid={testId}
      >
        <span className="sn-date-button__icon">
          <Icon name="round/calendar_month" />
        </span>
        <span className="sn-date-button__lines">
          <span className="sn-date-button__label t-field-label" id={labelId}>
            {str('field_expiry')}
          </span>
          <span className="sn-date-button__text t-field-text" id={valueId}>
            {text}
          </span>
        </span>
        <Icon name="round/expand_more" size={20} />
      </button>
      <DateChips value={value} today={today} location={location} category={category} onChange={onChange} />
      {suggestedDays !== null && suggestedDate !== null && value === null && (
        <div className="sn-shelf-life-hint">
          <SpoilNotChoiceChip
            label={str('shelf_life_typical', suggestedDays, formatDate(suggestedDate, today))}
            selected={false}
            onClick={() => onChange(suggestedDate)}
            data-testid="chip_typical_shelf_life"
          />
        </div>
      )}
      {picking && (
        <DatePickerDialog
          value={value}
          today={today}
          onDismiss={() => setPicking(false)}
          onClear={() => {
            onChange(null);
            setPicking(false);
          }}
          onPick={(date) => {
            onChange(date);
            setPicking(false);
          }}
        />
      )}
    </div>
  );
}

/** Quick-date chip horizons adapted to where and what the food is (after v1). */
export function quickDateOptions(location: Location, category: Category, today: LocalDate): [StringId, LocalDate][] {
  if (location === 'freezer') {
    return [
      ['chip_plus_1_month', addMonths(today, 1)],
      ['chip_plus_3_months', addMonths(today, 3)],
      ['chip_plus_6_months', addMonths(today, 6)],
      ['chip_plus_1_year', addMonths(today, 12)],
    ];
  }
  if (location === 'pantry') {
    return [
      ['chip_plus_2_weeks', addDays(today, 14)],
      ['chip_plus_1_month', addMonths(today, 1)],
      ['chip_plus_3_months', addMonths(today, 3)],
      ['chip_plus_6_months', addMonths(today, 6)],
    ];
  }
  if (category === 'cooked') {
    return [
      ['chip_plus_2_days', addDays(today, 2)],
      ['chip_plus_4_days', addDays(today, 4)],
      ['chip_plus_1_week', addDays(today, 7)],
      ['chip_plus_2_weeks', addDays(today, 14)],
    ];
  }
  return [
    ['chip_plus_3_days', addDays(today, 3)],
    ['chip_plus_1_week', addDays(today, 7)],
    ['chip_plus_2_weeks', addDays(today, 14)],
    ['chip_plus_1_month', addMonths(today, 1)],
  ];
}

/**
 * The quick dates, shared by Add item and Add to pantry: a connected group of four (DESIGN 19.9), radio buttons from
 * 1.5x text. One date at a time, radio buttons for VoiceOver (review A11Y-08). Tapping the chosen one again clears the
 * date; no date is the default.
 */
export function DateChips({
  value,
  today,
  location = 'fridge',
  category = 'other',
  onChange,
}: {
  value: LocalDate | null;
  today: LocalDate;
  location?: Location;
  category?: Category;
  onChange: (d: LocalDate | null) => void;
}) {
  const options = quickDateOptions(location, category, today);
  return (
    <ConnectedButtonGroup
      label={str('field_expiry')}
      options={options}
      selected={options.find(([, date]) => date === value) ?? null}
      optionLabel={([label]) => str(label)}
      optionKey={([label]) => label}
      optionTestId={([, date]) => `date_chip_${date}`}
      onPick={([, date]) => onChange(date === value ? null : date)}
    />
  );
}

/**
 * Location as a connected group of the four built-in places (DESIGN 20.10); the household's own places wrap under it as
 * chips.
 */
export function LocationChoice({
  selected,
  customLocations = [],
  onPick,
}: {
  selected: Location;
  customLocations?: readonly string[];
  onPick: (l: Location) => void;
}) {
  const extras = [
    ...customLocations,
    ...(!isBuiltinLocation(selected) && !customLocations.includes(selected) ? [selected] : []),
  ];
  return (
    <div className="sn-field-group">
      <span className="sn-control-label t-button-medium">{str('field_location')}</span>
      <ConnectedButtonGroup
        label={str('field_location')}
        options={LOCATIONS}
        selected={LOCATIONS.find((l) => l === selected) ?? null}
        optionLabel={locationLabel}
        optionKey={(l) => l}
        optionTestId={(l) => `location_${l}`}
        onPick={onPick}
      />
      {extras.length > 0 && (
        <div className="sn-dialog-chips">
          {extras.map((loc) => (
            <SpoilNotChoiceChip
              key={loc}
              label={loc}
              selected={selected === loc}
              icon="outlined/place"
              data-testid={`location_${loc}`}
              onClick={() => onPick(loc)}
            />
          ))}
        </div>
      )}
    </div>
  );
}
