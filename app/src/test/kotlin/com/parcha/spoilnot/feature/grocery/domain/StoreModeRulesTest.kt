package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.grocery.domain.StoreModeEvent.Arrived
import com.parcha.spoilnot.feature.grocery.domain.StoreModeEvent.Left
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** DESIGN 20.15, the rules table. Fixes are given in meters north of the store and seconds since [start]. */
class StoreModeRulesTest {
    private val start = Instant.parse("2026-12-23T15:00:00Z")
    private val market = place("groceries", "Corner Market", isDefault = true)

    private fun at(seconds: Long): Instant = start.plusSeconds(seconds)

    private fun place(
        listId: String,
        name: String,
        north: Double = 0.0,
        radius: Int = 150,
        isDefault: Boolean = false,
        isOpen: Boolean = false,
        toBuy: Int = 0,
    ) = StorePlace(
        listId,
        name,
        StoreLocation(name = name, lat = latOf(north), lng = LNG, radiusMeters = radius),
        isDefault,
        isOpen,
        toBuy,
    )

    private fun fix(north: Double, seconds: Long, accuracy: Double = 20.0) =
        LocationFix(latOf(north), LNG, accuracy, at(seconds))

    /** Judges each fix at the moment it was taken and collects what happened. */
    private fun run(
        from: StoreModeState,
        vararg fixes: LocationFix,
        places: List<StorePlace> = listOf(market),
    ): StoreModeStep = fixes.fold(StoreModeStep(from)) { step, fix ->
        val next = StoreModeRules.next(step.state, fix, places, fix.at)
        StoreModeStep(next.state, step.events + next.events)
    }

    private val justOpened = StoreModeRules.opened(StoreModeState(), start)
    private val openAWhile = run(justOpened, fix(5_000.0, 1)).state
    private val shopping = run(justOpened, fix(0.0, 1)).state

    @Test
    fun `the first good fix after opening enters`() {
        val step = run(justOpened, fix(100.0, 2))
        assertEquals(listOf(Arrived("groceries", "Corner Market")), step.events)
        assertEquals("groceries", step.state.current?.listId)
    }

    @Test
    fun `while the app is open one fix doesn't enter, two 30 seconds apart do`() {
        assertNull(run(openAWhile, fix(0.0, 60)).state.current)
        assertNull(run(openAWhile, fix(0.0, 60), fix(0.0, 70)).state.current)
        // Driving past: inside, then outside, then inside again starts over.
        assertNull(run(openAWhile, fix(0.0, 60), fix(900.0, 80), fix(0.0, 100)).state.current)
        val step = run(openAWhile, fix(0.0, 60), fix(10.0, 90))
        assertEquals(listOf(Arrived("groceries", "Corner Market")), step.events)
    }

    @Test
    fun `the same fix twice is one fix`() {
        assertNull(run(openAWhile, fix(0.0, 60), fix(0.0, 60)).state.current)
        assertTrue(run(shopping, fix(900.0, 60), fix(900.0, 60)).events.isEmpty())
    }

    @Test
    fun `a last known fix counts up to 2 minutes old`() {
        val old = LocationFix(latOf(0.0), LNG, 20.0, start.minusSeconds(180))
        assertNull(StoreModeRules.next(justOpened, old, listOf(market), start).state.current)
        val recent = old.copy(at = start.minusSeconds(120))
        assertEquals("groceries", StoreModeRules.next(justOpened, recent, listOf(market), start).state.current?.listId)
    }

    /** On the way in, the last known fix is still from the street; the first one taken since then decides. */
    @Test
    fun `a last known fix outside doesn't use up the first look`() {
        val street = LocationFix(latOf(700.0), LNG, 20.0, start.minusSeconds(60))
        val step = StoreModeRules.next(justOpened, street, listOf(market), start)
        assertEquals("groceries", run(step.state, fix(0.0, 5)).state.current?.listId)
    }

    @Test
    fun `a fix rougher than 100 m, or the radius when that is larger, is ignored`() {
        val rough = run(justOpened, fix(0.0, 2, accuracy = 500.0))
        assertNull(rough.state.current)
        // It doesn't use up the first look either.
        assertEquals("groceries", run(rough.state, fix(0.0, 9)).state.current?.listId)
        assertNull(run(justOpened, fix(0.0, 2, 101.0), places = listOf(place("a", "A", radius = 50))).state.current)
        assertEquals(
            "a",
            run(justOpened, fix(0.0, 2, 240.0), places = listOf(place("a", "A", radius = 250))).state.current?.listId,
        )
        assertTrue(run(shopping, fix(900.0, 60, 500.0), fix(900.0, 90, 500.0)).events.isEmpty())
    }

    @Test
    fun `radius plus 40 m stays, plus 60 m twice in a row leaves`() {
        assertTrue(run(shopping, fix(190.0, 60), fix(190.0, 90), fix(190.0, 120)).events.isEmpty())
        assertTrue(run(shopping, fix(210.0, 60)).events.isEmpty())
        // The one in between counts as still there.
        assertTrue(run(shopping, fix(210.0, 60), fix(190.0, 90), fix(210.0, 120)).events.isEmpty())
        val step = run(shopping, fix(210.0, 60), fix(210.0, 90))
        assertEquals(listOf(Left("groceries", "Corner Market")), step.events)
        assertNull(step.state.stay)
    }

