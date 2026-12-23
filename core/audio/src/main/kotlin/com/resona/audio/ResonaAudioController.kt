package com.resona.audio

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.resona.audio.engine.AudioTrackPlayer
import com.resona.audio.focus.AudioFocusController
import com.resona.audio.service.ResonaPlaybackService
import com.resona.audio.timer.CompletedSessionEvent
import com.resona.audio.timer.ResonaTimerController
import com.resona.audio.timer.TimerState
import com.resona.dsp.engine.ResonaAudioEngine
import com.resona.dsp.model.EngineSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max

data class PlaybackState(
    val isPlaying: Boolean = false,
    val sceneTitle: String = "自定义唱片",
    val activeVoiceCount: Int = 0
)

/**
 * Facade coordinating [ResonaAudioEngine], [AudioTrackPlayer], [AudioFocusController],
 * [ResonaTimerController], and foreground [ResonaPlaybackService].
 * Supports configurable cosine S-curve fade-in/out for play/pause and track crossfading.
 */
class ResonaAudioController private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val engine = ResonaAudioEngine(sampleRate = 44100f)
    private val player = AudioTrackPlayer(
        engine = engine,
        onFatalError = {
            mainHandler.post {
                _playbackState.value = _playbackState.value.copy(isPlaying = false)
                notifyMediaSession()
            }
        }
    )

    private val snapshotLock = Any()

    @Volatile
    private var baseSnapshot = EngineSnapshot()

    @Volatile
    private var duckMultiplier = 1.0f

    @Volatile
    private var sleepFadeMultiplier = 1.0f

    @Volatile
    private var crossfadeMultiplier = 1.0f
    @Volatile
    private var isCrossfadingOut = false
    @Volatile
    private var pendingCrossfadeSnapshot: EngineSnapshot? = null
    @Volatile
    private var pendingCrossfadeTitle: String? = null
    private var crossfadeJob: Job? = null

    @Volatile
    private var playPauseMultiplier = 1.0f
    private var playPauseFadeJob: Job? = null

    @Volatile
    var playPauseFadeMs: Int = 500

    @Volatile
    var switchFadeMs: Int = 800

    @Volatile
    private var mediaStateListener: (() -> Unit)? = null
    @Volatile
    private var systemSyncListener: (() -> Unit)? = null
    @Volatile
    private var onSkipPreviousHandler: (() -> Unit)? = null
    @Volatile
    private var onSkipNextHandler: (() -> Unit)? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _meterLevels = MutableStateFlow<Map<String, Float>>(emptyMap())
    val meterLevels: StateFlow<Map<String, Float>> = _meterLevels.asStateFlow()

    private val focusController = AudioFocusController(
        context = appContext,
        onPauseRequested = { pause(abandonFocus = false) },
        onResumeRequested = { play() },
        onDuckMultiplierChanged = { mult ->
            duckMultiplier = mult
            pushCombinedSnapshot()
        }
    )

    private val timerController = ResonaTimerController(
        scope = scope,
        onFadeGainChanged = { fade ->
            sleepFadeMultiplier = fade
            pushCombinedSnapshot()
        },
        onSleepExpired = { pause(abandonFocus = true, immediate = true) },
        onTransitionChime = { engine.triggerTransitionChime() }
    )

    val timerState: StateFlow<TimerState> = timerController.state
    val completedSessions: SharedFlow<CompletedSessionEvent> = timerController.completedSessions

    init {
        scope.launch {
            while (true) {
                if (_playbackState.value.isPlaying) {
                    _meterLevels.value = engine.readMeterSnapshot()
                } else if (_meterLevels.value.isNotEmpty()) {
                    _meterLevels.value = emptyMap()
                }
                delay(40L)
            }
        }
    }

    fun attachMediaStateListener(listener: (() -> Unit)?) {
        mediaStateListener = listener
    }

    fun attachSystemSyncListener(listener: (() -> Unit)?) {
        systemSyncListener = listener
    }

    fun attachSkipHandlers(onPrevious: (() -> Unit)?, onNext: (() -> Unit)?) {
        onSkipPreviousHandler = onPrevious
        onSkipNextHandler = onNext
    }

    fun requestSkipPrevious() {
        mainHandler.post { onSkipPreviousHandler?.invoke() }
    }

    fun requestSkipNext() {
        mainHandler.post { onSkipNextHandler?.invoke() }
    }

    fun updateSnapshot(
        snapshot: EngineSnapshot,
        sceneTitle: String? = null,
        cancelCrossfade: Boolean = false
    ) {
        synchronized(snapshotLock) {
            if (cancelCrossfade) {
                crossfadeJob?.cancel()
                crossfadeJob = null
                isCrossfadingOut = false
                pendingCrossfadeSnapshot = null
                pendingCrossfadeTitle = null
                crossfadeMultiplier = 1.0f
                baseSnapshot = snapshot
                pushCombinedSnapshotLocked()
            } else if (isCrossfadingOut) {
                // Keep fading out the outgoing record cleanly; buffer live turntable rotations
                // and edits for the incoming record so they apply seamlessly at the trough swap.
                pendingCrossfadeSnapshot = snapshot
                if (sceneTitle != null) pendingCrossfadeTitle = sceneTitle
                if (baseSnapshot.masterGain != snapshot.masterGain) {
                    baseSnapshot = baseSnapshot.copy(masterGain = snapshot.masterGain)
                    pushCombinedSnapshotLocked()
                }
            } else {
                // Normal playback OR Phase 2 (fading in the incoming record): update snapshot
                // in-place without canceling crossfadeJob or resetting crossfadeMultiplier.
                baseSnapshot = snapshot
                pushCombinedSnapshotLocked()
            }
        }
        val prev = _playbackState.value
        val updatedTitle = sceneTitle ?: prev.sceneTitle
        val activeCount = snapshot.voices.count { !it.muted }
        if (updatedTitle != prev.sceneTitle || activeCount != prev.activeVoiceCount) {
            _playbackState.value = prev.copy(
                sceneTitle = updatedTitle,
                activeVoiceCount = activeCount
            )
            notifyMediaSession()
        }
    }

    /**
     * Cosine S-curve crossfade when switching presets/records, driven by [switchFadeMs].
     */
    fun crossfadeToSnapshot(snapshot: EngineSnapshot, sceneTitle: String) {
        val totalMs = switchFadeMs.coerceIn(0, 5000)
        if (!_playbackState.value.isPlaying || totalMs <= 0) {
            updateSnapshot(snapshot, sceneTitle, cancelCrossfade = true)
            return
        }
        synchronized(snapshotLock) {
            crossfadeJob?.cancel()
            isCrossfadingOut = true
            pendingCrossfadeSnapshot = snapshot
            pendingCrossfadeTitle = sceneTitle
        }
        crossfadeJob = scope.launch {
            val startGain = crossfadeMultiplier.coerceIn(0f, 1f)
            val halfOutMs = (totalMs * 0.45f * startGain).toLong()
            val inMs = max(16L, (totalMs * 0.55f).toLong())

            // Phase 1: Smooth cosine fade-out of outgoing record to silence (0.0f)
            if (startGain > 0.01f && halfOutMs >= 16L) {
                val outSteps = max(1, (halfOutMs / 16L).toInt())
                val outDelay = halfOutMs / outSteps
                for (i in 1..outSteps) {
                    val t = i.toFloat() / outSteps
                    val eased = cosineEase(t)
                    crossfadeMultiplier = startGain * (1f - eased)
                    pushCombinedSnapshot()
                    delay(outDelay)
                }
            }

            // Trough: atomically swap DSP scene to the latest incoming snapshot
            val targetSnap: EngineSnapshot
            val targetTitle: String
            synchronized(snapshotLock) {
                targetSnap = pendingCrossfadeSnapshot ?: snapshot
                targetTitle = pendingCrossfadeTitle ?: sceneTitle
                baseSnapshot = targetSnap
                pendingCrossfadeSnapshot = null
                pendingCrossfadeTitle = null
                isCrossfadingOut = false
                crossfadeMultiplier = 0.0f
                pushCombinedSnapshotLocked()
            }
            _playbackState.value = _playbackState.value.copy(
                sceneTitle = targetTitle,
                activeVoiceCount = targetSnap.voices.count { !it.muted }
            )
            notifyMediaSession()

            // Phase 2: Smooth cosine fade-in of incoming record to 1.0f
            val inSteps = max(1, (inMs / 16L).toInt())
            val inDelay = inMs / inSteps
            for (i in 1..inSteps) {
                val t = i.toFloat() / inSteps
                val eased = cosineEase(t)
                crossfadeMultiplier = eased
                pushCombinedSnapshot()
                delay(inDelay)
            }
            crossfadeMultiplier = 1.0f
            pushCombinedSnapshot()
        }
    }

    fun play() {
        if (baseSnapshot.voices.isEmpty()) return
        if (!focusController.requestFocus()) return

        val wasFadingOut = playPauseFadeJob?.isActive == true
        playPauseFadeJob?.cancel()

        val fadeMs = playPauseFadeMs.coerceIn(0, 5000)
        if (fadeMs <= 0) {
            playPauseMultiplier = 1.0f
            pushCombinedSnapshot()
            player.start()
        } else {
            val startGain = if (wasFadingOut) playPauseMultiplier.coerceIn(0f, 1f) else 0f
            playPauseMultiplier = startGain
            pushCombinedSnapshot()
            player.start()
            val remainingMs = max(16L, (fadeMs * (1f - startGain)).toLong())
            playPauseFadeJob = scope.launch {
                val steps = max(1, (remainingMs / 16L).toInt())
                val stepDelay = remainingMs / steps
                for (i in 1..steps) {
                    val t = i.toFloat() / steps
                    playPauseMultiplier = startGain + (1f - startGain) * cosineEase(t)
                    pushCombinedSnapshot()
                    delay(stepDelay)
                }
                playPauseMultiplier = 1.0f
                pushCombinedSnapshot()
            }
        }

        _playbackState.value = _playbackState.value.copy(isPlaying = true)
        ensureServiceStarted()
        notifyMediaSession()
    }

    fun pause(abandonFocus: Boolean = true, immediate: Boolean = false) {
        playPauseFadeJob?.cancel()
        synchronized(snapshotLock) {
            if (isCrossfadingOut) {
                crossfadeJob?.cancel()
                crossfadeJob = null
                pendingCrossfadeSnapshot?.let { baseSnapshot = it }
                pendingCrossfadeSnapshot = null
                pendingCrossfadeTitle = null
                isCrossfadingOut = false
                crossfadeMultiplier = 1.0f
            }
        }
        val wasPlaying = _playbackState.value.isPlaying
        _playbackState.value = _playbackState.value.copy(isPlaying = false)
        notifyMediaSession()

        val fadeMs = if (immediate) 0 else playPauseFadeMs.coerceIn(0, 5000)
        if (!wasPlaying || fadeMs <= 0) {
            player.pause()
            playPauseMultiplier = 1.0f
            if (abandonFocus) focusController.abandonFocus()
            return
        }

        val startGain = playPauseMultiplier.coerceIn(0f, 1f)
        val remainingMs = max(16L, (fadeMs * startGain).toLong())
        playPauseFadeJob = scope.launch {
            val steps = max(1, (remainingMs / 16L).toInt())
            val stepDelay = remainingMs / steps
            for (i in 1..steps) {
                val t = i.toFloat() / steps
                playPauseMultiplier = startGain * (1f - cosineEase(t))
                pushCombinedSnapshot()
                delay(stepDelay)
            }
            playPauseMultiplier = 0f
            pushCombinedSnapshot()
            player.pause()
            if (abandonFocus) {
                focusController.abandonFocus()
            }
        }
    }

    fun togglePlayback() {
        if (_playbackState.value.isPlaying) pause() else play()
    }

    fun startSleepTimer(minutes: Int) {
        if (!_playbackState.value.isPlaying && baseSnapshot.voices.isNotEmpty()) {
            play()
        }
        timerController.startSleepTimer(minutes)
    }

    fun startPomodoro(focusMinutes: Int = 25, breakMinutes: Int = 5) {
        if (!_playbackState.value.isPlaying && baseSnapshot.voices.isNotEmpty()) {
            play()
        }
        timerController.startPomodoro(focusMinutes, breakMinutes)
    }

    fun cancelTimer() {
        timerController.cancel()
    }

    fun previewChime() {
        engine.triggerTransitionChime()
    }

    private fun cosineEase(t: Float): Float {
        val clamped = t.coerceIn(0f, 1f)
        return (0.5 - 0.5 * cos(PI * clamped)).toFloat()
    }

    private fun pushCombinedSnapshot() {
        synchronized(snapshotLock) {
            pushCombinedSnapshotLocked()
        }
    }

    private fun pushCombinedSnapshotLocked() {
        val combinedFade = (duckMultiplier * sleepFadeMultiplier * crossfadeMultiplier * playPauseMultiplier)
            .coerceIn(0f, 1f)
        engine.updateSnapshot(baseSnapshot.copy(fadeGain = combinedFade))
    }

    private fun ensureServiceStarted() {
        val intent = Intent(appContext, ResonaPlaybackService::class.java).apply {
            action = ResonaPlaybackService.ACTION_START
        }
        try {
            ContextCompat.startForegroundService(appContext, intent)
        } catch (_: Throwable) {
            // Foreground service start restricted from background on Android 12+; audio still plays in-process
        }
    }

    private fun notifyMediaSession() {
        mainHandler.post {
            mediaStateListener?.invoke()
            systemSyncListener?.invoke()
        }
    }

    companion object {
        @Volatile
        private var instance: ResonaAudioController? = null

        fun getInstance(context: Context): ResonaAudioController {
            return instance ?: synchronized(this) {
                instance ?: ResonaAudioController(context.applicationContext).also { instance = it }
            }
        }
    }
}
