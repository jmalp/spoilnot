package com.parcha.spoilnot.feature.recipes.ui

import androidx.lifecycle.viewModelScope
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.coroutines.retryLoading
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.prefs.WeekStart
import com.parcha.spoilnot.core.ui.UiMessage
import com.parcha.spoilnot.core.write.Undo
import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import com.parcha.spoilnot.feature.pantry.domain.StockDraft
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealPlanService
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.MealWeek
import com.parcha.spoilnot.feature.recipes.domain.CookLine
import com.parcha.spoilnot.feature.recipes.domain.Cooking
import com.parcha.spoilnot.feature.recipes.domain.GroceryCandidate
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeGrocery
import com.parcha.spoilnot.feature.recipes.domain.RecipeService
import com.parcha.spoilnot.feature.recipes.domain.RecipeStore
import com.parcha.spoilnot.feature.recipes.domain.RecipeWords
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull

/** Recipe detail (DESIGN 5.5) and its Add to grocery list sheet. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = RecipeDetailViewModel.Factory::class)
class RecipeDetailViewModel @AssistedInject constructor(
    @Assisted private val recipeId: String,
    session: SessionManager,
    store: RecipeStore,
    pantry: PantryRepository,
    groceries: GroceryRepository,
    private val mealPlan: MealPlanRepository,
    private val mealPlanService: MealPlanService,
    private val service: RecipeService,
    private val pantryService: PantryService,
    private val events: RecipeEvents,
    private val words: RecipeWords,
    preferences: AppPreferences,
    private val clock: Clock,
) : RecipeScopeViewModel(session) {
    private val firstDayState: StateFlow<DayOfWeek> = preferences.weekStart
        .map { it.firstDayOfWeek() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WeekStart.Auto.firstDayOfWeek())

    fun today(): LocalDate = LocalDate.now(clock)

    fun weekStart(): LocalDate = MealWeek.start(today(), firstDayState.value)

    @AssistedFactory
    interface Factory {
        fun create(recipeId: String): RecipeDetailViewModel
    }

    data class UiState(val loading: Boolean = true, val recipe: Recipe? = null)

    val state: StateFlow<UiState> = store.box
        .map { box -> if (box == null) UiState() else UiState(false, box.recipes.firstOrNull { it.id == recipeId }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    data class GroceryState(
        val open: Boolean = false,
        val lists: List<GroceryList> = emptyList(),
        val listId: String? = null,
        val candidates: List<GroceryCandidate> = emptyList(),
        val pantry: PantryData = PantryData(emptyList(), emptyList(), fromCache = true),
        val loading: Boolean = true,
    )

    /** Listeners for the sheet run only while it is open; holds the servings factor chosen on the screen. */
    private val groceryFactor = MutableStateFlow<Double?>(null)
    private val chosenList = MutableStateFlow<String?>(null)

    private val householdId = session.session.map { (it as? Session.InHousehold)?.householdId }.distinctUntilChanged()

    val grocery: StateFlow<GroceryState> = combine(householdId, groceryFactor) { hid, factor ->
        factor?.let { hid to it }
    }
        .flatMapLatest { open ->
            val (hid, factor) = open ?: return@flatMapLatest flowOf(GroceryState())
            if (hid == null) {
                flowOf(GroceryState(open = true))
            } else {
                val lists = groceries.observeLists(hid).retryLoading(fallback = emptyList())
                val listId = combine(lists, chosenList) { all, chosen ->
                    all.firstOrNull { it.id == chosen }?.id ?: all.firstOrNull { it.isDefault }?.id
                        ?: all.firstOrNull()?.id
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
                combine(state, lists, listId, items, pantry.observe(hid).retryLoading()) { s, all, id, listItems, p ->
                    GroceryState(
                        open = true,
                        lists = all,
                        listId = id,
                        candidates = s.recipe?.let {
                            RecipeGrocery.candidates(it, p, listItems, words, factor, today())
                        }.orEmpty(),
                        pantry = p,
                        loading = false,
                    )
                }.onStart { emit(GroceryState(open = true, loading = true)) }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroceryState())

    /** The "I cooked this" sheet (DESIGN 5.5): the pantry products this recipe uses, at the chosen servings. */
    data class CookState(
        val lines: List<CookLine> = emptyList(),
        val pantry: PantryData = PantryData(emptyList(), emptyList(), fromCache = true),
        val loading: Boolean = true,
    )

    private val cookFactor = MutableStateFlow<Double?>(null)

    val cook: StateFlow<CookState> = combine(householdId, cookFactor) { hid, factor -> factor?.let { hid to it } }
        .flatMapLatest { open ->
            val (hid, factor) = open ?: return@flatMapLatest flowOf(CookState())
            if (hid == null) return@flatMapLatest flowOf(CookState())
            combine(state, pantry.observe(hid).retryLoading()) { s, p ->
                CookState(s.recipe?.let { Cooking.lines(it, p, words, factor) }.orEmpty(), p, loading = false)
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CookState())

    /** Opens the sheet at [factor] times the recipe's servings, or closes it with null. */
    fun openCookSheet(factor: Double?) {
        cookFactor.value = factor
    }

    /**
     * Takes [amounts] off the pantry and logs "cooked", linking today's matching uncooked [PlannedMeal] in one write
     * if one exists, with one Undo for all of it.
     */
    fun cooked(amounts: Map<String, Double>, onDone: () -> Unit = {}) {
        val recipe = state.value.recipe ?: return
        val pantryData = cook.value.pantry
        act { hid, actor ->
            val today = today()
            val start = MealWeek.start(today, firstDayState.value)
            val todayMeal = withTimeoutOrNull(2_000L) {
                runCatching { mealPlan.observe(hid, start, MealWeek.end(start)).first() }.getOrNull()
            }?.meals?.firstOrNull { it.date == today && it.recipeId == recipe.id && it.cookedAt == null }
            val undo = when {
                todayMeal != null -> mealPlanService.cooked(hid, actor, todayMeal, recipe, amounts, pantryData)

                amounts.isNotEmpty() -> {
                    val (event, removeEvent) = service.cookedEvent(recipe)
                    pantryService.use(hid, actor, amounts, pantryData, listOf(event), listOf(removeEvent))
                }

                else -> null
            }
            cookFactor.value = null
            if (todayMeal != null || amounts.isNotEmpty()) {
                show(UiMessage(R.string.recipe_cooked_done, recipe.title, undo))
            }
            onDone()
        }
    }

    fun saveLeftover(draft: StockDraft, pantryData: PantryData, onDone: () -> Unit) = act { hid, actor ->
        val result = pantryService.add(hid, actor, draft, pantryData)
        onDone()
        val text = if (result.merged) R.string.added_merged_message else R.string.added_message
        show(UiMessage(text, draft.name.trim()))
    }

    fun planRecipe(date: LocalDate, slot: MealSlot, slotLabel: String, dayLabel: String) {
        val recipe = state.value.recipe ?: return
        act { hid, actor ->
            val start = MealWeek.start(date, firstDayState.value)
            val inSlot = withTimeoutOrNull(2_000L) {
                runCatching { mealPlan.observe(hid, start, MealWeek.end(start)).first() }.getOrNull()
            }?.meals?.filter { it.date == date && it.slot == slot }.orEmpty()
            mealPlanService.addRecipe(hid, actor, date, slot, recipe, emptyList(), inSlot)
            show(UiMessage(R.string.plan_add_title, listOf(slotLabel, dayLabel)))
        }
    }

    fun undo(undo: Undo) = act { hid, actor -> pantryService.undo(hid, actor, undo) }

    /** Opens the grocery sheet at [factor] times the recipe's servings, or closes it with null. */
    fun openGrocerySheet(factor: Double?) {
        groceryFactor.value = factor
    }

    fun chooseList(listId: String) {
        chosenList.value = listId
    }

    fun toggleFavorite() {
        val recipe = state.value.recipe ?: return
        act { hid, actor -> service.setFavorite(hid, actor, recipe, !recipe.favorite) }
    }

    /** Deletes and leaves the screen; the recipe box offers Undo (DESIGN 5.5). */
    fun delete(onDeleted: () -> Unit) {
        val recipe = state.value.recipe ?: return
        act { hid, actor ->
            val undo = service.delete(hid, actor, recipe)
            onDeleted()
            events.send(UiMessage(R.string.recipe_deleted, recipe.title, undo))
        }
    }

    fun addToGrocery(chosen: List<GroceryCandidate>) {
        val recipe = state.value.recipe ?: return
        val g = grocery.value
        val list = g.lists.firstOrNull { it.id == g.listId } ?: return
        act { hid, actor ->
            val count = service.addToGrocery(hid, actor, list.id, recipe, chosen, g.pantry, list.name)
            groceryFactor.value = null
            if (count > 0) show(UiMessage(R.string.recipe_added_to_list, list.name))
        }
    }
}
