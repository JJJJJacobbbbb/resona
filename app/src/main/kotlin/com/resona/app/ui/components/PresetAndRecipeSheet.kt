package com.resona.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.VinylPressingTint
import com.resona.app.ui.theme.pressingForIndex
import com.resona.data.model.CustomSoundSource
import com.resona.data.model.ScenePreset

/**
 * Music-App Crate Screen (唱片箱):
 * - Top segmented toggle: 唱片 | 音源库 (Entry Point 3 for Custom Sound Library)
 * - Clean filters: 全部 / 精选 / 我的
 * - Top-right Import button opens "导入唱片配方" modal
 * - Persistent bottom Mini Player bar lets you toggle Play/Pause or tap to return to the big turntable
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetAndRecipeSheetContent(
    presets: List<ScenePreset>,
    customSounds: List<CustomSoundSource>,
    activePresetId: String?,
    currentSceneName: String,
    currentComposition: String,
    activePressing: VinylPressingTint,
    isPlaying: Boolean,
    shareCodeForPreset: (ScenePreset) -> String,
    shareCodeForCustomSound: (CustomSoundSource) -> String,
    onApplyPreset: (ScenePreset) -> Unit,
    onAddCustomSoundToStage: (CustomSoundSource) -> Unit,
    onOpenNewWorkshop: () -> Unit,
    onEditCustomSound: (CustomSoundSource) -> Unit,
    onDeleteCustomSound: (String) -> Unit,
    onShuffleSpin: () -> Unit,
    onTogglePlayback: () -> Unit,
    onReturnToPlayer: () -> Unit,
    onStartNewRecordOnStage: () -> Unit,
    onImportRecipe: (String) -> Boolean,
    onRenamePreset: (String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onCopyFeedback: () -> Unit
) {
    val tp = LocalTintedPressing.current
    val clipboard = LocalClipboardManager.current

    var crateSection by remember { mutableIntStateOf(0) } // 0: 唱片, 1: 音源库
    var selectedFilter by remember { mutableIntStateOf(0) } // 0: 全部, 1: 精选, 2: 我的
    var showImportSheet by remember { mutableStateOf(false) }
    var menuTargetPreset by remember { mutableStateOf<ScenePreset?>(null) }
    var menuTargetCustomSound by remember { mutableStateOf<CustomSoundSource?>(null) }

    val filteredPresets = remember(presets, selectedFilter) {
        when (selectedFilter) {
            1 -> presets.filter { it.isBuiltIn }
            2 -> presets.filter { !it.isBuiltIn }
            else -> presets
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 4.dp)
        ) {
            // Header: 唱片箱 + 导入配方
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "唱片箱",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp),
                    color = tp.ink
                )
                TintedPaperCircleButton(
                    icon = Icons.Rounded.Download,
                    contentDescription = "导入配方",
                    onClick = { showImportSheet = true },
                    size = 44.dp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Entry Point 3: Segmented toggle 唱片 | 音源库
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(tp.paper)
                    .border(0.6.dp, tp.hairline, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf(
                    "唱片 (${presets.size})",
                    if (customSounds.isEmpty()) "音源库" else "音源库 (${customSounds.size})"
                )
                tabs.forEachIndexed { idx, label ->
                    val selected = crateSection == idx
                    SpringScaleClickable(
                        onClick = { crateSection = idx },
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) tp.ink else Color.Transparent)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                color = if (selected) tp.paper else tp.secondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (crateSection == 0) {
                // === 唱片 (Records) ===
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "精选唱片",
                        style = MaterialTheme.typography.titleLarge,
                        color = tp.ink
                    )
                    TintedPillButton(
                        onClick = onShuffleSpin,
                        solidInk = true,
                        height = 34.dp,
                        modifier = Modifier.width(86.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = tp.paper,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "随机",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                            color = tp.paper
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val stackPresets = presets.take(5)
                if (stackPresets.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(122.dp)
                            .pointerInput(stackPresets) {
                                detectTapGestures { offset ->
                                    val idx = ((offset.x / size.width.coerceAtLeast(1)) * stackPresets.size)
                                        .toInt()
                                        .coerceIn(0, stackPresets.lastIndex)
                                    onApplyPreset(stackPresets[idx])
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val count = stackPresets.size.coerceAtLeast(1)
                            val discR = minOf(size.height * 0.44f, size.width * 0.22f)
                            val startX = discR + 4.dp.toPx()
                            val endX = (size.width - discR - 4.dp.toPx()).coerceAtLeast(startX)
                            val cy = size.height * 0.48f
                            for (i in 0 until count) {
                                val frac = if (count == 1) 0.5f else i.toFloat() / (count - 1)
                                val cx = startX + (endX - startX) * frac
                                val pTint = tp.pressingForIndex(i)
                                drawTranslucentVinylDisc(
                                    center = Offset(cx, cy),
                                    radius = discR,
                                    pressing = pTint,
                                    tp = tp,
                                    rotationDegrees = i * 24f,
                                    showLabelText = false,
                                    drawCausticShadow = true
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Pure 3-Item Filter Bar (全部 / 精选 / 我的)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("全部", "精选", "我的").forEachIndexed { idx, label ->
                        val selected = selectedFilter == idx
                        SpringScaleClickable(
                            onClick = { selectedFilter = idx },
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
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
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

                Spacer(modifier = Modifier.height(14.dp))

                if (filteredPresets.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "还没有自建唱片",
                            style = MaterialTheme.typography.bodyLarge,
                            color = tp.secondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TintedPillButton(
                            onClick = onStartNewRecordOnStage,
                            solidInk = true,
                            height = 42.dp,
                            modifier = Modifier.width(156.dp)
                        ) {
                            Text("去唱盘边听边建", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = tp.paper)
                        }
                    }
                } else {
                    filteredPresets.forEachIndexed { idx, preset ->
                        val globalIdx = presets.indexOf(preset).coerceAtLeast(idx)
                        val pressing = tp.pressingForIndex(globalIdx)
                        val isCurrent = (activePresetId != null && preset.id == activePresetId) ||
                            (activePresetId == null && preset.name == currentSceneName)

                        SpringScaleClickable(
                            onClick = { onApplyPreset(preset) },
                            confirmHaptic = true,
                            shape = RoundedCornerShape(8.dp),
                            pressedScale = 0.98f,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                TintedVinylSleeve(
                                    pressing = pressing,
                                    size = 60.dp
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isCurrent) pressing.deep else tp.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isCurrent) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(pressing.tint)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = preset.description.ifBlank {
                                            preset.snapshot.voices.joinToString(" · ") { it.displayLabel }
                                                .ifBlank { "空白唱片" }
                                        },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                        color = tp.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                SpringScaleClickable(
                                    onClick = { menuTargetPreset = preset },
                                    shape = CircleShape,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreHoriz,
                                        contentDescription = "更多操作",
                                        tint = tp.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (idx < filteredPresets.lastIndex) {
                            TintedHairline()
                        }
                    }
                }
            } else {
                // === 音源库 (Custom Sound Library) ===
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
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(tp.ink),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "调制新音源",
                                tint = tp.paper,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "+ 调制新音源",
                                style = MaterialTheme.typography.titleMedium,
                                color = tp.ink
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "打开 5 模块实时声音工坊，打造专属自然或合成声源",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                color = tp.secondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (customSounds.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "音源库还是空的",
                            style = MaterialTheme.typography.bodyLarge,
                            color = tp.secondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "在声音工坊保存或导入的自定义音源都会收藏在这里",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                            color = tp.tertiary
                        )
                    }
                } else {
                    customSounds.forEachIndexed { idx, cs ->
                        SpringScaleClickable(
                            onClick = { onEditCustomSound(cs) },
                            shape = RoundedCornerShape(8.dp),
                            pressedScale = 0.98f,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(cs.accentColorHex).copy(alpha = 0.18f))
                                        .border(1.4.dp, Color(cs.accentColorHex), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(cs.accentColorHex))
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cs.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tp.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = customSoundSummary(cs.params),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                        color = tp.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                SpringScaleClickable(
                                    onClick = { onAddCustomSoundToStage(cs) },
                                    confirmHaptic = true,
                                    shape = RoundedCornerShape(9999.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(9999.dp))
                                            .background(tp.ink)
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "落盘",
                                            tint = tp.paper,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "落盘",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                            color = tp.paper
                                        )
                                    }
                                }

                                SpringScaleClickable(
                                    onClick = { menuTargetCustomSound = cs },
                                    shape = CircleShape,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreHoriz,
                                        contentDescription = "更多操作",
                                        tint = tp.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (idx < customSounds.lastIndex) {
                            TintedHairline()
                        }
                    }
                }
            }

            // Clearance for floating Mini Player bar
            Spacer(modifier = Modifier.height(86.dp))
        }

        // === Persistent Music-App Mini Player Bar ===
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            SpringScaleClickable(
                onClick = onReturnToPlayer,
                shape = RoundedCornerShape(18.dp),
                pressedScale = 0.98f,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = if (tp.isDark) 6.dp else 10.dp,
                            shape = RoundedCornerShape(18.dp),
                            ambientColor = tp.ink.copy(alpha = 0.14f),
                            spotColor = tp.ink.copy(alpha = 0.16f)
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .background(tp.paper)
                        .border(0.6.dp, tp.ink.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TintedVinylSleeve(
                        pressing = activePressing,
                        size = 42.dp
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSceneName,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                            color = tp.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = currentComposition,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = tp.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    SpringScaleClickable(
                        onClick = onTogglePlayback,
                        confirmHaptic = true,
                        shape = CircleShape,
                        pressedScale = 0.9f,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(tp.ink, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = isPlaying,
                                transitionSpec = {
                                    (fadeIn(tween(120)) + scaleIn(initialScale = 0.8f)) togetherWith
                                        (fadeOut(tween(90)) + scaleOut(targetScale = 0.8f))
                                },
                                label = "miniPlayerPlayPause"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "暂停" else "播放",
                                    tint = tp.paper,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // === Import Recipe Bottom Sheet ===
    if (showImportSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var importInput by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = tp.canvas,
            scrimColor = Color(0x881C140E),
            dragHandle = {
                BottomSheetDefaults.DragHandle(width = 36.dp, height = 3.5.dp, color = tp.tertiary)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "导入唱片 / 音源配方",
                    style = MaterialTheme.typography.headlineSmall,
                    color = tp.ink
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "粘贴朋友分享的 RESONA1 口令，自动收入唱片箱（含自制音源）并试听",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = tp.secondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                TintedInputField(
                    value = importInput,
                    onValueChange = { importInput = it },
                    placeholder = "粘贴 RESONA1:... 配方口令",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                TintedPillButton(
                    onClick = {
                        if (onImportRecipe(importInput)) {
                            importInput = ""
                            showImportSheet = false
                        }
                    },
                    solidInk = true,
                    enabled = importInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("导入到唱片箱", style = MaterialTheme.typography.labelLarge, color = tp.paper)
                }
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

    // === Per-Record "···" Management Sheet ===
    val target = menuTargetPreset
    if (target != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val shareCode = remember(target.id) { shareCodeForPreset(target) }
        var renameText by remember(target.id) { mutableStateOf(target.name) }

        ModalBottomSheet(
            onDismissRequest = { menuTargetPreset = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = tp.canvas,
            scrimColor = Color(0x881C140E),
            dragHandle = {
                BottomSheetDefaults.DragHandle(width = 36.dp, height = 3.5.dp, color = tp.tertiary)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 6.dp)
            ) {
                Text(
                    text = target.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = tp.ink
                )
                Spacer(modifier = Modifier.height(14.dp))

                if (!target.isBuiltIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TintedInputField(
                            value = renameText,
                            onValueChange = { renameText = it },
                            placeholder = "重命名唱片",
                            modifier = Modifier.weight(1f)
                        )
                        TintedPillButton(
                            onClick = {
                                onRenamePreset(target.id, renameText)
                                menuTargetPreset = null
                            },
                            solidInk = true,
                            enabled = renameText.isNotBlank() && renameText.trim() != target.name,
                            height = 42.dp,
                            modifier = Modifier.width(84.dp)
                        ) {
                            Text("重命名", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), color = tp.paper)
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    TintedHairline()
                    Spacer(modifier = Modifier.height(16.dp))
                }

                TintedPillButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(shareCode))
                        onCopyFeedback()
                        menuTargetPreset = null
                    },
                    solidInk = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = tp.paper, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("复制配方口令", style = MaterialTheme.typography.labelLarge, color = tp.paper)
                }

                if (!target.isBuiltIn) {
                    Spacer(modifier = Modifier.height(16.dp))
                    TintedPillButton(
                        onClick = {
                            onDeletePreset(target.id)
                            menuTargetPreset = null
                        },
                        solidInk = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("删除这张唱片", style = MaterialTheme.typography.labelLarge, color = Color(0xFFB8320A))
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

    // === Per-Custom-Sound "···" Management Sheet ===
    val targetCustom = menuTargetCustomSound
    if (targetCustom != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val shareCode = remember(targetCustom.id) { shareCodeForCustomSound(targetCustom) }

        ModalBottomSheet(
            onDismissRequest = { menuTargetCustomSound = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = tp.canvas,
            scrimColor = Color(0x881C140E),
            dragHandle = {
                BottomSheetDefaults.DragHandle(width = 36.dp, height = 3.5.dp, color = tp.tertiary)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp)
            ) {
                Text(
                    text = targetCustom.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = tp.ink
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = customSoundSummary(targetCustom.params),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = tp.secondary
                )
                Spacer(modifier = Modifier.height(16.dp))

                TintedPillButton(
                    onClick = {
                        menuTargetCustomSound = null
                        onEditCustomSound(targetCustom)
                    },
                    solidInk = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Tune, null, tint = tp.paper, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("在工坊中编辑", style = MaterialTheme.typography.labelLarge, color = tp.paper)
                }

                Spacer(modifier = Modifier.height(10.dp))

                TintedPillButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(shareCode))
                        onCopyFeedback()
                        menuTargetCustomSound = null
                    },
                    solidInk = false,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, tint = tp.ink, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("复制音源口令", style = MaterialTheme.typography.labelLarge, color = tp.ink)
                }

                Spacer(modifier = Modifier.height(10.dp))

                TintedPillButton(
                    onClick = {
                        onDeleteCustomSound(targetCustom.id)
                        menuTargetCustomSound = null
                    },
                    solidInk = false,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("删除此音源", style = MaterialTheme.typography.labelLarge, color = Color(0xFFB8320A))
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}
