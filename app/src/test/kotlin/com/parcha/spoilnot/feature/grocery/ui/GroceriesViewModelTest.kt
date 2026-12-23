package com.parcha.spoilnot.feature.grocery.ui

import androidx.lifecycle.SavedStateHandle
import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.navigation.DeepLinkRouter
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.core.write.HouseholdWriter
import com.parcha.spoilnot.feature.auth.domain.AuthUser
import com.parcha.spoilnot.feature.auth.domain.UserProfile
import com.parcha.spoilnot.feature.grocery.data.StoreGeofenceManager
import com.parcha.spoilnot.feature.grocery.domain.GroceryChange
import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
import com.parcha.spoilnot.feature.grocery.domain.GroceryService
import com.parcha.spoilnot.feature.grocery.domain.ItemSource
import com.parcha.spoilnot.feature.grocery.domain.LocationAccess
import com.parcha.spoilnot.feature.grocery.domain.StoreLocation
import com.parcha.spoilnot.feature.grocery.domain.StoreModeTracker
import com.parcha.spoilnot.feature.grocery.domain.StoreStay
import com.parcha.spoilnot.feature.household.domain.FakeAuth
import com.parcha.spoilnot.feature.household.domain.FakeDevices
import com.parcha.spoilnot.feature.household.domain.FakeHouseholds
import com.parcha.spoilnot.feature.household.domain.FakeLocalData
import com.parcha.spoilnot.feature.household.domain.FakeUsers
import com.parcha.spoilnot.feature.household.domain.Household
import com.parcha.spoilnot.feature.household.domain.Member
import com.parcha.spoilnot.feature.household.domain.Membership
import com.parcha.spoilnot.feature.household.domain.Role
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import io.mockk.every
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GroceriesViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val events = mutableListOf<String>()
    private val auth = FakeAuth(events)
    private val users = FakeUsers()
    private val households = FakeHouseholds(users)
    private val writer = RecordingWriter()
    private val clock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC)

    private val stay = MutableStateFlow<StoreStay?>(null)
    private val access = MutableStateFlow<LocationAccess?>(LocationAccess.Precise)
    private val tracker = mockk<StoreModeTracker>(relaxed = true) {
        every { stay } returns this@GroceriesViewModelTest.stay
        every { access } returns this@GroceriesViewModelTest.access
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        users.put(UserProfile("sam", "Sam", "h1", null))
        households.membership("h1", "sam").value = Membership.Active(Role.Owner)
        households.household("h1").value = Household("h1", "Home", "sam", "ABCDE23456")
        households.members("h1").value = listOf(Member("sam", "Sam", Role.Owner, null))
        auth.user.value = AuthUser("sam", "sam@example.com", "Sam")
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun createModel(session: SessionManager, groceryRepo: GroceryRepository): GroceriesViewModel {
        val pantryRepo = mockk<PantryRepository> {
            every { observe("h1") } returns flowOf(PantryData(emptyList(), emptyList(), fromCache = false))
        }
        val prefs = mockk<AppPreferences>(relaxed = true) {
            every { aisleHintDone } returns flowOf(true)
            every { skippedGroceryKeys } returns flowOf(emptySet())
            every { selectedGroceryListId } returns flowOf(null)
            every { autoGeofence } returns flowOf(true)
            every { autoRouteStore } returns flowOf(false)
        }
        val pantryService = PantryService(writer, clock)
        return GroceriesViewModel(
            session = session,
            grocery = groceryRepo,
            pantry = pantryRepo,
            households = households,
            service = GroceryService(writer, groceryRepo, pantryService),
            clock = clock,
            savedState = SavedStateHandle(),
            preferences = prefs,
            deepLinks = DeepLinkRouter(),
            geofenceManager = mockk<StoreGeofenceManager>(relaxed = true),
            tracker = tracker,
        )
    }

    @Test
    fun `quick add queued before the list loads runs once the list and items arrive`() = runTest(dispatcher) {
        val session =
            SessionManager(auth, users, households, FakeLocalData(events), FakeDevices(events), backgroundScope)
        val listsFlow = MutableStateFlow<List<GroceryList>>(emptyList())
        val itemsFlow = MutableStateFlow<List<GroceryItem>>(emptyList())
        val groceryRepo = mockk<GroceryRepository> {
            every { observeLists("h1") } returns listsFlow
            every { observeItems("h1", "l1") } returns itemsFlow
        }
        val model = createModel(session, groceryRepo)
        backgroundScope.launch { model.state.collect {} }

        var cleared = false
        model.quickAdd("Eggs") { cleared = true }
        assertTrue(writer.applied.isEmpty())

        listsFlow.value = listOf(GroceryList("l1", "Groceries", isDefault = true))
        model.state.first { it.ready }
        advanceUntilIdle()

        assertTrue(cleared)
        val created = writer.applied.single().filterIsInstance<GroceryChange.CreateItem>().single()
        assertEquals("l1", created.listId)
        assertEquals("Eggs", created.item.name)
    }

    @Test
    fun `toggle right after switching lists targets the list the rendered item belongs to`() = runTest(dispatcher) {
        val session =
            SessionManager(auth, users, households, FakeLocalData(events), FakeDevices(events), backgroundScope)
        val groceries = GroceryList("default", "Groceries", isDefault = true)
        val costco = GroceryList("costco", "Costco", isDefault = false)
        val milk = GroceryItem(
            id = "milk",
            name = "Milk",
            nameKey = "milk",
            quantity = null,
            unit = null,
            note = null,
            category = Category.Dairy,
            checked = false,
            checkedBy = null,
            source = ItemSource.Manual,
            productId = null,
            recipeId = null,
            createdBy = "sam",
            createdAt = null,
        )
        val groceryRepo = mockk<GroceryRepository> {
            every { observeLists("h1") } returns flowOf(listOf(groceries, costco))
            every { observeItems("h1", "default") } returns flowOf(listOf(milk))
            // Costco's items haven't arrived yet while default's items remain on screen.
            every { observeItems("h1", "costco") } returns emptyFlow()
        }
        val model = createModel(session, groceryRepo)
        backgroundScope.launch { model.state.collect {} }
        model.state.first { it.itemsListId == "default" }

        model.selectList(costco)
        model.state.first { it.list?.id == "costco" && it.itemsListId == "default" }

        model.toggle(milk)
        yield()
        advanceUntilIdle()

        val change = writer.applied.single().filterIsInstance<GroceryChange.SetChecked>().single()
        assertEquals("default", change.listId)
    }

    @Test
    fun `arriving at a store shows its list in store mode, and leaving keeps the list`() = runTest(dispatcher) {
        val session =
            SessionManager(auth, users, households, FakeLocalData(events), FakeDevices(events), backgroundScope)
        val store = StoreLocation("Costco", lat = 1.0, lng = 1.0)
        val groceryRepo = mockk<GroceryRepository> {
            every { observeLists("h1") } returns flowOf(
                listOf(
                    GroceryList("default", "Groceries", true),
                    GroceryList("costco", "Bulk", false, storeLocation = store),
                ),
            )
            every { observeItems("h1", any()) } returns flowOf(emptyList())
        }
        val model = createModel(session, groceryRepo)
        backgroundScope.launch { model.state.collect {} }
        assertNull(model.state.first { it.list?.id == "default" }.store)

        val now = Instant.now(clock)
        stay.value = StoreStay("costco", "Costco", now, now)
        assertEquals("Costco", model.state.first { it.list?.id == "costco" && it.store != null }.store?.storeName)

        stay.value = null
        assertEquals("costco", model.state.first { it.store == null }.list?.id)
    }

    @Test
    fun `only a list with a store that starts by itself says that the location is off`() = runTest(dispatcher) {
        val session =
            SessionManager(auth, users, households, FakeLocalData(events), FakeDevices(events), backgroundScope)
        val store = StoreLocation("Costco", lat = 1.0, lng = 1.0)
        val lists = MutableStateFlow(listOf(GroceryList("default", "Groceries", true, storeLocation = store)))
        val groceryRepo = mockk<GroceryRepository> {
            every { observeLists("h1") } returns lists
            every { observeItems("h1", any()) } returns flowOf(emptyList())
        }
        val model = createModel(session, groceryRepo)
        backgroundScope.launch { model.state.collect {} }
        assertNull(model.state.first { it.ready }.locationProblem)

        access.value = LocationAccess.PhoneOff
        assertEquals(LocationAccess.PhoneOff, model.state.first { it.locationProblem != null }.locationProblem)

        lists.value = listOf(GroceryList("default", "Groceries", true, storeLocation = store.copy(autoInStore = false)))
        assertNull(model.state.first { it.list?.storeLocation?.autoInStore == false }.locationProblem)
    }

    @Test
    fun `the other lists are read only while the list menu is open`() = runTest(dispatcher) {
        val session =
            SessionManager(auth, users, households, FakeLocalData(events), FakeDevices(events), backgroundScope)
        fun item(id: String, checked: Boolean) = mockk<GroceryItem>(relaxed = true) {
            every { this@mockk.id } returns id
            every { this@mockk.checked } returns checked
        }
        var costcoReads = 0
        val groceryRepo = mockk<GroceryRepository> {
            every { observeLists("h1") } returns
                flowOf(listOf(GroceryList("default", "Groceries", true), GroceryList("costco", "Costco", false)))
            every { observeItems("h1", "default") } returns flowOf(emptyList())
            every { observeItems("h1", "costco") } returns
                flow {
                    costcoReads++
                    emit(listOf(item("rice", false), item("towels", false), item("soap", true)))
                }
        }
        val model = createModel(session, groceryRepo)
        backgroundScope.launch { model.state.collect {} }
        model.state.first { it.ready }
        assertEquals(0, costcoReads)

        model.setListMenuOpen(true)
        val state = model.state.first { it.otherCounts.isNotEmpty() }

        // What is left to buy there; what is in its cart doesn't count.
        assertEquals(mapOf("costco" to 2), state.otherCounts)
        assertEquals(1, costcoReads)
    }

    private class RecordingWriter : HouseholdWriter {
        val applied = mutableListOf<List<HouseholdChange>>()
        private var next = 0

        override fun newId() = "id${next++}"

        override suspend fun apply(householdId: String, actor: Actor, changes: List<HouseholdChange>) {
            applied += changes
        }

        override val errors: Flow<AppError> = emptyFlow()
    }
}
