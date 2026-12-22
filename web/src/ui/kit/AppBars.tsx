import type { ReactNode } from 'react';
import type { IconName } from './Icon';
import { Icon } from './Icon';
import { ripple } from './ripple';

export type NavigationItem<T extends string> = {
  id: T;
  label: string;
  icon: IconName;
  selectedIcon: IconName;
  badge?: number;
};

/** The bottom NavigationBar (and expandable desktop rail): filled icon and pill when selected, labels always shown. */
export function NavigationBar<T extends string>({
  items,
  selected,
  onSelect,
  header,
  footer,
  expanded = false,
}: {
  items: NavigationItem<T>[];
  selected: T | null;
  onSelect: (id: T) => void;
  /** Before the tabs in a wide rail: brand emblem, collapse toggle, and primary Add action. */
  header?: ReactNode;
  /** After the tabs: Your Kitchen and Settings at the foot of the wide rail (DESIGN 18.9). */
  footer?: ReactNode;
  /** Wide desktop expanded rail mode (icon + horizontal label side by side). */
  expanded?: boolean;
}) {
  return (
    <nav className={`m3-navigation-bar ${expanded ? 'm3-navigation-bar--expanded' : ''}`}>
      {header}
      {items.map((item) => {
        const isSelected = item.id === selected;
        return (
          <button
            key={item.id}
            type="button"
            className="m3-navigation-bar__item"
            aria-current={isSelected ? 'page' : undefined}
            data-testid={`tab_${item.id}`}
            onClick={() => onSelect(item.id)}
            onPointerDown={ripple}
          >
            <span className="m3-navigation-bar__indicator m3-state">
              <Icon name={isSelected ? item.selectedIcon : item.icon} />
            </span>
            <span className="m3-navigation-bar__label">{item.label}</span>
            {item.badge !== undefined && item.badge > 0 && (
              <span className="m3-navigation-bar__badge" aria-hidden>
                {item.badge}
              </span>
            )}
          </button>
        );
      })}
      {footer}
    </nav>
  );
}
