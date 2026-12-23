package com.parcha.spoilnot.feature.grocery.domain

import java.time.Duration
import java.time.Instant

/** Where the phone was at [at], and how sure it is. Never written anywhere or sent (DESIGN 20.16). */
data class LocationFix(val lat: Double, val lng: Double, val accuracyMeters: Double, val at: Instant)

/** A list whose store can start store mode. [toBuy] is only asked for when two stores share a place. */
data class StorePlace(
    val listId: String,
    val name: String,
    val location: StoreLocation,
    val isDefault: Boolean = false,
    val isOpen: Boolean = false,
    val toBuy: Int = 0,
) {
    companion object {
        /** The lists with a store whose switch is on. */
        fun of(lists: List<GroceryList>, openListId: String? = null): List<StorePlace> = lists.mapNotNull { list ->
            list.storeLocation?.takeIf { it.autoInStore }?.let {
                StorePlace(list.id, it.nameOr(list.name), it, list.isDefault, list.id == openListId)
            }
        }
    }
}

/** Being at the store of [listId]; [seenAt] is the last good fix that said so. */
data class StoreStay(val listId: String, val storeName: String, val enteredAt: Instant, val seenAt: Instant)

/**
 * Store mode as this phone knows it (DESIGN 20.15). [stay] is kept while the app is closed, so the next open can say
 * "You left"; [current] is the one to show.
 */
data class StoreModeState(
    val stay: StoreStay? = null,
    /** The app was opened so long after [stay] that only a new fix can say whether it still holds. */
    val doubted: Boolean = false,
    /** Set when the app opens, until a fix taken since then has been judged: one fix is enough then. */
    val openedAt: Instant? = null,
    /** The store the good fixes in a row have been inside of, and the first of them. */
    val insideId: String? = null,
    val insideSince: Instant? = null,
    /** The first of the good fixes in a row that were clearly outside of [stay]'s store. */
    val outsideSince: Instant? = null,
) {
    val current: StoreStay? get() = stay.takeIf { !doubted }
}

sealed interface StoreModeEvent {
    val listId: String
    val storeName: String

    data class Arrived(override val listId: String, override val storeName: String) : StoreModeEvent

    data class Left(override val listId: String, override val storeName: String) : StoreModeEvent
}

data class StoreModeStep(val state: StoreModeState, val events: List<StoreModeEvent> = emptyList())

/** When store mode starts and ends (DESIGN 20.15): by the phone's location only. */
object StoreModeRules {
    val MAX_FIX_AGE: Duration = Duration.ofMinutes(2)

    /** Away for less than this, coming back to the app changes nothing. */
    val SAME_VISIT_GAP: Duration = Duration.ofMinutes(5)

    /** How often the app asks where the phone is while it is on screen. */
    val CHECK_EVERY: Duration = Duration.ofSeconds(30)

    /** Two fixes [CHECK_EVERY] apart enter; the phone may deliver the second one a little early. */
    private val ENTER_GAP: Duration = Duration.ofSeconds(27)

    /** Others stop seeing a visit after this long, and so does this phone until a fix confirms it. */
    val DOUBT_AFTER: Duration = Duration.ofHours(2)
    val TELL_LEFT_WITHIN: Duration = Duration.ofHours(12)
    const val MIN_ACCURACY_METERS = 100.0
    const val LEAVE_MARGIN_METERS = 50.0

    /** Two lists' stores closer than this are the same place, saved twice. */
    const val SAME_PLACE_METERS = 50.0

    /** The app opened: a cold start, or back after [SAME_VISIT_GAP] or more. */
    fun opened(state: StoreModeState, now: Instant): StoreModeState = StoreModeState(
        stay = state.stay,
        doubted = state.stay != null && Duration.between(state.stay.seenAt, now) >= DOUBT_AFTER,
        openedAt = now,
    )

    /** Judges one [fix] against the stores in [places]. */
    fun next(state: StoreModeState, fix: LocationFix, places: List<StorePlace>, now: Instant): StoreModeStep {
        val step = withPlaces(state, places)
        val before = step.state
        if (Duration.between(fix.at, now) > MAX_FIX_AGE) return step
        val stay = before.stay
        val here = stay?.let { s -> places.first { it.listId == s.listId } }
        if (here != null && !fix.isGoodFor(here)) return step
        // A last known fix from before the app opened can start store mode, but doesn't use up the first look.
        val firstLook = before.openedAt != null
        val openedAt = before.openedAt?.takeIf { fix.at.isBefore(it) }

        if (here != null) {
            val distance = fix.distanceTo(here)
            if (distance <= here.location.radiusMeters) {
                val again = before.doubted
                val seen = if (again) stay.copy(enteredAt = fix.at, seenAt = fix.at) else stay.copy(seenAt = fix.at)
                return StoreModeStep(
                    StoreModeState(stay = seen, openedAt = openedAt),
                    if (again) listOf(StoreModeEvent.Arrived(stay.listId, stay.storeName)) else emptyList(),
                )
            }
            if (distance <= here.location.radiusMeters + LEAVE_MARGIN_METERS) {
                return StoreModeStep(before.copy(openedAt = openedAt, outsideSince = null))
            }
            val inside = before.insideWith(fix, places)
            // The second of two different fixes, or the first one taken since the app opened.
            val secondFix = before.outsideSince != null && fix.at.isAfter(before.outsideSince)
            val sinceOpen = firstLook && openedAt == null
            if (!secondFix && !sinceOpen) {
                return StoreModeStep(inside.copy(outsideSince = before.outsideSince ?: fix.at))
            }
            val left = if (Duration.between(stay.seenAt, now) <= TELL_LEFT_WITHIN) {
                listOf(StoreModeEvent.Left(stay.listId, stay.storeName))
            } else {
                emptyList()
            }
            val away = inside.copy(stay = null, doubted = false, outsideSince = null)
            val next = enterOr(away, fix, places, firstLook, openedAt)
            return next.copy(events = left + next.events)
        }
        return enterOr(before.insideWith(fix, places), fix, places, firstLook, openedAt)
    }

