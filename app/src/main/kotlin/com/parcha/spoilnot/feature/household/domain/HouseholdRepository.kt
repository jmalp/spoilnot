package com.parcha.spoilnot.feature.household.domain

import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.feature.auth.domain.PendingJoin
import kotlinx.coroutines.flow.Flow

/** Households, membership and joining (DESIGN 5.1). Implementations throw [com.parcha.spoilnot.core.error.AppError]. */
interface HouseholdRepository {
    /** Treats a permission error as [Membership.Gone]: removed members can no longer read their own document. */
    fun observeMembership(householdId: String, uid: String): Flow<Membership>

    fun observeHousehold(householdId: String): Flow<Household?>

    /** Ordered by join date. */
    fun observeMembers(householdId: String): Flow<List<Member>>

    /** Owner only. */
    fun observeJoinRequests(householdId: String): Flow<List<JoinRequest>>

    /** The current user's own request, or null once the server confirms there is none. */
    fun observeOwnJoinRequest(householdId: String, uid: String): Flow<JoinRequest?>

    /** Writes the household, owner membership, invite code, default list and profile together. Returns its id. */
    suspend fun createHousehold(uid: String, displayName: String, name: String, inviteCode: String): String

    /** Null when no household uses this code. The code must be well-formed. */
    suspend fun findInviteCode(code: String): InviteCode?

    /** [email] is the requester's sign-in address; the owner sees it masked (after v1, [EmailMask]). */
    suspend fun requestToJoin(uid: String, displayName: String, invite: InviteCode, email: String? = null)

    /** After approval: points the profile at the household and removes the request. */
    suspend fun completeJoin(uid: String, displayName: String, pending: PendingJoin)

    /** Cancels a waiting request, or dismisses a declined or expired one. */
    suspend fun abandonJoin(uid: String, pending: PendingJoin)

    suspend fun approve(householdId: String, request: JoinRequest)

    suspend fun decline(householdId: String, requesterUid: String)

    suspend fun rename(household: Household, newName: String)

    /** Replaces the household's custom storage locations (up to 6). Any member may call this. */
    suspend fun setCustomLocations(householdId: String, locations: List<String>)

    /**
     * Says that the current user [uid] is at the store of [listId], from now, or at none (null). Returns once the
     * server has answered, so never while offline: callers limit the wait. A refusal is thrown and not reported
     * anywhere else.
     */
    suspend fun setAtStore(householdId: String, uid: String, listId: String?)

    /** A new code for the household; the old one stops working (after v1 there is no Pause joining, R12). */
    suspend fun regenerateInviteCode(household: Household, uid: String, newCode: String, ownerName: String? = null)

    /**
     * Owner only. Removes the member and, in the same batch, replaces the invite code with [newCode] (after v1, S5):
     * the removed person knows the old one. Requests already sent stay.
     */
    suspend fun removeMember(
        household: Household,
        memberUid: String,
        ownerUid: String,
        newCode: String,
        ownerName: String? = null,
    )

    suspend fun transferOwnership(householdId: String, fromUid: String, toUid: String)

    /** Requires a connection: the cache is cleared right after. */
    suspend fun leave(householdId: String, uid: String)

    /** Deletes every subcollection, then the household (Firestore does not cascade). Requires a connection. */
    suspend fun deleteHousehold(household: Household, uid: String)

    /**
     * Clear household data (owner, after v1, DESIGN 5.1): the household becomes as it was when created, keeping its
     * name, members, invite code and join requests. Pantry, grocery items, products, recipes and planned meals become
     * tombstones so
     * every phone's changes-only listeners drop them; extra grocery lists, activity and Insights counts are deleted;
     * the default list gets its name back and forgets its store order; a household_reset event is logged last.
     * Refuses to start offline: it reads from the server first. Each chunk waits for the server; when one times out
     * (a connection that stalls half-way) it is still queued, so the rest are queued after it instead of stopping
     * half done, and the result says the clear finishes once the phone is online (after v1, SYNC-08). Cannot be
     * undone.
     */
    suspend fun resetData(householdId: String, actor: Actor): ResetOutcome
}

/** How Clear household data ended. */
enum class ResetOutcome {
    /** The server has all of it. */
    Cleared,

    /** Part of it is queued on this phone and is sent, in order, once it is online. */
    FinishesWhenOnline,
}

/** The on-device copy of household data. */
interface LocalData {
    /**
     * Sends pending writes if possible, then wipes the cache, the sync log, the built-in browser's data and the
     * cached photos (DESIGN 12.2, control 6).
     */
    suspend fun clear()

    /**
     * Waits a few seconds for this phone's unsent changes to reach the server. False when some are still waiting
     * (offline, or a slow connection): clearing now would throw them away (after v1, SYNC-09).
     */
    suspend fun flushPendingWrites(): Boolean
}
