package com.hushtone.app.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hushtone.app.HushToneApplication

class NoisePlaybackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == NoisePlaybackService.ACTION_STOP) {
            val app = context.applicationContext as? HushToneApplication
            app?.coordinator?.stopPlayback()
        }
    }
}
