package com.parcha.spoilnot.feature.household.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.navigation.DeepLink
import com.parcha.spoilnot.core.navigation.DeepLinkRouter
import com.parcha.spoilnot.core.ui.messageRes
import com.parcha.spoilnot.feature.auth.domain.PendingJoin
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.InviteCode
import com.parcha.spoilnot.feature.household.domain.InviteCodes
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The household gate (DESIGN 5.1): create a household, or join one with a code and the owner's approval. */
@HiltViewModel
class GateViewModel @Inject constructor(
    private val session: SessionManager,
    private val households: HouseholdRepository,
    private val deepLinks: DeepLinkRouter,
) : ViewModel() {
    data class UiState(
        val busy: Boolean = false,
        @StringRes val createError: Int? = null,
        @StringRes val joinError: Int? = null,
        @StringRes val requestError: Int? = null,
        /** A found, active code waiting for "Send a request to join?" confirmation. */
        val confirm: InviteCode? = null,
        /** Invite code pre-filled from a `?join=CODE` link. */
        val prefilledCode: String? = null,
        /** Delete account's password dialog is open. */
        val deletingAccount: Boolean = false,
        @StringRes val deleteError: Int? = null,
        /** Sign out found changes that haven't synced yet and asks first (after v1). */
        val askSignOutUnsynced: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        deepLinks.pending.onEach { link ->
            if (link is DeepLink.JoinHousehold) {
                val normalized = InviteCodes.normalize(link.code)
                if (normalized.isNotEmpty()) _state.update { it.copy(prefilledCode = normalized) }
                deepLinks.consume(link)
                deepLinks.consumeNavigation(link)
            }
        }.launchIn(viewModelScope)
    }

    fun consumePrefilledCode() = _state.update { it.copy(prefilledCode = null) }

    fun createHousehold(name: String) = launch(onError = { e -> copy(createError = e.messageRes()) }) {
        val me = signedIn()
        households.createHousehold(me.user.uid, me.displayName, name.trim(), InviteCodes.generate())
    }

    fun lookUpCode(input: String) = launch(onError = { e -> copy(joinError = e.messageRes()) }) {
        val code = InviteCodes.normalize(input)
        if (!InviteCodes.isWellFormed(code)) throw AppError.InviteCodeInactive()
        val invite = households.findInviteCode(code)
        // A code's `active` is not read (after v1, R12): approval guards joining, and New code replaces a leaked one.
        if (invite == null) throw AppError.InviteCodeInactive()
        _state.update { it.copy(confirm = invite) }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = null) }

    fun sendRequest() {
        val invite = _state.value.confirm ?: return
        launch(onError = { e -> copy(joinError = e.messageRes(), confirm = null) }) {
            val me = signedIn()
            households.requestToJoin(me.user.uid, me.displayName, invite, me.user.email)
            _state.update { it.copy(confirm = null) }
        }
    }

    /** Cancels a waiting request, or dismisses a declined or expired one. */
    fun abandonRequest(pending: PendingJoin) = launch(onError = { e -> copy(requestError = e.messageRes()) }) {
        households.abandonJoin(signedIn().user.uid, pending)
    }

    /** Asks first when changes haven't synced yet; [evenIfUnsynced] is the answer "Sign out anyway". */
    fun signOut(evenIfUnsynced: Boolean = false) = launch(onError = { e -> copy(createError = e.messageRes()) }) {
        _state.update { it.copy(askSignOutUnsynced = false) }
        if (!session.signOut(evenIfUnsynced)) _state.update { it.copy(askSignOutUnsynced = true) }
    }

    fun dismissSignOutUnsynced() = _state.update { it.copy(askSignOutUnsynced = false) }

    fun openDeleteAccount() = _state.update { it.copy(deletingAccount = true, deleteError = null) }

    fun dismissDeleteAccount() = _state.update { it.copy(deletingAccount = false, deleteError = null) }

    /**
     * Delete account for someone without a household (DESIGN 5.1). Once it starts, Loading replaces the gate; this
     * ViewModel belongs to the activity, so when a failed deletion brings the gate back the dialog shows the error.
     */
    fun deleteAccount(password: String) = launch(onError = { e -> copy(deleteError = e.messageRes()) }) {
        session.deleteAccount(password)
        _state.update { it.copy(deletingAccount = false) }
    }

    private fun signedIn(): Session.NoHousehold =
        session.session.value as? Session.NoHousehold ?: throw AppError.PermissionDenied()

    private fun launch(onError: UiState.(Exception) -> UiState, block: suspend () -> Unit) {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update {
                it.copy(busy = true, createError = null, joinError = null, requestError = null, deleteError = null)
            }
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.onError(e) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
