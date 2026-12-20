import type { ReactNode } from 'react';
import type { IconName } from './Icon';
import { Icon } from './Icon';
import { ripple } from './ripple';

/**
 * A pinned TopAppBar: 64 px, surface, surfaceContainer once content scrolls under it ([scrolled]). Tabs use a
 * headlineSmall title, pushed screens titleLarge with a back button (TabScaffold, DetailScaffold).
 */
export function TopAppBar({
  title,
  titleStyle = 'title',
  navigation,
  actions,
  scrolled,
  page = false,
}: {
  title: ReactNode;
  titleStyle?: 'headline' | 'title';
  navigation?: ReactNode;
  actions?: ReactNode;
  scrolled?: boolean;
  /** On the page's color, which stays while content scrolls under it (pushed screens, DESIGN 19.7). */
  page?: boolean;
}) {
  return (
    <header
      className={`m3-top-app-bar ${scrolled ? 'm3-top-app-bar--scrolled' : ''} ${page ? 'm3-top-app-bar--page' : ''}`}
    >
      {navigation && <div className="m3-top-app-bar__navigation">{navigation}</div>}
      {/* No title, no heading: an empty <h1> is a stop VoiceOver reads as nothing (after v1, review A11Y-12). Recipe
          detail names itself in its content. */}
      {title === '' || title === null || title === undefined ? (
        <div className="m3-top-app-bar__title" />
      ) : (
        <h1 className={`m3-top-app-bar__title ${titleStyle === 'headline' ? 't-headline-small' : 't-title-large'}`}>
          {title}
        </h1>
      )}
      {actions && <div className="m3-top-app-bar__actions">{actions}</div>}
    </header>
  );
}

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
