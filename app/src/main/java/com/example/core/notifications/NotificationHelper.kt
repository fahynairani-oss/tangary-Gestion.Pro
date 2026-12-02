package com.example.core.notifications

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

object NotificationHelper {
    const val CHANNEL_REMINDERS = "tangary_reminders"
    const val CHANNEL_FINANCE = "tangary_finance"
    const val CHANNEL_SYSTEM = "tangary_system"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_REMINDERS,
                    "Rappels & Agenda Tangary",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Rappels hors ligne de rendez-vous, réunions, tâches et projets"
                },
                NotificationChannel(
                    CHANNEL_FINANCE,
                    "Échéances Financières & Budgets",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alertes sur dettes, créances et dépenses programmées"
                },
                NotificationChannel(
                    CHANNEL_SYSTEM,
                    "Sauvegardes & Sécurité",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Rappels de sauvegarde chiffrée et notifications système"
                }
            )
            channels.forEach { manager.createNotificationChannel(it) }
        }
    }

    fun showLocalNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        channelId: String = CHANNEL_REMINDERS
    ): Boolean {
        createChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }
}
