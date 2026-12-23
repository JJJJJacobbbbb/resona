package com.resona.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.pressingFor
import com.resona.app.ui.theme.pressingForAccent
import com.resona.data.model.CustomSoundSource
import com.resona.dsp.model.CustomSynthParams
import com.resona.dsp.model.SoundCategory
import com.resona.dsp.model.SoundSourceType
import kotlin.math.roundToInt

/**
 * Tinted Pressing Sound Source Drawer:
 * Top "自制音源" Workshop entry + saved custom sounds, followed by built-in procedural sources.
 */
@Composable
fun SoundPaletteSheetContent(
    activeVoiceTypes: Set<SoundSourceType>,
    activeCustomSourceIds: Set<String> = emptySet(),
    customSounds: List<CustomSoundSource> = emptyList(),
    onAddVoice: (SoundSourceType) -> Unit,
    onAddCustomSound: (CustomSoundSource) -> Unit = {},
    onOpenNewWorkshop: () -> Unit = {},
    onEditCustomSound: (CustomSoundSource) -> Unit = {}
) {
    var selectedCategory by remember { mutableStateOf<SoundCategory?>(null) }
    val tp = LocalTintedPressing.current

    val builtInCategories = remember {
        SoundCategory.entries.filter { it != SoundCategory.CUSTOM }
    }
    val builtInSources = remember {
        SoundSourceType.entries.filter { it != SoundSourceType.CUSTOM_SYNTH }
    }
    val filteredSources = remember(selectedCategory) {
        if (selectedCategory == null) builtInSources
        else builtInSources.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 6.dp)
    ) {
        // === Entry Point 1: 自制音源 (Sound Workshop + Saved Custom Sounds) ===
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "自制音源",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                color = tp.secondary
            )
            Text(
                text = if (customSounds.isEmpty()) "5 模块合成" else "${customSounds.size} 个自制",
                style = MaterialTheme.typography.labelMedium,
                color = tp.tertiary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // "+ 调制新音源" primary studio card
        SpringScaleClickable(
            onClick = onOpenNewWorkshop,
            confirmHaptic = true,
            shape = RoundedCornerShape(14.dp),
            pressedScale = 0.98f,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(tp.paper)
                    .border(1.dp, tp.ink.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(tp.ink),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "调制新音源",
                        tint = tp.paper,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "+ 调制新音源",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp),
                        color = tp.ink
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "进入声音工坊 · 波形、滤波、LFO、离散事件与空间",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = tp.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (customSounds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            customSounds.forEachIndexed { idx, cs ->
                val isOnStage = activeCustomSourceIds.contains(cs.id)
                val pressing = tp.pressingForAccent(cs.accentColorHex)
                SpringScaleClickable(
                    onClick = { onAddCustomSound(cs) },
                    confirmHaptic = true,
                    shape = RoundedCornerShape(8.dp),
                    pressedScale = 0.98f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(cs.accentColorHex).copy(alpha = 0.20f))
                                .border(1.2.dp, Color(cs.accentColorHex), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(cs.accentColorHex))
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cs.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isOnStage) pressing.deep else tp.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = customSoundSummary(cs.params),
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = tp.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        TintedPaperCircleButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "编辑自制音源",
                            onClick = { onEditCustomSound(cs) },
                            size = 32.dp,
                            iconSize = 15.dp
                        )

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (isOnStage) tp.ink else tp.paper)
                                .border(
                                    width = if (isOnStage) 0.dp else 0.6.dp,
                                    color = if (isOnStage) Color.Transparent else tp.hairline,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isOnStage) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (isOnStage) "已在唱盘" else "添加",
                                tint = if (isOnStage) tp.paper else tp.ink,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                if (idx < customSounds.lastIndex) {
                    TintedHairline()
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        TintedHairline()
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "内置音源",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
            color = tp.secondary
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaletteChip(
                label = "全部",
                selected = selectedCategory == null,
                onClick = { selectedCategory = null }
            )
            builtInCategories.forEach { cat ->
                PaletteChip(
                    label = categoryShortLabel(cat),
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        filteredSources.forEachIndexed { idx, source ->
            val isOnStage = activeVoiceTypes.contains(source)
            val pressing = tp.pressingFor(source)

            SpringScaleClickable(
                onClick = { onAddVoice(source) },
                confirmHaptic = true,
                shape = RoundedCornerShape(8.dp),
                pressedScale = 0.98f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TintedVinylSleeve(pressing = pressing, size = 50.dp)

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = source.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isOnStage) pressing.deep else tp.ink
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${categoryShortLabel(source.category)} · ${source.parameterSpecs.size} 项物理参数 · ${if (source.isNativeStereo) "原生双耳" else "360° 空间"}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                            color = tp.secondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isOnStage) tp.ink else tp.paper)
                            .border(
                                width = if (isOnStage) 0.dp else 0.6.dp,
                                color = if (isOnStage) Color.Transparent else tp.hairline,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isOnStage) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (isOnStage) "已在唱盘" else "添加",
                            tint = if (isOnStage) tp.paper else tp.ink,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (idx < filteredSources.lastIndex) {
                TintedHairline()
            }
        }

        Spacer(modifier = Modifier.height(26.dp))
    }
}

internal fun customSoundSummary(params: Map<String, Float>): String {
    val w1Idx = (params[CustomSynthParams.PRIMARY_WAVE] ?: 1f).roundToInt().coerceIn(0, 5)
    val fIdx = (params[CustomSynthParams.FILTER_MODE] ?: 0f).roundToInt().coerceIn(0, 3)
    val cutoff = (params[CustomSynthParams.CUTOFF_HZ] ?: 1400f).roundToInt()
    val scatter = params[CustomSynthParams.SCATTER_DENSITY] ?: 0f
    val wLabel = CustomSynthParams.WAVE_LABELS[w1Idx]
    val fLabel = CustomSynthParams.FILTER_LABELS[fIdx]
    val extras = if (scatter > 0.05f) " · 离散颗粒" else ""
    return "自制 · $wLabel · $fLabel ${cutoff}Hz$extras"
}

@Composable
private fun PaletteChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tp = LocalTintedPressing.current
    SpringScaleClickable(
        onClick = onClick,
        shape = RoundedCornerShape(9999.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(9999.dp))
                .background(if (selected) tp.ink else tp.paper)
                .border(
                    width = if (selected) 0.dp else 0.6.dp,
                    color = if (selected) Color.Transparent else tp.hairline,
                    shape = RoundedCornerShape(9999.dp)
                )
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                color = if (selected) tp.paper else tp.ink
            )
        }
    }
}

private fun categoryShortLabel(category: SoundCategory): String = when (category) {
    SoundCategory.WEATHER -> "气象"
    SoundCategory.NATURE -> "自然"
    SoundCategory.NOISE -> "噪音"
    SoundCategory.ACOUSTIC -> "器乐"
    SoundCategory.BRAINWAVE -> "脑波"
    SoundCategory.CUSTOM -> "自制"
}
