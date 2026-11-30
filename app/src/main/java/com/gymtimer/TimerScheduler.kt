package com.gymtimer

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Starts / cancels the timer. The countdown itself is an exact alarm, so it fires
 * even if the app is closed or the phone is dozing.
 */
object TimerScheduler {
    const val ACTION_DONE = "com.gymtimer.ACTION_TIMER_DONE"

    @SuppressLint("ScheduleExactAlarm")
    fun start(context: Context, store: TimerStore, seconds: Int) {
        Notifications.cancelDone(context)

        val endAt = System.currentTimeMillis() + seconds * 1000L
        store.endAtMillis = endAt
        store.totalSeconds = seconds

        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = pendingIntent(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
        } else {
            // Exact alarms not allowed (shouldn't happen for a timer app) - still fire, just less precisely.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
        }
    }

    fun cancel(context: Context, store: TimerStore) {
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent(context))
        store.endAtMillis = 0L
        Notifications.cancelDone(context)
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, TimerReceiver::class.java).setAction(ACTION_DONE)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
