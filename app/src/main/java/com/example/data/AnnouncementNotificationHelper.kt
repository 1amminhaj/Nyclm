package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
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

    private const val TAG = "NyclmAlerts"
    // New channel ID ensures a fresh HIGH-importance channel even if an older channel was muted
    const val CHANNEL_ID = "nyclm_announcements_v2"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val TAB_NOTICES = "NOTICES"

    private const val PREFS_NAME = "nyclm_announcement_alerts_v2"
    private const val MAX_SEEN_IDS = 150
    private const val RECENT_WINDOW_MS = 24L * 60L * 60L * 1000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null && existing.importance >= NotificationManager.IMPORTANCE_HIGH) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "NYCLM Announcements",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts when Admin posts exam notices, holidays, fees, or batch updates."
            enableVibration(true)
            enableLights(true)
            setShowBadge(true)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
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

    fun openNotificationSettings(context: Context) {
        runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure { err ->
            Log.w(TAG, "Unable to open notification settings", err)
        }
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

        // Do NOT mark unseen announcements as seen until notification permission is granted!
        if (!hasNotificationPermission(context)) return

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initKey = "initialized_${profile.userId}"
        val seenKey = "seen_${profile.userId}"
        val initialized = prefs.getBoolean(initKey, false)
        // Always copy out of getStringSet() so SharedPreferences reliably persists mutations
        val seenIds = HashSet(prefs.getStringSet(seenKey, emptySet()) ?: emptySet())
        val nowMs = System.currentTimeMillis()

        val candidates: List<Announcement> = if (!initialized) {
            // On first run, silence old archive notices (>24h), but STILL notify for fresh notices posted today
            val recent = announcements.filter { notice ->
                notice.id.isNotBlank() &&
                    notice.authorUid != profile.userId &&
                    matchesProfile(profile, notice.track) &&
                    ((notice.createdAt?.toDate()?.time ?: 0L) >= nowMs - RECENT_WINDOW_MS)
            }
            announcements.mapNotNull { it.id.takeIf(String::isNotBlank) }.forEach { seenIds.add(it) }
            val keepSet = HashSet(seenIds.take(MAX_SEEN_IDS))
            prefs.edit()
                .putBoolean(initKey, true)
                .putStringSet(seenKey, keepSet)
                .apply()
            recent
        } else {
            val fresh = announcements.filter { it.id.isNotBlank() && !seenIds.contains(it.id) }
            if (fresh.isEmpty()) return
            fresh.forEach { seenIds.add(it.id) }
            val keepSet = if (seenIds.size > MAX_SEEN_IDS) {
                HashSet(announcements.take(MAX_SEEN_IDS).mapNotNull { it.id.takeIf(String::isNotBlank) })
            } else {
                HashSet(seenIds)
            }
            prefs.edit().putStringSet(seenKey, keepSet).apply()
            fresh.filter { notice ->
                notice.authorUid != profile.userId && matchesProfile(profile, notice.track)
            }
        }

        if (candidates.isEmpty()) return
        candidates.asReversed().take(3).forEach { notice ->
            showAnnouncementNotification(context, notice)
        }
    }

    fun sendTestNotification(context: Context): Result<Unit> {
        return runCatching {
            ensureChannel(context)
            check(hasNotificationPermission(context)) {
                "Notifications are turned off for NYCLM Portal. Enable them in phone Settings."
            }
            val demoNotice = Announcement(
                id = "test_alert_${System.currentTimeMillis()}",
                title = "NYCLM Portal Alerts Active",
                body = "You will receive phone notifications here whenever Admin posts a new announcement.",
                category = "GENERAL",
                track = "ALL",
                priority = AnnouncementPriority.NORMAL.name,
                authorName = "NYCLM Admin"
            )
            postNotification(context, demoNotice, notificationId = 99001)
        }
    }

    private fun showAnnouncementNotification(context: Context, notice: Announcement) {
        postNotification(context, notice, notificationId = notice.id.hashCode())
    }

    private fun postNotification(
        context: Context,
        notice: Announcement,
        notificationId: Int
    ) {
        val isUrgent = notice.priorityEnum == AnnouncementPriority.URGENT
        val title = if (isUrgent) "URGENT: ${notice.title}" else notice.title
        val subtitle = "${notice.categoryEnum.label} • ${notice.authorName}"

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_NOTICES)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_announcement)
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
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (se: SecurityException) {
            Log.e(TAG, "Notification permission denied when posting alert", se)
            throw se
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post notification for ${notice.id}", e)
            throw e
        }
    }
}
