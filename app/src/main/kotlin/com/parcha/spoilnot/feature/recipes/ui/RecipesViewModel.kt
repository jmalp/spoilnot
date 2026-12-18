package com.parcha.spoilnot.feature.recipes.ui

import androidx.lifecycle.viewModelScope
import com.parcha.spoilnot.core.coroutines.retryLoading
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.prefs.WeekStart
import com.parcha.spoilnot.core.write.Undo
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.ui.todayFlow
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealWeek
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeBox
import com.parcha.spoilnot.feature.recipes.domain.RecipeFilter
import com.parcha.spoilnot.feature.recipes.domain.RecipeQuery
import com.parcha.spoilnot.feature.recipes.domain.RecipeService
import com.parcha.spoilnot.feature.recipes.domain.RecipeSort
import com.parcha.spoilnot.feature.recipes.domain.RecipeStockMatch
import com.parcha.spoilnot.feature.recipes.domain.RecipeStore
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** The recipe box (DESIGN 5.5). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecipesViewModel @Inject constructor(
    session: SessionManager,
    private val store: RecipeStore,
    private val service: RecipeService,
    private val mealPlan: MealPlanRepository,
    private val pantry: PantryRepository,
    preferences: AppPreferences,
    clock: Clock,
    events: RecipeEvents,
) : RecipeScopeViewModel(session) {
    data class UiState(
        val loading: Boolean = true,
        val recipes: List<Recipe> = emptyList(),
        val tags: List<String> = emptyList(),
        /** Recipes planned from today through the end of the current week. */
        val plannedIds: Set<String> = emptySet(),
        /** Pantry stock coverage per recipe when Ready to cook or Uses expiring is active. */
        val stockMatches: Map<String, RecipeStockMatch> = emptyMap(),
        /** Nothing saved at all (not just filtered out). */
        val boxEmpty: Boolean = false,
        /** How many recipes the box holds, whatever the search and filter (the line above the title, DESIGN 19.7). */
        val total: Int = 0,
        val offline: Boolean = false,
        val query: RecipeQuery = RecipeQuery(),
        /** The box failed to load and is being listened to again (DESIGN 6.7). */
        val loadFailed: Boolean = false,
    )

    private val firstDayFlow = preferences.weekStart
        .map { it.firstDayOfWeek() }
        .onStart { emit(WeekStart.Auto.firstDayOfWeek()) }
        .distinctUntilChanged()

    private val query = MutableStateFlow(RecipeQuery())

    private val householdId = session.session.map { (it as? Session.InHousehold)?.householdId }.distinctUntilChanged()

    private val plannedIds = combine(householdId, todayFlow(clock), firstDayFlow) { hid, today, fd ->
        Triple(hid, today, fd)
    }.flatMapLatest { (hid, today, fd) ->
        if (hid == null) {
            flowOf(emptySet())
        } else {
            val start = MealWeek.start(today, fd)
            mealPlan.observe(hid, start, MealWeek.end(start))
                .map { MealWeek.plannedFrom(it.meals, today) }
                .retryLoading(fallback = emptySet())
                .onStart { emit(emptySet()) }
        }
    }

    /** Pantry is observed only while a stock-aware filter chip is active (keeps normal browsing zero-read). */
    private val stockMatchState = combine(
        householdId,
        query.map { it.filter == RecipeFilter.ReadyToCook || it.filter == RecipeFilter.UsesExpiring }
            .distinctUntilChanged(),
        todayFlow(clock),
    ) { hid, needed, today -> Triple(hid, needed, today) }.flatMapLatest { (hid, needed, today) ->
        if (hid == null || !needed) {
            flowOf<Pair<PantryData?, LocalDate>>(null to today)
        } else {
            pantry.observe(hid)
                .map<PantryData, Pair<PantryData?, LocalDate>> { it to today }
                .retryLoading(fallback = null to today)
                .onStart { emit(null to today) }
        }
    }

    val state: StateFlow<UiState> = combine(store.box, query, store.loadFailed, plannedIds, stockMatchState) {
            box,
            query,
            failed,
            planned,
            (pantryData, today),
        ->
        if (box == null) {
            UiState(query = query, loadFailed = failed)
        } else {
            val tags = RecipeBox.tags(box.recipes)
            // A tag chip whose last recipe was deleted falls back to All.
            val filter = query.filter
            val stale = filter is RecipeFilter.Tag && tags.none { NameKey.of(it) == NameKey.of(filter.tag) }
            val q = if (stale) {
                query.copy(filter = RecipeFilter.All)
            } else {
                query
            }
            val matches = if (pantryData != null) {
                RecipeBox.stockMatches(box.recipes, pantryData, today)
            } else {
                emptyMap()
            }
            UiState(
                loading = false,
                recipes = RecipeBox.list(box.recipes, q, matches),
                tags = tags,
                plannedIds = planned,
                stockMatches = matches,
                boxEmpty = box.recipes.isEmpty(),
                total = box.recipes.size,
                offline = box.fromCache,
                query = q,
                loadFailed = failed,
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    init {
        events.messages.onEach { show(it) }.launchIn(viewModelScope)
    }

    /** Retry on "Couldn't load": listens again at once. */
    fun retryLoad() = store.retry()

    fun setSearch(text: String) = query.update { it.copy(search = text) }

    fun setFilter(filter: RecipeFilter) = query.update { it.copy(filter = filter) }

    fun setSort(sort: RecipeSort) = query.update { it.copy(sort = sort) }

    fun toggleFavorite(recipe: Recipe) = act { hid, actor -> service.setFavorite(hid, actor, recipe, !recipe.favorite) }

    fun undo(undo: Undo) = act { hid, actor -> service.undo(hid, actor, undo) }
}
