package com.parcha.spoilnot.feature.grocery.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import com.parcha.spoilnot.feature.grocery.domain.StoreModeTracker
import com.parcha.spoilnot.feature.notifications.ui.Notifications
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Receives on-device [LocationManager] proximity transitions for saved grocery stores:
 * - Entering a store notifies the shopper with 1-tap Auto In-Store Mode on that store's list.
 * - Leaving a store (when `exitUnpack` is on) prompts to unpack checked items straight into Pantry.
 *
 * Nothing while the app is on screen: store mode's own message says it there (DESIGN 20.15).
 */
@AndroidEntryPoint
class StoreGeofenceReceiver : BroadcastReceiver() {
    @Inject lateinit var tracker: StoreModeTracker

    override fun onReceive(context: Context, intent: Intent) {
        if (tracker.isOnScreen) return
        val listId = intent.getStringExtra(EXTRA_LIST_ID)?.takeIf { it.isNotBlank() } ?: return
        val listName = intent.getStringExtra(EXTRA_LIST_NAME)?.takeIf { it.isNotBlank() } ?: return
        val itemCount = intent.getIntExtra(EXTRA_ITEM_COUNT, 0)
        val exitUnpack = intent.getBooleanExtra(EXTRA_EXIT_UNPACK, true)
        val entering = intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING, true)

        if (entering) {
            Notifications.sendStoreArrived(context, listId, listName, itemCount.coerceAtLeast(1))
        } else if (exitUnpack) {
            Notifications.sendStoreLeft(context, listId, listName, itemCount.coerceAtLeast(1))
        }
    }

    companion object {
        const val EXTRA_LIST_ID = "list_id"
        const val EXTRA_LIST_NAME = "list_name"
        const val EXTRA_ITEM_COUNT = "item_count"
        const val EXTRA_EXIT_UNPACK = "exit_unpack"
    }
}
