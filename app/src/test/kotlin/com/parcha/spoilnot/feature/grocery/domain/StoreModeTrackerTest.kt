package com.parcha.spoilnot.feature.grocery.domain

import com.parcha.spoilnot.feature.auth.domain.AuthUser
import com.parcha.spoilnot.feature.auth.domain.UserProfile
import com.parcha.spoilnot.feature.grocery.domain.StoreModeEvent.Arrived
import com.parcha.spoilnot.feature.grocery.domain.StoreModeEvent.Left
import com.parcha.spoilnot.feature.household.domain.FakeAuth
import com.parcha.spoilnot.feature.household.domain.FakeDevices
import com.parcha.spoilnot.feature.household.domain.FakeHouseholds
import com.parcha.spoilnot.feature.household.domain.FakeLocalData
import com.parcha.spoilnot.feature.household.domain.FakeUsers
import com.parcha.spoilnot.feature.household.domain.Membership
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.household.domain.SessionManager
import io.mockk.every
import io.mockk.mockk
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** DESIGN 20.15: when the phone is asked where it is, and what the shell is told. */
@OptIn(ExperimentalCoroutinesApi::class)
class StoreModeTrackerTest {
    private val store = StoreLocation(name = "Corner Market", lat = 37.7749, lng = -122.4194, radiusMeters = 150)
    private val groceries = GroceryList("g", "Groceries", isDefault = true, storeLocation = store)
    private val away = store.lat + 0.1

    private inner class Fixture(val test: TestScope, memory: StoreMemory? = null) {
        val start: Instant = Instant.parse("2026-12-23T15:00:00Z")
        val clock = object : Clock() {
            override fun instant(): Instant = start.plusMillis(test.currentTime)
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = this
        }
        val lists = MutableStateFlow(listOf(groceries))
        val phone = FakePhone()
        val settings = FakeSettings(memory)
        val users = FakeUsers().apply { put(UserProfile("sam", "Sam", "h1", null)) }
        val households = FakeHouseholds(users).apply {
            membership("h1", "sam").value = Membership.Active(Role.Owner)
        }
        val auth = FakeAuth(mutableListOf()).apply { user.value = AuthUser("sam", "sam@example.com", "Sam") }
        val scope = test.backgroundScope
        val session = SessionManager(
            auth,
            users,
            households,
            FakeLocalData(mutableListOf()),
            FakeDevices(mutableListOf()),
            scope,
        )
        val grocery = mockk<GroceryRepository> { every { observeCachedLists("h1") } returns lists }
        val notices = mutableListOf<StoreNotice>()
        var stay: StoreStay? = null
        val tracker = StoreModeTracker(session, grocery, households, phone, settings, scope, clock)

        /** The lists the household was told, in order; null is "at no store". */
        val told: List<String?> get() = households.visits.map { it.last() }

        init {
            scope.launch { tracker.notices.collect { notices += it } }
            scope.launch { tracker.stay.collect { stay = it } }
        }

        fun fixAt(lat: Double, accuracy: Double = 20.0) {
            phone.fixes.tryEmit(LocationFix(lat, store.lng, accuracy, clock.instant()))
            test.runCurrent()
        }

        fun pass(time: Duration) {
            test.advanceTimeBy(time.toMillis())
            test.runCurrent()
        }
    }

    private class FakePhone : StoreLocationSource {
        val access = MutableStateFlow(LocationAccess.Precise)
        val fixes = MutableSharedFlow<LocationFix>(extraBufferCapacity = 8)
        var last: LocationFix? = null
        var asked = 0
        var watching = false

        override fun access(): Flow<LocationAccess> = access

        override suspend fun lastKnown(): LocationFix? {
            asked++
            return last
        }

        override fun fixes(every: Duration): Flow<LocationFix> = fixes
            .onStart {
                assertEquals(Duration.ofSeconds(30), every)
                asked++
                watching = true
            }
            .onCompletion { watching = false }
    }

    private class FakeSettings(var memory: StoreMemory?) : StoreModeSettings {
        override val autoGeofence = MutableStateFlow(true)
        override val shareStorePresence = MutableStateFlow(true)
        override val selectedGroceryListId = MutableStateFlow<String?>(null)
        var shared: SharedVisit? = null

        override suspend fun setSelectedGroceryListId(listId: String?) {
            selectedGroceryListId.value = listId
        }

        override suspend fun sharedVisit() = shared

        override suspend fun setSharedVisit(visit: SharedVisit?) {
            shared = visit
        }

        override suspend fun storeMemory() = memory

        override suspend fun setStoreMemory(memory: StoreMemory?) {
            this.memory = memory
        }
    }

