package com.resona.audio.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import android.os.Looper
import android.os.PowerManager
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaStyleNotificationHelper
import com.resona.audio.ResonaAudioController

/**
 * Foreground [MediaSessionService] keeping Resona's DSP audio engine alive reliably
 * when screen-off or backgrounded, with full music-player transport controls
 * (Previous / Play-Pause / Next) on the notification shade, lock screen, and Bluetooth headsets.
 */
@OptIn(UnstableApi::class)
class ResonaPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var mediaPlayer: ResonaMediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var appIconBitmap: Bitmap? = null
    private var appIconPngBytes: ByteArray? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        prepareAppIconArtwork()

        val controller = ResonaAudioController.getInstance(applicationContext)
        val player = ResonaMediaPlayer(
            looper = Looper.getMainLooper(),
            isPlayingProvider = { controller.playbackState.value.isPlaying },
            sceneTitleProvider = { controller.playbackState.value.sceneTitle },
            artworkDataProvider = { appIconPngBytes },
            onPlayCommand = { controller.play() },
            onPauseCommand = { controller.pause() },
            onStopCommand = {
                controller.pause()
                stopForegroundCompat(removeNotification = true)
                stopSelf()
            },
            onPreviousCommand = { controller.requestSkipPrevious() },
            onNextCommand = { controller.requestSkipNext() }
        )
        mediaPlayer = player

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val sessionActivity = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val sessionBuilder = MediaSession.Builder(this, player)
        if (sessionActivity != null) {
            sessionBuilder.setSessionActivity(sessionActivity)
        }
        mediaSession = sessionBuilder.build()

        controller.attachMediaStateListener {
            player.notifyExternalStateChanged()
            syncForegroundAndWakeLock()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val controller = ResonaAudioController.getInstance(applicationContext)
        when (intent?.action) {
            ACTION_TOGGLE -> {
                postForegroundNotification()
                controller.togglePlayback()
                syncForegroundAndWakeLock()
            }
            ACTION_PREV -> {
                postForegroundNotification()
                controller.requestSkipPrevious()
            }
            ACTION_NEXT -> {
                postForegroundNotification()
                controller.requestSkipNext()
            }
            ACTION_STOP -> {
                controller.pause()
                releaseWakeLock()
                stopForegroundCompat(removeNotification = true)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                postForegroundNotification()
                syncForegroundAndWakeLock()
            }
        }
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val controller = ResonaAudioController.getInstance(applicationContext)
        if (!controller.playbackState.value.isPlaying) {
            releaseWakeLock()
            stopForegroundCompat(removeNotification = true)
            stopSelf()
        }
    }

    override fun onDestroy() {
        val controller = ResonaAudioController.getInstance(applicationContext)
        controller.attachMediaStateListener(null)
        releaseWakeLock()
        mediaSession?.release()
        mediaSession = null
        mediaPlayer = null
        appIconBitmap?.recycle()
        appIconBitmap = null
        appIconPngBytes = null
        super.onDestroy()
    }

    private fun syncForegroundAndWakeLock() {
        val state = ResonaAudioController.getInstance(applicationContext).playbackState.value
        if (state.isPlaying) {
            acquireWakeLock()
            postForegroundNotification()
        } else {
            releaseWakeLock()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildNotification())
            stopForegroundCompat(removeNotification = false)
        }
    }

    private fun postForegroundNotification() {
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (_: Throwable) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat(removeNotification: Boolean) {
        try {
            ServiceCompat.stopForeground(
                this,
                if (removeNotification) ServiceCompat.STOP_FOREGROUND_REMOVE else ServiceCompat.STOP_FOREGROUND_DETACH
            )
        } catch (_: Throwable) {
            // Ignore if not currently in foreground
        }
    }

    private fun buildNotification(): Notification {
        val state = ResonaAudioController.getInstance(applicationContext).playbackState.value
        val title = state.sceneTitle.ifBlank { "Resona" }
        val statusText = if (state.isPlaying) {
            "正在播放 · ${state.activeVoiceCount} 轨实时空间声景"
        } else {
            "已暂停 · 轻点继续"
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                1,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val prevPendingIntent = PendingIntent.getService(
            this,
            4,
            Intent(this, ResonaPlaybackService::class.java).setAction(ACTION_PREV),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val togglePendingIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, ResonaPlaybackService::class.java).setAction(ACTION_TOGGLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextPendingIntent = PendingIntent.getService(
            this,
            5,
            Intent(this, ResonaPlaybackService::class.java).setAction(ACTION_NEXT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopPendingIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, ResonaPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .apply {
                appIconBitmap?.takeIf { !it.isRecycled }?.let { setLargeIcon(it) }
            }
            .setContentTitle(title)
            .setContentText(statusText)
            .setContentIntent(contentIntent)
            .setOngoing(state.isPlaying)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                android.R.drawable.ic_media_previous,
                "上一曲",
                prevPendingIntent
            )
            .addAction(
                if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (state.isPlaying) "暂停" else "播放",
                togglePendingIntent
            )
            .addAction(
                android.R.drawable.ic_media_next,
                "下一曲",
                nextPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "关闭",
                stopPendingIntent
            )

        mediaSession?.let { session ->
            builder.setStyle(
                MediaStyleNotificationHelper.MediaStyle(session)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        }

        return builder.build()
    }

    private fun prepareAppIconArtwork() {
        runCatching {
            val iconRes = applicationInfo.icon
            if (iconRes == 0) return
            val drawable = ContextCompat.getDrawable(this, iconRes) ?: return
            val sizePx = 256
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            appIconBitmap = bmp
            appIconPngBytes = baos.toByteArray()
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Resona 实时播放",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "保持 Resona 空间声景在锁屏与后台持续播放"
                    setShowBadge(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun acquireWakeLock() {
        try {
            val existing = wakeLock
            val timeoutMs = 10L * 60L * 60L * 1000L // 10 hours for overnight uninterrupted sleep playback
            if (existing == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Resona::SpatialDspWakeLock").apply {
                    setReferenceCounted(false)
                    acquire(timeoutMs)
                }
            } else {
                // Re-acquire refreshes timeout cleanly when setReferenceCounted(false)
                existing.acquire(timeoutMs)
            }
        } catch (_: Throwable) {
            // Non-fatal
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        } catch (_: Throwable) {
            // Ignore
        }
    }

    companion object {
        const val CHANNEL_ID = "resona_playback_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.resona.audio.ACTION_START"
        const val ACTION_TOGGLE = "com.resona.audio.ACTION_TOGGLE"
        const val ACTION_PREV = "com.resona.audio.ACTION_PREV"
        const val ACTION_NEXT = "com.resona.audio.ACTION_NEXT"
        const val ACTION_STOP = "com.resona.audio.ACTION_STOP"
    }
}
