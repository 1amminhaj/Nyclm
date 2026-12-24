package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.Announcement
import com.example.model.AnnouncementPriority
import com.example.model.UserProfile
import com.example.model.UserRole

object AnnouncementNotificationHelper {

    const val CHANNEL_ID = "nyclm_announcements"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val TAB_NOTICES = "NOTICES"

    private const val PREFS_NAME = "nyclm_announcement_alerts"
    private const val MAX_SEEN_IDS = 150

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "NYCLM Announcements",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when Admin posts exam notices, holidays, fees, or batch updates."
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val postGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return postGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun matchesProfile(profile: UserProfile, announcementTrack: String): Boolean {
        val isStaff = profile.roleEnum == UserRole.ADMIN || profile.roleEnum == UserRole.TEACHER
        if (isStaff) return true
        if (announcementTrack.equals("ALL", ignoreCase = true) || announcementTrack.equals("BOTH", ignoreCase = true)) {
            return true
        }
        return when {
            announcementTrack.equals("COMPUTER", ignoreCase = true) -> profile.trackEnum.includesComputer
            announcementTrack.equals("COACHING", ignoreCase = true) -> profile.trackEnum.includesCoaching
            else -> true
        }
    }

    fun processAnnouncements(
        context: Context,
        profile: UserProfile,
        announcements: List<Announcement>
    ) {
        if (announcements.isEmpty()) return
        ensureChannel(context)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initKey = "initialized_${profile.userId}"
        val seenKey = "seen_${profile.userId}"
        val initialized = prefs.getBoolean(initKey, false)
        val seenIds = prefs.getStringSet(seenKey, emptySet())?.toMutableSet() ?: mutableSetOf()

        if (!initialized) {
            // Seed existing notices on first load so students are only alerted for newly posted ones
            announcements.mapNotNull { it.id.takeIf(String::isNotBlank) }.forEach { seenIds.add(it) }
            prefs.edit()
                .putBoolean(initKey, true)
                .putStringSet(seenKey, seenIds.take(MAX_SEEN_IDS).toSet())
                .apply()
            return
        }

        val fresh = announcements.filter { it.id.isNotBlank() && !seenIds.contains(it.id) }
        if (fresh.isEmpty()) return

        fresh.forEach { seenIds.add(it.id) }
        // Keep newest IDs bounded
        val keepSet = if (seenIds.size > MAX_SEEN_IDS) {
            announcements.take(MAX_SEEN_IDS).mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
        } else {
            seenIds
        }
        prefs.edit().putStringSet(seenKey, keepSet).apply()

        if (!hasNotificationPermission(context)) return

        fresh.asReversed().forEach { notice ->
            // Do not notify the author about their own newly posted announcement
            if (notice.authorUid == profile.userId) return@forEach
            if (!matchesProfile(profile, notice.track)) return@forEach
            showAnnouncementNotification(context, notice)
        }
    }

    private fun showAnnouncementNotification(context: Context, notice: Announcement) {
        val isUrgent = notice.priorityEnum == AnnouncementPriority.URGENT
        val title = if (isUrgent) "URGENT: ${notice.title}" else notice.title
        val subtitle = "${notice.categoryEnum.label} • ${notice.authorName}"

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_NOTICES)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notice.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(notice.body)
            .setSubText(subtitle)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(notice.body)
                    .setSummaryText(subtitle)
            )
            .setPriority(if (isUrgent) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notice.id.hashCode(), notification)
        }
    }
}
