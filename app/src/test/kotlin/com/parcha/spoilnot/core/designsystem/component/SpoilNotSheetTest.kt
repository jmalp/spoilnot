package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A sheet that starts to close takes the focus out of its fields at once, so the keyboard slides away with the sheet
 * instead of staying up until the sheet has left the screen (owner, 2026-12-05).
 */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SpoilNotSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var sheetState: SheetState
    private lateinit var scope: CoroutineScope
    private var dismissed = false

    private fun openSheetWithFocusedField() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                val sheet = rememberFormSheet()
                sheetState = sheet.state
                scope = rememberCoroutineScope()
                SpoilNotSheet(
                    onDismissRequest = { dismissed = true },
                    sheetState = sheet.state,
                    contentWindowInsets = sheet.contentWindowInsets,
                    modifier = sheet.modifier,
                ) {
                    var name by remember { mutableStateOf("") }
                    SpoilNotTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = "Name",
                        modifier = Modifier.testTag("field"),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("field").performClick()
        compose.onNodeWithTag("field").assertIsFocused()
    }

    /** Lets the close begin, then checks the field lost its focus while the sheet is still sliding away. */
    private fun assertFocusDroppedWhileClosing() {
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        assertTrue("the sheet is still on screen", sheetState.isVisible)
        compose.onNodeWithTag("field").assertIsNotFocused()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertFalse("the sheet closed", sheetState.isVisible)
    }

    @Test
    fun backDropsTheFocusAsTheSheetStartsClosing() {
        openSheetWithFocusedField()
        compose.mainClock.autoAdvance = false
        Espresso.pressBack()
        assertFocusDroppedWhileClosing()
        assertTrue("back asked to dismiss the sheet", dismissed)
    }

    @Test
    fun hideDropsTheFocusAsTheSheetStartsClosing() {
        openSheetWithFocusedField()
        compose.mainClock.autoAdvance = false
        scope.launch { sheetState.hide() }
        assertFocusDroppedWhileClosing()
    }
}
