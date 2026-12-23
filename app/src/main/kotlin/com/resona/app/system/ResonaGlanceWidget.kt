package com.resona.app.system

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.resona.app.MainActivity
import com.resona.audio.ResonaAudioController
import com.resona.data.model.CuratedPresets
import com.resona.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.flow.first

class ResonaGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val controller = ResonaAudioController.getInstance(context)
        val state = controller.playbackState.value
        val displayTitle = if (state.activeVoiceCount == 0) {
            UserPreferencesRepository(context).getCachedLastStageSync()?.first ?: state.sceneTitle
        } else {
            state.sceneTitle
        }
        provideContent {
            WidgetBody(
                sceneTitle = displayTitle,
                isPlaying = state.isPlaying
            )
        }
    }

    @Composable
    private fun WidgetBody(sceneTitle: String, isPlaying: Boolean) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFFF1E8D8)))
                .cornerRadius(20.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "RESONA",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF6B5849)),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                Text(
                    text = sceneTitle,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF2B1C12)),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = GlanceModifier.width(12.dp))
            Text(
                text = if (isPlaying) "暂停" else "播放",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF1E8D8)),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier
                    .background(ColorProvider(if (isPlaying) Color(0xFF2B1C12) else Color(0xFFD95F38)))
                    .cornerRadius(16.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable(actionRunCallback<TogglePlaybackAction>())
            )
        }
    }
}

class TogglePlaybackAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val controller = ResonaAudioController.getInstance(context)
        if (controller.playbackState.value.activeVoiceCount == 0) {
            val prefsRepo = UserPreferencesRepository(context)
            val prefs = prefsRepo.preferences.first()
            val snapshot = prefsRepo.decodeSnapshot(prefs.lastSnapshotJson)
                ?: CuratedPresets.defaults.first().snapshot
            controller.updateSnapshot(snapshot, prefs.lastSceneName)
        }
        controller.togglePlayback()
        ResonaGlanceWidget().update(context, glanceId)
    }
}

class ResonaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ResonaGlanceWidget()
}
