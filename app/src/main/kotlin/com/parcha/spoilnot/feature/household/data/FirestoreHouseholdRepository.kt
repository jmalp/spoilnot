package com.parcha.spoilnot.feature.household.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.parcha.spoilnot.core.cache.DeviceCaches
import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.firebase.FirestoreProvider
import com.parcha.spoilnot.core.firebase.LateRefusals
import com.parcha.spoilnot.core.firebase.SyncLog
import com.parcha.spoilnot.core.firebase.Tombstones
import com.parcha.spoilnot.core.firebase.awaitMapped
import com.parcha.spoilnot.core.firebase.boolean
import com.parcha.spoilnot.core.firebase.commitConfirmed
import com.parcha.spoilnot.core.firebase.commitQueued
import com.parcha.spoilnot.core.firebase.instant
import com.parcha.spoilnot.core.firebase.mapEach
import com.parcha.spoilnot.core.firebase.retryAfterOwnWrites
import com.parcha.spoilnot.core.firebase.snapshotFlow
import com.parcha.spoilnot.core.firebase.string
import com.parcha.spoilnot.core.firebase.strings
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.ReadCaps
import com.parcha.spoilnot.core.write.capTo
import com.parcha.spoilnot.feature.auth.data.UserFields
import com.parcha.spoilnot.feature.auth.domain.PendingJoin
import com.parcha.spoilnot.feature.home.domain.ActivityType
import com.parcha.spoilnot.feature.household.domain.EmailMask
import com.parcha.spoilnot.feature.household.domain.Household
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.HouseholdRules
import com.parcha.spoilnot.feature.household.domain.InviteCode
import com.parcha.spoilnot.feature.household.domain.JoinRequest
import com.parcha.spoilnot.feature.household.domain.JoinRequestStatus
import com.parcha.spoilnot.feature.household.domain.LocalData
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.household.domain.Membership
import com.parcha.spoilnot.feature.household.domain.ResetOutcome
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.household.domain.StoreVisit
import com.parcha.spoilnot.feature.household.domain.sortedForDisplay
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform

