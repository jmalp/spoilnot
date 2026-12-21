package com.parcha.spoilnot.feature.insights.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.AccentCard
import com.parcha.spoilnot.core.designsystem.component.LeafBadge
import com.parcha.spoilnot.core.designsystem.component.PlainCard
import com.parcha.spoilnot.core.designsystem.component.PushedScaffold
import com.parcha.spoilnot.core.designsystem.component.WavyProgressBar
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.feature.insights.domain.InsightsSummary
import com.parcha.spoilnot.feature.insights.domain.MonthStats
import com.parcha.spoilnot.feature.insights.domain.Mood
import com.parcha.spoilnot.feature.insights.domain.WasteComparison
import com.parcha.spoilnot.feature.pantry.ui.label
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: InsightsViewModel = hiltViewModel()) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val repeatProducts by viewModel.repeatProducts.collectAsStateWithLifecycle()
    val rescuedProducts by viewModel.rescuedProducts.collectAsStateWithLifecycle()
    InsightsPage(summary, onBack, modifier, repeatProducts, rescuedProducts)
}

/**
 * Your kitchen (DESIGN 5.7, 19.8): a pushed screen with this month's name above its title, then this month on the
 * `primary` card, the last six months, the streak and why things were thrown away.
 */
@Composable
internal fun InsightsPage(
    summary: InsightsSummary?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    repeatProducts: List<Pair<String, Int>> = emptyList(),
    rescuedProducts: List<Pair<String, Int>> = emptyList(),
) {
    PushedScaffold(
        title = stringResource(R.string.insights_title),
        onBack = onBack,
        eyebrow = summary?.let { monthName(it.current.month, TextStyle.FULL, it.current.month) },
        modifier = modifier.testTag("screen_insights"),
    ) { padding ->
        if (summary == null) {
            Box(Modifier.padding(padding).fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        } else {
            InsightsContent(summary, Modifier.padding(padding), repeatProducts, rescuedProducts)
        }
    }
}

@Composable
internal fun InsightsContent(
    summary: InsightsSummary,
    modifier: Modifier = Modifier,
    repeatProducts: List<Pair<String, Int>> = emptyList(),
    rescuedProducts: List<Pair<String, Int>> = emptyList(),
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MonthCard(summary)
        MonthsCard(summary)
        StreakCard(summary)
        PlainCard(Modifier.testTag("card_insights_reasons")) {
            CardHeading(stringResource(R.string.insights_section_reasons))
            if (summary.reasons.isEmpty()) {
                Text(stringResource(R.string.insights_reasons_none), style = MaterialTheme.typography.bodyLarge)
            } else {
                ReasonBars(summary.reasons.map { (reason, count) -> stringResource(reason.label()) to count })
            }
        }
        if (rescuedProducts.isNotEmpty()) {
            PlainCard(Modifier.testTag("card_insights_top_rescued")) {
                CardHeading(stringResource(R.string.insights_section_top_rescued))
                Text(
                    stringResource(R.string.insights_top_rescued_help),
                    style = SpoilNotText.RowSupporting,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TopRescuedList(rescuedProducts)
            }
        }
        if (summary.thrownByCategory.isNotEmpty() || repeatProducts.isNotEmpty()) {
            PlainCard(Modifier.testTag("card_insights_repeat_waste")) {
                CardHeading(stringResource(R.string.insights_section_repeat_waste))
                if (summary.thrownByCategory.isNotEmpty()) {
                    Text(
                        stringResource(R.string.insights_repeat_waste_categories),
                        style = SpoilNotText.RowSupporting,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ReasonBars(
                        summary.thrownByCategory.take(4).map { (cat, count) -> stringResource(cat.label()) to count },
                    )
                }
                if (repeatProducts.isNotEmpty()) {
                    Text(
                        stringResource(R.string.insights_repeat_waste_products),
                        style = SpoilNotText.RowSupporting,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ReasonBars(repeatProducts)
                }
            }
        }
        Text(
            stringResource(R.string.insights_counting_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

/**
 * Monthly goal progress (Tactile Mobile): crisp white outlined card with wavy goal progress toward 85%,
 * cross-referencing the live green score card on Home rather than duplicating it.
 */
@Composable
private fun MonthCard(summary: InsightsSummary) {
    val month = summary.current
    val share = month.usedShare
    val description = if (share == null) {
        stringResource(R.string.insights_ring_empty)
    } else {
        stringResource(R.string.insights_ring_description, month.used, month.thrownTotal, percent(share))
    }
    val colors = MaterialTheme.colorScheme
    val ratioLabel = if (share == null) {
        "— / 85%"
    } else {
        stringResource(R.string.insights_goal_ratio, percent(share), 85)
    }
    PlainCard(Modifier.testTag("card_insights_month")) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(R.string.insights_goal_title),
                style = SpoilNotText.SectionTitle,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(
                ratioLabel,
                style = SpoilNotText.SectionTitle.copy(fontWeight = FontWeight.ExtraBold),
                color = colors.primary,
            )
        }
        WavyProgressBar(
            progress = if (share == null) 0f else (share / 0.85f).coerceIn(0f, 1f),
            color = colors.primary,
            trackColor = colors.primaryContainer,
            modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        )
        Text(
            stringResource(R.string.insights_goal_home_hint),
            style = SpoilNotText.RowSupporting,
            color = colors.onSurfaceVariant,
        )
        Text(
            moodText(summary.mood),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
        summary.wasteComparison?.let { cmp ->
            WasteComparisonLine(cmp, summary.current.month)
        }
        if (month.usedRescued > 0) {
            Text(
                pluralStringResource(R.plurals.insights_rescued_in_time, month.usedRescued, month.usedRescued),
                style = SpoilNotText.RowSupporting,
                color = colors.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("insights_rescued"),
            )
        }
    }
}

/** Positive trophy rows for items rescued within 3 days of expiring (Tactile Mobile). */
@Composable
private fun TopRescuedList(items: List<Pair<String, Int>>) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (name, count) ->
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(36.dp).background(colors.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(name, style = SpoilNotText.RowTitle, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.insights_rescued_times, count),
                    style = SpoilNotText.RowSupporting.copy(fontWeight = FontWeight.ExtraBold),
                    color = colors.primary,
                )
            }
        }
    }
}

@Composable
internal fun WasteComparisonLine(cmp: WasteComparison, currentMonth: YearMonth) {
    val prevName = monthName(cmp.previousMonth, TextStyle.FULL, currentMonth)
    val delta = abs(cmp.diff)
    val pct = cmp.percentChange
    val (icon, text) = when {
        cmp.diff < 0 -> Icons.AutoMirrored.Rounded.TrendingDown to if (pct != null) {
            pluralStringResource(R.plurals.insights_waste_fewer_pct, delta, delta, prevName, pct)
        } else {
            pluralStringResource(R.plurals.insights_waste_fewer, delta, delta, prevName)
        }

        cmp.diff > 0 -> Icons.AutoMirrored.Rounded.TrendingUp to if (pct != null) {
            pluralStringResource(R.plurals.insights_waste_more_pct, delta, delta, prevName, pct)
        } else {
            pluralStringResource(R.plurals.insights_waste_more, delta, delta, prevName)
        }

        cmp.currentThrown == 0 ->
            Icons.Rounded.CheckCircle to
                stringResource(R.string.insights_waste_still_zero, prevName)

        else -> Icons.Rounded.CheckCircle to stringResource(R.string.insights_waste_same, prevName)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("insights_mom_waste"),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(text, style = SpoilNotText.RowSupporting)
    }
}

/** The last six months on a plain card: the bars, their legend, the chosen month's details and the best month. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthsCard(summary: InsightsSummary) {
    PlainCard(
        Modifier.testTag("card_insights_months"),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 18.dp),
    ) {
        CardHeading(stringResource(R.string.insights_section_months), Modifier.padding(horizontal = 6.dp))
        if (summary.months.all { it.total == 0 }) {
            Text(
                stringResource(R.string.insights_months_none),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        } else {
            // The latest month is selected first; tapping another shows its details (after v1).
            var selected by rememberSaveable(summary.months.size) { mutableIntStateOf(summary.months.lastIndex) }
            MonthBars(
                bars = summary.months.map {
                    MonthBar(
                        monthName(it.month, TextStyle.SHORT, summary.current.month),
                        it.used,
                        it.thrownTotal,
                        stringResource(
                            R.string.insights_month_entry,
                            monthName(it.month, TextStyle.FULL, summary.current.month),
                            it.used,
                            it.thrownTotal,
                        ),
                    )
                },
                selected = selected,
                onSelect = { selected = it },
            )
            FlowRow(
                Modifier.padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LegendItem(stringResource(R.string.insights_legend_used), thrown = false)
                LegendItem(stringResource(R.string.insights_legend_thrown), thrown = true)
            }
            summary.months.getOrNull(selected)?.let { MonthDetails(it, summary.current.month) }
        }
        summary.bestMonth?.let { best ->
            Row(
                Modifier.padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(
                        R.string.insights_best_month,
                        monthName(best.month, TextStyle.FULL, summary.current.month),
                        percent(best.usedShare),
                    ),
                    style = SpoilNotText.RowTitle,
                )
            }
        }
    }
}

/**
 * The tapped month in a box of the page's color: its counts, the share used and why things were thrown away (after
 * v1). It is a polite live region, so TalkBack reads the new month when another is tapped.
 */
@Composable
private fun MonthDetails(stats: MonthStats, thisMonth: YearMonth) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(SpoilNotSurfaces.current.page, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("insights_month_details")
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            monthName(stats.month, TextStyle.FULL, thisMonth),
            style = SpoilNotText.RowTitle,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            if (stats.total == 0) {
                stringResource(R.string.insights_month_nothing)
            } else {
                stringResource(
                    R.string.insights_month_details,
                    stats.used,
                    stats.thrownTotal,
                    percent(stats.usedShare),
                )
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        val reasons = stats.thrown.filterValues { it > 0 }.entries.sortedByDescending { it.value }
        if (reasons.isNotEmpty()) {
            // map is inline, so the composable labels can be read for each reason.
            val text = reasons.map { (reason, count) -> "${stringResource(reason.label())} $count" }.joinToString(", ")
            Text(
                stringResource(R.string.insights_month_reasons, text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The streak as an accent card (DESIGN 19.8): the fire in a leaf, "Streak", then the days in
 * [SpoilNotText.AccentNumber] over what they mean, read together. Before a streak can be counted, or on a day something was thrown away, a
 * sentence says so instead.
 */
@Composable
private fun StreakCard(summary: InsightsSummary) {
    AccentCard(Modifier.testTag("card_insights_streak")) {
        LeafBadge(size = 56.dp) {
            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(28.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.insights_section_streak),
                style = SpoilNotText.RowSupporting,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            val days = summary.daysWithoutWaste
            when {
                days == null -> StreakSentence(stringResource(R.string.insights_streak_none))

                days == 0 && !summary.neverThrown -> StreakSentence(stringResource(R.string.insights_streak_today))

                else -> Column(Modifier.semantics(mergeDescendants = true) { }) {
                    Text(
                        pluralStringResource(R.plurals.insights_streak_count, days, days),
                        style = SpoilNotText.AccentNumber,
                    )
                    val rest = if (summary.neverThrown) {
                        R.string.insights_streak_never_rest
                    } else {
                        R.string.insights_streak_rest
                    }
                    StreakSentence(stringResource(rest))
                }
            }
            val best = summary.bestStreak
            if (best != null && best > 0 && best != summary.daysWithoutWaste) {
                Text(
                    pluralStringResource(R.plurals.insights_best_streak, best, best),
                    style = SpoilNotText.RowSupporting,
                    modifier = Modifier.padding(top = 4.dp).testTag("insights_best_streak"),
                )
            }
        }
    }
}

@Composable
private fun StreakSentence(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
}

/** A plain card's title, a heading for screen readers. */
@Composable
private fun CardHeading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = SpoilNotText.SectionTitle, modifier = modifier.semantics { heading() })
}

@Composable
fun moodText(mood: Mood): String = stringResource(
    when (mood) {
        Mood.NothingYet -> R.string.insights_mood_nothing
        Mood.Great -> R.string.insights_mood_great
        Mood.Good -> R.string.insights_mood_good
        Mood.Okay -> R.string.insights_mood_okay
        Mood.Low -> R.string.insights_mood_low
    },
)

/** A whole percentage; 99.6 % shows as 99, not 100, so "100 %" means nothing was thrown away. */
fun percent(share: Float?): Int {
    val value = ((share ?: 0f) * 100)
    return if (value > 99f && value < 100f) 99 else value.roundToInt()
}

/** "May", or "May 2025" for a full name outside [thisMonth]'s year. */
private fun monthName(month: YearMonth, style: TextStyle, thisMonth: YearMonth): String {
    val name = month.month.getDisplayName(style, Locale.getDefault())
    return if (style == TextStyle.SHORT || month.year == thisMonth.year) name else "$name ${month.year}"
}
