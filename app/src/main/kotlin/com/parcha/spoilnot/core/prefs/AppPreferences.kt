package com.parcha.spoilnot.core.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.feature.grocery.domain.SharedVisit
import com.parcha.spoilnot.feature.grocery.domain.StoreMemory
import com.parcha.spoilnot.feature.grocery.domain.StoreModeSettings
import com.parcha.spoilnot.feature.grocery.domain.StoreStay
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "app_preferences")

/** Settings > Appearance (DESIGN 5.6). */
enum class ThemeMode { System, Light, Dark }

/** Settings > Appearance > Week starts on (Plan). */
enum class WeekStart(val wire: String) {
    Auto("auto"),
    Sunday("sunday"),
    Monday("monday"),
    ;

    fun firstDayOfWeek(locale: java.util.Locale = java.util.Locale.getDefault()): java.time.DayOfWeek = when (this) {
        Auto -> java.time.temporal.WeekFields.of(locale).firstDayOfWeek
        Sunday -> java.time.DayOfWeek.SUNDAY
        Monday -> java.time.DayOfWeek.MONDAY
    }

    companion object {
        fun fromWire(value: String?): WeekStart = entries.firstOrNull { it.wire == value } ?: Auto
    }
}

/** Small on-device settings that are not household data (DESIGN 7.3: androidx.datastore). */
@Singleton
class AppPreferences @Inject constructor(@param:ApplicationContext private val context: Context) : StoreModeSettings {
    private val explainerShown = booleanPreferencesKey("notification_explainer_shown")
    private val tourDoneKey = booleanPreferencesKey("tour_done")
    private val themeModeKey = stringPreferencesKey("theme_mode")

    /** Before the preset themes: the Material You switch. Read only, to keep an older choice. */
    private val dynamicColorKey = booleanPreferencesKey("dynamic_color")
    private val crashReportsKey = booleanPreferencesKey("crash_reports")

