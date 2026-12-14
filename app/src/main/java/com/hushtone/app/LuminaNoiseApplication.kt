package com.hushtone.app

import android.app.Application
import com.hushtone.app.audio.PlaybackStateCoordinator
import com.hushtone.app.data.SettingsRepository
import com.hushtone.app.update.GitHubUpdateRepository

class LuminaNoiseApplication : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var coordinator: PlaybackStateCoordinator
        private set

    internal lateinit var updateRepository: GitHubUpdateRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        coordinator = PlaybackStateCoordinator(this)
        updateRepository = GitHubUpdateRepository(this)
    }
}
