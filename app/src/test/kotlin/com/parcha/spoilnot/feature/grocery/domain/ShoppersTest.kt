package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.household.domain.StoreVisit
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** DESIGN 20.16: who the household sees at which store. */
class ShoppersTest {
    private val now = Instant.parse("2026-12-23T15:00:00Z")
    private val market = GroceryList(
        "g",
        "Groceries",
        isDefault = true,
        storeLocation = StoreLocation(name = "Corner Market", lat = 1.0, lng = 1.0),
    )
    private val costco = GroceryList("c", "Costco", isDefault = false)
    private val lists = listOf(market, costco)

    private fun member(name: String, listId: String? = null, ago: Duration = Duration.ofMinutes(5)) = Member(
        name.lowercase(),
        name,
        Role.Member,
        null,
        listId?.let { StoreVisit(it, now.minus(ago)) },
    )

    private fun at(vararg members: Member, stay: StoreStay? = null, lists: List<GroceryList> = this.lists) =
        Shoppers.at(members.toList(), lists, "sam", stay, now)

    private fun List<StoreVisitors>.told() = map { Triple(it.storeName, it.you, it.others) }

    @Test
    fun `nobody at a store`() = assertTrue(at(member("Sam"), member("Jordan")).isEmpty())

    @Test
    fun `everyone at one store is one row, by name`() {
        val names = listOf("Taylor", "alex", "Jordan", "Robin", "Casey")
        for (count in 1..names.size) {
            val here = names.take(count)
            assertEquals(
                listOf(Triple("Costco", false, here.sortedBy { it.lowercase() })),
                at(*here.map { member(it, "c") }.toTypedArray()).told(),
            )
        }
    }

    @Test
    fun `your store is first, then by the store's name`() {
        val stay = StoreStay("g", "Corner Market", now, now)
        val bakery = GroceryList("b", "Bakery", isDefault = false)
        val rows = at(
            member("Jordan", "c"),
            member("Taylor", "b"),
            stay = stay,
            lists = lists + bakery,
        )
        assertEquals(
            listOf(
                Triple("Corner Market", true, emptyList()),
                Triple("Bakery", false, listOf("Taylor")),
                Triple("Costco", false, listOf("Jordan")),
            ),
            rows.told(),
        )
    }

    @Test
    fun `you with someone else are one row`() {
        val rows = at(member("Jordan", "g"), stay = StoreStay("g", "Corner Market", now, now))
        assertEquals(listOf(Triple("Corner Market", true, listOf("Jordan"))), rows.told())
    }

    /** What the household was told about you may be old; this phone knows better. */
    @Test
    fun `your own visit in the data is left out`() = assertTrue(at(member("Sam", "c")).isEmpty())

    @Test
    fun `a visit counts for 2 hours`() {
        assertEquals(1, at(member("Jordan", "c", Duration.ofMinutes(119))).size)
        assertTrue(at(member("Jordan", "c", Duration.ofMinutes(121))).isEmpty())
    }

    @Test
    fun `a deleted list's visit is left out`() = assertTrue(at(member("Jordan", "gone")).isEmpty())
}
