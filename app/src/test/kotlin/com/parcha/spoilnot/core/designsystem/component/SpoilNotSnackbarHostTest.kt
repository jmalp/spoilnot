package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The app's snackbar (DESIGN 20.6): Undo as before, and a close button that does what waiting does. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SpoilNotSnackbarHostTest {
    @get:Rule
    val compose = createComposeRule()

    private var result: SnackbarResult? = null
    private var viewed = 0

    private fun show(fontScale: Float = 1f, action: String? = "Undo", extra: Boolean = false) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                val state = SnackbarHostState()
                LaunchedEffect(Unit) {
                    result = state.showSnackbar("Used up Milk", action, duration = SnackbarDuration.Indefinite)
                }
                Box(Modifier.fillMaxWidth()) {
                    SpoilNotSnackbarHost(
                        state,
                        extraAction = if (extra) ({ SnackbarAction("View in Pantry", { viewed++ }) }) else null,
                    )
                }
            }
        }
    }

    @Test
    fun undoStillAnswersTheSnackbar() {
        show()
        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()
        assertEquals(SnackbarResult.ActionPerformed, result)
    }

    @Test
    fun closeDismissesItWithoutUndoing() {
        show()
        compose.onNode(hasContentDescription("Dismiss")).performClick()
        compose.waitForIdle()
        assertEquals(SnackbarResult.Dismissed, result)
    }

    @Test
    fun aMessageWithoutUndoCanBeClosedToo() {
        show(action = null)
        compose.onNode(hasContentDescription("Dismiss")).assertIsDisplayed()
        compose.onNodeWithText("Undo").assertDoesNotExist()
    }

    @Test
    fun anExtraActionSitsBesideUndo() {
        show(extra = true)
        compose.onNodeWithText("View in Pantry").performClick()
        assertEquals(1, viewed)
        compose.onNodeWithText("Undo").assertIsDisplayed()
    }

    @Test
    fun atLargeTextTheButtonsGoUnderTheMessage() {
        show(fontScale = 2f, extra = true)
        val message = compose.onNodeWithText("Used up Milk").getUnclippedBoundsInRoot()
        val undo = compose.onNodeWithText("Undo").getUnclippedBoundsInRoot()
        assertTrue("Undo is under the message", undo.top >= message.bottom)
    }
}
