package com.parcha.spoilnot.feature.notifications.ui

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.parcha.spoilnot.MainActivity
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.navigation.DeepLink
import com.parcha.spoilnot.feature.notifications.domain.NotificationAccess
import com.parcha.spoilnot.feature.notifications.domain.YoureSet
import com.parcha.spoilnot.feature.recipes.domain.CookTimer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

/** The expiry channel and the local test and "You're set" notifications (DESIGN 5.4, 10.2). */
object Notifications {
    const val CHANNEL_EXPIRY = "expiry"
    const val CHANNEL_TIMER = "cook_timer"

    /** Up to 1.8.0: the store alerts, which are gone (DESIGN 5.3). */
    private const val OLD_CHANNEL_STORE = "store"
    private const val TEST_ID = 1
    private const val YOURE_SET_ID = 2
    private const val TIMER_ID = 3

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val expiry = NotificationChannel(
            CHANNEL_EXPIRY,
            context.getString(R.string.channel_expiry),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = context.getString(R.string.channel_expiry_description) }
        val timer = NotificationChannel(
            CHANNEL_TIMER,
            context.getString(R.string.channel_timer),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_timer_description)
            // Heard like an alarm, also when the phone is on silent: food is on the stove.
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
            enableVibration(true)
        }
        manager.createNotificationChannel(expiry)
        manager.createNotificationChannel(timer)
        manager.deleteNotificationChannel(OLD_CHANNEL_STORE)
    }

    /** Runtime permission on Android 13 and later. */
    fun permissionGranted(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

    /** False when the user turned off notifications or the expiry channel in system settings. */
    fun enabled(context: Context): Boolean {
        val manager = NotificationManagerCompat.from(context)
        val channel = manager.getNotificationChannel(CHANNEL_EXPIRY)
        return permissionGranted(context) && manager.areNotificationsEnabled() &&
            (channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE)
    }

    /** Verifies the permission and channel with a local notification that opens like a real digest. */
    fun sendTest(context: Context): Boolean {
        if (!enabled(context)) return false
        val notification = NotificationCompat.Builder(context, CHANNEL_EXPIRY)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(context.getString(R.string.test_notification_title))
            .setContentText(context.getString(R.string.test_notification_body))
            .setContentIntent(openPantry(context))
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission") // checked by enabled()
        NotificationManagerCompat.from(context).notify(TEST_ID, notification)
        return true
    }

    /**
     * "You're set" right after Turn on (DESIGN 5.4; owner's decision 2): the reminder time and tomorrow's items. It opens
     * like a digest, on Pantry's Needs attention.
     */
    fun sendYoureSet(context: Context, content: YoureSet): Boolean {
        if (!enabled(context)) return false
        @Suppress("MissingPermission") // checked by enabled()
        NotificationManagerCompat.from(context).notify(YOURE_SET_ID, youreSet(context, content))
        return true
    }

    /** The "You're set" notification itself, built apart so a test can read it. */
    fun youreSet(context: Context, content: YoureSet): Notification {
        val body = youreSetBody(context.resources, content)
        return NotificationCompat.Builder(context, CHANNEL_EXPIRY)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(context.getString(R.string.notif_youre_set_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(openPantry(context))
            .setAutoCancel(true)
            .build()
    }

    /** "Spoil Not reminds you once a day, at 9:00 AM, … Tomorrow's reminder: Spinach, Chicken and 2 more." */
    fun youreSetBody(resources: Resources, content: YoureSet): String {
        val time = resources.getString(R.string.notif_youre_set_time, formatHour(content.hour))
        val tomorrow = when {
            content.tomorrow.isEmpty() -> resources.getString(R.string.notif_youre_set_nothing)

            content.more == 0 -> resources.getString(
                R.string.notif_youre_set_tomorrow,
                content.tomorrow.joinToString(", "),
            )

            else -> resources.getString(
                R.string.notif_youre_set_tomorrow,
                resources.getQuantityString(
                    R.plurals.notif_youre_set_more,
                    content.more,
                    content.tomorrow.joinToString(", "),
                    content.more,
                ),
            )
        }
        return "$time $tomorrow"
    }

    /** "Timer done!" for a timer whose Cook mode isn't on screen (DESIGN 5.5); a tap goes back to the app as it was. */
    fun sendTimerDone(context: Context, timer: CookTimer): Boolean {
        if (!permissionGranted(context)) return false
        val body = context.getString(R.string.cook_timer_notification, timer.recipeTitle, timer.stepNumber, timer.label)
        val notification = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(context.getString(R.string.cook_timer_done))
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission") // checked above
        NotificationManagerCompat.from(context).notify(timer.id, TIMER_ID, notification)
        return true
    }

    fun cancelTimerDone(context: Context, timerId: String) =
        NotificationManagerCompat.from(context).cancel(timerId, TIMER_ID)

    /** The app as it was left, like its icon. */
    fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        TIMER_ID,
        Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE,
    )

    /** Builds a local item alert with optional lock-screen quick action buttons (Used up / +3 days / Move to Fridge). */
    fun itemAlert(
        context: Context,
        notificationId: Int,
        batchId: String,
        title: String,
        body: String,
        includeQuickActions: Boolean,
        isFrozen: Boolean = false,
    ): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_EXPIRY)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openPantry(context))
            .setAutoCancel(true)
        if (includeQuickActions) {
            builder.addAction(
                0,
                context.getString(R.string.notif_action_used_up),
                actionIntent(context, NotificationActionReceiver.ACTION_USED_UP, batchId, notificationId, 1),
            )
            builder.addAction(
                0,
                context.getString(R.string.notif_action_still_good),
                actionIntent(context, NotificationActionReceiver.ACTION_SNOOZE, batchId, notificationId, 2),
            )
            if (isFrozen) {
                builder.addAction(
                    0,
                    context.getString(R.string.notif_action_move_fridge),
                    actionIntent(context, NotificationActionReceiver.ACTION_MOVE_FRIDGE, batchId, notificationId, 3),
                )
            }
        }
        return builder.build()
    }

    private fun actionIntent(
        context: Context,
        action: String,
        batchId: String,
        notificationId: Int,
        slot: Int,
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(action)
            .putExtra(NotificationActionReceiver.EXTRA_BATCH_ID, batchId)
            .putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        return PendingIntent.getBroadcast(
            context,
            notificationId * 10 + slot,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun openRoute(context: Context, route: String, requestCode: Int): PendingIntent {
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(DeepLink.EXTRA_ROUTE, route)
        return PendingIntent.getActivity(
            context,
            requestCode,
            open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun openPantry(context: Context): PendingIntent = openRoute(context, DeepLink.PANTRY_EXPIRING, 0)
}

/** This phone's notification system, as [NotificationAccess] (DESIGN 10.2). */
class SystemNotificationAccess @Inject constructor(@param:ApplicationContext private val context: Context) :
    NotificationAccess {
    override fun allowed(): Boolean = Notifications.enabled(context)

    override fun showYoureSet(content: YoureSet): Boolean = Notifications.sendYoureSet(context, content)
}

@Module
@InstallIn(SingletonComponent::class)
interface NotificationAccessModule {
    @Binds
    fun access(impl: SystemNotificationAccess): NotificationAccess
}
