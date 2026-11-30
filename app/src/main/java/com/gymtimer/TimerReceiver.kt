package com.gymtimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fired by the alarm when the timer runs out. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TimerScheduler.ACTION_DONE) {
            Notifications.showDone(context)
        }
    }
}
