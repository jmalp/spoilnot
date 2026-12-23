import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { of } from 'rxjs';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { HouseholdSessionProvider, ServicesProvider, type Services } from '../core/services';
import { CommandPalette, type CommandPaletteHandlers } from './CommandPalette';

// jsdom does not implement HTMLDialogElement.showModal / close natively.
if (typeof HTMLDialogElement !== 'undefined' && !HTMLDialogElement.prototype.showModal) {
  HTMLDialogElement.prototype.showModal = function showModal(this: HTMLDialogElement) {
    this.setAttribute('open', '');
  };
  HTMLDialogElement.prototype.close = function close(this: HTMLDialogElement) {
    this.removeAttribute('open');
  };
}

function makeServices(): Services {
  return {
    pantry: {
      observe: vi.fn(() =>
        of({
          products: [],
          batches: [
            {
              id: 'b-milk',
              productId: 'p-milk',
              productName: 'Oat Milk',
              unit: 'l',
              category: 'dairy',
              quantity: 2,
              expiryDate: '2026-12-22',
              dateType: 'use_by',
              location: 'fridge',
              note: null,
              createdAt: 1,
              pendingSync: false,
              openedOn: null,
            },
          ],
          fromCache: false,
        }),
      ),
    },
    recipes: {
      box$: of({
        recipes: [
          {
            id: 'r-pasta',
            content: {
              title: 'Lemon Garlic Pasta',
              ingredients: [],
              steps: [],
              tags: ['quick'],
              servings: 4,
              servingsText: null,
              prepMinutes: 10,
              cookMinutes: 15,
              totalMinutes: 25,
              imageUrl: null,
              sourceUrl: null,
              notes: null,
            },
            favorite: false,
            updatedAt: 1,
            createdAt: 1,
            pendingSync: false,
          },
        ],
        fromCache: false,
      }),
    },
    grocery: {
      observeLists: vi.fn(() => of([{ id: 'l-costco', name: 'Costco', isDefault: false, aisleOrder: [] }])),
    },
  } as unknown as Services;
}

function makeHandlers(): CommandPaletteHandlers {
  return {
    onSelectTab: vi.fn(),
    onAddPantryItem: vi.fn(),
    onOpenPantryBatch: vi.fn(),
    onOpenRecipe: vi.fn(),
    onCreateRecipe: vi.fn(),
    onOpenGroceryList: vi.fn(),
    onOpenInsights: vi.fn(),
    onOpenSettings: vi.fn(),
    onOpenNotifications: vi.fn(),
    onOpenHousehold: vi.fn(),
  };
}

const SESSION = {
  kind: 'inHousehold' as const,
  user: { uid: 'u1', email: 'sam@example.com', displayName: 'Sam' },
  displayName: 'Sam',
  householdId: 'h1',
  role: 'owner' as const,
  units: 'metric' as const,
};

afterEach(cleanup);

describe('CommandPalette', () => {
  it('subscribes to nothing while closed and opens on Cmd+K / Ctrl+K', () => {
    const services = makeServices();
    const handlers = makeHandlers();
    render(
      <ServicesProvider services={services}>
        <HouseholdSessionProvider value={SESSION}>
          <CommandPalette enabled handlers={handlers} />
        </HouseholdSessionProvider>
      </ServicesProvider>,
    );
    expect(screen.queryByTestId('command_palette')).toBeNull();
    expect(services.pantry.observe).not.toHaveBeenCalled();

    fireEvent.keyDown(window, { key: 'k', metaKey: true });
    expect(screen.getByTestId('command_palette')).toBeTruthy();
    expect(services.pantry.observe).toHaveBeenCalledTimes(1);
    expect(screen.getByText('Oat Milk')).toBeTruthy();
    expect(screen.getByText('Lemon Garlic Pasta')).toBeTruthy();
    expect(screen.getByText('Costco')).toBeTruthy();
  });

  it('filters across pantry items and recipes and runs the selected command on Enter', () => {
    const services = makeServices();
    const handlers = makeHandlers();
    render(
      <ServicesProvider services={services}>
        <HouseholdSessionProvider value={SESSION}>
          <CommandPalette enabled handlers={handlers} />
        </HouseholdSessionProvider>
      </ServicesProvider>,
    );
    fireEvent.keyDown(window, { key: 'k', ctrlKey: true });
    const input = screen.getByTestId('command_input');
    fireEvent.change(input, { target: { value: 'lemon' } });
    expect(screen.getByText('Lemon Garlic Pasta')).toBeTruthy();
    expect(screen.queryByText('Oat Milk')).toBeNull();

    fireEvent.keyDown(input, { key: 'Enter' });
    expect(handlers.onOpenRecipe).toHaveBeenCalledWith('r-pasta');
    expect(screen.queryByTestId('command_palette')).toBeNull();
  });

  it.each(['shop', 'groceries'])('finds the Shop tab by "%s"', (query) => {
    const handlers = makeHandlers();
    render(
      <ServicesProvider services={makeServices()}>
        <HouseholdSessionProvider value={SESSION}>
          <CommandPalette enabled handlers={handlers} />
        </HouseholdSessionProvider>
      </ServicesProvider>,
    );
    fireEvent.keyDown(window, { key: 'k', metaKey: true });
    fireEvent.change(screen.getByTestId('command_input'), { target: { value: query } });

    fireEvent.click(screen.getByText('Shop'));
    expect(handlers.onSelectTab).toHaveBeenCalledWith('groceries');
  });
});
