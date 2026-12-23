package com.parcha.spoilnot.feature.home.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.TonalButton
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.motion.Motion
import com.parcha.spoilnot.core.designsystem.motion.rememberReduceMotion
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import com.parcha.spoilnot.feature.pantry.ui.icon
import com.parcha.spoilnot.feature.pantry.ui.label

/** A card in one color of the theme (DESIGN 20.4), its content 12 dp in from the top and the bottom. */
@Composable
internal fun ColorCard(
    color: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = color,
        contentColor = contentColor,
    ) {
        Column(Modifier.padding(horizontal = horizontalPadding, vertical = 12.dp), content = content)
    }
}

/** Nothing to show: a compact plain card with an icon, the title and one line (after v1). */
@Composable
internal fun CalmCard(
    title: String,
    message: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    footer: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = SpoilNotSurfaces.current.row,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(title, style = SpoilNotText.RowTitle, modifier = Modifier.semantics { heading() })
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            footer?.invoke()
        }
    }
}

/** A plain card (DESIGN 20.8): the row surface, an icon and a title, and its content. */
@Composable
private fun PlainCard(title: String, icon: ImageVector, tag: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth().testTag(tag),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = SpoilNotSurfaces.current.row,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = SpoilNotText.SectionTitle, modifier = Modifier.weight(1f).semantics { heading() })
            }
            content()
        }
    }
}

/** A card's filled button: `primary`, fully round, 48 dp (DESIGN 19.9). */
@Composable
private fun CardButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Text(text, style = SpoilNotText.ButtonMedium)
    }
}

/** Quick-start actions for a brand-new empty household. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StartHereCard(navigation: HomeNavigation) {
    PlainCard(
        title = stringResource(R.string.home_start_here_title),
        icon = Icons.Rounded.Add,
        tag = "card_home_start_here",
    ) {
        Text(
            stringResource(R.string.home_start_here_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TonalButton(
                text = stringResource(R.string.action_add_item),
                onClick = { navigation.openPantry(PantryFilter.All) },
                icon = Icons.Rounded.Add,
            )
            TonalButton(
                text = stringResource(R.string.tab_shop),
                onClick = navigation.openGroceries,
                icon = Icons.AutoMirrored.Rounded.ListAlt,
            )
            TonalButton(
                text = stringResource(R.string.tab_recipes),
                onClick = navigation.openRecipes,
                icon = Icons.AutoMirrored.Outlined.MenuBook,
            )
        }
    }
}

/** Shown to the owner while someone is waiting for approval (DESIGN 5.6). */
@Composable
internal fun JoinRequestsCard(count: Int, onReview: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth().testTag("card_home_join_requests"),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        val text = @Composable { textModifier: Modifier ->
            Row(textModifier, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(Icons.Rounded.GroupAdd, contentDescription = null)
                Text(pluralStringResource(R.plurals.home_join_requests, count, count), style = SpoilNotText.RowTitle)
            }
        }
        val button = @Composable { CardButton(stringResource(R.string.action_review), onReview) }
        // From 1.5× text the button goes under the sentence; beside it, the sentence broke one syllable per line
        // (review A11Y-04).
        if (isLargeText()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                text(Modifier)
                Box(Modifier.align(Alignment.End)) { button() }
            }
        } else {
            Row(
                Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                text(Modifier.weight(1f))
                button()
            }
        }
    }
}

/** "Did you cook Pancakes?" (DESIGN 5.9). */
@Composable
internal fun CookedQuestionCard(title: String, onYes: () -> Unit, onNo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ColorCard(colors.primaryContainer, colors.onPrimaryContainer, Modifier.testTag("card_home_cooked")) {
        Text(
            stringResource(R.string.home_cooked_question, title),
            style = SpoilNotText.SectionTitle,
            modifier = Modifier.semantics { heading() },
        )
        Text(stringResource(R.string.home_cooked_help), style = SpoilNotText.RowSupporting)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CardButton(stringResource(R.string.home_cooked_yes), onYes, Modifier.testTag("home_cooked_yes"))
            TextButton(onNo, Modifier.heightIn(min = 48.dp).testTag("home_cooked_no")) {
                Text(
                    stringResource(R.string.home_cooked_no),
                    style = SpoilNotText.ButtonMedium,
                    color = colors.onPrimaryContainer,
                )
            }
        }
    }
}

/** Shown on the first load only (DESIGN 6.7); one shared transition and graphicsLayer alpha, still on reduce motion. */
@Composable
internal fun SkeletonCards() {
    val reduceMotion = rememberReduceMotion()
    val alphaState = if (reduceMotion) {
        null
    } else {
        rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 0.4f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                tween(Motion.SKELETON_PULSE_MS, easing = LinearEasing),
                RepeatMode.Reverse,
            ),
            label = "skeleton alpha",
        )
    }
    val bar = SpoilNotSurfaces.current.tile
    repeat(4) {
        Surface(
            Modifier.fillMaxWidth().testTag("home_skeleton"),
            shape = RoundedCornerShape(SpoilNotCorners.Card),
            color = SpoilNotSurfaces.current.row,
        ) {
            Column(
                Modifier.padding(16.dp).graphicsLayer { alpha = alphaState?.value ?: 0.6f },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.fillMaxWidth(0.4f).height(20.dp).background(bar, MaterialTheme.shapes.small))
                Box(Modifier.fillMaxWidth(0.9f).height(16.dp).background(bar, MaterialTheme.shapes.small))
                Box(Modifier.fillMaxWidth(0.7f).height(16.dp).background(bar, MaterialTheme.shapes.small))
            }
        }
    }
}
