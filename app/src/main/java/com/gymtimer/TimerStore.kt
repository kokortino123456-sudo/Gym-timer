package com.gymtimer

import android.content.Context
import androidx.core.content.edit

/** Tiny persistence layer so a running timer survives the app being closed or killed. */
class TimerStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("gym_timer", Context.MODE_PRIVATE)

    /** Duration picked on the main screen, in seconds. */
    var selectedSeconds: Int
        get() = prefs.getInt(KEY_SELECTED, 60)
        set(value) = prefs.edit { putInt(KEY_SELECTED, value) }

    /** Duration of the timer that is running / last ran, in seconds (for the progress ring). */
    var totalSeconds: Int
        get() = prefs.getInt(KEY_TOTAL, 0)
        set(value) = prefs.edit { putInt(KEY_TOTAL, value) }

    /** Wall-clock time (ms) the running timer ends at, or 0 when no timer was started. */
    var endAtMillis: Long
        get() = prefs.getLong(KEY_END_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_END_AT, value) }

    var askedNotificationPermission: Boolean
        get() = prefs.getBoolean(KEY_ASKED_NOTIF, false)
        set(value) = prefs.edit { putBoolean(KEY_ASKED_NOTIF, value) }

    private companion object {
        const val KEY_SELECTED = "selected_seconds"
        const val KEY_TOTAL = "total_seconds"
        const val KEY_END_AT = "end_at_millis"
        const val KEY_ASKED_NOTIF = "asked_notification_permission"
    }
}
