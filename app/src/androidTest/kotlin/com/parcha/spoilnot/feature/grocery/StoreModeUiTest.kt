package com.parcha.spoilnot.feature.grocery

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.auth.FirebaseAuth
import com.parcha.spoilnot.EmulatorSupport
import com.parcha.spoilnot.EmulatorSupport.PASSWORD
import com.parcha.spoilnot.EmulatorSupport.uniqueEmail
import com.parcha.spoilnot.MainActivity
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.navigation.DeepLink
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.feature.grocery.domain.GroceryRepository
import com.parcha.spoilnot.feature.grocery.domain.GroceryService
import com.parcha.spoilnot.feature.grocery.domain.StoreLocation
import com.parcha.spoilnot.feature.household.domain.HouseholdRepository
import com.parcha.spoilnot.feature.household.domain.InviteCodes
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Store mode by location (DESIGN 20.15) in the whole app: opened at a store, with [FakeStoreLocation] saying where. */
@OptIn(ExperimentalTestApi::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class StoreModeUiTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject lateinit var sessionManager: SessionManager

    @Inject lateinit var households: HouseholdRepository

    @Inject lateinit var groceries: GroceryRepository

    @Inject lateinit var service: GroceryService

    @Inject lateinit var phone: FakeStoreLocation

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val header = hasText("Corner Market", substring = true) and hasText("In store", substring = true)
    private var app: ActivityScenario<MainActivity>? = null

    /** Signed in, with a store on the default list, and standing in it, before the app opens. */
    @Before
    fun atTheStore() {
        EmulatorSupport.requireEmulatorAndNetworkAccess()
        FirebaseAuth.getInstance().signOut()
        hilt.inject()
        runBlocking {
            sessionManager.signUp("Sam", uniqueEmail("sam"), PASSWORD)
            val gate = withTimeout(20_000) { sessionManager.session.first { it is Session.NoHousehold } }
            val uid = (gate as Session.NoHousehold).user.uid
            val hid = households.createHousehold(uid, "Sam", "Sam home", InviteCodes.generate())
            withTimeout(20_000) { sessionManager.session.first { it is Session.InHousehold } }
            val list = withTimeout(20_000) { groceries.observeLists(hid).first { it.isNotEmpty() } }.single()
            service.setStoreLocation(
                hid,
                Actor(uid, "Sam"),
                list,
                StoreLocation("Corner Market", lat = 40.0, lng = -74.0),
            )
            withTimeout(20_000) { groceries.observeLists(hid).first { it.single().storeLocation != null } }
        }
        phone.position.value = 40.0 to -74.0
    }

    @After
    fun close() {
        app?.close()
        FirebaseAuth.getInstance().signOut()
    }

    private fun open(route: String? = null) {
        val intent = Intent(context, MainActivity::class.java)
        // As a notification does.
        route?.let { intent.putExtra(DeepLink.EXTRA_ROUTE, it) }
        app = ActivityScenario.launch(intent)
    }

    private fun tab(id: Int) = compose.onNode(hasText(context.getString(id)) and isSelectable())

    /** The Shop tab, which says that the phone is in a store. */
    private val shopInStore = hasContentDescription("Shop, in store", substring = true)

    @Test
    fun openedAtAStoreTheAppStartsOnShop_andTheOtherTabsStillWork() {
        open()

        compose.waitUntilAtLeastOneExists(hasTestTag("screen_groceries"), 20_000)
        compose.waitUntilAtLeastOneExists(header, 5_000)
        tab(R.string.tab_home).performClick()
        compose.onNodeWithTag("screen_home").assertIsDisplayed()
        compose.waitUntilAtLeastOneExists(shopInStore, 5_000)
    }

    @Test
    fun openedByALinkTheAppStaysWhereTheLinkLeads() {
        open("/plan")

        compose.waitUntilAtLeastOneExists(shopInStore, 20_000)
        compose.onNodeWithTag("screen_plan").assertIsDisplayed()
    }
}
