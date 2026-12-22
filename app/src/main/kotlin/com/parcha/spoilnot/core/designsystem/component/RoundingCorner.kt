package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.parcha.spoilnot.core.designsystem.motion.Motion
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion

/** A corner on its way from [rest] to fully round; [fraction] goes a little past 0 and 1 while the spring settles. */
private data class RoundingCorner(private val rest: Dp, private val fraction: Float) : CornerSize {
    override fun toPx(shapeSize: Size, density: Density): Float {
        val restPx = with(density) { rest.toPx() }
        return (restPx + (shapeSize.minDimension / 2 - restPx) * fraction).coerceAtLeast(0f)
    }
}

/** A corner of a chip or a connected button, which springs to fully round when the button is [chosen] (DESIGN 20.5). */
@Composable
internal fun roundingCorner(chosen: Boolean, rest: Dp): CornerSize {
    val fraction by animateFloatAsState(
        targetValue = if (chosen) 1f else 0f,
        animationSpec = Motion.fastSpatial(rememberReduceMotion()),
        label = "rounding_corner",
    )
    return RoundingCorner(rest, fraction)
}
