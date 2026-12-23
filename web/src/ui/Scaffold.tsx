import { useEffect, useLayoutEffect, useState, type CSSProperties, type ReactNode } from 'react';
import { useTrueAfter } from '../core/hooks';
import { plural, str } from '../core/i18n';
import { useOptionalHouseholdSession } from '../core/services';
import { Button, Icon, IconButton, RoundIconButton, useOptionalSnackbars, useSnackbars, type IconName } from './kit';
import { ripple } from './kit/ripple';
import { useWide } from './wide';
import './scaffold.css';

/** The floating button at 100% text (56 px) and its 16 px margin: snackbars show above it, as Scaffold places them. */
const FAB_INSET_PX = 56 + 16;

/**
 * A tab's screen (TabScaffold in the app, DESIGN 20.6): the tinted page, a pinned 64 px header with the title, the
 * screen's actions and the Settings button, content centered at most 640 px wide, and an optional floating button. The
 * header turns surfaceContainer once content is under it. With [innerScroll] the content fills the screen and scrolls itself (a fixed search and filters
 * above a list). In a wide window the header spans the tabs' one column, has the [eyebrow] line over the title and no
 * Settings button: Settings is at the rail's foot (DESIGN 18.9).
 */
export function TabScaffold({
  title,
  subtitle,
  eyebrow,
  onOpenSettings,
  actions,
  fab,
  joinRequests = 0,
  innerScroll = false,
  wide = false,
  aside,
  onClearSelection,
  header,
  testId,
  children,
}: {
  /** The title, or a control such as the grocery list switcher. */
  title: ReactNode;
  /** A line under the title on a phone (Plan's "This week"). */
  subtitle?: string;
  /** The line above the title in a wide window: the date, or how many items (DESIGN 19.7). */
  eyebrow?: ReactNode;
  onOpenSettings: () => void;
  actions?: ReactNode;
  fab?: ReactNode;
  joinRequests?: number;
  innerScroll?: boolean;
  /** In a wide window, the tabs' column (up to 1440 px) instead of 640 (Home, Plan, Groceries; DESIGN 18.9). */
  wide?: boolean;
  /** In a wide window, a pane beside the content under the same header (Pantry's Edit item; DESIGN 18.9). */
  aside?: ReactNode;
  /**
   * While items are selected: the header starts with an X that calls it, the title says how many, and the Settings
   * button makes room (DESIGN 20.9).
   */
  onClearSelection?: () => void;
  /** In place of the whole header, given the Settings button of a phone (store mode, DESIGN 20.15). */
  header?: (settings: ReactNode) => ReactNode;
  testId?: string;
  children: ReactNode;
}) {
  const snackbars = useSnackbars();
  // In a wide window Settings is at the foot of the rail instead (AppShell, DESIGN 18.9).
  const wideWindow = useWide();
  const [scrolled, setScrolled] = useState(false);
  const [fabRef, fabSpace] = useFabSpace(Boolean(fab));
  const settings =
    wideWindow || onClearSelection ? null : <SettingsButton joinRequests={joinRequests} onClick={onOpenSettings} />;
  const bottomInset = fab ? FAB_INSET_PX : 0;
  useEffect(() => {
    if (!bottomInset) return;
    snackbars.setBottomInset(bottomInset);
    return () => snackbars.setBottomInset(0);
  }, [bottomInset, snackbars]);
  return (
    <div
      className={`sn-screen sn-screen--page ${innerScroll ? 'sn-screen--inner-scroll' : ''}${wide || aside ? ' sn-screen--wide' : ''}${aside ? ' sn-screen--split' : ''}`}
      data-testid={testId}
      style={fabSpace}
      onScroll={(e) => setScrolled(e.currentTarget.scrollTop > 0)}
    >
      {header ? (
        header(settings)
      ) : (
        <header className={`sn-screen-header ${scrolled ? 'sn-screen-header--scrolled' : ''}`}>
          {onClearSelection && (
            <span className="sn-screen-header__clear">
              <IconButton
                icon="round/close"
                label={str('action_clear_selection')}
                data-testid="selection_clear"
                onClick={onClearSelection}
              />
            </span>
          )}
          <div className="sn-screen-header__titles">
            {wideWindow && eyebrow && (
              <p
                className="t-screen-eyebrow c-on-surface-variant sn-screen-header__eyebrow"
                data-testid="screen_eyebrow"
              >
                {eyebrow}
              </p>
            )}
            <h1 className="t-screen-title sn-screen-header__title">{title}</h1>
            {!wideWindow && subtitle && (
              <p
                className="t-row-supporting c-on-surface-variant sn-screen-header__subtitle"
                data-testid="screen_subtitle"
              >
                {subtitle}
              </p>
            )}
          </div>
          <div className="sn-screen-header__actions">
            {actions}
            {settings}
          </div>
        </header>
      )}
      {/* Keep one stable wrapper div around <main> so toggling [aside] across 840 px never remounts screen children. */}
      <div className={aside ? 'sn-screen__split' : 'sn-screen__body'}>
        <main className="sn-screen__content">{children}</main>
        {aside && <aside className="sn-screen__aside">{aside}</aside>}
      </div>
      {fab && (
        <div className="sn-screen__fab" ref={fabRef}>
          {fab}
        </div>
      )}
    </div>
  );
}

