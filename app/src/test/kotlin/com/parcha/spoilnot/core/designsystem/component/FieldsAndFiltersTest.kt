package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The text field, search field and filter chip (DESIGN 20.6), as screen readers and taps meet them. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FieldsAndFiltersTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aFieldIsReadWithItsLabelItsValueAndItsMessage() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                var name by remember { mutableStateOf("") }
                SpoilNotTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Name",
                    helper = "Shown to people in your household",
                    modifier = Modifier.testTag("field"),
                )
            }
        }
        // One node: the label and the helper are read with what is typed, as Material's fields are.
        compose.onNode(hasSetTextAction() and hasText("Name")).assertTextContains("Shown to people in your household")
        compose.onNodeWithTag("field").performTextInput("Rice")
        compose.onNodeWithTag("field").assertTextContains("Rice").assertTextContains("Name")
    }

    @Test
    fun aFieldIs56DpTallWithItsLabelInside() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                SpoilNotTextField(value = "Rice", onValueChange = {
                }, label = "Name", modifier = Modifier.testTag("field"))
            }
        }
        compose.onNodeWithTag("field").assertHeightIsEqualTo(56.dp)
        val field = compose.onNodeWithTag("field").getUnclippedBoundsInRoot()
        val label = compose.onNodeWithText("Name", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals("the label starts 24 dp in", 24f, (label.left - field.left).value, 0.5f)
        assertTrue(
            "the label is inside the field, at its top",
            label.top > field.top && label.bottom < field.bottom - 20.dp,
        )
    }

    @Test
    fun tappingTheLabelFocusesTheField() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                SpoilNotTextField(value = "", onValueChange = {}, label = "Name", modifier = Modifier.testTag("field"))
            }
        }
        compose.onNodeWithText("Name", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("field").assertIsFocused()
    }

    @Test
    fun aWrongFieldSaysSoToScreenReadersAndShowsTheMessage() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                SpoilNotTextField(
                    value = "",
                    onValueChange = {},
                    label = "Name",
                    helper = "Not shown while wrong",
                    error = "Enter a name.",
                    modifier = Modifier.testTag("field"),
                )
            }
        }
        compose.onNodeWithTag("field")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Enter a name."))
            .assertTextContains("Enter a name.")
        compose.onNodeWithText("Not shown while wrong", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun theSearchFieldIsNamedByItsPlaceholderAndClears() {
        var value = ""
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                var text by remember { mutableStateOf("") }
                SearchField(
                    value = text,
                    onValueChange = {
                        text = it
                        value = it
                    },
                    placeholder = "Search pantry",
                    clearLabel = "Clear",
                    modifier = Modifier.testTag("search"),
                )
            }
        }
        compose.onNode(hasSetTextAction() and hasText("Search pantry")).performTextInput("milk")
        assertEquals("milk", value)
        compose.onNode(hasContentDescription("Clear")).performClick()
        assertEquals("", value)
        compose.onNode(hasContentDescription("Clear")).assertDoesNotExist()
    }

    @Test
    fun aFilterChipSaysItIsSelectedAndDrawsNoCheckMark() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                var chosen by remember { mutableStateOf(false) }
                Column {
                    SpoilNotFilterChip("Fridge", chosen, onClick = { chosen = !chosen }, Modifier.testTag("chip"))
                }
            }
        }
        val width = compose.onNodeWithTag("chip").getUnclippedBoundsInRoot().width
        // Material's chip underneath: a checkbox that is selected or not.
        compose.onNodeWithTag("chip")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assertIsNotSelected()
        compose.onNodeWithTag("chip").performClick()
        compose.onNodeWithTag("chip").assertIsSelected()
        // A check mark would make the chosen chip wider (DESIGN 20.6).
        compose.onNodeWithTag("chip").assertWidthIsEqualTo(width)
    }

    @Test
    fun aChoiceChipOnASheetKeepsItsCheckMark() {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
                var chosen by remember { mutableStateOf(false) }
                Column {
                    SpoilNotChoiceChip("Jordan", chosen, onClick = { chosen = !chosen }, Modifier.testTag("chip"))
                }
            }
        }
        val width = compose.onNodeWithTag("chip").assertIsNotSelected().getUnclippedBoundsInRoot().width
        compose.onNodeWithTag("chip").performClick().assertIsSelected()
        assertTrue(
            "the check mark makes the chosen chip wider",
            compose.onNodeWithTag("chip").getUnclippedBoundsInRoot().width > width,
        )
    }

    private fun showStepper(
        showName: Boolean,
        error: String? = null,
        onSteps: (Int) -> Unit = {
        },
    ) = compose.setContent {
        SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) {
            var amount by remember { mutableStateOf("1") }
            QuantityStepper(
                value = amount,
                onValueChange = { amount = it },
                name = "Keep at least",
                onMinus = { onSteps(-1) },
                onPlus = { onSteps(1) },
                error = error,
                showName = showName,
                modifier = Modifier.testTag("stepper"),
            )
        }
    }

    @Test
    fun aStepperIsTypedInSteppedAndReadWithItsName() {
        val steps = mutableListOf<Int>()
        showStepper(showName = false, onSteps = { steps += it })
        // The name isn't drawn, and screen readers still hear it with the amount.
        compose.onNodeWithTag("stepper").assertTextContains("Keep at least").assertTextContains("1")
        compose.onNodeWithTag("stepper").assertHeightIsEqualTo(56.dp)
        compose.onNodeWithTag("stepper").performTextReplacement("0.5")
        compose.onNodeWithTag("stepper").assertTextContains("0.5")
        compose.onNode(hasContentDescription("Remove 1")).performClick()
        compose.onNode(hasContentDescription("Add 1")).performClick()
        assertEquals(listOf(-1, 1), steps)
    }

    @Test
    fun aSteppersNameIsCenteredOverIt() {
        showStepper(showName = true)
        val stepper = compose.onNodeWithTag("stepper").getUnclippedBoundsInRoot()
        val name = compose.onNodeWithText("Keep at least", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals((stepper.left + stepper.right).value / 2, (name.left + name.right).value / 2, 0.5f)
        // Read once, not once for the drawn name and once for the field.
        compose.onAllNodesWithText("Keep at least", useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun aWrongAmountSaysSoToScreenReadersAndShowsTheMessage() {
        showStepper(showName = false, error = "Enter an amount.")
        compose.onNodeWithTag("stepper")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Enter an amount."))
            .assertTextContains("Enter an amount.")
    }
}
