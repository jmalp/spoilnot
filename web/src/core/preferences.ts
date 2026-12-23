// Small settings kept on this phone, not in the household (AppPreferences in the app, DESIGN 7.3): System, Light or
// Dark, the color theme, the first day of Plan's week, whether notifications were explained, whether the Add to Home Screen card was put away and whether Groceries' aisle hint was answered. Stored in localStorage; without it (private browsing)
// they last until the app closes.
import { isWeekStart, type WeekStart } from '../domain/plan/week';
import { DEFAULT_THEME, isThemeId, type ThemeId } from '../theme/theme';

/** Settings > Appearance (DESIGN 5.6). */
export type ThemeMode = 'system' | 'light' | 'dark';
export const THEME_MODES: readonly ThemeMode[] = ['system', 'light', 'dark'];

export type Preferences = {
  themeMode: ThemeMode;
  /** Settings > Appearance > Colors (DESIGN 6.4); the web app has no Wallpaper (18.1), so Spoil Not green. */
  colorTheme: ThemeId;
  /** Settings > Appearance > Week starts on (web only, after v1, WEB-08; DESIGN 5.9, 18.1). */
  weekStart: WeekStart;
  /** The notification explanation (DESIGN 5.4) was answered or not needed; it is not shown again. */
  notificationExplainerShown: boolean;
  /** Home's Add to Home Screen card (DESIGN 18.1) was answered Not now. */
  installHelpDismissed: boolean;
  /** Groceries' "Aisles follow the order you shop in" was answered Got it (after v1, UX-08; aisle_hint_done). */
  aisleHintDone: boolean;
  /** Single-key shortcuts ("/" and "N") in a wide window (WCAG 2.1.4; on by default). */
  keyboardShortcuts: boolean;
  /** Normalized grocery nameKeys previously skipped in Add to pantry (non-food items remembered on this device). */
  skippedGroceryKeys: readonly string[];
  /** Planned meals answered with No in "Did you cook this?" on this device (DESIGN 5.9). */
  notCookedMeals: readonly string[];
  /** Last selected grocery list ID on this device (persisted across reloads). */
  selectedGroceryListId: string | null;
  /** Smart automations (all $0 on-device, toggleable in Settings). */
  autoGeofence: boolean;
  /** The household sees the store this phone is at (DESIGN 20.16). */
  shareStorePresence: boolean;
  /** "Your household can see that." was shown once on this phone. */
  storeShareTold: boolean;
  autoExitUnpack: boolean;
  autoRouteStore: boolean;
  autoFreezeThawExpiry: boolean;
  quietBestBefore: boolean;
};

export const PREFERENCE_KEYS = {
  themeMode: 'spoilnot.themeMode',
  colorTheme: 'spoilnot.colorTheme',
  weekStart: 'spoilnot.weekStart',
  notificationExplainerShown: 'spoilnot.notificationExplainerShown',
  installHelpDismissed: 'spoilnot.installHelpDismissed',
  aisleHintDone: 'spoilnot.aisleHintDone',
  keyboardShortcuts: 'spoilnot.keyboardShortcuts',
  skippedGroceryKeys: 'spoilnot.skippedGroceryKeys',
  notCookedMeals: 'spoilnot.notCookedMeals',
  selectedGroceryListId: 'spoilnot.selectedGroceryListId',
  autoGeofence: 'spoilnot.autoGeofence',
  shareStorePresence: 'spoilnot.shareStorePresence',
  storeShareTold: 'spoilnot.storeShareTold',
  autoExitUnpack: 'spoilnot.autoExitUnpack',
  autoRouteStore: 'spoilnot.autoRouteStore',
  autoFreezeThawExpiry: 'spoilnot.autoFreezeThawExpiry',
  quietBestBefore: 'spoilnot.quietBestBefore',
} as const;

const MAX_SKIPPED_KEYS = 200;

