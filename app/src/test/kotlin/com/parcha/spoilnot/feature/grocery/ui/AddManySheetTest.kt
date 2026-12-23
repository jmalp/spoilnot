package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.captureRoboImage
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import com.parcha.spoilnot.feature.grocery.domain.AddMany
import com.parcha.spoilnot.feature.grocery.domain.ManyLine
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "Add several items" (DESIGN 5.3): check the list, fix what was misheard, add everything in one tap. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AddManySheetTest {
    @get:Rule
    val compose = createComposeRule()

    private var added: List<String>? = null

    private fun show(lines: List<ManyLine>, onList: Set<String> = emptySet()) = compose.setContent {
        SpoilNotTheme(darkTheme = false, colorTheme = ColorTheme.SpoilNot) {
            Surface { AddManyForm(lines, emptyList(), onAdd = { added = it }, onList = onList) }
        }
    }

    private fun line(text: String) = compose.onNode(hasTestTag("many_line") and hasText(text))

    @Test
    fun unsureItemsAndOnesOnTheListStartUnchecked() {
        val said = "so i would like to add to the list eggs, 2 breads, milk and, well I am not sure, maybe oil"
        show(AddMany.spoken(said, emptyList()), onList = setOf("milk"))
        line("Eggs").assertIsOn()
        line("Oil").assertIsOff()
        line("Milk").assertIsOff()
        compose.onRoot().captureRoboImage("add_many_light_font1.png")
        compose.onNodeWithTag("add_many_confirm").performClick()
        assertEquals(listOf("eggs", "2 breads"), added)
    }

    @Test
    fun typedItemsJoinTheListAndCanBeChanged() {
        show(emptyList())
        compose.onNodeWithTag("add_many_confirm").assertIsNotEnabled()
        compose.onNodeWithTag("add_many_field").performTextInput("milk, eggs")
        compose.onNodeWithTag("add_many_read").performClick()
        compose.onNodeWithContentDescription("Change what eggs is added as").performClick()
        compose.onNodeWithTag("many_line_field").performTextReplacement("12 eggs")
        compose.onNodeWithText("Save").performClick()
        line("Milk").performClick()
        compose.onNodeWithTag("add_many_confirm").performClick()
        assertEquals(listOf("12 eggs"), added)
    }

    @Test
    fun talkWithoutItemsSaysSo() {
        show(emptyList())
        compose.onNodeWithTag("add_many_field").performTextInput("um okay")
        compose.onNodeWithTag("add_many_read").performClick()
        compose.onNodeWithText("No items in that. Try again, or type them.").assertExists()
    }
}
