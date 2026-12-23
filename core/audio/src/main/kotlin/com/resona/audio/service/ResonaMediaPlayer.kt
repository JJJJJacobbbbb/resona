package com.resona.audio.service

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Media3 [SimpleBasePlayer] bridge exposing our pure-DSP audio engine as a music player
 * to Android's lock screen, Bluetooth headset buttons (play/pause/prev/next), and Android Auto.
 */
@OptIn(UnstableApi::class)
class ResonaMediaPlayer(
    looper: Looper,
    private val isPlayingProvider: () -> Boolean,
    private val sceneTitleProvider: () -> String,
    private val artworkDataProvider: () -> ByteArray? = { null },
    private val onPlayCommand: () -> Unit,
    private val onPauseCommand: () -> Unit,
    private val onStopCommand: () -> Unit,
    private val onPreviousCommand: () -> Unit,
    private val onNextCommand: () -> Unit
) : SimpleBasePlayer(looper) {

    fun notifyExternalStateChanged() {
        invalidateState()
    }

    override fun getState(): State {
        val playing = isPlayingProvider()
        val title = sceneTitleProvider().ifBlank { "Resona" }
        val artworkBytes = artworkDataProvider()
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist("Resona 实时声景")
            .apply {
                if (artworkBytes != null && artworkBytes.isNotEmpty()) {
                    setArtworkData(artworkBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                }
            }
            .build()

        fun buildSlot(id: String): MediaItemData = MediaItemData.Builder(id)
            .setMediaItem(
                MediaItem.Builder()
                    .setMediaId(id)
                    .setMediaMetadata(metadata)
                    .build()
            )
            .setMediaMetadata(metadata)
            .setIsDynamic(true)
            .build()

        // 3-slot virtual playlist (index 1 is always current) so lock screen & Bluetooth headsets
        // reliably enable both Previous and Next skip commands.
        val playlist = listOf(
            buildSlot("resona-prev"),
            buildSlot("resona-current"),
            buildSlot("resona-next")
        )

        val commands = Player.Commands.Builder()
            .add(Player.COMMAND_PLAY_PAUSE)
            .add(Player.COMMAND_STOP)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_NEXT)
            .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
            .add(Player.COMMAND_GET_METADATA)
            .build()

        return State.Builder()
            .setAvailableCommands(commands)
            .setPlayWhenReady(playing, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackState(STATE_READY)
            .setPlaylist(playlist)
            .setCurrentMediaItemIndex(1)
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) onPlayCommand() else onPauseCommand()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int
    ): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> onNextCommand()
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> onPreviousCommand()
            else -> {
                if (mediaItemIndex > 1) onNextCommand()
                else if (mediaItemIndex == 0) onPreviousCommand()
            }
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        onStopCommand()
        return Futures.immediateVoidFuture()
    }
}
