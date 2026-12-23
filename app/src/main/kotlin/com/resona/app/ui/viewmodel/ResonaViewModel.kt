package com.resona.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.resona.app.ui.haptics.ResonaHapticsConfig
import com.resona.audio.PlaybackState
import com.resona.audio.ResonaAudioController
import com.resona.audio.timer.TimerMode
import com.resona.audio.timer.TimerState
import com.resona.data.codec.RecipeCodec
import com.resona.data.codec.SoundscapeRecipe
import com.resona.data.model.CuratedPresets
import com.resona.data.model.CustomSoundSource
import com.resona.data.model.FocusSessionRecord
import com.resona.data.model.ScenePreset
import com.resona.data.model.ThemePreference
import com.resona.data.prefs.UserPreferencesRepository
import com.resona.data.repository.CustomSoundRepository
import com.resona.data.repository.SceneRepository
import com.resona.data.repository.SessionRepository
import com.resona.dsp.model.CustomSynthParams
import com.resona.dsp.model.EngineSnapshot
import com.resona.dsp.model.SoundSourceType
import com.resona.dsp.model.SpatialPosition
import com.resona.dsp.model.VoiceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class ResonaUiState(
    val activePresetId: String? = CuratedPresets.defaults.first().id,
    val activePresetIsBuiltIn: Boolean = true,
    val isAutoNamedDraft: Boolean = false,
    val sceneName: String = CuratedPresets.defaults.first().name,
    val snapshot: EngineSnapshot = CuratedPresets.defaults.first().snapshot,
    val previousVoices: List<VoiceState> = CuratedPresets.defaults.last().snapshot.voices,
    val nextVoices: List<VoiceState> = CuratedPresets.defaults.getOrElse(1) { CuratedPresets.defaults.first() }.snapshot.voices,
    val selectedVoiceId: String? = null,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val turntableSurroundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val playPauseFadeMs: Int = 500,
    val switchFadeMs: Int = 800,
    val unifiedVolumeEnabled: Boolean = true,
    val autoSwitchEnabled: Boolean = false,
    val autoSwitchIntervalMinutes: Int = 10,
    val shuffleModeEnabled: Boolean = false,
    val showOnboarding: Boolean = false,
    val isHydrated: Boolean = false,
    val rotationCommitSeq: Long = 0L,
    val deckIndex: Int = 0
) {
    val selectedVoice: VoiceState?
        get() = snapshot.voices.firstOrNull { it.id == selectedVoiceId }
}

private data class AutoSwitchKey(
    val enabled: Boolean,
    val intervalMinutes: Int,
    val isPlaying: Boolean,
    val activePresetId: String?
)

