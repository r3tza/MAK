package dev.retza.mak.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.annotation.SuppressLint
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.retza.mak.MainActivity
import dev.retza.mak.R
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.first
import org.koin.core.annotation.Single

const val UPDATE_NOTIFICATION_CHANNEL_ID = "available_updates"
private const val UPDATE_NOTIFICATION_ID = 0x4d414b20
private const val UPDATE_NOTIFICATION_TAG = "mak_available_update"

/** Posts once per available version. The lock covers the read, post, and persisted success marker. */
fun interface UpdateAvailabilityNotification {
    suspend fun notifyIfNeeded(info: UpdateInfo): Boolean
}

@Single(binds = [UpdateAvailabilityNotification::class])
class UpdateAvailabilityNotifier(private val context: Context, private val preferences: UpdatePreferences) : UpdateAvailabilityNotification {
    private val mutex = Mutex()

    override suspend fun notifyIfNeeded(info: UpdateInfo): Boolean = mutex.withLock {
        val preferenceState = preferences.state.first()
        if (!preferenceState.automaticChecks) return false
        if (info.versionCode.toLong() in preferenceState.notifiedVersionCodes) return false
        if (!canPost()) return false

        ensureUpdateChannel(context)
        val pendingIntent = createUpdateNotificationPendingIntent(context)
        val notification: Notification = NotificationCompat.Builder(context, UPDATE_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(androidx.core.content.ContextCompat.getColor(context, R.color.mak_poppy))
            .setContentTitle("Dostępna aktualizacja MAK")
            .setContentText("Wersja ${info.versionName} jest gotowa do pobrania.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        try {
            post(notification)
        } catch (_: SecurityException) {
            return false
        }
        preferences.recordNotified(info.versionCode.toLong())
        true
    }

    private fun canPost(): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        val channel = manager.getNotificationChannel(UPDATE_NOTIFICATION_CHANNEL_ID) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    @SuppressLint("MissingPermission")
    private fun post(notification: Notification) {
        NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_TAG, UPDATE_NOTIFICATION_ID, notification)
    }
}

internal fun createUpdateNotificationPendingIntent(context: Context): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
        .putExtra(MainActivity.EXTRA_OPEN_UPDATE, true)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    return PendingIntent.getActivity(
        context,
        UPDATE_NOTIFICATION_ID,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

fun ensureUpdateChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(UPDATE_NOTIFICATION_CHANNEL_ID) != null) return
    manager.createNotificationChannel(
        NotificationChannel(
            UPDATE_NOTIFICATION_CHANNEL_ID,
            "Aktualizacje aplikacji",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Powiadomienia o dostępnych wersjach MAK." }
    )
}
