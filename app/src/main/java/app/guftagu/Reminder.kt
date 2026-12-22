package app.guftagu

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object Reminder {
    /** Sets the daily nudge, or clears it when [hour] is negative. */
    fun schedule(context: Context, hour: Int) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(context, 1, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        alarms.cancel(intent)
        if (hour < 0) return
        val today = LocalDate.now().atTime(LocalTime.of(hour, 0)).atZone(ZoneId.systemDefault())
        val next = if (today.toInstant().toEpochMilli() > System.currentTimeMillis()) today else today.plusDays(1)
        alarms.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, intent)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = (context.applicationContext as GuftaguApp).store
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) { Reminder.schedule(context, store.settings.reminderHour); return }
        if (store.log().reviews > 0 || store.log().done.isNotEmpty()) return
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("daily", "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT))
        nm.notify(1, NotificationCompat.Builder(context, "daily")
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("आइए, कुछ गुफ़्तगू हो जाए")
            .setContentText(if (store.settings.urduOnly) "पंद्रह मिनट काफ़ी हैं।" else "Aaiye, kuchh guftagu ho jaaye. Fifteen minutes is plenty.")
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .build())
    }
}
