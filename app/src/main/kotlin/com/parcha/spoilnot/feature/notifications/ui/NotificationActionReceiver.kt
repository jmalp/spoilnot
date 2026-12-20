package com.parcha.spoilnot.feature.notifications.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.parcha.spoilnot.core.prefs.AppPreferences
import com.parcha.spoilnot.core.write.Actor
import com.parcha.spoilnot.feature.household.domain.Session
import com.parcha.spoilnot.feature.household.domain.SessionManager
import com.parcha.spoilnot.feature.pantry.domain.AutoExpiry
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.PantryRepository
import com.parcha.spoilnot.feature.pantry.domain.PantryService
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Handles lock-screen notification quick actions (`Used up`, `+3 days`, `Move to Fridge`) directly without opening
 * the app, using the signed-in household session and writing through [PantryService].
 */
@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {
    @Inject lateinit var sessionManager: SessionManager

    @Inject lateinit var pantryRepository: PantryRepository

    @Inject lateinit var pantryService: PantryService

    @Inject lateinit var preferences: AppPreferences

    @Inject lateinit var clock: Clock

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val batchId = intent.getStringExtra(EXTRA_BATCH_ID)?.takeIf { it.isNotBlank() } ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val me = sessionManager.session.value as? Session.InHousehold ?: return@launch
                val actor = Actor(me.user.uid, me.displayName)
                val data = withTimeoutOrNull(5_000L) { pantryRepository.observe(me.householdId).first() }
                    ?: return@launch
                val batch = data.batches.firstOrNull { it.id == batchId && it.quantity > 0 } ?: return@launch
                when (action) {
                    ACTION_USED_UP -> pantryService.usedUp(me.householdId, actor, batch)

                    ACTION_SNOOZE -> pantryService.snooze(me.householdId, actor, batch, 3L)

                    ACTION_MOVE_FRIDGE -> {
                        val autoExpiry = preferences.autoFreezeThawExpiry.first()
                        val adjusted = AutoExpiry.forMove(batch, Location.Fridge, LocalDate.now(clock), autoExpiry)
                        pantryService.move(
                            me.householdId,
                            actor,
                            batch,
                            Location.Fridge,
                            expiryDate = adjusted.expiryDate,
                        )
                    }
                }
                if (notificationId >= 0) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_USED_UP = "com.parcha.spoilnot.NOTIF_USED_UP"
        const val ACTION_SNOOZE = "com.parcha.spoilnot.NOTIF_SNOOZE"
        const val ACTION_MOVE_FRIDGE = "com.parcha.spoilnot.NOTIF_MOVE_FRIDGE"
        const val EXTRA_BATCH_ID = "batch_id"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
    }
}