    private fun tracking(memory: StoreMemory? = null, block: Fixture.() -> Unit) =
        runTest(UnconfinedTestDispatcher()) { Fixture(this, memory).block() }

    @Test
    fun `the location is read only while the app is on screen`() = tracking {
        assertEquals(0, phone.asked)
        tracker.onResume()
        assertTrue(phone.watching)
        tracker.onPause()
        assertFalse(phone.watching)
    }

    @Test
    fun `no location without a store, with the setting off or without the precise location`() = tracking {
        lists.value = listOf(groceries.copy(storeLocation = null), GroceryList("c", "Costco", false))
        tracker.onResume()
        assertEquals(0, phone.asked)
        lists.value = listOf(groceries.copy(storeLocation = store.copy(autoInStore = false)))
        assertEquals(0, phone.asked)

        settings.autoGeofence.value = false
        lists.value = listOf(groceries)
        assertEquals(0, phone.asked)

        phone.access.value = LocationAccess.Approximate
        settings.autoGeofence.value = true
        assertEquals(0, phone.asked)
        assertEquals(LocationAccess.Approximate, tracker.access.value)

        phone.access.value = LocationAccess.Precise
        assertTrue(phone.watching)
    }

    /** Checking things off changes the list all the time; asking again each time would never give two fixes. */
    @Test
    fun `a change to the lists doesn't ask again`() = tracking {
        tracker.onResume()
        val before = phone.asked
        lists.value = listOf(groceries.copy(name = "Weekly"))
        assertEquals(before, phone.asked)
    }

    @Test
    fun `opened at the store Shop opens on its list`() = tracking {
        phone.last = LocationFix(store.lat, store.lng, 20.0, start.minusSeconds(60))
        tracker.onResume()
        assertEquals(listOf(StoreNotice(Arrived("g", "Corner Market"), opensShop = true)), notices)
        assertEquals("g", stay?.listId)
        assertEquals("g", settings.selectedGroceryListId.value)
        assertEquals("h1", settings.memory?.householdId)
    }

    @Test
    fun `Shop doesn't open by itself after 8 seconds, a touch or from a link`() {
        tracking {
            tracker.onResume()
            pass(Duration.ofSeconds(9))
            fixAt(store.lat)
            assertEquals(listOf(StoreNotice(Arrived("g", "Corner Market"))), notices)
        }
        tracking {
            tracker.onResume()
            tracker.onUserInteraction()
            fixAt(store.lat)
            assertFalse(notices.single().opensShop)
        }
        tracking {
            tracker.onResume(fromLink = true)
            fixAt(store.lat)
            assertFalse(notices.single().opensShop)
        }
    }

    @Test
    fun `walking in with the app open takes two fixes and never opens Shop`() = tracking {
        tracker.onResume()
        fixAt(away)
        pass(Duration.ofSeconds(30))
        fixAt(store.lat)
        assertNull(stay)
        pass(Duration.ofSeconds(30))
        fixAt(store.lat)
        assertEquals(listOf(StoreNotice(Arrived("g", "Corner Market"))), notices)
    }

    @Test
    fun `back within 5 minutes changes nothing`() = tracking {
        tracker.onResume()
        fixAt(store.lat)
        tracker.onPause()
        pass(Duration.ofMinutes(4))
        tracker.onResume()
        fixAt(store.lat)
        assertEquals(1, notices.size)
        assertEquals("g", stay?.listId)
    }

    @Test
    fun `back after 5 minutes in the same store opens Shop again without a message`() = tracking {
        tracker.onResume()
        fixAt(store.lat)
        tracker.onPause()
        pass(Duration.ofMinutes(6))
        assertEquals("g", stay?.listId)
        tracker.onResume()
        fixAt(store.lat)
        assertEquals(StoreNotice(Arrived("g", "Corner Market"), opensShop = true, quiet = true), notices.last())
        assertEquals(2, notices.size)
    }

    @Test
    fun `left while the app was closed is said at the next open`() {
        val entered = Instant.parse("2026-12-23T10:00:00Z")
        val memory = StoreMemory("h1", StoreStay("g", "Corner Market", entered, entered))
        tracking(memory) {
            tracker.onResume()
            // Five hours ago: it doesn't show until a fix says so.
            assertNull(stay)
            fixAt(away)
            assertEquals(listOf(StoreNotice(Left("g", "Corner Market"))), notices)
            assertNull(settings.memory)
        }
        // Another household's stay is nobody's here.
        tracking(memory.copy(householdId = "h0")) {
            tracker.onResume()
            fixAt(away)
            assertTrue(notices.isEmpty())
        }
    }

