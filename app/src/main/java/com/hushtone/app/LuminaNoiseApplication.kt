package com.hushtone.app

import android.app.Application
import com.hushtone.app.audio.PlaybackStateCoordinator
import com.hushtone.app.data.SettingsRepository

class LuminaNoiseApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var coordinator: PlaybackStateCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        coordinator = PlaybackStateCoordinator(this)
    }
}
