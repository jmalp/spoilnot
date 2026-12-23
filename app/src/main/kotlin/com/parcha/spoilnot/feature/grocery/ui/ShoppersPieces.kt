package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.ListSegment
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.segmentPosition
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.grocery.domain.StoreVisitors

/** Who is at a store, with what is left on its list; null until the items are read. */
data class StoreNow(val visitors: StoreVisitors, val left: Int?)

/**
 * Home's rows for the stores someone is at (DESIGN 20.16). While you are in one yourself, the others only inform: they
 * lead nowhere.
 */
@Composable
internal fun StoresNow(stores: List<StoreNow>, onOpenList: (String) -> Unit, modifier: Modifier = Modifier) {
    val youShop = stores.any { it.visitors.you }
    Column(modifier.testTag("home_stores"), verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
        stores.forEachIndexed { index, (visitors, left) ->
            val opens = visitors.you || !youShop
            ShoppersRow(
                visitors = visitors,
                title = shoppersTitle(visitors),
                supporting = left?.let { leftToGet(it, ask = !youShop) },
                position = segmentPosition(index, stores.size),
                onClick = if (opens) ({ onOpenList(visitors.listId) }) else null,
                modifier = Modifier.testTag("home_store_${visitors.listId}"),
            )
        }
    }
}

/** Shop's card on a list someone else is shopping (DESIGN 20.16); [inStore] when you are there too. */
@Composable
internal fun ShoppersCard(visitors: StoreVisitors, inStore: Boolean, got: Int, total: Int) {
    val others = visitors.copy(you = false)
    val names = joinNames(others.others)
    val many = others.others.size > 1
    ShoppersRow(
        visitors = others,
        title = when {
            !inStore -> shoppersTitle(others)
            many -> stringResource(R.string.store_here_too_many, names)
            else -> stringResource(R.string.store_here_too_one, names)
        },
        supporting = when {
            inStore -> stringResource(if (many) R.string.store_all_see else R.string.store_both_see)
            total == 0 -> null
            else -> stringResource(R.string.store_card_progress, got, total)
        },
        position = SegmentPosition.Only,
        onClick = null,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = if (inStore) 12.dp else 4.dp, bottom = 8.dp)
            .testTag("grocery_shoppers"),
    )
}

@Composable
private fun ShoppersRow(
    visitors: StoreVisitors,
    title: String,
    supporting: String?,
    position: SegmentPosition,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val content = MaterialTheme.colorScheme.onTertiaryContainer
    ListSegment(
        position = position,
        modifier = modifier.semantics(mergeDescendants = true) {},
        onClick = onClick,
        onClickLabel = stringResource(R.string.store_open_list),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        minHeight = 72.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        PeopleCircles(visitors)
        Column(Modifier.weight(1f)) {
            Text(title, style = SpoilNotText.RowTitle, color = content)
            supporting?.let { Text(it, style = SpoilNotText.RowSupporting, color = content) }
        }
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = content)
    }
}

/** Up to three overlapping circles: a person icon for you, then initials. The row's title says the names. */
@Composable
private fun PeopleCircles(visitors: StoreVisitors) {
    val colors = MaterialTheme.colorScheme
    val people = (if (visitors.you) listOf(null) else emptyList()) + visitors.others
    val shown = people.take(MAX_CIRCLES)
    Row(
        Modifier.clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy((-12).dp),
    ) {
        shown.forEach { name ->
            Box(
                Modifier
                    .size(40.dp)
                    .background(if (name == null) colors.primary else colors.onTertiaryContainer, CircleShape)
                    .then(
                        if (shown.size >
                            1
                        ) {
                            Modifier.border(2.dp, colors.tertiaryContainer, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (name == null) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = colors.onPrimary)
                } else {
                    // The circle doesn't grow with the text size, so the letter doesn't either.
                    CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1f)) {
                        Text(
                            name.trim().take(1).uppercase(),
                            style = SpoilNotText.ButtonMedium,
                            color = colors.tertiaryContainer,
                        )
                    }
                }
            }
        }
    }
}

/** "Jordan is at Costco", "You and Jordan are at Costco". */
@Composable
private fun shoppersTitle(visitors: StoreVisitors): String {
    if (visitors.you && visitors.others.isEmpty()) return stringResource(R.string.store_at_you, visitors.storeName)
    val people = (if (visitors.you) listOf(stringResource(R.string.activity_you)) else emptyList()) + visitors.others
    return stringResource(
        if (people.size == 1) R.string.store_at_one else R.string.store_at_many,
        joinNames(people),
        visitors.storeName,
    )
}

/** "4 left to get", with "Need anything?" while you aren't shopping yourself. */
@Composable
private fun leftToGet(left: Int, ask: Boolean): String {
    if (left == 0) return stringResource(R.string.store_all_in_cart)
    val text = pluralStringResource(R.plurals.store_left_to_get, left, left)
    return if (ask) stringResource(R.string.store_need_anything, text) else text
}

/** "Alex", "Alex and Jordan", "Alex, Jordan and Taylor", "Alex, Jordan and 2 more". */
@Composable
private fun joinNames(names: List<String>): String = when (names.size) {
    1 -> names[0]
    2 -> stringResource(R.string.names_two, names[0], names[1])
    3 -> stringResource(R.string.names_three, names[0], names[1], names[2])
    else -> (names.size - 2).let { pluralStringResource(R.plurals.names_more, it, names[0], names[1], it) }
}

/** The list menu's tag: "Jordan is there", "2 people there". */
@Composable
internal fun shoppersTag(others: List<String>): String = others.singleOrNull()
    ?.let { stringResource(R.string.store_tag_one, it) }
    ?: pluralStringResource(R.plurals.store_tag_many, others.size, others.size)

private const val MAX_CIRCLES = 3
