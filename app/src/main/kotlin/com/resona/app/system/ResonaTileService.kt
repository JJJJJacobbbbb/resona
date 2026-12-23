package com.resona.app.system

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.resona.audio.ResonaAudioController
import com.resona.data.model.CuratedPresets
import com.resona.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Android Quick Settings Tile allowing instant ambient soundscape toggle from notification shade.
 */
class ResonaTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val controller = ResonaAudioController.getInstance(applicationContext)
        scope.launch {
            if (controller.playbackState.value.activeVoiceCount == 0) {
                val prefsRepo = UserPreferencesRepository(applicationContext)
                val prefs = prefsRepo.preferences.first()
                val snapshot = prefsRepo.decodeSnapshot(prefs.lastSnapshotJson)
                    ?: CuratedPresets.defaults.first().snapshot
                controller.updateSnapshot(snapshot, prefs.lastSceneName)
            }
            controller.togglePlayback()
            syncTileState()
        }
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val state = ResonaAudioController.getInstance(applicationContext).playbackState.value
        tile.state = if (state.isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = state.sceneTitle
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
