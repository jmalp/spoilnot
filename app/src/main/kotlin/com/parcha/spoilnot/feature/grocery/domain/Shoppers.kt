package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.household.domain.Member
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** Who is at the store of the list [listId] now. */
data class StoreVisitors(
    val listId: String,
    val storeName: String,
    val you: Boolean,
    /** The other members' names, in order. */
    val others: List<String>,
)

/** Who in the household is shopping where (DESIGN 20.16). */
object Shoppers {
    /** A phone looks at its location only while the app is open, so an older visit is probably over. */
    val HIDE_AFTER: Duration = Duration.ofHours(2)

    /** One entry per store, yours first. Your own comes from [stay], this phone's store mode, not from the data. */
    fun at(
        members: List<Member>,
        lists: List<GroceryList>,
        myUid: String,
        stay: StoreStay?,
        now: Instant,
    ): List<StoreVisitors> {
        val others = members
            .filter { it.uid != myUid }
            .mapNotNull { member -> member.atStore?.let { member.displayName to it } }
            .filter { (_, visit) -> Duration.between(visit.since, now) < HIDE_AFTER }
            .groupBy({ (_, visit) -> visit.listId }, { (name, _) -> name })
        return lists.mapNotNull { list ->
            val you = stay?.listId == list.id
            val names = others[list.id].orEmpty().sortedBy { it.lowercase() }
            if (!you && names.isEmpty()) return@mapNotNull null
            StoreVisitors(list.id, list.storeLocation?.nameOr(list.name) ?: list.name, you, names)
        }.sortedWith(compareBy({ !it.you }, { it.storeName.lowercase() }))
    }

    /** [at], kept current: a visit also ends by getting old. */
    fun watch(
        members: Flow<List<Member>>,
        lists: Flow<List<GroceryList>>,
        myUid: String,
        stay: Flow<StoreStay?>,
        clock: Clock,
    ): Flow<List<StoreVisitors>> {
        val minutes = flow {
            while (true) {
                emit(clock.instant())
                delay(60_000)
            }
        }
        // The time is read again for each change: a visit written a moment ago is newer than the last minute.
        return combine(members, lists, stay, minutes) { m, l, s, _ -> at(m, l, myUid, s, clock.instant()) }
            .distinctUntilChanged()
    }
}
