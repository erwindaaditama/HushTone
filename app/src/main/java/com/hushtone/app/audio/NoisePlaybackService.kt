package com.hushtone.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hushtone.app.HushToneApplication
import com.hushtone.app.MainActivity
import com.hushtone.app.R
import com.hushtone.app.model.NoiseType
import com.hushtone.app.model.TimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class NoisePlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "hushtone_playback_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.hushtone.app.audio.ACTION_START"
        const val ACTION_STOP = "com.hushtone.app.audio.ACTION_STOP"
        const val ACTION_DETACH_KEEP_AUDIO = "com.hushtone.app.audio.ACTION_DETACH_KEEP_AUDIO"
    }

    private lateinit var coordinator: PlaybackStateCoordinator
    private lateinit var audioManager: AudioManager
    private lateinit var notificationManager: NotificationManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateObserverJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var isNoisyReceiverRegistered = false
    private var detachedKeepingAudio = false

    private var lastNotifiedNoise: NoiseType? = null
    private var lastNotifiedTimerActive: Boolean = false
    private var lastNotifiedTotalMs: Long = 0L
    private var lastNotifiedRemainingMs: Long = 0L

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                handleStopRequest()
            }
        }
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> handleStopRequest()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                val currentVol = coordinator.masterVolume.value
                coordinator.dspEngine.setMasterVolume(currentVol * 0.35f)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                coordinator.dspEngine.setMasterVolume(coordinator.masterVolume.value)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        coordinator = (application as HushToneApplication).coordinator
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStartRequest()
            ACTION_STOP -> handleStopRequest()
            ACTION_DETACH_KEEP_AUDIO -> handleDetachKeepAudio()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stateObserverJob?.cancel()
        serviceScope.cancel()
        releaseAudioFocus()
        unregisterNoisyReceiver()
        releaseWakeLock()
        if (!detachedKeepingAudio) {
            coordinator.dspEngine.releaseImmediate()
        }
        super.onDestroy()
    }

    private fun handleStartRequest() {
        detachedKeepingAudio = false
        val initialNoise = coordinator.noiseType.value
        val initialTimer = coordinator.timerState.value
        recordNotificationSnapshot(initialNoise, initialTimer)

        val notification = buildMinimalNativeNotification(initialNoise, initialTimer)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startObservingStateForNotification()
        requestAudioFocus()
        registerNoisyReceiver()
        acquireWakeLock()

        coordinator.dspEngine.start()
    }

    private fun startObservingStateForNotification() {
        stateObserverJob?.cancel()
        stateObserverJob = serviceScope.launch {
            combine(coordinator.noiseType, coordinator.timerState) { noise, timer ->
                noise to timer
            }.collect { (noise, timer) ->
                if (!coordinator.isPlaying.value || !coordinator.notificationsEnabled.value || detachedKeepingAudio) {
                    return@collect
                }
                val isTimerActive = timer.isConfigured && timer.remainingMs > 0L
                val timerResetOrChanged = isTimerActive && (
                    timer.totalDurationMs != lastNotifiedTotalMs ||
                        timer.remainingMs > lastNotifiedRemainingMs + 1500L
                    )
                val needsRefresh = noise != lastNotifiedNoise ||
                    isTimerActive != lastNotifiedTimerActive ||
                    timerResetOrChanged

                if (needsRefresh) {
                    recordNotificationSnapshot(noise, timer)
                    notificationManager.notify(
                        NOTIFICATION_ID,
                        buildMinimalNativeNotification(noise, timer)
                    )
                } else if (isTimerActive) {
                    lastNotifiedRemainingMs = timer.remainingMs
                }
            }
        }
    }

    private fun recordNotificationSnapshot(noise: NoiseType, timer: TimerState) {
        val isTimerActive = timer.isConfigured && timer.remainingMs > 0L
        lastNotifiedNoise = noise
        lastNotifiedTimerActive = isTimerActive
        lastNotifiedTotalMs = if (isTimerActive) timer.totalDurationMs else 0L
        lastNotifiedRemainingMs = if (isTimerActive) timer.remainingMs else 0L
    }

    private fun handleDetachKeepAudio() {
        detachedKeepingAudio = true
        stateObserverJob?.cancel()
        stateObserverJob = null
        releaseAudioFocus()
        unregisterNoisyReceiver()
        releaseWakeLock()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun handleStopRequest() {
        detachedKeepingAudio = false
        stateObserverJob?.cancel()
        stateObserverJob = null
        coordinator.markStoppedFromService()
        releaseAudioFocus()
        unregisterNoisyReceiver()

        coordinator.dspEngine.stopWithFade {
            releaseWakeLock()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            stopSelf()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_description)
                setShowBadge(false)
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildMinimalNativeNotification(
        noiseType: NoiseType,
        timerState: TimerState
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPendingIntent = PendingIntent.getBroadcast(
            this,
            1,
            Intent(this, NoisePlaybackReceiver::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isAndroid12OrNewer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val notificationTitle = if (isAndroid12OrNewer) {
            "${noiseType.title} • ${getString(R.string.notif_swipe_to_stop)}"
        } else {
            "${noiseType.title} • Playing"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_hushtone)
            .setContentTitle(notificationTitle)
            .setContentIntent(openAppIntent)
            .setDeleteIntent(stopPendingIntent)
            .setOngoing(!isAndroid12OrNewer)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (!isAndroid12OrNewer) {
            builder.addAction(
                R.drawable.ic_stat_hushtone,
                getString(R.string.notif_action_stop),
                stopPendingIntent
            )
        }

        if (timerState.isConfigured && timerState.remainingMs > 0L) {
            builder
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis() + timerState.remainingMs)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            builder
                .setShowWhen(false)
                .setUsesChronometer(false)
        }

        return builder.build()
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
            audioFocusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    private fun releaseAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusListener)
        }
    }

    private fun registerNoisyReceiver() {
        if (!isNoisyReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isNoisyReceiverRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (isNoisyReceiverRegistered) {
            try {
                unregisterReceiver(noisyReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            isNoisyReceiverRegistered = false
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HushTone::AudioDspWakeLock").apply {
            setReferenceCounted(false)
            acquire(12 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
        wakeLock = null
    }
}
