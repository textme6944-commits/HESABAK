package com.example.hesabak

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class ReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val title = inputData.getString("title") ?: "حسابک"
        val content = inputData.getString("content") ?: "یادآور"
        val remainingShowsInput = inputData.getInt("remaining_shows", -1)

        // خواندن تنظیمات اعلان از DataStore
        val prefs = applicationContext.dataStore.data.first()
        val enabled = prefs[NOTIF_ENABLED_KEY] ?: true
        if (!enabled) return Result.success()

        val totalShows = (prefs[NOTIF_TOTAL_SHOWS_KEY] ?: 1).coerceAtLeast(1)
        val intervalValue = (prefs[NOTIF_INTERVAL_VALUE_KEY] ?: 1).coerceAtLeast(1)
        val intervalUnit = prefs[NOTIF_INTERVAL_UNIT_KEY] ?: "HOUR"

        val remainingShowsCurrent =
            if (remainingShowsInput == -1) totalShows else remainingShowsInput

        showNotification(title, content)

        // اگر باید تکرار شود، کار بعدی را زمان‌بندی کن
        if (remainingShowsCurrent > 1) {
            val intervalMs = when (intervalUnit) {
                "MINUTE" -> intervalValue * 60_000L
                else -> intervalValue * 3_600_000L
            }
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(intervalMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(
                    "title" to title,
                    "content" to content,
                    "remaining_shows" to (remainingShowsCurrent - 1)
                ))
                .build()
            WorkManager.getInstance(applicationContext).enqueue(request)
        }

        return Result.success()
    }

    private fun showNotification(title: String, content: String) {
        val context = applicationContext
        val channelId = "hesabak_reminder"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "یادآورها",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
    }
}
