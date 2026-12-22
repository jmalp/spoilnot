import { useId, type InputHTMLAttributes, type ReactNode, type Ref, type TextareaHTMLAttributes } from 'react';
import { Icon } from './Icon';

type Props = Omit<InputHTMLAttributes<HTMLInputElement>, 'onChange' | 'value'> & {
  label: string;
  value: string;
  onValueChange: (value: string) => void;
  supportingText?: string;
  error?: string;
  trailing?: ReactNode;
  /** The input, for a form that moves the focus to a field whose error arrives from the server (DESIGN 19.12). */
  inputRef?: Ref<HTMLInputElement>;
};

/**
 * A one-line text field (FormTextField in the app; DESIGN 20.6): a 56 px box on the field color, fully round, with its
 * label inside at the top and what is typed under it; a 2 px primary border while focused, and a 2 px error border and
 * an icon by the message when wrong. A tap on the label types into the field, so the whole box does.
 */
export function TextField({
  label,
  value,
  onValueChange,
  supportingText,
  error,
  trailing,
  className,
  inputRef,
  ...rest
}: Props) {
  const id = useId();
  const describedBy = error || supportingText ? `${id}-supporting` : undefined;
  const classes = ['m3-text-field', error && 'm3-text-field--error', className];
  return (
    <div className={classes.filter(Boolean).join(' ')}>
      <div className="m3-text-field__box">
        <div className="m3-text-field__stack">
          {label && (
            <label className="m3-text-field__label t-field-label" htmlFor={id}>
              {label}
            </label>
          )}
          <input
            ref={inputRef}
            id={id}
            className="m3-text-field__input t-field-text"
            value={value}
            onChange={(event) => onValueChange(event.target.value)}
            aria-invalid={error ? true : undefined}
            aria-describedby={describedBy}
            {...rest}
          />
        </div>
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
 * A field of several lines (SpoilNotTextField with minLines in the app; DESIGN 20.6): its label inside at the top, the
 * box on the field color with 28 px corners, at least four lines tall, the recipe editor's ingredients and steps.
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
    <div className={`m3-text-field m3-text-field--multiline${error ? ' m3-text-field--error' : ''}`}>
      <div className="m3-text-field__box">
        <div className="m3-text-field__stack">
          <label className="m3-text-field__label t-field-label" htmlFor={id}>
            {label}
          </label>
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
      </div>
      <FieldMessage id={describedBy} error={error} helper={supportingText} />
    </div>
  );
}
