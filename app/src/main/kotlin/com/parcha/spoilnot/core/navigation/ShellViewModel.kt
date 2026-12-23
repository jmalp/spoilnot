package com.parcha.spoilnot.core.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parcha.spoilnot.core.coroutines.retryLoading
import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.ui.UiMessage
import com.parcha.spoilnot.core.ui.toUiMessage
import com.parcha.spoilnot.core.write.HouseholdWriter
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
import com.parcha.spoilnot.feature.grocery.domain.Shoppers
import com.parcha.spoilnot.feature.grocery.domain.StoreModeEvent
import com.parcha.spoilnot.feature.grocery.domain.StoreModeTracker
import com.parcha.spoilnot.feature.grocery.domain.StoreNotice
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.JoinRequestStatus
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull

/** Shell-wide state: waiting join requests for the owner's Settings badge and Home card (DESIGN 5.1). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ShellViewModel @Inject constructor(
    private val session: SessionManager,
    private val households: HouseholdRepository,
    private val deepLinks: DeepLinkRouter,
    writer: HouseholdWriter,
    private val storeMode: StoreModeTracker,
    private val grocery: GroceryRepository,
    private val preferences: AppPreferences,
    private val clock: Clock,
) : ViewModel() {
    /**
     * What store mode has to say on any tab; [unpack] items in the cart are offered to unpack after leaving, and
     * [shared] is true the first time that others see the arrival (DESIGN 20.16).
     */
    data class StoreMessage(val notice: StoreNotice, val unpack: Int = 0, val shared: Boolean = false)

    val storeMessages: Flow<StoreMessage> = storeMode.notices.map { notice ->
        when (notice.event) {
            is StoreModeEvent.Left -> StoreMessage(notice, unpack = toUnpack(notice.event.listId))
            is StoreModeEvent.Arrived -> StoreMessage(notice, shared = !notice.quiet && firstShared())
        }
    }

    /** True once on this phone: others in the household see this arrival, and nobody has said so yet. */
    private suspend fun firstShared(): Boolean {
        if (preferences.storeShareTold.first() || !preferences.shareStorePresence.first()) return false
        val me = session.session.value as? Session.InHousehold ?: return false
        val others = withTimeoutOrNull(CART_WAIT_MS) {
            runCatching { households.observeMembers(me.householdId).first().any { it.uid != me.user.uid } }.getOrNull()
        }
        if (others != true) return false
        preferences.setStoreShareTold()
        return true
    }

    /** What is left to get at the store this phone is at, for the Shop tab's icon (DESIGN 20.7); null when at none. */
    val leftAtStore: StateFlow<Int?> = combine(
        session.session.map { (it as? Session.InHousehold)?.householdId },
        storeMode.stay.map { it?.listId },
    ) { hid, listId -> if (hid != null && listId != null) hid to listId else null }
        .distinctUntilChanged()
        .flatMapLatest { at ->
            at?.let { (hid, listId) -> grocery.observeItems(hid, listId).map { all -> all.count { !it.checked } } }
                ?: flowOf(null)
        }
        .retryLoading(fallback = null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** How many items [listId]'s cart has, unless its store or the setting says not to ask or others still shop it. */
    private suspend fun toUnpack(listId: String): Int {
        val me = session.session.value as? Session.InHousehold ?: return 0
        val hid = me.householdId
        if (!preferences.autoExitUnpack.first()) return 0
        return withTimeoutOrNull(CART_WAIT_MS) {
            runCatching {
                val list = grocery.observeCachedLists(hid).first().firstOrNull { it.id == listId }
                if (list?.storeLocation?.exitUnpack != true) return@runCatching 0
                val members = households.observeMembers(hid).first()
                if (Shoppers.at(members, listOf(list), me.user.uid, null, clock.instant()).isNotEmpty()) {
                    return@runCatching 0
                }
                grocery.observeItems(hid, listId).first().count { it.checked }
            }.getOrNull()
        } ?: 0
    }

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)

    /**
     * Writes the server refused after the action returned, from any screen (after v1, review REL-13): collected once
     * here, so a refusal is reported whichever tab or screen is open, and only once. A refusal that lost to another
     * phone names who won (DESIGN 8.5).
     */
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    init {
        writer.errors.onEach { error ->
            val me = myUid()
            val winner = (error as? AppError.LostRace)?.byUid?.takeIf { it != me }?.let { memberName(it) }
            _messages.send(error.toUiMessage({ winner }, me))
        }.launchIn(viewModelScope)
    }

    private fun myUid(): String? = (session.session.value as? Session.InHousehold)?.user?.uid

    /** A member's name for a refusal's message: one read of the member list, only when a race was lost. */
    private suspend fun memberName(uid: String): String? {
        val hid = (session.session.value as? Session.InHousehold)?.householdId ?: return null
        return withTimeoutOrNull(MEMBER_NAME_WAIT_MS) {
            runCatching { households.observeMembers(hid).first().firstOrNull { it.uid == uid }?.displayName }
                .getOrNull()
        }
    }

    /** A notification tap or a shared link waiting to be shown (DESIGN 10.2, 11.1). */
    val deepLink: StateFlow<DeepLink?> = deepLinks.navigation

    /** The shell has shown where [link] goes. */
    fun navigated(link: DeepLink) = deepLinks.consumeNavigation(link)

    fun consume(link: DeepLink) = deepLinks.consume(link)

    fun open(link: DeepLink) = deepLinks.open(link)

    val pendingJoinRequests: StateFlow<Int> = session.session
        .flatMapLatest { s ->
            if (s is Session.InHousehold && s.role == Role.Owner) {
                households.observeJoinRequests(s.householdId).map { all ->
                    all.count {
                        it.status ==
                            JoinRequestStatus.Pending
                    }
                }
            } else {
                flowOf(0)
            }
        }
        .retryLoading(fallback = 0)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}

/** How long "You left …" waits to know what is in the cart. */
private const val CART_WAIT_MS = 1_500L

/** How long a refusal's message waits for the member list to name who won. */
private const val MEMBER_NAME_WAIT_MS = 3_000L
