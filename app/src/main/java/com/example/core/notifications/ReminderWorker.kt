package com.example.core.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.TangaryDatabase
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = TangaryDatabase.getInstance(applicationContext)
        val workDao = db.workDao()
        val now = System.currentTimeMillis()
        val dueReminders = workDao.getDueReminders(now)

        dueReminders.forEach { reminder ->
            val channel = when (reminder.reminderType) {
                "DEPENSE", "REMBOURSEMENT", "ECHEANCE" -> NotificationHelper.CHANNEL_FINANCE
                "SAUVEGARDE" -> NotificationHelper.CHANNEL_SYSTEM
                else -> NotificationHelper.CHANNEL_REMINDERS
            }
            NotificationHelper.showLocalNotification(
                context = applicationContext,
                notificationId = (reminder.id % Int.MAX_VALUE).toInt(),
                title = "Tangary • ${reminder.title}",
                message = reminder.message,
                channelId = channel
            )
            workDao.markReminderTriggered(reminder.id)
        }
        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "tangary_offline_reminders"

        fun schedulePeriodicChecks(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun scheduleTaskReminder(context: Context, taskId: Long, triggerAtMillis: Long) {
            val delayMillis = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "task_reminder_$taskId",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancelTaskReminder(context: Context, taskId: Long) {
            WorkManager.getInstance(context).cancelUniqueWork("task_reminder_$taskId")
        }

        fun runImmediateCheck(context: Context) {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
