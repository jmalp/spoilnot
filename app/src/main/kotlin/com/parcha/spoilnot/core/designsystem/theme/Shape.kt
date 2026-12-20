package com.parcha.spoilnot.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** M3 defaults, except cards (medium) at 16 dp per DESIGN 6.4. Bottom sheets use extraLarge (28 dp). */
internal val SpoilNotShapes = Shapes(medium = RoundedCornerShape(16.dp))

/** Corner sizes of the Tactile Expressive look (DESIGN 19.3). */
object SpoilNotCorners {
    /** The outside corners of a group of rows, and a single row on its own. */
    val GroupOuter = 20.dp

    /** The corners where two rows of a group meet. */
    val GroupInner = 6.dp

    /** The outside corners of rows inside a highlight card. */
    val NestedOuter = 18.dp

    /** Plain and accent cards. */
    val Card = 24.dp

    /** Highlight cards, sheets, dialogs, and the unified bottom search card. */
    val Highlight = 28.dp

    /** Text fields and pickers. */
    val Field = 16.dp

    /** Label chips. */
    val Chip = 8.dp

    /** The joined corners of a connected button group. */
    val Connected = 8.dp

    /** A filter chip that isn't chosen; a chosen one is fully round. */
    val FilterChip = 12.dp
}

/**
 * Circular badge shape (Tactile Expressive redesign, DECISIONS): replaces the earlier asymmetric leaf corner badge
 * everywhere — recipe emblems, step numbers, account initials, accent card icons, and empty states.
 */
val LeafShape: Shape = CircleShape
