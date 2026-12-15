package com.parcha.spoilnot.feature.recipes.ui

import com.parcha.spoilnot.core.error.AppError
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.core.write.HouseholdChange
import com.parcha.spoilnot.core.write.HouseholdWriter
import com.parcha.spoilnot.feature.auth.domain.AuthUser
import com.parcha.spoilnot.feature.auth.domain.UserProfile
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
import com.parcha.spoilnot.feature.recipes.domain.RecipeBoxData
import com.parcha.spoilnot.feature.recipes.domain.RecipeContent
import com.parcha.spoilnot.feature.recipes.domain.RecipeRepository
import com.parcha.spoilnot.feature.recipes.domain.RecipeService
import com.parcha.spoilnot.feature.recipes.domain.RecipeStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeBrowserViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val events = mutableListOf<String>()
    private val auth = FakeAuth(events)
    private val users = FakeUsers()
    private val households = FakeHouseholds(users)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        users.put(UserProfile("sam", "Sam", "h1", null))
        households.membership("h1", "sam").value = Membership.Active(Role.Owner)
        households.household("h1").value = Household("h1", "Home", "sam", "ABCDE23456")
        households.members("h1").value = listOf(Member("sam", "Sam", Role.Owner, null))
        auth.user.value = AuthUser("sam", "sam@example.com", "Sam", emailVerified = true)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `late script result from an earlier page generation is ignored`() = runTest(dispatcher) {
        val session =
            SessionManager(auth, users, households, FakeLocalData(events), FakeDevices(events), backgroundScope)
        val recipeRepo = mockk<RecipeRepository> {
            every { observe("h1") } returns MutableStateFlow(RecipeBoxData(emptyList(), fromCache = false))
        }
        val model = RecipeBrowserViewModel(
            startUrl = "https://example.com/a",
            fallback = false,
            prefill = RecipeContent(title = ""),
            session = session,
            store = RecipeStore(session, recipeRepo, backgroundScope),
            service = RecipeService(RecordingWriter()),
        )

        model.onNavigate("https://example.com/a", generation = 1)
        model.onNavigate("https://example.com/b", generation = 2)

        val staleLd =
            """{"@type":"Recipe","name":"Old Soup","recipeIngredient":["1 onion"],"recipeInstructions":"Boil."}"""
        val payload = """{"url":"https://example.com/a","title":"A","ld":[${JsonPrimitive(staleLd)}],""" +
            """"ogImage":null,"html":null}"""
        model.onPage(generation = 1, result = JsonPrimitive(payload).toString(), final = true)
        advanceUntilIdle()

        assertNull(model.state.value.found)
        assertNull(model.state.value.notFound)
    }

    private class RecordingWriter : HouseholdWriter {
        private var next = 0

        override fun newId() = "id${next++}"

        override suspend fun apply(householdId: String, actor: Actor, changes: List<HouseholdChange>) = Unit

        override val errors: Flow<AppError> = emptyFlow()
    }
}
