import type { ReactNode } from 'react';
import { str } from '../../core/i18n';
import { Button, Icon, WavyProgress } from '../kit';
import './grocery.css';

/**
 * Shop's header in store mode (DESIGN 20.15; StoreHeader in the app): "In store · Corner Market", what is in the cart
 * and the add field. There is no list picker and nothing to leave with: only the phone's location ends it.
 */
export function StoreHeader({
  storeName,
  listName,
  checkedCount,
  totalCount,
  settings,
  children,
}: {
  storeName: string;
  listName: string;
  checkedCount: number;
  totalCount: number;
  settings: ReactNode;
  children: ReactNode;
}) {
  const progress = str('grocery_in_store_progress', checkedCount, totalCount);
  return (
    <header className="sn-store-header" data-testid="store_header">
      <div className="sn-store-header__column">
        <div className="sn-store-header__top">
          <Icon name="round/storefront" />
          <h1 className="t-screen-title sn-store-header__title">{str('store_title', storeName)}</h1>
          {settings}
        </div>
        <div className="sn-store-header__cart">
          <div className="sn-store-header__line">
            <span className="t-row-title">{totalCount === 0 ? str('grocery_all_caught_up') : progress}</span>
            {listName !== storeName && <span className="t-row-supporting">{str('store_list', listName)}</span>}
          </div>
          {totalCount > 0 && <WavyProgress progress={checkedCount / totalCount} label={progress} />}
        </div>
        {children}
      </div>
    </header>
  );
}

/** Why store mode can't start, with the way to change it (DESIGN 20.15). */
export function LocationNotice({ onTurnOn }: { onTurnOn: () => void }) {
  return (
    <div className="sn-location-notice" data-testid="store_location_notice">
      <Icon name="round/location_on" />
      <span className="t-row-supporting sn-location-notice__text">{str('store_location_off')}</span>
      <Button variant="text" onClick={onTurnOn} data-testid="store_location_turn_on">
        {str('store_location_turn_on')}
      </Button>
    </div>
  );
}
