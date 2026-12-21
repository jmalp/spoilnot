package com.parcha.spoilnot.feature.recipes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.LabelChip
import com.parcha.spoilnot.core.designsystem.component.LabelChipKind
import com.parcha.spoilnot.core.designsystem.component.StatusPill
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.designsystem.theme.StatusTone
import com.parcha.spoilnot.feature.pantry.domain.NameKey
import com.parcha.spoilnot.feature.recipes.domain.Recipe
import com.parcha.spoilnot.feature.recipes.domain.RecipeStockMatch

/**
 * How big a recipe's letter is drawn without a photo: its leaf's size, the letter in it, and how far above the
 * block's bottom it sits ([bottom]; centered when null).
 */
enum class RecipeLetterSize(val leaf: Dp, val letter: Int, val bottom: Dp?) {
    /** A card in the recipe box. */
    Card(68.dp, 30, null),

    /** The block at the top of a recipe: low, clear of the round buttons and above the page that overlaps it. */
    Header(96.dp, 44, 44.dp),
}

/**
 * A remote image cached on the device; missing or failed images show a placeholder (DESIGN 11.6). Without a photo
 * (DESIGN 19.12) the placeholder is a block in one of the theme's container colors with the recipe's first letter in
 * a leaf of the matching strong color, chosen by the title so each recipe keeps its color.
 */
