package com.example

import android.app.Application
import com.example.audio.PlaybackStateCoordinator
import com.example.data.SettingsRepository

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
