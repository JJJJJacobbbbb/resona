package com.resona.audio.timer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class TimerMode {
    IDLE,
    SLEEP,
    POMODORO_FOCUS,
    POMODORO_BREAK
}

data class TimerState(
    val mode: TimerMode = TimerMode.IDLE,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val completedFocusCycles: Int = 0
) {
    val isActive: Boolean get() = mode != TimerMode.IDLE && remainingSeconds > 0
    val progress: Float
        get() = if (totalSeconds <= 0) 0f else 1f - (remainingSeconds.toFloat() / totalSeconds)
}

data class CompletedSessionEvent(
    val mode: TimerMode,
    val durationMinutes: Int,
    val timestampMillis: Long
)

/**
 * Self-contained controller for Sleep Timer (with smooth 30s fade-out curve)
 * and Focus Pomodoro cycles (with algorithmic chime transitions).
 */
class ResonaTimerController(
    private val scope: CoroutineScope,
    private val onFadeGainChanged: (Float) -> Unit,
    private val onSleepExpired: () -> Unit,
    private val onTransitionChime: () -> Unit
) {
    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private val _completedSessions = MutableSharedFlow<CompletedSessionEvent>(extraBufferCapacity = 8)
    val completedSessions: SharedFlow<CompletedSessionEvent> = _completedSessions.asSharedFlow()

    private var timerJob: Job? = null
    private var focusMinutes = 25
    private var breakMinutes = 5

    fun startSleepTimer(minutes: Int) {
        cancel()
        val totalSec = (minutes.coerceIn(1, 480)) * 60
        _state.value = TimerState(
            mode = TimerMode.SLEEP,
            totalSeconds = totalSec,
            remainingSeconds = totalSec
        )
        onFadeGainChanged(1.0f)
        timerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.value = _state.value.copy(remainingSeconds = remaining)

                // Smooth quadratic fade-out over the final 30 seconds
                if (remaining <= 30) {
                    val ratio = remaining / 30f
                    onFadeGainChanged(ratio * ratio)
                }
            }
            _completedSessions.tryEmit(
                CompletedSessionEvent(TimerMode.SLEEP, minutes, System.currentTimeMillis())
            )
            onSleepExpired()
            onFadeGainChanged(1.0f)
            _state.value = TimerState()
        }
    }

    fun startPomodoro(focusMins: Int = 25, breakMins: Int = 5) {
        cancel()
        focusMinutes = focusMins.coerceIn(5, 120)
        breakMinutes = breakMins.coerceIn(1, 30)
        runPomodoroPhase(TimerMode.POMODORO_FOCUS, cycles = 0)
    }

    private fun runPomodoroPhase(mode: TimerMode, cycles: Int) {
        val mins = if (mode == TimerMode.POMODORO_FOCUS) focusMinutes else breakMinutes
        val totalSec = mins * 60
        _state.value = TimerState(
            mode = mode,
            totalSeconds = totalSec,
            remainingSeconds = totalSec,
            completedFocusCycles = cycles
        )
        onFadeGainChanged(1.0f)
        timerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.value = _state.value.copy(remainingSeconds = remaining)
            }
            onTransitionChime()
            if (mode == TimerMode.POMODORO_FOCUS) {
                val nextCycles = cycles + 1
                _completedSessions.tryEmit(
                    CompletedSessionEvent(TimerMode.POMODORO_FOCUS, focusMinutes, System.currentTimeMillis())
                )
                runPomodoroPhase(TimerMode.POMODORO_BREAK, nextCycles)
            } else {
                runPomodoroPhase(TimerMode.POMODORO_FOCUS, cycles)
            }
        }
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        onFadeGainChanged(1.0f)
        _state.value = TimerState()
    }
}
