package com.parcha.spoilnot.feature.insights.domain

import com.parcha.spoilnot.core.write.CounterChange
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.DiscardReason
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow

/**
 * One month of a household's kitchen (DESIGN 5.7): batches used up and thrown away. Counts are of batches (one row
 * per purchase), not quantities, because units differ.
 */
data class MonthStats(
    val month: YearMonth,
    val used: Int = 0,
    val thrown: Map<DiscardReason, Int> = emptyMap(),
    /** Day of the month to batches thrown away that day, for the streak. */
    val thrownByDay: Map<Int, Int> = emptyMap(),
    /** Batches used up 0–3 days before their expiry date ("rescued in time"). */
    val usedRescued: Int = 0,
    /** Thrown-away batches by category, for repeat-waste insights. */
    val thrownByCategory: Map<Category, Int> = emptyMap(),
    /** Exact latest throw-away date recorded on this month doc (fixes the 6-month streak cap). */
    val lastThrownDate: LocalDate? = null,
) {
    val thrownTotal: Int get() = thrown.values.sum()
    val total: Int get() = used + thrownTotal

    /** Share of finished batches that were used, 0 to 1; null when nothing was finished. */
    val usedShare: Float? get() = if (total == 0) null else used.toFloat() / total
}

/**
 * Writes to households/{hid}/stats/{yyyy-MM}. [delta] is the number of batches (negative to undo); the writer sends
 * it one step per write, because the rules let a count move by at most one (DESIGN 8.5).
 */
sealed interface StatsChange : CounterChange {
    val month: YearMonth

    override val counter: String get() = month.toString()

    data class CountUsedUp(override val month: YearMonth, override val delta: Int, val rescued: Boolean = false) :
        StatsChange {
        override fun withDelta(delta: Int) = copy(delta = delta)
    }

    data class CountThrownAway(
        override val month: YearMonth,
        val day: Int,
        val reason: DiscardReason,
        override val delta: Int,
        val category: Category? = null,
        val date: LocalDate? = null,
    ) : StatsChange {
        override fun withDelta(delta: Int) = copy(delta = delta)
    }

    companion object {
        fun usedUp(today: LocalDate, delta: Int = 1, rescued: Boolean = false) =
            CountUsedUp(YearMonth.from(today), delta, rescued)

        fun thrownAway(today: LocalDate, reason: DiscardReason, delta: Int = 1, category: Category? = null) =
            CountThrownAway(
                month = YearMonth.from(today),
                day = today.dayOfMonth,
                reason = reason,
                delta = delta,
                category = category,
                date = if (category != null) today else null,
            )

        /** The change that takes [change] back. */
        fun undo(change: StatsChange): StatsChange = when (change) {
            is CountUsedUp -> change.copy(delta = -change.delta)
            is CountThrownAway -> change.copy(delta = -change.delta)
        }
    }
}

interface StatsRepository {
    /** The months from [from] on that have any counts, oldest first. Months without a document are left out. */
    fun observeMonths(householdId: String, from: YearMonth): Flow<List<MonthStats>>
}

/** How this month went, for the friendly line on the Home card and Insights. */
enum class Mood { NothingYet, Great, Good, Okay, Low }

/** Month-over-month waste comparison between the current month and the immediately preceding month. */
data class WasteComparison(val previousMonth: YearMonth, val currentThrown: Int, val previousThrown: Int) {
    /** Positive means more waste than last month; negative means fewer items wasted. */
    val diff: Int get() = currentThrown - previousThrown

    /** Absolute percentage change relative to [previousThrown], or null when [previousThrown] == 0. */
    val percentChange: Int?
        get() = if (previousThrown <= 0) null else ((abs(diff).toDouble() / previousThrown) * 100.0).roundToInt()
}

/** What the Insights screen and the Home card show. */
data class InsightsSummary(
    val current: MonthStats,
    val mood: Mood,
    /** The last [Insights.MONTHS] months, oldest first, with empty months filled in. */
    val months: List<MonthStats>,
    /** Thrown-away batches over those months by reason, most first; reasons with none are left out. */
    val reasons: List<Pair<DiscardReason, Int>>,
    /**
     * Days since the last batch was thrown away (0 when it was today); null when nothing was finished in the period.
     * When nothing was thrown away at all, it counts the days since counting began, today included: the first month
     * with counts, or the household's first day when that is later (review UI-03).
     */
    val daysWithoutWaste: Int?,
    /** True when [daysWithoutWaste] counts from the start of the tracked period (nothing thrown away yet). */
    val neverThrown: Boolean,
    /** The month with the highest used share (at least [Insights.BEST_MONTH_MIN] batches), if two months qualify. */
    val bestMonth: MonthStats?,
    /** Longest consecutive waste-free streak in days across all stored months; null when nothing was tracked. */
    val bestStreak: Int? = null,
    /** Thrown-away batches over the 6-month window by category, most first. */
    val thrownByCategory: List<Pair<Category, Int>> = emptyList(),
    /** Month-over-month waste comparison when both this month and last month have tracked activity. */
    val wasteComparison: WasteComparison? = null,
)

