package com.gymtimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fired by the alarm when the timer runs out. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TimerScheduler.ACTION_DONE) return

        Notifications.showDone(context) // silent alert + vibration

        // Keep the receiver (and the alarm's wake lock) alive until the sound has played.
        val pending = goAsync()
        TimerSound.play(context.applicationContext) { pending.finish() }
    }
}
