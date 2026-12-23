package com.resona.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resona.app.ui.components.OnboardingOverlay
import com.resona.app.ui.components.PresetAndRecipeSheetContent
import com.resona.app.ui.components.SettingsSheetContent
import com.resona.app.ui.components.SoundWorkshopSheetContent
import com.resona.app.ui.components.SpringScaleClickable
import com.resona.app.ui.components.TimerAndStatsSheetContent
import com.resona.app.ui.components.TintedGrooveScrubber
import com.resona.app.ui.components.TintedInputField
import com.resona.app.ui.components.TintedPaperCircleButton
import com.resona.app.ui.components.TintedPillButton
import com.resona.app.ui.components.TrackMixerSheetContent
import com.resona.app.ui.components.WorkshopLaunchRequest
import com.resona.app.ui.components.formatTimerSeconds
import com.resona.app.ui.stage.AcousticStageCanvas
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.LocalResonaReducedMotion
import com.resona.app.ui.theme.ResonaMotion
import com.resona.app.ui.theme.readSystemReducedMotion
import com.resona.app.ui.theme.rememberResonaReducedMotion
import com.resona.app.ui.theme.VinylPressingTint
import com.resona.app.ui.theme.pressingForIndex
import com.resona.app.ui.viewmodel.ResonaViewModel
import com.resona.data.model.CustomSoundSource
import com.resona.dsp.model.CustomSynthParams
import com.resona.dsp.model.SoundSourceType
import com.resona.dsp.model.SpatialPosition
import com.resona.dsp.model.VoiceState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class VinylTab {
    SPINNING,
    CRATE,
    ROTATION
}

