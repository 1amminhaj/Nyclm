package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Re-schedules periodic and reconnect-triggered notification checks automatically after
 * the phone restarts or after the app is updated in place.
 */
class NotificationBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            AnnouncementNotificationHelper.ensureChannel(context)
            AnnouncementSyncScheduler.ensureScheduled(context)
            AnnouncementSyncScheduler.scheduleReconnectCatchUp(context, delaySeconds = 10L)
        }
    }
}
