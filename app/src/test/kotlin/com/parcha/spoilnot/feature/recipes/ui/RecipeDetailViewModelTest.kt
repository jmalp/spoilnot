package com.parcha.spoilnot.feature.recipes.ui

import androidx.lifecycle.viewModelScope
import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.prefs.WeekStart
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.core.write.HouseholdWriter
import com.parcha.spoilnot.feature.auth.domain.AuthUser
import com.parcha.spoilnot.feature.auth.domain.UserProfile
import com.parcha.spoilnot.feature.grocery.domain.GroceryItem
import com.parcha.spoilnot.feature.grocery.domain.GroceryList
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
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
import com.parcha.spoilnot.feature.pantry.domain.PantryData
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import com.parcha.spoilnot.feature.plan.domain.MealPlanData
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealPlanService
import com.parcha.spoilnot.feature.recipes.domain.CookTimers
import com.parcha.spoilnot.feature.recipes.domain.RecipeBoxData
import com.parcha.spoilnot.feature.recipes.domain.RecipeRepository
import com.parcha.spoilnot.feature.recipes.domain.RecipeService
import com.parcha.spoilnot.feature.recipes.domain.RecipeStore
import com.parcha.spoilnot.feature.recipes.domain.TEST_WORDS
import com.parcha.spoilnot.feature.recipes.domain.recipe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeDetailViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val events = mutableListOf<String>()
    private val auth = FakeAuth(events)
    private val users = FakeUsers()
    private val households = FakeHouseholds(users)
    private val writer = RecordingWriter()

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

    @Test
    fun `Add to grocery list scales candidates by servings factor and closes cleanly after adding`() =
        runTest(dispatcher) {
            val session =
                SessionManager(auth, users, households, FakeLocalData(events), FakeDevices(events), backgroundScope)
            val soup = recipe("r1", "Soup", servings = 2, ingredients = listOf("2 carrots"))
            val recipeRepo = mockk<RecipeRepository> {
                every { observe("h1") } returns MutableStateFlow(RecipeBoxData(listOf(soup), fromCache = false))
            }
            val store = RecipeStore(session, recipeRepo, backgroundScope)
            val pantryRepo = mockk<PantryRepository> {
                every { observe("h1") } returns flowOf(PantryData(emptyList(), emptyList(), fromCache = false))
            }
            val list = GroceryList("l1", "Groceries", isDefault = true)
            val groceryRepo = mockk<GroceryRepository> {
                every { observeLists("h1") } returns flowOf(listOf(list))
                every { observeItems("h1", "l1") } returns flowOf(emptyList<GroceryItem>())
            }
            val mealPlanRepo = mockk<MealPlanRepository> {
                every { observe("h1", any(), any()) } returns flowOf(MealPlanData(emptyList(), fromCache = false))
            }
            val clock = java.time.Clock.systemUTC()
            val recipeService = RecipeService(writer)
            val pantryService = PantryService(writer, clock = clock)
            val preferences = mockk<AppPreferences> {
                every { weekStart } returns flowOf(WeekStart.Auto)
            }
            val model = RecipeDetailViewModel(
                recipeId = "r1",
                session = session,
                store = store,
                pantry = pantryRepo,
                groceries = groceryRepo,
                mealPlan = mealPlanRepo,
                households = households,
                service = recipeService,
                pantryService = pantryService,
                mealPlanService = MealPlanService(writer, pantryService, recipeService),
                events = RecipeEvents(),
                words = TEST_WORDS,
                preferences = preferences,
                clock = clock,
                timers = CookTimers { 0L },
            )
            try {
                backgroundScope.launch { model.state.collect {} }
                backgroundScope.launch { model.grocery.collect {} }
                model.state.first { it.recipe != null }

                model.openGrocerySheet(2.0)
                val openState = model.grocery.first { it.open && !it.loading }
                assertEquals(4.0, openState.candidates.single().quantity!!, 1e-9)

                model.addToGrocery(openState.candidates)
                advanceUntilIdle()

                model.grocery.first { !it.open }
                assertFalse(model.grocery.value.open)
                assertTrue(writer.applied.isNotEmpty())
            } finally {
                // Wait for it: work still on Dispatchers.Default would resume on Main after tearDown resets it.
                model.viewModelScope.coroutineContext.job.cancelAndJoin()
            }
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
