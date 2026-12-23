package com.parcha.spoilnot.feature.recipes.data

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.parcha.spoilnot.feature.notifications.ui.Notifications
import com.parcha.spoilnot.feature.recipes.domain.CookTimers
import com.parcha.spoilnot.feature.recipes.domain.DetectedTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PhoneCookTimersTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val shown = shadowOf(app.getSystemService(NotificationManager::class.java))
    private var now = 1_000L

    private fun opened() = CookTimers(PhoneTimerAlarms(app), PhoneTimerStore(app)) { now }

    @Test
    fun `each running timer has its own alarm, and they are there when the app starts again`() {
        val timers = opened()
        timers.start("r1", "Pancakes", 1, DetectedTimer("5 min", 300))
        timers.start("r1", "Pancakes", 2, DetectedTimer("10 min", 600))
        assertEquals(listOf(301_000L, 601_000L), alarms.scheduledAlarms.map { it.triggerAtMs }.sorted())
        timers.togglePause(timers.timers.value.first().id)
        assertEquals(listOf(601_000L), alarms.scheduledAlarms.map { it.triggerAtMs })
        assertEquals(timers.timers.value, opened().timers.value)
    }

    @Test
    fun `a finished timer says which one, and dismissing it takes that away`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Notifications.createChannel(app)
        val timers = opened()
        timers.start("r1", "Pancakes", 2, DetectedTimer("5 min", 300))
        val timer = checkNotNull(timers.rang(timers.timers.value.single().id))
        assertTrue(Notifications.sendTimerDone(app, timer))
        val notification = shown.allNotifications.single()
        assertEquals("Timer done!", shadowOf(notification).contentTitle)
        assertEquals("Pancakes · Step 2 · 5 min", shadowOf(notification).contentText)
        timers.dismiss(timer.id)
        assertTrue(shown.allNotifications.isEmpty())
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(Notifications.sendTimerDone(app, timer))
    }
}
