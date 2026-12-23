import { useEffect, useMemo, useRef, useState } from 'react';
import { catchError, of } from 'rxjs';
import { useObservable } from '../core/hooks';
import { str } from '../core/i18n';
import type { Tab } from '../core/navigation';
import { useHouseholdSession, useServices } from '../core/services';
import type { GroceryList } from '../domain/grocery/models';
import type { PantryData } from '../domain/pantry/models';
import { Icon, type IconName } from './kit';

export type CommandPaletteHandlers = {
  onSelectTab: (tab: Tab) => void;
  onAddPantryItem: () => void;
  onOpenPantryBatch: (batchId: string) => void;
  onOpenRecipe: (id: string) => void;
  onCreateRecipe: () => void;
  onOpenGroceryList: (listId: string) => void;
  onOpenInsights: () => void;
  onOpenSettings: () => void;
  onOpenNotifications: () => void;
  onOpenHousehold: () => void;
};

type CommandItem = {
  id: string;
  section: string;
  label: string;
  subtitle?: string;
  icon: IconName;
  keywords?: string;
  run: () => void;
};

const OPEN_CMD_EVENT = 'spoilnot:open-cmd';

/** Programmatically opens the desktop Cmd+K Quick Jump command palette (e.g. from Home's search pill). */
export function openCommandPalette(): void {
  if (typeof window !== 'undefined') window.dispatchEvent(new CustomEvent(OPEN_CMD_EVENT));
}

/**
 * Global Cmd+K / Ctrl+K command palette for wide desktop viewports. Subscribes to pantry, recipes, and grocery lists
 * lazily ONLY while the dialog is open (zero standing Firestore listeners while closed).
 */
export function CommandPalette({ enabled, handlers }: { enabled: boolean; handlers: CommandPaletteHandlers }) {
  const [open, setOpen] = useState(false);

  useEffect(() => {
    if (!enabled) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.isComposing || event.repeat) return;
      if ((event.metaKey || event.ctrlKey) && !event.altKey && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        setOpen((prev) => !prev);
      }
    };
    const onOpen = () => setOpen(true);
    window.addEventListener('keydown', onKey);
    window.addEventListener(OPEN_CMD_EVENT, onOpen);
    return () => {
      window.removeEventListener('keydown', onKey);
      window.removeEventListener(OPEN_CMD_EVENT, onOpen);
    };
  }, [enabled]);

  if (!enabled || !open) return null;
  return <CommandPaletteDialog handlers={handlers} onClose={() => setOpen(false)} />;
}