    /**
     * The stores changed, or a switch: ends store mode at once when its store can't start it any more, without a
     * message. A store that was renamed keeps its stay under the new name.
     */
    fun withPlaces(state: StoreModeState, places: List<StorePlace>): StoreModeStep {
        val stay = state.stay ?: return StoreModeStep(state)
        val place = places.firstOrNull { it.listId == stay.listId }
        return StoreModeStep(
            when {
                place == null -> StoreModeState(openedAt = state.openedAt)
                place.name != stay.storeName -> state.copy(stay = stay.copy(storeName = place.name))
                else -> state
            },
        )
    }

    /** A tap on the arrival notification counts as a good fix inside; a real one can still end it. */
    fun arrivedByNotification(
        state: StoreModeState,
        listId: String,
        places: List<StorePlace>,
        now: Instant,
    ): StoreModeStep {
        val place = places.firstOrNull { it.listId == listId } ?: return StoreModeStep(state)
        if (state.current?.listId == listId) return StoreModeStep(state)
        return entered(place, now, state.openedAt)
    }

    /** The store [fix] is in: the nearest, and of those at the same place the one most likely wanted. */
    fun storeAt(fix: LocationFix, places: List<StorePlace>): StorePlace? = rivalsAt(fix, places)
        .sortedWith(
            compareByDescending<StorePlace> { it.toBuy > 0 }.thenByDescending { it.isOpen }
                .thenByDescending { it.isDefault },
        )
        .firstOrNull()

    /** The nearest store [fix] is in and the others at the same place, nearest first. */
    fun rivalsAt(fix: LocationFix, places: List<StorePlace>): List<StorePlace> {
        val inside = places.filter { fix.isGoodFor(it) && fix.distanceTo(it) <= it.location.radiusMeters }
            .sortedBy { fix.distanceTo(it) }
        val nearest = inside.firstOrNull() ?: return emptyList()
        return inside.filter { nearest.distanceTo(it) <= SAME_PLACE_METERS }
    }

    private fun enterOr(
        state: StoreModeState,
        fix: LocationFix,
        places: List<StorePlace>,
        firstLook: Boolean,
        openedAt: Instant?,
    ): StoreModeStep {
        val place = places.firstOrNull { it.listId == state.insideId }
        val since = state.insideSince
        if (place == null || since == null) {
            // Too rough for every store says nothing: the first look is still to come.
            val judged = places.any { fix.isGoodFor(it) }
            return StoreModeStep(state.copy(openedAt = if (judged) openedAt else state.openedAt))
        }
        val stayed = Duration.between(since, fix.at) >= ENTER_GAP
        return if (firstLook || stayed) entered(place, fix.at, openedAt) else StoreModeStep(state)
    }

    private fun entered(place: StorePlace, at: Instant, openedAt: Instant?) = StoreModeStep(
        StoreModeState(stay = StoreStay(place.listId, place.name, at, at), openedAt = openedAt),
        listOf(StoreModeEvent.Arrived(place.listId, place.name)),
    )

    /** Follows which store the good fixes in a row are inside of. */
    private fun StoreModeState.insideWith(fix: LocationFix, places: List<StorePlace>): StoreModeState {
        if (places.none { fix.isGoodFor(it) }) return this
        val place = storeAt(fix, places) ?: return copy(insideId = null, insideSince = null)
        // Another list at the same place is still the same place.
        val same = insideId != null && rivalsAt(fix, places).any { it.listId == insideId }
        return copy(insideId = place.listId, insideSince = if (same) insideSince else fix.at)
    }

    private fun LocationFix.isGoodFor(place: StorePlace) =
        accuracyMeters <= maxOf(MIN_ACCURACY_METERS, place.location.radiusMeters.toDouble())

    private fun LocationFix.distanceTo(place: StorePlace) =
        StoreGeofence.distanceMeters(lat, lng, place.location.lat, place.location.lng)

    private fun StorePlace.distanceTo(other: StorePlace) =
        StoreGeofence.distanceMeters(location.lat, location.lng, other.location.lat, other.location.lng)
}
