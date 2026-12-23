package com.parcha.spoilnot.feature.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.ListSegment
import com.parcha.spoilnot.core.designsystem.component.ListSegmentMinHeightOneLine
import com.parcha.spoilnot.core.designsystem.component.NameWithTrailing
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.StatusTile
import com.parcha.spoilnot.core.designsystem.component.coachMark
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.designsystem.theme.StatusTone
import com.parcha.spoilnot.feature.home.domain.HomeSummary
import com.parcha.spoilnot.feature.pantry.domain.ExpiryStatus
import com.parcha.spoilnot.feature.pantry.domain.PantryFilter
import com.parcha.spoilnot.feature.pantry.domain.PantryItem
import com.parcha.spoilnot.feature.pantry.domain.StockBatch
import com.parcha.spoilnot.feature.pantry.ui.amountDescription
import com.parcha.spoilnot.feature.pantry.ui.chipText
import com.parcha.spoilnot.feature.pantry.ui.displayName
import com.parcha.spoilnot.feature.pantry.ui.icon
import com.parcha.spoilnot.feature.pantry.ui.rowAmount
import com.parcha.spoilnot.feature.pantry.ui.statusLine
import com.parcha.spoilnot.feature.pantry.ui.statusText
import com.parcha.spoilnot.feature.pantry.ui.tone
import com.parcha.spoilnot.feature.tutorial.domain.TourTarget
import java.time.LocalDate

/** How many purchases that can still be used the card lists (DESIGN 20.8). */
private const val ATTENTION_ROWS = 2

/**
 * Needs attention (DESIGN 5.6, 20.8): the two most urgent purchases that can still be used, then the expired folded
 * into one row. With nothing to list it is a compact plain card that says so, or tells a new household how to start.
 */
