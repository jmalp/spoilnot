package com.parcha.spoilnot.feature.household.domain

import java.time.Instant

enum class Role { Owner, Member }

data class Household(
    val id: String,
    val name: String,
    val ownerUid: String,
    val inviteCode: String,
    /** Up to [HouseholdRules.MAX_CUSTOM_LOCATIONS] household-defined storage places beyond Fridge/Freezer/Pantry/Other. */
    val customLocations: List<String> = emptyList(),
    /** When the household was made; Insights counts no streak from before it (DESIGN 5.7). */
    val createdAt: Instant? = null,
)

data class Member(
    val uid: String,
    val displayName: String,
    val role: Role,
    val joinedAt: Instant?,
    /** The store they are at, as their own phone last said; null when at none (DESIGN 20.16). */
    val atStore: StoreVisit? = null,
)

/** Someone at the store of [listId] since [since], the server's time. Never a position. */
data class StoreVisit(val listId: String, val since: Instant)

/** Sorts household members owner-first, then alphabetically by display name (tie-broken by uid). */
fun List<Member>.sortedForDisplay(): List<Member> = sortedWith(
    compareBy<Member> { if (it.role == Role.Owner) 0 else 1 }
        .thenBy { it.displayName.lowercase() }
        .thenBy { it.uid },
)

enum class JoinRequestStatus { Pending, Approved, Declined }

data class JoinRequest(
    val uid: String,
    val displayName: String,
    val code: String,
    val status: JoinRequestStatus,
    val requestedAt: Instant?,
    /** The requester's sign-in address, masked ("ro***@example.com"); null from builds before it was written. */
    val emailMasked: String? = null,
)

/** inviteCodes/{code}: what a person sees after typing a code. */
data class InviteCode(
    val code: String,
    val householdId: String,
    val householdName: String,
    val ownerName: String? = null,
)

/** The current user's own membership document, as watched by the membership watcher (DESIGN 9.1). */
sealed interface Membership {
    data class Active(val role: Role) : Membership

    /** Confirmed by the server: removed, left, or the household was deleted. */
    data object Gone : Membership
}

object HouseholdRules {
    const val MAX_NAME_LENGTH = 60
    const val MAX_CUSTOM_LOCATIONS = 6
    const val MAX_CUSTOM_LOCATION_LENGTH = 30

    /** Stored in English in v1 (DESIGN 2: strings externalized, English only). */
    const val DEFAULT_GROCERY_LIST_NAME = "Groceries"

    private val BUILTIN_LOCATION_NAMES = setOf("fridge", "freezer", "pantry", "other")

    fun isNameValid(name: String): Boolean = name.isNotBlank() && name.trim().length <= MAX_NAME_LENGTH

    /** Trims, caps length, drops built-in names and case-insensitive duplicates, and caps at [MAX_CUSTOM_LOCATIONS]. */
    fun sanitizeCustomLocations(raw: List<String>): List<String> {
        val seen = HashSet<String>(BUILTIN_LOCATION_NAMES)
        val out = ArrayList<String>(MAX_CUSTOM_LOCATIONS)
        for (item in raw) {
            val clean = item.trim().take(MAX_CUSTOM_LOCATION_LENGTH)
            if (clean.isEmpty()) continue
            if (seen.add(clean.lowercase())) {
                out += clean
                if (out.size == MAX_CUSTOM_LOCATIONS) break
            }
        }
        return out
    }

    enum class LocationCheck { Ok, Blank, TooLong, Duplicate, LimitReached }

    fun checkNewLocation(existing: List<String>, candidate: String): LocationCheck {
        val clean = candidate.trim()
        if (clean.isEmpty()) return LocationCheck.Blank
        if (clean.length > MAX_CUSTOM_LOCATION_LENGTH) return LocationCheck.TooLong
        if (existing.size >= MAX_CUSTOM_LOCATIONS) return LocationCheck.LimitReached
        val key = clean.lowercase()
        if (key in BUILTIN_LOCATION_NAMES || existing.any { it.trim().lowercase() == key }) {
            return LocationCheck.Duplicate
        }
        return LocationCheck.Ok
    }
}

/**
 * The requester's email as the owner sees it on a join request (after v1): the first two characters of the name
 * part (one when it has two or fewer), three stars, and the domain, as in "ro***@example.com". The rules compute the
 * same from the sign-in's address, so a request can't show someone else's. Null for an address the rules might count
 * differently (not one @, or a name starting with characters outside ASCII): the request is then sent without it.
 */
object EmailMask {
    fun mask(email: String?): String? {
        if (email == null) return null
        val at = email.indexOf('@')
        if (at <= 0 || at != email.lastIndexOf('@') || at == email.length - 1) return null
        val local = email.substring(0, at)
        val kept = local.take(if (local.length > 2) 2 else 1)
        if (kept.any { it.code !in 0x21..0x7E }) return null
        return kept + "***" + email.substring(at)
    }
}
