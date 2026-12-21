package com.parcha.spoilnot.feature.pantry.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * How a date reads (DESIGN 5.2): with its day whenever it is this year or within six months, so food bought in late
 * December doesn't all read "Jan 2027" (review UI-01); the month and year only for dates further off. The date field
 * always shows the full date.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS")
class PantryDatesTest {
    @get:Rule
    val compose = createComposeRule()

    private val december21 = LocalDate.of(2026, 12, 21)

    @Test
    fun aDateEarlyNextYearKeepsItsDay() {
        assertEquals("Jan 4", formatDate(LocalDate.of(2027, 1, 4), december21))
        assertEquals("Jan 21", formatDate(LocalDate.of(2027, 1, 21), december21))
        assertEquals("Jun 21", formatDate(LocalDate.of(2027, 6, 21), december21))
    }

    @Test
    fun aDateInAnotherYearMoreThanSixMonthsOffShowsTheMonthAndYear() {
        assertEquals("Jun 2027", formatDate(LocalDate.of(2027, 6, 22), december21))
        assertEquals("Aug 2027", formatDate(LocalDate.of(2027, 8, 14), december21))
    }

    @Test
    fun aDateThisYearShowsItsDayHoweverFarOff() {
        assertEquals("Nov 20", formatDate(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun theDateFieldShowsAFarOffDateWithItsDayAndYear() {
        field(LocalDate.of(2027, 8, 14))
        compose.onNodeWithText("Aug 14, 2027", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun theDateFieldShowsTheFullDateOnceWhenItsStatusIsTheDate() {
        field(LocalDate.of(2027, 1, 4))
        compose.onNodeWithText("Jan 4, 2027", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun theDateFieldShowsTheFullDateAndAStatusInWords() {
        field(LocalDate.of(2026, 12, 24))
        compose.onNodeWithText("Dec 24, 2026 · Expires in 3 days", useUnmergedTree = true).assertIsDisplayed()
    }

    private fun field(value: LocalDate) {
        compose.setContent {
            SpoilNotTheme(colorTheme = ColorTheme.SpoilNot) { ExpiryField(value, december21, onChange = {}) }
        }
    }
}