@OptIn(FlowPreview::class)
class ResonaViewModel(
    private val audioController: ResonaAudioController,
    private val sceneRepository: SceneRepository,
    private val customSoundRepository: CustomSoundRepository,
    private val sessionRepository: SessionRepository,
    private val prefsRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        run {
            val cachedStage = prefsRepository.getCachedLastStageSync()
            val defaults = CuratedPresets.defaults
            val matchedDefault = cachedStage?.let { (name, _) -> defaults.firstOrNull { it.name == name } }
            val defaultIdx = matchedDefault?.let { d -> defaults.indexOfFirst { it.id == d.id } }?.takeIf { it >= 0 } ?: 0
            val prevDef = defaults[(defaultIdx - 1 + defaults.size) % defaults.size].snapshot.voices
            val nextDef = defaults[(defaultIdx + 1) % defaults.size].snapshot.voices
            ResonaUiState(
                activePresetId = matchedDefault?.id ?: defaults.first().id,
                activePresetIsBuiltIn = matchedDefault?.isBuiltIn ?: true,
                sceneName = cachedStage?.first ?: defaults.first().name,
                snapshot = cachedStage?.second ?: defaults.first().snapshot,
                previousVoices = prevDef,
                nextVoices = nextDef,
                themePreference = prefsRepository.getCachedThemeSync()
            )
        }
    )
    val uiState: StateFlow<ResonaUiState> = _uiState.asStateFlow()

    @Volatile
    private var upcomingPrevPresetId: String? = null
    @Volatile
    private var upcomingNextPresetId: String? = null
    // Preserves each preset's live rotated/edited droplet positions during the session so swiping
    // left and then swiping right back to a spun disc never jumps droplets back to 0 degrees!
    private val sessionVoicesByPresetId = java.util.concurrent.ConcurrentHashMap<String, List<VoiceState>>()

    // Live Sound Workshop audition state (isolated from active stage snapshot)
    private var isWorkshopAuditioning: Boolean = false
    private var workshopAuditionWasPlaying: Boolean = false

    private fun liveVoicesFor(preset: ScenePreset): List<VoiceState> {
        val cached = sessionVoicesByPresetId[preset.id]
        if (cached != null && cached.size == preset.snapshot.voices.size &&
            cached.indices.all { cached[it].id == preset.snapshot.voices[it].id }
        ) {
            return cached
        }
        return preset.snapshot.voices
    }

    val playbackState: StateFlow<PlaybackState> = audioController.playbackState
    val timerState: StateFlow<TimerState> = audioController.timerState
    val meterLevels: StateFlow<Map<String, Float>> = audioController.meterLevels

    val presets: StateFlow<List<ScenePreset>> = sceneRepository.observePresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CuratedPresets.defaults)

    val customSounds: StateFlow<List<CustomSoundSource>> = customSoundRepository.observeCustomSounds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val recentSessions: StateFlow<List<FocusSessionRecord>> = sessionRepository.observeRecentSessions(days = 7)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Reserved strictly for error/clipboard notices — zero routine state-change toasts
    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val stageSaveTrigger = MutableSharedFlow<Triple<String?, String, EngineSnapshot>>(extraBufferCapacity = 1)

    init {
        bootstrap()
        observePresetsForNeighbors()
        observeCompletedSessions()
        observeDebouncedStageSaves()
        observeAutoSwitch()
        audioController.attachSkipHandlers(
            onPrevious = { skipToPreviousPreset() },
            onNext = { skipToNextPreset() }
        )
    }

    override fun onCleared() {
        audioController.attachSkipHandlers(null, null)
        super.onCleared()
    }

    private fun bootstrap() {
        viewModelScope.launch(Dispatchers.IO) {
            sceneRepository.ensureSeeded()
            val prefs = prefsRepository.preferences.first()
            val allPresets = sceneRepository.observePresets().first()
            val matched = allPresets.firstOrNull { it.name == prefs.lastSceneName }
            val restoredSnapshot = prefsRepository.decodeSnapshot(prefs.lastSnapshotJson)
                ?: matched?.snapshot
                ?: CuratedPresets.defaults.first().snapshot

            audioController.playPauseFadeMs = prefs.playPauseFadeMs
            audioController.switchFadeMs = prefs.switchFadeMs
            ResonaHapticsConfig.enabled = prefs.hapticsEnabled

            _uiState.update {
                it.copy(
                    activePresetId = matched?.id,
                    activePresetIsBuiltIn = matched?.isBuiltIn ?: true,
                    isAutoNamedDraft = false,
                    sceneName = prefs.lastSceneName,
                    snapshot = restoredSnapshot,
                    themePreference = prefs.theme,
                    playPauseFadeMs = prefs.playPauseFadeMs,
                    switchFadeMs = prefs.switchFadeMs,
                    unifiedVolumeEnabled = prefs.unifiedVolumeEnabled,
                    autoSwitchEnabled = prefs.autoSwitchEnabled,
                    autoSwitchIntervalMinutes = prefs.autoSwitchIntervalMinutes,
                    shuffleModeEnabled = prefs.shuffleModeEnabled,
                    hapticsEnabled = prefs.hapticsEnabled,
                    turntableSurroundEnabled = prefs.turntableSurroundEnabled,
                    showOnboarding = !prefs.hasCompletedOnboarding,
                    isHydrated = true
                )
            }
            refreshAdjacentVoices(allPresets = allPresets)
            audioController.updateSnapshot(restoredSnapshot, prefs.lastSceneName)
        }
    }

    private fun observePresetsForNeighbors() {
        viewModelScope.launch {
            presets.collect { list ->
                if (list.isNotEmpty()) {
                    refreshAdjacentVoices(allPresets = list)
                }
            }
        }
    }

    private fun refreshAdjacentVoices(
        allPresets: List<ScenePreset> = presets.value,
        keepPrevId: String? = null,
        keepNextId: String? = null
    ) {
        val state = _uiState.value
        val activeId = state.activePresetId
        val list = allPresets.filter { it.snapshot.voices.isNotEmpty() || it.id == activeId }
        if (list.isEmpty()) return

        val prevPreset: ScenePreset
        val nextPreset: ScenePreset
        if (state.shuffleModeEnabled && list.size > 1) {
            val candidates = list.filter { it.id != activeId }
            prevPreset = (keepPrevId ?: upcomingPrevPresetId)
                ?.let { id -> candidates.firstOrNull { it.id == id } }
                ?: candidates.random(Random)
            nextPreset = (keepNextId ?: upcomingNextPresetId)
                ?.let { id -> candidates.firstOrNull { it.id == id } }
                ?: candidates.filter { it.id != prevPreset.id }.ifEmpty { candidates }.random(Random)
        } else {
            val currentIdx = list.indexOfFirst { it.id == activeId }
                .takeIf { it >= 0 }
                ?: list.indexOfFirst { it.name == state.sceneName }
            val prevIdx = if (currentIdx < 0) list.lastIndex else (currentIdx - 1 + list.size) % list.size
            val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % list.size
            prevPreset = list[prevIdx]
            nextPreset = list[nextIdx]
        }

        upcomingPrevPresetId = prevPreset.id
        upcomingNextPresetId = nextPreset.id
        _uiState.update {
            it.copy(
                previousVoices = liveVoicesFor(prevPreset),
                nextVoices = liveVoicesFor(nextPreset)
            )
        }
    }

    private fun observeCompletedSessions() {
        viewModelScope.launch {
            audioController.completedSessions.collect { event ->
                val typeLabel = if (event.mode == TimerMode.SLEEP) "SLEEP" else "FOCUS"
                sessionRepository.logSession(
                    sessionType = typeLabel,
                    durationMinutes = event.durationMinutes,
                    sceneName = _uiState.value.sceneName,
                    completedAtMillis = event.timestampMillis
                )
            }
        }
    }

    private fun observeDebouncedStageSaves() {
        viewModelScope.launch {
            stageSaveTrigger
                .debounce(550L)
                .collect { (presetId, name, snapshot) ->
                    prefsRepository.saveLastStage(name, snapshot)
                    // Auto-save edits directly into the user's custom record
                    if (presetId != null) {
                        val existing = presets.value.firstOrNull { it.id == presetId && !it.isBuiltIn }
                        if (existing != null) {
                            val desc = snapshot.voices.joinToString(" · ") { it.displayLabel }
                            sceneRepository.updateCustomPreset(
                                existing.copy(
                                    name = name,
                                    description = desc,
                                    snapshot = snapshot
                                )
                            )
                        }
                    }
                }
        }
    }

    /**
     * Automatic track switcher: whenever enabled & actively playing, smoothly crossfades to the
     * next record every [autoSwitchIntervalMinutes]. Resets cleanly on manual switch or pause.
     */
    private fun observeAutoSwitch() {
        viewModelScope.launch {
            combine(
                _uiState.map { Triple(it.autoSwitchEnabled, it.autoSwitchIntervalMinutes, it.activePresetId) }
                    .distinctUntilChanged(),
                playbackState.map { it.isPlaying }.distinctUntilChanged()
            ) { (enabled, intervalMins, activeId), isPlaying ->
                AutoSwitchKey(enabled, intervalMins, isPlaying, activeId)
            }.collectLatest { key ->
                if (!key.enabled || !key.isPlaying) return@collectLatest
                val intervalMs = key.intervalMinutes.coerceAtLeast(1) * 60_000L
                delay(intervalMs)
                if (_uiState.value.autoSwitchEnabled && playbackState.value.isPlaying && !isWorkshopAuditioning && presets.value.size > 1) {
                    skipToNextPreset()
                }
            }
        }
    }

    fun togglePlayback() = audioController.togglePlayback()

    fun setMasterGain(gain: Float) {
        updateSnapshot { it.copy(masterGain = gain.coerceIn(0f, 1f)) }
    }

    fun toggleSpatialMode() {
        updateSnapshot { it.copy(spatialEnabled = !it.spatialEnabled) }
    }

    fun toggleTurntableSurround() {
        val next = !_uiState.value.turntableSurroundEnabled
        _uiState.update { it.copy(turntableSurroundEnabled = next) }
        viewModelScope.launch { prefsRepository.setTurntableSurroundEnabled(next) }
    }

    fun toggleHapticsEnabled() {
        val next = !_uiState.value.hapticsEnabled
        ResonaHapticsConfig.enabled = next
        _uiState.update { it.copy(hapticsEnabled = next) }
        viewModelScope.launch { prefsRepository.setHapticsEnabled(next) }
    }

    fun setPlayPauseFadeMs(ms: Int) {
        val clamped = ms.coerceIn(0, 5000)
        audioController.playPauseFadeMs = clamped
        _uiState.update { it.copy(playPauseFadeMs = clamped) }
        viewModelScope.launch { prefsRepository.setPlayPauseFadeMs(clamped) }
    }

    fun setSwitchFadeMs(ms: Int) {
        val clamped = ms.coerceIn(0, 5000)
        audioController.switchFadeMs = clamped
        _uiState.update { it.copy(switchFadeMs = clamped) }
        viewModelScope.launch { prefsRepository.setSwitchFadeMs(clamped) }
    }

    fun toggleUnifiedVolume() {
        val next = !_uiState.value.unifiedVolumeEnabled
        _uiState.update { it.copy(unifiedVolumeEnabled = next) }
        viewModelScope.launch { prefsRepository.setUnifiedVolumeEnabled(next) }
    }

    fun toggleAutoSwitch() {
        val next = !_uiState.value.autoSwitchEnabled
        _uiState.update { it.copy(autoSwitchEnabled = next) }
        viewModelScope.launch { prefsRepository.setAutoSwitchEnabled(next) }
    }

    fun setAutoSwitchIntervalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 180)
        _uiState.update { it.copy(autoSwitchIntervalMinutes = clamped) }
        viewModelScope.launch { prefsRepository.setAutoSwitchIntervalMinutes(clamped) }
    }

    fun toggleShuffleMode() {
        val next = !_uiState.value.shuffleModeEnabled
        upcomingPrevPresetId = null
        upcomingNextPresetId = null
        _uiState.update { it.copy(shuffleModeEnabled = next) }
        refreshAdjacentVoices()
        viewModelScope.launch { prefsRepository.setShuffleModeEnabled(next) }
    }

    fun rotateVoicesBy(deltaRadians: Float, excludeVoiceId: String?) {
        if (deltaRadians == 0f) return
        val current = _uiState.value
        if (current.snapshot.voices.isEmpty()) return

        val cosA = cos(deltaRadians)
        val sinA = sin(deltaRadians)
        val rotated = current.snapshot.voices.map { v ->
            if (v.id == excludeVoiceId) {
                v
            } else {
                val x = v.position.clampedX
                val y = v.position.clampedY
                var nx = x * cosA + y * sinA
                var ny = -x * sinA + y * cosA
                val dist = kotlin.math.hypot(nx, ny)
                if (dist > 0.94f) {
                    val s = 0.94f / dist
                    nx *= s
                    ny *= s
                }
                nx = nx.coerceIn(-1f, 1f)
                ny = ny.coerceIn(-1f, 1f)
                v.copy(position = SpatialPosition(nx, ny))
            }
        }
        val nextSnap = current.snapshot.copy(voices = rotated)
        _uiState.update { it.copy(snapshot = nextSnap, rotationCommitSeq = it.rotationCommitSeq + 1L) }
        if (!isWorkshopAuditioning) {
            audioController.updateSnapshot(nextSnap, current.sceneName)
        }
    }

    /**
     * Live-creation entry from Playback Screen "+":
     * Drops a brand-new blank custom vinyl directly onto the turntable without popping a modal.
     */
    fun createBlankRecordForLiveEditing() {
        val current = _uiState.value
        if (!current.activePresetIsBuiltIn && current.snapshot.voices.isEmpty() && current.activePresetId != null) {
            return
        }

        val blankSnap = current.snapshot.copy(voices = emptyList())
        viewModelScope.launch {
            val saved = sceneRepository.saveCustomPreset("未命名唱片", "", blankSnap)
            _uiState.update {
                it.copy(
                    activePresetId = saved.id,
                    activePresetIsBuiltIn = false,
                    isAutoNamedDraft = true,
                    sceneName = saved.name,
                    snapshot = blankSnap,
                    selectedVoiceId = null,
                    deckIndex = it.deckIndex + 1
                )
            }
            if (playbackState.value.isPlaying) {
                audioController.pause(abandonFocus = false)
            }
            audioController.updateSnapshot(blankSnap, saved.name)
            stageSaveTrigger.tryEmit(Triple(saved.id, saved.name, blankSnap))
        }
    }

    fun addVoice(type: SoundSourceType) {
        val current = _uiState.value
        val currentVoices = current.snapshot.voices
        val angle = currentVoices.size * 1.15f
        val radius = 0.56f
        val pos = SpatialPosition(x = cos(angle) * radius, y = sin(angle) * radius)
        val newVoice = VoiceState(
            id = "${type.id}_${UUID.randomUUID().toString().take(6)}",
            type = type,
            position = pos,
            gain = 0.68f,
            params = type.defaultParams()
        )
        appendVoiceToStage(newVoice)
    }

    fun addCustomSoundVoice(source: CustomSoundSource) {
        val currentVoices = _uiState.value.snapshot.voices
        val angle = currentVoices.size * 1.15f
        val radius = 0.56f
        val pos = SpatialPosition(x = cos(angle) * radius, y = sin(angle) * radius)
        val newVoice = VoiceState(
            id = "custom_${UUID.randomUUID().toString().take(6)}",
            type = SoundSourceType.CUSTOM_SYNTH,
            position = pos,
            gain = 0.72f,
            params = CustomSynthParams.defaults() + source.params,
            customName = source.name,
            customAccentHex = source.accentColorHex,
            customSourceId = source.id
        )
        appendVoiceToStage(newVoice)
    }

    private fun appendVoiceToStage(newVoice: VoiceState) {
        val current = _uiState.value
        val nextVoices = current.snapshot.voices + newVoice
        val nextSnap = current.snapshot.copy(voices = nextVoices)

        val nextName = if (!current.activePresetIsBuiltIn && (current.isAutoNamedDraft || current.sceneName == "未命名唱片")) {
            nextVoices.take(2).joinToString(" · ") { it.displayLabel }.ifBlank { "未命名唱片" }
        } else {
            current.sceneName
        }

        _uiState.update {
            it.copy(
                sceneName = nextName,
                snapshot = nextSnap,
                selectedVoiceId = newVoice.id
            )
        }
        isWorkshopAuditioning = false
        audioController.updateSnapshot(nextSnap, nextName)
        val saveId = if (current.activePresetIsBuiltIn) null else current.activePresetId
        stageSaveTrigger.tryEmit(Triple(saveId, nextName, nextSnap))

        if (!playbackState.value.isPlaying) {
            audioController.play()
        }
    }

    // === Sound Workshop: Save / Delete / Share / Live Real-Time Audition ===

    fun saveCustomSound(
        existingId: String?,
        name: String,
        accentHex: Long,
        params: Map<String, Float>,
        alsoAddToStage: Boolean,
        editTargetVoiceId: String? = null
    ) {
        val cleanName = name.trim().take(12).ifBlank { "自制音源" }
        val normalizedParams = CustomSynthParams.defaults() + params
        viewModelScope.launch {
            val saved = customSoundRepository.saveOrUpdate(
                CustomSoundSource(
                    id = existingId.orEmpty(),
                    name = cleanName,
                    accentColorHex = accentHex,
                    params = normalizedParams
                )
            )

            if (editTargetVoiceId != null) {
                val current = _uiState.value
                val nextVoices = current.snapshot.voices.map { v ->
                    if (v.id == editTargetVoiceId || (existingId != null && v.customSourceId == existingId)) {
                        v.copy(
                            type = SoundSourceType.CUSTOM_SYNTH,
                            params = normalizedParams,
                            customName = saved.name,
                            customAccentHex = saved.accentColorHex,
                            customSourceId = saved.id
                        )
                    } else {
                        v
                    }
                }
                val nextSnap = current.snapshot.copy(voices = nextVoices)
                _uiState.update { it.copy(snapshot = nextSnap, selectedVoiceId = editTargetVoiceId) }
                isWorkshopAuditioning = false
                audioController.updateSnapshot(nextSnap, current.sceneName)
                if (!playbackState.value.isPlaying) audioController.play()
                val saveId = if (current.activePresetIsBuiltIn) null else current.activePresetId
                stageSaveTrigger.tryEmit(Triple(saveId, current.sceneName, nextSnap))
            } else if (alsoAddToStage) {
                addCustomSoundVoice(saved)
            } else {
                // Keep any existing stage voice referencing this custom sound in sync
                if (existingId != null && _uiState.value.snapshot.voices.any { it.customSourceId == existingId }) {
                    val current = _uiState.value
                    val nextVoices = current.snapshot.voices.map { v ->
                        if (v.customSourceId == existingId) {
                            v.copy(
                                params = normalizedParams,
                                customName = saved.name,
                                customAccentHex = saved.accentColorHex
                            )
                        } else {
                            v
                        }
                    }
                    val nextSnap = current.snapshot.copy(voices = nextVoices)
                    _uiState.update { it.copy(snapshot = nextSnap) }
                    val saveId = if (current.activePresetIsBuiltIn) null else current.activePresetId
                    stageSaveTrigger.tryEmit(Triple(saveId, current.sceneName, nextSnap))
                }
                stopWorkshopAudition()
            }
        }
    }

    fun deleteCustomSound(id: String) {
        viewModelScope.launch {
            customSoundRepository.delete(id)
        }
    }

    fun exportShareCodeForCustomSound(source: CustomSoundSource): String {
        val voice = VoiceState(
            id = "custom_share",
            type = SoundSourceType.CUSTOM_SYNTH,
            position = SpatialPosition(0f, 0f),
            gain = 0.78f,
            params = CustomSynthParams.defaults() + source.params,
            customName = source.name,
            customAccentHex = source.accentColorHex,
            customSourceId = source.id
        )
        val recipe = SoundscapeRecipe(
            name = source.name,
            description = "Resona 自制音源 · 声音工坊",
            snapshot = EngineSnapshot(
                masterGain = 0.85f,
                spatialEnabled = true,
                voices = listOf(voice)
            )
        )
        return RecipeCodec.toShareCode(recipe)
    }

    fun startWorkshopAudition(name: String, accentHex: Long, params: Map<String, Float>) {
        if (!isWorkshopAuditioning) {
            workshopAuditionWasPlaying = playbackState.value.isPlaying
            isWorkshopAuditioning = true
        }
        pushWorkshopPreviewToEngine(name, accentHex, params)
        if (!playbackState.value.isPlaying) {
            audioController.play()
        }
    }

    fun updateWorkshopAudition(name: String, accentHex: Long, params: Map<String, Float>) {
        if (!isWorkshopAuditioning) return
        pushWorkshopPreviewToEngine(name, accentHex, params)
    }

    fun toggleWorkshopAuditionPlayback(name: String, accentHex: Long, params: Map<String, Float>) {
        if (isWorkshopAuditioning && playbackState.value.isPlaying) {
            audioController.pause(abandonFocus = false)
        } else {
            startWorkshopAudition(name, accentHex, params)
        }
    }

    fun stopWorkshopAudition() {
        if (!isWorkshopAuditioning) return
        isWorkshopAuditioning = false
        val state = _uiState.value
        audioController.updateSnapshot(state.snapshot, state.sceneName)
        if (workshopAuditionWasPlaying && state.snapshot.voices.isNotEmpty()) {
            if (!playbackState.value.isPlaying) audioController.play()
        } else if (playbackState.value.isPlaying) {
            audioController.pause(abandonFocus = false)
        }
    }

    private fun pushWorkshopPreviewToEngine(name: String, accentHex: Long, params: Map<String, Float>) {
        val previewVoice = VoiceState(
            id = "workshop_preview_voice",
            type = SoundSourceType.CUSTOM_SYNTH,
            position = SpatialPosition(0f, 0f),
            gain = 0.82f,
            params = CustomSynthParams.defaults() + params,
            customName = name.ifBlank { "工坊试听" },
            customAccentHex = accentHex
        )
        val previewSnap = EngineSnapshot(
            masterGain = _uiState.value.snapshot.masterGain.coerceIn(0.65f, 1f),
            spatialEnabled = false,
            voices = listOf(previewVoice)
        )
        audioController.updateSnapshot(previewSnap, "声音工坊 · ${name.ifBlank { "试听" }}")
    }

    fun removeVoice(voiceId: String) {
        val current = _uiState.value
        val nextVoices = current.snapshot.voices.filterNot { it.id == voiceId }
        val nextSnap = current.snapshot.copy(voices = nextVoices)
        val nextName = if (!current.activePresetIsBuiltIn && current.isAutoNamedDraft) {
            nextVoices.take(2).joinToString(" · ") { it.displayLabel }.ifBlank { "未命名唱片" }
        } else {
            current.sceneName
        }

        _uiState.update { state ->
            state.copy(
                sceneName = nextName,
                snapshot = nextSnap,
                selectedVoiceId = if (state.selectedVoiceId == voiceId) null else state.selectedVoiceId
            )
        }
        audioController.updateSnapshot(nextSnap, nextName)
        if (nextVoices.isEmpty() && playbackState.value.isPlaying) {
            audioController.pause()
        }
        val saveId = if (current.activePresetIsBuiltIn) null else current.activePresetId
        stageSaveTrigger.tryEmit(Triple(saveId, nextName, nextSnap))
    }

    fun selectVoice(voiceId: String?) {
        _uiState.update { it.copy(selectedVoiceId = voiceId) }
    }

    fun moveVoice(voiceId: String, position: SpatialPosition) {
        updateVoice(voiceId) { it.copy(position = position) }
    }

    fun setVoiceGain(voiceId: String, gain: Float) {
        updateVoice(voiceId) { it.copy(gain = gain.coerceIn(0f, 1f)) }
    }

    fun toggleVoiceMute(voiceId: String) {
        updateVoice(voiceId) { it.copy(muted = !it.muted) }
    }

    fun updateVoiceParameter(voiceId: String, key: String, value: Float) {
        updateVoice(voiceId) { voice ->
            val updatedParams = voice.params.toMutableMap().apply { put(key, value) }
            voice.copy(params = updatedParams)
        }
    }

    fun resetVoiceParameters(voiceId: String) {
        updateVoice(voiceId) { voice ->
            voice.copy(params = voice.type.defaultParams())
        }
    }

    fun applyPreset(preset: ScenePreset, deckDelta: Int = 1, keepPrevId: String? = null, keepNextId: String? = null) {
        isWorkshopAuditioning = false
        val leaving = _uiState.value
        val leavingEmptyDraftId = if (
            !leaving.activePresetIsBuiltIn &&
            leaving.activePresetId != null &&
            leaving.activePresetId != preset.id &&
            leaving.snapshot.voices.isEmpty()
        ) {
            leaving.activePresetId
        } else {
            null
        }

        // Save outgoing preset's live rotated/edited voices so returning via right-swipe stays 100% continuous
        leaving.activePresetId?.let { leavingId ->
            if (leaving.snapshot.voices.isNotEmpty()) {
                sessionVoicesByPresetId[leavingId] = leaving.snapshot.voices
            }
        }

        // Restore any live rotated/edited voices for the target preset + keep unified masterGain
        val restoredVoices = liveVoicesFor(preset)
        val baseSnapshot = if (restoredVoices !== preset.snapshot.voices) {
            preset.snapshot.copy(voices = restoredVoices)
        } else {
            preset.snapshot
        }
        val effectiveSnapshot = if (leaving.unifiedVolumeEnabled) {
            baseSnapshot.copy(masterGain = leaving.snapshot.masterGain)
        } else {
            baseSnapshot
        }

        val wasPlaying = playbackState.value.isPlaying
        val effectiveDelta = if (leaving.activePresetId != preset.id || deckDelta != 1) deckDelta else 0
        // Resolve adjacent voices synchronously BEFORE _uiState.update so deckIndex, voices,
        // previousVoices, and nextVoices commit atomically in ONE single frame!
        val allPresets = presets.value
        val list = allPresets.filter { it.snapshot.voices.isNotEmpty() || it.id == preset.id }
        var resolvedPrevVoices = leaving.previousVoices
        var resolvedNextVoices = leaving.nextVoices
        if (list.isNotEmpty()) {
            val prevPreset: ScenePreset
            val nextPreset: ScenePreset
            if (leaving.shuffleModeEnabled && list.size > 1) {
                val candidates = list.filter { it.id != preset.id }
                prevPreset = (keepPrevId ?: upcomingPrevPresetId)
                    ?.let { id -> candidates.firstOrNull { it.id == id } }
                    ?: candidates.random(Random)
                nextPreset = (keepNextId ?: upcomingNextPresetId)
                    ?.let { id -> candidates.firstOrNull { it.id == id } }
                    ?: candidates.filter { it.id != prevPreset.id }.ifEmpty { candidates }.random(Random)
            } else {
                val currentIdx = list.indexOfFirst { it.id == preset.id }
                    .takeIf { it >= 0 }
                    ?: list.indexOfFirst { it.name == preset.name }
                val prevIdx = if (currentIdx < 0) list.lastIndex else (currentIdx - 1 + list.size) % list.size
                val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % list.size
                prevPreset = list[prevIdx]
                nextPreset = list[nextIdx]
            }
            upcomingPrevPresetId = prevPreset.id
            upcomingNextPresetId = nextPreset.id
            resolvedPrevVoices = liveVoicesFor(prevPreset)
            resolvedNextVoices = liveVoicesFor(nextPreset)
        }

        _uiState.update {
            it.copy(
                activePresetId = preset.id,
                activePresetIsBuiltIn = preset.isBuiltIn,
                isAutoNamedDraft = false,
                sceneName = preset.name,
                snapshot = effectiveSnapshot,
                previousVoices = resolvedPrevVoices,
                nextVoices = resolvedNextVoices,
                selectedVoiceId = null,
                deckIndex = it.deckIndex + effectiveDelta
            )
        }
        stageSaveTrigger.tryEmit(Triple(if (preset.isBuiltIn) null else preset.id, preset.name, effectiveSnapshot))

        if (leavingEmptyDraftId != null) {
            viewModelScope.launch {
                sceneRepository.deleteCustomPreset(leavingEmptyDraftId)
            }
        }

        if (wasPlaying) {
            audioController.crossfadeToSnapshot(effectiveSnapshot, preset.name)
        } else {
            audioController.updateSnapshot(effectiveSnapshot, preset.name)
            if (effectiveSnapshot.voices.isNotEmpty()) {
                audioController.play()
            }
        }
    }

    fun skipToNextPreset() {
        if (isWorkshopAuditioning) return
        val activeId = _uiState.value.activePresetId
        val list = presets.value.filter { it.snapshot.voices.isNotEmpty() || it.id == activeId }
        if (list.isEmpty()) return
        if (_uiState.value.shuffleModeEnabled && list.size > 1) {
            val candidates = list.filter { it.id != activeId }
            val chosen = upcomingNextPresetId?.let { id -> candidates.firstOrNull { it.id == id } }
                ?: candidates.randomOrNull(Random)
            if (chosen != null) {
                upcomingNextPresetId = null
                applyPreset(chosen, deckDelta = 1, keepPrevId = activeId)
                return
            }
        }
        val currentIdx = list.indexOfFirst { it.id == activeId }
            .takeIf { it >= 0 }
            ?: list.indexOfFirst { it.name == _uiState.value.sceneName }
        val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % list.size
        applyPreset(list[nextIdx], deckDelta = 1)
    }

    fun skipToPreviousPreset() {
        if (isWorkshopAuditioning) return
        val activeId = _uiState.value.activePresetId
        val list = presets.value.filter { it.snapshot.voices.isNotEmpty() || it.id == activeId }
        if (list.isEmpty()) return
        if (_uiState.value.shuffleModeEnabled && list.size > 1) {
            val candidates = list.filter { it.id != activeId }
            val chosen = upcomingPrevPresetId?.let { id -> candidates.firstOrNull { it.id == id } }
                ?: candidates.randomOrNull(Random)
            if (chosen != null) {
                upcomingPrevPresetId = null
                applyPreset(chosen, deckDelta = -1, keepNextId = activeId)
                return
            }
        }
        val currentIdx = list.indexOfFirst { it.id == activeId }
            .takeIf { it >= 0 }
            ?: list.indexOfFirst { it.name == _uiState.value.sceneName }
        val prevIdx = if (currentIdx < 0) list.lastIndex else (currentIdx - 1 + list.size) % list.size
        applyPreset(list[prevIdx], deckDelta = -1)
    }

    fun shuffleSoundscape() {
        val list = presets.value
        if (list.size > 1) {
            val candidates = list.filter { it.id != _uiState.value.activePresetId }
            applyPreset(candidates.random(Random))
        } else if (list.isNotEmpty()) {
            applyPreset(list.first())
        }
    }

    fun saveCurrentAsPreset(name: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val snap = _uiState.value.snapshot
            val desc = snap.voices.joinToString(" · ") { it.displayLabel }
            val saved = sceneRepository.saveCustomPreset(cleanName, desc, snap)
            _uiState.update {
                it.copy(
                    activePresetId = saved.id,
                    activePresetIsBuiltIn = false,
                    isAutoNamedDraft = false,
                    sceneName = saved.name
                )
            }
            audioController.updateSnapshot(snap, saved.name)
            stageSaveTrigger.tryEmit(Triple(saved.id, saved.name, snap))
        }
    }

    fun renameCustomPreset(id: String, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val existing = presets.value.firstOrNull { it.id == id && !it.isBuiltIn } ?: return@launch
            sceneRepository.updateCustomPreset(existing.copy(name = cleanName))
            if (_uiState.value.activePresetId == id) {
                _uiState.update { it.copy(sceneName = cleanName, isAutoNamedDraft = false) }
                audioController.updateSnapshot(_uiState.value.snapshot, cleanName)
            }
        }
    }

    fun deleteCustomPreset(id: String) {
        viewModelScope.launch {
            sceneRepository.deleteCustomPreset(id)
            if (_uiState.value.activePresetId == id) {
                val fallback = presets.value.firstOrNull { it.id != id } ?: CuratedPresets.defaults.first()
                applyPreset(fallback)
            }
        }
    }

    fun exportShareCodeFor(preset: ScenePreset): String {
        val recipe = SoundscapeRecipe(
            name = preset.name,
            description = preset.description.ifBlank { "Resona 唱片配方" },
            snapshot = preset.snapshot
        )
        return RecipeCodec.toShareCode(recipe)
    }

    fun importRecipe(rawInput: String): Boolean {
        val result = RecipeCodec.fromShareCodeOrJson(rawInput)
        return result.fold(
            onSuccess = { recipe ->
                viewModelScope.launch {
                    val desc = recipe.snapshot.voices.joinToString(" · ") { it.displayLabel }
                    val saved = sceneRepository.saveCustomPreset(recipe.name, desc, recipe.snapshot)
                    // Also save any embedded custom sound voices into the user's Custom Sound Library
                    recipe.snapshot.voices
                        .filter { it.type == SoundSourceType.CUSTOM_SYNTH }
                        .forEach { cv ->
                            customSoundRepository.saveOrUpdate(
                                CustomSoundSource(
                                    id = cv.customSourceId.orEmpty(),
                                    name = cv.displayLabel,
                                    accentColorHex = cv.effectiveAccentColorHex,
                                    params = CustomSynthParams.defaults() + cv.params
                                )
                            )
                        }
                    applyPreset(saved)
                }
                true
            },
            onFailure = {
                _toastEvents.tryEmit("配方格式无效，请检查后重试")
                false
            }
        )
    }

    fun startSleepTimer(minutes: Int) {
        audioController.startSleepTimer(minutes)
    }

    fun startPomodoro(focusMinutes: Int, breakMinutes: Int) {
        audioController.startPomodoro(focusMinutes, breakMinutes)
    }

    fun cancelTimer() {
        audioController.cancelTimer()
    }

    fun setThemePreference(pref: ThemePreference) {
        _uiState.update { it.copy(themePreference = pref) }
        viewModelScope.launch { prefsRepository.setTheme(pref) }
    }

    fun completeOnboarding() {
        _uiState.update { it.copy(showOnboarding = false) }
        viewModelScope.launch { prefsRepository.markOnboardingCompleted() }
    }

    fun replayOnboarding() {
        _uiState.update { it.copy(showOnboarding = true) }
    }

    private fun updateVoice(voiceId: String, transform: (VoiceState) -> VoiceState) {
        updateSnapshot { snap ->
            snap.copy(voices = snap.voices.map { if (it.id == voiceId) transform(it) else it })
        }
    }

    private fun updateSnapshot(transform: (EngineSnapshot) -> EngineSnapshot) {
        val current = _uiState.value
        val nextSnap = transform(current.snapshot)
        _uiState.update { it.copy(snapshot = nextSnap) }
        if (!isWorkshopAuditioning) {
            audioController.updateSnapshot(nextSnap, current.sceneName)
        }
        val saveId = if (current.activePresetIsBuiltIn) null else current.activePresetId
        stageSaveTrigger.tryEmit(Triple(saveId, current.sceneName, nextSnap))
    }

    class Factory(
        private val audioController: ResonaAudioController,
        private val sceneRepository: SceneRepository,
        private val customSoundRepository: CustomSoundRepository,
        private val sessionRepository: SessionRepository,
        private val prefsRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ResonaViewModel(
                audioController,
                sceneRepository,
                customSoundRepository,
                sessionRepository,
                prefsRepository
            ) as T
        }
    }
}