function CommandPaletteDialog({ handlers, onClose }: { handlers: CommandPaletteHandlers; onClose: () => void }) {
  const me = useHouseholdSession();
  const { pantry, recipes, grocery } = useServices();
  const hid = me.householdId;
  const dialogRef = useRef<HTMLDialogElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const [query, setQuery] = useState('');
  const [activeIndex, setActiveIndex] = useState(0);

  const pantryData = useObservable<PantryData | null>(
    useMemo(() => pantry.observe(hid).pipe(catchError(() => of(null))), [pantry, hid]),
    null,
  );
  const box = useObservable(recipes.box$, null);
  const lists = useObservable<GroceryList[]>(
    useMemo(() => grocery.observeLists(hid).pipe(catchError(() => of([] as GroceryList[]))), [grocery, hid]),
    [],
  );

  useEffect(() => {
    const el = dialogRef.current;
    if (el && !el.open) el.showModal();
    inputRef.current?.focus();
    return () => el?.close();
  }, []);

  const items = useMemo<CommandItem[]>(() => {
    const q = query.trim().toLowerCase();
    const matches = (label: string, subtitle?: string, keywords?: string) => {
      if (!q) return true;
      return (
        label.toLowerCase().includes(q) ||
        (subtitle?.toLowerCase().includes(q) ?? false) ||
        (keywords?.toLowerCase().includes(q) ?? false)
      );
    };

    const actions: CommandItem[] = [
      {
        id: 'act-add-item',
        section: str('web_command_group_actions'),
        label: str('action_add_item'),
        icon: 'round/add',
        keywords: 'pantry stock food new',
        run: handlers.onAddPantryItem,
      },
      {
        id: 'act-add-recipe',
        section: str('web_command_group_actions'),
        label: str('recipe_add'),
        icon: 'outlined/menu_book',
        keywords: 'create new recipe cook',
        run: handlers.onCreateRecipe,
      },
      {
        id: 'act-insights',
        section: str('web_command_group_actions'),
        label: str('insights_title'),
        icon: 'round/emoji_events',
        keywords: 'stats waste kitchen month',
        run: handlers.onOpenInsights,
      },
      {
        id: 'act-settings',
        section: str('web_command_group_actions'),
        label: str('settings'),
        icon: 'round/person',
        keywords: 'preferences theme dark light',
        run: handlers.onOpenSettings,
      },
      {
        id: 'act-household',
        section: str('web_command_group_actions'),
        label: str('settings_household'),
        icon: 'round/group',
        keywords: 'members invite locations',
        run: handlers.onOpenHousehold,
      },
      {
        id: 'act-notifications',
        section: str('web_command_group_actions'),
        label: str('settings_notifications'),
        icon: 'round/notifications',
        keywords: 'reminders digest alerts',
        run: handlers.onOpenNotifications,
      },
    ];

    const tabs: CommandItem[] = [
      {
        id: 'tab-home',
        section: str('web_command_title'),
        label: str('tab_home'),
        icon: 'outlined/home',
        run: () => handlers.onSelectTab('home'),
      },
      {
        id: 'tab-pantry',
        section: str('web_command_title'),
        label: str('tab_pantry'),
        icon: 'outlined/kitchen',
        run: () => handlers.onSelectTab('pantry'),
      },
      {
        id: 'tab-plan',
        section: str('web_command_title'),
        label: str('tab_plan'),
        icon: 'outlined/calendar_month',
        run: () => handlers.onSelectTab('plan'),
      },
      {
        id: 'tab-recipes',
        section: str('web_command_title'),
        label: str('tab_recipes'),
        icon: 'outlined/menu_book',
        run: () => handlers.onSelectTab('recipes'),
      },
      {
        id: 'tab-groceries',
        section: str('web_command_title'),
        label: str('tab_shop'),
        icon: 'outlined/shopping_cart',
        keywords: 'groceries grocery list',
        run: () => handlers.onSelectTab('groceries'),
      },
    ];

    const out: CommandItem[] = [];
    for (const item of actions) if (matches(item.label, item.subtitle, item.keywords)) out.push(item);
    for (const item of tabs) if (matches(item.label, item.subtitle, item.keywords)) out.push(item);

    const pantryMatches: CommandItem[] = [];
    for (const batch of pantryData?.batches ?? []) {
      if (batch.quantity <= 0) continue;
      if (!q && pantryMatches.length >= 4) break;
      if (matches(batch.productName, batch.location)) {
        pantryMatches.push({
          id: `pantry-${batch.id}`,
          section: str('web_command_group_pantry'),
          label: batch.productName,
          subtitle: batch.expiryDate ? `${batch.location} · ${batch.expiryDate}` : batch.location,
          icon: 'outlined/kitchen',
          run: () => handlers.onOpenPantryBatch(batch.id),
        });
        if (pantryMatches.length >= 8) break;
      }
    }
    out.push(...pantryMatches);

    const recipeMatches: CommandItem[] = [];
    for (const recipe of box?.recipes ?? []) {
      if (!q && recipeMatches.length >= 4) break;
      if (matches(recipe.content.title, recipe.content.tags.join(' '))) {
        recipeMatches.push({
          id: `recipe-${recipe.id}`,
          section: str('web_command_group_recipes'),
          label: recipe.content.title,
          icon: 'outlined/menu_book',
          run: () => handlers.onOpenRecipe(recipe.id),
        });
        if (recipeMatches.length >= 8) break;
      }
    }
    out.push(...recipeMatches);

    if (lists.length > 0) {
      for (const list of lists) {
        if (matches(list.name)) {
          out.push({
            id: `list-${list.id}`,
            section: str('web_command_group_lists'),
            label: list.name,
            icon: 'outlined/shopping_cart',
            run: () => handlers.onOpenGroceryList(list.id),
          });
        }
      }
    }

    return out;
  }, [query, pantryData, box, lists, handlers]);

  const clampedIndex = items.length === 0 ? 0 : Math.min(activeIndex, items.length - 1);

  const runItem = (item: CommandItem) => {
    onClose();
    item.run();
  };

  let lastSection = '';

  return (
    <dialog
      ref={dialogRef}
      className="sn-command-dialog"
      aria-label={str('web_command_title')}
      data-testid="command_palette"
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
      onClick={(e) => {
        if (e.target === dialogRef.current) onClose();
      }}
    >
      <div className="sn-command">
        <div className="sn-command__search">
          <Icon name="round/search" size={20} />
          <input
            ref={inputRef}
            type="text"
            role="combobox"
            aria-expanded="true"
            aria-controls="sn-command-list"
            aria-activedescendant={items[clampedIndex]?.id}
            aria-label={str('web_command_title')}
            placeholder={str('web_command_placeholder')}
            value={query}
            data-testid="command_input"
            className="sn-command__input t-body-large"
            onChange={(e) => {
              setQuery(e.target.value);
              setActiveIndex(0);
            }}
            onKeyDown={(e) => {
              if (e.key === 'ArrowDown') {
                e.preventDefault();
                if (items.length > 0) setActiveIndex((i) => (i + 1) % items.length);
              } else if (e.key === 'ArrowUp') {
                e.preventDefault();
                if (items.length > 0) setActiveIndex((i) => (i - 1 + items.length) % items.length);
              } else if (e.key === 'Enter' && items[clampedIndex]) {
                e.preventDefault();
                runItem(items[clampedIndex]!);
              }
            }}
          />
          <kbd className="sn-kbd t-label-small">Esc</kbd>
        </div>
        <div id="sn-command-list" role="listbox" className="sn-command__list">
          {items.length === 0 ? (
            <p className="t-body-medium c-on-surface-variant sn-command__empty">{str('web_command_empty')}</p>
          ) : (
            items.map((item, idx) => {
              const showHeader = item.section !== lastSection;
              lastSection = item.section;
              const selected = idx === clampedIndex;
              return (
                <div key={item.id}>
                  {showHeader && (
                    <div className="t-label-small c-on-surface-variant sn-command__section">{item.section}</div>
                  )}
                  <button
                    id={item.id}
                    type="button"
                    role="option"
                    aria-selected={selected}
                    className={`sn-command__row m3-state ${selected ? 'sn-command__row--active' : ''}`}
                    data-testid={`command_item_${item.id}`}
                    onMouseEnter={() => setActiveIndex(idx)}
                    onClick={() => runItem(item)}
                  >
                    <span className="c-on-surface-variant sn-command__icon" aria-hidden>
                      <Icon name={item.icon} size={20} />
                    </span>
                    <span className="sn-command__text">
                      <span className="t-row-title">{item.label}</span>
                      {item.subtitle && <span className="t-body-small c-on-surface-variant">{item.subtitle}</span>}
                    </span>
                  </button>
                </div>
              );
            })
          )}
        </div>
      </div>
    </dialog>
  );
}
