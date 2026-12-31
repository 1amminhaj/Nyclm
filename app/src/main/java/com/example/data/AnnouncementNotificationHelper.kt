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
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.Announcement
import com.example.model.AnnouncementPriority
import com.example.model.ChatMessage
import com.example.model.UserProfile
import com.example.model.UserRole

object AnnouncementNotificationHelper {

    private const val TAG = "NyclmAlerts"
    // New channel ID ensures a fresh HIGH-importance channel even if an older channel was muted
    const val CHANNEL_ID = "nyclm_announcements_v2"
    const val CHAT_CHANNEL_ID = "nyclm_coaching_chat_v1"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val TAB_NOTICES = "NOTICES"
    const val TAB_CHAT = "CHAT"

    private const val PREFS_NAME = "nyclm_announcement_alerts_v2"
    private const val PROFILE_CACHE_PREFS = "nyclm_alert_profile_cache"
    private const val MAX_SEEN_IDS = 150
    // 72h window ensures users who were offline or didn't open the app over a weekend still get fresh notices
    private const val RECENT_WINDOW_MS = 72L * 60L * 60L * 1000L
    private const val RECENT_CHAT_WINDOW_MS = 24L * 60L * 60L * 1000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val existingAnn = manager.getNotificationChannel(CHANNEL_ID)
        if (existingAnn == null || existingAnn.importance < NotificationManager.IMPORTANCE_HIGH) {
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

        val existingChat = manager.getNotificationChannel(CHAT_CHANNEL_ID)
        if (existingChat == null || existingChat.importance < NotificationManager.IMPORTANCE_HIGH) {
            val chatChannel = NotificationChannel(
                CHAT_CHANNEL_ID,
                "Coaching Chat Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for new messages, images, and voice notes in Coaching Chat."
                enableVibration(true)
                enableLights(true)
                setShowBadge(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(chatChannel)
        }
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

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        runCatching {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }.onFailure { err ->
                Log.w(TAG, "Unable to open battery optimization settings", err)
            }
        }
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

    /**
     * Caches minimal non-PII alert routing metadata so background WorkManager checks can
     * filter track-specific notices & chat access even if the profile document read briefly fails.
     */
    fun cacheUserAlertProfile(context: Context, profile: UserProfile) {
        val prefs = context.getSharedPreferences(PROFILE_CACHE_PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("uid", profile.userId)
            .putString("role", profile.roleEnum.name)
            .putString("track", profile.trackEnum.name)
            .apply()
    }

    fun readCachedAlertProfile(context: Context, expectedUid: String): UserProfile? {
        val prefs = context.getSharedPreferences(PROFILE_CACHE_PREFS, Context.MODE_PRIVATE)
        val cachedUid = prefs.getString("uid", null) ?: return null
        if (cachedUid != expectedUid) return null
        return UserProfile(
            id = cachedUid,
            userId = cachedUid,
            role = prefs.getString("role", UserRole.STUDENT.name) ?: UserRole.STUDENT.name,
            track = prefs.getString("track", "COMPUTER") ?: "COMPUTER"
        )
    }

    fun clearCachedAlertProfile(context: Context) {
        context.getSharedPreferences(PROFILE_CACHE_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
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

    @Synchronized
    fun processAnnouncements(
        context: Context,
        profile: UserProfile,
        announcements: List<Announcement>
    ): Int {
        if (announcements.isEmpty()) return 0
        ensureChannel(context)

        // Do NOT mark unseen announcements as seen until notification permission is granted!
        if (!hasNotificationPermission(context)) return 0

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initKey = "initialized_${profile.userId}"
        val seenKey = "seen_${profile.userId}"
        val initialized = prefs.getBoolean(initKey, false)
        // Always copy out of getStringSet() so SharedPreferences reliably persists mutations
        val seenIds = HashSet(prefs.getStringSet(seenKey, emptySet()) ?: emptySet())
        val nowMs = System.currentTimeMillis()

        val candidates: List<Announcement> = if (!initialized) {
            // On first run, silence old archive notices (>72h), but STILL notify for recent notices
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
                .commit()
            recent
        } else {
            val fresh = announcements.filter { it.id.isNotBlank() && !seenIds.contains(it.id) }
            if (fresh.isEmpty()) return 0
            fresh.forEach { seenIds.add(it.id) }
            val keepSet = if (seenIds.size > MAX_SEEN_IDS) {
                HashSet(announcements.take(MAX_SEEN_IDS).mapNotNull { it.id.takeIf(String::isNotBlank) })
            } else {
                HashSet(seenIds)
            }
            prefs.edit().putStringSet(seenKey, keepSet).commit()
            fresh.filter { notice ->
                notice.authorUid != profile.userId && matchesProfile(profile, notice.track)
            }
        }

        if (candidates.isEmpty()) return 0
        var posted = 0
        candidates.asReversed().take(5).forEach { notice ->
            runCatching {
                showAnnouncementNotification(context, notice)
                posted++
            }
        }
        return posted
    }

    @Synchronized
    fun processChatMessages(
        context: Context,
        profile: UserProfile,
        messages: List<ChatMessage>,
        suppressWhenChatVisible: Boolean = true
    ): Int {
        if (messages.isEmpty()) return 0
        val hasAccess = profile.roleEnum == UserRole.ADMIN ||
            profile.roleEnum == UserRole.TEACHER ||
            profile.trackEnum.includesCoaching
        if (!hasAccess) return 0

        ensureChannel(context)
        if (!hasNotificationPermission(context)) return 0

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initKey = "chat_initialized_${profile.userId}"
        val seenKey = "chat_seen_${profile.userId}"
        val initialized = prefs.getBoolean(initKey, false)
        val seenIds = HashSet(prefs.getStringSet(seenKey, emptySet()) ?: emptySet())
        val nowMs = System.currentTimeMillis()

        val candidates: List<ChatMessage> = if (!initialized) {
            // Do not flood the user on first open; only alert on very recent messages if chat isn't open
            val recent = if (suppressWhenChatVisible) emptyList() else {
                messages.filter { msg ->
                    msg.id.isNotBlank() &&
                        !msg.isAnnouncement &&
                        msg.senderUid != profile.userId &&
                        ((msg.createdAt?.toDate()?.time ?: 0L) >= nowMs - RECENT_CHAT_WINDOW_MS)
                }
            }
            messages.mapNotNull { it.id.takeIf(String::isNotBlank) }.forEach { seenIds.add(it) }
            prefs.edit()
                .putBoolean(initKey, true)
                .putStringSet(seenKey, HashSet(seenIds.take(MAX_SEEN_IDS)))
                .commit()
            recent
        } else {
            val fresh = messages.filter { it.id.isNotBlank() && !seenIds.contains(it.id) }
            if (fresh.isEmpty()) return 0
            fresh.forEach { seenIds.add(it.id) }
            val keepSet = if (seenIds.size > MAX_SEEN_IDS) {
                HashSet(messages.takeLast(MAX_SEEN_IDS).mapNotNull { it.id.takeIf(String::isNotBlank) })
            } else {
                HashSet(seenIds)
            }
            prefs.edit().putStringSet(seenKey, keepSet).commit()
            if (suppressWhenChatVisible) {
                emptyList()
            } else {
                fresh.filter { msg ->
                    !msg.isAnnouncement && msg.senderUid != profile.userId
                }
            }
        }

        if (candidates.isEmpty()) return 0
        val latest = candidates.takeLast(3)
        var posted = 0
        if (candidates.size == 1) {
            runCatching {
                showChatNotification(context, latest.first())
                posted++
            }
        } else {
            runCatching {
                showChatSummaryNotification(context, candidates.size, latest.last())
                posted++
            }
        }
        return posted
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
                body = "You will receive phone notifications here for new announcements & chat messages, including after coming back online.",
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

    private fun showChatNotification(context: Context, msg: ChatMessage) {
        val bodyText = when {
            msg.hasVoice -> "Voice message (${formatAudioDuration(msg.audioDurationSec)})"
            msg.hasImage && msg.text.isNotBlank() -> "Photo • ${msg.text}"
            msg.hasImage -> "Sent a photo"
            else -> msg.text
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_CHAT)
        }
        val notificationId = ("chat_" + msg.id).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHAT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_announcement)
            .setContentTitle("${msg.senderName} • Coaching Chat")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    private fun showChatSummaryNotification(context: Context, count: Int, latest: ChatMessage) {
        val preview = when {
            latest.hasVoice -> "${latest.senderName}: Voice message"
            latest.hasImage -> "${latest.senderName}: Shared a photo"
            else -> "${latest.senderName}: ${latest.text}"
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_CHAT)
        }
        val notificationId = 99200
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHAT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_announcement)
            .setContentTitle("$count new messages in Coaching Chat")
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
            .setNumber(count)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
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
