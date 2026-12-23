import { plural, str } from '../../core/i18n';
import type { StoreVisitors } from '../../domain/grocery/shoppers';
import { Icon, ListGroup } from '../kit';
import './shoppers.css';

/** Who is at a store, with what is left on its list; null until the items are read. */
export type StoreNow = { visitors: StoreVisitors; left: number | null };

/**
 * Home's rows for the stores someone is at (DESIGN 20.16; StoresNow in the app). While you are in one yourself, the
 * others only inform: they lead nowhere.
 */
export function StoresNow({ stores, onOpenList }: { stores: StoreNow[]; onOpenList: (listId: string) => void }) {
  const youShop = stores.some((s) => s.visitors.you);
  return (
    <ListGroup className="sn-stores-now" data-testid="home_stores">
      {stores.map(({ visitors, left }) => (
        <ShoppersRow
          key={visitors.listId}
          visitors={visitors}
          title={shoppersTitle(visitors)}
          supporting={left === null ? null : leftToGet(left, !youShop)}
          onClick={visitors.you || !youShop ? () => onOpenList(visitors.listId) : undefined}
          testId={`home_store_${visitors.listId}`}
        />
      ))}
    </ListGroup>
  );
}

/** Shop's card on a list someone else is shopping; [inStore] when you are there too (ShoppersCard in the app). */
export function ShoppersCard({
  visitors,
  inStore,
  got,
  total,
}: {
  visitors: StoreVisitors;
  inStore: boolean;
  got: number;
  total: number;
}) {
  const others = { ...visitors, you: false };
  const many = others.others.length > 1;
  return (
    <ListGroup className="sn-shoppers-card">
      <ShoppersRow
        visitors={others}
        title={
          inStore
            ? str(many ? 'store_here_too_many' : 'store_here_too_one', joinNames(others.others))
            : shoppersTitle(others)
        }
        supporting={
          inStore
            ? str(many ? 'store_all_see' : 'store_both_see')
            : total === 0
              ? null
              : str('store_card_progress', got, total)
        }
        testId="grocery_shoppers"
      />
    </ListGroup>
  );
}

function ShoppersRow({
  visitors,
  title,
  supporting,
  onClick,
  testId,
}: {
  visitors: StoreVisitors;
  title: string;
  supporting: string | null;
  onClick?: () => void;
  testId: string;
}) {
  const content = (
    <>
      <PeopleCircles visitors={visitors} />
      <span className="sn-shoppers__text">
        <span className="t-row-title">{title}</span>
        {supporting && <span className="t-row-supporting">{supporting}</span>}
      </span>
      {onClick && <Icon name="round/chevron_right" />}
    </>
  );
  return onClick ? (
    <button
      type="button"
      className="sn-segment sn-shoppers m3-state"
      data-testid={testId}
      aria-description={str('store_open_list')}
      onClick={onClick}
    >
      {content}
    </button>
  ) : (
    <div className="sn-segment sn-shoppers" data-testid={testId}>
      {content}
    </div>
  );
}

const MAX_CIRCLES = 3;

/** Up to three overlapping circles: a person icon for you, then initials. The row's title says the names. */
function PeopleCircles({ visitors }: { visitors: StoreVisitors }) {
  return (
    <span className="sn-people" aria-hidden>
      {visitors.you && (
        <span className="sn-people__one sn-people__one--you">
          <Icon name="round/person" />
        </span>
      )}
      {visitors.others.slice(0, MAX_CIRCLES - Number(visitors.you)).map((name, i) => (
        <span className="sn-people__one" key={i}>
          {[...name.trim()][0]?.toUpperCase()}
        </span>
      ))}
    </span>
  );
}

/** "Jordan is at Costco", "You and Jordan are at Costco". */
function shoppersTitle({ you, others, storeName }: StoreVisitors): string {
  if (you && others.length === 0) return str('store_at_you', storeName);
  const people = [...(you ? [str('activity_you')] : []), ...others];
  return str(people.length === 1 ? 'store_at_one' : 'store_at_many', joinNames(people), storeName);
}

/** "4 left to get", with "Need anything?" while you aren't shopping yourself. */
function leftToGet(left: number, ask: boolean): string {
  if (left === 0) return str('store_all_in_cart');
  const text = plural('store_left_to_get', left, left);
  return ask ? str('store_need_anything', text) : text;
}

/** "Alex", "Alex and Jordan", "Alex, Jordan and Taylor", "Alex, Jordan and 2 more". */
function joinNames(names: string[]): string {
  const [one = '', two = '', three = ''] = names;
  if (names.length < 2) return one;
  if (names.length === 2) return str('names_two', one, two);
  if (names.length === 3) return str('names_three', one, two, three);
  return plural('names_more', names.length - 2, one, two, names.length - 2);
}

/** The list menu's tag: "Jordan is there", "2 people there". */
export function shoppersTag(others: string[]): string {
  return others.length === 1
    ? str('store_tag_one', others[0]!)
    : plural('store_tag_many', others.length, others.length);
}
