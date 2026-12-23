package com.parcha.spoilnot.feature.grocery.domain

import java.time.Duration
import kotlinx.coroutines.flow.Flow

/** Whether this phone lets the app see where it is, exactly enough for store mode. */
enum class LocationAccess {
    Precise,

    /** Only the approximate location is allowed: it can be a kilometer off. */
    Approximate,
    NoPermission,

    /** Allowed, but the phone's own location switch is off. */
    PhoneOff,
}

/** The phone's location, which stays on the phone. Used only while the app is on screen (DESIGN 20.15). */
interface StoreLocationSource {
    /** The access now, and again when the phone's location switch changes. Reads no location. */
    fun access(): Flow<LocationAccess>

    /** The newest position the phone already knows, if it has one. */
    suspend fun lastKnown(): LocationFix?

    /** A position now and then about [every] so often, also while the phone stands still, until collection stops. */
    fun fixes(every: Duration): Flow<LocationFix>
}
