package com.example.data

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.model.Announcement
import com.example.model.ChatMessage
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Tracks whether the app / chat screen is currently visible in this process so background
 * workers do not double-notify when the user is already reading Coaching Chat.
 */
object AppForegroundTracker {
    @Volatile
    var isAppVisible: Boolean = false

    @Volatile
    var isChatOpen: Boolean = false
}

/**
 * Schedules reliable background and reconnect catch-up checks via WorkManager so users receive
 * announcements and coaching chat notifications even when the app is closed, after device reboot,
 * after an in-place app update, or right when internet connectivity returns after being offline.
 */
object AnnouncementSyncScheduler {

    private const val PERIODIC_WORK_NAME = "nyclm_periodic_alert_sync"
    private const val RECONNECT_WORK_NAME = "nyclm_reconnect_alert_sync"

    private fun connectedConstraints(): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

    fun ensureScheduled(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val periodicRequest = PeriodicWorkRequestBuilder<AnnouncementSyncWorker>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(connectedConstraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest
        )
    }

    /**
     * Enqueues a one-shot catch-up sync that fires immediately when the device has connectivity
     * (or the moment it comes back online after being offline), even if the app is closed.
     */
    fun scheduleReconnectCatchUp(context: Context, delaySeconds: Long = 0L) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = OneTimeWorkRequestBuilder<AnnouncementSyncWorker>()
            .setConstraints(connectedConstraints())
            .setInitialDelay(delaySeconds.coerceAtLeast(0L), TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 2, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniqueWork(
            RECONNECT_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelAll(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
        workManager.cancelUniqueWork(RECONNECT_WORK_NAME)
    }
}

class AnnouncementSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "NyclmAlertWorker"
    }

    override suspend fun doWork(): Result {
        val user = Firebase.auth.currentUser ?: return Result.success()
        val uid = user.uid

        // Keep unseen notices untouched until notification permission is turned on
        if (!AnnouncementNotificationHelper.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val db = runCatching {
            FirebaseFirestore.getInstance(
                applicationContext.getString(R.string.firestore_database_id)
            )
        }.getOrNull() ?: return Result.retry()

        return try {
            val profile = resolveProfile(db, uid) ?: return Result.success()
            AnnouncementNotificationHelper.cacheUserAlertProfile(applicationContext, profile)

            // Fetch from server first so background wake-ups never miss fresh notices behind local cache
            val announcementSnap = try {
                db.collection("announcements")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(25)
                    .get(Source.SERVER)
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "Server announcement fetch failed, trying default source", e)
                db.collection("announcements")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(25)
                    .get(Source.DEFAULT)
                    .await()
            }

            val announcements = announcementSnap.toObjects(
                Announcement::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            AnnouncementNotificationHelper.processAnnouncements(
                applicationContext,
                profile,
                announcements
            )

            // Also check Coaching Chat messages for eligible members
            val hasChatAccess = profile.roleEnum == UserRole.ADMIN ||
                profile.roleEnum == UserRole.TEACHER ||
                profile.trackEnum.includesCoaching
            if (hasChatAccess) {
                val chatSnap = try {
                    db.collection("coachingMessages")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(20)
                        .get(Source.SERVER)
                        .await()
                } catch (e: Exception) {
                    Log.w(TAG, "Server chat fetch failed, trying default source", e)
                    db.collection("coachingMessages")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(20)
                        .get(Source.DEFAULT)
                        .await()
                }
                val messages = chatSnap.toObjects(
                    ChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.createdAt?.toDate()?.time ?: 0L }

                AnnouncementNotificationHelper.processChatMessages(
                    context = applicationContext,
                    profile = profile,
                    messages = messages,
                    suppressWhenChatVisible = AppForegroundTracker.isAppVisible && AppForegroundTracker.isChatOpen
                )
            }

            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Background alert sync failed (attempt $runAttemptCount)", e)
            if (runAttemptCount < 4) Result.retry() else Result.failure()
        }
    }

    private suspend fun resolveProfile(db: FirebaseFirestore, uid: String): UserProfile? {
        return try {
            val snap = db.collection("users").document(uid).get(Source.SERVER).await()
            snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: AnnouncementNotificationHelper.readCachedAlertProfile(applicationContext, uid)
        } catch (e: Exception) {
            Log.w(TAG, "Server profile fetch failed, trying cache fallback", e)
            runCatching {
                db.collection("users").document(uid).get(Source.CACHE).await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.getOrNull() ?: AnnouncementNotificationHelper.readCachedAlertProfile(applicationContext, uid)
        }
    }
}