    @Test
    fun `the setting, the store's switch, the location and deleting the list each end it at once`() {
        val ends: List<Fixture.() -> Unit> = listOf(
            { settings.autoGeofence.value = false },
            { lists.value = listOf(groceries.copy(storeLocation = store.copy(autoInStore = false))) },
            { lists.value = listOf(GroceryList("other", "Other", true)) },
            { phone.access.value = LocationAccess.PhoneOff },
        )
        ends.forEach { end ->
            tracking {
                tracker.onResume()
                fixAt(store.lat)
                assertEquals("g", stay?.listId)
                end()
                assertNull(stay)
                assertNull(settings.memory)
                assertEquals(1, notices.size)
            }
        }
    }

    @Test
    fun `sign-out forgets the store`() = tracking {
        tracker.onResume()
        fixAt(store.lat)
        auth.user.value = null
        assertNull(stay)
        assertNull(settings.memory)
        assertFalse(phone.watching)
    }

    @Test
    fun `two lists at one place, the one with things to buy wins`() = tracking {
        fun item(isChecked: Boolean) = mockk<GroceryItem> { every { checked } returns isChecked }
        every { grocery.observeItems("h1", "g") } returns flowOf(listOf(item(true)))
        every { grocery.observeItems("h1", "c") } returns flowOf(listOf(item(false)))
        lists.value = listOf(groceries, GroceryList("c", "Party", false, storeLocation = store))
        tracker.onResume()
        fixAt(store.lat)
        assertEquals("c", stay?.listId)
    }

    @Test
    fun `the household is told once on entering, every hour, and on leaving`() = tracking {
        tracker.onResume()
        assertTrue(told.isEmpty())
        fixAt(store.lat)
        fixAt(store.lat)
        assertEquals(listOf(listOf("h1", "sam", "g")), households.visits)
        pass(Duration.ofMinutes(59))
        assertEquals(1, told.size)
        pass(Duration.ofMinutes(2))
        assertEquals(listOf("g", "g"), told)

        fixAt(away)
        pass(Duration.ofSeconds(30))
        fixAt(away)
        assertNull(stay)
        assertEquals(listOf("g", "g", null), told)
    }

    @Test
    fun `off screen nothing is told, and coming back within the hour neither`() = tracking {
        tracker.onResume()
        fixAt(store.lat)
        tracker.onPause()
        pass(Duration.ofMinutes(70))
        assertEquals(listOf<String?>("g"), told)
        tracker.onResume()
        assertEquals(listOf<String?>("g", "g"), told)
        tracker.onPause()
        pass(Duration.ofMinutes(3))
        tracker.onResume()
        assertEquals(2, told.size)
    }

    @Test
    fun `either switch clears it at once, and with sharing off nothing is told`() {
        val switches: List<Fixture.() -> Unit> =
            listOf({ settings.autoGeofence.value = false }, { settings.shareStorePresence.value = false })
        switches.forEach { off ->
            tracking {
                tracker.onResume()
                fixAt(store.lat)
                off()
                test.runCurrent()
                assertEquals(listOf("g", null), told)
            }
        }
        tracking {
            settings.shareStorePresence.value = false
            tracker.onResume()
            fixAt(store.lat)
            assertEquals("g", stay?.listId)
            assertTrue(told.isEmpty())
        }
    }

    /** Offline a write waits for the server; what comes after it must still be written, in that order. */
    @Test
    fun `leaving while the first write still waits clears it all the same`() = tracking {
        households.visitGate = CompletableDeferred()
        tracker.onResume()
        fixAt(store.lat)
        assertTrue(told.isEmpty())
        households.visitGate = null
        settings.shareStorePresence.value = false
        test.runCurrent()
        assertEquals(listOf<String?>(null), told)
    }

    @Test
    fun `left while the app was closed is cleared at the next open`() {
        val entered = Instant.parse("2026-12-23T14:00:00Z")
        tracking(StoreMemory("h1", StoreStay("g", "Corner Market", entered, entered))) {
            settings.shared = SharedVisit("h1", "g", entered.plusSeconds(1800))
            tracker.onResume()
            assertTrue(told.isEmpty())
            fixAt(away)
            assertEquals(listOf<String?>(null), told)
            assertNull(settings.shared)
        }
    }

    @Test
    fun `a refused write stops nothing`() = tracking {
        households.visitError = IllegalStateException("refused")
        tracker.onResume()
        fixAt(store.lat)
        assertEquals("g", stay?.listId)
        assertEquals(1, notices.size)
        households.visitError = null
        pass(Duration.ofMinutes(61))
        assertEquals(listOf<String?>("g"), told)
    }

    @Test
    fun `the arrival notification starts it`() = tracking {
        tracker.onResume(fromLink = true)
        tracker.arrivedByNotification("g")
        test.runCurrent()
        assertEquals("g", stay?.listId)
    }
}
