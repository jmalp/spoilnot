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
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.DateType
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.NaturalOrder
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.pantry.domain.StockDraft
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealPlanService
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.plan.domain.MealWeek
import com.parcha.spoilnot.feature.recipes.domain.CookLine
import com.parcha.spoilnot.feature.recipes.domain.CookTimers
import com.parcha.spoilnot.feature.recipes.domain.Cooking
import com.parcha.spoilnot.feature.recipes.domain.GroceryCandidate
import com.parcha.spoilnot.feature.recipes.domain.IngredientPlace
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
    private val pantry: PantryRepository,
    private val groceries: GroceryRepository,
    private val mealPlan: MealPlanRepository,
    private val households: HouseholdRepository,
    private val mealPlanService: MealPlanService,
    private val service: RecipeService,
    private val pantryService: PantryService,
    private val events: RecipeEvents,
    private val words: RecipeWords,
    private val preferences: AppPreferences,
    private val clock: Clock,
    /** Cook mode's; they go on without it. */
    val timers: CookTimers,
) : RecipeScopeViewModel(session) {
    private val firstDayState: StateFlow<DayOfWeek> = preferences.weekStart
        .map { it.firstDayOfWeek() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, WeekStart.Auto.firstDayOfWeek())

    fun today(): LocalDate = LocalDate.now(clock)

    /** The days Plan this recipe offers: today and the 13 after it. */
    fun planDays(): List<LocalDate> = (0L..<PLAN_DAYS).map { today().plusDays(it) }

    data class PlanState(val myUid: String = "", val members: List<Member> = emptyList())

    /** Who can cook, for the Plan this recipe sheet; collected only while it is open. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val plan: StateFlow<PlanState> = session.session.map { it as? Session.InHousehold }.distinctUntilChanged()
        .flatMapLatest { me ->
            if (me == null) {
                flowOf(PlanState())
            } else {
                households.observeMembers(me.householdId).retryLoading(fallback = emptyList()).map { members ->
                    PlanState(me.user.uid, members.sortedWith(compareBy(NaturalOrder) { it.displayName }))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanState())

    @AssistedFactory
    interface Factory {
        fun create(recipeId: String): RecipeDetailViewModel
    }

    data class UiState(
        val loading: Boolean = true,
        val recipe: Recipe? = null,
        /** Where each ingredient is, in order; empty until the pantry has loaded. */
        val places: List<IngredientPlace> = emptyList(),
        /** The list whose items [places] looked at. */
        val listName: String? = null,
        /** The list each ingredient was added to during this visit: it can be another one (Smart Store Routing). */
        val addedStores: Map<Int, String> = emptyMap(),
    )

    private val householdId = session.session.map { (it as? Session.InHousehold)?.householdId }.distinctUntilChanged()

    private val addedStores = MutableStateFlow<Map<Int, String>>(emptyMap())

    private val pantryFlow = householdId.flatMapLatest { hid ->
        if (hid == null) {
            flowOf<PantryData?>(null)
        } else {
            pantry.observe(hid)
                .map<PantryData, PantryData?> { it }
                .retryLoading(fallback = null)
                .onStart { emit(null) }
        }
    }

    /**
     * The default list and its items, for "On Groceries" under an ingredient (DESIGN 20.12): read while the recipe is
     * open, through the listener the Shop tab shares. Empty until they load, so the page never waits for them.
     */
    private val listFlow = householdId.flatMapLatest { hid ->
        if (hid == null) {
            flowOf(null to emptyList())
        } else {
            groceries.observeLists(hid).retryLoading(fallback = emptyList())
                .map { all -> all.firstOrNull { it.isDefault } ?: all.firstOrNull() }
                .distinctUntilChanged()
                .flatMapLatest { list ->
                    if (list == null) {
                        flowOf(null to emptyList())
                    } else {
                        groceries.observeItems(hid, list.id).retryLoading(fallback = emptyList<GroceryItem>())
                            .map { list.name to it }
                    }
                }
                .onStart { emit(null to emptyList()) }
        }
    }

    val state: StateFlow<UiState> = combine(store.box, pantryFlow, listFlow, addedStores) {
            box,
            pantryData,
            (listName, items),
            stores,
        ->
        if (box == null) {
            UiState()
        } else {
            val recipe = box.recipes.firstOrNull { it.id == recipeId }
            UiState(
                loading = false,
                recipe = recipe,
                places = if (recipe != null && pantryData != null) {
                    IngredientPlace.of(recipe, pantryData, items, words, today())
                } else {
                    emptyList()
                },
                listName = listName,
                addedStores = stores,
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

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
     * if one exists, and optionally saving 1-tap leftovers to Fridge (+3 days) without an extra sheet.
     */
    fun cooked(amounts: Map<String, Double>, saveLeftoversName: String? = null, onDone: () -> Unit = {}) {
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
            if (!saveLeftoversName.isNullOrBlank()) {
                pantryService.add(
                    hid,
                    actor,
                    StockDraft(
                        name = saveLeftoversName.trim(),
                        quantity = 1.0,
                        unit = QuantityUnit.Pieces,
                        expiryDate = today.plusDays(3),
                        dateType = DateType.UseBy,
                        location = Location.Fridge,
                        category = Category.Cooked,
                        minQuantity = null,
                        autoAddToGrocery = false,
                        buyQuantity = null,
                    ),
                    pantryData,
                )
            }
            cookFactor.value = null
            when {
                !saveLeftoversName.isNullOrBlank() ->
                    show(UiMessage(R.string.cook_saved_leftovers, saveLeftoversName.trim(), undo))

                todayMeal != null || amounts.isNotEmpty() ->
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

    fun planRecipe(date: LocalDate, slot: MealSlot, cooks: List<String>, slotLabel: String, dayLabel: String) {
        val recipe = state.value.recipe ?: return
        act { hid, actor ->
            val start = MealWeek.start(date, firstDayState.value)
            val inSlot = withTimeoutOrNull(2_000L) {
                runCatching { mealPlan.observe(hid, start, MealWeek.end(start)).first() }.getOrNull()
            }?.meals?.filter { it.date == date && it.slot == slot }.orEmpty()
            mealPlanService.addRecipe(hid, actor, date, slot, recipe, cooks, inSlot)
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

    /** 1-tap adds a single missing ingredient (with Smart Store Routing when enabled), with Undo. */
    fun addSingleIngredient(index: Int, factor: Double) {
        val recipe = state.value.recipe ?: return
        if (index !in recipe.content.ingredients.indices) return
        act { hid, actor ->
            val lists = withTimeoutOrNull(2_000L) {
                runCatching { groceries.observeLists(hid).first { it.isNotEmpty() } }.getOrNull()
            }.orEmpty()
            val pantryData = withTimeoutOrNull(2_000L) {
                runCatching { pantry.observe(hid).first() }.getOrNull()
            } ?: PantryData(emptyList(), emptyList(), fromCache = true)
            val candidates = RecipeGrocery.candidates(recipe, pantryData, emptyList(), words, factor, today())
            val candidate = candidates.getOrNull(index) ?: return@act
            val defaultList = lists.firstOrNull { it.id == chosenList.value }
                ?: lists.firstOrNull { it.isDefault }
                ?: lists.firstOrNull()
                ?: return@act
            val autoRoute = preferences.autoRouteStore.first()
            val preferredList = if (autoRoute) {
                val key = NameKey.of(candidate.name)
                val product = pantryData.products.firstOrNull { it.nameKey == key || key in it.aliases }
                product?.preferredListId?.let { id -> lists.firstOrNull { it.id == id } }
            } else {
                null
            }
            val list = preferredList ?: defaultList
            val routed = preferredList != null && preferredList.id != defaultList.id
            val added = service.addSingleIngredient(hid, actor, list.id, recipe, candidate, pantryData, list.name)
                ?: return@act
            // The page already watches the default list; only another one has to be remembered.
            if (list.name != state.value.listName) addedStores.value = addedStores.value + (index to list.name)
            val msgRes = if (routed) R.string.grocery_auto_routed else R.string.recipe_added_ingredient_to_list
            show(UiMessage(msgRes, listOf(added.first, list.name), added.second))
        }
    }
}

private const val PLAN_DAYS = 14L
