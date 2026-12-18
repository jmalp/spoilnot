package com.parcha.spoilnot.feature.recipes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StepTimersTest {
    @Test
    fun detectsMinutesHoursAndSeconds() {
        val found = StepTimers.detect("Simmer for 15 minutes, then broil 45 seconds and rest 1 hr.")
        assertEquals(
            listOf(
                DetectedTimer("15 min", 900),
                DetectedTimer("45 sec", 45),
                DetectedTimer("1 hr", 3600),
            ),
            found,
        )
    }

    @Test
    fun detectsCombinedHourAndMinuteDurationWithoutDuplicates() {
        val found = StepTimers.detect("Roast for 1 hour 30 minutes until tender.")
        assertEquals(listOf(DetectedTimer("1 hr 30 min", 5400)), found)
    }

    @Test
    fun detectsRangeUsingShorterBound() {
        val found = StepTimers.detect("Bake 10-12 minutes or 15 to 20 mins until golden.")
        assertEquals(
            listOf(
                DetectedTimer("10–12 min", 600),
                DetectedTimer("15–20 min", 900),
            ),
            found,
        )
    }

    @Test
    fun detectsFractionsAndDecimals() {
        val found = StepTimers.detect("Chill 1.5 hours, or 1½ hrs if warm.")
        assertEquals(listOf(DetectedTimer("1 hr 30 min", 5400)), found)
    }

    @Test
    fun ignoresTemperaturesAndNonDurations() {
        assertTrue(StepTimers.detect("Preheat oven to 400 F and season with 2 tsp salt.").isEmpty())
    }

    @Test
    fun formatsCountdowns() {
        assertEquals("00:00", StepTimers.formatCountdown(0))
        assertEquals("00:45", StepTimers.formatCountdown(45))
        assertEquals("15:00", StepTimers.formatCountdown(900))
        assertEquals("1:30:05", StepTimers.formatCountdown(5405))
    }
}
