import type { ButtonHTMLAttributes } from 'react';
import { Icon, type IconName } from './Icon';
import { ripple } from './ripple';

type Props = Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'children'> & {
  icon: IconName;
  label: string;
  /** Compact 56 px icon-only button while scrolling on mobile so row controls stay uncovered. */
  compact?: boolean;
};

/** An ExtendedFloatingActionButton; shrinks to compact icon-only when [compact] is set while keeping its accessible name. */
export function Fab({ icon, label, compact = false, className, 'aria-label': ariaLabel, title, ...rest }: Props) {
  return (
    <button
      type="button"
      className={`m3-fab m3-state ${compact ? 'm3-fab--compact' : ''} ${className ?? ''}`}
      aria-label={ariaLabel ?? (compact ? label : undefined)}
      title={title ?? (compact ? label : undefined)}
      onPointerDown={ripple}
      {...rest}
    >
      <Icon name={icon} />
      {!compact && <span className="m3-fab__label">{label}</span>}
    </button>
  );
}
