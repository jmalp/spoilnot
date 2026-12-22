import { useId, useState } from 'react';
import { Icon } from './Icon';
import { Menu, MenuItem } from './Menu';
import { FieldMessage } from './TextField';

/**
 * A field that opens a menu of choices (EnumDropdown in the app; DESIGN 20.6): its label inside at the top, the choice
 * under it, read together as its name. Disabled with a helper line when the value cannot change, such as a unit locked
 * by stock.
 */
export function SelectField<T extends string>({
  label,
  value,
  options,
  optionLabel,
  onPick,
  disabled,
  supportingText,
  testId,
}: {
  label: string;
  value: T;
  options: readonly T[];
  optionLabel: (t: T) => string;
  onPick: (t: T) => void;
  disabled?: boolean;
  supportingText?: string;
  testId?: string;
}) {
  const [open, setOpen] = useState(false);
  const id = useId();
  return (
    <div className={`m3-text-field ${disabled ? 'm3-text-field--disabled' : ''}`}>
      <div className="m3-text-field__box sn-anchor">
        <div className="m3-text-field__stack">
          <label className="m3-text-field__label t-field-label" id={`${id}-label`} htmlFor={id}>
            {label}
          </label>
          <button
            type="button"
            id={id}
            className="m3-text-field__input m3-select t-field-text"
            disabled={disabled}
            aria-haspopup="menu"
            aria-expanded={open}
            // The label and the value: a button's own label would otherwise hide what is chosen in it.
            aria-labelledby={`${id}-label ${id}-value`}
            aria-describedby={supportingText ? `${id}-supporting` : undefined}
            data-testid={testId}
            onClick={() => setOpen(true)}
          >
            <span id={`${id}-value`}>{optionLabel(value)}</span>
          </button>
        </div>
        <span className="m3-select__arrow" aria-hidden>
          <Icon name="round/arrow_drop_down" />
        </span>
        <Menu open={open} onDismiss={() => setOpen(false)}>
          {options.map((option) => (
            <MenuItem
              key={option}
              label={optionLabel(option)}
              onClick={() => {
                onPick(option);
                setOpen(false);
              }}
            />
          ))}
        </Menu>
      </div>
      <FieldMessage id={supportingText ? `${id}-supporting` : undefined} helper={supportingText} />
    </div>
  );
}