/** Pure calculations for Insights (DESIGN 5.7). */
object Insights {
    /** The chart covers this many months, including the current one. */
    const val MONTHS = 6

    /** A month needs this many finished batches to be the best month. */
    const val BEST_MONTH_MIN = 5

    /** Earliest month ID queried by Insights so streaks aren't capped at 6 months (1 tiny doc per month). */
    val ALL_TIME: YearMonth = YearMonth.of(2020, 1)

    /** The first month the chart covers. */
    fun firstMonth(today: LocalDate): YearMonth = YearMonth.from(today).minusMonths((MONTHS - 1).toLong())

    fun mood(stats: MonthStats): Mood {
        val share = stats.usedShare ?: return Mood.NothingYet
        return when {
            share >= 0.9f -> Mood.Great
            share >= 0.75f -> Mood.Good
            share >= 0.5f -> Mood.Okay
            else -> Mood.Low
        }
    }

    /** [stored] months as of [today]; [countingSince] is the household's first day, when it is known. */
    fun summary(stored: List<MonthStats>, today: LocalDate, countingSince: LocalDate? = null): InsightsSummary {
        val thisMonth = YearMonth.from(today)
        val byMonth = stored.associateBy { it.month }
        val months = (MONTHS - 1 downTo 0).map { back ->
            val month = thisMonth.minusMonths(back.toLong())
            byMonth[month] ?: MonthStats(month)
        }
        val current = months.last()
        val reasons = DiscardReason.entries
            .map { reason -> reason to months.sumOf { it.thrown[reason] ?: 0 } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
        val thrownByCategory = Category.entries
            .map { cat -> cat to months.sumOf { it.thrownByCategory[cat] ?: 0 } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
        val allSorted = stored.sortedBy { it.month }
        val (days, never, bestStreak) = streakStats(allSorted, today, countingSince)
        val qualifying = months.filter { it.total >= BEST_MONTH_MIN }
        val best = if (qualifying.size >= 2) qualifying.maxBy { it.usedShare ?: 0f } else null
        val previous = months.getOrNull(months.size - 2)
        val comparison = if (previous != null && previous.total > 0 && current.total > 0) {
            WasteComparison(previous.month, current.thrownTotal, previous.thrownTotal)
        } else {
            null
        }
        return InsightsSummary(
            current,
            mood(current),
            months,
            reasons,
            days,
            never,
            best,
            bestStreak,
            thrownByCategory,
            comparison,
        )
    }

    private fun throwDatesOf(months: List<MonthStats>, today: LocalDate): List<LocalDate> {
        val dates = sortedSetOf<LocalDate>()
        for (m in months) {
            var anyDay = false
            for ((day, n) in m.thrownByDay) {
                if (n > 0) {
                    val d = m.month.atDay(day)
                    if (!d.isAfter(today)) {
                        dates.add(d)
                        anyDay = true
                    }
                }
            }
            if (!anyDay && m.thrownTotal > 0 && m.lastThrownDate != null && !m.lastThrownDate.isAfter(today)) {
                dates.add(m.lastThrownDate)
            }
        }
        return dates.toList()
    }

    /**
     * Counting starts with the first month with counts, and never before [countingSince], the household's first day:
     * the days before it existed weren't waste-free, they weren't counted (DESIGN 5.7, review UI-03).
     */
    private fun streakStats(
        months: List<MonthStats>,
        today: LocalDate,
        countingSince: LocalDate?,
    ): Triple<Int?, Boolean, Int?> {
        val throws = throwDatesOf(months, today)
        val start = months.firstOrNull { it.total > 0 }?.month?.atDay(1)
            ?.let { firstDay -> countingSince?.takeIf { it.isAfter(firstDay) } ?: firstDay }
        if (throws.isEmpty()) {
            if (start == null) return Triple(null, false, null)
            val run = if (!start.isAfter(today)) ChronoUnit.DAYS.between(start, today).toInt() + 1 else 0
            return Triple(run, true, run)
        }
        val lastThrown = throws.last()
        val current = ChronoUnit.DAYS.between(lastThrown, today).toInt()
        var best = current
        if (start != null && start.isBefore(throws.first())) {
            best = maxOf(best, ChronoUnit.DAYS.between(start, throws.first()).toInt())
        }
        for (i in 1 until throws.size) {
            best = maxOf(best, (ChronoUnit.DAYS.between(throws[i - 1], throws[i]).toInt() - 1).coerceAtLeast(0))
        }
        return Triple(current, false, best)
    }
}
