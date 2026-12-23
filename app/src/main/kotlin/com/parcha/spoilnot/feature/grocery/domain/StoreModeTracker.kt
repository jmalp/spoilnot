package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.core.coroutines.ApplicationScope
import com.parcha.spoilnot.core.coroutines.retryLoading
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Store mode started, ended or goes on after opening the app; the shell says so (DESIGN 20.15). */
data class StoreNotice(
    val event: StoreModeEvent,
    /** The app just opened here and nobody touched it yet, so Shop opens on the store's list. */
    val opensShop: Boolean = false,
    /** Still the same visit as before: nothing new to say. */
    val quiet: Boolean = false,
)

/**
 * Runs [StoreModeRules] while the app is on screen (DESIGN 20.15). It asks the phone where it is every 30 seconds, and
 * only when *Store geofence In-Store Mode* is on, a list has a store with its switch on, and the precise location is
 * allowed; it stops when the app leaves the screen (D8). It reads the lists from the phone's cache, so it works without
 * signal and adds no server listener. It also tells the household which store this phone is at (20.16).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class StoreModeTracker @Inject constructor(
    private val session: SessionManager,
    private val grocery: GroceryRepository,
    private val households: HouseholdRepository,
    private val source: StoreLocationSource,
    private val settings: StoreModeSettings,
    @param:ApplicationScope private val scope: CoroutineScope,
    private val clock: Clock,
) {
    private val modeState = MutableStateFlow(StoreModeState())

    /** The store this phone is at, or null. */
    val stay: Flow<StoreStay?> = modeState.map { it.current }
        // Every fix moves seenAt; nobody who shows the store needs that.
        .distinctUntilChangedBy { it?.copy(seenAt = Instant.EPOCH) }

    private val _access = MutableStateFlow<LocationAccess?>(null)

    /** Null until the app has been on screen. */
    val access: StateFlow<LocationAccess?> = _access.asStateFlow()

    private val _notices = Channel<StoreNotice>(Channel.BUFFERED)
    val notices: Flow<StoreNotice> = _notices.receiveAsFlow()

    private val onScreen = MutableStateFlow(false)
    val isOnScreen: Boolean get() = onScreen.value

    /** The household's stores that can start store mode; null until its lists are known. */
    private val places = MutableStateFlow<List<StorePlace>?>(null)
    private val householdId = MutableStateFlow<String?>(null)
    private val lock = Mutex()
    private var job: Job? = null
    private var pausedAt: Instant? = null

    /** Shop may still open by itself: since [openedAt], until a touch or once it has. */
    @Volatile private var mayOpenShop = false

    @Volatile private var openedAt: Instant = Instant.EPOCH

    /** The app is on screen. [fromLink]: by a notification, a share or an invite, which decide what shows. */
    fun onResume(fromLink: Boolean = false) {
        val now = clock.instant()
        val opens = pausedAt?.let { Duration.between(it, now) >= StoreModeRules.SAME_VISIT_GAP } ?: (job == null)
        if (opens) {
            openedAt = now
            mayOpenShop = !fromLink
        } else if (fromLink) {
            mayOpenShop = false
        }
        if (job == null) {
            job = scope.launch { run() }
        }
        scope.launch {
            if (opens) change { StoreModeStep(StoreModeRules.opened(it, now)) }
            onScreen.value = true
        }
    }

    fun onPause() {
        pausedAt = clock.instant()
        onScreen.value = false
        scope.launch { lock.withLock { remember() } }
    }

    /** A touch or a key: from now on the screen is the person's choice. */
    fun onUserInteraction() {
        mayOpenShop = false
    }

    /** The arrival notification for [listId] was tapped. */
    fun arrivedByNotification(listId: String) {
        scope.launch {
            val known = places.filterNotNull().first()
            // Without the location nothing could end it.
            if (_access.filterNotNull().first() != LocationAccess.Precise) return@launch
            change { StoreModeRules.arrivedByNotification(it, listId, known, clock.instant()) }
        }
    }

    private suspend fun run() = coroutineScope {
        launch { session.session.map(::household).distinctUntilChanged().collectLatest(::follow) }
        launch {
            onScreen.flatMapLatest { if (it) source.access() else emptyFlow() }.collect { now ->
                _access.value = now
                // Without a location nothing could end it, and the household would go on seeing it.
                if (now != LocationAccess.Precise) change { StoreModeRules.withPlaces(it, emptyList()) }
            }
        }
        launch {
            combine(onScreen, places, _access) { shown, stores, access ->
                shown && !stores.isNullOrEmpty() && access == LocationAccess.Precise
            }.distinctUntilChanged().collectLatest { watching ->
                if (!watching) return@collectLatest
                source.lastKnown()?.let { judge(it) }
                source.fixes(StoreModeRules.CHECK_EVERY).collect(::judge)
            }
        }
        launch {
            combine(
                householdId,
                // Until the lists are known, whether it is still at the last store isn't either.
                places,
                stay,
                settings.shareStorePresence,
                onScreen,
            ) { hid, stores, at, share, shown ->
                if (hid == null || stores == null) null else Presence(hid, at?.listId.takeIf { share }, shown)
            }.distinctUntilChanged().collectLatest { it?.let { now -> tell(now) } }
        }
    }

    /** What the household [householdId] should see: this phone at the store of [listId], or at none. */
    private data class Presence(val householdId: String, val listId: String?, val shown: Boolean)

    /**
     * Writes a change, and the same store again every hour while the app shows, so it doesn't get too old (DESIGN
     * 20.16). [SharedVisit] is saved before each write: a write that waits for signal reaches the server even after
     * this stops waiting, so leaving has to clear it, also after the app was closed.
     */
    private suspend fun tell(now: Presence) {
        val last = settings.sharedVisit()?.takeIf { it.householdId == now.householdId }
        if (now.listId == null) {
            if (last == null) return
            settings.setSharedVisit(null)
            write(now)
            return
        }
        if (!now.shown) return
        if (last?.listId == now.listId) waitUntil(last.at.plus(SHARE_AGAIN_AFTER))
        while (true) {
            val at = clock.instant()
            settings.setSharedVisit(SharedVisit(now.householdId, now.listId, at))
            write(now)
            waitUntil(at.plus(SHARE_AGAIN_AFTER))
        }
    }

    private suspend fun waitUntil(time: Instant) = delay(Duration.between(clock.instant(), time).toMillis())

    /** Never shown and never in the way when it fails: others just don't see the store. */
    private suspend fun write(presence: Presence) {
        val me = session.session.value as? Session.InHousehold ?: return
        if (me.householdId != presence.householdId) return
        try {
            households.setAtStore(presence.householdId, me.user.uid, presence.listId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    /** The household; empty when there is none, null while it isn't known, as during sign-out. */
    private fun household(session: Session): String? = when (session) {
        is Session.InHousehold -> session.householdId
        Session.Loading -> null
        else -> ""
    }

    private suspend fun follow(hid: String?) {
        places.value = null
        if (hid == null) return
        if (hid.isEmpty()) {
            householdId.value = null
            lock.withLock {
                modeState.value = StoreModeState(openedAt = modeState.value.openedAt)
                settings.setStoreMemory(null)
                settings.setSharedVisit(null)
                // What nobody has shown yet isn't for the next person who signs in.
                do {
                    val more = _notices.tryReceive().isSuccess
                } while (more)
            }
            return
        }
        lock.withLock {
            householdId.value = hid
            val memory = settings.storeMemory()
            val state = modeState.value
            if (state.stay == null && memory?.householdId == hid) {
                modeState.value = StoreModeRules.opened(state.copy(stay = memory.stay), openedAt)
            }
        }
        combine(
            // A household always has a list, so none means that they haven't been read yet.
            grocery.observeCachedLists(hid).filter { it.isNotEmpty() },
            settings.autoGeofence,
            settings.selectedGroceryListId,
        ) { lists, on, open -> if (on) StorePlace.of(lists, open) else emptyList() }
            .distinctUntilChanged()
            .retryLoading()
            .collect { now ->
                change { StoreModeRules.withPlaces(it, now) }
                places.value = now
            }
    }

    private suspend fun judge(fix: LocationFix) {
        val known = places.value ?: return
        val counted = withCounts(fix, known)
        change { StoreModeRules.next(it, fix, counted, clock.instant()) }
        // Opened again in the store it was already at: Shop opens, and there is nothing new to say.
        val stay = modeState.value.current ?: return
        if (stay.seenAt == fix.at && takeShopOpening()) {
            _notices.trySend(StoreNotice(StoreModeEvent.Arrived(stay.listId, stay.storeName), true, quiet = true))
        }
    }

    /** What is left to buy, read only when two lists' stores are at the same place and that has to decide. */
    private suspend fun withCounts(fix: LocationFix, known: List<StorePlace>): List<StorePlace> {
        val hid = householdId.value ?: return known
        val rivals = StoreModeRules.rivalsAt(fix, known)
        if (modeState.value.current != null || rivals.size < 2) return known
        val counts = rivals.associate { place ->
            place.listId to withTimeoutOrNull(COUNT_WAIT_MS) {
                runCatching { grocery.observeItems(hid, place.listId).first().count { !it.checked } }.getOrNull()
            }
        }
        return known.map { it.copy(toBuy = counts[it.listId] ?: 0) }
    }

    private suspend fun change(rule: (StoreModeState) -> StoreModeStep) = lock.withLock {
        val before = modeState.value
        val step = rule(before)
        modeState.value = step.state
        if (step.state.stay?.enteredAt != before.stay?.enteredAt || step.state.stay?.listId != before.stay?.listId) {
            remember()
        }
        for (event in step.events) {
            val arrived = event is StoreModeEvent.Arrived
            // Shop shows the store's list, now and after leaving.
            if (arrived) settings.setSelectedGroceryListId(event.listId)
            _notices.trySend(StoreNotice(event, opensShop = arrived && takeShopOpening()))
        }
    }

    private suspend fun remember() {
        val hid = householdId.value ?: return
        settings.setStoreMemory(modeState.value.stay?.let { StoreMemory(hid, it) })
    }

    /** True once, when Shop should open by itself. */
    private fun takeShopOpening(): Boolean {
        val may = mayOpenShop && Duration.between(openedAt, clock.instant()) <= OPEN_SHOP_WITHIN
        mayOpenShop = false
        return may
    }

    private companion object {
        val OPEN_SHOP_WITHIN: Duration = Duration.ofSeconds(8)
        const val COUNT_WAIT_MS = 1_500L
        val SHARE_AGAIN_AFTER: Duration = Duration.ofHours(1)
    }
}