@Composable
internal fun NeedsAttentionCard(
    summary: HomeSummary,
    today: LocalDate,
    navigation: HomeNavigation,
    remindersOff: Boolean,
    onUsedUp: (StockBatch) -> Unit,
) {
    val attention = summary.attention
    val colors = MaterialTheme.colorScheme
    val modifier = Modifier.coachMark(TourTarget.HomeCards.key).testTag("card_home_attention")
    if (attention.isEmpty()) {
        CalmCard(
            title = stringResource(R.string.home_attention),
            message = stringResource(
                if (summary.pantryEmpty) R.string.home_attention_start else R.string.home_attention_none,
            ),
            // A new household has nothing done yet: no check mark (after v1, UX-07).
            icon = if (summary.pantryEmpty) Icons.Rounded.Kitchen else Icons.Rounded.CheckCircle,
            modifier = modifier,
            // What reminders would tell, and the phone that blocks them, belong together: a line, not another banner.
            footer = if (remindersOff) {
                { RemindersOffLine(navigation.turnOnReminders, colors.primary) }
            } else {
                null
            },
        )
        return
    }
    val usable = attention.usable.take(ATTENTION_ROWS)
    val rows = usable.size + if (attention.expired.isEmpty()) 0 else 1
    ColorCard(colors.primaryContainer, colors.onPrimaryContainer, modifier, horizontalPadding = 16.dp) {
        AttentionHeading(
            count = attention.size,
            allShown = attention.expired.isEmpty() && attention.usable.size <= ATTENTION_ROWS,
            onSeeAll = { navigation.openPantry(PantryFilter.NeedsAttention) },
        )
        Column(
            Modifier.padding(top = 4.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(ListGroupGap),
        ) {
            usable.forEachIndexed { index, item ->
                AttentionRow(
                    item = item,
                    today = today,
                    position = segmentPosition(index, rows),
                    onEdit = { navigation.openPantryItem(PantryFilter.NeedsAttention, item.batch.id) },
                    onUsedUp = { onUsedUp(item.batch) },
                )
            }
            if (attention.expired.isNotEmpty()) {
                ExpiredRow(
                    count = attention.expired.size,
                    position = segmentPosition(rows - 1, rows),
                    onClick = { navigation.openPantry(PantryFilter.Expired) },
                )
            }
        }
        if (remindersOff) RemindersOffLine(navigation.turnOnReminders, colors.onPrimaryContainer)
    }
}

/** The title with *See all 5* at its end, which goes under it when both don't fit, as at large text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttentionHeading(count: Int, allShown: Boolean, onSeeAll: () -> Unit) {
    // "See 1" beside the one item shown says nothing (UX-18).
    val shown = stringResource(if (allShown) R.string.home_open_pantry else R.string.home_see_all_count, count)
    val spoken = if (allShown) shown else pluralStringResource(R.plurals.home_see_all, count, count)
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.home_attention),
            style = SpoilNotText.CardTitle,
            modifier = Modifier.semantics { heading() },
        )
        TextButton(
            onClick = onSeeAll,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
            modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = spoken },
        ) { Text(shown, style = SpoilNotText.ButtonMedium) }
    }
}

/** One purchase: its status, place and amount in one line, and a check button for Used up. A tap edits it. */
@Composable
private fun AttentionRow(
    item: PantryItem.Purchase,
    today: LocalDate,
    position: SegmentPosition,
    onEdit: () -> Unit,
    onUsedUp: () -> Unit,
) {
    val batch = item.batch
    val status = ExpiryStatus.of(batch.expiryDate, today)
    val location = batch.location.displayName()
    val description = stringResource(
        R.string.row_description,
        item.name,
        amountDescription(batch.quantity, batch.unit),
        statusText(batch.expiryDate, batch.dateType, today, batch.estimated),
        location,
    )
    ListSegment(
        position = position,
        onClick = onEdit,
        onClickLabel = stringResource(R.string.action_edit),
        color = SpoilNotSurfaces.current.nestedRow,
        outerCorner = SpoilNotCorners.NestedOuter,
        contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        modifier = Modifier.semantics { contentDescription = description }.testTag("home_attention_row"),
    ) {
        StatusTile(status.tone(), status.icon())
        Column(Modifier.weight(1f)) {
            Text(item.name, style = SpoilNotText.RowTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                statusLine(
                    status = chipText(batch.expiryDate, batch.dateType, today, batch.estimated),
                    tone = status.tone(),
                    rest = listOfNotNull(location, rowAmount(batch.quantity, batch.unit)),
                ),
                style = SpoilNotText.RowSupporting,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onUsedUp, modifier = Modifier.testTag("home_used_up_${batch.id}")) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = stringResource(R.string.home_used_up_item, item.name),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** "2 expired items · Review": the expired folded into the last row (after v1, UX-01). */
@Composable
private fun ExpiredRow(count: Int, position: SegmentPosition, onClick: () -> Unit) {
    ListSegment(
        position = position,
        onClick = onClick,
        color = SpoilNotSurfaces.current.nestedRow,
        outerCorner = SpoilNotCorners.NestedOuter,
        minHeight = ListSegmentMinHeightOneLine,
        contentPadding = PaddingValues(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        modifier = Modifier.testTag("home_attention_expired"),
    ) {
        StatusTile(StatusTone.Expired, Icons.Rounded.DeleteOutline)
        NameWithTrailing(
            name = {
                Text(
                    pluralStringResource(R.plurals.pantry_expired_count, count, count),
                    style = SpoilNotText.RowTitle,
                    modifier = it,
                )
            },
            trailing = {
                Text(
                    stringResource(R.string.action_review),
                    style = SpoilNotText.ButtonMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
        )
    }
}

/**
 * "Reminders are off on this phone · Turn on" (after v1, review UX-02): the member wants reminders and this phone blocks
 * them. Said in words with an icon, not by color. [buttonColor] keeps Turn on readable on the card it sits on.
 */
@Composable
private fun RemindersOffLine(onTurnOn: () -> Unit, buttonColor: Color) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp).testTag("home_reminders_off"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.NotificationsOff, contentDescription = null)
        Text(
            stringResource(R.string.home_reminders_off),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = onTurnOn,
            modifier = Modifier.heightIn(min = 48.dp).testTag("home_reminders_turn_on"),
            colors = ButtonDefaults.textButtonColors(contentColor = buttonColor),
        ) { Text(stringResource(R.string.home_reminders_turn_on), style = SpoilNotText.ButtonMedium) }
    }
}