@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreHouseholdRepository @Inject constructor(private val firestore: FirestoreProvider) :
    HouseholdRepository {

    override fun observeMembership(householdId: String, uid: String): Flow<Membership> = firestore.instance
        .flatMapLatest { db ->
            db.document(memberPath(householdId, uid)).snapshotFlow(MetadataChanges.INCLUDE).retryAfterOwnWrites(db)
        }
        .transform { snapshot ->
            when {
                snapshot.exists() -> emit(Membership.Active(snapshot.role()))
                !snapshot.metadata.isFromCache -> emit(Membership.Gone)
            }
        }
        // Once removed, the rules deny reading even our own member document (DESIGN 12.4). A refusal that
        // survives retryAfterOwnWrites is a real removal.
        .catch { e -> if (e is AppError.PermissionDenied) emit(Membership.Gone) else throw e }
        .distinctUntilChanged()

    override fun observeHousehold(householdId: String): Flow<Household?> = firestore.instance
        .flatMapLatest { db -> db.document(householdPath(householdId)).snapshotFlow().retryAfterOwnWrites(db) }
        .map { if (it.exists()) it.toHousehold() else null }
        .distinctUntilChanged()

    override fun observeMembers(householdId: String): Flow<List<Member>> = firestore.instance
        .flatMapLatest { db ->
            db.collection("${householdPath(householdId)}/members").snapshotFlow().retryAfterOwnWrites(db)
        }
        .map { snapshot ->
            snapshot.documents
                .mapEach { it.toMember() }
                .sortedForDisplay()
        }
        .distinctUntilChanged()

    override fun observeJoinRequests(householdId: String): Flow<List<JoinRequest>> = firestore.instance
        .flatMapLatest { db ->
            db.collection("${householdPath(householdId)}/joinRequests").snapshotFlow().retryAfterOwnWrites(db)
        }
        .map { snapshot -> snapshot.documents.mapEach { it.toJoinRequest() }.sortedBy { it.requestedAt } }
        .distinctUntilChanged()

    override fun observeOwnJoinRequest(householdId: String, uid: String): Flow<JoinRequest?> = firestore.instance
        .flatMapLatest { db -> db.document(requestPath(householdId, uid)).snapshotFlow(MetadataChanges.INCLUDE) }
        .transform { snapshot ->
            when {
                snapshot.exists() -> emit(snapshot.toJoinRequest())
                !snapshot.metadata.isFromCache -> emit(null)
            }
        }
        .distinctUntilChanged()

    override suspend fun createHousehold(uid: String, displayName: String, name: String, inviteCode: String): String {
        val db = firestore.current
        val household = db.collection("households").document()
        val defaultList = household.collection("groceryLists").document()
        db.batch()
            .set(
                household,
                mapOf(
                    "name" to name.trim(),
                    "ownerUid" to uid,
                    "inviteCode" to inviteCode,
                    "schemaVersion" to SCHEMA_VERSION,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .set(
                db.document(memberPath(household.id, uid)),
                mapOf("role" to ROLE_OWNER, "displayName" to displayName, "joinedAt" to FieldValue.serverTimestamp()),
            )
            .set(db.document(codePath(inviteCode)), codeDoc(household.id, name.trim(), uid, displayName))
            .set(
                defaultList,
                mapOf(
                    "name" to HouseholdRules.DEFAULT_GROCERY_LIST_NAME,
                    "isDefault" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .update(db.document(UserFields.path(uid)), profilePointer(household.id))
            .commitQueued()
        return household.id
    }

    override suspend fun findInviteCode(code: String): InviteCode? {
        val snapshot = firestore.current.document(codePath(code)).get(Source.SERVER).awaitMapped()
        return if (snapshot.exists()) snapshot.toInviteCode() else null
    }

    override suspend fun requestToJoin(uid: String, displayName: String, invite: InviteCode, email: String?) {
        val db = firestore.current
        val pending = PendingJoin(invite.householdId, invite.householdName, invite.code)
        // After v1: the owner sees who is asking, not only the name they typed. The rules check it.
        val masked = EmailMask.mask(email)
        suspend fun send(emailMasked: String?) {
            val request = buildMap {
                put("displayName", displayName)
                put("joinCode", invite.code)
                put("status", STATUS_PENDING)
                put("requestedAt", FieldValue.serverTimestamp())
                emailMasked?.let { put(EMAIL_MASKED, it) }
            }
            // Must reach the server: the rules check the code there, and a rejection must be shown now.
            db.batch()
                .set(db.document(requestPath(invite.householdId, uid)), request)
                .update(
                    db.document(UserFields.path(uid)),
                    mapOf(
                        UserFields.PENDING_JOIN to UserFields.pendingJoin(pending),
                        UserFields.UPDATED_AT to FieldValue.serverTimestamp(),
                    ),
                )
                .commitConfirmed()
        }
        try {
            send(masked)
        } catch (e: AppError.PermissionDenied) {
            // Rules from before the field refuse it: send the request without it (the same refusal for any other
            // reason, such as a paused code, comes back again).
            if (masked == null) throw e
            send(null)
        }
    }

    override suspend fun completeJoin(uid: String, displayName: String, pending: PendingJoin) {
        val db = firestore.current
        val hid = pending.householdId
        db.batch()
            .update(db.document(UserFields.path(uid)), profilePointer(hid))
            .delete(db.document(requestPath(hid, uid)))
            // member_joined (DESIGN 5.6), written by the new member: the owner's approval already made them a member.
            .set(
                db.collection("households/$hid/activity").document(),
                mapOf(
                    "type" to "member_joined",
                    "actorUid" to uid,
                    "actorName" to displayName,
                    "params" to emptyMap<String, Any>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            .commitQueued()
    }

    override suspend fun abandonJoin(uid: String, pending: PendingJoin) {
        val db = firestore.current
        db.batch()
            .delete(db.document(requestPath(pending.householdId, uid)))
            .update(
                db.document(UserFields.path(uid)),
                mapOf(UserFields.PENDING_JOIN to null, UserFields.UPDATED_AT to FieldValue.serverTimestamp()),
            )
            .commitQueued()
    }

    override suspend fun approve(householdId: String, request: JoinRequest) {
        val db = firestore.current
        db.batch()
            .update(db.document(requestPath(householdId, request.uid)), "status", STATUS_APPROVED)
            .set(
                db.document(memberPath(householdId, request.uid)),
                mapOf(
                    "role" to ROLE_MEMBER,
                    "displayName" to request.displayName,
                    "joinedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .commitQueued()
    }

    override suspend fun decline(householdId: String, requesterUid: String) {
        val db = firestore.current
        db.batch().update(db.document(requestPath(householdId, requesterUid)), "status", STATUS_DECLINED).commitQueued()
    }

    override suspend fun rename(household: Household, newName: String) {
        val db = firestore.current
        db.batch()
            .update(
                db.document(householdPath(household.id)),
                mapOf("name" to newName.trim(), "updatedAt" to FieldValue.serverTimestamp()),
            )
            .update(db.document(codePath(household.inviteCode)), "householdName", newName.trim())
            .commitQueued()
    }

    override suspend fun setCustomLocations(householdId: String, locations: List<String>) {
        val clean = HouseholdRules.sanitizeCustomLocations(locations)
        val db = firestore.current
        db.batch()
            .update(
                db.document(householdPath(householdId)),
                mapOf("customLocations" to clean, "updatedAt" to FieldValue.serverTimestamp()),
            )
            .commitQueued()
    }

    override suspend fun setAtStore(householdId: String, uid: String, listId: String?) {
        val visit = listId?.let { mapOf("listId" to it, "since" to FieldValue.serverTimestamp()) }
        firestore.current.document(memberPath(householdId, uid)).update(AT_STORE, visit).awaitMapped()
    }

    override suspend fun regenerateInviteCode(household: Household, uid: String, newCode: String, ownerName: String?) {
        val db = firestore.current
        db.batch().replaceCode(db, household, uid, newCode, ownerName).commitQueued()
    }

    override suspend fun removeMember(
        household: Household,
        memberUid: String,
        ownerUid: String,
        newCode: String,
        ownerName: String?,
    ) {
        val db = firestore.current
        db.batch()
            .delete(db.document(memberPath(household.id, memberUid)))
            .replaceCode(db, household, ownerUid, newCode, ownerName)
            .commitQueued()
    }

    /** Writes [newCode] for the household and deletes its current code (New code, and Remove member after S5). */
    private fun WriteBatch.replaceCode(
        db: FirebaseFirestore,
        household: Household,
        uid: String,
        newCode: String,
        ownerName: String? = null,
    ) = set(db.document(codePath(newCode)), codeDoc(household.id, household.name, uid, ownerName))
        .update(
            db.document(householdPath(household.id)),
            mapOf("inviteCode" to newCode, "updatedAt" to FieldValue.serverTimestamp()),
        )
        .delete(db.document(codePath(household.inviteCode)))

    override suspend fun transferOwnership(householdId: String, fromUid: String, toUid: String) {
        val db = firestore.current
        db.batch()
            .update(
                db.document(householdPath(householdId)),
                mapOf("ownerUid" to toUid, "updatedAt" to FieldValue.serverTimestamp()),
            )
            .update(db.document(memberPath(householdId, toUid)), "role", ROLE_OWNER)
            .update(db.document(memberPath(householdId, fromUid)), "role", ROLE_MEMBER)
            .commitConfirmed()
    }

    override suspend fun leave(householdId: String, uid: String) {
        val db = firestore.current
        db.batch()
            .delete(db.document(memberPath(householdId, uid)))
            .update(db.document(UserFields.path(uid)), profilePointer(null))
            .commitConfirmed()
    }

    override suspend fun deleteHousehold(household: Household, uid: String) {
        val db = firestore.current
        val refs = subcollectionDocuments(db, household.id)
            .filterNot { it.path == memberPath(household.id, uid) }
        refs.chunked(BATCH_LIMIT).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach(batch::delete)
            batch.commitConfirmed()
        }
        db.batch()
            .delete(db.document(codePath(household.inviteCode)))
            .delete(db.document(memberPath(household.id, uid)))
            .delete(db.document(householdPath(household.id)))
            .update(db.document(UserFields.path(uid)), profilePointer(null))
            .commitConfirmed()
    }

    override suspend fun resetData(householdId: String, actor: Actor): ResetOutcome {
        val db = firestore.current
        val base = householdPath(householdId)
        suspend fun live(path: String) = db.collection(path).get(Source.SERVER).awaitMapped().documents
            .filterNot { with(Tombstones) { it.isTombstone() } }
        val ops = mutableListOf<(WriteBatch) -> Unit>()
        val tombstone = Tombstones.fields(actor)
        // Tombstones, not deletes: other phones read only what changed (DESIGN 9.8) and must see these go.
        for (name in listOf("products", "stock", "recipes", "meals")) {
            live("$base/$name").forEach { doc -> ops += { it.set(doc.reference, tombstone, SetOptions.merge()) } }
        }
        val lists = db.collection("$base/groceryLists").get(Source.SERVER).awaitMapped().documents
        for (list in lists) {
            val items = list.reference.collection("items").get(Source.SERVER).awaitMapped().documents
            if (list.boolean("isDefault") == true) {
                items.filterNot { with(Tombstones) { it.isTombstone() } }
                    .forEach { doc -> ops += { it.set(doc.reference, tombstone, SetOptions.merge()) } }
                ops += {
                    it.update(
                        list.reference,
                        mapOf(
                            "name" to HouseholdRules.DEFAULT_GROCERY_LIST_NAME,
                            "aisleOrder" to emptyList<String>(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            } else {
                // Nothing listens to a deleted list's items, so they go for real.
                items.forEach { doc -> ops += { it.delete(doc.reference) } }
                ops += { it.delete(list.reference) }
            }
        }
        for (name in listOf("activity", "stats", "mealTemplates")) {
            db.collection("$base/$name").get(Source.SERVER).awaitMapped().documents
                .forEach { doc -> ops += { it.delete(doc.reference) } }
        }
        // Last, so Recent activity everywhere starts from here (older events cached on a phone are hidden).
        ops += {
            it.set(
                db.collection("$base/activity").document(),
                mapOf(
                    "type" to ActivityType.HouseholdReset.wire,
                    "actorUid" to actor.uid,
                    "actorName" to actor.name,
                    "params" to emptyMap<String, Any>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
        }
        // A chunk that times out is still queued: queue the rest after it rather than stop half done (SYNC-08).
        var queued = false
        ops.chunked(BATCH_LIMIT).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { op -> op(batch) }
            if (queued) {
                LateRefusals.watch(batch.commit())
            } else {
                try {
                    batch.commitConfirmed()
                } catch (e: AppError.Offline) {
                    queued = true
                }
            }
        }
        return if (queued) ResetOutcome.FinishesWhenOnline else ResetOutcome.Cleared
    }

    /** Every document under the household, deepest first, read from the server so nothing is missed. */
    private suspend fun subcollectionDocuments(db: FirebaseFirestore, householdId: String): List<DocumentReference> {
        val base = householdPath(householdId)
        val result = mutableListOf<DocumentReference>()
        val lists = db.collection("$base/groceryLists").get(Source.SERVER).awaitMapped().documents
        lists.forEach { list ->
            result += list.reference.collection("items").get(Source.SERVER).awaitMapped().documents.map { it.reference }
        }
        result += lists.map { it.reference }
        for (name in FLAT_SUBCOLLECTIONS) {
            result += db.collection("$base/$name").get(Source.SERVER).awaitMapped().documents.map { it.reference }
        }
        return result
    }

    private fun profilePointer(householdId: String?) = mapOf(
        UserFields.HOUSEHOLD_ID to householdId,
        UserFields.PENDING_JOIN to null,
        UserFields.UPDATED_AT to FieldValue.serverTimestamp(),
    )

    /**
     * `active` is always true (after v1, R12 removed Pause joining): builds before it still refuse a code without it.
     * Nothing reads it any more.
     */
    private fun codeDoc(householdId: String, householdName: String, uid: String, ownerName: String? = null) = buildMap {
        put("householdId", householdId)
        put("householdName", householdName)
        ownerName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("ownerName", it.capTo(ReadCaps.PERSON)) }
        put("active", true)
        put("createdBy", uid)
        put("createdAt", FieldValue.serverTimestamp())
    }

    internal companion object {
        const val SCHEMA_VERSION = 1
        const val ROLE_OWNER = "owner"
        const val ROLE_MEMBER = "member"
        const val STATUS_PENDING = "pending"
        const val STATUS_APPROVED = "approved"
        const val STATUS_DECLINED = "declined"
        const val EMAIL_MASKED = "emailMasked"
        const val AT_STORE = "atStore"

        /** DESIGN 8.5: chunk batched writes at 400 operations. */
        const val BATCH_LIMIT = 400

        /** Members go last so the owner keeps access while the rest is deleted. */
        val FLAT_SUBCOLLECTIONS = listOf(
            "products", "stock", "recipes", "meals", "mealTemplates", "activity", "stats", "joinRequests", "members",
        )

        fun householdPath(hid: String) = "households/$hid"

        fun memberPath(hid: String, uid: String) = "households/$hid/members/$uid"

        fun requestPath(hid: String, uid: String) = "households/$hid/joinRequests/$uid"

        fun codePath(code: String) = "inviteCodes/$code"

        fun DocumentSnapshot.role() = if (string("role") == ROLE_OWNER) Role.Owner else Role.Member

        fun DocumentSnapshot.toMember() = Member(
            id,
            string("displayName").orEmpty().capTo(ReadCaps.PERSON),
            role(),
            instant("joinedAt", estimate = false),
            storeVisit(),
        )

        /** Null when at no store, or when a part is missing or of another type. */
        private fun DocumentSnapshot.storeVisit(): StoreVisit? {
            // The estimate: this phone's own visit shows at once, before the server has set its time.
            val visit = get(AT_STORE, ServerTimestampBehavior.ESTIMATE) as? Map<*, *> ?: return null
            val listId = (visit["listId"] as? String)?.takeIf { it.isNotEmpty() } ?: return null
            val since = (visit["since"] as? Timestamp)?.toInstant() ?: return null
            return StoreVisit(listId, since)
        }

        fun DocumentSnapshot.toHousehold() = Household(
            id = id,
            name = string("name").orEmpty().capTo(ReadCaps.LIST_NAME),
            ownerUid = string("ownerUid").orEmpty(),
            inviteCode = string("inviteCode").orEmpty(),
            customLocations = HouseholdRules.sanitizeCustomLocations(strings("customLocations")),
            createdAt = instant("createdAt"),
        )

        fun DocumentSnapshot.toInviteCode() = InviteCode(
            code = id,
            householdId = string("householdId").orEmpty(),
            householdName = string("householdName").orEmpty().capTo(ReadCaps.LIST_NAME),
            ownerName = string("ownerName")?.takeIf { it.isNotBlank() }?.capTo(ReadCaps.PERSON),
        )

        fun DocumentSnapshot.toJoinRequest(): JoinRequest? {
            val status = when (string("status")) {
                STATUS_PENDING -> JoinRequestStatus.Pending
                STATUS_APPROVED -> JoinRequestStatus.Approved
                STATUS_DECLINED -> JoinRequestStatus.Declined
                else -> return null
            }
            return JoinRequest(
                uid = id,
                displayName = string("displayName").orEmpty().capTo(ReadCaps.PERSON),
                code = string("joinCode").orEmpty(),
                status = status,
                requestedAt = instant("requestedAt", estimate = false),
                // Older builds don't write it; another type is ignored rather than failing the list.
                emailMasked = (get(EMAIL_MASKED) as? String)?.capTo(ReadCaps.PERSON * 3),
            )
        }
    }
}

/**
 * The phone's copy of household data: Firestore's cache, the sync log that names its collections, and the browser
 * data and photos kept from using the app ([DeviceCaches]).
 */
class FirestoreLocalData @Inject constructor(
    private val firestore: FirestoreProvider,
    private val syncLog: SyncLog,
    private val caches: DeviceCaches,
) : LocalData {
    override suspend fun clear() {
        try {
            firestore.clearLocalData()
        } finally {
            syncLog.clear()
            caches.clear()
        }
    }

    override suspend fun flushPendingWrites(): Boolean = firestore.flushPendingWrites()
}
