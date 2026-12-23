package com.parcha.spoilnot.feature.grocery.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.coroutines.LoadRetry
import com.parcha.spoilnot.core.coroutines.retryLoading
import com.parcha.spoilnot.core.navigation.DeepLink
import com.parcha.spoilnot.core.navigation.DeepLinkRouter
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.ui.UiMessage
import com.parcha.spoilnot.core.ui.messageRes
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.Undo
import com.parcha.spoilnot.feature.grocery.data.StoreGeofenceManager
import com.parcha.spoilnot.feature.grocery.domain.AddToPantryRules
import com.parcha.spoilnot.feature.grocery.domain.BuyHint
import com.parcha.spoilnot.feature.grocery.domain.BuyHints
import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.GroceryLayout
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
import com.parcha.spoilnot.feature.grocery.domain.GroceryService
import com.parcha.spoilnot.feature.grocery.domain.GroceryView
import com.parcha.spoilnot.feature.grocery.domain.ItemSource
import com.parcha.spoilnot.feature.grocery.domain.LocationAccess
import com.parcha.spoilnot.feature.grocery.domain.PantryEntry
import com.parcha.spoilnot.feature.grocery.domain.QuickAddParser
import com.parcha.spoilnot.feature.grocery.domain.QuickAddResult
import com.parcha.spoilnot.feature.grocery.domain.RestockEngine
import com.parcha.spoilnot.feature.grocery.domain.Shoppers
import com.parcha.spoilnot.feature.grocery.domain.ShoppingTrip
import com.parcha.spoilnot.feature.grocery.domain.StoreGeofence
import com.parcha.spoilnot.feature.grocery.domain.StoreLocation
import com.parcha.spoilnot.feature.grocery.domain.StoreModeTracker
import com.parcha.spoilnot.feature.grocery.domain.StoreOrder
import com.parcha.spoilnot.feature.grocery.domain.StoreStay
import com.parcha.spoilnot.feature.grocery.domain.StoreVisitors
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.NameCase
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import com.parcha.spoilnot.feature.pantry.ui.todayFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The Groceries tab (DESIGN 5.3). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GroceriesViewModel @Inject constructor(
    session: SessionManager,
    private val grocery: GroceryRepository,
    pantry: PantryRepository,
    households: HouseholdRepository,
    private val service: GroceryService,
    clock: Clock,
    private val savedState: SavedStateHandle,
    private val preferences: AppPreferences,
    private val deepLinks: DeepLinkRouter,
    private val geofenceManager: StoreGeofenceManager,
    private val tracker: StoreModeTracker,
) : ViewModel() {
    /** What was typed in the Add to pantry sheet, by item id (after v1, REL-08). */
    val pantryDrafts = AddToPantryDrafts(savedState)

    /** This phone's current shopping trip, for learning the store order. */
    private val trip = ShoppingTrip(clock)

    data class UiState(
        val loading: Boolean = true,
        val lists: List<GroceryList> = emptyList(),
        val list: GroceryList? = null,
        val items: List<GroceryItem> = emptyList(),
        /**
         * The list [items] belong to: right after a switch the old list's items show under the new list until the new
         * list's arrive (after v1, 2026-11-18).
         */
        val itemsListId: String? = null,
        val view: GroceryView = GroceryView(emptyList(), emptyList()),
        val backInStock: Set<String> = emptySet(),
        /** Who typed each item in, by item id, when it was someone else (precomputed for the rows, review PERF-04). */
        val addedBy: Map<String, String> = emptyMap(),
        val memberNames: Map<String, String> = emptyMap(),
        val pantry: PantryData = PantryData(emptyList(), emptyList(), fromCache = true),
        val today: LocalDate = LocalDate.MIN,
        val myUid: String = "",
        /** Normalized grocery nameKeys previously skipped as non-food in Add to pantry on this phone. */
        val skippedKeys: Set<String> = emptySet(),
        /** Custom storage locations defined on the household doc (up to 6). */
        val customLocations: List<String> = emptyList(),
        /** This phone is at the open list's store: the screen is store mode's (DESIGN 20.15). */
        val store: StoreStay? = null,
        /** Why store mode can't start for this list, when its store could: anything but Precise (DESIGN 20.15). */
        val locationProblem: LocationAccess? = null,
        /** What is left to buy on the other lists, by list id; read while the picker's menu is open (DESIGN 20.14). */
        val otherCounts: Map<String, Int> = emptyMap(),
        /** Who is at the lists' stores now, you included (DESIGN 20.16). */
        val shoppers: List<StoreVisitors> = emptyList(),
        /** A list failed to load and is being listened to again (DESIGN 6.7). */
        val loadFailed: Boolean = false,
    ) {
        /**
         * The household data comes from the phone only (DESIGN 6.7, 9.5; after v1, REL-10): the pantry listener, which
         * this tab always has, hasn't heard from the server, as on the web.
         */
        val offline: Boolean get() = !loading && pantry.fromCache

        /** Someone else shops the open list now. */
        val othersHere: StoreVisitors? get() = shoppers.firstOrNull { it.listId == list?.id && it.others.isNotEmpty() }

        /** The cart belongs to who is there: no Clear cart and no Unpack from here (DESIGN 20.16). */
        val cartIsTheirs: Boolean get() = othersHere != null && store == null

        /** Items still to buy, for the line above the title (DESIGN 19.7). */
        val toBuy: Int get() = items.count { !it.checked }

        /** The open list and its own items are both here (after v1, 2026-12-05). */
        val ready: Boolean get() = list != null && itemsListId == list.id
    }

    /** "Couldn't load. Retry" (DESIGN 6.7): the lists, items and pantry listen again instead of ending (REL-04). */
    private val load = LoadRetry()

    private val me = session.session.filterIsInstance<Session.InHousehold>()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val hid = me.map { it?.householdId }.distinctUntilChanged()
    private val selectedListId = MutableStateFlow<String?>(null)
    private val _openCheckoutRequests = Channel<Unit>(Channel.BUFFERED)
    val openCheckoutRequests: Flow<Unit> = _openCheckoutRequests.receiveAsFlow()
    private val pendingSharedItems = AtomicReference<List<String>>(emptyList())

    private val lists = hid.flatMapLatest {
        if (it ==
            null
        ) {
            flowOf(emptyList())
        } else {
            grocery.observeLists(it)
        }
    }.retryLoading(load, fallback = emptyList())
    private val effectiveListId = combine(selectedListId, preferences.selectedGroceryListId) { chosen, saved ->
        chosen ?: saved
    }.distinctUntilChanged()
    private val currentList = combine(lists, effectiveListId) { all, selected ->
        all.firstOrNull { it.id == selected } ?: all.firstOrNull { it.isDefault } ?: all.firstOrNull()
    }.distinctUntilChanged()

    /** The open list's items with that list's id, so the state can say which list they belong to. */
    private val items: Flow<Pair<String, List<GroceryItem>>?> = combine(
        hid,
        currentList.map {
            it?.id
        }.distinctUntilChanged(),
    ) { h, l ->
        h to
            l
    }
        .flatMapLatest { (h, l) ->
            if (h == null || l == null) flowOf(null) else grocery.observeItems(h, l).map { l to it }
        }
        .retryLoading(load, fallback = null)

    /**
     * The other lists' counts for the picker's menu (DESIGN 20.14). Only while it is open, so a visit to Shop reads one
     * list as before; the last counts stay, so the menu keeps its numbers while it closes.
     */
    private val listMenuOpen = MutableStateFlow(false)
    private val otherCounts: Flow<Map<String, Int>> = combine(
        listMenuOpen,
        hid,
        combine(lists, currentList) { all, open -> all.map { it.id } - setOfNotNull(open?.id) }.distinctUntilChanged(),
    ) { open, h, others -> if (open && h != null) h to others else null }
        .flatMapLatest { shown ->
            val (h, others) = shown ?: return@flatMapLatest emptyFlow()
            if (others.isEmpty()) return@flatMapLatest flowOf(emptyMap())
            combine(others.map { id -> grocery.observeItems(h, id).map { list -> id to list.count { !it.checked } } }) {
                it.toMap()
            }
        }
        .retryLoading(fallback = emptyMap())
        .onStart { emit(emptyMap()) }

    fun setListMenuOpen(open: Boolean) {
        listMenuOpen.value = open
    }

    private val pantryData = hid.flatMapLatest { if (it == null) emptyFlow() else pantry.observe(it) }
        .retryLoading(load, fallback = PantryData(emptyList(), emptyList(), fromCache = true))
    private val members = hid.flatMapLatest { if (it == null) flowOf(emptyList()) else households.observeMembers(it) }
        .map { list -> list.associate { it.uid to it.displayName } }
        .retryLoading(fallback = emptyMap())
    private val shoppers: Flow<List<StoreVisitors>> = me
        .map { it?.let { s -> s.householdId to s.user.uid } }
        .distinctUntilChanged()
        .flatMapLatest { ids ->
            val (h, uid) = ids ?: return@flatMapLatest flowOf(emptyList())
            Shoppers.watch(households.observeMembers(h), lists, uid, tracker.stay, clock)
        }
        .retryLoading(fallback = emptyList())
        .onStart { emit(emptyList()) }
    private val customLocations = hid.flatMapLatest {
        if (it ==
            null
        ) {
            flowOf(emptyList())
        } else {
            households.observeHousehold(it).map { h -> h?.customLocations.orEmpty() }
        }
    }.distinctUntilChanged().retryLoading(fallback = emptyList())

    // "Someone added" is announced from the state's own pipeline, so the listeners stop once the screen is left
    // (after v1, EFF-01; it was a collector started in init that never let go). Built off the main thread (PERF-02).
    val state: StateFlow<UiState> = combine(
        combine(lists, currentList, items) { l, c, i -> Triple(l, c, i) },
        pantryData.conflate(),
        members,
        todayFlow(clock),
    ) { (allLists, list, listItems), data, names, today ->
        val itemsNow = listItems?.second.orEmpty()
        UiState(
            loading = listItems == null,
            lists = allLists,
            list = list,
            items = itemsNow,
            itemsListId = listItems?.first,
            view = StoreOrder.sort(GroceryLayout.of(itemsNow), list?.aisleOrder.orEmpty()),
            backInStock = itemsNow.filter { RestockEngine.isBackInStock(it, data) }.map { it.id }.toSet(),
            addedBy = addedBy(itemsNow, me.value?.user?.uid.orEmpty(), names),
            memberNames = names,
            pantry = data,
            today = today,
            myUid = me.value?.user?.uid.orEmpty(),
        )
    }.combine(load.failed) { s, failed -> s.copy(loadFailed = failed) }
        .combine(preferences.skippedGroceryKeys) { s, skipped -> s.copy(skippedKeys = skipped) }
        .combine(customLocations) { s, locs -> s.copy(customLocations = locs) }
        .combine(tracker.stay) { s, stay -> s.copy(store = stay?.takeIf { it.listId == s.list?.id }) }
        .combine(
            combine(tracker.access, preferences.autoGeofence) { access, on ->
                access.takeIf { on }
            },
        ) { s, access ->
            val wanted = s.list?.storeLocation?.autoInStore == true
            s.copy(locationProblem = access?.takeIf { wanted && it != LocationAccess.Precise })
        }
        .combine(otherCounts) { s, counts -> s.copy(otherCounts = counts) }
        .combine(shoppers) { s, visits -> s.copy(shoppers = visits) }
        .onStart { known = null }
        .onEach(::announceOthersAdditions)
        .onEach(::flushPendingQuickAdd)
        .onEach(::flushPendingSharedItems)
        .onEach(::syncStoreGeofences)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LIST_LINGER_MS), UiState())

    /**
     * The one-time hint that aisles follow the store order (after v1, UX-08): shown once this list has learned an
     * order and has two aisles or more, until "Got it" on this phone.
     */
    val aisleHint: StateFlow<Boolean> = combine(preferences.aisleHintDone, state) { done, s ->
        !done && s.list?.aisleOrder.orEmpty().isNotEmpty() && s.view.aisles.size >= 2
    }.distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(LIST_LINGER_MS), false)

    fun dismissAisleHint() {
        viewModelScope.launch { preferences.setAisleHintDone() }
    }

    /** What is typed in the quick-add field, kept across rotation. */
    val quickAddText: StateFlow<String> = savedState.getStateFlow(QUICK_ADD_KEY, "")

    fun setQuickAddText(text: String) {
        savedState[QUICK_ADD_KEY] = text
    }

    /**
     * Pantry products and names already used for what is typed (DESIGN 5.3), worked out here off the main thread
     * instead of on every recomposition of the screen (review PERF-04).
     */
    val suggestions: StateFlow<List<String>> = combine(quickAddText, state) { text, s ->
        GroceryLayout.suggestions(text, s.items, s.pantry)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LIST_LINGER_MS), emptyList())

    /** Unchecked item found on another grocery list when adding via Quick Add. */
    data class CrossListMatch(val otherList: GroceryList, val existing: GroceryItem, val text: String)

    /** "Already on the list" waiting for an answer, and the text that was typed. */
    val duplicate = MutableStateFlow<QuickAddResult.AlreadyOnList?>(null)
    private var duplicateText = ""

    /** "Already on another list" waiting for Move here / Add here anyway / Cancel. */
    val otherListDuplicate = MutableStateFlow<CrossListMatch?>(null)

    /** True while the most recent snackbar is an "Added to pantry" summary that can jump to Pantry. */
    val canViewInPantry = MutableStateFlow(false)

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    init {
        // Arriving at a store shows its list, and leaving keeps it. Before the links, which may ask for another one.
        tracker.stay.map { it?.listId }.distinctUntilChanged().filterNotNull()
            .onEach { selectedListId.value = it }
            .launchIn(viewModelScope)
        deepLinks.pending.onEach { link ->
            if (link is DeepLink.Groceries) {
                link.listId?.let { id ->
                    selectedListId.value = id
                    viewModelScope.launch { preferences.setSelectedGroceryListId(id) }
                }
                // The arrival notification: its tap counts as being there (DESIGN 20.15).
                if (link.inStore) link.listId?.let(tracker::arrivedByNotification)
                if (link.openCheckout) _openCheckoutRequests.trySend(Unit)
                if (link.quickAddItems.isNotEmpty()) {
                    pendingSharedItems.updateAndGet { it + link.quickAddItems }
                    flushPendingSharedItems(state.value)
                }
                deepLinks.consume(link)
            }
        }.launchIn(viewModelScope)
    }

    /** Retry on "Couldn't load": listens again at once. */
    fun retryLoad() = load.retry()

    fun selectList(list: GroceryList) {
        selectedListId.value = list.id
        viewModelScope.launch { preferences.setSelectedGroceryListId(list.id) }
    }

    fun saveStoreLocation(location: StoreLocation?) = act { hid, actor ->
        val list = state.value.list ?: return@act
        val undo = service.setStoreLocation(hid, actor, list, location) ?: return@act
        if (location != null) {
            _messages.send(UiMessage(R.string.grocery_store_saved, list.name, undo))
        } else {
            _messages.send(UiMessage(R.string.grocery_store_removed, null, undo))
        }
    }

    fun hasLocationPermission(): Boolean = geofenceManager.hasLocationPermission()

    suspend fun captureCurrentLocation(): Triple<Double, Double, String?>? {
        val coords = geofenceManager.currentCoordinates() ?: return null
        val label = geofenceManager.reverseGeocodeLabel(coords.first, coords.second)
        return Triple(coords.first, coords.second, label)
    }

    suspend fun geocodeAddress(address: String): Pair<Double, Double>? = geofenceManager.geocodeAddress(address)

    private fun syncStoreGeofences(s: UiState) {
        if (s.lists.isEmpty()) return
        viewModelScope.launch {
            val enabled = preferences.autoGeofence.first()
            val counts = s.lists.associate { list ->
                val count = if (list.id == s.itemsListId) s.toBuy else 1
                list.id to count
            }
            geofenceManager.syncGeofences(s.lists, counts, enabled)
        }
    }

    private fun flushPendingSharedItems(s: UiState) {
        val list = s.list ?: return
        if (!s.ready) return
        val queued = pendingSharedItems.getAndSet(emptyList())
        if (queued.isEmpty()) return
        act { hid, actor ->
            var added = 0
            for (raw in queued) {
                val res = service.quickAdd(hid, actor, list.id, raw, s.items, s.pantry, addAnyway = false, list.name)
                if (res is QuickAddResult.Added) added++
            }
            if (added > 0) {
                _messages.send(
                    UiMessage(R.plurals.grocery_added_many, listOf(added.toString(), list.name), count = added),
                )
            }
        }
    }

    /** A quick add typed before the list and its own items loaded, flushed once ready (parity with web #192). */
    private val pendingQuickAdd = AtomicReference<Pair<String, () -> Unit>?>(null)

    /** Returns through [onAdded] so the field is cleared only when the item was added. */
    fun quickAdd(text: String, addAnyway: Boolean = false, onAdded: () -> Unit) {
        if (text.isBlank()) return
        val s = state.value
        if (!s.ready) {
            pendingQuickAdd.set(text to onAdded)
            return
        }
        val list = s.list ?: return
        runQuickAdd(list, s.items, s.pantry, text, addAnyway, onAdded)
    }

    /** The "Add several items" sheet (DESIGN 5.3): all on this list, with one Undo. */
    fun addMany(texts: List<String>, onDone: () -> Unit) = act { hid, actor ->
        val list = state.value.list ?: return@act
        val undo = service.addMany(hid, actor, list, texts, state.value.pantry)
        onDone()
        if (undo != null) {
            val count = undo.changes.size
            _messages.send(UiMessage(R.plurals.grocery_added_many, listOf(count.toString(), list.name), undo, count))
        }
    }

    private fun flushPendingQuickAdd(s: UiState) {
        val list = s.list ?: return
        if (!s.ready) return
        val (text, onAdded) = pendingQuickAdd.getAndSet(null) ?: return
        runQuickAdd(list, s.items, s.pantry, text, addAnyway = false, onAdded = onAdded)
    }

    private fun runQuickAdd(
        list: GroceryList,
        items: List<GroceryItem>,
        pantryData: PantryData,
        text: String,
        addAnyway: Boolean,
        onAdded: () -> Unit,
    ) = act { hid, actor ->
        val parsed = QuickAddParser.parse(text)
        val key = NameKey.of(parsed.name)
        // Smart Store Routing: route to the product's preferred store list when enabled.
        if (!addAnyway && key.isNotEmpty() && preferences.autoRouteStore.first()) {
            val product = pantryData.products.firstOrNull { it.nameKey == key || key in it.aliases }
            val preferred = product?.preferredListId
                ?.takeIf { it != list.id }
                ?.let { targetId -> state.value.lists.firstOrNull { it.id == targetId } }
            if (preferred != null) {
                val targetItems = withTimeoutOrNull(1_500L) {
                    runCatching { grocery.observeItems(hid, preferred.id).first() }.getOrNull()
                }.orEmpty()
                when (
                    val routedResult = service.quickAdd(
                        hid,
                        actor,
                        preferred.id,
                        text,
                        targetItems,
                        pantryData,
                        addAnyway = false,
                        preferred.name,
                    )
                ) {
                    is QuickAddResult.Added -> {
                        onAdded()
                        _messages.send(UiMessage(R.string.grocery_auto_routed, listOf(parsed.name, preferred.name)))
                        return@act
                    }

                    is QuickAddResult.AlreadyOnList -> {
                        otherListDuplicate.value = CrossListMatch(preferred, routedResult.existing, text)
                        return@act
                    }
                }
            }
        }
        if (!addAnyway) {
            val onCurrent = items.any { !it.checked && it.nameKey == key }
            if (!onCurrent && key.isNotEmpty()) {
                val otherLists = state.value.lists.filter { it.id != list.id }
                for (other in otherLists) {
                    val otherItems = withTimeoutOrNull(1_500L) {
                        runCatching { grocery.observeItems(hid, other.id).first() }.getOrNull()
                    }.orEmpty()
                    val match = otherItems.firstOrNull { !it.checked && it.nameKey == key }
                    if (match != null) {
                        otherListDuplicate.value = CrossListMatch(other, match, text)
                        return@act
                    }
                }
            }
        }
        when (
            val result = service.quickAdd(
                hid,
                actor,
                list.id,
                text,
                items,
                pantryData,
                addAnyway,
                list.name,
            )
        ) {
            is QuickAddResult.Added -> {
                onAdded()
                addedHint(parsed.name, BuyHints.of(parsed.name, pantryData, state.value.today), result.undo)
                    ?.let { _messages.send(it) }
            }

            is QuickAddResult.AlreadyOnList -> {
                duplicateText = text
                duplicate.value = result
            }
        }
    }

    /** Said only when there is something worth knowing; otherwise the new row is enough. */
    private fun addedHint(name: String, hint: BuyHint?, undo: Undo): UiMessage? = when {
        hint == null -> null

        hint.thrown != null ->
            UiMessage(R.string.grocery_added_thrown, listOf(NameCase.title(name), hint.thrown.toString()), undo)

        else -> UiMessage(R.string.grocery_added_have, NameCase.title(name), undo)
    }

    fun moveCrossListDuplicateHere(onDone: () -> Unit) = act { hid, actor ->
        val pending = otherListDuplicate.value ?: return@act
        val target = state.value.list ?: return@act
        otherListDuplicate.value = null
        val undo = service.moveItem(hid, actor, pending.otherList.id, target.id, pending.existing) ?: return@act
        onDone()
        _messages.send(UiMessage(R.string.grocery_moved_to_list, listOf(pending.existing.name, target.name), undo))
    }

    fun addCrossListDuplicateAnyway(onDone: () -> Unit) {
        val pending = otherListDuplicate.value ?: return
        otherListDuplicate.value = null
        quickAdd(pending.text, addAnyway = true, onAdded = onDone)
    }

    fun dismissCrossListDuplicate() {
        otherListDuplicate.value = null
    }

    fun increaseDuplicate(onDone: () -> Unit) = act { hid, actor ->
        val pending = duplicate.value ?: return@act
        val list = state.value.list ?: return@act
        if (!pending.request.canIncrease(pending.existing)) return@act
        service.increase(hid, actor, list.id, pending.existing, pending.request)
        duplicate.value = null
        onDone()
    }

    fun addDuplicateAnyway(onDone: () -> Unit) {
        if (duplicate.value == null) return
        duplicate.value = null
        quickAdd(duplicateText, addAnyway = true, onAdded = onDone)
    }

    fun dismissDuplicate() {
        duplicate.value = null
    }

    fun toggle(item: GroceryItem) = act { hid, actor ->
        val id = activeItemsListId() ?: return@act
        service.setChecked(hid, actor, id, item, !item.checked)
        // Learn the store's aisle order from the order things go into the cart (DESIGN 5.3).
        val list = state.value.lists.firstOrNull { it.id == id } ?: return@act
        if (!item.checked) {
            val aisle = item.category ?: Category.Other
            val before = trip.checked(list.id, aisle)
            StoreOrder.learn(list.aisleOrder, before, aisle)?.let { service.setAisleOrder(hid, actor, list, it) }
        }
    }

    fun delete(item: GroceryItem) = act { hid, actor ->
        val id = activeItemsListId() ?: return@act
        _messages.send(UiMessage(R.string.grocery_deleted, item.name, service.delete(hid, actor, id, item)))
    }

    fun moveItem(item: GroceryItem, target: GroceryList) = act { hid, actor ->
        val fromId = activeItemsListId() ?: return@act
        service.moveItem(hid, actor, fromId, target.id, item)?.let { undo ->
            _messages.send(UiMessage(R.string.grocery_moved_to_list, listOf(item.name, target.name), undo))
        }
    }

    fun resetAisleOrder() = act { hid, actor ->
        val list = state.value.list ?: return@act
        service.resetAisleOrder(hid, actor, list)?.let { undo ->
            _messages.send(UiMessage(R.string.grocery_aisles_reset, null, undo))
        }
    }

    fun clearChecked() = act { hid, actor ->
        val id = activeItemsListId() ?: return@act
        service.clearChecked(hid, actor, id, state.value.items)?.let {
            _messages.send(UiMessage(R.string.grocery_cleared, null, it))
        }
    }

    fun edit(
        item: GroceryItem,
        quantity: Double?,
        unit: QuantityUnit?,
        note: String?,
        category: Category?,
        name: String? = null,
    ) = act { hid, actor ->
        val id = activeItemsListId() ?: return@act
        service.edit(hid, actor, id, item, quantity, unit, note, category, name, state.value.pantry.products)
    }

    fun createList(name: String) = act { hid, actor ->
        val id = service.createList(hid, actor, name)
        selectedListId.value = id
        preferences.setSelectedGroceryListId(id)
    }

    fun renameList(name: String) = act { hid, actor ->
        state.value.list?.let { service.renameList(hid, actor, it, name) }
    }

    fun deleteList() = act { hid, actor ->
        val list = state.value.list ?: return@act
        service.deleteList(hid, actor, list)
        selectedListId.value = null
        preferences.setSelectedGroceryListId(null)
    }

    private var unpacking = false

    /** Unpack (DESIGN 5.3): adds the cart in one tap, or [ask]s with the sheet when an item needs a look. */
    fun unpack(ask: () -> Unit) {
        if (unpacking) return
        val s = state.value
        val plan = AddToPantryRules.withoutAsking(s.view.inCart, s.pantry, s.today, s.skippedKeys).takeIf { s.ready }
            ?: return ask()
        unpacking = true
        addToPantry(plan.first, plan.second) {}.invokeOnCompletion { unpacking = false }
    }

    /** Done shopping; the snackbar offers summary ("Added X · Y skipped"), View in Pantry and Undo (LOGIC-10). */
    fun addToPantry(entries: List<PantryEntry>, skipped: List<GroceryItem>, onDone: () -> Unit) = act { hid, actor ->
        val id = activeItemsListId() ?: return@act
        val undo = service.addToPantry(hid, actor, id, entries, skipped, state.value.pantry)
        preferences.updateSkippedGroceryKeys(skipped.map { it.nameKey }, entries.map { it.item.nameKey })
        pantryDrafts.clear()
        onDone()
        if (undo != null) {
            val addedCount = entries.size
            val skippedCount = skipped.size
            canViewInPantry.value = addedCount > 0
            val message = when {
                addedCount > 0 && skippedCount > 0 -> UiMessage(
                    text = R.string.grocery_added_skipped_summary,
                    args = listOf(addedCount.toString(), skippedCount.toString()),
                    undo = undo,
                )

                entries.any { it.estimated } ->
                    UiMessage.plural(R.plurals.grocery_added_estimates, addedCount, undo)

                addedCount > 0 -> UiMessage.plural(R.plurals.grocery_added_count, addedCount, undo)

                else -> UiMessage(R.string.grocery_skipped_removed, null, undo)
            }
            _messages.send(message)
        }
    }

    fun clearViewInPantry() {
        canViewInPantry.value = false
    }

    fun closeAddToPantry() = pantryDrafts.clear()

    fun undo(undo: Undo) = act { hid, actor -> service.undo(hid, actor, undo) }

    /** The items and list of the last state while the screen collects it, for [announceOthersAdditions]. */
    private var known: Set<String>? = null
    private var knownList: String? = null

    /** "Sam added Eggs" when someone else adds to the list being viewed (DESIGN 9.2). */
    private fun announceOthersAdditions(s: UiState) {
        if (s.loading) return
        val ids = s.items.map { it.id }.toSet()
        val previous = known
        // By the list the items belong to, not the list shown: right after a switch the old list's items show under
        // the new one, and the new list's own would all count as just added (after v1, 2026-11-18).
        if (previous != null && knownList == s.itemsListId) {
            s.items.filter {
                it.id !in previous && it.createdBy != null && it.createdBy != s.myUid
            }.forEach { item ->
                val who = s.memberNames[item.createdBy] ?: return@forEach
                _messages.trySend(UiMessage(R.string.grocery_someone_added, listOf(who, item.name)))
            }
        }
        known = ids
        knownList = s.itemsListId
    }

    /** The list the currently rendered items actually belong to, avoiding cross-list writes right after switching. */
    private fun activeItemsListId(): String? = state.value.itemsListId ?: state.value.list?.id

    private fun act(block: suspend (String, Actor) -> Unit): Job {
        val s = me.value ?: return Job().apply { complete() }
        return viewModelScope.launch {
            try {
                block(s.householdId, Actor(s.user.uid, s.displayName))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.send(UiMessage(e.messageRes()))
            }
        }
    }

    private companion object {
        /** DESIGN 9.1: item listeners stay while visible, plus 30 s. */
        const val LIST_LINGER_MS = 30_000L

        const val QUICK_ADD_KEY = "quickAdd"
    }
}

/** "Added by Sam" for items someone else typed in, by item id; what the app added itself names no one. */
internal fun addedBy(items: List<GroceryItem>, myUid: String, names: Map<String, String>): Map<String, String> =
    items.mapNotNull { item ->
        item.createdBy
            ?.takeIf { it != myUid && item.source == ItemSource.Manual }
            ?.let(names::get)
            ?.let { item.id to it }
    }.toMap()
