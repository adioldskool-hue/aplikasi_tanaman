package com.example.notifications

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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.model.Plant
import com.example.data.offline.ScheduleCacheStore
import java.util.concurrent.TimeUnit

class OverdueCareWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = ScheduleCacheStore(applicationContext)
        val overdue = store.getOverduePlants(System.currentTimeMillis())
        if (overdue.isNotEmpty()) {
            NotificationHelper.postOverdueNotification(
                context = applicationContext,
                overdueCount = overdue.size,
                firstPlantName = overdue.first().name,
                firstPlantZone = overdue.first().zone
            )
        }
        return Result.success()
    }
}

object NotificationHelper {
    const val CHANNEL_ID = "floracek_overdue_channel"
    private const val NOTIFICATION_ID = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postOverdueNotification(
        context: Context,
        overdueCount: Int,
        firstPlantName: String,
        firstPlantZone: String
    ): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (overdueCount == 1) {
            "Jadwal Perawatan Terlewat: $firstPlantName"
        } else {
            "$overdueCount Tanaman Melewati Jadwal Perawatan"
        }
        val body = if (overdueCount == 1) {
            "Zona $firstPlantZone membutuhkan pengecekan segera. Scan barcode untuk mengisi ceklist."
        } else {
            "$firstPlantName ($firstPlantZone) dan ${overdueCount - 1} tanaman lainnya belum dicek."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

class NotificationScheduler(private val context: Context) {
    private val appContext = context.applicationContext

    fun schedulePeriodicChecks() {
        NotificationHelper.ensureChannel(appContext)
        val periodicRequest = PeriodicWorkRequestBuilder<OverdueCareWorker>(
            15,
            TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest
        )
    }

    fun scheduleNextDueAlarm(plants: List<Plant>) {
        val now = System.currentTimeMillis()
        val nextUpcoming = plants
            .map { it.nextDueAtEpochMs }
            .filter { it > now }
            .minOrNull() ?: return

        val delayMs = (nextUpcoming - now).coerceAtLeast(10_000L)
        val oneTimeRequest = OneTimeWorkRequestBuilder<OverdueCareWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(appContext).enqueueUniqueWork(
            UNIQUE_NEXT_DUE_WORK,
            ExistingWorkPolicy.REPLACE,
            oneTimeRequest
        )
    }

    fun triggerImmediateCheck(plants: List<Plant>): Int {
        val now = System.currentTimeMillis()
        val overdue = plants.filter { it.nextDueAtEpochMs in 1L until now }
        if (overdue.isNotEmpty()) {
            NotificationHelper.postOverdueNotification(
                context = appContext,
                overdueCount = overdue.size,
                firstPlantName = overdue.first().name,
                firstPlantZone = overdue.first().zone
            )
        }
        return overdue.size
    }

    private companion object {
        const val UNIQUE_PERIODIC_WORK = "floracek_periodic_overdue_check"
        const val UNIQUE_NEXT_DUE_WORK = "floracek_next_due_check"
    }
}
