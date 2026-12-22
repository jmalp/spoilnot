import { useEffect, useRef, type ButtonHTMLAttributes } from 'react';
import { str } from '../../core/i18n';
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

export type FabMenuAction = { label: string; icon: IconName; testId: string; onClick: () => void };

/**
 * A floating button that opens a menu of ways to add something (DESIGN 20.6; FabMenu in the app): + turns into a round
 * X, and the choices show above it. X, Escape and a tap anywhere else close it.
 */
export function FabMenu({
  open,
  onOpenChange,
  label,
  actions,
  testId,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** What the closed button says to VoiceOver, and the menu's name. */
  label: string;
  actions: FabMenuAction[];
  testId: string;
}) {
  const button = useRef<HTMLButtonElement>(null);
  const items = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (open) items.current?.querySelector('button')?.focus();
  }, [open]);
  const close = () => {
    onOpenChange(false);
    button.current?.focus();
  };
  return (
    <div
      className="m3-fab-menu"
      onKeyDown={(e) => {
        if (open && e.key === 'Escape') {
          e.preventDefault();
          close();
        }
      }}
    >
      {open && (
        <>
          <div className="m3-fab-menu__outside" data-testid="fab_menu_outside" onClick={close} />
          <div ref={items} className="m3-fab-menu__items" role="group" aria-label={label}>
            {actions.map((action) => (
              <button
                key={action.testId}
                type="button"
                className="m3-fab-menu__item m3-state"
                data-testid={action.testId}
                onPointerDown={ripple}
                onClick={() => {
                  onOpenChange(false);
                  action.onClick();
                }}
              >
                <Icon name={action.icon} />
                <span>{action.label}</span>
              </button>
            ))}
          </div>
        </>
      )}
      <button
        ref={button}
        type="button"
        className={`m3-fab m3-fab--compact m3-state ${open ? 'm3-fab--open' : ''}`}
        aria-label={open ? str('action_close') : label}
        aria-expanded={open}
        data-testid={testId}
        onPointerDown={ripple}
        onClick={() => (open ? close() : onOpenChange(true))}
      >
        <Icon name={open ? 'round/close' : 'round/add'} />
      </button>
    </div>
  );
}