/** Derives 1–2 crisp initials from a member's display name for circular avatars. */
export function userInitials(name: string | null | undefined): string | null {
  const parts = (name ?? '')
    .trim()
    .split(/\s+/)
    .filter((p) => p.length > 0);
  if (parts.length === 0) return null;
  if (parts.length === 1) return [...parts[0]!].slice(0, 2).join('').toUpperCase();
  const first = [...parts[0]!][0] ?? '';
  const last = [...parts[parts.length - 1]!][0] ?? '';
  return `${first}${last}`.toUpperCase() || null;
}

/** The button that opens Settings (DESIGN 20.6): a person, with the owner's waiting join requests as a badge. */
function SettingsButton({ joinRequests, onClick }: { joinRequests: number; onClick: () => void }) {
  const label = settingsLabel(joinRequests);
  return (
    <button
      type="button"
      className="sn-settings-button m3-state"
      aria-label={label}
      title={label}
      onClick={onClick}
      onPointerDown={ripple}
    >
      <Icon name="round/person" />
      {joinRequests > 0 && (
        <span className="m3-badge" aria-hidden>
          {joinRequests}
        </span>
      )}
    </button>
  );
}

const settingsLabel = (joinRequests: number) =>
  joinRequests > 0 ? plural('open_settings_with_requests', joinRequests, joinRequests) : str('open_settings');

/**
 * Settings at the foot of the navigation rail in a wide window (Tactile Expressive, DESIGN 18.9): circular primary
 * initials avatar with name and "Settings" when the rail is expanded, or compact avatar + label when collapsed.
 */
export function RailSettingsButton({
  joinRequests,
  onClick,
  selected = false,
  expanded = false,
}: {
  joinRequests: number;
  onClick: () => void;
  selected?: boolean;
  expanded?: boolean;
}) {
  const session = useOptionalHouseholdSession();
  const initials = userInitials(session?.displayName);
  const displayName = session?.displayName?.trim() || str('settings');
  const label = settingsLabel(joinRequests);
  return (
    <button
      type="button"
      className={`m3-navigation-bar__item sn-rail-settings ${expanded ? 'sn-rail-settings--expanded' : ''}`}
      aria-label={label}
      aria-current={selected ? 'page' : undefined}
      title={label}
      data-testid="rail_settings"
      onClick={onClick}
      onPointerDown={ripple}
    >
      <span className="sn-settings-button sn-rail-settings__circle m3-state">
        {initials ? <span aria-hidden>{initials}</span> : <Icon name="round/person" />}
        {joinRequests > 0 && (
          <span className="m3-badge" aria-hidden>
            {joinRequests}
          </span>
        )}
      </span>
      {expanded ? (
        <span className="sn-rail-settings__text" aria-hidden>
          <span className="sn-rail-settings__name">{displayName}</span>
          <span className="sn-rail-settings__sub">{str('settings')}</span>
        </span>
      ) : (
        <span className="m3-navigation-bar__label" aria-hidden>
          {str('settings')}
        </span>
      )}
    </button>
  );
}

/** The FAB's 16 px margin below it and 16 px of air above it. */
const FAB_MARGINS_PX = 32;

/**
 * The room a tab's list leaves under its last row for the floating button, as measured (listBottomPadding() in the
 * app, after v1, review UX-14): --sn-fab-space on the screen, which grows with the button at large text sizes. Lists
 * use at least 96 px (the button at 100 %).
 */
function useFabSpace(hasFab: boolean): [(el: HTMLDivElement | null) => void, CSSProperties | undefined] {
  const [height, setHeight] = useState(0);
  const [element, setElement] = useState<HTMLDivElement | null>(null);
  useLayoutEffect(() => {
    if (!element) return;
    const measure = () => setHeight(element.getBoundingClientRect().height);
    measure();
    if (typeof ResizeObserver === 'undefined') return;
    const observer = new ResizeObserver(measure);
    observer.observe(element);
    return () => observer.disconnect();
  }, [element]);
  const style =
    hasFab && height > 0 ? ({ '--sn-fab-space': `${height + FAB_MARGINS_PX}px` } as CSSProperties) : undefined;
  return [setElement, style];
}

