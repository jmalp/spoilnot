package com.parcha.spoilnot.feature.plan.ui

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
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
import com.parcha.spoilnot.feature.grocery.domain.ItemSource
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.pantry.domain.NaturalOrder
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.ui.todayFlow
import com.parcha.spoilnot.feature.plan.domain.MealGroceries
import com.parcha.spoilnot.feature.plan.domain.MealPlanData
import com.parcha.spoilnot.feature.plan.domain.MealPlanGrocery
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealPlanService
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.MealTemplate
import com.parcha.spoilnot.feature.plan.domain.MealWeek
import com.parcha.spoilnot.feature.plan.domain.PlanDay
import com.parcha.spoilnot.feature.plan.domain.PlannedMeal
import com.parcha.spoilnot.feature.plan.domain.RescueWeekPlanner
import com.parcha.spoilnot.feature.recipes.domain.CookLine
import com.parcha.spoilnot.feature.recipes.domain.Cooking
import com.parcha.spoilnot.feature.recipes.domain.GroceryCandidate
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeService
import com.parcha.spoilnot.feature.recipes.domain.RecipeStore
import com.parcha.spoilnot.feature.recipes.domain.RecipeWords
import com.parcha.spoilnot.feature.recipes.domain.UseItUp
import com.parcha.spoilnot.feature.recipes.domain.UseItUpSuggestion
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The Plan tab (DESIGN 5.9): one week of meals, who cooks them, and adding, changing and removing meals; the week's
 * ingredients to a grocery list, Cooked, and Use it up in the picker. The pantry and grocery lists are listened to
 * only while a sheet that needs them is open.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlanViewModel @Inject constructor(
    session: SessionManager,
    private val repository: MealPlanRepository,
    households: HouseholdRepository,
    recipes: RecipeStore,
    pantry: PantryRepository,
    groceries: GroceryRepository,
    private val service: MealPlanService,
    private val recipeService: RecipeService,
    preferences: AppPreferences,
    private val clock: Clock,
    private val words: RecipeWords,
) : ViewModel() {
    data class UiState(
        val loading: Boolean = true,
        val weekStart: LocalDate = LocalDate.MIN,
        /** How many weeks from this one are shown: 0 this week, 1 next week, -1 last week. */
        val weeksAway: Long = 0,
        /** The day picked, null for today; a phone shows [shownDay]. */
        val chosenDay: LocalDate? = null,
        val days: List<PlanDay> = emptyList(),
        val members: List<Member> = emptyList(),
        val recipes: List<Recipe> = emptyList(),
        val offline: Boolean = false,
        val myUid: String = "",
        /** Recipes in this week still to cook, so "Add to grocery list" has something to add. */
        val canShop: Boolean = false,
        /** The week failed to load and is being listened to again (DESIGN 6.7). */
        val loadFailed: Boolean = false,
    ) {
        val isThisWeek: Boolean get() = weeksAway == 0L

        /**
         * The day a phone shows (DESIGN 20.11): the chosen one or today. While another week loads, the week still on
         * screen shows the same weekday.
         */
        val shownDay: LocalDate?
            get() = (
                days.firstOrNull { if (chosenDay == null) it.isToday else it.date == chosenDay }
                    ?: days.firstOrNull { it.date.dayOfWeek == chosenDay?.dayOfWeek }
                    ?: days.firstOrNull()
                )?.date

        fun meal(id: String): PlannedMeal? = days.firstNotNullOfOrNull { d ->
            d.slots.values.flatten().find {
                it.id ==
                    id
            }
        }
    }

    /** Settings > Appearance > Week starts on; Auto follows the phone's region. */
    private val firstDayFlow: Flow<DayOfWeek> = preferences.weekStart
        .map { it.firstDayOfWeek() }
        .onStart { emit(WeekStart.Auto.firstDayOfWeek()) }
        .distinctUntilChanged()

    /**
     * The day picked, or null for today, which then follows midnight (DESIGN 20.11). The week shown is the one with
     * this day, so changing weeks keeps the weekday.
     */
    private val chosenDay = MutableStateFlow<LocalDate?>(null)

    /** The last visit to the tab that [visited] heard of. */
    private var visit = 0

    private val me = session.session.filterIsInstance<Session.InHousehold>()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** "Couldn't load. Retry" (DESIGN 6.7): the week listens again instead of ending (after v1, REL-04). */
    private val load = LoadRetry()

    private data class WeekWindow(
        val me: Session.InHousehold?,
        val start: LocalDate,
        val today: LocalDate,
        val firstDay: DayOfWeek,
    )

    val state: StateFlow<UiState> = combine(me, chosenDay, todayFlow(clock), firstDayFlow) { me, day, today, fd ->
        WeekWindow(me, MealWeek.start(day ?: today, fd), today, fd)
    }.distinctUntilChanged().flatMapLatest { (me, start, today, fd) ->
        if (me == null) return@flatMapLatest flowOf(UiState())
        combine(
            // Null only when the first listen fails, so the screen can say "Couldn't load" (DESIGN 6.7).
            repository.observe(me.householdId, start, MealWeek.end(start)).retryLoading<MealPlanData?>(load, null),
            households.observeMembers(me.householdId).onStart { emit(emptyList()) }.retryLoading(),
            recipes.box.map { box -> box?.recipes.orEmpty().sortedWith(compareBy(NaturalOrder) { it.title }) },
        ) { plan, members, box ->
            if (plan == null) return@combine UiState(myUid = me.user.uid)
            UiState(
                loading = false,
                weekStart = start,
                weeksAway = ChronoUnit.WEEKS.between(MealWeek.start(today, fd), start),
                days = MealWeek.build(start, plan.meals, today),
                members = members.sortedWith(compareBy(NaturalOrder) { it.displayName }),
                recipes = box,
                offline = plan.fromCache,
                myUid = me.user.uid,
            ).let { it.copy(canShop = MealPlanGrocery.toShop(it.days, it.recipes).isNotEmpty()) }
        }
    }.combine(chosenDay) { s, day -> s.copy(chosenDay = day) }
        .combine(load.failed) { s, failed -> s.copy(loadFailed = failed) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    /** The household's shared pantry flow (DESIGN 9.1), for the sheets that need it while one of them is open. */
    private val pantryData: Flow<PantryData> = me
        .map { it?.householdId }
        .distinctUntilChanged()
        // On an error the sheets still open, without pantry hints.
        .flatMapLatest { hid ->
            if (hid ==
                null
            ) {
                emptyFlow()
            } else {
                pantry.observe(hid).retryLoading(fallback = EMPTY_PANTRY)
            }
        }
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** Recipes the shown week plans from today on, which Use it up leaves out (after v1, UX-05). */
    private val plannedFromToday: Flow<Set<String>> = combine(state, todayFlow(clock)) { s, today ->
        MealWeek.plannedFrom(s.days.flatMap { it.meals }, today)
    }.distinctUntilChanged()

    /**
     * "Use it up" at the top of the recipe picker (DESIGN 5.9): saved recipes using food that expires soon. Null until
     * the pantry has loaded, so the sheet opens at its full height.
     */
    val useItUp: StateFlow<List<UseItUpSuggestion>?> =
        combine(pantryData.conflate(), recipes.box, plannedFromToday, todayFlow(clock)) { p, box, planned, today ->
            UseItUp.suggestions(box?.recipes.orEmpty(), p, today, planned)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The Cooked sheet for a recipe meal: the pantry products it uses, at the meal's servings. */
    data class CookState(val meal: PlannedMeal, val recipe: Recipe, val lines: List<CookLine>, val pantry: PantryData)

    private val cookingId = MutableStateFlow<String?>(null)

    val cook: StateFlow<CookState?> = cookingId.flatMapLatest { id ->
        if (id == null) {
            flowOf(null)
        } else {
            combine(state, pantryData) { s, p ->
                val meal = s.meal(id)
                val recipe = meal?.recipeId?.let { r -> s.recipes.firstOrNull { it.id == r } }
                if (meal == null || recipe == null) {
                    null
                } else {
                    CookState(meal, recipe, Cooking.lines(recipe, p, words, MealPlanGrocery.factor(meal, recipe)), p)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The week's ingredients for a grocery list (DESIGN 5.9), like Add to grocery list on a recipe (5.5). */
    data class WeekGroceryState(
        val lists: List<GroceryList> = emptyList(),
        val listId: String? = null,
        val sections: List<MealGroceries> = emptyList(),
        val pantry: PantryData = PantryData(emptyList(), emptyList(), fromCache = true),
        val loading: Boolean = true,
    )

    private val chosenList = MutableStateFlow<String?>(null)

    val weekGrocery: StateFlow<WeekGroceryState> = me.map { it?.householdId }.distinctUntilChanged()
        .flatMapLatest { hid ->
            if (hid == null) return@flatMapLatest flowOf(WeekGroceryState())
            val lists = groceries.observeLists(hid).retryLoading(fallback = emptyList())
            val listId = combine(lists, chosenList) { all, chosen ->
                all.firstOrNull { it.id == chosen }?.id ?: all.firstOrNull { it.isDefault }?.id ?: all.firstOrNull()?.id
            }.distinctUntilChanged()
            val items = listId.flatMapLatest { id ->
                if (id ==
                    null
                ) {
                    flowOf(emptyList())
                } else {
                    groceries.observeItems(hid, id).retryLoading(fallback = emptyList<GroceryItem>())
                }
            }
            combine(state, lists, listId, items, pantryData) { s, all, id, listItems, p ->
                WeekGroceryState(
                    lists = all,
                    listId = id,
                    sections = MealPlanGrocery.sections(
                        MealPlanGrocery.toShop(s.days, s.recipes),
                        p,
                        listItems,
                        words,
                        LocalDate.now(clock),
                    ),
                    pantry = p,
                    loading = false,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeekGroceryState())

    /** Saved meal week templates, observed only while the Templates sheet is open. */
    val templates: StateFlow<List<MealTemplate>> = me.map { it?.householdId }.distinctUntilChanged()
        .flatMapLatest { hid ->
            if (hid ==
                null
            ) {
                flowOf(emptyList())
            } else {
                repository.observeTemplates(hid).retryLoading(fallback = emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    /** Retry on "Couldn't load": listens again at once. */
    fun retryLoad() = load.retry()

    /** Shows [date], in its week. */
    fun show(date: LocalDate) {
        chosenDay.value = date.takeIf { it != LocalDate.now(clock) }
    }

    fun previousWeek() = showWeeksOn(-1)

    fun nextWeek() = showWeeksOn(1)

    private fun showWeeksOn(weeks: Long) = show((chosenDay.value ?: LocalDate.now(clock)).plusWeeks(weeks))

    fun thisWeek() {
        chosenDay.value = null
    }

    /** The tab is on its [number]th visit: a new one shows today again, a rotation or Back from a recipe doesn't. */
    fun visited(number: Int) {
        if (number == visit) return
        visit = number
        thisWeek()
    }

    fun addRecipe(date: LocalDate, slot: MealSlot, recipe: Recipe, cooks: List<String>) = act { hid, actor ->
        service.addRecipe(hid, actor, date, slot, recipe, cooks, slotMeals(date, slot))
        show(date)
    }

    fun addOther(date: LocalDate, slot: MealSlot, title: String, cooks: List<String>) = act { hid, actor ->
        service.addOther(hid, actor, date, slot, title, cooks, slotMeals(date, slot))
        show(date)
    }

    fun update(meal: PlannedMeal, servings: Int?, cooks: List<String>, note: String?) = act { hid, actor ->
        service.update(hid, actor, meal, servings, cooks, note)
    }

    fun remove(meal: PlannedMeal) = act { hid, actor ->
        _messages.send(UiMessage(R.string.plan_removed, meal.title, service.remove(hid, actor, meal)))
    }

    fun undo(undo: Undo) = act { hid, actor -> service.undo(hid, actor, undo) }

    /**
     * Cooked: a recipe meal opens the sheet of what it used; a meal without a saved recipe is marked cooked at
     * once, with Undo.
     */
    fun cook(meal: PlannedMeal) {
        val recipe = meal.recipeId?.let { id -> state.value.recipes.firstOrNull { it.id == id } }
        if (recipe != null) {
            cookingId.value = meal.id
        } else {
            act { hid, actor ->
                val undo = service.cooked(hid, actor, meal, null, emptyMap(), EMPTY_PANTRY)
                _messages.send(UiMessage(R.string.plan_cooked_done, meal.title, undo))
            }
        }
    }

    fun closeCookSheet() {
        cookingId.value = null
    }

    /** From the Cooked sheet: takes [amounts] off the pantry, marks the meal cooked and logs it, with Undo. */
    fun cooked(amounts: Map<String, Double>) {
        val c = cook.value ?: return
        cookingId.value = null
        act { hid, actor ->
            val undo = service.cooked(hid, actor, c.meal, c.recipe, amounts, c.pantry)
            _messages.send(UiMessage(R.string.plan_cooked_done, c.meal.title, undo))
        }
    }

    fun notCooked(meal: PlannedMeal) = act { hid, actor -> service.notCooked(hid, actor, meal) }

    /** Moves [meal] to another day or slot and shows it there, with Undo. */
    fun move(meal: PlannedMeal, date: LocalDate, slot: MealSlot) = act { hid, actor ->
        val undo = service.move(hid, actor, meal, date, slot, slotMeals(date, slot)) ?: return@act
        show(date)
        _messages.send(UiMessage(R.string.plan_moved, meal.title, undo))
    }

    /**
     * Copy last week into the week shown. Last week is read from the server when it answers within a few seconds,
     * otherwise from the phone's copy.
     */
    fun copyLastWeek() = copyPreviousWeek(1L)

    /** Copies any previous week ([weeksAgo] >= 1) into the week shown, skipping duplicates, with one Undo. */
    fun copyPreviousWeek(weeksAgo: Long) {
        val shown = state.value
        if (shown.loading || weeksAgo < 1L) return
        act { hid, actor ->
            val from = shown.weekStart.minusWeeks(weeksAgo)
            val week = repository.observe(hid, from, MealWeek.end(from))
            val previous = (withTimeoutOrNull(COPY_WAIT_MS) { week.first { !it.fromCache } } ?: week.first()).meals
            val existing = shown.days.flatMap { it.meals }
            val copied = service.copyWeek(hid, actor, previous, from, shown.weekStart, existing)
            if (copied == null) {
                val emptyMsg = if (weeksAgo == 1L) R.string.plan_copy_none else R.string.plan_copy_week_none
                val alreadyMsg = if (weeksAgo == 1L) R.string.plan_copy_already else R.string.plan_copy_week_already
                _messages.send(UiMessage(if (previous.isEmpty()) emptyMsg else alreadyMsg))
            } else {
                val pluralRes = if (weeksAgo == 1L) {
                    R.plurals.plan_copied_meals
                } else {
                    R.plurals.plan_copied_meals_generic
                }
                _messages.send(UiMessage.plural(pluralRes, copied.first, copied.second))
            }
        }
    }

    /** Saves the currently displayed week as a reusable household template. */
    fun saveTemplate(name: String) {
        val shown = state.value
        if (shown.loading) return
        val meals = shown.days.flatMap { it.meals }
        if (meals.isEmpty()) return
        act { hid, actor ->
            val saved = service.saveTemplate(hid, actor, name, shown.weekStart, meals) ?: return@act
            _messages.send(UiMessage(R.string.plan_template_saved, saved.name))
        }
    }

    /** Applies [template] to the currently displayed week, skipping duplicates, with one Undo. */
    fun applyTemplate(template: MealTemplate) {
        val shown = state.value
        if (shown.loading) return
        act { hid, actor ->
            val existing = shown.days.flatMap { it.meals }
            val applied = service.applyTemplate(hid, actor, template, shown.weekStart, existing)
            if (applied == null) {
                _messages.send(UiMessage(R.string.plan_template_already))
            } else {
                _messages.send(
                    UiMessage(
                        text = R.plurals.plan_template_applied,
                        args = listOf(applied.first.toString(), template.name),
                        undo = applied.second,
                        count = applied.first,
                    ),
                )
            }
        }
    }

    /** Deletes a saved template, with Undo. */
    fun deleteTemplate(template: MealTemplate) = act { hid, actor ->
        val undo = service.deleteTemplate(hid, actor, template)
        _messages.send(UiMessage(R.string.plan_template_deleted, template.name, undo))
    }

    /** Removes every meal of the week shown, with one Undo. */
    fun clearWeek() = act { hid, actor ->
        val undo = service.clear(hid, actor, state.value.days.flatMap { it.meals }) ?: return@act
        _messages.send(UiMessage(R.string.plan_cleared, null, undo))
    }

    /**
     * One-tap Rescue Week auto-fill: fills open dinner slots from today forward with saved recipes that rescue
     * expiring pantry stock first, then highest pantry stock match, with a single Undo.
     */
    fun autoFillRescueWeek() {
        val shown = state.value
        if (shown.loading) return
        act { hid, actor ->
            val pantrySnapshot = withTimeoutOrNull(COPY_WAIT_MS) {
                runCatching { pantryData.first() }.getOrNull()
            } ?: EMPTY_PANTRY
            val today = LocalDate.now(clock)
            val planned = RescueWeekPlanner.plan(shown.days, shown.recipes, pantrySnapshot, today)
            if (planned.isEmpty()) {
                _messages.send(UiMessage(R.string.plan_rescue_none))
                return@act
            }
            val existing = shown.days.flatMap { it.meals }
            val result = service.addRecipes(
                householdId = hid,
                actor = actor,
                assignments = planned.map { it.date to it.recipe },
                slot = MealSlot.Dinner,
                existing = existing,
            )
            if (result != null) {
                _messages.send(UiMessage.plural(R.plurals.plan_rescue_filled, result.first, result.second))
            }
        }
    }

    fun chooseList(listId: String) {
        chosenList.value = listId
    }

    /** Adds the chosen lines with the source Meal plan; [from] names the plan in Recent activity. */
    fun addWeekToGrocery(chosen: List<GroceryCandidate>, from: String) {
        val g = weekGrocery.value
        val list = g.lists.firstOrNull { it.id == g.listId } ?: return
        act { hid, actor ->
            val count = recipeService.addItems(
                hid,
                actor,
                list.id,
                chosen,
                g.pantry,
                list.name,
                ItemSource.MealPlan,
                from,
            )
            if (count > 0) _messages.send(UiMessage(R.string.recipe_added_to_list, list.name))
        }
    }

    private fun slotMeals(date: LocalDate, slot: MealSlot): List<PlannedMeal> =
        state.value.days.firstOrNull { it.date == date }?.slots?.get(slot).orEmpty()

    private fun act(block: suspend (String, Actor) -> Unit) {
        val me = me.value ?: return
        viewModelScope.launch {
            try {
                block(me.householdId, Actor(me.user.uid, me.displayName))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }
}

/** How long Copy last week waits for the server before using the phone's copy. */
private const val COPY_WAIT_MS = 5_000L

private val EMPTY_PANTRY = PantryData(emptyList(), emptyList(), fromCache = false)