function parseStringList(raw: string | null): string[] {
  if (!raw) return [];
  try {
    const parsed: unknown = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    const seen = new Set<string>();
    const out: string[] = [];
    for (const item of parsed) {
      if (typeof item === 'string' && item !== '' && !seen.has(item)) {
        seen.add(item);
        out.push(item);
        if (out.length >= MAX_SKIPPED_KEYS) break;
      }
    }
    return out;
  } catch {
    return [];
  }
}

/** Updates the remembered non-food grocery nameKeys: adds newly skipped keys and removes items added to pantry. */
export function mergeSkippedGroceryKeys(
  current: readonly string[],
  skipped: readonly string[],
  added: readonly string[],
): string[] {
  const removed = new Set(added);
  const next = current.filter((k) => !removed.has(k));
  const seen = new Set(next);
  for (const key of skipped) {
    if (key !== '' && !seen.has(key)) {
      seen.add(key);
      next.push(key);
    }
  }
  return next.slice(-MAX_SKIPPED_KEYS);
}

function defaultStorage(): Storage | null {
  try {
    return localStorage;
  } catch {
    return null;
  }
}

/** The preferences as a store for useSyncExternalStore: [get] returns the same object until something changes. */
export class AppPreferences {
  private value: Preferences;
  private readonly listeners = new Set<() => void>();

  constructor(private readonly storage: Storage | null = defaultStorage()) {
    const read = (key: string) => {
      try {
        return storage?.getItem(key) ?? null;
      } catch {
        return null;
      }
    };
    const mode = read(PREFERENCE_KEYS.themeMode);
    const theme = read(PREFERENCE_KEYS.colorTheme);
    const weekStart = read(PREFERENCE_KEYS.weekStart);
    this.value = {
      themeMode: THEME_MODES.includes(mode as ThemeMode) ? (mode as ThemeMode) : 'system',
      // A theme only Android has (Wallpaper) shows as the Spoil Not green.
      colorTheme: isThemeId(theme) ? theme : DEFAULT_THEME,
      weekStart: isWeekStart(weekStart) ? weekStart : 'auto',
      notificationExplainerShown: read(PREFERENCE_KEYS.notificationExplainerShown) === 'true',
      installHelpDismissed: read(PREFERENCE_KEYS.installHelpDismissed) === 'true',
      aisleHintDone: read(PREFERENCE_KEYS.aisleHintDone) === 'true',
      keyboardShortcuts: read(PREFERENCE_KEYS.keyboardShortcuts) !== 'false',
      skippedGroceryKeys: parseStringList(read(PREFERENCE_KEYS.skippedGroceryKeys)),
      notCookedMeals: parseStringList(read(PREFERENCE_KEYS.notCookedMeals)),
      selectedGroceryListId: read(PREFERENCE_KEYS.selectedGroceryListId) || null,
      autoGeofence: read(PREFERENCE_KEYS.autoGeofence) !== 'false',
      shareStorePresence: read(PREFERENCE_KEYS.shareStorePresence) !== 'false',
      storeShareTold: read(PREFERENCE_KEYS.storeShareTold) === 'true',
      autoExitUnpack: read(PREFERENCE_KEYS.autoExitUnpack) !== 'false',
      autoRouteStore: read(PREFERENCE_KEYS.autoRouteStore) !== 'false',
      autoFreezeThawExpiry: read(PREFERENCE_KEYS.autoFreezeThawExpiry) !== 'false',
      quietBestBefore: read(PREFERENCE_KEYS.quietBestBefore) === 'true',
    };
  }

  readonly get = (): Preferences => this.value;

  readonly subscribe = (listener: () => void): (() => void) => {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  };

  set(change: Partial<Preferences>): void {
    this.value = { ...this.value, ...change };
    for (const [key, value] of Object.entries(change)) {
      try {
        const storageKey = PREFERENCE_KEYS[key as keyof Preferences];
        if (value === null) {
          this.storage?.removeItem(storageKey);
        } else {
          const encoded = Array.isArray(value) ? JSON.stringify(value) : String(value);
          this.storage?.setItem(storageKey, encoded);
        }
      } catch {
        // Full or unavailable storage: the choice lasts until the app closes.
      }
    }
    this.listeners.forEach((listener) => listener());
  }
}
