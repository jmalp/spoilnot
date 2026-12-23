package com.parcha.spoilnot.feature.recipes.domain

import java.time.Duration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/** A running, paused or finished timer started from a recipe step in Cook mode. */
@Serializable
data class CookTimer(
    val id: String,
    val recipeId: String,
    val recipeTitle: String,
    val stepNumber: Int,
    val label: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val running: Boolean,
    val endAtMs: Long,
)

/** Rings when a timer ends and nobody is looking at it; the phone's alarms in the app. */
interface CookTimerAlarms {
    fun set(timer: CookTimer)

    /** Also takes away what it said, if it rang. */
    fun cancel(timerId: String)

    object None : CookTimerAlarms {
        override fun set(timer: CookTimer) = Unit

        override fun cancel(timerId: String) = Unit
    }
}

/** Keeps the timers while the phone has closed the app. */
interface CookTimerStore {
    fun load(): List<CookTimer>

    fun save(timers: List<CookTimer>)

    object None : CookTimerStore {
        override fun load(): List<CookTimer> = emptyList()

        override fun save(timers: List<CookTimer>) = Unit
    }
}

/**
 * Cook mode's timers (DESIGN 5.5). They belong to the app and not to the screen, so rotating the phone, leaving Cook
 * mode or closing the app loses none. Used from the main thread.
 */
class CookTimers(
    private val alarms: CookTimerAlarms = CookTimerAlarms.None,
    private val store: CookTimerStore = CookTimerStore.None,
    private val nowMs: () -> Long,
) {
    private val _timers = MutableStateFlow(store.load().filterNot(::isOld))
    val timers: StateFlow<List<CookTimer>> = _timers.asStateFlow()

    /** The recipe whose Cook mode is on screen: it shows and sounds its own timers. */
    var onScreen: String? = null

    /** Starts [detected], or goes on with the same one if it was paused; one that ended starts over. */
    fun start(recipeId: String, recipeTitle: String, stepNumber: Int, detected: DetectedTimer) {
        val id = "${recipeId}_${stepNumber}_${detected.seconds}_${detected.label}"
        val existing = _timers.value.find { it.id == id }
        if (existing?.running == true) return
        val seconds = existing?.remainingSeconds?.takeIf { it > 0 } ?: detected.seconds
        val timer = CookTimer(
            id = id,
            recipeId = recipeId,
            recipeTitle = recipeTitle,
            stepNumber = stepNumber,
            label = detected.label,
            totalSeconds = maxOf(existing?.totalSeconds ?: 0, detected.seconds),
            remainingSeconds = seconds,
            running = true,
            endAtMs = nowMs() + seconds * MS,
        )
        if (existing == null) {
            _timers.value = _timers.value.filterNot(::isOld) + timer
            alarms.set(timer)
            store.save(_timers.value)
        } else {
            change(id) { timer }
        }
    }

    fun togglePause(id: String) = change(id) {
        when {
            it.running -> it.copy(running = false, remainingSeconds = left(it))
            it.remainingSeconds > 0 -> it.copy(running = true, endAtMs = nowMs() + it.remainingSeconds * MS)
            else -> it
        }
    }

    fun addMinute(id: String) = change(id) {
        val seconds = (if (it.running) left(it) else it.remainingSeconds) + 60
        it.copy(
            totalSeconds = maxOf(it.totalSeconds, seconds),
            remainingSeconds = seconds,
            endAtMs = if (it.running) nowMs() + seconds * MS else it.endAtMs,
        )
    }

    fun reset(id: String) = change(id) { it.copy(remainingSeconds = it.totalSeconds, running = false) }

    fun dismiss(id: String) {
        alarms.cancel(id)
        _timers.value = _timers.value.filterNot { it.id == id }
        store.save(_timers.value)
    }

    /** Signing out: the next person sees none of them, and none rings. */
    fun clear() {
        if (_timers.value.isEmpty()) return
        _timers.value.forEach { alarms.cancel(it.id) }
        _timers.value = emptyList()
        store.save(emptyList())
    }

    /** Counts down [recipeId]'s timers; true when one has just ended. */
    fun tick(recipeId: String): Boolean {
        val running = _timers.value.filter { it.recipeId == recipeId && it.running }
        val ended = running.filter { left(it) == 0 }
        ended.forEach { end(it.id) }
        _timers.value = _timers.value.map {
            if (it.recipeId == recipeId && it.running) it.copy(remainingSeconds = left(it)) else it
        }
        return ended.isNotEmpty()
    }

    /** The alarm of timer [id] went off: the timer to tell about, or null when Cook mode does it or it is gone. */
    fun rang(id: String): CookTimer? {
        val timer = _timers.value.find { it.id == id && it.running } ?: return null
        if (timer.recipeId == onScreen) return null
        end(id)
        return timer
    }

    private fun end(id: String) = change(id) { it.copy(remainingSeconds = 0, running = false) }

    private fun change(id: String, edit: (CookTimer) -> CookTimer) {
        val before = _timers.value.find { it.id == id } ?: return
        val after = edit(before)
        _timers.value = _timers.value.map { if (it.id == id) after else it }
        alarms.cancel(id)
        if (after.running) alarms.set(after)
        store.save(_timers.value)
    }

    private fun left(timer: CookTimer): Int = ((timer.endAtMs - nowMs() + MS - 1) / MS).toInt().coerceAtLeast(0)

    /** Started half a day ago or more and long over: from another meal. */
    private fun isOld(timer: CookTimer) = nowMs() - timer.endAtMs > KEEP_MS

    private companion object {
        const val MS = 1000L
        val KEEP_MS = Duration.ofHours(12).toMillis()
    }
}
