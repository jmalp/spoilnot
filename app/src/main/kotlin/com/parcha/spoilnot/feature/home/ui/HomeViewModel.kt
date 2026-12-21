package com.parcha.spoilnot.feature.home.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.coroutines.LoadRetry
import com.parcha.spoilnot.core.coroutines.retryLoading
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.prefs.WeekStart
import com.parcha.spoilnot.core.ui.UiMessage
import com.parcha.spoilnot.core.ui.messageRes
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.Undo
import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
import com.parcha.spoilnot.feature.home.domain.ActivityEvent
import com.parcha.spoilnot.feature.home.domain.ActivityFeed
import com.parcha.spoilnot.feature.home.domain.ActivityRepository
import com.parcha.spoilnot.feature.home.domain.HomeDashboard
import com.parcha.spoilnot.feature.home.domain.HomeSummary
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.insights.domain.InsightsSummary
import com.parcha.spoilnot.feature.insights.domain.StatsRepository
import com.parcha.spoilnot.feature.insights.ui.insightsFlow
import com.parcha.spoilnot.feature.pantry.domain.AutoExpiry
import com.parcha.spoilnot.feature.pantry.domain.DiscardReason
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.pantry.ui.todayFlow
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealPlanService
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.MealWeek
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import com.parcha.spoilnot.feature.plan.domain.ThawHint
import com.parcha.spoilnot.feature.plan.domain.ThawHints
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeBox
import com.parcha.spoilnot.feature.recipes.domain.RecipeStockMatch
import com.parcha.spoilnot.feature.recipes.domain.RecipeStore
import com.parcha.spoilnot.feature.recipes.domain.UseItUp
import com.parcha.spoilnot.feature.recipes.domain.UseItUpSuggestion
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The Home tab (DESIGN 5.6): what needs attention, today's meals (5.9), Use it up, the grocery list with low stock,
 * this month's kitchen (5.7) and recent activity.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    session: SessionManager,
    pantry: PantryRepository,
    grocery: GroceryRepository,
    activity: ActivityRepository,
    stats: StatsRepository,
    recipes: RecipeStore,
    private val mealPlan: MealPlanRepository,
    private val mealPlanService: MealPlanService,
    private val pantryService: PantryService,
    households: HouseholdRepository,
    private val preferences: AppPreferences,
    private val clock: Clock,
) : ViewModel() {
    data class SearchMatch(val id: String, val title: String, val subtitle: String, val kind: SearchKind)

    enum class SearchKind { Pantry, Recipe, Grocery }

    data class UiState(
        /** Null until the pantry has loaded once: the skeleton shows (DESIGN 6.7). */
        val summary: HomeSummary? = null,
        val today: LocalDate = LocalDate.MIN,
        val offline: Boolean = false,
        /** The signed-in member, so their own events read "You". */
        val myUid: String = "",
        /** This month's counts and previous-month waste delta (DESIGN 5.7); null until loaded. */
        val insights: InsightsSummary? = null,
        /** Saved recipes that use food expiring soon (DESIGN 5.6). */
        val useItUp: List<UseItUpSuggestion> = emptyList(),
        /** Today's planned meals, breakfast first (DESIGN 5.9); the card shows only when there are some. */
        val todayMeals: List<PlannedMeal> = emptyList(),
        /** Freezer-only items needed for tomorrow's planned meals, to remind the household to thaw them. */
        val thawHints: List<ThawHint> = emptyList(),
        val members: List<Member> = emptyList(),
        /** True once the recipe box has loaded with zero recipes (for the Start here card). */
        val recipesEmpty: Boolean = false,
        /** Name of a grocery list with an armed store geofence, for the Home grocery card badge. */
        val armedStoreName: String? = null,
        /** Grocery list names by id (for "Auto → Store" metadata on Needs attention rows). */
        val groceryListNames: Map<String, String> = emptyMap(),
        /** Household default grocery list name (fallback for Auto → Store). */
        val defaultListName: String? = null,
        /** First few unchecked grocery item names for the compact mobile preview card. */
        val groceryPreviewNames: List<String> = emptyList(),
        /** Linked recipe for tonight's featured meal, if any. */
        val featuredRecipe: Recipe? = null,
        /** Pantry stock match for tonight's featured recipe, if any. */
        val featuredRecipeMatch: RecipeStockMatch? = null,
        /** First expiring pantry item used by tonight's featured recipe, if any. */
        val featuredExpiringName: String? = null,
        /** Live universal search matches when the Home bottom search card has a query. */
        val searchMatches: List<SearchMatch> = emptyList(),
        /** A card's data failed to load and is being listened to again (DESIGN 6.7). */
        val loadFailed: Boolean = false,
    )

    private val _searchText = MutableStateFlow("")
    val searchText: StateFlow<String> = _searchText.asStateFlow()

    fun setSearch(query: String) {
        _searchText.value = query
    }

    private val me = session.session.filterIsInstance<Session.InHousehold>()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    /** The same week window as the Plan tab, so both share one full read (DESIGN 9.8). */
    private val firstDayState: StateFlow<DayOfWeek> = preferences.weekStart
        .map { it.firstDayOfWeek() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WeekStart.Auto.firstDayOfWeek())

    fun weekStart(): LocalDate = MealWeek.start(LocalDate.now(clock), firstDayState.value)

    /** Current + previous month (at most 2 tiny docs) so the Home hero card shows month-over-month waste delta. */
    private val insights = insightsFlow(session, stats, clock) { YearMonth.from(it).minusMonths(1) }
        .onStart { emit(null) }

    /** "Couldn't load. Retry" (DESIGN 6.7): Home's listeners listen again instead of ending (after v1, REL-04). */
    private val load = LoadRetry()

    val state: StateFlow<UiState> = session.session
        .map { (it as? Session.InHousehold)?.let { s -> s.householdId to s.user.uid } }
        .distinctUntilChanged()
        .flatMapLatest { me ->
            if (me == null) {
                flowOf(UiState())
            } else {
                val (hid, uid) = me
                val listsFlow = grocery.observeLists(hid)
                    .retryLoading(load)
                    .onStart { emit(emptyList()) }
                val items: Flow<List<GroceryItem>> = listsFlow
                    .map { lists -> lists.firstOrNull { it.isDefault }?.id }
                    .distinctUntilChanged()
                    .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else grocery.observeItems(hid, id) }
                    .retryLoading(load)
                    .onStart { emit(emptyList()) }
                val armedStore: Flow<String?> = listsFlow
                    .map { lists -> lists.firstOrNull { it.storeLocation?.autoInStore == true }?.name }
                    .distinctUntilChanged()
                val listNamesFlow: Flow<Pair<Map<String, String>, String?>> = listsFlow
                    .map { lists ->
                        lists.associate { it.id to it.name } to
                            (lists.firstOrNull { it.isDefault } ?: lists.firstOrNull())?.name
                    }
                    .distinctUntilChanged()
                val recent: Flow<List<ActivityEvent>> = activity.observeRecent(hid, RECENT)
                    .retryLoading(load)
                    .onStart { emit(emptyList()) }
                val box = recipes.box
                val home =
                    combine(
                        // Null only when the first listen fails, so the screen can say "Couldn't load" (6.7).
                        pantry.observe(hid).retryLoading<PantryData?>(load, null).conflate(),
                        items,
                        recent,
                        todayFlow(clock),
                        insights,
                    ) { p, i, r, today, s ->
                        if (p == null) {
                            Triple(UiState(today = today, myUid = uid, insights = s), null, i)
                        } else {
                            Triple(UiState(HomeDashboard.summary(p, i, r, today), today, p.fromCache, uid, s), p, i)
                        }
                    }
                // Today's meals, tomorrow's meals (for thaw hints even on the last day of the week), and planned recipes.
                val week = combine(todayFlow(clock), firstDayState) { day, fd ->
                    day to fd
                }.flatMapLatest { (day, fd) ->
                    val start = MealWeek.start(day, fd)
                    val end = maxOf(MealWeek.end(start), day.plusDays(1))
                    mealPlan.observe(hid, start, end)
                        .map { plan ->
                            PlanToday(
                                meals = MealWeek.build(start, plan.meals, day).first { it.isToday }.meals,
                                allMeals = plan.meals,
                                planned = MealWeek.plannedFrom(plan.meals, day),
                            )
                        }
                        .retryLoading(load)
                        .onStart { emit(PlanToday(emptyList(), emptyList(), emptySet())) }
                }
                val members = households.observeMembers(hid).retryLoading().onStart { emit(emptyList()) }
                val meta = combine(members, armedStore, listNamesFlow, _searchText) { people, store, listsInfo, query ->
                    HomeMeta(people, store, listsInfo.first, listsInfo.second, query)
                }
                combine(home, box, week, meta) { (state, p, groceryItems), savedBox, plan, homeMeta ->
                    val (people, store, listNames, defaultList, query) = homeMeta
                    val saved = savedBox?.recipes.orEmpty()
                    val names = people.associate { it.uid to it.displayName }
                    val matches = computeSearchMatches(query, p, saved, groceryItems)
                    val featured = plan.meals.firstOrNull { it.slot == MealSlot.Dinner } ?: plan.meals.lastOrNull()
                    val featuredRecipe = featured?.recipeId?.let { rid -> saved.firstOrNull { it.id == rid } }
                    val featuredMatch = if (featuredRecipe != null && p != null) {
                        RecipeBox.stockMatches(listOf(featuredRecipe), p, state.today)[featuredRecipe.id]
                    } else {
                        null
                    }
                    val featuredExpiring = if (featuredRecipe != null && p != null) {
                        UseItUp.suggestions(listOf(featuredRecipe), p, state.today)
                            .firstOrNull()?.uses?.firstOrNull()?.product?.name
                    } else {
                        null
                    }
                    val previewNames = groceryItems.filter { !it.checked }.take(3).map { it.name }
                    state.copy(
                        summary = state.summary?.let { it.copy(recent = ActivityFeed.named(it.recent, names)) },
                        useItUp = p?.let { UseItUp.suggestions(saved, it, state.today, plan.planned) }.orEmpty(),
                        todayMeals = plan.meals,
                        thawHints = p?.let { ThawHints.forTomorrow(plan.allMeals, saved, it, state.today) }.orEmpty(),
                        members = people,
                        recipesEmpty = savedBox != null && saved.isEmpty(),
                        armedStoreName = store,
                        groceryListNames = listNames,
                        defaultListName = defaultList,
                        groceryPreviewNames = previewNames,
                        featuredRecipe = featuredRecipe,
                        featuredRecipeMatch = featuredMatch,
                        featuredExpiringName = featuredExpiring,
                        searchMatches = matches,
                    )
                }
            }
        }
        .combine(load.failed) { s, failed -> s.copy(loadFailed = failed) }
        // The dashboard and Use it up are built off the main thread (after v1, PERF-02).
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    /** Retry on "Couldn't load": listens again at once. */
    fun retryLoad() = load.retry()

    fun planRecipe(recipe: Recipe, date: LocalDate, slot: MealSlot, slotLabel: String, dayLabel: String) {
        val current = me.value ?: return
        val actor = Actor(current.user.uid, current.displayName)
        viewModelScope.launch {
            try {
                val start = MealWeek.start(date, firstDayState.value)
                val inSlot = withTimeoutOrNull(2_000L) {
                    runCatching {
                        mealPlan.observe(current.householdId, start, MealWeek.end(start)).first()
                    }.getOrNull()
                }?.meals?.filter { it.date == date && it.slot == slot }.orEmpty()
                mealPlanService.addRecipe(current.householdId, actor, date, slot, recipe, emptyList(), inSlot)
                _messages.send(UiMessage(R.string.plan_add_title, listOf(slotLabel, dayLabel)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }

    /** Marks an expiring batch as used up directly from Home's Needs attention tray, with Undo. */
    fun usedUp(batch: StockBatch) {
        val current = me.value ?: return
        val actor = Actor(current.user.uid, current.displayName)
        viewModelScope.launch {
            try {
                val undo = pantryService.usedUp(current.householdId, actor, batch)
                _messages.send(UiMessage(R.string.undo_used_up, batch.productName, undo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }

    /** Snoozes an expiring batch by +3 days directly from Home's Needs attention tray, with Undo. */
    fun snooze(batch: StockBatch) {
        val current = me.value ?: return
        val actor = Actor(current.user.uid, current.displayName)
        viewModelScope.launch {
            try {
                val undo = pantryService.snooze(current.householdId, actor, batch, 3L)
                _messages.send(UiMessage(R.string.undo_still_good, batch.productName, undo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }

    /** Throws away an expiring batch directly from Home's Needs attention tray, with Undo. */
    fun throwAway(batch: StockBatch, reason: DiscardReason) {
        val current = me.value ?: return
        val actor = Actor(current.user.uid, current.displayName)
        viewModelScope.launch {
            try {
                val undo = pantryService.throwAway(current.householdId, actor, batch, reason)
                _messages.send(UiMessage(R.string.undo_thrown_away, batch.productName, undo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }

    /** Moves a freezer batch to the Fridge to thaw for tomorrow's meal (with +3d auto-expiry & Undo). */
    fun moveToFridge(batch: StockBatch) {
        val current = me.value ?: return
        val actor = Actor(current.user.uid, current.displayName)
        viewModelScope.launch {
            try {
                val autoExpiry = preferences.autoFreezeThawExpiry.first()
                val today = LocalDate.now(clock)
                val adjusted = AutoExpiry.forMove(batch, Location.Fridge, today, enabled = autoExpiry)
                val expiryAdjusted = adjusted.adjustment != AutoExpiry.Adjustment.Unchanged
                val undo = pantryService.move(
                    current.householdId,
                    actor,
                    batch,
                    Location.Fridge,
                    expiryDate = adjusted.expiryDate,
                ) ?: return@launch
                val msg = if (expiryAdjusted) R.string.home_thaw_moved_auto else R.string.home_thaw_moved
                _messages.send(UiMessage(msg, batch.productName, undo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }

    private fun computeSearchMatches(
        rawQuery: String,
        pantry: PantryData?,
        recipes: List<Recipe>,
        groceries: List<GroceryItem>,
    ): List<SearchMatch> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return emptyList()
        val matches = mutableListOf<SearchMatch>()
        pantry?.batches?.asSequence()
            ?.filter { it.quantity > 0 && it.productName.contains(q, ignoreCase = true) }
            ?.take(SEARCH_LIMIT_PER_KIND)
            ?.forEach { batch ->
                matches += SearchMatch(batch.id, batch.productName, batch.location.wire, SearchKind.Pantry)
            }
        recipes.asSequence()
            .filter { it.title.contains(q, ignoreCase = true) }
            .take(SEARCH_LIMIT_PER_KIND)
            .forEach { recipe ->
                matches += SearchMatch(recipe.id, recipe.title, "", SearchKind.Recipe)
            }
        groceries.asSequence()
            .filter { !it.checked && it.name.contains(q, ignoreCase = true) }
            .take(SEARCH_LIMIT_PER_KIND)
            .forEach { item ->
                matches += SearchMatch(item.id, item.name, "", SearchKind.Grocery)
            }
        return matches
    }

    fun undo(undo: Undo) {
        val current = me.value ?: return
        val actor = Actor(current.user.uid, current.displayName)
        viewModelScope.launch {
            try {
                pantryService.undo(current.householdId, actor, undo)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }

    /** Today's meals, breakfast first, all meals in the window (incl. tomorrow), and recipes planned from today on. */
    private data class PlanToday(
        val meals: List<PlannedMeal>,
        val allMeals: List<PlannedMeal>,
        val planned: Set<String>,
    )

    private data class HomeMeta(
        val members: List<Member>,
        val armedStore: String?,
        val groceryListNames: Map<String, String>,
        val defaultListName: String?,
        val searchQuery: String,
    )

    private companion object {
        /** DESIGN 5.6: the last 10 events. */
        const val RECENT = 10
        const val SEARCH_LIMIT_PER_KIND = 4
    }
}
