import {
  useId,
  useState,
  type InputHTMLAttributes,
  type ReactNode,
  type Ref,
  type TextareaHTMLAttributes,
} from 'react';
import { Icon } from './Icon';

type Props = Omit<InputHTMLAttributes<HTMLInputElement>, 'onChange' | 'value'> & {
  label: string;
  value: string;
  onValueChange: (value: string) => void;
  supportingText?: string;
  error?: string;
  leading?: ReactNode;
  trailing?: ReactNode;
  /**
   * Material's outlined field with a floating label, as the app keeps it for the fields its steps haven't reached yet
   * (Groceries' quick add, Recipes' search and the recipe sheets).
   */
  outlined?: boolean;
  /** The input, for a form that moves the focus to a field whose error arrives from the server (DESIGN 19.12). */
  inputRef?: Ref<HTMLInputElement>;
};

/**
 * A one-line text field (FormTextField in the app). In the 2026-11 look (DESIGN 19.10, step 3) its label sits above a
 * 56 px box on the field color with 16 px corners, with a 2 px primary border while focused and a 2 px error border and
 * an icon by the message when wrong; [outlined] keeps Material's outlined field with its floating label.
 */
export function TextField({
  label,
  value,
  onValueChange,
  supportingText,
  error,
  leading,
  trailing,
  outlined = false,
  className,
  inputRef,
  ...rest
}: Props) {
  const id = useId();
  const [focused, setFocused] = useState(false);
  const floating = focused || value.length > 0;
  const describedBy = error || supportingText ? `${id}-supporting` : undefined;
  const look = outlined ? (floating ? 'm3-text-field--floating' : '') : 'm3-text-field--look';
  const classes = ['m3-text-field', look, error && 'm3-text-field--error', className];
  const labelClass = outlined ? 'm3-text-field__label' : 'm3-text-field__label-above t-field-label';
  const labelElement = label ? (
    <label className={labelClass} htmlFor={id}>
      {label}
    </label>
  ) : null;
  return (
    <div className={classes.filter(Boolean).join(' ')}>
      {!outlined && labelElement}
      <div className="m3-text-field__box">
        {leading}
        <input
          ref={inputRef}
          id={id}
          className={outlined ? 'm3-text-field__input' : 'm3-text-field__input t-field-text'}
          value={value}
          onChange={(event) => onValueChange(event.target.value)}
          onFocus={() => setFocused(true)}
          onBlur={() => setFocused(false)}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          {...rest}
        />
        {outlined && labelElement}
        {trailing && <div className="m3-text-field__trailing">{trailing}</div>}
      </div>
      <FieldMessage id={describedBy} error={error} helper={supportingText} />
    </div>
  );
}

/** The line under a field: the error with an icon, so it never relies on color, or else the helper. */
export function FieldMessage({ id, error, helper }: { id?: string; error?: string; helper?: string }) {
  if (!error && !helper) return null;
  return (
    <div id={id} className="m3-text-field__supporting">
      {error && <Icon name="round/error_outline" size={16} />}
      <span>{error ?? helper}</span>
    </div>
  );
}

/**
 * A field of several lines in the 2026-11 look (DESIGN 19.10; SpoilNotTextField with minLines in the app): its label
 * above, the box on the field color, at least four lines tall, the recipe editor's ingredients and steps.
 */
export function TextArea({
  label,
  value,
  onValueChange,
  supportingText,
  error,
  rows = 4,
  ...rest
}: Omit<TextareaHTMLAttributes<HTMLTextAreaElement>, 'onChange' | 'value'> & {
  label: string;
  value: string;
  onValueChange: (value: string) => void;
  supportingText?: string;
  error?: string;
}) {
  const id = useId();
  const describedBy = error || supportingText ? `${id}-supporting` : undefined;
  return (
    <div
      className={`m3-text-field m3-text-field--look m3-text-field--multiline${error ? ' m3-text-field--error' : ''}`}
    >
      <label className="m3-text-field__label-above t-field-label" htmlFor={id}>
        {label}
      </label>
      <div className="m3-text-field__box">
        <textarea
          id={id}
          className="m3-text-field__input t-field-text"
          value={value}
          rows={rows}
          onChange={(event) => onValueChange(event.target.value)}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          {...rest}
        />
      </div>
      <FieldMessage id={describedBy} error={error} helper={supportingText} />
    </div>
  );
}
