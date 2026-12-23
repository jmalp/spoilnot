import { AppPreferences } from '../core/preferences';
import type { Services } from '../core/services';
import { APP_VERSION } from '../core/version';
import { BrowserLocation } from '../core/location';
import { LocalStoreModeSettings } from '../core/storeModeSettings';
import { pageHidden$, pageVisible$ } from '../core/visibility';
import { RestockRunner } from '../domain/grocery/restock';
import { GroceryService } from '../domain/grocery/service';
import { StoreModeTracker } from '../domain/grocery/storeModeTracker';
import { PantryService } from '../domain/pantry/service';
import { MealPlanService } from '../domain/plan/service';
import { RecipeService } from '../domain/recipes/service';
import { RecipeStore } from '../domain/recipes/store';
import { DeviceSync } from '../domain/notifications';
import { SessionManager } from '../domain/session';
import { STOP_TIMEOUT_MS } from '../domain/shared';
import { systemClock } from '../domain/time';
import { FirestoreActivityRepository } from './activity';
import { FirestoreAppConfigRepository } from './config';
import { FirebaseAuthRepository } from './auth';
import { FirestoreHouseholdExporter } from './export';
import {
  FcmDeviceRegistry,
  FcmPushIdentity,
  FirestoreNotificationPrefsRepository,
  storedFlag,
  TOKEN_TO_DELETE_KEY,
} from './notifications';
import { FirestoreGroceryRepository, groceryMapper } from './grocery';
import { firebase, type FirebaseSdk } from './firebase';
import { FirestoreHouseholdRepository, FirestoreLocalData } from './households';
import { FirestorePantryRepository, pantryMapper } from './pantry';
import { FirestoreMealPlanRepository, mealPlanMapper } from './plan';
import { FirestoreRecipeRepository, recipeMapper } from './recipes';
import { FirestoreStatsRepository, statsMapper } from './stats';
import { FirestoreUserRepository } from './users';
import { cursorMarginMs, SyncLog } from './delta-sync';
import { FirestoreHouseholdWriter } from './writer';

/** The real services, on Firebase (the app's Hilt modules). */
export function createServices(sdk: FirebaseSdk = firebase()): Services {
  const auth = new FirebaseAuthRepository(sdk);
  const users = new FirestoreUserRepository(sdk);
  const households = new FirestoreHouseholdRepository(sdk);
  const push = new FcmPushIdentity(sdk);
  const devices = new FcmDeviceRegistry(sdk, push, APP_VERSION);
  const clock = systemClock;
  const log = new SyncLog(() => clock.now(), undefined, cursorMarginMs());
  const session = new SessionManager(auth, users, households, new FirestoreLocalData(sdk, log), devices);
  const writer = new FirestoreHouseholdWriter(sdk, [
    pantryMapper,
    groceryMapper,
    recipeMapper,
    mealPlanMapper,
    statsMapper,
  ]);
  // One pair of listeners per household (and per list) for every screen, let go 5 s after the last one leaves, or at
  // once when the page leaves the screen (after v1, DESIGN 9.1).
  const pantry = new FirestorePantryRepository(sdk, log, STOP_TIMEOUT_MS, pageHidden$);
  const pantryService = new PantryService(writer, clock);
  const grocery = new FirestoreGroceryRepository(sdk, log, STOP_TIMEOUT_MS, pageHidden$);
  const recipeService = new RecipeService(writer);
  const preferences = new AppPreferences();
  return {
    session,
    auth,
    users,
    households,
    writer,
    pantry,
    pantryService,
    grocery,
    groceryService: new GroceryService(writer, grocery, pantryService),
    restock: new RestockRunner(session, pantry, grocery, writer, clock),
    storeMode: new StoreModeTracker(
      grocery,
      households,
      new BrowserLocation(),
      new LocalStoreModeSettings(preferences),
      pageVisible$,
      clock,
    ),
    recipes: new RecipeStore(session, new FirestoreRecipeRepository(sdk, log), pageHidden$),
    recipeService,
    mealPlan: new FirestoreMealPlanRepository(sdk, log),
    mealPlanService: new MealPlanService(writer, pantryService, recipeService),
    activity: new FirestoreActivityRepository(sdk, log),
    stats: new FirestoreStatsRepository(sdk),
    exporter: new FirestoreHouseholdExporter(sdk, clock, APP_VERSION),
    notificationPrefs: new FirestoreNotificationPrefsRepository(sdk),
    deviceSync: new DeviceSync(session.session$, devices, push, storedFlag(TOKEN_TO_DELETE_KEY)),
    appConfig: new FirestoreAppConfigRepository(sdk),
    preferences,
    clock,
  };
}
