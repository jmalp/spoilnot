package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A sheet that starts to close takes the focus out of its fields at once, so the keyboard slides away with the sheet
 * instead of staying up until the sheet has left the screen (owner, 2026-12-05). A form sheet closes only when it is
 * dragged past half its height: a quick flick, which is easy to make while scrolling up in the form, never closes it
 * (beta feedback, 2026-10-18).
 */
@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SpoilNotSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var sheetState: SheetState
    private lateinit var scope: CoroutineScope
    private lateinit var formScroll: ScrollState
    private var restingOffset = 0f
    private var dismissed = false
    private var titleTapped = false

    private fun openSheetWithFocusedField() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                val sheet = rememberFormSheet()
                sheetState = sheet.state
                scope = rememberCoroutineScope()
                SpoilNotSheet(sheet, onDismissRequest = { dismissed = true }) {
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

    /** A form with a title that doesn't scroll over [lines] that do: 40 are taller than the screen. */
    private fun openForm(lines: Int = 40) {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                val sheet = rememberFormSheet()
                sheetState = sheet.state
                scope = rememberCoroutineScope()
                formScroll = rememberScrollState()
                SpoilNotSheet(sheet, onDismissRequest = { dismissed = true }) {
                    Text(
                        "Add item",
                        Modifier.testTag("title").fillMaxWidth().height(48.dp).clickable { titleTapped = true },
                    )
                    Column(Modifier.testTag("form").fillMaxWidth().verticalScroll(formScroll)) {
                        repeat(lines) { Text("Line $it", Modifier.height(48.dp)) }
                    }
                }
            }
        }
        compose.waitForIdle()
        restingOffset = sheetState.requireOffset()
    }

    /** Moves a finger down [distance] px in [millis] ms, starting at [from] in the node tagged [tag]. */
    private fun dragDown(tag: String, distance: Float, millis: Long, from: TouchInjectionScope.() -> Offset) {
        compose.onNodeWithTag(tag).performTouchInput {
            val start = from()
            swipe(start, start + Offset(0f, distance), millis)
        }
        compose.waitForIdle()
    }

    private fun assertStillOpenAndAtRest() {
        assertFalse("the sheet did not ask to close", dismissed)
        assertTrue("the sheet is on screen", sheetState.isVisible)
        assertEquals("the sheet is back where it was", restingOffset, sheetState.requireOffset(), 0.5f)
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

    /** The springs go a little past their end (DESIGN 20.5), which must not start the endless shaking of 2026-10-18. */
    @Test
    fun aFormTallerThanTheScreenComesToRestAfterASmallDrag() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                val sheet = rememberFormSheet()
                sheetState = sheet.state
                SpoilNotSheet(sheet, onDismissRequest = { dismissed = true }) {
                    Column(Modifier.testTag("form").verticalScroll(rememberScrollState())) {
                        repeat(40) { Text("Line $it", Modifier.height(48.dp)) }
                    }
                }
            }
        }
        compose.waitForIdle()
        val rest = sheetState.requireOffset()

        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("form").performTouchInput {
            swipe(Offset(centerX, 200f), Offset(centerX, 350f), durationMillis = 1_500)
        }
        compose.mainClock.advanceTimeByFrame()
        assertTrue("the drag moved the sheet", sheetState.requireOffset() > rest)

        compose.mainClock.advanceTimeBy(2_000)
        repeat(30) {
            assertEquals("the sheet is still, frame $it", rest, sheetState.requireOffset(), 0.5f)
            compose.mainClock.advanceTimeByFrame()
        }
        assertFalse("the drag didn't close it", dismissed)
    }

    @Test
    fun aFlickDownOnTheFormKeepsItOpen() {
        openForm()
        dragDown("form", distance = 400f, millis = 100) { Offset(centerX, 200f) }
        assertStillOpenAndAtRest()
        dragDown("form", distance = 400f, millis = 600) { Offset(centerX, 200f) }
        assertStillOpenAndAtRest()
    }

    @Test
    fun twoFlicksInARowKeepTheFormOpen() {
        openForm()
        compose.onNodeWithTag("form").performTouchInput {
            repeat(2) {
                swipe(Offset(centerX, 200f), Offset(centerX, 600f), durationMillis = 100)
                advanceEventTime(50)
            }
        }
        compose.waitForIdle()
        assertStillOpenAndAtRest()
    }

    @Test
    fun aFlickDownOnAShortFormKeepsItOpen() {
        openForm(lines = 6)
        assertTrue("the sheet is lower than the screen's middle", restingOffset > SCREEN_HEIGHT_PX / 2)
        dragDown("form", distance = 300f, millis = 100) { Offset(centerX, 100f) }
        assertStillOpenAndAtRest()
        dragDown("title", distance = 300f, millis = 100) { center }
        assertStillOpenAndAtRest()
    }

    /** The form keeps its own momentum: only the sheet loses it. */
    @Test
    fun aFlickThatScrollsTheFormBackToItsTopKeepsItOpen() {
        openForm()
        scope.launch { formScroll.scrollTo(400) }
        compose.waitForIdle()

        dragDown("form", distance = 200f, millis = 40) { Offset(centerX, 200f) }

        assertEquals("the flick's momentum reached the top", 0, formScroll.value)
        assertStillOpenAndAtRest()
    }

    @Test
    fun aFlickDownOnTheTitleKeepsItOpen() {
        openForm()
        dragDown("title", distance = 400f, millis = 100) { center }
        assertStillOpenAndAtRest()
    }

    @Test
    fun aFlickDownOnTheDragHandleKeepsItOpen() {
        openForm()
        dragDown("title", distance = 400f, millis = 100) { Offset(centerX, -HANDLE_ROW_CENTER.toPx()) }
        assertStillOpenAndAtRest()
    }

    @Test
    fun aFlickDownBesideTheDragHandleKeepsItOpen() {
        openForm()
        dragDown("title", distance = 400f, millis = 100) { Offset(24.dp.toPx(), -HANDLE_ROW_CENTER.toPx()) }
        assertStillOpenAndAtRest()
    }

    @Test
    fun aTapWhileTheSheetIsStillMovingCounts() {
        openForm()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("form").performTouchInput {
            swipe(Offset(centerX, 200f), Offset(centerX, 600f), durationMillis = 3_000)
        }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        val moving = sheetState.requireOffset()
        assertTrue("the sheet is on its way back", moving > restingOffset)

        compose.onNodeWithTag("title").performTouchInput {
            down(center)
            advanceEventTime(48)
            up()
        }
        compose.mainClock.advanceTimeByFrame()
        assertTrue("the sheet moved during the tap", sheetState.requireOffset() < moving)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertTrue("the tap counted", titleTapped)
        assertStillOpenAndAtRest()
    }

    /** Material closes the sheet on a tap of the handle itself, which stays 48 dp wide. */
    @Test
    fun aTapBesideTheDragHandleDoesNothing() {
        openForm()
        compose.onNodeWithTag("title").performTouchInput {
            click(Offset(24.dp.toPx(), -HANDLE_ROW_CENTER.toPx()))
        }
        compose.waitForIdle()
        assertStillOpenAndAtRest()
    }

    /** Pulled down past half its height, then flicked back up: the finger's last word is to keep it. */
    @Test
    fun aFlickBackUpKeepsADraggedForm() {
        openForm()
        val title = compose.onNodeWithTag("title")
        title.performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 0.08f * sheetHeight()), delayMillis = 100) }
        }
        title.performTouchInput { repeat(4) { moveBy(Offset(0f, -60f)) } }
        assertTrue("still past half", sheetState.requireOffset() - restingOffset > sheetHeight() / 2)
        title.performTouchInput { up() }
        compose.waitForIdle()
        assertStillOpenAndAtRest()
    }

    @Test
    fun aFlickStillClosesASheetWithoutAForm() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                SpoilNotSheet(onDismissRequest = { dismissed = true }) {
                    Text("Sort by", Modifier.testTag("title").fillMaxWidth().height(300.dp))
                }
            }
        }
        compose.waitForIdle()
        dragDown("title", distance = 300f, millis = 100) { center }
        assertTrue("the sheet asked to close", dismissed)
    }

    @Test
    fun aTapOutsideClosesAShortForm() {
        openForm(lines = 6)
        // Anywhere above the sheet, the top of the screen included.
        for (y in listOf(150f, restingOffset / 2, restingOffset - 30f)) {
            dismissed = false
            compose.onNodeWithTag("title").performTouchInput {
                click(Offset(centerX, y - restingOffset - 2 * HANDLE_ROW_CENTER.toPx()))
            }
            compose.waitForIdle()
            assertTrue("a tap at $y asked to close", dismissed)
            scope.launch { sheetState.show() }
            compose.waitForIdle()
        }
    }

    @Test
    fun aDragPastHalfTheHeightClosesTheForm() {
        openForm()
        dragDown("form", distance = HALF_AND_A_BIT * sheetHeight(), millis = 3_000) { Offset(centerX, 100f) }
        assertTrue("the sheet asked to close", dismissed)
        assertFalse("the sheet closed", sheetState.isVisible)
    }

    @Test
    fun aDragOfTheTitlePastHalfTheHeightClosesTheForm() {
        openForm()
        dragDown("title", distance = HALF_AND_A_BIT * sheetHeight(), millis = 3_000) { center }
        assertTrue("the sheet asked to close", dismissed)
        assertFalse("the sheet closed", sheetState.isVisible)
    }

    /** The form fills the screen under the status bar, so its height is what is left below its resting place. */
    private fun sheetHeight(): Float = SCREEN_HEIGHT_PX - restingOffset

    private companion object {
        /** From the middle of the 48 dp drag handle's row down to the title under it. */
        val HANDLE_ROW_CENTER = 24.dp
        const val HALF_AND_A_BIT = 0.6f
        const val SCREEN_HEIGHT_PX = 891 * 3
    }
}
