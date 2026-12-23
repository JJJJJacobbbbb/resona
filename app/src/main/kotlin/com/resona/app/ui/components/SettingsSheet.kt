package com.resona.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.resona.app.BuildConfig
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.VinylPressingTint
import com.resona.data.model.ThemePreference
import java.util.Locale
import kotlin.math.roundToInt

private val PRESET_SWITCH_INTERVALS = listOf(3, 5, 10, 20)

/**
 * Compact, Height-Capped Sectioned Settings Bottom Sheet:
 * 1. 外观 (Theme)
 * 2. 播放与过渡 (Unified Volume, Play/Pause Fade, Switch Fade, Timed Record Switch + 3/5/10/20/Custom)
 * 3. 音频与触感 (360° Spatial Audio, Haptics)
 * 4. 关于 (Replay Onboarding, Version)
 */
@Composable
fun SettingsSheetContent(
    themePreference: ThemePreference,
    pressing: VinylPressingTint,
    unifiedVolumeEnabled: Boolean,
    playPauseFadeMs: Int,
    switchFadeMs: Int,
    autoSwitchEnabled: Boolean,
    autoSwitchIntervalMinutes: Int,
    spatialEnabled: Boolean,
    hapticsEnabled: Boolean,
    onSetTheme: (ThemePreference) -> Unit,
    onToggleUnifiedVolume: () -> Unit,
    onSetPlayPauseFadeMs: (Int) -> Unit,
    onSetSwitchFadeMs: (Int) -> Unit,
    onToggleAutoSwitch: () -> Unit,
    onSetAutoSwitchIntervalMinutes: (Int) -> Unit,
    onToggleSpatial: () -> Unit,
    onToggleHaptics: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val tp = LocalTintedPressing.current
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.72f).dp
    var customInput by remember {
        mutableStateOf(
            if (autoSwitchIntervalMinutes !in PRESET_SWITCH_INTERVALS) {
                autoSwitchIntervalMinutes.toString()
            } else {
                ""
            }
        )
    }
    val isCustomActive = customInput.isNotEmpty() || autoSwitchIntervalMinutes !in PRESET_SWITCH_INTERVALS

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 2.dp)
    ) {
        Text(
            text = "设置",
            style = MaterialTheme.typography.headlineSmall,
            color = tp.ink,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))

        // === Section 1: 外观 ===
        SettingsSectionHeader("外观")
        SettingsGroupCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    ThemePreference.LIGHT to "浅色纸面",
                    ThemePreference.DARK to "深色",
                    ThemePreference.SYSTEM to "跟随系统"
                ).forEach { (pref, label) ->
                    val selected = themePreference == pref
                    SpringScaleClickable(
                        onClick = { onSetTheme(pref) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) tp.ink else Color.Transparent)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                color = if (selected) tp.paper else tp.ink
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // === Section 2: 播放与过渡 ===
        SettingsSectionHeader("播放与过渡")
        SettingsGroupCard {
            SettingsToggleRow(
                title = "统一音量",
                subtitle = "切换唱片时保持当前主音量不变",
                checked = unifiedVolumeEnabled,
                onCheckedChange = { onToggleUnifiedVolume() }
            )
            TintedHairline(modifier = Modifier.padding(horizontal = 16.dp))
            FadeDurationSliderRow(
                title = "开始与暂停渐入渐出",
                durationMs = playPauseFadeMs,
                pressing = pressing,
                onDurationMsChange = onSetPlayPauseFadeMs
            )
            TintedHairline(modifier = Modifier.padding(horizontal = 16.dp))
            FadeDurationSliderRow(
                title = "切换唱片渐入渐出",
                durationMs = switchFadeMs,
                pressing = pressing,
                onDurationMsChange = onSetSwitchFadeMs
            )
            TintedHairline(modifier = Modifier.padding(horizontal = 16.dp))
            SettingsToggleRow(
                title = "定时切换唱片",
                subtitle = null,
                checked = autoSwitchEnabled,
                onCheckedChange = { onToggleAutoSwitch() }
            )
            AnimatedVisibility(
                visible = autoSwitchEnabled,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Text(
                        text = "时间间隔（分钟）",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = tp.secondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PRESET_SWITCH_INTERVALS.forEach { mins ->
                            val selected = !isCustomActive && autoSwitchIntervalMinutes == mins
                            SpringScaleClickable(
                                onClick = {
                                    customInput = ""
                                    onSetAutoSwitchIntervalMinutes(mins)
                                },
                                shape = RoundedCornerShape(9999.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(9999.dp))
                                        .background(if (selected) tp.ink else tp.canvas)
                                        .border(
                                            width = if (selected) 0.dp else 0.6.dp,
                                            color = if (selected) Color.Transparent else tp.hairline,
                                            shape = RoundedCornerShape(9999.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$mins",
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                        color = if (selected) tp.paper else tp.ink
                                    )
                                }
                            }
                        }

                        // Rightmost custom numeric interval input
                        Box(
                            modifier = Modifier
                                .weight(1.15f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(9999.dp))
                                .background(if (isCustomActive) tp.ink else tp.canvas)
                                .border(
                                    width = if (isCustomActive) 0.dp else 0.6.dp,
                                    color = if (isCustomActive) Color.Transparent else tp.hairline,
                                    shape = RoundedCornerShape(9999.dp)
                                )
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (customInput.isEmpty()) {
                                Text(
                                    text = "自定",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = if (isCustomActive) tp.paper.copy(alpha = 0.7f) else tp.tertiary
                                )
                            }
                            BasicTextField(
                                value = customInput,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(3)
                                    customInput = digits
                                    val parsed = digits.toIntOrNull()
                                    if (parsed != null && parsed >= 1) {
                                        onSetAutoSwitchIntervalMinutes(parsed.coerceAtMost(180))
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    color = if (isCustomActive) tp.paper else tp.ink,
                                    textAlign = TextAlign.Center
                                ),
                                cursorBrush = SolidColor(if (isCustomActive) tp.paper else tp.ink),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // === Section 3: 音频与触感 ===
        SettingsSectionHeader("音频与触感")
        SettingsGroupCard {
            SettingsToggleRow(
                title = "360° 空间音频",
                subtitle = "根据声源在唱盘上的方位实时双耳渲染",
                checked = spatialEnabled,
                onCheckedChange = { onToggleSpatial() }
            )
            TintedHairline(modifier = Modifier.padding(horizontal = 16.dp))
            SettingsToggleRow(
                title = "触觉震动反馈",
                subtitle = "声源落盘、切碟与刻度滑条的线性马达反馈",
                checked = hapticsEnabled,
                onCheckedChange = { onToggleHaptics() }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // === Section 4: 关于 ===
        SettingsSectionHeader("关于")
        SettingsGroupCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpringScaleClickable(
                    onClick = onReplayOnboarding,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "重新查看使用引导",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.sp),
                        color = tp.ink,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                Text(
                    text = "Resona v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = tp.tertiary
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    val tp = LocalTintedPressing.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
        color = tp.secondary,
        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsGroupCard(
    content: @Composable ColumnScope.() -> Unit
) {
    val tp = LocalTintedPressing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(tp.paper)
            .border(0.6.dp, tp.hairline, RoundedCornerShape(16.dp)),
        content = content
    )
}

@Composable
private fun FadeDurationSliderRow(
    title: String,
    durationMs: Int,
    pressing: VinylPressingTint,
    onDurationMsChange: (Int) -> Unit
) {
    val tp = LocalTintedPressing.current
    val normalized = (durationMs.coerceIn(0, 5000) / 5000f)
    val displayLabel = if (durationMs <= 0) {
        "关闭"
    } else {
        String.format(Locale.US, "%.1fs", durationMs / 1000f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp), color = tp.ink)
            Text(
                text = displayLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                color = if (durationMs <= 0) tp.secondary else pressing.deep
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        TintedGrooveScrubber(
            value = normalized,
            onValueChange = { frac ->
                val snappedMs = ((frac.coerceIn(0f, 1f) * 50f).roundToInt() * 100)
                if (snappedMs != durationMs) {
                    onDurationMsChange(snappedMs)
                }
            },
            pressing = pressing
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val tp = LocalTintedPressing.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp), color = tp.ink)
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                    color = tp.secondary
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = tp.paper,
                checkedTrackColor = tp.ink,
                uncheckedThumbColor = tp.secondary,
                uncheckedTrackColor = tp.canvas,
                uncheckedBorderColor = tp.hairline
            )
        )
    }
}