    @Test
    fun `the nearest store wins, also when both are in range`() {
        val far = place("far", "Far", north = 120.0)
        assertEquals("groceries", run(justOpened, fix(20.0, 2), places = listOf(far, market)).state.current?.listId)
        assertEquals("far", run(justOpened, fix(100.0, 2), places = listOf(market, far)).state.current?.listId)
    }

    @Test
    fun `at the same place it prefers things to buy, then the open list, then the default one`() {
        fun chosen(vararg places: StorePlace) =
            run(justOpened, fix(0.0, 2), places = places.toList()).state.current?.listId
        val default = place("default", "Mall", isDefault = true)
        val open = place("open", "Mall", north = 20.0, isOpen = true)
        val full = place("full", "Mall", north = 30.0, toBuy = 2)
        assertEquals("full", chosen(default, open, full))
        assertEquals("open", chosen(default, open))
        assertEquals("default", chosen(place("other", "Mall"), default))
    }

    @Test
    fun `a list with nothing to buy still enters`() {
        assertEquals(0, market.toBuy)
        assertEquals("groceries", shopping.current?.listId)
    }

    @Test
    fun `a store's switch turned off, or its list deleted, ends it at once without a message`() {
        val step = StoreModeRules.withPlaces(shopping, emptyList())
        assertNull(step.state.stay)
        assertTrue(step.events.isEmpty())
        // The switch decides which lists count.
        val off = GroceryList("g", "Groceries", true, storeLocation = market.location.copy(autoInStore = false))
        assertTrue(StorePlace.of(listOf(off, GroceryList("n", "No store", false))).isEmpty())
    }

    @Test
    fun `a store without a name is called by its list`() {
        val list = GroceryList("g", "Groceries", true, storeLocation = market.location.copy(name = ""))
        assertEquals("Groceries", StorePlace.of(listOf(list)).single().name)
    }

    @Test
    fun `from one store straight into the next says both`() {
        val next = place("bakery", "Bakery", north = 600.0)
        val step = run(shopping, fix(600.0, 60), fix(600.0, 90), places = listOf(market, next))
        assertEquals(listOf(Left("groceries", "Corner Market"), Arrived("bakery", "Bakery")), step.events)
        assertEquals("bakery", step.state.current?.listId)
    }

    @Test
    fun `opened again in the same store it goes on, without a second message`() {
        val again = StoreModeRules.opened(shopping, at(1_200))
        assertEquals("groceries", again.current?.listId)
        assertTrue(run(again, fix(0.0, 1_205)).events.isEmpty())
    }

    @Test
    fun `opened again somewhere else the first fix ends it`() {
        val step = run(StoreModeRules.opened(shopping, at(1_200)), fix(4_000.0, 1_205))
        assertEquals(listOf(Left("groceries", "Corner Market")), step.events)
    }

    @Test
    fun `after 2 hours it shows only once a fix confirms it`() {
        val later = StoreModeRules.opened(shopping, at(3 * HOUR))
        assertNull(later.current)
        val back = run(later, fix(0.0, 3 * HOUR + 5))
        assertEquals(listOf(Arrived("groceries", "Corner Market")), back.events)
        assertEquals(at(3 * HOUR + 5), back.state.current?.enteredAt)
    }

    @Test
    fun `you left is said within 12 hours, and once`() {
        val sameDay = run(StoreModeRules.opened(shopping, at(11 * HOUR)), fix(4_000.0, 11 * HOUR + 5))
        assertEquals(listOf(Left("groceries", "Corner Market")), sameDay.events)
        assertTrue(run(sameDay.state, fix(4_000.0, 11 * HOUR + 40), fix(4_000.0, 11 * HOUR + 70)).events.isEmpty())
        val nextDay = run(StoreModeRules.opened(shopping, at(13 * HOUR)), fix(4_000.0, 13 * HOUR + 5))
        assertTrue(nextDay.events.isEmpty())
        assertNull(nextDay.state.stay)
    }

    @Test
    fun `the arrival notification enters, and real fixes can still end it`() {
        val step = StoreModeRules.arrivedByNotification(justOpened, "groceries", listOf(market), start)
        assertEquals(listOf(Arrived("groceries", "Corner Market")), step.events)
        assertEquals(listOf(Left("groceries", "Corner Market")), run(step.state, fix(4_000.0, 5)).events)
        // Already there, or a list that no longer has a store: nothing.
        assertTrue(StoreModeRules.arrivedByNotification(shopping, "groceries", listOf(market), start).events.isEmpty())
        assertNull(StoreModeRules.arrivedByNotification(justOpened, "gone", listOf(market), start).state.stay)
    }

    private companion object {
        const val LNG = -122.4194
        const val HOUR = 3_600L

        /** A latitude [north] meters from the store. */
        fun latOf(north: Double) = 37.7749 + Math.toDegrees(north / 6_371_000.0)
    }
}
