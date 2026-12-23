package com.parcha.spoilnot.feature.recipes.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookTimersTest {
    private var now = 1_000_000L
    private val alarms = object : CookTimerAlarms {
        val set = mutableMapOf<String, Long>()

        override fun set(timer: CookTimer) {
            set[timer.id] = timer.endAtMs
        }

        override fun cancel(timerId: String) {
            set.remove(timerId)
        }
    }
    private val store = object : CookTimerStore {
        var saved = emptyList<CookTimer>()

        override fun load() = saved

        override fun save(timers: List<CookTimer>) {
            saved = timers
        }
    }
    private var timers = opened()
    private val timer get() = timers.timers.value.single()

    /** The app after the phone closed it. */
    private fun opened() = CookTimers(alarms, store) { now }

    private fun start(recipe: String = "r1", seconds: Int = 300) =
        timers.start(recipe, "Pancakes", 2, DetectedTimer("5 min", seconds))

    private fun pass(seconds: Int) {
        now += seconds * 1000L
    }

    @Test
    fun `a timer goes on after the app was closed`() {
        start()
        pass(60)
        timers = opened()
        assertFalse(timers.tick("r1"))
        assertEquals(240, timer.remainingSeconds)
        pass(240)
        assertTrue(timers.tick("r1"))
        assertEquals(0, timer.remainingSeconds)
        // It sounds once.
        assertFalse(timers.tick("r1"))
    }

    @Test
    fun `the alarm follows pause, a minute more, reset and dismiss`() {
        start()
        assertEquals(now + 300_000, alarms.set.values.single())
        pass(60)
        timers.togglePause(timer.id)
        assertEquals(240, timer.remainingSeconds)
        assertTrue(alarms.set.isEmpty())
        pass(1000)
        timers.togglePause(timer.id)
        timers.addMinute(timer.id)
        assertEquals(now + 300_000, alarms.set.values.single())
        timers.reset(timer.id)
        assertEquals(300, timer.remainingSeconds)
        assertTrue(alarms.set.isEmpty())
        start()
        timers.dismiss(timer.id)
        assertTrue(alarms.set.isEmpty() && timers.timers.value.isEmpty() && store.saved.isEmpty())
    }

    @Test
    fun `an alarm tells only when that recipe's Cook mode is not on screen`() {
        start()
        pass(300)
        timers.onScreen = "r1"
        assertNull(timers.rang(timer.id))
        assertTrue(timers.tick("r1"))

        start()
        pass(300)
        timers.onScreen = "another"
        assertEquals("Pancakes", timers.rang(timer.id)?.recipeTitle)
        assertEquals(0, timer.remainingSeconds)
        // Back in Cook mode it is done, without a second sound; an alarm for a dismissed one says nothing.
        assertFalse(timers.tick("r1"))
        assertNull(timers.rang(timer.id))
        assertNull(timers.rang("gone"))
    }

    @Test
    fun `starting again goes on when paused and starts over when done`() {
        start()
        pass(100)
        timers.togglePause(timer.id)
        start()
        assertEquals(200, timer.remainingSeconds)
        pass(200)
        timers.tick("r1")
        start()
        assertEquals(300, timer.remainingSeconds)
        assertTrue(timer.running)
    }

    @Test
    fun `signing out clears them, and yesterday's are forgotten`() {
        start()
        pass(13 * 3600)
        timers = opened()
        assertTrue(timers.timers.value.isEmpty())
        start()
        timers.clear()
        assertTrue(alarms.set.isEmpty() && store.saved.isEmpty())
    }
}
