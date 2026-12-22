package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A pushed screen's title (DESIGN 20.6): large under the bar, then in the bar once it has scrolled away. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PushedScaffoldTest {
    @get:Rule
    val compose = createComposeRule()

    private var backs = 0

    private fun show(rows: Int, title: String = "Settings", fontScale: Float = 1f) = compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                PushedScaffold(title = title, onBack = { backs++ }) { padding ->
                    LazyColumn(Modifier.padding(padding).fillMaxSize().testTag("list")) {
                        items(rows) { Text("Row $it", Modifier.height(72.dp)) }
                    }
                }
            }
        }
    }

    private fun titles() = compose.onAllNodes(isHeading() and hasText("Settings"))

    private fun titleTop() = compose.onNodeWithText("Settings").getUnclippedBoundsInRoot().top

    @Test
    fun theTitleStartsUnderTheBarAndMovesIntoItWhenItScrollsAway() {
        show(rows = 40)
        titles().assertCountEquals(1)
        assertTrue("the large title is under the 64 dp bar", titleTop() >= 64.dp)

        compose.onNodeWithTag("list").performTouchInput { swipeUp() }
        compose.waitForIdle()
        // Read once, and now in the bar.
        titles().assertCountEquals(1)
        compose.onNodeWithText("Settings").assertIsDisplayed()
        assertTrue("the title is in the bar", titleTop() < 64.dp)

        repeat(3) { compose.onNodeWithTag("list").performTouchInput { swipeDown() } }
        compose.waitForIdle()
        titles().assertCountEquals(1)
        assertTrue("the large title is back at the top of the list", titleTop() >= 64.dp)
    }

    @Test
    fun theContentStartsUnderTheTitleAndBackStaysInReach() {
        show(rows = 40)
        val title = compose.onNodeWithText("Settings").getUnclippedBoundsInRoot()
        assertTrue(compose.onNodeWithText("Row 0").getUnclippedBoundsInRoot().top >= title.bottom)
        compose.onNodeWithTag("list").performTouchInput { swipeUp() }
        compose.onNode(hasContentDescription("Back")).performClick()
        assertEquals(1, backs)
    }

    @Test
    fun aLongNameAtLargeTextIsWholeAboveTheContent() {
        val name = "The Rivera and Montgomery family kitchen"
        show(rows = 40, title = name, fontScale = 2f)
        val title = compose.onNodeWithText(name)
        val layouts = mutableListOf<TextLayoutResult>()
        title.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertFalse("no line of the name is cut", layouts.single().hasVisualOverflow)
        assertTrue(
            compose.onNodeWithText("Row 0").getUnclippedBoundsInRoot().top >= title.getUnclippedBoundsInRoot().bottom,
        )

        compose.onNodeWithTag("list").performTouchInput { swipeUp() }
        compose.waitForIdle()
        val inBar = compose.onNodeWithText(name).getUnclippedBoundsInRoot()
        assertTrue("in the bar it takes one line", inBar.bottom - inBar.top < 64.dp)
    }
}
