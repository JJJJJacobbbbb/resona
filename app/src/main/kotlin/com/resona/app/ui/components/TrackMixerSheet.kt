package com.resona.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.ResonaMotion
import com.resona.app.ui.theme.rememberResonaReducedMotion
import com.resona.app.ui.theme.pressingForVoice
import com.resona.data.model.CustomSoundSource
import com.resona.dsp.model.SoundSourceType
import com.resona.dsp.model.VoiceState
import java.util.Locale
import kotlin.math.roundToInt

private enum class MixerSubView {
    TRACK_LIST,
    ADD_SOURCE,
    VOICE_DSP
}

/**
 * Unified Music-App Track Mixer Drawer:
 * - View all sound tracks on the vinyl, adjust volumes, mute, or remove
 * - Tap any track's tune icon to open DSP fine-tuning + "在工坊中衍生/深度编辑"
 * - Tap "+ 添加声源" to pick from saved custom sounds, launch Sound Workshop, or add built-in synths
 * - Tap "另存为新唱片" to save a built-in remix as a custom record
 */
@Composable
fun TrackMixerSheetContent(
    sceneName: String,
    isBuiltIn: Boolean,
    voices: List<VoiceState>,
    customSounds: List<CustomSoundSource>,
    initialFocusVoiceId: String?,
    initialOpenAddSource: Boolean = false,
    onAddVoice: (SoundSourceType) -> Unit,
    onAddCustomSound: (CustomSoundSource) -> Unit,
    onOpenNewWorkshop: () -> Unit,
    onEditCustomSound: (CustomSoundSource) -> Unit,
    onOpenVoiceInWorkshop: (VoiceState) -> Unit,
    onGainChange: (String, Float) -> Unit,
    onToggleMute: (String) -> Unit,
    onParamChange: (String, String, Float) -> Unit,
    onResetParams: (String) -> Unit,
    onRemoveVoice: (String) -> Unit,
    onSaveAsNew: (String) -> Unit
) {
    val tp = LocalTintedPressing.current
    val reducedMotion = rememberResonaReducedMotion()
    val travelPx = with(LocalDensity.current) { 18.dp.roundToPx() }
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.74f).dp
    var subView by remember {
        mutableStateOf(
            when {
                initialOpenAddSource -> MixerSubView.ADD_SOURCE
                initialFocusVoiceId != null -> MixerSubView.VOICE_DSP
                else -> MixerSubView.TRACK_LIST
            }
        )
    }
    var tuningVoiceId by remember { mutableStateOf(initialFocusVoiceId) }
    var showSaveAsInput by remember { mutableStateOf(false) }
    var saveAsName by remember { mutableStateOf("") }

    val tuningVoice = voices.firstOrNull { it.id == tuningVoiceId }
    if (subView == MixerSubView.VOICE_DSP && tuningVoice == null) {
        subView = MixerSubView.TRACK_LIST
    }

    AnimatedContent(
        targetState = subView,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight),
        transitionSpec = {
            ResonaMotion.sideBySide(
                forward = targetState != MixerSubView.TRACK_LIST,
                travelPx = travelPx,
                reduced = reducedMotion
            )
        },
        label = "mixerSubView"
    ) { view ->
        when (view) {
            MixerSubView.TRACK_LIST -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "当前声轨",
                                style = MaterialTheme.typography.headlineSmall,
                                color = tp.ink
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isBuiltIn) {
                                    "$sceneName · 试听修改不覆盖原版"
                                } else {
                                    "$sceneName · 修改自动保存"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                color = tp.secondary
                            )
                        }
                        TintedPaperCircleButton(
                            icon = Icons.Rounded.BookmarkAdd,
                            contentDescription = "另存为新唱片",
                            active = showSaveAsInput,
                            onClick = { showSaveAsInput = !showSaveAsInput },
                            size = 40.dp,
                            iconSize = 18.dp
                        )
                    }

                    AnimatedVisibility(
                        visible = showSaveAsInput,
                        enter = ResonaMotion.inlinePanelEnter(reducedMotion),
                        exit = ResonaMotion.inlinePanelExit(reducedMotion)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TintedInputField(
                                    value = saveAsName,
                                    onValueChange = { saveAsName = it },
                                    placeholder = "输入新唱片名称...",
                                    modifier = Modifier.weight(1f)
                                )
                                TintedPillButton(
                                    onClick = {
                                        onSaveAsNew(saveAsName)
                                        saveAsName = ""
                                        showSaveAsInput = false
                                    },
                                    solidInk = true,
                                    enabled = saveAsName.isNotBlank(),
                                    height = 42.dp,
                                    modifier = Modifier.width(82.dp)
                                ) {
                                    Text("保存", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = tp.paper)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (voices.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "唱盘上还没有声源，点击下方添加",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tp.secondary
                            )
                        }
                    } else {
                        voices.forEachIndexed { idx, voice ->
                            val vPressing = tp.pressingForVoice(voice)
                            val dotColor = if (voice.muted) tp.tertiary else Color(voice.effectiveAccentColorHex)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                        Text(
                                            text = voice.displayLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (voice.muted) tp.tertiary else tp.ink
                                        )
                                        Text(
                                            text = "${(voice.gain * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = tp.secondary
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TintedPaperCircleButton(
                                            icon = if (voice.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "静音",
                                            active = voice.muted,
                                            onClick = { onToggleMute(voice.id) },
                                            size = 34.dp,
                                            iconSize = 16.dp,
                                            animateIconChange = true
                                        )
                                        TintedPaperCircleButton(
                                            icon = Icons.Rounded.Tune,
                                            contentDescription = "细调音色",
                                            onClick = {
                                                tuningVoiceId = voice.id
                                                subView = MixerSubView.VOICE_DSP
                                            },
                                            size = 34.dp,
                                            iconSize = 16.dp
                                        )
                                        TintedPaperCircleButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = "移除声源",
                                            onClick = { onRemoveVoice(voice.id) },
                                            size = 34.dp,
                                            iconSize = 16.dp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                TintedGrooveScrubber(
                                    value = voice.gain,
                                    onValueChange = { onGainChange(voice.id, it) },
                                    pressing = vPressing
                                )
                            }

                            if (idx < voices.lastIndex) {
                                TintedHairline()
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    TintedPillButton(
                        onClick = { subView = MixerSubView.ADD_SOURCE },
                        solidInk = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = tp.paper,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("添加声源", style = MaterialTheme.typography.labelLarge, color = tp.paper)
                    }
                    Spacer(modifier = Modifier.height(26.dp))
                }
            }

            MixerSubView.ADD_SOURCE -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TintedPaperCircleButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回声轨列表",
                            onClick = { subView = MixerSubView.TRACK_LIST },
                            size = 38.dp,
                            iconSize = 18.dp
                        )
                        Text(
                            text = "添加声源",
                            style = MaterialTheme.typography.headlineSmall,
                            color = tp.ink
                        )
                    }
                    SoundPaletteSheetContent(
                        activeVoiceTypes = voices.map { it.type }.toSet(),
                        activeCustomSourceIds = voices.mapNotNull { it.customSourceId }.toSet(),
                        customSounds = customSounds,
                        onAddVoice = { type ->
                            onAddVoice(type)
                            subView = MixerSubView.TRACK_LIST
                        },
                        onAddCustomSound = { cs ->
                            onAddCustomSound(cs)
                            subView = MixerSubView.TRACK_LIST
                        },
                        onOpenNewWorkshop = onOpenNewWorkshop,
                        onEditCustomSound = onEditCustomSound
                    )
                }
            }

            MixerSubView.VOICE_DSP -> {
                val voice = tuningVoice ?: return@AnimatedContent
                val vPressing = tp.pressingForVoice(voice)
                val isCustom = voice.type == SoundSourceType.CUSTOM_SYNTH
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            TintedPaperCircleButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回声轨列表",
                                onClick = { subView = MixerSubView.TRACK_LIST },
                                size = 38.dp,
                                iconSize = 18.dp
                            )
                            Text(
                                text = "${voice.displayLabel} · 音色",
                                style = MaterialTheme.typography.headlineSmall,
                                color = tp.ink
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isCustom) {
                                TintedPaperCircleButton(
                                    icon = Icons.Rounded.Refresh,
                                    contentDescription = "重置参数",
                                    onClick = { onResetParams(voice.id) },
                                    size = 38.dp,
                                    iconSize = 17.dp
                                )
                            }
                            TintedPaperCircleButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "移除声源",
                                onClick = {
                                    onRemoveVoice(voice.id)
                                    subView = MixerSubView.TRACK_LIST
                                },
                                size = 38.dp,
                                iconSize = 17.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    MixerParamRow(
                        label = "音量",
                        value = voice.gain,
                        min = 0f,
                        max = 1f,
                        displayValue = "${(voice.gain * 100).roundToInt()}%",
                        pressing = vPressing,
                        onValueChange = { onGainChange(voice.id, it) }
                    )

                    if (isCustom) {
                        // Entry Point 2 (Custom voice): clean summary + deep edit in Sound Workshop
                        Spacer(modifier = Modifier.height(16.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(tp.paper)
                                .border(0.6.dp, tp.hairline, RoundedCornerShape(14.dp))
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "声音工坊自制音源",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = tp.ink
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = customSoundSummary(voice.params),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                color = tp.secondary
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        TintedPillButton(
                            onClick = { onOpenVoiceInWorkshop(voice) },
                            solidInk = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = tp.paper,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("在工坊中深度编辑", style = MaterialTheme.typography.labelLarge, color = tp.paper)
                        }
                    } else {
                        voice.type.parameterSpecs.forEach { spec ->
                            Spacer(modifier = Modifier.height(14.dp))
                            val currentVal = voice.params[spec.key] ?: spec.defaultValue
                            val formatted = if (spec.unit.isNotEmpty()) {
                                String.format(Locale.US, "%.1f %s", currentVal, spec.unit)
                            } else {
                                "${(currentVal * 100).roundToInt()}%"
                            }
                            MixerParamRow(
                                label = spec.label,
                                value = currentVal,
                                min = spec.min,
                                max = spec.max,
                                displayValue = formatted,
                                pressing = vPressing,
                                onValueChange = { onParamChange(voice.id, spec.key, spec.clamp(it)) }
                            )
                        }

                        // Entry Point 2 (Built-in voice): derive into Sound Workshop
                        Spacer(modifier = Modifier.height(20.dp))
                        TintedPillButton(
                            onClick = { onOpenVoiceInWorkshop(voice) },
                            solidInk = false,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = vPressing.deep,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("在工坊中衍生新音源", style = MaterialTheme.typography.labelLarge, color = tp.ink)
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun MixerParamRow(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    displayValue: String,
    pressing: com.resona.app.ui.theme.VinylPressingTint,
    onValueChange: (Float) -> Unit
) {
    val tp = LocalTintedPressing.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tp.ink)
            Text(text = displayValue, style = MaterialTheme.typography.labelMedium, color = tp.secondary)
        }
        Spacer(modifier = Modifier.height(4.dp))
        TintedGrooveScrubber(
            value = value,
            valueRange = min..max,
            pressing = pressing,
            onValueChange = onValueChange
        )
    }
}
