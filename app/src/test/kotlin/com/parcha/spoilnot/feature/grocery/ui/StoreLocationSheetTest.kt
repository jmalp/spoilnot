package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.parcha.spoilnot.feature.grocery.domain.StoreLocation
import com.parcha.spoilnot.testing.setThemed
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The store sheet's name: required, and the list's name for a store saved before names (DESIGN 20.15). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class StoreLocationSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val saved = mutableListOf<StoreLocation>()

    private fun show(existing: StoreLocation?) {
        compose.setThemed(dark = false, fontScale = 1f) {
            StoreLocationSheet(
                listName = "Groceries",
                existing = existing,
                onCaptureCurrentLocation = { null },
                onGeocodeAddress = { 40.0 to -74.0 },
                hasLocationPermission = { true },
                onSave = { saved += it },
                onRemove = {},
                onDismiss = {},
            )
        }
    }

    private fun save() = compose.onNodeWithTag("store_location_save")

    @Test
    fun aNewStoreNeedsANameAndAPlace_andStartsAt150Meters() {
        show(existing = null)
        compose.onNodeWithTag("store_radius_150").assertIsSelected()
        compose.onNodeWithTag("store_address_field").performTextInput("1240 Market Way")
        save().assertIsNotEnabled()
        compose.onNodeWithTag("store_name_field").performTextInput(" ")
        save().assertIsNotEnabled()
        compose.onNodeWithTag("store_name_field").performTextInput("Corner Market ")
        save().assertIsEnabled().performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf(StoreLocation("Corner Market", "1240 Market Way", 40.0, -74.0, radiusMeters = 150)), saved)
    }

    @Test
    fun aStoreWithoutANameShowsItsListsName_andKeepsItsRadius() {
        val old = StoreLocation(address = "480 Oak Ave", lat = 41.0, lng = -73.0, radiusMeters = 120)
        show(old)
        compose.onNodeWithTag("store_name_field").assertTextContains("Groceries")
        save().performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf(old.copy(name = "Groceries")), saved)
        compose.onNodeWithTag("store_name_field").performTextClearance()
        save().assertIsNotEnabled()
    }
}