private enum class ActiveDrawer {
    NONE,
    TRACK_MIXER,
    SETTINGS,
    RENAME_CURRENT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResonaAppRoot(viewModel: ResonaViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val customSounds by viewModel.customSounds.collectAsStateWithLifecycle()
    val recentSessions by viewModel.recentSessions.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val tp = LocalTintedPressing.current
    val context = LocalContext.current
    val reducedMotion = remember(context) { readSystemReducedMotion(context) }
    val meterLevelsProvider = remember(viewModel) { { viewModel.meterLevels.value } }

    var currentTab by remember { mutableStateOf(VinylTab.SPINNING) }
    var activeDrawer by remember { mutableStateOf(ActiveDrawer.NONE) }
    var workshopRequest by remember { mutableStateOf<WorkshopLaunchRequest?>(null) }
    var mixerInitialVoiceId by remember { mutableStateOf<String?>(null) }
    var mixerInitialOpenAddSource by remember { mutableStateOf(false) }
    var switchDirection by remember { mutableIntStateOf(1) }
    val deckIndex = uiState.deckIndex
    val discSpinAngles = remember { mutableMapOf<Int, Float>() }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val presetCount = presets.size.coerceAtLeast(1)
    val currentPressing = tp.pressingForIndex(deckIndex)

    val currentComposition = remember(uiState.snapshot.voices) {
        if (uiState.snapshot.voices.isEmpty()) "空白唱片"
        else uiState.snapshot.voices.joinToString(" · ") { it.displayLabel }
    }

    fun startLiveBlankRecord() {
        currentTab = VinylTab.SPINNING
        activeDrawer = ActiveDrawer.NONE
        switchDirection = 1
        viewModel.createBlankRecordForLiveEditing()
    }

    fun openNewWorkshop() {
        activeDrawer = ActiveDrawer.NONE
        workshopRequest = WorkshopLaunchRequest()
    }

    fun openEditCustomSound(source: CustomSoundSource) {
        activeDrawer = ActiveDrawer.NONE
        workshopRequest = WorkshopLaunchRequest(
            existingCustomSoundId = source.id,
            initialName = source.name,
            initialAccentHex = source.accentColorHex,
            initialParams = source.params
        )
    }

    fun openVoiceInWorkshop(voice: VoiceState) {
        activeDrawer = ActiveDrawer.NONE
        if (voice.type == SoundSourceType.CUSTOM_SYNTH) {
            workshopRequest = WorkshopLaunchRequest(
                existingCustomSoundId = voice.customSourceId,
                editTargetVoiceId = voice.id,
                initialName = voice.displayLabel,
                initialAccentHex = voice.effectiveAccentColorHex,
                initialParams = voice.params
            )
        } else {
            val derived = CustomSynthParams.deriveFromBuiltIn(voice.type, voice.params)
            workshopRequest = WorkshopLaunchRequest(
                initialName = derived.name,
                initialAccentHex = derived.accentHex,
                initialParams = derived.params
            )
        }
    }

    CompositionLocalProvider(LocalResonaReducedMotion provides reducedMotion) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tp.canvas)
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = { ResonaMotion.tabSwitch(reducedMotion) },
                            label = "tintedTabSwitch"
                        ) { tab ->
                            when (tab) {
                                VinylTab.SPINNING -> {
                                    NowSpinningScreen(
                                        sceneName = uiState.sceneName,
                                        isBuiltIn = uiState.activePresetIsBuiltIn,
                                        isHydrated = uiState.isHydrated,
                                        deckIndex = deckIndex,
                                        discSpinAngles = discSpinAngles,
                                        rotationCommitSeq = uiState.rotationCommitSeq,
                                        presetCount = presetCount,
                                        switchDirection = switchDirection,
                                        pressing = currentPressing,
                                        voices = uiState.snapshot.voices,
                                        previousVoices = uiState.previousVoices,
                                        nextVoices = uiState.nextVoices,
                                        selectedVoice = uiState.selectedVoice,
                                        selectedVoiceId = uiState.selectedVoiceId,
                                        masterGain = uiState.snapshot.masterGain,
                                        spatialEnabled = uiState.snapshot.spatialEnabled,
                                        turntableSurroundEnabled = uiState.turntableSurroundEnabled,
                                        shuffleModeEnabled = uiState.shuffleModeEnabled,
                                        isPlaying = playbackState.isPlaying,
                                        meterLevelsProvider = meterLevelsProvider,
                                        timerActive = timerState.isActive,
                                        timerRemainingSeconds = timerState.remainingSeconds,
                                        onCreateNewRecord = { startLiveBlankRecord() },
                                        onOpenSettings = { activeDrawer = ActiveDrawer.SETTINGS },
                                        onTitleClick = {
                                            if (!uiState.activePresetIsBuiltIn && uiState.activePresetId != null) {
                                                activeDrawer = ActiveDrawer.RENAME_CURRENT
                                            }
                                        },
                                        onOpenMixer = { focusVoiceId, openAdd ->
                                            mixerInitialVoiceId = focusVoiceId
                                            mixerInitialOpenAddSource = openAdd
                                            activeDrawer = ActiveDrawer.TRACK_MIXER
                                        },
                                        onSelectVoice = { viewModel.selectVoice(it) },
                                        onMoveVoice = { id, pos -> viewModel.moveVoice(id, pos) },
                                        onRotateVoices = { rad, excl -> viewModel.rotateVoicesBy(rad, excl) },
                                        onSetMasterGain = { viewModel.setMasterGain(it) },
                                        onSetVoiceGain = { id, g -> viewModel.setVoiceGain(id, g) },
                                        onToggleSurround = { viewModel.toggleTurntableSurround() },
                                        onToggleShuffleMode = { viewModel.toggleShuffleMode() },
                                        onSkipPrevious = {
                                            switchDirection = -1
                                            viewModel.skipToPreviousPreset()
                                        },
                                        onTogglePlayback = { viewModel.togglePlayback() },
                                        onSkipNext = {
                                            switchDirection = 1
                                            viewModel.skipToNextPreset()
                                        }
                                    )
                                }

                                VinylTab.CRATE -> {
                                    PresetAndRecipeSheetContent(
                                        presets = presets,
                                        customSounds = customSounds,
                                        activePresetId = uiState.activePresetId,
                                        currentSceneName = uiState.sceneName,
                                        currentComposition = currentComposition,
                                        activePressing = currentPressing,
                                        isPlaying = playbackState.isPlaying,
                                        shareCodeForPreset = { viewModel.exportShareCodeFor(it) },
                                        shareCodeForCustomSound = { viewModel.exportShareCodeForCustomSound(it) },
                                        onApplyPreset = {
                                            switchDirection = 1
                                            viewModel.applyPreset(it)
                                        },
                                        onAddCustomSoundToStage = { cs ->
                                            viewModel.addCustomSoundVoice(cs)
                                            currentTab = VinylTab.SPINNING
                                        },
                                        onOpenNewWorkshop = { openNewWorkshop() },
                                        onEditCustomSound = { openEditCustomSound(it) },
                                        onDeleteCustomSound = { viewModel.deleteCustomSound(it) },
                                        onShuffleSpin = {
                                            switchDirection = 1
                                            viewModel.shuffleSoundscape()
                                        },
                                        onTogglePlayback = { viewModel.togglePlayback() },
                                        onReturnToPlayer = { currentTab = VinylTab.SPINNING },
                                        onStartNewRecordOnStage = { startLiveBlankRecord() },
                                        onImportRecipe = { raw -> viewModel.importRecipe(raw) },
                                        onRenamePreset = { id, newName ->
                                            viewModel.renameCustomPreset(id, newName)
                                        },
                                        onDeletePreset = { viewModel.deleteCustomPreset(it) },
                                        onCopyFeedback = {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("配方口令已复制")
                                            }
                                        }
                                    )
                                }

                                VinylTab.ROTATION -> {
                                    TimerAndStatsSheetContent(
                                        timerState = timerState,
                                        recentSessions = recentSessions,
                                        onStartSleep = { viewModel.startSleepTimer(it) },
                                        onStartPomodoro = { f, b -> viewModel.startPomodoro(f, b) },
                                        onCancelTimer = { viewModel.cancelTimer() }
                                    )
                                }
                            }
                        }
                    }

                    // Floating Paper Tab Capsule with gliding active pill (transitions.dev 16-tabs-sliding)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .shadow(
                                    elevation = if (tp.isDark) 6.dp else 10.dp,
                                    shape = RoundedCornerShape(9999.dp),
                                    ambientColor = tp.ink.copy(alpha = 0.14f),
                                    spotColor = tp.ink.copy(alpha = 0.16f)
                                )
                                .clip(RoundedCornerShape(9999.dp))
                                .background(tp.paper)
                                .border(0.6.dp, tp.ink.copy(alpha = 0.08f), RoundedCornerShape(9999.dp))
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            val tabWidth = maxWidth / 3f
                            val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }
                            val selectedIndex = when (currentTab) {
                                VinylTab.SPINNING -> 0
                                VinylTab.CRATE -> 1
                                VinylTab.ROTATION -> 2
                            }
                            val indicatorOffsetPx = animateFloatAsState(
                                targetValue = tabWidthPx * selectedIndex,
                                animationSpec = tween(
                                    durationMillis = if (reducedMotion) 0 else ResonaMotion.DurationOpen,
                                    easing = ResonaMotion.EaseSmoothOut
                                ),
                                label = "tabPillGlide"
                            )
                            Box(
                                modifier = Modifier
                                    .graphicsLayer { translationX = indicatorOffsetPx.value }
                                    .width(tabWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(9999.dp))
                                    .background(tp.ink)
                            )
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TintedTabCapsuleItem(
                                    icon = Icons.Rounded.Album,
                                    label = "唱盘",
                                    selected = currentTab == VinylTab.SPINNING,
                                    reducedMotion = reducedMotion,
                                    onClick = { currentTab = VinylTab.SPINNING },
                                    modifier = Modifier.weight(1f)
                                )
                                TintedTabCapsuleItem(
                                    icon = Icons.Rounded.LibraryMusic,
                                    label = "唱片箱",
                                    selected = currentTab == VinylTab.CRATE,
                                    reducedMotion = reducedMotion,
                                    onClick = { currentTab = VinylTab.CRATE },
                                    modifier = Modifier.weight(1f)
                                )
                                TintedTabCapsuleItem(
                                    icon = Icons.Rounded.DonutLarge,
                                    label = "聆听",
                                    selected = currentTab == VinylTab.ROTATION,
                                    reducedMotion = reducedMotion,
                                    onClick = { currentTab = VinylTab.ROTATION },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Unified Modal Bottom Drawers: Track Mixer, Settings, Rename Current Custom Record
                if (activeDrawer != ActiveDrawer.NONE) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { activeDrawer = ActiveDrawer.NONE },
                        sheetState = sheetState,
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        containerColor = tp.canvas,
                        scrimColor = Color(0x881C140E),
                        dragHandle = {
                            BottomSheetDefaults.DragHandle(
                                width = 36.dp,
                                height = 3.5.dp,
                                color = tp.tertiary
                            )
                        }
                    ) {
                        when (activeDrawer) {
                            ActiveDrawer.TRACK_MIXER -> TrackMixerSheetContent(
                                sceneName = uiState.sceneName,
                                isBuiltIn = uiState.activePresetIsBuiltIn,
                                voices = uiState.snapshot.voices,
                                customSounds = customSounds,
                                initialFocusVoiceId = mixerInitialVoiceId,
                                initialOpenAddSource = mixerInitialOpenAddSource,
                                onAddVoice = { viewModel.addVoice(it) },
                                onAddCustomSound = { viewModel.addCustomSoundVoice(it) },
                                onOpenNewWorkshop = { openNewWorkshop() },
                                onEditCustomSound = { openEditCustomSound(it) },
                                onOpenVoiceInWorkshop = { openVoiceInWorkshop(it) },
                                onGainChange = { id, g -> viewModel.setVoiceGain(id, g) },
                                onToggleMute = { viewModel.toggleVoiceMute(it) },
                                onParamChange = { id, k, v -> viewModel.updateVoiceParameter(id, k, v) },
                                onResetParams = { viewModel.resetVoiceParameters(it) },
                                onRemoveVoice = { viewModel.removeVoice(it) },
                                onSaveAsNew = { newName ->
                                    viewModel.saveCurrentAsPreset(newName)
                                }
                            )

                            ActiveDrawer.SETTINGS -> SettingsSheetContent(
                                themePreference = uiState.themePreference,
                                pressing = currentPressing,
                                unifiedVolumeEnabled = uiState.unifiedVolumeEnabled,
                                playPauseFadeMs = uiState.playPauseFadeMs,
                                switchFadeMs = uiState.switchFadeMs,
                                autoSwitchEnabled = uiState.autoSwitchEnabled,
                                autoSwitchIntervalMinutes = uiState.autoSwitchIntervalMinutes,
                                spatialEnabled = uiState.snapshot.spatialEnabled,
                                hapticsEnabled = uiState.hapticsEnabled,
                                onSetTheme = { viewModel.setThemePreference(it) },
                                onToggleUnifiedVolume = { viewModel.toggleUnifiedVolume() },
                                onSetPlayPauseFadeMs = { viewModel.setPlayPauseFadeMs(it) },
                                onSetSwitchFadeMs = { viewModel.setSwitchFadeMs(it) },
                                onToggleAutoSwitch = { viewModel.toggleAutoSwitch() },
                                onSetAutoSwitchIntervalMinutes = { viewModel.setAutoSwitchIntervalMinutes(it) },
                                onToggleSpatial = { viewModel.toggleSpatialMode() },
                                onToggleHaptics = { viewModel.toggleHapticsEnabled() },
                                onReplayOnboarding = {
                                    activeDrawer = ActiveDrawer.NONE
                                    viewModel.replayOnboarding()
                                }
                            )

                            ActiveDrawer.RENAME_CURRENT -> {
                                val targetId = uiState.activePresetId
                                var draftName by remember(uiState.sceneName) { mutableStateOf(uiState.sceneName) }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "重命名唱片",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = tp.ink
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    TintedInputField(
                                        value = draftName,
                                        onValueChange = { draftName = it },
                                        placeholder = "输入唱片名称",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    TintedPillButton(
                                        onClick = {
                                            if (targetId != null) {
                                                viewModel.renameCustomPreset(targetId, draftName)
                                            }
                                            activeDrawer = ActiveDrawer.NONE
                                        },
                                        solidInk = true,
                                        enabled = draftName.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("保存名称", style = MaterialTheme.typography.labelLarge, color = tp.paper)
                                    }
                                    Spacer(modifier = Modifier.height(28.dp))
                                }
                            }

                            ActiveDrawer.NONE -> Unit
                        }
                    }
                }

                // === 5-Block Modular Real-Time Sound Workshop Modal Sheet ===
                val activeWorkshop = workshopRequest
                if (activeWorkshop != null) {
                    val workshopSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = {
                            workshopRequest = null
                            viewModel.stopWorkshopAudition()
                        },
                        sheetState = workshopSheetState,
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        containerColor = tp.canvas,
                        scrimColor = Color(0x881C140E),
                        dragHandle = {
                            BottomSheetDefaults.DragHandle(
                                width = 36.dp,
                                height = 3.5.dp,
                                color = tp.tertiary
                            )
                        }
                    ) {
                        val workshopMeters by viewModel.meterLevels.collectAsStateWithLifecycle()
                        SoundWorkshopSheetContent(
                            request = activeWorkshop,
                            isPlaying = playbackState.isPlaying,
                            previewMeterLevel = workshopMeters["workshop_preview_voice"] ?: 0f,
                            onStartAudition = { n, hex, p -> viewModel.startWorkshopAudition(n, hex, p) },
                            onUpdateAudition = { n, hex, p -> viewModel.updateWorkshopAudition(n, hex, p) },
                            onToggleAuditionPlay = { n, hex, p -> viewModel.toggleWorkshopAuditionPlayback(n, hex, p) },
                            onStopAudition = { viewModel.stopWorkshopAudition() },
                            onSave = { existingId, name, accentHex, params, alsoAddToStage, editTargetVoiceId ->
                                viewModel.saveCustomSound(
                                    existingId = existingId,
                                    name = name,
                                    accentHex = accentHex,
                                    params = params,
                                    alsoAddToStage = alsoAddToStage,
                                    editTargetVoiceId = editTargetVoiceId
                                )
                                workshopRequest = null
                                if (alsoAddToStage || editTargetVoiceId != null) {
                                    currentTab = VinylTab.SPINNING
                                }
                            }
                        )
                    }
                }

                if (uiState.showOnboarding) {
                    OnboardingOverlay(onFinish = { viewModel.completeOnboarding() })
                }
            }
        }
    }
    }
}

