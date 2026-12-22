import type { ButtonHTMLAttributes } from 'react';
import { Icon, type IconName } from './Icon';
import { ripple } from './ripple';
import './look.css';

type Props = Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'children'> & {
  label: string;
  selected: boolean;
  /** One of a group where only one can be chosen: read as a radio button, in a role="radiogroup" parent. */
  radio?: boolean;
};

/**
 * A filter chip (SpoilNotFilterChip in the app; DESIGN 20.6): no icon and no check mark, as chosen it is filled primary
 * and fully round. A toggle button for VoiceOver.
 */
export function SpoilNotFilterChip(props: Props) {
  return <Chip {...props} />;
}

/**
 * A choice on a sheet or a dialog (SpoilNotChoiceChip in the app): the same chip on the field color, and chosen it
 * keeps a check mark, because on a sheet several can be chosen. [icon] shows while it isn't chosen.
 */
export function SpoilNotChoiceChip({ icon, className, ...props }: Props & { icon?: IconName }) {
  return (
    <Chip {...props} leading={props.selected ? 'round/check' : icon} className={`sn-choice-chip ${className ?? ''}`} />
  );
}

function Chip({ label, selected, leading, radio = false, className, ...rest }: Props & { leading?: IconName }) {
  return (
    <button
      type="button"
      className={`sn-filter-chip m3-state t-button-medium ${leading ? 'sn-filter-chip--icon' : ''} ${className ?? ''}`}
      role={radio ? 'radio' : undefined}
      aria-checked={radio ? selected : undefined}
      aria-pressed={radio ? undefined : selected}
      onPointerDown={ripple}
      {...rest}
    >
      {leading && <Icon name={leading} size={18} />}
      {label}
    </button>
  );
}