/**
 * A pushed screen (DetailScaffold), and an optional extended FAB or a bar under the content (after v1, UX-12: a bar
 * never covers what scrolls above it).
 *
 * [header] is its top: 'pushed' is PushedScaffold in the app (DESIGN 20.6), a pinned 64 px bar with Back and the
 * [actions], and the [title] large in the page under it, which shows in the bar once it has scrolled away; 'overlay'
 * puts a round Back and the actions over the content, which runs under the status bar (a recipe's hero).
 */
export function DetailScaffold({
  title,
  onBack,
  actions,
  fab,
  bottomBar,
  testId,
  header = 'pushed',
  eyebrow,
  closes = false,
  inPane = closes,
  paneLabel,
  children,
}: {
  title: string;
  onBack: () => void;
  /**
   * A pane beside a list in a wide window (the open recipe, DESIGN 18.9): Close (×) at the end of the buttons, as on
   * Pantry's Edit pane and the dialogs, in place of Back at the start. With header 'pushed' or 'overlay'.
   */
  closes?: boolean;
  /** When rendered beside a list in a split view, uses a <section> and h2 instead of a duplicate <main> and h1. */
  inPane?: boolean;
  /** Accessible name for the split-view <section> when [title] is rendered inside the body (header 'overlay'). */
  paneLabel?: string;
  actions?: ReactNode;
  /** Stays in place while the content scrolls under it. */
  fab?: ReactNode;
  /** Across the bottom, under the content, which scrolls clear of it. */
  bottomBar?: ReactNode;
  testId?: string;
  header?: 'pushed' | 'overlay';
  /** With header 'pushed', a line under the large title (PushedScaffold's eyebrow in the app): Your kitchen's month. */
  eyebrow?: string;
  children: ReactNode;
}) {
  // Snackbars show above the FAB or the bar; screens before sign-in have neither.
  const snackbars = useOptionalSnackbars();
  const inset = bottomBar ? BOTTOM_BAR_LOOK_PX : fab ? FAB_INSET_PX : 0;
  useEffect(() => {
    if (!inset || !snackbars) return;
    snackbars.setBottomInset(inset);
    return () => snackbars.setBottomInset(0);
  }, [inset, snackbars]);
  const close = closes ? (
    <RoundIconButton icon="round/close" label={str('web_close')} onClick={onBack} data-testid="pane_close" />
  ) : null;
  const top =
    header === 'pushed' ? (
      <PushedHeader title={title} eyebrow={eyebrow} inPane={inPane} onBack={closes ? undefined : onBack}>
        {actions}
        {close}
      </PushedHeader>
    ) : (
      // Pinned with no height of its own, so the content starts at the very top and scrolls under the buttons.
      <header className="sn-overlay-header">
        <div className="sn-pushed-header__row sn-overlay-header__row">
          {closes ? null : <RoundIconButton icon="round/arrow_back" label={str('back')} onClick={onBack} />}
          <span className="sn-pushed-header__spacer" />
          {actions}
          {close}
        </div>
      </header>
    );
  const screen = (
    <div className="sn-screen sn-screen--page" data-testid={testId}>
      {top}
      {inPane ? (
        <section className="sn-screen__content" aria-label={paneLabel ?? (title || undefined)}>
          {children}
        </section>
      ) : (
        <main className="sn-screen__content">{children}</main>
      )}
    </div>
  );
  if (bottomBar) {
    return (
      <div className="sn-screen-frame sn-screen-frame--bar">
        <div className="sn-screen-frame__main">{screen}</div>
        <div className="sn-bottom-bar sn-bottom-bar--look">{bottomBar}</div>
      </div>
    );
  }
  if (!fab) return screen;
  return (
    <div className="sn-screen-frame">
      {screen}
      <div className="sn-screen__fab">{fab}</div>
    </div>
  );
}

/** A bottom bar's height: the 56 px main button with 12 px above and below (BottomActionBar in the app). */
const BOTTOM_BAR_LOOK_PX = 80;

/**
 * A pushed screen's top (DESIGN 20.6): the pinned bar with Back and the actions, then the title large in the page. Once
 * that has scrolled under the bar, the bar shows the same words; it is the page's title that stays the one heading.
 */
