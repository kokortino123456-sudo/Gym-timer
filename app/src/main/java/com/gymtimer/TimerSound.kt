package com.gymtimer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Plays res/raw/timer_done when the timer ends.
 *
 * - Headphones connected (wired, USB or Bluetooth): played as media, which Android sends
 *   ONLY to the headphones, at your music volume. Music ducks briefly underneath it.
 * - No headphones: played as an alarm on the phone speaker, so it's loud and still
 *   plays in silent mode.
 *
 * (Alarm sounds always play on the speaker AND the headphones, which is why we don't
 * use the alarm route when headphones are connected.)
 */
object TimerSound {

    private val HEADPHONE_TYPES: Set<Int> = buildSet {
        add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
        add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        add(AudioDeviceInfo.TYPE_USB_HEADSET)
        add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(AudioDeviceInfo.TYPE_BLE_HEADSET)
            add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
        }
    }

    fun headphonesConnected(audio: AudioManager): Boolean =
        audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADPHONE_TYPES }

    /** Plays the sound once; [onDone] runs when it has finished (or failed). */
    fun play(context: Context, onDone: () -> Unit) {
        val audio = context.getSystemService(AudioManager::class.java)
        val usage = if (headphonesConnected(audio)) {
            AudioAttributes.USAGE_MEDIA
        } else {
            AudioAttributes.USAGE_ALARM
        }
        val attributes = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .build()
        audio.requestAudioFocus(focus)

        val player = MediaPlayer.create(context, R.raw.timer_done, attributes, audio.generateAudioSessionId())
        if (player == null) {
            audio.abandonAudioFocusRequest(focus)
            onDone()
            return
        }

        val handler = Handler(Looper.getMainLooper())
        var finished = false
        fun finish() {
            if (finished) return
            finished = true
            handler.removeCallbacksAndMessages(null)
            player.release()
            audio.abandonAudioFocusRequest(focus)
            onDone()
        }

        player.setOnCompletionListener { finish() }
        player.setOnErrorListener { _, _, _ -> finish(); true }
        handler.postDelayed({ finish() }, 8_000) // safety net if completion never arrives
        player.start()
    }
}
