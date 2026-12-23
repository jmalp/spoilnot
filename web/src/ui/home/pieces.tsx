import type { ReactNode } from 'react';
import { plural, str } from '../../core/i18n';
import { Button, Icon, PlainCard, type IconName } from '../kit';
import type { HomeNavigation } from './HomeScreen';

/** A card in one color of the theme (DESIGN 20.4; ColorCard in the app). */
export function ColorCard({
  color,
  testId,
  children,
}: {
  color: 'primary' | 'tertiary';
  testId: string;
  children: ReactNode;
}) {
  return (
    <section className={`sn-home-color sn-home-color--${color}`} data-testid={testId}>
      {children}
    </section>
  );
}

/** Nothing to show: a compact plain card with an icon, the title and one line (after v1). */
export function CalmCard({
  title,
  message,
  icon,
  testId,
  footer,
}: {
  title: string;
  message: string;
  icon: IconName;
  testId: string;
  /** A last line under the card's row. */
  footer?: ReactNode;
}) {
  return (
    <PlainCard className="sn-home-calm" data-testid={testId}>
      <div className="sn-home-calm__row">
        <span className="c-primary">
          <Icon name={icon} />
        </span>
        <div className="sn-home-calm__text">
          <h2 className="t-row-title">{title}</h2>
          <span className="t-body-medium c-on-surface-variant">{message}</span>
        </div>
      </div>
      {footer}
    </PlainCard>
  );
}

/** "Did you cook Pancakes?" (DESIGN 5.9). */
export function CookedQuestionCard({ title, onYes, onNo }: { title: string; onYes: () => void; onNo: () => void }) {
  return (
    <ColorCard color="primary" testId="card_home_cooked">
      <h2 className="t-section-title">{str('home_cooked_question', title)}</h2>
      <p className="t-row-supporting">{str('home_cooked_help')}</p>
      <div className="sn-home-cooked__actions">
        <Button className="t-button-medium" data-testid="home_cooked_yes" onClick={onYes}>
          {str('home_cooked_yes')}
        </Button>
        <Button variant="text" large className="t-button-medium" data-testid="home_cooked_no" onClick={onNo}>
          {str('home_cooked_no')}
        </Button>
      </div>
    </ColorCard>
  );
}

/** Quick-start actions for a brand-new empty household. */
export function StartHereCard({ navigation }: { navigation: HomeNavigation }) {
  return (
    <PlainCard className="sn-home-card" data-testid="card_home_start_here">
      <div className="sn-home-card__header">
        <span className="c-primary">
          <Icon name="round/add" />
        </span>
        <h2 className="t-section-title">{str('home_start_here_title')}</h2>
      </div>
      <p className="t-body-medium c-on-surface-variant sn-start-here__body">{str('home_start_here_body')}</p>
      <div className="sn-start-here__actions">
        <Button variant="tonal" icon="round/add" onClick={() => navigation.openPantry('all')}>
          {str('action_add_item')}
        </Button>
        <Button variant="tonal" icon="round/list_alt" onClick={navigation.openGroceries}>
          {str('tab_shop')}
        </Button>
        <Button variant="tonal" icon="outlined/menu_book" onClick={navigation.openRecipes}>
          {str('tab_recipes')}
        </Button>
      </div>
    </PlainCard>
  );
}

/** Shown to the owner while someone is waiting for approval (DESIGN 5.6). */
export function JoinRequestsCard({ count, onReview }: { count: number; onReview: () => void }) {
  return (
    <section className="sn-home-join" data-testid="card_home_join_requests">
      {/* From 1.5x text the button goes under the sentence; beside it, the sentence broke one syllable per line and
          Review ran out of its button (after v1, review A11Y-04). */}
      <div className="sn-home-join__row">
        <span className="sn-home-join__text">
          <Icon name="round/group_add" />
          <span className="t-row-title">{plural('home_join_requests', count, count)}</span>
        </span>
        <Button large className="t-button-medium" onClick={onReview}>
          {str('action_review')}
        </Button>
      </div>
    </section>
  );
}

/** Shown on the first load only (DESIGN 6.7); still when reduce motion is on. */
export function SkeletonCard() {
  return (
    <PlainCard data-testid="home_skeleton">
      <div className="sn-skeleton" aria-hidden>
        <span style={{ width: '40%', height: 20 }} />
        <span style={{ width: '90%', height: 16 }} />
        <span style={{ width: '70%', height: 16 }} />
      </div>
    </PlainCard>
  );
}
