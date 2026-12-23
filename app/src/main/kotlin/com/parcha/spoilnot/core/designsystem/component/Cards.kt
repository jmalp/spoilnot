package com.parcha.spoilnot.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.core.designsystem.motion.Motion
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import com.parcha.spoilnot.core.designsystem.theme.LeafShape
import com.parcha.spoilnot.core.designsystem.theme.LocalAppSurfaces
import com.parcha.spoilnot.core.designsystem.theme.STATUS_TINT_ALPHA
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotStatus
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.designsystem.theme.StatusTone

/**
 * The one card a screen wants read first (DESIGN 19.8): Home's Needs attention, Plan's today, the account in Settings.
 * It is `primaryContainer` with 28 dp corners; rows inside it are nested [ListSegment]s.
 */
@Composable
fun HighlightCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/**
 * A card that suggests something (DESIGN 19.8), such as Use it up or the streak: `tertiaryContainer` with 28 dp
 * corners, its [content] in a row that starts with a [LeafBadge]. With [onClick] the whole card is the control.
 */
@Composable
fun AccentCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(SpoilNotCorners.Card)
    val color = MaterialTheme.colorScheme.tertiaryContainer
    val contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    val row: @Composable () -> Unit = {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
    if (onClick != null) {
        Surface(onClick, modifier.fillMaxWidth(), shape = shape, color = color, contentColor = contentColor) { row() }
    } else {
        Surface(modifier.fillMaxWidth(), shape = shape, color = color, contentColor = contentColor) { row() }
    }
}

/**
 * A card for content that isn't the screen's highlight (DESIGN 19.8), such as a chart or the appearance choices: the
 * `row` color with 28 dp corners, its [content] in a column with 12 dp between the parts. Text fields on it are on the
 * page's color, so they stand out from the card.
 */
@Composable
fun PlainCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surfaces = SpoilNotSurfaces.current
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = surfaces.row,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        // A field on the card takes the page's color: the field color is the row's own in light (step 8, the gate).
        CompositionLocalProvider(LocalAppSurfaces provides surfaces.copy(field = surfaces.page)) {
            Column(
                Modifier.padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(spacing),
                content = content,
            )
        }
    }
}

/**
 * Circular badge holding an icon, a letter or a number (Tactile Expressive, DESIGN 19.3).
 */
@Composable
fun LeafBadge(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color = MaterialTheme.colorScheme.onTertiaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.size(size).background(color, LeafShape), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}

/**
 * A crisp tinted status pill (Tactile Expressive) showing expiry or readiness wording in its fixed status tone.
 */
@Composable
fun StatusPill(text: String, tone: StatusTone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val color = SpoilNotStatus.colors.forTone(tone)
    val bg = if (tone == StatusTone.NoDate) {
        SpoilNotSurfaces.current.tile
    } else {
        color.copy(alpha = STATUS_TINT_ALPHA)
    }
    Row(
        modifier = modifier
            .background(bg, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        }
        Text(
            text = text,
            style = SpoilNotText.ChipLabel.copy(fontWeight = FontWeight.ExtraBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Tactile Expressive circular checkbox (replaces M3's 2 dp square box across Groceries, Pantry multi-select, and
 * Recipe checklists). Pass [onCheckedChange] = null when the enclosing row already handles `toggleable`.
 */
@Composable
fun CircularCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(
        targetValue = if (checked) colors.primary else Color.Transparent,
        label = "circle_check_fill",
    )
    val border by animateColorAsState(
        targetValue = if (checked) colors.primary else colors.outline,
        label = "circle_check_border",
    )
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.94f,
        animationSpec = Motion.fastSpatial(rememberReduceMotion()),
        label = "circle_check_scale",
    )
    val boxMod = if (onCheckedChange != null) {
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
    } else {
        modifier.size(maxOf(36.dp, size)).clearAndSetSemantics { }
    }
    Box(boxMod, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .background(fill, CircleShape)
                .border(2.dp, border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    modifier = Modifier.size(size * CHECK_SHARE),
                )
            }
        }
    }
}

/** A 15 dp check in the 22 dp circle. */
private const val CHECK_SHARE = 15f / 22f
