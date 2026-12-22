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
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * Material 3 Expressive's wavy progress bar (DESIGN 20.6), for the month's percentage, live shopping progress (In-Store
 * Mode) and Cook Mode's timers: a 4 dp stroke, a wave 40 dp long and 3 dp high, a 4 dp gap, and a dot at the end. Honors [rememberReduceMotion]: when motion is reduced, draws a calm static wave.
 */
@Composable
fun WavyProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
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
            .height(StrokeWidth + WaveAmplitude * 2)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f) },
    ) {
        val strokePx = StrokeWidth.toPx()
        val cy = size.height / 2f
        val startX = strokePx / 2f
        val endX = (size.width - strokePx / 2f).coerceAtLeast(startX)
        val span = (endX - startX).coerceAtLeast(1f)
        val fillEndX = startX + span * animatedProgress

        // The flat track after the wave: both have round ends, so the gap starts half a stroke later on each side.
        if (animatedProgress < 1f) {
            val trackStart = if (animatedProgress > 0.005f) fillEndX + strokePx + TrackGap.toPx() else startX
            if (trackStart < endX) {
                drawLine(
                    color = trackColor,
                    start = Offset(trackStart, cy),
                    end = Offset(endX, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(color = color, radius = strokePx / 2f, center = Offset(endX, cy))
        }

        // Expressive sine wave for the completed portion.
        if (animatedProgress > 0.005f) {
            val amplitude = WaveAmplitude.toPx()
            val wavelength = Wavelength.toPx()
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

private val StrokeWidth = 4.dp
private val Wavelength = 40.dp
private val WaveAmplitude = 3.dp

/** Between the wave's end and the track. */
private val TrackGap = 4.dp
