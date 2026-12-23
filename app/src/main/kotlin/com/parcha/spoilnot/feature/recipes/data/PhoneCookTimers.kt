package com.parcha.spoilnot.feature.recipes.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.edit
import com.parcha.spoilnot.feature.notifications.ui.Notifications
import com.parcha.spoilnot.feature.recipes.domain.CookTimer
import com.parcha.spoilnot.feature.recipes.domain.CookTimerAlarms
import com.parcha.spoilnot.feature.recipes.domain.CookTimerStore
import com.parcha.spoilnot.feature.recipes.domain.CookTimers
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

/** One of the phone's alarms for each running timer, so it rings on time with the screen off or the app closed. */
class PhoneTimerAlarms(private val context: Context) : CookTimerAlarms {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun set(timer: CookTimer) {
        val ring = intent(timer.id)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(timer.endAtMs, Notifications.openApp(context)), ring)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timer.endAtMs, ring)
        }
    }

    override fun cancel(timerId: String) {
        manager.cancel(intent(timerId))
        Notifications.cancelTimerDone(context, timerId)
    }

    /** The id is the action too: extras alone don't tell two alarms apart. */
    private fun intent(timerId: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, CookTimerReceiver::class.java).setAction(timerId).putExtra(CookTimerReceiver.EXTRA_ID, timerId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class PhoneTimerStore(context: Context) : CookTimerStore {
    private val saved = context.getSharedPreferences("cook_timers", Context.MODE_PRIVATE)

    override fun load(): List<CookTimer> = saved.getString(KEY, null)
        ?.let { runCatching { Json.decodeFromString<List<CookTimer>>(it) }.getOrNull() }.orEmpty()

    override fun save(timers: List<CookTimer>) = saved.edit { putString(KEY, Json.encodeToString(timers)) }

    private companion object {
        const val KEY = "timers"
    }
}

/** A timer's alarm went off: says so, unless its Cook mode is on screen. */
@AndroidEntryPoint
class CookTimerReceiver : BroadcastReceiver() {
    @Inject lateinit var timers: CookTimers

    override fun onReceive(context: Context, intent: Intent) {
        val timer = intent.getStringExtra(EXTRA_ID)?.let(timers::rang) ?: return
        Notifications.sendTimerDone(context, timer)
    }

    companion object {
        const val EXTRA_ID = "timer_id"
    }
}

@Module
@InstallIn(SingletonComponent::class)
object CookTimersModule {
    @Provides
    @Singleton
    fun cookTimers(@ApplicationContext context: Context, clock: Clock): CookTimers =
        CookTimers(PhoneTimerAlarms(context), PhoneTimerStore(context), clock::millis)
}
