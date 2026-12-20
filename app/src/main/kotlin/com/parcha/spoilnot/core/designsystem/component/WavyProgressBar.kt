package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * Material 3 Expressive wavy progress indicator used for live shopping progress (In-Store Mode) and Cook Mode timers
 * & step progress. Honors [rememberReduceMotion]: when motion is reduced, draws a calm static wave.
 */
@Composable
fun WavyProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    height: Dp = 12.dp,
    strokeWidth: Dp = 4.dp,
    animate: Boolean = true,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val reduceMotion = rememberReduceMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reduceMotion) tween(0) else tween(280),
        label = "wavy_progress",
    )
    val phase = if (animate && !reduceMotion && clamped > 0f && clamped < 1f) {
        val infinite = rememberInfiniteTransition(label = "wavy_phase")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "phase",
        ).value
    } else {
        0f
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f) },
    ) {
        val strokePx = strokeWidth.toPx()
        val cy = size.height / 2f
        val startX = strokePx / 2f
        val endX = (size.width - strokePx / 2f).coerceAtLeast(startX)
        val span = (endX - startX).coerceAtLeast(1f)
        val fillEndX = startX + span * animatedProgress

        // Flat background track beyond the wave.
        if (animatedProgress < 1f) {
            val trackStart = (fillEndX + strokePx).coerceAtMost(endX)
            drawLine(
                color = trackColor,
                start = Offset(trackStart, cy),
                end = Offset(endX, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        // Expressive sine wave for the completed portion.
        if (animatedProgress > 0.005f) {
            val amplitude = ((size.height - strokePx) / 2f).coerceIn(1.5f, 4.dp.toPx())
            val wavelength = 24.dp.toPx()
            val path = Path()
            val stepPx = 3f
            var x = startX
            var first = true
            while (x <= fillEndX) {
                val angle = ((x - startX) / wavelength) * (2.0 * PI) - phase
                val y = cy + (sin(angle) * amplitude).toFloat()
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += stepPx
            }
            if (fillEndX > startX) {
                val endAngle = ((fillEndX - startX) / wavelength) * (2.0 * PI) - phase
                path.lineTo(fillEndX, cy + (sin(endAngle) * amplitude).toFloat())
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}