    private val colorThemeKey = stringPreferencesKey("color_theme")

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        ThemeMode.entries.firstOrNull { it.name == prefs[themeModeKey] } ?: ThemeMode.System
    }

    /**
     * Settings > Appearance > Colors (DESIGN 6.4), Wallpaper by default. Phones from before the presets keep their
     * choice: the old "Colors from your wallpaper" switch turned off means the Spoil Not green.
     */
    val colorTheme: Flow<ColorTheme> = context.dataStore.data.map { prefs ->
        ColorTheme.fromId(prefs[colorThemeKey])
            ?: if (prefs[dynamicColorKey] == false) ColorTheme.SpoilNot else ColorTheme.Wallpaper
    }

    /** Crash reports, on by default with an off switch (DESIGN 2 telemetry). */
    val crashReports: Flow<Boolean> = context.dataStore.data.map { it[crashReportsKey] != false }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeModeKey] = mode.name }
    }

    suspend fun setColorTheme(theme: ColorTheme) {
        context.dataStore.edit { it[colorThemeKey] = theme.id }
    }

    suspend fun setCrashReports(enabled: Boolean) {
        context.dataStore.edit { it[crashReportsKey] = enabled }
    }

    val notificationExplainerShown: Flow<Boolean> = context.dataStore.data.map { it[explainerShown] == true }

    /** The notification explanation was answered on this phone, or not needed (DESIGN 5.4; once per phone). */
    suspend fun markNotificationExplainerShown() = setNotificationExplainerShown(true)

    /** Tests start a phone that has not explained reminders yet. */
    internal suspend fun setNotificationExplainerShown(shown: Boolean) {
        context.dataStore.edit { it[explainerShown] = shown }
    }

    /** The app tour (DESIGN 5.8) was finished or skipped on this phone; false starts it on the next Home. */
    val tourDone: Flow<Boolean> = context.dataStore.data.map { it[tourDoneKey] == true }

    suspend fun setTourDone(done: Boolean) {
        context.dataStore.edit { it[tourDoneKey] = done }
    }

    private val aisleHintDoneKey = booleanPreferencesKey("aisle_hint_done")

    /** Groceries' one-time hint that aisles follow the store order (DESIGN 5.3, after v1) was dismissed here. */
    val aisleHintDone: Flow<Boolean> = context.dataStore.data.map { it[aisleHintDoneKey] == true }

    suspend fun setAisleHintDone() {
        context.dataStore.edit { it[aisleHintDoneKey] = true }
    }

    private val skippedGroceryKeysKey = stringSetPreferencesKey("skipped_grocery_keys")
    private val notCookedMealsKey = stringSetPreferencesKey("not_cooked_meals")
    private val weekStartKey = stringPreferencesKey("week_start")
    private val selectedGroceryListIdKey = stringPreferencesKey("selected_grocery_list_id")
    private val autoGeofenceKey = booleanPreferencesKey("auto_geofence")
    private val shareStoreKey = booleanPreferencesKey("share_store_presence")
    private val storeShareToldKey = booleanPreferencesKey("store_share_told")
    private val autoExitUnpackKey = booleanPreferencesKey("auto_exit_unpack")
    private val autoRouteStoreKey = booleanPreferencesKey("auto_route_store")
    private val autoFreezeThawExpiryKey = booleanPreferencesKey("auto_freeze_thaw_expiry")
    private val quietBestBeforeKey = booleanPreferencesKey("quiet_best_before")
    private val actionableNotificationsKey = booleanPreferencesKey("actionable_notifications")

    /** Smart automations on this phone (all $0 on-device, toggleable in Settings). */
    override val autoGeofence: Flow<Boolean> = context.dataStore.data.map { it[autoGeofenceKey] != false }
    override val shareStorePresence: Flow<Boolean> = context.dataStore.data.map { it[shareStoreKey] != false }

    /** "Your household can see that." was shown once on this phone. */
    val storeShareTold: Flow<Boolean> = context.dataStore.data.map { it[storeShareToldKey] == true }
    val autoExitUnpack: Flow<Boolean> = context.dataStore.data.map { it[autoExitUnpackKey] != false }
    val autoRouteStore: Flow<Boolean> = context.dataStore.data.map { it[autoRouteStoreKey] != false }
    val autoFreezeThawExpiry: Flow<Boolean> = context.dataStore.data.map { it[autoFreezeThawExpiryKey] != false }
    val quietBestBefore: Flow<Boolean> = context.dataStore.data.map { it[quietBestBeforeKey] == true }
    val actionableNotifications: Flow<Boolean> = context.dataStore.data.map { it[actionableNotificationsKey] != false }

    suspend fun setAutoGeofence(enabled: Boolean) {
        context.dataStore.edit { it[autoGeofenceKey] = enabled }
    }

    suspend fun setShareStorePresence(enabled: Boolean) {
        context.dataStore.edit { it[shareStoreKey] = enabled }
    }

    suspend fun setStoreShareTold() {
        context.dataStore.edit { it[storeShareToldKey] = true }
    }

    suspend fun setAutoExitUnpack(enabled: Boolean) {
        context.dataStore.edit { it[autoExitUnpackKey] = enabled }
    }

    suspend fun setAutoRouteStore(enabled: Boolean) {
        context.dataStore.edit { it[autoRouteStoreKey] = enabled }
    }

    suspend fun setAutoFreezeThawExpiry(enabled: Boolean) {
        context.dataStore.edit { it[autoFreezeThawExpiryKey] = enabled }
    }

    suspend fun setQuietBestBefore(enabled: Boolean) {
        context.dataStore.edit { it[quietBestBeforeKey] = enabled }
    }

    suspend fun setActionableNotifications(enabled: Boolean) {
        context.dataStore.edit { it[actionableNotificationsKey] = enabled }
    }

    /** First day of each week in Plan; Auto follows the device's locale. */
    val weekStart: Flow<WeekStart> = context.dataStore.data.map { WeekStart.fromWire(it[weekStartKey]) }

    suspend fun setWeekStart(start: WeekStart) {
        context.dataStore.edit { it[weekStartKey] = start.wire }
    }

    /** Last selected grocery list ID on this phone (persisted across process death). */
    override val selectedGroceryListId: Flow<String?> = context.dataStore.data.map {
        it[selectedGroceryListIdKey]?.takeIf { id -> id.isNotBlank() }
    }

    override suspend fun setSelectedGroceryListId(listId: String?) {
        context.dataStore.edit { prefs ->
            if (listId.isNullOrBlank()) {
                prefs.remove(selectedGroceryListIdKey)
            } else {
                prefs[selectedGroceryListIdKey] =
                    listId
            }
        }
    }

    private val storeHouseholdKey = stringPreferencesKey("store_household")
    private val storeListKey = stringPreferencesKey("store_list")
    private val storeNameKey = stringPreferencesKey("store_name")
    private val storeEnteredKey = longPreferencesKey("store_entered")
    private val storeSeenKey = longPreferencesKey("store_seen")

    private val sharedHouseholdKey = stringPreferencesKey("store_shared_household")
    private val sharedListKey = stringPreferencesKey("store_shared_list")
    private val sharedAtKey = longPreferencesKey("store_shared_at")

    override suspend fun sharedVisit(): SharedVisit? {
        val prefs = context.dataStore.data.first()
        return SharedVisit(
            prefs[sharedHouseholdKey] ?: return null,
            prefs[sharedListKey] ?: return null,
            Instant.ofEpochMilli(prefs[sharedAtKey] ?: return null),
        )
    }

    override suspend fun setSharedVisit(visit: SharedVisit?) {
        context.dataStore.edit { prefs ->
            if (visit == null) {
                listOf(sharedHouseholdKey, sharedListKey, sharedAtKey).forEach { prefs.remove(it) }
            } else {
                prefs[sharedHouseholdKey] = visit.householdId
                prefs[sharedListKey] = visit.listId
                prefs[sharedAtKey] = visit.at.toEpochMilli()
            }
        }
    }

    override suspend fun storeMemory(): StoreMemory? {
        val prefs = context.dataStore.data.first()
        return StoreMemory(
            prefs[storeHouseholdKey] ?: return null,
            StoreStay(
                prefs[storeListKey] ?: return null,
                prefs[storeNameKey] ?: return null,
                Instant.ofEpochMilli(prefs[storeEnteredKey] ?: return null),
                Instant.ofEpochMilli(prefs[storeSeenKey] ?: return null),
            ),
        )
    }

    override suspend fun setStoreMemory(memory: StoreMemory?) {
        context.dataStore.edit { prefs ->
            if (memory == null) {
                listOf(storeHouseholdKey, storeListKey, storeNameKey, storeEnteredKey, storeSeenKey)
                    .forEach { prefs.remove(it) }
            } else {
                prefs[storeHouseholdKey] = memory.householdId
                prefs[storeListKey] = memory.stay.listId
                prefs[storeNameKey] = memory.stay.storeName
                prefs[storeEnteredKey] = memory.stay.enteredAt.toEpochMilli()
                prefs[storeSeenKey] = memory.stay.seenAt.toEpochMilli()
            }
        }
    }

    /** Normalized grocery nameKeys previously skipped as non-food in Add to pantry on this phone. */
    val skippedGroceryKeys: Flow<Set<String>> = context.dataStore.data.map {
        it[skippedGroceryKeysKey].orEmpty()
    }

    /** Adds newly skipped non-food nameKeys and forgets any that were added to pantry instead. */
    suspend fun updateSkippedGroceryKeys(skipped: Collection<String>, added: Collection<String>) {
        if (skipped.isEmpty() && added.isEmpty()) return
        context.dataStore.edit { prefs ->
            val next = LinkedHashSet(prefs[skippedGroceryKeysKey].orEmpty())
            next.removeAll(added.toSet())
            skipped.filter { it.isNotBlank() }.forEach { next.add(it) }
            // Keep bounded so preferences stay small even over years of shopping.
            val trimmed = if (next.size > MAX_SKIPPED_KEYS) {
                next.toList().takeLast(MAX_SKIPPED_KEYS).toSet()
            } else {
                next
            }
            prefs[skippedGroceryKeysKey] = trimmed
        }
    }

    /** Planned meals answered with No in "Did you cook this?" on this phone (DESIGN 5.9). */
    val notCookedMeals: Flow<Set<String>> = context.dataStore.data.map { it[notCookedMealsKey].orEmpty() }

    /** Only the last dinners can be asked about, so a few are kept. */
    suspend fun addNotCookedMeal(mealId: String) {
        context.dataStore.edit { prefs ->
            val kept = prefs[notCookedMealsKey].orEmpty().toList().takeLast(MAX_NOT_COOKED - 1)
            prefs[notCookedMealsKey] = kept.toSet() + mealId
        }
    }

    private companion object {
        const val MAX_SKIPPED_KEYS = 200
        const val MAX_NOT_COOKED = 10
    }
}