@Composable
fun RecipeImage(
    url: String?,
    modifier: Modifier = Modifier,
    title: String? = null,
    letterSize: RecipeLetterSize = RecipeLetterSize.Card,
) {
    val hasTitle = !title.isNullOrBlank()
    val colors = MaterialTheme.colorScheme
    val backdrops = listOf(colors.primaryContainer, colors.secondaryContainer, colors.tertiaryContainer)
    val culinaryIcons = listOf(
        Icons.Rounded.RestaurantMenu,
        Icons.Rounded.SoupKitchen,
        Icons.Rounded.LocalFireDepartment,
        Icons.Rounded.Bolt,
        Icons.Rounded.Schedule,
    )
    val hash = if (hasTitle) NameKey.of(title).hashCode() else 0
    val block = if (hasTitle) backdrops[Math.floorMod(hash, backdrops.size)] else colors.surfaceContainerHigh
    val badgeIcon = if (hasTitle) {
        culinaryIcons[Math.floorMod(hash, culinaryIcons.size)]
    } else {
        Icons.AutoMirrored.Outlined.MenuBook
    }
    val placeholder = @Composable {
        Box(
            Modifier.fillMaxSize().background(block).padding(bottom = letterSize.bottom ?: 0.dp),
            contentAlignment = if (letterSize.bottom != null) Alignment.BottomCenter else Alignment.Center,
        ) {
            if (hasTitle) {
                Box(
                    Modifier
                        .size(letterSize.leaf)
                        .background(colors.primary, CircleShape)
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        badgeIcon,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(letterSize.leaf * 0.48f),
                    )
                }
            } else {
                Icon(
                    badgeIcon,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
    if (url == null) {
        Box(modifier) { placeholder() }
    } else {
        Box(modifier) {
            placeholder()
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** "1 hr 15 min", or null when the time is unknown. */
@Composable
fun durationText(minutes: Int?): String? {
    if (minutes == null) return null
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> stringResource(R.string.recipe_minutes, m)
        m == 0 -> stringResource(R.string.recipe_hours, h)
        else -> stringResource(R.string.recipe_hours_minutes, h, m)
    }
}

/** The height of a card's picture or letter block (DESIGN 19.12). */
private val CardImageHeight = 120.dp

/**
 * A card in the recipe box (DESIGN 5.5, 19.8): a plain card with the photo or the letter in a leaf, the title and the
 * total time, and the favorite star in a round button over the picture.
 */
@Composable
fun RecipeCard(
    recipe: Recipe,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    planned: Boolean = false,
    stockMatch: RecipeStockMatch? = null,
    showExpiring: Boolean = false,
) {
    val time = durationText(recipe.content.totalMinutes)
    Surface(
        onClick = onOpen,
        modifier = modifier.testTag("recipe_card"),
        shape = RoundedCornerShape(SpoilNotCorners.Card),
        color = SpoilNotSurfaces.current.row,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
    ) {
        Column {
            Box {
                RecipeImage(
                    recipe.content.imageUrl,
                    Modifier.fillMaxWidth().height(CardImageHeight),
                    recipe.title,
                )
                FavoriteToggle(
                    favorite = recipe.favorite,
                    onToggle = onToggleFavorite,
                    round = true,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                )
            }
            Column(
                Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    recipe.title,
                    style = SpoilNotText.RowTitle,
                    // Two lines on every card, and the time row's space kept, so cards side by side match (after v1).
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (time == null && !planned) {
                        Text(" ", style = SpoilNotText.RowSupporting, modifier = Modifier.clearAndSetSemantics { })
                    } else {
                        if (time != null) {
                            val description = stringResource(R.string.recipe_total_time, time)
                            Row(
                                Modifier.clearAndSetSemantics { contentDescription = description },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    time,
                                    style = SpoilNotText.RowSupporting,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (planned) {
                            LabelChip(
                                text = stringResource(R.string.recipe_planned_badge),
                                icon = Icons.Rounded.CalendarMonth,
                                kind = LabelChipKind.Source,
                            )
                        }
                    }
                }
                if (stockMatch != null && stockMatch.total > 0) {
                    val label = if (stockMatch.ready) {
                        stringResource(R.string.recipe_ready_to_cook)
                    } else {
                        pluralStringResource(R.plurals.recipe_missing_items, stockMatch.missing, stockMatch.missing)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (stockMatch.ready) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            label,
                            style = SpoilNotText.ChipLabel.copy(
                                fontWeight = if (stockMatch.ready) FontWeight.ExtraBold else FontWeight.SemiBold,
                            ),
                            color = if (stockMatch.ready) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (showExpiring && stockMatch.expiring > 0) {
                        StatusPill(
                            text = pluralStringResource(
                                R.plurals.recipe_uses_expiring,
                                stockMatch.expiring,
                                stockMatch.expiring,
                            ),
                            tone = StatusTone.Urgent,
                            icon = Icons.Rounded.WarningAmber,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The favorite star, on recipe cards and recipe detail (review A11Y-08): one name, "Favorite", with its on or off
 * state, so TalkBack says "Favorite, checked" instead of a label that flips with the state and the state again.
 * [round] puts it in a 48 dp circle of the row color, over a picture (DESIGN 19.7).
 */
@Composable
fun FavoriteToggle(favorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, round: Boolean = false) {
    IconToggleButton(
        checked = favorite,
        onCheckedChange = { onToggle() },
        modifier = if (round) {
            modifier.size(48.dp).background(SpoilNotSurfaces.current.row, CircleShape)
        } else {
            modifier
        },
    ) {
        Icon(
            if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = stringResource(R.string.recipe_favorite_toggle),
            tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun servingsLabel(servings: Int?, text: String?): String? = when {
    servings != null -> pluralStringResource(R.plurals.recipe_servings, servings, servings)
    text != null -> text
    else -> null
}

/**
 * A fact about a recipe as a pill on the row color (DESIGN 19.12): the total time, the servings, the site it came
 * from. With [onClick] it is a button (the site opens the original).
 */
@Composable
fun InfoPill(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: (() -> Unit)? = null) {
    val content = @Composable {
        Row(
            Modifier.heightIn(min = 32.dp).padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, style = SpoilNotText.ButtonMedium)
        }
    }
    val color = SpoilNotSurfaces.current.row
    val contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f))
    if (onClick != null) {
        // Material's clickable surface keeps a 48 dp touch target around the 32 dp pill.
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = color,
            contentColor = contentColor,
            border = border,
        ) { content() }
    } else {
        Surface(shape = CircleShape, color = color, contentColor = contentColor, border = border) { content() }
    }
}
