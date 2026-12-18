package com.parcha.spoilnot.feature.recipes.domain

import kotlin.math.roundToInt

/** One cooking duration found in a recipe step's text, ready to tap to start a timer. */
data class DetectedTimer(
    /** Short label shown on the pill, e.g. "15 min", "1 hr 30 min", "10–12 min". */
    val label: String,
    /** Total duration in seconds (for ranges like "10–12 min", uses the lower bound so food isn't overcooked). */
    val seconds: Int,
)

/**
 * Extracts cooking durations from step instructions so Cook Mode can show tappable timer pills.
 * Supports combined hours+minutes ("1 hour 30 minutes", "1 hr 15 min"), decimal/fraction hours ("1.5 hours",
 * "1½ hrs"), ranges ("10-12 minutes", "10 to 12 mins"), minutes, and seconds.
 */
object StepTimers {
    private val NUM = """\d+(?:[.,]\d+)?(?:\s*[¼½¾])?|\d*\s*[¼½¾]"""
    private val RANGE_SEP = """\s*(?:-|–|—|\bto\b)\s*"""
    private val HOUR_UNIT = """(?:hours?|hrs?\.?|h)\b"""
    private val MIN_UNIT = """(?:minutes?|mins?\.?|m)\b"""
    private val SEC_UNIT = """(?:seconds?|secs?\.?)\b"""

    private val COMBINED = Regex(
        """(?i)(?<![\p{L}\p{N}])($NUM)\s*$HOUR_UNIT(?:\s*(?:and|,)?\s*)($NUM)\s*$MIN_UNIT""",
    )
    private val SINGLE_OR_RANGE = Regex(
        """(?i)(?<![\p{L}\p{N}])($NUM)(?:$RANGE_SEP($NUM))?\s*($HOUR_UNIT|$MIN_UNIT|$SEC_UNIT)""",
    )

    private const val MAX_SECONDS = 24 * 60 * 60

    fun detect(text: String): List<DetectedTimer> {
        if (text.isBlank()) return emptyList()
        val matches = mutableListOf<Triple<IntRange, Int, String>>()

        // First detect combined "1 hr 30 min" spans so their sub-parts aren't duplicated.
        for (m in COMBINED.findAll(text)) {
            val hours = parseNumber(m.groupValues[1]) ?: continue
            val mins = parseNumber(m.groupValues[2]) ?: continue
            val seconds = ((hours * 3600.0) + (mins * 60.0)).roundToInt()
            if (seconds in 1..MAX_SECONDS) {
                matches += Triple(m.range, seconds, formatDurationLabel(seconds))
            }
        }

        for (m in SINGLE_OR_RANGE.findAll(text)) {
            if (matches.any { it.first.first <= m.range.last && m.range.first <= it.first.last }) continue
            val firstVal = parseNumber(m.groupValues[1]) ?: continue
            val secondVal = m.groupValues[2].takeIf { it.isNotBlank() }?.let(::parseNumber)
            val unitRaw = m.groupValues[3].lowercase().trimEnd('.')
            val factor = when {
                unitRaw.startsWith("h") -> 3600.0
                unitRaw.startsWith("m") -> 60.0
                else -> 1.0
            }
            // For a range like "10-12 minutes", start the timer at the shorter bound so the cook checks early.
            val low = if (secondVal != null) minOf(firstVal, secondVal) else firstVal
            val high = if (secondVal != null) maxOf(firstVal, secondVal) else null
            val seconds = (low * factor).roundToInt()
            if (seconds !in 1..MAX_SECONDS) continue
            val label = if (high != null && high > low) {
                val unitShort = when {
                    unitRaw.startsWith("h") -> "hr"
                    unitRaw.startsWith("m") -> "min"
                    else -> "sec"
                }
                "${formatNum(low)}–${formatNum(high)} $unitShort"
            } else {
                formatDurationLabel(seconds)
            }
            matches += Triple(m.range, seconds, label)
        }

        val seen = HashSet<Pair<Int, String>>()
        return matches
            .sortedBy { it.first.first }
            .mapNotNull { (_, sec, label) ->
                if (seen.add(sec to label)) DetectedTimer(label, sec) else null
            }
    }

    /** Formats remaining [seconds] as "MM:SS" or "H:MM:SS". */
    fun formatCountdown(seconds: Int): String {
        val clamped = seconds.coerceAtLeast(0)
        val h = clamped / 3600
        val m = (clamped % 3600) / 60
        val s = clamped % 60
        return if (h > 0) {
            "%d:%02d:%02d".format(h, m, s)
        } else {
            "%02d:%02d".format(m, s)
        }
    }

    /** Short human label for a duration in seconds: "45 sec", "15 min", "1 hr 30 min". */
    fun formatDurationLabel(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return when {
            h > 0 && m > 0 -> "$h hr $m min"
            h > 0 -> "$h hr"
            m > 0 && s > 0 -> "$m min $s sec"
            m > 0 -> "$m min"
            else -> "$s sec"
        }
    }

    private fun parseNumber(raw: String): Double? {
        val s = raw.trim().replace(',', '.')
        val frac = when {
            s.endsWith('¼') -> 0.25
            s.endsWith('½') -> 0.5
            s.endsWith('¾') -> 0.75
            else -> null
        }
        if (frac != null) {
            val whole = s.dropLast(1).trim()
            return if (whole.isEmpty()) frac else whole.toDoubleOrNull()?.plus(frac)
        }
        return s.toDoubleOrNull()
    }

    private fun formatNum(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
}
