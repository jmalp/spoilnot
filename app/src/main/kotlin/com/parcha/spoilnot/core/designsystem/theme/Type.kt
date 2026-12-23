package com.parcha.spoilnot.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.parcha.spoilnot.R

private fun manrope(weight: FontWeight) = Font(
    resId = R.font.manrope,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Manrope, bundled as one variable font (no runtime downloads); licence in About's list (app/aboutlibraries). */
val Manrope =
    FontFamily(
        manrope(FontWeight.Normal),
        manrope(FontWeight.Medium),
        manrope(FontWeight.SemiBold),
        manrope(FontWeight.Bold),
        manrope(FontWeight.ExtraBold),
    )

private fun text(weight: FontWeight, size: Int, lineHeight: Int, letterSpacing: Double = 0.0) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
)

/**
 * The app's text styles (DESIGN 20.2), beside Material's scale: its sizes, in heavier weights. Sizes are sp, so they
 * follow the phone's text size like every other style.
 */
object SpoilNotText {
    /** A tab's title, and a pushed screen's title once it has scrolled into the bar. */
    val ScreenTitle = text(FontWeight.ExtraBold, size = 22, lineHeight = 28, letterSpacing = -0.2)

    /** A pushed screen's large title, a recipe's name and the invite code. */
    val PushedTitle = text(FontWeight.ExtraBold, size = 28, lineHeight = 36, letterSpacing = -0.3)

    /** The line under a screen's title, such as Plan's "This week". */
    val ScreenEyebrow = text(FontWeight.Medium, size = 14, lineHeight = 20)

    /** The heading of a group of rows. */
    val GroupHeading = text(FontWeight.Bold, size = 16, lineHeight = 24)

    /** A row's name. */
    val RowTitle = text(FontWeight.Bold, size = 16, lineHeight = 24)

    /** What is still to get, in store mode (DESIGN 20.15). */
    val StoreRowTitle = text(FontWeight.Bold, size = 22, lineHeight = 28)

    /** A row's second line. */
    val RowSupporting = text(FontWeight.Medium, size = 14, lineHeight = 20)

    /** The status words in a row's second line. */
    val RowStatus = text(FontWeight.ExtraBold, size = 14, lineHeight = 20)

    /** The heading of a section on the page or of a plain card, such as a recipe's Ingredients. */
    val SectionTitle = text(FontWeight.ExtraBold, size = 22, lineHeight = 28, letterSpacing = -0.2)

    /** The title of a highlight card. */
    val CardTitle = text(FontWeight.ExtraBold, size = 24, lineHeight = 32, letterSpacing = -0.2)

    /** The one large number of a screen: Your kitchen's percentage and cook mode's timer. */
    val BigNumber = text(FontWeight.ExtraBold, size = 57, lineHeight = 64, letterSpacing = -1.5)

    /** The number of a card, such as Home's percentage. */
    val AccentNumber = text(FontWeight.ExtraBold, size = 36, lineHeight = 44, letterSpacing = -0.5)

    /** Cook mode's step, read from across the kitchen. */
    val StepText = text(FontWeight.ExtraBold, size = 32, lineHeight = 40, letterSpacing = -0.3)

    /**
     * The app's name on Welcome, in Fredoka (after v1, step 8). A getter: [Fredoka] is declared further down this
     * file, so it may not be set yet while this object is first made.
     */
    val Wordmark: TextStyle
        get() = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 57.sp, lineHeight = 64.sp)

    /** The label of a 56 dp button and of the floating button. */
    val ButtonLarge = text(FontWeight.Bold, size = 16, lineHeight = 24)

    /** The label of a smaller button, a filter chip, a connected button and a menu item, and a control's label. */
    val ButtonMedium = text(FontWeight.Bold, size = 14, lineHeight = 20)

    /** The text of a label chip, a navigation item and a badge. */
    val ChipLabel = text(FontWeight.Bold, size = 12, lineHeight = 16)

    /** A sheet's title, such as Add item. */
    val SheetTitle = text(FontWeight.ExtraBold, size = 24, lineHeight = 32, letterSpacing = -0.2)

    /** A dialog's title. */
    val DialogTitle = text(FontWeight.ExtraBold, size = 24, lineHeight = 32, letterSpacing = -0.2)

    /** The label inside a text field or a picker, over its value. */
    val FieldLabel = text(FontWeight.Bold, size = 12, lineHeight = 16)

    /** What is typed in a text field, a picker's value and a stepper's amount. */
    val FieldText = text(FontWeight.SemiBold, size = 16, lineHeight = 24)
}

/**
 * Fredoka (after v1), a rounded display face bundled as a static SemiBold subset (DESIGN 6.4), for the app's name on
 * the welcome screen only; everything else stays Manrope. Its licence is in About's list (app/aboutlibraries).
 */
val Fredoka =
    FontFamily(
        Font(
            resId = R.font.fredoka,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.SemiBold.weight)),
        ),
    )

private val Default = Typography()

private fun TextStyle.manrope() = copy(fontFamily = Manrope)

internal val SpoilNotTypography =
    Typography(
        displayLarge = Default.displayLarge.manrope(),
        displayMedium = Default.displayMedium.manrope(),
        displaySmall = Default.displaySmall.manrope(),
        headlineLarge = Default.headlineLarge.manrope(),
        headlineMedium = Default.headlineMedium.manrope(),
        headlineSmall = Default.headlineSmall.manrope(),
        titleLarge = Default.titleLarge.manrope(),
        titleMedium = Default.titleMedium.manrope(),
        titleSmall = Default.titleSmall.manrope(),
        bodyLarge = Default.bodyLarge.manrope(),
        bodyMedium = Default.bodyMedium.manrope(),
        bodySmall = Default.bodySmall.manrope(),
        labelLarge = Default.labelLarge.manrope(),
        labelMedium = Default.labelMedium.manrope(),
        labelSmall = Default.labelSmall.manrope(),
    )
