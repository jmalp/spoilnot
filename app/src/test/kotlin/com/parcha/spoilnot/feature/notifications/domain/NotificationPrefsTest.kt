package com.parcha.spoilnot.feature.notifications.domain

import com.parcha.spoilnot.feature.auth.domain.ProfileDefaults
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationPrefsTest {
    /** Settings offers 5:00 to 21:00 and names the hour the job stops sending at (after v1, 2026-11-22). */
    @Test
    fun hours_endBeforeTheJobStopsSending() {
        assertEquals(5..21, NotificationPrefs.HOURS.first..NotificationPrefs.HOURS.last)
        // backend/reminder/src/digest.ts LATEST_MINUTES.
        assertEquals(22, NotificationPrefs.LATEST_HOUR)
    }

    /** The same default as digest.test.ts (reminder job) and notifications.test.ts (web). */
    @Test
    fun default_isFourInTheAfternoon_alsoForANewProfile() {
        assertEquals(16 * 60, NotificationPrefs().digestMinutes)
        assertEquals(16 * 60, ProfileDefaults.DIGEST_MINUTES)
    }

    @Test
    fun hour_isTheWholeHourOfTheDigestTime() {
        assertEquals(9, NotificationPrefs(digestMinutes = 9 * 60 + 30).hour)
    }
}
