package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.motion.Motion
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText

/** Where a row sits in its group, which decides its corners (DESIGN 19.5). */
enum class SegmentPosition { Only, First, Middle, Last }

/** The position of row [index] in a group of [count] rows. */
fun segmentPosition(index: Int, count: Int): SegmentPosition {
    require(count > 0) { "A group has at least one row" }
    require(index in 0 until count) { "Row $index is outside a group of $count" }
    return when {
        count == 1 -> SegmentPosition.Only
        index == 0 -> SegmentPosition.First
        index == count - 1 -> SegmentPosition.Last
        else -> SegmentPosition.Middle
    }
}

/**
 * A row's shape: [outer] corners on the group's outside, [inner] corners where it meets the next row. A group then
 * reads as one rounded block cut by thin gaps, without dividers.
 */
fun segmentShape(
    position: SegmentPosition,
    outer: Dp = SpoilNotCorners.GroupOuter,
    inner: Dp = SpoilNotCorners.GroupInner,
): Shape = when (position) {
    SegmentPosition.Only -> RoundedCornerShape(outer)

    SegmentPosition.First -> RoundedCornerShape(
        topStart = outer,
        topEnd = outer,
        bottomEnd = inner,
        bottomStart = inner,
    )

    SegmentPosition.Middle -> RoundedCornerShape(inner)

    SegmentPosition.Last -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomEnd = outer, bottomStart = outer)
}

/** The gap between two rows of a group; lists use it as their item spacing inside a group. */
val ListGroupGap = 2.dp

/** The least height of a row with two lines; one-line rows use [ListSegmentMinHeightOneLine]. */
val ListSegmentMinHeight = 72.dp

/** The least height of a row with one line. */
val ListSegmentMinHeightOneLine = 56.dp

/**
 * One row of a group (DESIGN 19.5): the row surface in the shape for its [position], at least [minHeight] tall, its
 * [content] in a row with 12 dp between the parts.
 *
 * With [onClick] the whole row is the control and the ripple keeps to the row's shape; the caller gives it its
 * sentence for screen readers (DESIGN 6.8), and [onClickLabel] says what a tap does ("double tap to Edit"). Inside a
 * highlight card pass the nested row color and [SpoilNotCorners.NestedOuter]. A [selected] row is rounded on all its
 * corners, on `secondaryContainer` (DESIGN 20.3).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListSegment(
    position: SegmentPosition,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    color: Color = SpoilNotSurfaces.current.row,
    outerCorner: Dp = SpoilNotCorners.GroupOuter,
    minHeight: Dp = ListSegmentMinHeight,
    contentPadding: PaddingValues = PaddingValues(start = 12.dp),
    selected: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val innerCorner by animateDpAsState(
        targetValue = if (selected) outerCorner else SpoilNotCorners.GroupInner,
        animationSpec = Motion.fastSpatial(rememberReduceMotion()),
        label = "segment_inner_corner",
    )
    val shape = segmentShape(position, outer = outerCorner, inner = innerCorner)
    // Clipped before the click, so the ripple keeps to the row's corners.
    val click = when {
        onClick != null && onLongClick != null -> Modifier.clip(shape).combinedClickable(
            onClickLabel = onClickLabel,
            onClick = onClick,
            onLongClickLabel = onLongClickLabel,
            onLongClick = onLongClick,
        )

        onClick != null -> Modifier.clip(shape).clickable(onClickLabel = onClickLabel, onClick = onClick)

        else -> Modifier
    }
    Surface(
        modifier.fillMaxWidth().then(click),
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else color,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            Modifier.heightIn(min = minHeight).padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** The heading above a group of rows, 40 dp tall and a heading for screen readers too (DESIGN 6.8, 20.2). Sentence case. */
@Composable
fun GroupHeading(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Text(
        text,
        style = SpoilNotText.GroupHeading,
        color = color,
        modifier = modifier
            .heightIn(min = 40.dp)
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(horizontal = 8.dp)
            .semantics { heading() },
    )
}
