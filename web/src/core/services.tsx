import { createContext, useContext, useSyncExternalStore, type ReactNode } from 'react';
import type { AuthRepository, UserRepository } from '../domain/account';
import type { GroceryRepository } from '../domain/grocery/models';
import type { RestockRunner } from '../domain/grocery/restock';
import type { GroceryService } from '../domain/grocery/service';
import type { StoreModeTracker } from '../domain/grocery/storeModeTracker';
import type { ActivityRepository } from '../domain/home/models';
import type { HouseholdRepository } from '../domain/household';
import type { StatsRepository } from '../domain/insights/insights';
import type { RecipeService } from '../domain/recipes/service';
import type { RecipeStore } from '../domain/recipes/store';
import type { PantryRepository } from '../domain/pantry/repository';
import type { MealPlanRepository } from '../domain/plan/models';
import type { MealPlanService } from '../domain/plan/service';
import type { PantryService } from '../domain/pantry/service';
import type { HouseholdExporter } from '../domain/settings/export';
import type { DeviceSync, NotificationPrefsRepository } from '../domain/notifications';
import type { Session, SessionManager } from '../domain/session';
import type { Clock } from '../domain/time';
import type { AppConfigRepository } from '../domain/updates';
import type { HouseholdWriter } from '../domain/write';
import type { AppPreferences, Preferences } from './preferences';

/** What screens use (the app's Hilt graph): repositories and the session. Tests pass fakes. */
export type Services = {
  session: SessionManager;
  auth: AuthRepository;
  users: UserRepository;
  households: HouseholdRepository;
  writer: HouseholdWriter;
  pantry: PantryRepository;
  pantryService: PantryService;
  grocery: GroceryRepository;
  groceryService: GroceryService;
  /** Adds low staples to the default list on every phone (DESIGN 9.6); started by the signed-in shell. */
  restock: RestockRunner;
  /** Whether this phone is at a saved store (DESIGN 20.15); started by the signed-in shell. */
  storeMode: StoreModeTracker;
  /** The recipe box, one listener shared by the recipe screens. */
  recipes: RecipeStore;
  recipeService: RecipeService;
  mealPlan: MealPlanRepository;
  mealPlanService: MealPlanService;
  activity: ActivityRepository;
  stats: StatsRepository;
  /** Settings > Notifications (DESIGN 10.2). */
  notificationPrefs: NotificationPrefsRepository;
  /** Registers this phone for digests; started with the app (DESIGN 18.4). */
  deviceSync: DeviceSync;
  /** Settings > Data > Export (DESIGN 13.4). */
  exporter: HouseholdExporter;
  /** config/app: the oldest web build the data still supports (DESIGN 18.5). */
  appConfig: AppConfigRepository;
  /** Theme, colors and the notification explanation, kept on this phone. */
  preferences: AppPreferences;
  clock: Clock;
};

const Context = createContext<Services | null>(null);

export function ServicesProvider({ services, children }: { services: Services; children: ReactNode }) {
  return <Context.Provider value={services}>{children}</Context.Provider>;
}

export function useServices(): Services {
  const services = useContext(Context);
  if (!services) throw new Error('useServices outside ServicesProvider');
  return services;
}

/** This phone's preferences, re-rendering when they change. */
export function usePreferences(): Preferences {
  const { preferences } = useServices();
  return useSyncExternalStore(preferences.subscribe, preferences.get);
}

const NOOP_SUBSCRIBE = () => () => undefined;
const NO_PREFERENCES = () => null;

/** Preferences when rendered inside ServicesProvider, or null in isolated kit tests. */
export function useOptionalPreferences(): Preferences | null {
  const services = useContext(Context);
  return useSyncExternalStore(
    services ? services.preferences.subscribe : NOOP_SUBSCRIBE,
    services ? services.preferences.get : NO_PREFERENCES,
  );
}

export type InHousehold = Extract<Session, { kind: 'inHousehold' }>;

const HouseholdSession = createContext<InHousehold | null>(null);

/** The signed-in member's session, below the app shell. */
export const HouseholdSessionProvider = HouseholdSession.Provider;

export function useHouseholdSession(): InHousehold {
  const session = useContext(HouseholdSession);
  if (!session) throw new Error('useHouseholdSession outside the app shell');
  return session;
}

export function useOptionalHouseholdSession(): InHousehold | null {
  return useContext(HouseholdSession);
}
