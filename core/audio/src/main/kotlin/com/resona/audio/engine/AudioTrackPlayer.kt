package com.resona.audio.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.resona.dsp.engine.ResonaAudioEngine
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns a dedicated high-priority audio rendering thread that pulls stereo float PCM
 * from [ResonaAudioEngine] and streams it to Android's [AudioTrack].
 *
 * Hardened against Bluetooth route changes, ERROR_DEAD_OBJECT, and OEM power policies
 * with automatic track recovery and full exception containment.
 */
class AudioTrackPlayer(
    private val engine: ResonaAudioEngine,
    private val blockFrames: Int = 512,
    private val onFatalError: (() -> Unit)? = null
) {
    private val isPlayingFlag = AtomicBoolean(false)
    private var renderThread: Thread? = null
    private val lock = Any()

    val isPlaying: Boolean
        get() = isPlayingFlag.get()

    fun start() {
        synchronized(lock) {
            if (isPlayingFlag.getAndSet(true)) return
            val thread = Thread(::renderLoop, "Resona-DSP-AudioThread").apply {
                isDaemon = true
            }
            renderThread = thread
            thread.start()
        }
    }

    fun pause() {
        val threadToJoin: Thread?
        synchronized(lock) {
            if (!isPlayingFlag.getAndSet(false)) return
            threadToJoin = renderThread
            renderThread = null
        }
        try {
            threadToJoin?.interrupt()
            threadToJoin?.join(500L)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    fun release() {
        pause()
        engine.reset()
    }

    private fun buildAudioTrack(sampleRate: Int): AudioTrack {
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_FLOAT
        )
        // Use a generous buffer (at least 4 blocks) to prevent underruns on screen-off / Doze
        val safeMin = if (minBufBytes > 0) minBufBytes else blockFrames * 2 * Float.SIZE_BYTES * 4
        val bufferBytes = maxOf(safeMin * 2, blockFrames * 2 * Float.SIZE_BYTES * 4)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        return AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun renderLoop() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        } catch (_: Throwable) {
            // Non-fatal on restricted devices
        }

        val sampleRate = engine.sampleRate.toInt()
        val pcmBuffer = FloatArray(blockFrames * 2)
        var consecutiveRecoveries = 0

        while (isPlayingFlag.get()) {
            var track: AudioTrack? = null
            try {
                track = buildAudioTrack(sampleRate)
                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    track.release()
                    track = null
                    consecutiveRecoveries++
                    if (consecutiveRecoveries > 3) break
                    Thread.sleep(150L)
                    continue
                }

                track.play()
                consecutiveRecoveries = 0

                while (isPlayingFlag.get()) {
                    engine.renderInterleavedStereo(pcmBuffer, blockFrames)
                    val written = track.write(
                        pcmBuffer,
                        0,
                        pcmBuffer.size,
                        AudioTrack.WRITE_BLOCKING
                    )
                    if (written == AudioTrack.ERROR_DEAD_OBJECT) {
                        // Audio route changed (e.g. Bluetooth disconnect/reconnect); recreate track cleanly
                        break
                    } else if (written < 0) {
                        Thread.sleep(30L)
                        break
                    }
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            } catch (_: Throwable) {
                consecutiveRecoveries++
                if (consecutiveRecoveries > 3) break
                try {
                    Thread.sleep(150L)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            } finally {
                safeReleaseTrack(track)
            }
        }

        if (isPlayingFlag.getAndSet(false)) {
            onFatalError?.invoke()
        }
    }

    private fun safeReleaseTrack(track: AudioTrack?) {
        if (track == null) return
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
                track.flush()
            }
        } catch (_: Throwable) {
            // Already stopped
        } finally {
            try {
                track.release()
            } catch (_: Throwable) {
                // Ignore double-release
            }
        }
    }
}