@Composable
private fun NowSpinningScreen(
    sceneName: String,
    isBuiltIn: Boolean,
    isHydrated: Boolean,
    deckIndex: Int,
    discSpinAngles: MutableMap<Int, Float>,
    rotationCommitSeq: Long,
    presetCount: Int,
    switchDirection: Int,
    pressing: VinylPressingTint,
    voices: List<VoiceState>,
    previousVoices: List<VoiceState>,
    nextVoices: List<VoiceState>,
    selectedVoice: VoiceState?,
    selectedVoiceId: String?,
    masterGain: Float,
    spatialEnabled: Boolean,
    turntableSurroundEnabled: Boolean,
    shuffleModeEnabled: Boolean,
    isPlaying: Boolean,
    meterLevelsProvider: () -> Map<String, Float>,
    timerActive: Boolean,
    timerRemainingSeconds: Int,
    onCreateNewRecord: () -> Unit,
    onOpenSettings: () -> Unit,
    onTitleClick: () -> Unit,
    onOpenMixer: (String?, Boolean) -> Unit,
    onSelectVoice: (String?) -> Unit,
    onMoveVoice: (String, SpatialPosition) -> Unit,
    onRotateVoices: (Float, String?) -> Unit,
    onSetMasterGain: (Float) -> Unit,
    onSetVoiceGain: (String, Float) -> Unit,
    onToggleSurround: () -> Unit,
    onToggleShuffleMode: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSkipNext: () -> Unit
) {
    val tp = LocalTintedPressing.current
    val reducedMotion = rememberResonaReducedMotion()
    val titleTravelPx = with(LocalDensity.current) { 14.dp.roundToPx() }
    val surroundColorSpec = tween<Color>(
        durationMillis = if (reducedMotion) 0 else ResonaMotion.DurationSwap,
        easing = ResonaMotion.EaseSmoothOut
    )
    val surroundBg by animateColorAsState(
        if (turntableSurroundEnabled) tp.paper else Color.Transparent,
        surroundColorSpec,
        label = "surroundBg"
    )
    val surroundBorder by animateColorAsState(
        if (turntableSurroundEnabled) tp.hairline else Color.Transparent,
        surroundColorSpec,
        label = "surroundBorder"
    )
    val surroundFg by animateColorAsState(
        if (turntableSurroundEnabled) tp.ink else tp.tertiary,
        surroundColorSpec,
        label = "surroundFg"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Music-Player Header: larger borderless "+" left, tappable Surround pill center, larger borderless Settings right
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp)
                .height(46.dp)
        ) {
            SpringScaleClickable(
                onClick = onCreateNewRecord,
                confirmHaptic = true,
                shape = CircleShape,
                pressedScale = 0.88f,
                modifier = Modifier
                    .size(46.dp)
                    .align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "新建唱片",
                    tint = tp.ink,
                    modifier = Modifier.size(29.dp)
                )
            }

            SpringScaleClickable(
                onClick = onToggleSurround,
                confirmHaptic = true,
                shape = RoundedCornerShape(9999.dp),
                pressedScale = 0.94f,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(surroundBg)
                        .border(
                            width = 0.6.dp,
                            color = surroundBorder,
                            shape = RoundedCornerShape(9999.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = if (turntableSurroundEnabled) "关闭旋转环绕" else "开启旋转环绕",
                        tint = surroundFg,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "旋转环绕",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = surroundFg
                    )
                }
            }

            SpringScaleClickable(
                onClick = onOpenSettings,
                shape = CircleShape,
                pressedScale = 0.88f,
                modifier = Modifier
                    .size(46.dp)
                    .align(Alignment.CenterEnd)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "设置",
                    tint = tp.ink,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // 2. Continuous-Deck Spinning Translucent Vinyl Platter Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            AcousticStageCanvas(
                deckIndex = deckIndex,
                discSpinAngles = discSpinAngles,
                rotationCommitSeq = rotationCommitSeq,
                presetCount = presetCount,
                voices = voices,
                previousVoices = previousVoices,
                nextVoices = nextVoices,
                selectedVoiceId = selectedVoiceId,
                meterLevelsProvider = meterLevelsProvider,
                spatialEnabled = spatialEnabled,
                turntableSurroundEnabled = turntableSurroundEnabled,
                isPlaying = isPlaying,
                onSelectVoice = onSelectVoice,
                onMoveVoice = onMoveVoice,
                onRotateVoices = onRotateVoices,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious
            )

            if (voices.isEmpty()) {
                TintedPillButton(
                    onClick = { onOpenMixer(null, true) },
                    solidInk = true,
                    modifier = Modifier.width(156.dp)
                ) {
                    Text(
                        text = "添加声源",
                        style = MaterialTheme.typography.labelLarge,
                        color = tp.paper
                    )
                }
            }
        }

        // 3. Music-Player Track Info + 89-Tick Groove Volume + 5-Point Transport
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            var allowTitleAnim by remember { mutableStateOf(false) }
            LaunchedEffect(isHydrated) {
                if (isHydrated) allowTitleAnim = true
            }
            val titleContent: @Composable () -> Unit = {
                AnimatedContent(
                    targetState = sceneName,
                    transitionSpec = {
                        if (!allowTitleAnim) {
                            androidx.compose.animation.EnterTransition.None togetherWith
                                androidx.compose.animation.ExitTransition.None
                        } else {
                            ResonaMotion.textSwap(
                                direction = switchDirection,
                                travelPx = titleTravelPx,
                                reduced = reducedMotion
                            )
                        }
                    },
                    label = "recordTitleSwitch"
                ) { title ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = tp.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!isBuiltIn) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "重命名唱片",
                                tint = tp.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            if (isBuiltIn) {
                titleContent()
            } else {
                SpringScaleClickable(
                    onClick = onTitleClick,
                    shape = RoundedCornerShape(8.dp),
                    pressedScale = 0.98f
                ) {
                    titleContent()
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

            // Subtitle: fixed 26.dp Box so "细调 →" fade-out never triggers sibling width reflow or text jitter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            ) {
                val compositionText = remember(voices) {
                    if (voices.isEmpty()) "点击添加声源，边听边调"
                    else voices.joinToString(" · ") { it.displayLabel }
                }
                val subtitleText = selectedVoice?.displayLabel ?: compositionText
                AnimatedContent(
                    targetState = subtitleText,
                    transitionSpec = { ResonaMotion.subtitleSwap(reducedMotion) },
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.CenterStart)
                        .padding(end = if (selectedVoice != null) 58.dp else 0.dp),
                    label = "subtitleStateSwap"
                ) { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tp.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = selectedVoice != null,
                    enter = ResonaMotion.subtlePopEnter(reducedMotion),
                    exit = ResonaMotion.subtlePopExit(reducedMotion),
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    val activeId = selectedVoice?.id
                    SpringScaleClickable(
                        onClick = { if (activeId != null) onOpenMixer(activeId, false) },
                        shape = RoundedCornerShape(9999.dp)
                    ) {
                        Text(
                            text = "细调 →",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = pressing.deep,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (selectedVoice != null) {
                TintedGrooveScrubber(
                    value = selectedVoice.gain,
                    onValueChange = { onSetVoiceGain(selectedVoice.id, it) },
                    pressing = pressing
                )
            } else {
                TintedGrooveScrubber(
                    value = masterGain,
                    onValueChange = onSetMasterGain,
                    pressing = pressing
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val volPct = ((selectedVoice?.gain ?: masterGain) * 100f).roundToInt()
                Text(
                    text = if (selectedVoice != null) "${selectedVoice.displayLabel} $volPct%" else "音量 $volPct%",
                    style = MaterialTheme.typography.labelMedium,
                    color = tp.secondary
                )
                if (timerActive) {
                    Text(
                        text = formatTimerSeconds(timerRemainingSeconds),
                        style = MaterialTheme.typography.labelMedium,
                        color = pressing.deep
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 5-Point Music Transport Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TintedPaperCircleButton(
                    icon = if (shuffleModeEnabled) Icons.Rounded.Shuffle else Icons.Rounded.Repeat,
                    contentDescription = if (shuffleModeEnabled) "随机播放" else "顺序播放",
                    active = shuffleModeEnabled,
                    onClick = onToggleShuffleMode,
                    size = 44.dp,
                    animateIconChange = true
                )

                SpringScaleClickable(
                    onClick = onSkipPrevious,
                    confirmHaptic = true,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "上一首",
                        tint = tp.ink,
                        modifier = Modifier.size(28.dp)
                    )
                }

                SpringScaleClickable(
                    onClick = onTogglePlayback,
                    confirmHaptic = true,
                    shape = CircleShape,
                    pressedScale = 0.89f,
                    modifier = Modifier.size(58.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                ambientColor = tp.ink.copy(alpha = 0.25f),
                                spotColor = tp.ink.copy(alpha = 0.25f)
                            )
                            .background(tp.ink, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = isPlaying,
                            transitionSpec = { ResonaMotion.iconSwap(reducedMotion) },
                            label = "tintedPlayPause"
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playing) "暂停" else "播放",
                                tint = tp.paper,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                SpringScaleClickable(
                    onClick = onSkipNext,
                    confirmHaptic = true,
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = tp.ink,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Unified Track Mixer & Editing Entry
                TintedPaperCircleButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "声轨与混音",
                    active = selectedVoice != null,
                    onClick = { onOpenMixer(null, false) },
                    size = 44.dp
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun TintedTabCapsuleItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tp = LocalTintedPressing.current
    val contentColor by animateColorAsState(
        targetValue = if (selected) tp.paper else tp.secondary,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else ResonaMotion.DurationSwap,
            easing = ResonaMotion.EaseSmoothOut
        ),
        label = "tabContentColor"
    )
    SpringScaleClickable(
        onClick = onClick,
        shape = RoundedCornerShape(9999.dp),
        pressedScale = 0.94f,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(9999.dp)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                color = contentColor
            )
        }
    }
}
