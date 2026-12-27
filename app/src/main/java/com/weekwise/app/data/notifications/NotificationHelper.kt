package com.weekwise.app.data.notifications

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
import com.weekwise.app.MainActivity
import com.weekwise.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val REMINDERS_CHANNEL_ID = "weekwise_daily_reminders"
        const val ALERTS_CHANNEL_ID = "weekwise_budget_alerts"
        const val DAILY_REMINDER_ID = 1001
        const val SPENDING_ALERT_ID = 1002
        const val WEEKLY_REPORT_ID = 1003
    }

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val remindersChannel = NotificationChannel(
            REMINDERS_CHANNEL_ID,
            "Daily & Weekly Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Daily expense logging reminders and weekly summary notifications"
        }
        val alertsChannel = NotificationChannel(
            ALERTS_CHANNEL_ID,
            "Budget Pace Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when spending pace exceeds your target or budget"
        }
        manager.createNotificationChannels(listOf(remindersChannel, alertsChannel))
    }

    fun showNotification(
        id: Int,
        title: String,
        message: String,
        isAlert: Boolean = false
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (isAlert) ALERTS_CHANNEL_ID else REMINDERS_CHANNEL_ID
        val priority = if (isAlert) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_weekwise)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(priority)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
