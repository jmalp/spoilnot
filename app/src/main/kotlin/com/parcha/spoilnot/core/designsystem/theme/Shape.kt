package com.parcha.spoilnot.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** M3 defaults, except cards (medium) at 16 dp per DESIGN 6.4. Bottom sheets use extraLarge (28 dp). */
internal val SpoilNotShapes = Shapes(medium = RoundedCornerShape(16.dp))

/** Corner sizes (DESIGN 20.3). */
object SpoilNotCorners {
    /** The outside corners of a group of rows, a single row on its own, and all corners of a selected row. */
    val GroupOuter = 16.dp

    /** The corners where two rows of a group meet. */
    val GroupInner = 4.dp

    /** The outside corners of rows inside a highlight card. */
    val NestedOuter = 16.dp

    /** Cards, sheets and dialogs. */
    val Card = 28.dp

    /** Text fields and pickers: fully round at their 56 dp, and the same on a taller text area. */
    val Field = 28.dp

    /** Label chips. */
    val Chip = 8.dp

    /** The joined corners of a connected button group and of a stepper. */
    val Connected = 8.dp

    /** A filter chip that isn't chosen; a chosen one is fully round. */
    val FilterChip = 12.dp

    /** A recipe's card in the two-column list. */
    val RecipeCard = 12.dp

    /** A notice in the page, such as Offline. */
    val Banner = 16.dp

    /** The floating button. */
    val Fab = 16.dp

    /** A menu. */
    val Menu = 16.dp

    /** The items of a menu. */
    val MenuItem = 12.dp

    /** The snackbar. */
    val Snackbar = 4.dp
}

/**
 * Circular badge shape (Tactile Expressive redesign, DECISIONS): replaces the earlier asymmetric leaf corner badge
 * everywhere — recipe emblems, step numbers, account initials, accent card icons, and empty states.
 */
val LeafShape: Shape = CircleShape
