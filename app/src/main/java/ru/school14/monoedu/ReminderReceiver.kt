package ru.school14.monoedu

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(
            ComponentName(context, ScheduleWidgetProvider::class.java)
        )
        for (id in ids) {
            ScheduleWidgetProvider.updateAppWidget(context, manager, id)
        }

        val clubTitle = intent.getStringExtra("club_title") ?: return
        val clubTime = intent.getStringExtra("club_time") ?: ""
        val prefs = context.getSharedPreferences("mono_edu_prefs", Context.MODE_PRIVATE)
        val phone = prefs.getString("sms_phone", "") ?: ""

        val channelId = "mono_edu_reminders"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Напоминания о кружках",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }

        val smsBody = "Напоминание Школа: через 1 час ($clubTime) начинается «$clubTitle»."
        val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$phone")
            putExtra("sms_body", smsBody)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }

        val pendingSms = PendingIntent.getActivity(
            context,
            clubTitle.hashCode(),
            smsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_mono)
            .setContentTitle("Через 1 час: $clubTitle ($clubTime)")
            .setContentText("Нажми, чтобы отправить SMS-напоминание")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingSms)
            .build()

        nm.notify(clubTitle.hashCode(), notification)
    }
}
