package com.parcha.spoilnot.feature.home.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.NameWithTrailing
import com.parcha.spoilnot.core.designsystem.component.WavyProgressBar
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotCorners
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.insights.domain.InsightsSummary
import com.parcha.spoilnot.feature.insights.ui.percent

/**
 * Used before expiring (DESIGN 5.7, 20.8): this month's percentage, its counts and a wavy bar. The whole card opens
 * Your kitchen and is read once, with the month's numbers in a sentence.
 */
@Composable
internal fun UsedBeforeExpiringCard(insights: InsightsSummary, onOpen: () -> Unit) {
    val month = insights.current
    val share = month.usedShare
    val title = stringResource(R.string.home_used_title)
    val description = if (share == null) {
        stringResource(R.string.insights_ring_empty)
    } else {
        stringResource(R.string.insights_ring_description, month.used, month.thrownTotal, percent(share))
    }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(SpoilNotCorners.Card)
    Surface(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClickLabel = stringResource(R.string.insights_see), onClick = onOpen)
            .testTag("card_home_insights"),
        shape = shape,
        color = SpoilNotSurfaces.current.row,
        contentColor = colors.onSurface,
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp).semantics {
                contentDescription =
                    "$title, $description"
            },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NameWithTrailing(
                name = { modifier ->
                    Column(modifier) {
                        Text(title, style = SpoilNotText.RowTitle)
                        Text(
                            if (share == null) {
                                stringResource(R.string.insights_ring_empty)
                            } else {
                                stringResource(R.string.home_used_counts, month.used, month.thrownTotal)
                            },
                            style = SpoilNotText.RowSupporting,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.clearAndSetSemantics { },
                        )
                    }
                },
                trailing = {
                    if (share != null) {
                        Text(
                            stringResource(R.string.insights_percent, percent(share)),
                            style = SpoilNotText.AccentNumber,
                            color = colors.primary,
                            modifier = Modifier.clearAndSetSemantics { },
                        )
                    }
                },
            )
            // Still: Home is open for long stretches, and a wave that never rests keeps the phone drawing.
            if (share != null) {
                WavyProgressBar(share.toFloat(), Modifier.clearAndSetSemantics { }, animate = false)
            }
        }
    }
}
