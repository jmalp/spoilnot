package com.parcha.spoilnot.feature.home.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.GroupHeading
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.ListSegment
import com.parcha.spoilnot.core.designsystem.component.NameWithTrailing
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.home.domain.ActivityEvent
import com.parcha.spoilnot.feature.home.domain.ActivityType
import com.parcha.spoilnot.feature.home.domain.HomeSummary
import com.parcha.spoilnot.feature.pantry.ui.chipText
import com.parcha.spoilnot.feature.pantry.ui.icon
import com.parcha.spoilnot.feature.pantry.ui.label
import com.parcha.spoilnot.feature.recipes.domain.UseItUpSuggestion
import java.time.LocalDate

/** How many suggestions, products running low and lines of activity Home lists (DESIGN 20.8). */
private const val RESCUE_ROWS = 2
private const val LOW_NAMES = 4
private const val ACTIVITY_LINES = 3

/** Rescue recipes (DESIGN 5.6 Use it up, 20.8): up to two saved recipes that use what expires soon. */
@Composable
internal fun RescueRecipes(suggestions: List<UseItUpSuggestion>, today: LocalDate, onOpen: (String) -> Unit) {
    val shown = suggestions.take(RESCUE_ROWS)
    Column(Modifier.fillMaxWidth().testTag("card_home_use_it_up")) {
        GroupHeading(stringResource(R.string.home_rescue_recipes_title))
        Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
            shown.forEachIndexed { index, suggestion ->
                val uses = suggestion.uses.map { use ->
                    "${use.product.name} (${chipText(
                        use.batch.expiryDate,
                        use.batch.dateType,
                        today,
                        use.batch.estimated,
                    )})"
                }.joinToString(", ")
                LinkRow(
                    icon = Icons.Rounded.Restaurant,
                    iconBackground = MaterialTheme.colorScheme.primaryContainer,
                    iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = suggestion.recipe.title,
                    supporting = stringResource(R.string.home_use_it_up_uses, uses),
                    position = segmentPosition(index, shown.size),
                    clickLabel = stringResource(R.string.home_use_it_up_open),
                    onClick = { onOpen(suggestion.recipe.id) },
                )
            }
        }
    }
}

/**
 * The default grocery list in one row (DESIGN 20.8): what is left to buy and what is running low. While nothing is
 * kept in stock yet it says how to start (after v1, UX-07).
 */
@Composable
internal fun GroceriesRow(summary: HomeSummary, onOpen: () -> Unit) {
    val names = summary.lowStock.take(LOW_NAMES).joinToString(", ") { it.name }
    val more = summary.lowStock.size - LOW_NAMES
    LinkRow(
        icon = Icons.Outlined.ShoppingCart,
        iconBackground = MaterialTheme.colorScheme.secondaryContainer,
        iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        title = if (summary.groceryCount == 0) {
            stringResource(R.string.home_groceries_compact_empty)
        } else {
            stringResource(R.string.home_groceries_compact_title, summary.groceryCount)
        },
        supporting = when {
            more > 0 -> stringResource(
                R.string.home_running_low_names,
                "$names ${pluralStringResource(R.plurals.home_running_low_more, more, more)}",
            )

            names.isNotEmpty() -> stringResource(R.string.home_running_low_names, names)

            summary.noStaples -> stringResource(R.string.home_grocery_start)

            else -> null
        },
        position = SegmentPosition.Only,
        clickLabel = stringResource(R.string.home_open_list),
        onClick = onOpen,
        modifier = Modifier.testTag("card_home_groceries"),
    )
}

/** A row that leads somewhere: an icon in a circle, a title, a line under it and an arrow. */
@Composable
private fun LinkRow(
    icon: ImageVector,
    iconBackground: Color,
    iconColor: Color,
    title: String,
    supporting: String?,
    position: SegmentPosition,
    clickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    ListSegment(
        position = position,
        onClick = onClick,
        onClickLabel = clickLabel,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier = modifier,
    ) {
        Box(Modifier.size(40.dp).background(iconBackground, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = SpoilNotText.RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            supporting?.let { Text(it, style = SpoilNotText.RowSupporting, color = colors.onSurfaceVariant) }
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant)
    }
}

/** Recent activity (DESIGN 5.6, 20.8): the three newest events, on the page. */
@Composable
internal fun RecentActivity(events: List<ActivityEvent>, myUid: String) {
    Column(Modifier.fillMaxWidth().testTag("card_home_activity")) {
        GroupHeading(stringResource(R.string.home_recent_activity))
        if (events.isEmpty()) {
            Text(
                stringResource(R.string.home_activity_none),
                style = SpoilNotText.RowSupporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        events.take(ACTIVITY_LINES).forEach { ActivityLine(it, myUid) }
    }
}

/** "Sam added Eggs to Groceries · 5 min ago" (DESIGN 5.6). */
@Composable
private fun ActivityLine(event: ActivityEvent, myUid: String) {
    val resources = LocalResources.current
    val who = if (event.actorUid == myUid) stringResource(R.string.activity_you) else event.actorName
    val name = event.name.orEmpty()
    val text = when (event.type) {
        ActivityType.StockAdded -> stringResource(R.string.activity_stock_added, who, name)

        ActivityType.GroceryAdded -> when {
            event.count != null -> pluralStringResource(
                R.plurals.activity_grocery_added_from_recipe,
                event.count,
                who,
                event.count,
                name,
                event.listName ?: stringResource(R.string.activity_the_list),
            )

            else -> stringResource(
                R.string.activity_grocery_added,
                who,
                name,
                event.listName ?: stringResource(R.string.activity_the_list),
            )
        }

        ActivityType.GroceryChecked -> stringResource(R.string.activity_grocery_checked, who, name)

        ActivityType.RecipeSaved -> stringResource(R.string.activity_recipe_saved, who, name)

        ActivityType.Cooked -> stringResource(R.string.activity_recipe_cooked, who, name)

        ActivityType.MemberJoined -> stringResource(R.string.activity_member_joined, who)

        ActivityType.HouseholdReset -> stringResource(R.string.activity_household_reset, who)

        ActivityType.Discarded -> event.reason?.let {
            stringResource(R.string.activity_discarded_reason, who, name, stringResource(it.label()).lowercase())
        } ?: stringResource(R.string.activity_discarded, who, name)
    }
    val time = event.createdAt?.let {
        val now = System.currentTimeMillis()
        if (now - it.toEpochMilli() < DateUtils.MINUTE_IN_MILLIS) {
            resources.getString(R.string.activity_just_now)
        } else {
            DateUtils.getRelativeTimeSpanString(it.toEpochMilli(), now, DateUtils.MINUTE_IN_MILLIS).toString()
        }
    }
    NameWithTrailing(
        Modifier.padding(horizontal = 8.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
        name = { modifier ->
            Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Text(text, style = SpoilNotText.RowSupporting, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        trailing = {
            time?.let {
                Text(it, style = SpoilNotText.ChipLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}
