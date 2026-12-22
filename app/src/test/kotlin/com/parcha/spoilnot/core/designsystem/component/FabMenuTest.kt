package com.parcha.spoilnot.core.designsystem.component

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.testing.setThemed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The floating button's menu (DESIGN 20.6): what opens it, what closes it, and what its actions do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FabMenuTest {
    @get:Rule
    val compose = createComposeRule()

    private var open by mutableStateOf(false)
    private var chosen = ""
    private lateinit var back: () -> Unit

    private fun show(fontScale: Float = 1f) {
        compose.setThemed(dark = false, fontScale = fontScale) {
            val dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            back = dispatcher::onBackPressed
            Box(Modifier.fillMaxSize()) {
                FabMenu(
                    open = open,
                    onOpenChange = { open = it },
                    name = "Add",
                    actions = listOf("Pantry item", "Grocery item", "Meal", "Recipe").map {
                        FabMenuAction(it, Icons.Outlined.Kitchen, it) { chosen = it }
                    },
                    modifier = Modifier.testTag("fab"),
                )
            }
        }
    }

    private fun openMenu() {
        compose.onNodeWithContentDescription("Add").performClick()
        compose.onNodeWithText("Pantry item").assertIsDisplayed()
    }

    private fun assertClosed() {
        compose.waitForIdle()
        assertFalse(open)
        compose.onNodeWithText("Pantry item").assertDoesNotExist()
    }

    @Test
    fun theXClosesIt() {
        show()
        openMenu()
        compose.onNodeWithContentDescription("Close").performClick()
        assertClosed()
    }

    @Test
    fun aTapOutsideClosesIt() {
        show()
        openMenu()
        compose.onRoot().performTouchInput { click(Offset(20f, 20f)) }
        assertClosed()
    }

    @Test
    fun backClosesIt() {
        show()
        openMenu()
        compose.runOnUiThread { back() }
        assertClosed()
    }

    @Test
    fun anActionRunsAndClosesIt() {
        show()
        openMenu()
        compose.onNodeWithText("Meal").performClick()
        assertEquals("Meal", chosen)
        assertClosed()
    }

    @Test
    fun everyActionFitsAtTwiceTheTextSize() {
        show(fontScale = 2f)
        openMenu()
        listOf("Pantry item", "Grocery item", "Meal", "Recipe").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        val button = compose.onNodeWithTag("fab").getBoundsInRoot()
        assertTrue("the button is ${button.bottom - button.top} tall", button.bottom - button.top >= 56.dp)
    }
}
