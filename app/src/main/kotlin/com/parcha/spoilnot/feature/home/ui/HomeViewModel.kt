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
import com.parcha.spoilnot.feature.grocery.domain.Shoppers
import com.parcha.spoilnot.feature.grocery.domain.StoreModeTracker
import com.parcha.spoilnot.feature.grocery.domain.StoreVisitors
import com.parcha.spoilnot.feature.grocery.ui.StoreNow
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
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.pantry.ui.todayFlow
import com.parcha.spoilnot.feature.plan.domain.CookedPrompt
import com.parcha.spoilnot.feature.plan.domain.MealPlanGrocery
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealPlanService
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.MealWeek
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import com.parcha.spoilnot.feature.plan.domain.ThawHint
import com.parcha.spoilnot.feature.plan.domain.ThawHints
import com.parcha.spoilnot.feature.recipes.domain.Cooking
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeBox
import com.parcha.spoilnot.feature.recipes.domain.RecipeStore
import com.parcha.spoilnot.feature.recipes.domain.RecipeWords
import com.parcha.spoilnot.feature.recipes.domain.UseItUp
import com.parcha.spoilnot.feature.recipes.domain.UseItUpSuggestion
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    mealPlan: MealPlanRepository,
    private val pantryService: PantryService,
    private val mealPlanService: MealPlanService,
    private val words: RecipeWords,
    households: HouseholdRepository,
    private val preferences: AppPreferences,
    storeMode: StoreModeTracker,
    private val clock: Clock,
) : ViewModel() {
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
        /** Today's planned meals, breakfast first (DESIGN 5.9); null until the plan has loaded. */
        val todayMeals: List<PlannedMeal>? = null,
        /** Freezer-only items needed for tomorrow's planned meals, to remind the household to thaw them. */
        val thawHints: List<ThawHint> = emptyList(),
        val members: List<Member> = emptyList(),
        /** True once the recipe box has loaded with zero recipes (for the Start here card). */
        val recipesEmpty: Boolean = false,
        /** Tonight's recipe, when the planned meal has one. */
        val tonightRecipe: TonightRecipe? = null,
        /** "Did you cook this?" (DESIGN 5.9). */
        val cooked: CookedQuestion? = null,
        /** A card's data failed to load and is being listened to again (DESIGN 6.7). */
        val loadFailed: Boolean = false,
    )

    /** The dinner Home asks about, with what Yes takes out of [pantry]. */
    data class CookedQuestion(val meal: PlannedMeal, val recipe: Recipe, val pantry: PantryData)

    private val me = session.session.filterIsInstance<Session.InHousehold>()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    /** The same week window as the Plan tab, so both share one full read (DESIGN 9.8). */
    private val firstDayState: StateFlow<DayOfWeek> = preferences.weekStart
        .map { it.firstDayOfWeek() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WeekStart.Auto.firstDayOfWeek())

    /** Current + previous month (at most 2 tiny docs) as Your kitchen reads them. */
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
                            Pair(UiState(today = today, myUid = uid, insights = s), null)
                        } else {
                            Pair(UiState(HomeDashboard.summary(p, i, r, today), today, p.fromCache, uid, s), p)
                        }
                    }
                // Today's meals, tomorrow's meals (for thaw hints even on the last day of the week), and planned recipes.
                val week = combine(todayFlow(clock), firstDayState) { day, fd ->
                    day to fd
                }.flatMapLatest { (day, fd) ->
                    val start = MealWeek.start(day, fd)
                    val end = maxOf(MealWeek.end(start), day.plusDays(1))
                    // Yesterday too, for "Did you cook this?" on the week's first morning.
                    mealPlan.observe(hid, minOf(start, day.minusDays(1)), end)
                        .map { plan ->
                            PlanToday(
                                meals = MealWeek.build(start, plan.meals, day).first { it.isToday }.meals,
                                allMeals = plan.meals,
                                planned = MealWeek.plannedFrom(plan.meals, day),
                            )
                        }
                        .retryLoading(load)
                        .onStart { emit(PlanToday(null, emptyList(), emptySet())) }
                }
                val members = households.observeMembers(hid).retryLoading().onStart { emit(emptyList()) }
                val asking = combine(hourFlow(clock), preferences.notCookedMeals, ::Pair)
                combine(home, box, week, members, asking) { (state, p), savedBox, plan, people, (now, answeredNo) ->
                    val saved = savedBox?.recipes.orEmpty()
                    val names = people.associate { it.uid to it.displayName }
                    val featured = plan.meals?.let { m ->
                        m.firstOrNull { it.slot == MealSlot.Dinner } ?: m.lastOrNull()
                    }
                    val recipe = featured?.recipeId?.let { rid -> saved.firstOrNull { it.id == rid } }
                    val ask = CookedPrompt.meal(plan.allMeals, saved.mapTo(HashSet()) { it.id }, answeredNo, now)
                    state.copy(
                        cooked = ask?.let { m ->
                            p?.let { CookedQuestion(m, saved.first { r -> r.id == m.recipeId }, it) }
                        },
                        summary = state.summary?.let { it.copy(recent = ActivityFeed.named(it.recent, names)) },
                        useItUp = p?.let { UseItUp.suggestions(saved, it, state.today, plan.planned) }.orEmpty(),
                        todayMeals = plan.meals,
                        thawHints = p?.let { ThawHints.forTomorrow(plan.allMeals, saved, it, state.today) }.orEmpty(),
                        members = people,
                        recipesEmpty = savedBox != null && saved.isEmpty(),
                        tonightRecipe = recipe?.let {
                            TonightRecipe(
                                recipe = it,
                                match = p?.let { data ->
                                    RecipeBox.stockMatches(listOf(it), data, state.today)[it.id]
                                },
                                expiringName = p?.let { data ->
                                    UseItUp.suggestions(listOf(it), data, state.today)
                                        .firstOrNull()?.uses?.firstOrNull()?.product?.name
                                },
                            )
                        },
                    )
                }
            }
        }
        .combine(load.failed) { s, failed -> s.copy(loadFailed = failed) }
        // The dashboard and Use it up are built off the main thread (after v1, PERF-02).
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    /**
     * The stores someone is at now, yours first (DESIGN 20.16). A list's items are read only while someone shops it.
     */
    val stores: StateFlow<List<StoreNow>> = me
        .map { it?.let { s -> s.householdId to s.user.uid } }
        .distinctUntilChanged()
        .flatMapLatest { ids ->
            val (hid, uid) = ids ?: return@flatMapLatest flowOf(emptyList())
            Shoppers.watch(households.observeMembers(hid), grocery.observeLists(hid), uid, storeMode.stay, clock)
                .flatMapLatest { visits -> withCounts(grocery, hid, visits) }
        }
        .retryLoading(fallback = emptyList())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun withCounts(grocery: GroceryRepository, hid: String, visits: List<StoreVisitors>) =
        if (visits.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(
                visits.map { at ->
                    grocery.observeItems(hid, at.listId)
                        .map<_, StoreNow> { items -> StoreNow(at, items.count { !it.checked }) }
                        .onStart { emit(StoreNow(at, null)) }
                },
            ) { it.toList() }
        }

    /** Retry on "Couldn't load": listens again at once. */
    fun retryLoad() = load.retry()

    /** Marks an expiring batch as used up from its row in Needs attention, with Undo. */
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

    /** Yes to "Did you cook this?": marks it cooked and takes what the pantry can count out of it, with Undo. */
    fun cooked(question: CookedQuestion) {
        val current = me.value ?: return
        val actor = Actor(current.user.uid, current.displayName)
        val (meal, recipe, pantry) = question
        viewModelScope.launch {
            try {
                val amounts = Cooking.lines(recipe, pantry, words, MealPlanGrocery.factor(meal, recipe))
                    .filter { it.selectedByDefault }
                    .associate { it.product.id to it.defaultAmount }
                val undo = mealPlanService.cooked(current.householdId, actor, meal, recipe, amounts, pantry)
                _messages.send(UiMessage(R.string.plan_cooked_done, meal.title, undo))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }

    /** No: this phone doesn't ask about that meal again. */
    fun notCooked(question: CookedQuestion) {
        viewModelScope.launch { preferences.addNotCookedMeal(question.meal.id) }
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
        val meals: List<PlannedMeal>?,
        val allMeals: List<PlannedMeal>,
        val planned: Set<String>,
    )

    private companion object {
        /** DESIGN 5.6: the last 10 events. */
        const val RECENT = 10
    }
}

/** The date and hour now, checked every minute. */
private fun hourFlow(clock: Clock): Flow<LocalDateTime> = flow {
    while (true) {
        emit(LocalDateTime.now(clock).truncatedTo(ChronoUnit.HOURS))
        delay(60_000)
    }
}.distinctUntilChanged()
