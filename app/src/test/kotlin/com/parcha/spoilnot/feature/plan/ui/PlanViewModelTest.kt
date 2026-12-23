package com.parcha.spoilnot.feature.plan.ui

import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.prefs.WeekStart
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.core.write.HouseholdWriter
import com.parcha.spoilnot.feature.auth.domain.AuthUser
import com.parcha.spoilnot.feature.auth.domain.UserProfile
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
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import com.parcha.spoilnot.feature.plan.domain.MealPlanData
import com.parcha.spoilnot.feature.plan.domain.MealPlanRepository
import com.parcha.spoilnot.feature.plan.domain.MealPlanService
import com.parcha.spoilnot.feature.plan.domain.MealSlot
import com.parcha.spoilnot.feature.recipes.domain.RecipeBoxData
import com.parcha.spoilnot.feature.recipes.domain.RecipeService
import com.parcha.spoilnot.feature.recipes.domain.RecipeStore
import io.mockk.every
import io.mockk.mockk
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** The day Plan shows (DESIGN 20.11): today, until a day, a week, or a meal's new place says otherwise. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val events = mutableListOf<String>()
    private val auth = FakeAuth(events)
    private val users = FakeUsers()
    private val households = FakeHouseholds(users)

    /** Tuesday, Oct 27; weeks start on Monday. */
    private val today = LocalDate.of(2026, 10, 27)
    private val clock = Clock.fixed(Instant.parse("2026-10-27T12:00:00Z"), ZoneOffset.UTC)
    private val tacos = planned("m1", 27, MealSlot.Dinner, "Tacos", null, null, emptyList())

    /** The windows of dates listened to, in order. */
    private val windows = mutableListOf<LocalDate>()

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

    private fun TestScope.model(): PlanViewModel {
        val repository = object : MealPlanRepository {
            override fun observe(householdId: String, from: LocalDate, to: LocalDate): Flow<MealPlanData> {
                windows += from
                return flowOf(MealPlanData(listOf(tacos).filter { it.date in from..to }, fromCache = false))
            }
        }
        val writer = object : HouseholdWriter {
            override fun newId() = "new"
            override suspend fun apply(householdId: String, actor: Actor, changes: List<HouseholdChange>) = Unit
            override val errors = emptyFlow<AppError>()
        }
        val model = PlanViewModel(
            session =
                SessionManager(auth, users, households, FakeLocalData(events), FakeDevices(events), backgroundScope),
            repository = repository,
            households = households,
            recipes = mockk<RecipeStore> { every { box } returns MutableStateFlow<RecipeBoxData?>(null) },
            pantry = mockk<PantryRepository>(),
            groceries = mockk<GroceryRepository>(),
            service = MealPlanService(writer, mockk<PantryService>(), mockk<RecipeService>()),
            recipeService = mockk(),
            preferences = mockk<AppPreferences> { every { weekStart } returns flowOf(WeekStart.Monday) },
            clock = clock,
            words = mockk(),
        )
        backgroundScope.launch { model.state.collect {} }
        return model
    }

    private suspend fun PlanViewModel.awaitDay(day: LocalDate) =
        state.first { !it.loading && it.shownDay == day && it.days.any { d -> d.date == day } }

    @Test
    fun `opens on today`() = runTest(dispatcher) {
        assertEquals(0L, model().awaitDay(today).weeksAway)
    }

    @Test
    fun `next and previous week keep the weekday`() = runTest(dispatcher) {
        val model = model()
        model.show(today.plusDays(2))
        model.awaitDay(today.plusDays(2))
        model.nextWeek()
        assertEquals(1L, model.awaitDay(today.plusDays(9)).weeksAway)
        model.previousWeek()
        model.previousWeek()
        assertEquals(-1L, model.awaitDay(today.minusDays(5)).weeksAway)
        model.thisWeek()
        model.awaitDay(today)
    }

    @Test
    fun `another day of the same week does not listen again`() = runTest(dispatcher) {
        val model = model()
        model.awaitDay(today)
        val before = windows.size
        model.show(today.plusDays(1))
        model.awaitDay(today.plusDays(1))
        assertEquals(before, windows.size)
    }

    @Test
    fun `back on the tab shows today, a rotation keeps the day`() = runTest(dispatcher) {
        val model = model()
        model.visited(0)
        model.show(today.plusDays(9))
        model.awaitDay(today.plusDays(9))
        model.visited(0)
        model.awaitDay(today.plusDays(9))
        model.visited(1)
        model.awaitDay(today)
    }

    @Test
    fun `adding a meal to Thursday shows Thursday`() = runTest(dispatcher) {
        val model = model()
        model.awaitDay(today)
        model.addOther(today.plusDays(2), MealSlot.Dinner, "Leftovers", emptyList())
        model.awaitDay(today.plusDays(2))
    }

    @Test
    fun `moving a meal shows the day it landed on, in another week too`() = runTest(dispatcher) {
        val model = model()
        val meal = model.awaitDay(today).meal("m1")!!
        model.move(meal, today.plusDays(8), MealSlot.Lunch)
        assertEquals(1L, model.awaitDay(today.plusDays(8)).weeksAway)
    }
}
