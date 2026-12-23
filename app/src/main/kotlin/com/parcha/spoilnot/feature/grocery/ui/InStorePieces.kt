package com.parcha.spoilnot.feature.grocery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.LocalIsExpanded
import com.parcha.spoilnot.core.designsystem.component.MaxExpandedContentWidth
import com.parcha.spoilnot.core.designsystem.component.SettingsButton
import com.parcha.spoilnot.core.designsystem.component.WavyProgressBar
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.grocery.domain.LocationAccess

/**
 * Shop's header in store mode (DESIGN 20.15): "In store · Corner Market", what is in the cart, and the add [field].
 * There is no list picker and nothing to leave with: only the phone's location ends it.
 */
@Composable
internal fun StoreHeader(
    storeName: String,
    listName: String,
    checkedCount: Int,
    totalCount: Int,
    onOpenSettings: () -> Unit,
    field: @Composable () -> Unit,
) {
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = content,
        shape = RoundedCornerShape(bottomStart = SpoilNotCorners.Card, bottomEnd = SpoilNotCorners.Card),
        modifier = Modifier.fillMaxWidth().testTag("store_header"),
    ) {
        Box(
            Modifier.windowInsetsPadding(
                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
            ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = MaxExpandedContentWidth)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 18.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Storefront, contentDescription = null)
                    Text(
                        stringResource(R.string.store_title, storeName),
                        style = SpoilNotText.ScreenTitle,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    // A wide window has Settings in its rail.
                    if (!LocalIsExpanded.current) SettingsButton(onOpenSettings)
                }
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (totalCount == 0) {
                                stringResource(R.string.grocery_all_caught_up)
                            } else {
                                stringResource(R.string.grocery_in_store_progress, checkedCount, totalCount)
                            },
                            style = SpoilNotText.RowTitle,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (listName != storeName) {
                            Text(
                                stringResource(R.string.store_list, listName),
                                style = SpoilNotText.RowSupporting,
                                modifier = Modifier.weight(1f, fill = false).padding(start = 12.dp),
                            )
                        }
                    }
                    if (totalCount > 0) {
                        WavyProgressBar(
                            progress = checkedCount.toFloat() / totalCount,
                            color = content,
                            trackColor = content.copy(alpha = 0.3f),
                        )
                    }
                }
                field()
            }
        }
    }
}

/** Why store mode can't start, with the way to change it (DESIGN 20.15). */
@Composable
internal fun LocationNotice(problem: LocationAccess, onTurnOn: () -> Unit) {
    val text = stringResource(
        if (problem == LocationAccess.Approximate) R.string.store_location_precise else R.string.store_location_off,
    )
    val button = @Composable {
        TextButton(onClick = onTurnOn, modifier = Modifier.testTag("store_location_turn_on")) {
            Text(stringResource(R.string.store_location_turn_on), style = SpoilNotText.ButtonMedium)
        }
    }
    Row(
        Modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(SpoilNotCorners.Banner))
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
            .testTag("store_location_notice"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(text, style = SpoilNotText.RowSupporting)
            if (isLargeText()) button()
        }
        if (!isLargeText()) button()
    }
}
