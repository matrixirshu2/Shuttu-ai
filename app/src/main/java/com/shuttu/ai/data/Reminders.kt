package com.shuttu.ai.data

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.shuttu.ai.MainActivity

object Reminders {
    fun add(c: Context, text: String, time: Long) = schedule(c, Store(c).add("reminders", text, time))

    fun schedule(c: Context, item: Item) {
        val am = c.getSystemService(AlarmManager::class.java)
        val at = maxOf(item.time, System.currentTimeMillis() + 1000)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c, item))
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c, item))
    }

    fun cancel(c: Context, item: Item) {
        c.getSystemService(AlarmManager::class.java).cancel(intent(c, item))
        Store(c).remove("reminders", item.id)
    }

    private fun intent(c: Context, item: Item) = PendingIntent.getBroadcast(
        c, item.id.toInt(),
        Intent(c, ReminderReceiver::class.java).putExtra("id", item.id).putExtra("text", item.text),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("reminders", "Reminders", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val id = i.getLongExtra("id", 0)
        nm.notify(
            id.toInt(), Notification.Builder(c, "reminders")
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Shuttu reminder")
                .setContentText(i.getStringExtra("text"))
                .setContentIntent(open).setAutoCancel(true).build()
        )
        Store(c).remove("reminders", id)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED) Store(c).list("reminders").forEach { Reminders.schedule(c, it) }
    }
}