function PushedHeader({
  title,
  eyebrow,
  inPane,
  onBack,
  children,
}: {
  title: string;
  eyebrow?: string;
  inPane: boolean;
  onBack?: () => void;
  /** The actions at the bar's end. */
  children: ReactNode;
}) {
  const [bar, setBar] = useState<HTMLElement | null>(null);
  const [heading, setHeading] = useState<HTMLElement | null>(null);
  const [away, setAway] = useState(false);
  useEffect(() => {
    const screen = bar?.closest('.sn-screen');
    if (!bar || !heading || !screen) return;
    const measure = () =>
      setAway(screen.scrollTop > 0 && heading.getBoundingClientRect().bottom <= bar.getBoundingClientRect().bottom);
    measure();
    screen.addEventListener('scroll', measure, { passive: true });
    return () => screen.removeEventListener('scroll', measure);
  }, [bar, heading]);
  const Heading = inPane ? 'h2' : 'h1';
  return (
    <>
      <header ref={setBar} className={`sn-pushed-header ${away ? 'sn-pushed-header--away' : ''}`}>
        <div className="sn-pushed-header__row">
          {onBack && <IconButton icon="round/arrow_back" label={str('back')} onClick={onBack} />}
          <span
            className="sn-pushed-header__bar-title t-screen-title"
            data-testid="bar_title"
            aria-hidden
            hidden={!away}
          >
            {title}
          </span>
          <span className="sn-pushed-header__spacer" />
          {children}
        </div>
      </header>
      {(title || eyebrow) && (
        <div className="sn-pushed-title" ref={setHeading}>
          {title && <Heading className="t-pushed-title">{title}</Heading>}
          {eyebrow && (
            <p className="t-screen-eyebrow c-on-surface-variant" data-testid="screen_eyebrow">
              {eyebrow}
            </p>
          )}
        </div>
      )}
    </>
  );
}

/** The pane beside a list in a wide window while nothing is open in it (DESIGN 18.9). */
export function PaneHint({ icon, message, testId }: { icon: IconName; message: string; testId?: string }) {
  return (
    <div className="sn-pane-hint" data-testid={testId}>
      <EmptyState icon={icon} message={message} />
    </div>
  );
}

/** A one-line explanation with an icon, and ways to start under it (EmptyState, DESIGN 6.7). */
export function EmptyState({ icon, message, children }: { icon: IconName; message: string; children?: ReactNode }) {
  return (
    <div className="sn-empty">
      <span className="c-primary">
        <Icon name={icon} size={48} />
      </span>
      <p className="t-body-large c-on-surface-variant">{message}</p>
      {children && <div className="sn-empty__actions">{children}</div>}
    </div>
  );
}

/**
 * DESIGN 6.7: the free daily quota was reached; it resets at midnight Pacific time. Shown above every top-level screen
 * (App, after v1 WEB-09), so it takes the status bar's space itself.
 */
export function QuotaBanner() {
  return (
    <div className="sn-quota" data-testid="quota_banner" role="status">
      <Icon name="round/cloud_off" size={24} />
      <span className="t-body-medium">{str('error_quota')}</span>
    </div>
  );
}

/**
 * "Couldn't load." with Retry (DESIGN 6.7, after v1; LoadError in the app): shown while one of the screen's listeners
 * is failing, where the Offline banner goes, above what the screen still shows. The icon and the words carry the
 * status, not the color alone.
 */
export function LoadError({ onRetry }: { onRetry: () => void }) {
  // The 2026-11 look (DESIGN 19.11): a rounded banner, first in the screen's content.
  return (
    <div className="sn-load-error" data-testid="load_error" role="alert">
      <Icon name="round/error_outline" size={22} />
      <span className="t-body-large sn-load-error__text">{str('load_error')}</span>
      <Button variant="text" className="t-button-large" data-testid="load_error_retry" onClick={onRetry}>
        {str('action_retry')}
      </Button>
    </div>
  );
}

/**
 * How long a screen's data must keep coming from the phone before the Offline banner shows (OFFLINE_BANNER_DELAY_MS
 * in the app; DESIGN 9.5, after v1, 2026-11-21). A screen that opens or starts a new query (Plan's next week) reads
 * the phone first and the server a moment later; without the wait the banner showed for that moment and moved
 * everything under it twice.
 */
export const OFFLINE_BANNER_DELAY_MS = 2_000;

/** Shown once data has come from the phone only for OFFLINE_BANNER_DELAY_MS (OfflineBanner, DESIGN 9.5). */
export function OfflineBanner({ offline }: { offline: boolean }) {
  const shown = useTrueAfter(offline, OFFLINE_BANNER_DELAY_MS);
  if (!offline) return null;
  // While it waits, a hidden mark says the screen is still on the phone's data: the browser tests' sign that the
  // server hasn't answered yet, which the missing banner no longer is.
  if (!shown) return <span hidden data-testid="offline_waiting" />;
  return (
    <div className="sn-offline" data-testid="offline_banner" role="status">
      <Icon name="round/cloud_off" size={20} />
      <span className="t-label-large">{str('offline_banner')}</span>
    </div>
  );
}
