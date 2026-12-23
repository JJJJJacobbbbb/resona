package com.resona.app.ui.stage

import android.graphics.LinearGradient
import android.os.Build
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.resona.app.ui.components.drawTranslucentVinylDisc
import com.resona.app.ui.haptics.rememberResonaHaptics
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.pressingForIndex
import com.resona.dsp.model.SpatialPosition
import com.resona.dsp.model.VoiceState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

internal data class PhysicalOrbNode(
    val voice: VoiceState,
    val center: Offset,
    val baseRadius: Float,
    val zHeight: Float,
    val radialSquash: Float,
    val fluidEnergy: Float,
    val fluidTime: Float,
    val landingRipple: Float,
    val landingRippleStrength: Float,
    val velX: Float,
    val velY: Float,
    val rms: Float,
    val liquidTint: Color,
    val accentColor: Color,
    val isSelected: Boolean,
    val isDragging: Boolean,
    val phaseSeed: Float
)

private data class VinylSlotPose(
    val center: Offset,
    val radius: Float,
    val rotationDeg: Float,
    val drawShadow: Boolean
)

/**
 * Atomic frame-exact angle accumulator preventing 1-frame sawtooth snap-back when flushing
 * turntable rotation deltas from the 60/120fps Canvas loop to ViewModel StateFlow.
 */
private class RotationSyncState {
    var ownerDeckIndex: Int = Int.MIN_VALUE
    var visualRad: Float = 0f
    var flushedRad: Float = 0f
    var flushedFromSeq: Long = -1L

    fun reset(newOwnerDeckIndex: Int = ownerDeckIndex) {
        ownerDeckIndex = newOwnerDeckIndex
        visualRad = 0f
        flushedRad = 0f
        flushedFromSeq = -1L
    }
}

/**
 * Computes a continuous C¹ pose for a vinyl disc at relative slot [slot] = k - liveIndex:
 *   slot = -2.0 : off-screen far top-left
 *   slot = -1.0 : peeking top-left stack
 *   slot =  0.0 : active center turntable platter
 *   slot = +1.0 : off-screen right
 */
private fun computeVinylPose(
    slot: Float,
    center: Offset,
    radius: Float,
    canvasWidth: Float
): VinylSlotPose {
    val pM2 = Offset(center.x - radius * 2.20f, center.y - radius * 1.32f)
    val pM1 = Offset(center.x - radius * 1.12f, center.y - radius * 0.68f)
    val p0 = center
    val pP1 = Offset(center.x + canvasWidth * 1.02f, center.y + radius * 0.06f)
    val pP2 = Offset(center.x + canvasWidth * 2.04f, center.y + radius * 0.12f)

    fun lerpOffset(a: Offset, b: Offset, t: Float) =
        Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t

    return when {
        slot <= -1f -> {
            val t = (slot + 2f).coerceIn(0f, 1f)
            VinylSlotPose(
                center = lerpOffset(pM2, pM1, t),
                radius = radius * lerpF(0.46f, 0.60f, t),
                rotationDeg = lerpF(-36f, -18f, t),
                drawShadow = t > 0.25f
            )
        }
        slot <= 0f -> {
            val t = (slot + 1f).coerceIn(0f, 1f)
            VinylSlotPose(
                center = lerpOffset(pM1, p0, t),
                radius = radius * lerpF(0.60f, 1.00f, t),
                rotationDeg = lerpF(-18f, 0f, t),
                drawShadow = true
            )
        }
        slot <= 1f -> {
            val t = slot.coerceIn(0f, 1f)
            VinylSlotPose(
                center = lerpOffset(p0, pP1, t),
                radius = radius * lerpF(1.00f, 0.86f, t),
                rotationDeg = lerpF(0f, 26f, t),
                drawShadow = t < 0.88f
            )
        }
        else -> {
            val t = (slot - 1f).coerceIn(0f, 1f)
            VinylSlotPose(
                center = lerpOffset(pP1, pP2, t),
                radius = radius * 0.86f,
                rotationDeg = lerpF(26f, 44f, t),
                drawShadow = false
            )
        }
    }
}

/**
 * Tinted Pressing Continuous-Deck Tactile Vinyl Soundstage (v3.2.2):
 * - Single continuous `animatedIndex` coordinate drives the entire vinyl carousel with
 *   zero 1-frame flashes, zero teleports, zero duplicate discs, and velocity-preserving spring handoff.
 * - Swipe LEFT: active disc smoothly shrinks & arcs into the top-left peeking slot while the next
 *   disc glides in from the right.
 * - Swipe RIGHT: peeking top-left disc glides smoothly onto the center spindle while the active
 *   disc glides off to the right.
 */
@Composable
fun AcousticStageCanvas(
    deckIndex: Int,
    discSpinAngles: MutableMap<Int, Float>,
    rotationCommitSeq: Long,
    presetCount: Int,
    voices: List<VoiceState>,
    previousVoices: List<VoiceState>,
    nextVoices: List<VoiceState>,
    selectedVoiceId: String?,
    meterLevelsProvider: () -> Map<String, Float>,
    spatialEnabled: Boolean,
    turntableSurroundEnabled: Boolean,
    isPlaying: Boolean,
    onSelectVoice: (String?) -> Unit,
    onMoveVoice: (String, SpatialPosition) -> Unit,
    onRotateVoices: (Float, String?) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberResonaHaptics()
    val tp = LocalTintedPressing.current
    val coroutineScope = rememberCoroutineScope()

    val currentDeckIndex by rememberUpdatedState(deckIndex)
    val currentPresetCount by rememberUpdatedState(presetCount)
    val currentRotationCommitSeq by rememberUpdatedState(rotationCommitSeq)
    val currentVoices by rememberUpdatedState(voices)
    val currentSelectedId by rememberUpdatedState(selectedVoiceId)
    val currentMetersProvider by rememberUpdatedState(meterLevelsProvider)
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentSurround by rememberUpdatedState(turntableSurroundEnabled)
    val currentSpatial by rememberUpdatedState(spatialEnabled)
    val currentOnMove by rememberUpdatedState(onMoveVoice)
    val currentOnRotate by rememberUpdatedState(onRotateVoices)
    val currentOnSelect by rememberUpdatedState(onSelectVoice)
    val currentOnSkipNext by rememberUpdatedState(onSkipNext)
    val currentOnSkipPrevious by rememberUpdatedState(onSkipPrevious)

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var draggingVoiceId by remember { mutableStateOf<String?>(null) }

    val localPositions = remember { mutableMapOf<String, SpatialPosition>() }
    val physicsMap = remember { mutableMapOf<String, OrbPhysicsState>() }
    // Persistent per-slot voice snapshots so outgoing/peeking/incoming discs ALWAYS carry their real droplets
    val slotVoicesCache = remember { mutableMapOf<Int, List<VoiceState>>() }
    var knownDeckForSpawn by remember { mutableIntStateOf(deckIndex) }
    val knownVoiceIdsForDeck = remember { mutableSetOf<String>().apply { addAll(voices.map { it.id }) } }
    var trailVoiceId by remember { mutableStateOf<String?>(null) }
    val trailSpine = remember { Array(5) { Offset.Zero } }
    var trailHeadRadius by remember { mutableFloatStateOf(0f) }
    var trailColor by remember { mutableStateOf(Color.White) }
    var trailActive by remember { mutableStateOf(false) }
    var trailStrength by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var interactionWakeTick by remember { mutableIntStateOf(0) }
    val reusableVinylLabelPath = remember { androidx.compose.ui.graphics.Path() }
    val activeIdsBuf = remember { HashSet<String>(8) }
    val keepIdsBuf = remember { HashSet<String>(16) }
    val trailPointsBuf = remember { ArrayList<Offset>(5) }
    fun discSpinFor(slotIndex: Int, safeCount: Int): Float {
        val modIdx = ((slotIndex % safeCount) + safeCount) % safeCount
        return discSpinAngles.getOrPut(slotIndex) { (modIdx * 23f) % 360f }
    }
    val rotationSync = remember { RotationSyncState() }

    // Single continuous vinyl deck coordinate (no competing animatables!)
    val animatedIndex = remember { Animatable(deckIndex.toFloat()) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var isActivelySwiping by remember { mutableStateOf(false) }
    var dragBaseIndex by remember { mutableFloatStateOf(deckIndex.toFloat()) }
    var liveDragX by remember { mutableFloatStateOf(0f) }

    // Smoothly spring to deckIndex whenever changed via Prev/Next buttons, Crate, or swipe commit
    LaunchedEffect(deckIndex) {
        localPositions.clear()
        trailActive = false
        trailVoiceId = null
        trailStrength = 0f
        rotationSync.reset()
        knownDeckForSpawn = deckIndex
        knownVoiceIdsForDeck.clear()
        knownVoiceIdsForDeck.addAll(currentVoices.map { it.id })
        if (slotVoicesCache.size > 16) {
            slotVoicesCache.keys.retainAll { abs(it - deckIndex) <= 6 }
        }
        if (!isActivelySwiping && abs(animatedIndex.targetValue - deckIndex.toFloat()) > 0.001f) {
            animatedIndex.animateTo(
                targetValue = deckIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 340f
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            val activeVoicesNow = currentVoices
            val hasUnsettledOrb = activeVoicesNow.any { voice ->
                val state = physicsMap[voice.id] ?: return@any false
                !state.isSettled(isSelected = voice.id == currentSelectedId)
            }
            val needsFrame = currentIsPlaying ||
                draggingVoiceId != null ||
                currentSelectedId != null ||
                hasUnsettledOrb ||
                trailActive

            if (!needsFrame) {
                lastNanos = 0L
                val lastWake = interactionWakeTick
                snapshotFlow {
                    currentIsPlaying ||
                        draggingVoiceId != null ||
                        currentSelectedId != null ||
                        interactionWakeTick != lastWake
                }.first { it }
                continue
            }

            withFrameNanos { nowNanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nowNanos

                val activeVoices = currentVoices
                val liveMeters = currentMetersProvider()
                activeIdsBuf.clear()
                for (i in activeVoices.indices) activeIdsBuf.add(activeVoices[i].id)
                // Smoothly decay physics (rms/fluidEnergy) of outgoing disc droplets instead of snapping them to 0!
                keepIdsBuf.clear()
                keepIdsBuf.addAll(activeIdsBuf)
                slotVoicesCache[currentDeckIndex - 1]?.forEach { keepIdsBuf.add(it.id) }
                slotVoicesCache[currentDeckIndex + 1]?.forEach { keepIdsBuf.add(it.id) }
                physicsMap.keys.retainAll(keepIdsBuf)
                localPositions.keys.retainAll(activeIdsBuf)
                physicsMap.forEach { (id, state) ->
                    if (id !in activeIdsBuf && !state.isSettled(isSelected = false)) {
                        state.step(dt, isPlaying = false, isMuted = true, isSelected = false, rms = 0f)
                    }
                }

                var anyLanded = false
                activeVoices.forEachIndexed { idx, voice ->
                    val state = physicsMap.getOrPut(voice.id) {
                        val isNewlyAddedOnSameDeck = (knownDeckForSpawn == currentDeckIndex) &&
                            knownVoiceIdsForDeck.isNotEmpty() &&
                            !knownVoiceIdsForDeck.contains(voice.id)
                        knownVoiceIdsForDeck.add(voice.id)
                        OrbPhysicsState(
                            phaseSeed = (voice.id.hashCode() and 0xFF) * 0.09f + idx * 1.7f,
                            initialSpawnScale = if (isNewlyAddedOnSameDeck) 0.06f else 1f
                        )
                    }
                    val rms = if (currentIsPlaying && !voice.muted) (liveMeters[voice.id] ?: 0f) else 0f
                    val isSel = voice.id == currentSelectedId
                    if (state.step(dt, currentIsPlaying, voice.muted, isSel, rms)) {
                        anyLanded = true
                    }

                    // Planar inertial glide after orb release
                    if (!state.isHeld && (abs(state.slideVelX) > 0.005f || abs(state.slideVelY) > 0.005f)) {
                        val basePos = localPositions[voice.id] ?: voice.position
                        var nx = basePos.clampedX + state.slideVelX * dt
                        var ny = basePos.clampedY + state.slideVelY * dt
                        val dist = hypot(nx, ny)
                        if (dist > 0.96f) {
                            val inv = 0.96f / dist
                            nx *= inv
                            ny *= inv
                            state.slideVelX *= -0.35f
                            state.slideVelY *= -0.35f
                        }
                        val nextPos = SpatialPosition(nx.coerceIn(-1f, 1f), ny.coerceIn(-1f, 1f))
                        localPositions[voice.id] = nextPos
                        currentOnMove(voice.id, nextPos)
                    } else if (!state.isHeld && voice.id != draggingVoiceId) {
                        val lp = localPositions[voice.id]
                        if (lp != null && hypot(voice.position.clampedX - lp.clampedX, voice.position.clampedY - lp.clampedY) < 0.004f) {
                            localPositions.remove(voice.id)
                        }
                    }
                }
                if (anyLanded) {
                    haptics.dragEnd()
                }

                if (currentIsPlaying && currentSurround) {
                    val deltaDeg = dt * 14f
                    val activeK = currentDeckIndex
                    val safeCnt = currentPresetCount.coerceAtLeast(1)
                    val curDeg = discSpinFor(activeK, safeCnt)
                    discSpinAngles[activeK] = (curDeg + deltaDeg) % 360f
                    if (discSpinAngles.size > 18) {
                        discSpinAngles.keys.retainAll { abs(it - activeK) <= 8 }
                    }

                    if (currentSpatial && activeVoices.isNotEmpty()) {
                        if (rotationSync.ownerDeckIndex != activeK) {
                            rotationSync.reset(activeK)
                        }
                        val commitSeq = currentRotationCommitSeq
                        if (rotationSync.flushedFromSeq >= 0L && commitSeq != rotationSync.flushedFromSeq) {
                            rotationSync.visualRad = (rotationSync.visualRad - rotationSync.flushedRad).coerceAtLeast(0f)
                            rotationSync.flushedRad = 0f
                            rotationSync.flushedFromSeq = -1L
                        }
                        rotationSync.visualRad += (deltaDeg * PI / 180.0).toFloat()
                        if (rotationSync.flushedFromSeq < 0L && rotationSync.visualRad >= 0.014f) {
                            rotationSync.flushedFromSeq = commitSeq
                            rotationSync.flushedRad = rotationSync.visualRad
                            currentOnRotate(rotationSync.flushedRad, draggingVoiceId)
                        }
                    } else if (rotationSync.visualRad != 0f) {
                        rotationSync.reset()
                    }
                } else if (rotationSync.visualRad != 0f) {
                    rotationSync.reset()
                }

                // Advance continuous 5-point liquid tail spine (stretches smoothly behind dragged/gliding orb, retracts flush when stopped)
                val trackedId = draggingVoiceId ?: trailVoiceId
                if (trackedId != null && canvasSize.width > 0 && canvasSize.height > 0) {
                    val trackedVoice = activeVoices.firstOrNull { it.id == trackedId }
                    if (trackedVoice != null) {
                        val cNow = Offset(canvasSize.width * 0.50f, canvasSize.height * 0.50f)
                        val rNow = (min(canvasSize.width, canvasSize.height) * 0.45f).coerceAtLeast(1f)
                        val vPos = localPositions[trackedId] ?: trackedVoice.position
                        val headPx = Offset(
                            x = cNow.x + vPos.clampedX * rNow * 0.88f,
                            y = cNow.y - vPos.clampedY * rNow * 0.88f
                        )
                        if (!trailActive || trailVoiceId != trackedId) {
                            for (k in 0 until 5) trailSpine[k] = headPx
                            trailVoiceId = trackedId
                            trailColor = Color(trackedVoice.effectiveAccentColorHex)
                            trailActive = true
                        }
                        trailSpine[0] = headPx
                        trailColor = Color(trackedVoice.effectiveAccentColorHex)
                        val baseRate = if (draggingVoiceId == trackedId) 27f else 22f
                        var maxSpan = 0f
                        for (k in 1 until 5) {
                            val rate = baseRate - k * 2.6f
                            val alpha = (1f - exp(-rate * dt)).coerceIn(0f, 1f)
                            val prev = trailSpine[k - 1]
                            val cur = trailSpine[k]
                            val nx = cur.x + (prev.x - cur.x) * alpha
                            val ny = cur.y + (prev.y - cur.y) * alpha
                            val dx = nx - prev.x
                            val dy = ny - prev.y
                            val segLen = hypot(dx, dy)
                            val maxSeg = (rNow * 0.082f).coerceIn(12f, 26f)
                            trailSpine[k] = if (segLen > maxSeg) {
                                Offset(prev.x + dx * (maxSeg / segLen), prev.y + dy * (maxSeg / segLen))
                            } else {
                                Offset(nx, ny)
                            }
                            maxSpan = maxOf(maxSpan, hypot(trailSpine[k].x - headPx.x, trailSpine[k].y - headPx.y))
                        }
                        // Smoothly fade & dissolve the trail as soon as it merges back into the droplet rim (never retracts to center!)
                        val refR = trailHeadRadius.coerceAtLeast(24f)
                        val rimCutoff = refR * 0.78f
                        val fullSpan = refR * 1.20f
                        val rawS = ((maxSpan - rimCutoff) / (fullSpan - rimCutoff)).coerceIn(0f, 1f)
                        trailStrength = rawS * rawS * (3f - 2f * rawS)
                        if (draggingVoiceId != trackedId && maxSpan <= rimCutoff) {
                            trailActive = false
                            trailVoiceId = null
                            trailStrength = 0f
                        }
                    } else {
                        trailActive = false
                        trailVoiceId = null
                    }
                }

                frameTick = nowNanos
            }
        }
    }

    val textMeasurer = rememberTextMeasurer()
    var opticalShaders by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ResonaOpticalShaderEngine.getIfReadyOrNull()
            } else {
                null
            }
        )
    }
    // Smooth reveal only if cold-start AGSL warm-up finishes after Frame 0 (starts at 1.0f when already prewarmed!)
    val shaderReadyReveal = remember {
        Animatable(
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || opticalShaders != null) 1f else 0f
        )
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && opticalShaders == null) {
            val engine = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ResonaOpticalShaderEngine().takeIf { it.isAvailable }
            }
            opticalShaders = engine
            shaderReadyReveal.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(durationMillis = 180)
            )
        } else if (shaderReadyReveal.value < 1f) {
            shaderReadyReveal.snapTo(1f)
        }
    }
    LaunchedEffect(voices, deckIndex) {
        if (knownDeckForSpawn != deckIndex) {
            knownDeckForSpawn = deckIndex
            knownVoiceIdsForDeck.clear()
            knownVoiceIdsForDeck.addAll(voices.map { it.id })
        } else {
            var addedNew = false
            voices.forEachIndexed { idx, voice ->
                if (!knownVoiceIdsForDeck.contains(voice.id)) {
                    knownVoiceIdsForDeck.add(voice.id)
                    physicsMap[voice.id] = OrbPhysicsState(
                        phaseSeed = (voice.id.hashCode() and 0xFF) * 0.09f + idx * 1.7f,
                        initialSpawnScale = 0.06f
                    )
                    addedNew = true
                }
            }
            if (addedNew) {
                interactionWakeTick += 1
            }
        }
    }
    val blobPath = remember { Path() }
    val blobPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val rimPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    val bridgePath = remember { Path() }
    val bridgePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }

    fun stageMetrics(size: IntSize): Pair<Offset, Float> {
        val center = Offset(size.width * 0.50f, size.height * 0.50f)
        val radius = (min(size.width, size.height) * 0.45f).coerceAtLeast(1f)
        return center to radius
    }

    fun positionToOffset(pos: SpatialPosition, center: Offset, radius: Float): Offset {
        return Offset(
            x = center.x + pos.clampedX * radius * 0.88f,
            y = center.y - pos.clampedY * radius * 0.88f
        )
    }

    fun offsetToPosition(offset: Offset, center: Offset, radius: Float): SpatialPosition {
        val usableR = radius * 0.88f
        var nx = (offset.x - center.x) / usableR
        var ny = -(offset.y - center.y) / usableR
        val dist = hypot(nx, ny)
        if (dist > 0.94f) {
            val scale = 0.94f / dist
            nx *= scale
            ny *= scale
        }
        return SpatialPosition(nx.coerceIn(-1f, 1f), ny.coerceIn(-1f, 1f))
    }

    fun findHitVoice(touch: Offset, size: IntSize): VoiceState? {
        val (center, radius) = stageMetrics(size)
        val hitRadiusPx = (radius * 0.28f).coerceIn(58f, 102f)
        return currentVoices.asReversed().firstOrNull { voice ->
            val pos = localPositions[voice.id] ?: voice.position
            val orbCenter = positionToOffset(pos, center, radius)
            hypot(touch.x - orbCenter.x, touch.y - orbCenter.y) <= hitRadiusPx
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .semantics { contentDescription = "半透彩胶唱盘，轻点声源球悬浮选中，拖动带惯性定位，左右滑动唱片无缝切换" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    val (center, radius) = stageMetrics(canvasSize)
                    val touchSlop = viewConfiguration.touchSlop
                    val pageStride = (canvasSize.width.toFloat() * 0.92f).coerceAtLeast(320f)

                    val hitVoice = findHitVoice(downPos, canvasSize)

                    if (hitVoice != null) {
                        // === ORB INTERACTION (Zero-Latency Frame-0 Response) ===
                        val orbPhys = physicsMap.getOrPut(hitVoice.id) {
                            OrbPhysicsState(phaseSeed = (hitVoice.id.hashCode() and 0xFF) * 0.09f)
                        }
                        val startVoicePos = localPositions[hitVoice.id] ?: hitVoice.position
                        val startOrbCenter = positionToOffset(startVoicePos, center, radius)
                        val grabOffset = startOrbCenter - downPos

                        haptics.pressDown()
                        orbPhys.onTouchDown()
                        interactionWakeTick += 1

                        var isDraggingOrb = false
                        var velNormX = 0f
                        var velNormY = 0f
                        var lastEventTime = down.uptimeMillis
                        var wasNearX = abs(startVoicePos.clampedX) < 0.04f
                        var wasNearY = abs(startVoicePos.clampedY) < 0.04f
                        var fusedCount = 0

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (isDraggingOrb) {
                                    orbPhys.onDrop(velNormX, velNormY)
                                    draggingVoiceId = null
                                } else {
                                    if (currentSelectedId == hitVoice.id) {
                                        orbPhys.onTapRelease()
                                        currentOnSelect(null)
                                    } else {
                                        orbPhys.onTapSelect()
                                        currentOnSelect(hitVoice.id)
                                    }
                                }
                                break
                            }

                            val totalDist = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                            if (!isDraggingOrb && totalDist > touchSlop) {
                                isDraggingOrb = true
                                draggingVoiceId = hitVoice.id
                                currentOnSelect(hitVoice.id)
                                orbPhys.onPickUp()
                                haptics.dragStart()
                            }

                            val delta = change.positionChange()
                            if (isDraggingOrb && (abs(delta.x) > 0.01f || abs(delta.y) > 0.01f)) {
                                change.consume()
                                val dtSec = ((change.uptimeMillis - lastEventTime).coerceAtLeast(4L)) / 1000f
                                lastEventTime = change.uptimeMillis

                                val targetOrbCenter = change.position + grabOffset
                                val newPos = offsetToPosition(targetOrbCenter, center, radius)
                                val prevPos = localPositions[hitVoice.id] ?: startVoicePos

                                val instVx = (newPos.clampedX - prevPos.clampedX) / dtSec
                                val instVy = (newPos.clampedY - prevPos.clampedY) / dtSec
                                velNormX = velNormX * 0.55f + instVx * 0.45f
                                velNormY = velNormY * 0.55f + instVy * 0.45f
                                orbPhys.dragVelX = velNormX
                                orbPhys.dragVelY = velNormY

                                localPositions[hitVoice.id] = newPos
                                currentOnMove(hitVoice.id, newPos)

                                val nearX = abs(newPos.clampedX) < 0.04f
                                val nearY = abs(newPos.clampedY) < 0.04f
                                if ((nearX && !wasNearX) || (nearY && !wasNearY)) {
                                    haptics.tick()
                                }
                                wasNearX = nearX
                                wasNearY = nearY

                                val nearPeers = currentVoices.count { peer ->
                                    if (peer.id == hitVoice.id) return@count false
                                    val peerPos = localPositions[peer.id] ?: peer.position
                                    hypot(peerPos.clampedX - newPos.clampedX, peerPos.clampedY - newPos.clampedY) < 0.48f
                                }
                                if (nearPeers > fusedCount) {
                                    haptics.metaballSnap()
                                }
                                fusedCount = nearPeers
                            }
                        }
                    } else {
                        // === CONTINUOUS VINYL DECK SWIPE (Zero-Flash Velocity-Preserving Spring) ===
                        var swiping = false
                        var swipeVelX = 0f
                        var lastTime = down.uptimeMillis
                        var crossedThreshold = false
                        val switchThreshold = (canvasSize.width * 0.20f).coerceAtLeast(90f)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val totalDx = change.position.x - downPos.x
                            val totalDy = change.position.y - downPos.y

                            if (!change.pressed) {
                                if (swiping) {
                                    val committedLeft = totalDx < -switchThreshold || (totalDx < -22f && swipeVelX < -480f)
                                    val committedRight = totalDx > switchThreshold || (totalDx > 22f && swipeVelX > 480f)

                                    val releaseIndex = dragBaseIndex - (liveDragX / pageStride)
                                    val releaseVelIndex = (-swipeVelX / pageStride).coerceIn(-6f, 6f)
                                    val baseDeck = currentDeckIndex

                                    val targetDeck = when {
                                        committedLeft -> {
                                            haptics.confirm()
                                            currentOnSkipNext()
                                            baseDeck + 1
                                        }
                                        committedRight -> {
                                            haptics.confirm()
                                            currentOnSkipPrevious()
                                            baseDeck - 1
                                        }
                                        else -> baseDeck
                                    }

                                    // Seamless C¹ handoff: snapTo(releaseIndex) BEFORE clearing isActivelySwiping
                                    settleJob?.cancel()
                                    settleJob = coroutineScope.launch {
                                        animatedIndex.snapTo(releaseIndex)
                                        isActivelySwiping = false
                                        liveDragX = 0f
                                        animatedIndex.animateTo(
                                            targetValue = targetDeck.toFloat(),
                                            initialVelocity = releaseVelIndex,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = 340f
                                            )
                                        )
                                    }
                                } else {
                                    if (currentSelectedId != null) {
                                        haptics.tick()
                                        currentOnSelect(null)
                                    }
                                }
                                break
                            }

                            if (!swiping && abs(totalDx) > touchSlop * 0.5f && abs(totalDx) > abs(totalDy) * 1.15f) {
                                settleJob?.cancel()
                                swiping = true
                                dragBaseIndex = animatedIndex.value
                                isActivelySwiping = true
                                haptics.pressDown()
                                coroutineScope.launch { animatedIndex.stop() }
                            }

                            if (swiping) {
                                change.consume()
                                val delta = change.positionChange()
                                val dtSec = ((change.uptimeMillis - lastTime).coerceAtLeast(4L)) / 1000f
                                lastTime = change.uptimeMillis
                                if (abs(delta.x) > 0.01f) {
                                    swipeVelX = swipeVelX * 0.55f + (delta.x / dtSec) * 0.45f
                                }

                                liveDragX = totalDx

                                val nowCrossed = abs(totalDx) > switchThreshold
                                if (nowCrossed && !crossedThreshold) {
                                    haptics.tick()
                                }
                                crossedThreshold = nowCrossed
                            }
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick

            val center = Offset(size.width * 0.50f, size.height * 0.50f)
            val radius = min(size.width, size.height) * 0.45f
            val pageStride = (size.width * 0.92f).coerceAtLeast(320f)
            val safeCount = presetCount.coerceAtLeast(1)

            // Continuous deck index: 100% identical before & after finger lift!
            val liveIndex = if (isActivelySwiping) {
                dragBaseIndex - (liveDragX / pageStride)
            } else {
                animatedIndex.value
            }

            if (rotationSync.ownerDeckIndex != deckIndex) {
                rotationSync.reset(deckIndex)
            }
            if (rotationSync.flushedFromSeq >= 0L && rotationCommitSeq != rotationSync.flushedFromSeq) {
                rotationSync.visualRad = (rotationSync.visualRad - rotationSync.flushedRad).coerceAtLeast(0f)
                rotationSync.flushedRad = 0f
                rotationSync.flushedFromSeq = -1L
            }
            val liveVisualRad = rotationSync.visualRad
            val activeShaders = opticalShaders
            val allow2dFallback = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ResonaOpticalShaderEngine.isPermanentlyUnavailable
            val densityPx = density
            val globalShaderReveal = shaderReadyReveal.value.coerceIn(0f, 1f)
            val isTransitioning = isActivelySwiping || abs(liveIndex - deckIndex.toFloat()) > 0.025f

            // Snapshot live active disc voices only during swipe/drag transitions (zero idle per-frame allocation)
            if (!isTransitioning && localPositions.isEmpty()) {
                if (slotVoicesCache[deckIndex] !== voices) {
                    slotVoicesCache[deckIndex] = voices
                }
            } else if (isTransitioning || localPositions.isNotEmpty()) {
                slotVoicesCache[deckIndex] = voices.map { v ->
                    val rawPos = localPositions[v.id] ?: v.position
                    if (v.id != draggingVoiceId && localPositions[v.id] == null && liveVisualRad != 0f) {
                        val cR = cos(liveVisualRad)
                        val sR = sin(liveVisualRad)
                        val rx = (rawPos.clampedX * cR + rawPos.clampedY * sR).coerceIn(-1f, 1f)
                        val ry = (-rawPos.clampedX * sR + rawPos.clampedY * cR).coerceIn(-1f, 1f)
                        v.copy(position = SpatialPosition(rx, ry))
                    } else if (rawPos != v.position) {
                        v.copy(position = rawPos)
                    } else {
                        v
                    }
                }
            }
            // Sync adjacent slots with pre-resolved presets ONLY when missing or preset IDs changed —
            // never overwrite an outgoing disc's rotated/edited live droplet positions after swipe settles!
            fun sameVoiceSet(a: List<VoiceState>?, b: List<VoiceState>): Boolean {
                if (a == null || a.size != b.size) return false
                for (i in a.indices) {
                    if (a[i].id != b[i].id) return false
                }
                return true
            }
            if (!isTransitioning) {
                if (!sameVoiceSet(slotVoicesCache[deckIndex - 1], previousVoices)) {
                    slotVoicesCache[deckIndex - 1] = previousVoices
                }
                if (!sameVoiceSet(slotVoicesCache[deckIndex + 1], nextVoices)) {
                    slotVoicesCache[deckIndex + 1] = nextVoices
                }
            } else {
                slotVoicesCache.putIfAbsent(deckIndex - 1, previousVoices)
                slotVoicesCache.putIfAbsent(deckIndex + 1, nextVoices)
            }

            var activeOrderedNodes: List<PhysicalOrbNode> = emptyList()
            var orbReveal = globalShaderReveal

            // Draw all visible vinyls AND their adhered droplets interleaved in back-to-front order (ascending k)
            // so front discs physically occlude rear discs' droplets, and incoming/outgoing discs never pop in or vanish!
            val minK = floor(liveIndex).toInt() - 2
            val maxK = ceil(liveIndex).toInt() + 1
            for (k in minK..maxK) {
                val slot = k - liveIndex
                if (slot < -2.05f || slot > 1.35f) continue
                val pose = computeVinylPose(slot, center, radius, size.width)
                val modIdx = ((k % safeCount) + safeCount) % safeCount
                val discPressing = tp.pressingForIndex(k)
                val discSpin = discSpinFor(k, safeCount)

                val bgDim = if (slot < -0.15f) {
                    ((-slot - 0.15f) * 0.24f).coerceIn(0f, 0.22f)
                } else {
                    0f
                }
                val code = "${discPressing.codePrefix}-${(modIdx + 1).toString().padStart(2, '0')}"
                val rSafe = pose.radius.coerceAtLeast(1f)
                val totalRot = discSpin + pose.rotationDeg
                drawTranslucentVinylDisc(
                    center = pose.center,
                    radius = rSafe,
                    pressing = discPressing,
                    tp = tp,
                    rotationDegrees = totalRot,
                    catalogueCode = code,
                    showLabelText = rSafe > 36.dp.toPx(),
                    labelMeasurer = textMeasurer,
                    drawCausticShadow = pose.drawShadow,
                    pressingVariant = modIdx,
                    dimOverlayAlpha = bgDim,
                    reusableLabelPath = reusableVinylLabelPath
                )

                val isActiveDisc = (k == deckIndex)
                val discVoices = when {
                    isActiveDisc -> voices
                    k == deckIndex - 1 -> slotVoicesCache[k] ?: previousVoices
                    k == deckIndex + 1 -> slotVoicesCache[k] ?: nextVoices
                    else -> slotVoicesCache[k].orEmpty()
                }
                if (discVoices.isEmpty()) continue

                val discReveal = (1f - bgDim * 0.45f) * globalShaderReveal
                if (discReveal <= 0.01f) continue
                val usableR = pose.radius * 0.88f
                val discScale = (pose.radius / radius.coerceAtLeast(1f)).coerceIn(0.35f, 1.25f)

                val discNodes = discVoices.mapIndexed { idx, voice ->
                    val phys = if (isActiveDisc) {
                        physicsMap.getOrPut(voice.id) {
                            OrbPhysicsState(phaseSeed = (voice.id.hashCode() and 0xFF) * 0.09f + idx * 1.7f)
                        }
                    } else {
                        physicsMap[voice.id]
                    }
                    val rawPos = if (isActiveDisc) (localPositions[voice.id] ?: voice.position) else voice.position
                    val renderX: Float
                    val renderY: Float
                    if (isActiveDisc && voice.id != draggingVoiceId && localPositions[voice.id] == null && liveVisualRad != 0f) {
                        val cR = cos(liveVisualRad)
                        val sR = sin(liveVisualRad)
                        renderX = rawPos.clampedX * cR + rawPos.clampedY * sR
                        renderY = -rawPos.clampedX * sR + rawPos.clampedY * cR
                    } else {
                        renderX = rawPos.clampedX
                        renderY = rawPos.clampedY
                    }
                    val posCenter = Offset(
                        x = pose.center.x + renderX * usableR,
                        y = pose.center.y - renderY * usableR
                    )
                    val rms = phys?.smoothRms ?: 0f
                    val impactSpread = if (phys != null) (1f + phys.radialSquash * 0.50f).coerceIn(0.93f, 1.10f) else 1f
                    val spawnScale = phys?.spawnScale ?: 1f
                    val baseR = ((15f + voice.gain * 9.5f + rms * 1.8f).dp.toPx() * impactSpread * discScale * spawnScale)
                        .coerceAtLeast(2.dp.toPx())
                    val accent = Color(voice.effectiveAccentColorHex)
                    val liquidTint = if (voice.muted) {
                        Color.White.copy(alpha = 0.42f)
                    } else {
                        lerp(Color.White, accent, if (tp.isDark) 0.34f else 0.28f)
                    }
                    val vx = if (phys != null) (if (voice.id == draggingVoiceId) phys.dragVelX else phys.slideVelX) else 0f
                    val vy = if (phys != null) (if (voice.id == draggingVoiceId) phys.dragVelY else phys.slideVelY) else 0f
                    val seed = phys?.phaseSeed ?: ((voice.id.hashCode() and 0xFF) * 0.09f + idx * 1.7f)

                    PhysicalOrbNode(
                        voice = voice,
                        center = posCenter,
                        baseRadius = baseR,
                        zHeight = phys?.zHeight ?: 0f,
                        radialSquash = phys?.radialSquash ?: 0f,
                        fluidEnergy = phys?.fluidEnergy ?: 0f,
                        fluidTime = phys?.fluidTime ?: seed,
                        landingRipple = phys?.landingRipple ?: 1f,
                        landingRippleStrength = phys?.landingRippleStrength ?: 0f,
                        velX = vx,
                        velY = vy,
                        rms = rms,
                        liquidTint = liquidTint,
                        accentColor = accent,
                        isSelected = isActiveDisc && voice.id == selectedVoiceId,
                        isDragging = isActiveDisc && voice.id == draggingVoiceId,
                        phaseSeed = seed
                    )
                }

                // 1. Brief capillary touchdown ripple only on active disc
                if (isActiveDisc) {
                    discNodes.forEach { node ->
                        if (node.landingRipple < 0.99f) {
                            val rp = node.landingRipple
                            val rippleR = node.baseRadius * (1.00f + rp * 1.15f)
                            val fade = (1f - rp) * (1f - rp) * 0.38f * node.landingRippleStrength * discReveal
                            drawCircle(
                                color = Color.White.copy(alpha = fade),
                                radius = rippleR,
                                center = node.center,
                                style = Stroke(width = (1.1f * (1f - rp * 0.55f)).dp.toPx())
                            )
                        }
                    }
                }

                val discOrderedNodes = discNodes.sortedBy { it.zHeight }
                if (isActiveDisc) {
                    activeOrderedNodes = discOrderedNodes
                    orbReveal = discReveal
                }
                val stageFluidTime = discOrderedNodes.firstOrNull()?.fluidTime ?: 0f

                // 2 & 3. GPU 3D SDF Metaball Refractive Colored Liquid Gel (API 33+) with 2D fallback
                val drewGpuLiquid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activeShaders != null && discOrderedNodes.isNotEmpty()) {
                    var ok = false
                    drawIntoCanvas { canvas ->
                        ok = activeShaders.drawLiquidDroplets(
                            canvas = canvas.nativeCanvas,
                            width = size.width,
                            height = size.height,
                            density = densityPx,
                            discCenter = pose.center,
                            discRadius = rSafe,
                            discRotationDeg = totalRot,
                            discTint = discPressing.tint,
                            discDeep = discPressing.deep,
                            canvasColor = tp.canvas,
                            paperColor = tp.paper,
                            isDark = tp.isDark,
                            fluidTime = stageFluidTime,
                            orbReveal = discReveal,
                            nodes = discOrderedNodes,
                            trail = if (isActiveDisc && trailActive) {
                                val headNode = discOrderedNodes.firstOrNull { it.voice.id == trailVoiceId }
                                val headR = headNode?.baseRadius ?: trailHeadRadius.coerceAtLeast(18.dp.toPx())
                                trailHeadRadius = headR
                                trailPointsBuf.clear()
                                for (pIdx in 0 until 5) {
                                    trailPointsBuf.add(if (pIdx == 0 && headNode != null) headNode.center else trailSpine[pIdx])
                                }
                                ContinuousLiquidTrail(
                                    points = trailPointsBuf,
                                    headRadiusPx = headR,
                                    color = trailColor,
                                    active = trailStrength > 0.005f,
                                    strength = trailStrength
                                )
                            } else {
                                null
                            },
                            slotIndex = k
                        )
                    }
                    ok
                } else {
                    false
                }

                if (!drewGpuLiquid && allow2dFallback) {
                    if (isActiveDisc && trailActive && trailStrength > 0.005f) {
                        val tapers = floatArrayOf(0.86f, 0.72f, 0.60f, 0.50f, 0.44f)
                        val headR = trailHeadRadius.coerceAtLeast(16.dp.toPx())
                        for (tIdx in 0 until 4) {
                            val a = trailSpine[tIdx]
                            val b = trailSpine[tIdx + 1]
                            val w = headR * (tapers[tIdx] + tapers[tIdx + 1])
                            drawLine(
                                color = trailColor.copy(alpha = (0.42f - tIdx * 0.06f) * trailStrength * discReveal),
                                start = a,
                                end = b,
                                strokeWidth = w,
                                cap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }
                    }
                    for (i in 0 until discNodes.size) {
                        for (j in i + 1 until discNodes.size) {
                            val a = discNodes[i]
                            val b = discNodes[j]
                            val d = hypot(b.center.x - a.center.x, b.center.y - a.center.y)
                            val maxDist = (a.baseRadius + b.baseRadius) * 2.55f
                            if (d < maxDist && d > abs(a.baseRadius - b.baseRadius) + 2f) {
                                drawIntoCanvas { canvas ->
                                    drawMetaballBridge(
                                        nativeCanvas = canvas.nativeCanvas,
                                        a = a,
                                        b = b,
                                        path = bridgePath,
                                        fillPaint = bridgePaint,
                                        rimPaint = rimPaint,
                                        rimWidthPx = 1.0.dp.toPx(),
                                        reveal = discReveal
                                    )
                                }
                            }
                        }
                    }
                    discOrderedNodes.forEach { node ->
                        drawIntoCanvas { canvas ->
                            drawLiquidDroplet(
                                nc = canvas.nativeCanvas,
                                path = blobPath,
                                fillPaint = blobPaint,
                                rimPaint = rimPaint,
                                node = node,
                                orbReveal = discReveal,
                                density = densityPx
                            )
                        }
                    }
                }
            }

            val orderedNodes = activeOrderedNodes

            // 4. Floating micro-label pill when a liquid droplet is selected or dragged
            orderedNodes.firstOrNull { it.isDragging || it.isSelected }?.let { activeNode ->
                val labelText = activeNode.voice.displayLabel
                val labelStyle = TextStyle(
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    color = tp.ink,
                    letterSpacing = 0.4.sp
                )
                val layout = textMeasurer.measure(labelText, labelStyle)
                val padH = 9.dp.toPx()
                val padV = 4.dp.toPx()
                val pillW = layout.size.width + padH * 2f
                val pillH = layout.size.height + padV * 2f
                val pillLeft = (activeNode.center.x - pillW * 0.5f)
                    .coerceIn(12.dp.toPx(), (size.width - pillW - 12.dp.toPx()).coerceAtLeast(12.dp.toPx()))
                val pillTop = (activeNode.center.y - activeNode.baseRadius - pillH - 12.dp.toPx())
                    .coerceAtLeast(8.dp.toPx())

                drawRoundRect(
                    color = tp.paper.copy(alpha = 0.90f * orbReveal),
                    topLeft = Offset(pillLeft, pillTop),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f)
                )
                drawRoundRect(
                    color = tp.hairline.copy(alpha = 0.85f * orbReveal),
                    topLeft = Offset(pillLeft, pillTop),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH * 0.5f, pillH * 0.5f),
                    style = Stroke(width = 0.7.dp.toPx())
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(pillLeft + padH, pillTop + padV)
                )
            }
        }
    }
}

private fun buildLiquidContourPath(
    path: Path,
    cx: Float,
    cy: Float,
    rBase: Float,
    node: PhysicalOrbNode,
    morphScale: Float = 1f
) {
    val t = node.fluidTime
    val seed = node.phaseSeed
    val baseMorph = (0.045f + node.fluidEnergy * 0.068f + node.zHeight.coerceAtLeast(0f) * 0.025f) * morphScale

    // Area-preserving velocity stretch (liquid teardrop inertia during drag/glide)
    val speed = hypot(node.velX, node.velY).coerceIn(0f, 3.0f)
    val stretchAmount = (speed * 0.075f).coerceIn(0f, 0.22f)
    val velAngle = if (speed > 0.05f) atan2(-node.velY, node.velX) else 0f

    val count = 24
    val step = (2.0 * PI / count).toFloat()
    val xs = FloatArray(count)
    val ys = FloatArray(count)

    for (i in 0 until count) {
        val theta = i * step
        val organicWave = 1f + baseMorph * (
            0.50f * sin(2f * theta + t * 1.25f + seed) +
                0.32f * cos(3f * theta - t * 0.88f + seed * 1.37f) +
                0.18f * sin(4f * theta + t * 1.62f - seed * 0.73f)
            )
        // Elongate along motion direction, narrow slightly perpendicular
        val dirStretch = if (stretchAmount > 0.002f) {
            val rel = theta - velAngle
            val cos2 = cos(2f * rel)
            1f + stretchAmount * cos2
        } else {
            1f
        }
        val r = rBase * organicWave * dirStretch
        xs[i] = cx + cos(theta) * r
        ys[i] = cy + sin(theta) * r
    }

    path.reset()
    val startMidX = (xs[count - 1] + xs[0]) * 0.5f
    val startMidY = (ys[count - 1] + ys[0]) * 0.5f
    path.moveTo(startMidX, startMidY)
    for (i in 0 until count) {
        val next = (i + 1) % count
        val midX = (xs[i] + xs[next]) * 0.5f
        val midY = (ys[i] + ys[next]) * 0.5f
        path.quadTo(xs[i], ys[i], midX, midY)
    }
    path.close()
}

private fun drawLiquidDroplet(
    nc: android.graphics.Canvas,
    path: Path,
    fillPaint: Paint,
    rimPaint: Paint,
    node: PhysicalOrbNode,
    orbReveal: Float,
    density: Float
) {
    val cx = node.center.x
    val cy = node.center.y
    val r = node.baseRadius
    val lift = node.zHeight.coerceIn(0f, 1.40f)
    val mutedFactor = if (node.voice.muted) 0.42f else 1f
    val reveal = orbReveal * mutedFactor

    // 1. Zero-gap attached wetting shadow + refracted caustic spot on hard vinyl
    val shadowDx = (0.9f + lift * 3.8f) * density
    val shadowDy = (1.2f + lift * 5.2f) * density
    val shadowR = r * (1.03f + lift * 0.22f)
    fillPaint.shader = RadialGradient(
        cx + shadowDx,
        cy + shadowDy,
        shadowR.coerceAtLeast(1f),
        intArrayOf(
            Color.Black.copy(alpha = (0.34f - lift * 0.06f).coerceIn(0.14f, 0.36f) * reveal).toArgb(),
            Color.Black.copy(alpha = 0.14f * reveal).toArgb(),
            Color.Transparent.toArgb()
        ),
        floatArrayOf(0f, 0.65f, 1f),
        Shader.TileMode.CLAMP
    )
    nc.drawCircle(cx + shadowDx, cy + shadowDy, shadowR, fillPaint)

    // Transmitted caustic bright spot inside the lower-right shadow (light refracted through liquid)
    if (!node.voice.muted) {
        val causticX = cx + r * 0.34f + shadowDx * 0.45f
        val causticY = cy + r * 0.36f + shadowDy * 0.45f
        val causticR = r * 0.58f
        fillPaint.shader = RadialGradient(
            causticX,
            causticY,
            causticR.coerceAtLeast(1f),
            intArrayOf(
                node.liquidTint.copy(alpha = 0.42f * orbReveal).toArgb(),
                node.accentColor.copy(alpha = 0.16f * orbReveal).toArgb(),
                Color.Transparent.toArgb()
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        nc.drawCircle(causticX, causticY, causticR, fillPaint)
    }

    // 2. Build taut organic liquid silhouette path
    buildLiquidContourPath(path, cx, cy, r, node)

    // 3. Refractive liquid volume fill clipped cleanly inside surface-tension contour
    nc.save()
    nc.clipPath(path)

    // Translucent clear-body gradient: clearer center so vinyl grooves subtly refract through,
    // luminous lower-right refracted belly, slightly denser Fresnel rim
    val bellyX = cx + r * 0.28f
    val bellyY = cy + r * 0.30f
    fillPaint.shader = RadialGradient(
        bellyX,
        bellyY,
        (r * 1.48f).coerceAtLeast(1f),
        intArrayOf(
            node.liquidTint.copy(alpha = 0.86f * reveal).toArgb(),
            node.liquidTint.copy(alpha = 0.38f * reveal).toArgb(),
            node.accentColor.copy(alpha = 0.58f * reveal).toArgb(),
            Color.White.copy(alpha = 0.72f * reveal).toArgb()
        ),
        floatArrayOf(0f, 0.46f, 0.82f, 1f),
        Shader.TileMode.CLAMP
    )
    nc.drawPath(path, fillPaint)

    // Subtle internal warm/cool refracted crescent opposite top-left light source
    if (!node.voice.muted) {
        val innerX = cx + r * 0.30f
        val innerY = cy + r * 0.34f
        fillPaint.shader = RadialGradient(
            innerX,
            innerY,
            (r * 0.72f).coerceAtLeast(1f),
            intArrayOf(
                Color.White.copy(alpha = 0.52f * orbReveal).toArgb(),
                node.liquidTint.copy(alpha = 0.22f * orbReveal).toArgb(),
                Color.Transparent.toArgb()
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        nc.drawCircle(innerX, innerY, r * 0.72f, fillPaint)
    }

    // Wet glossy specular crescent near top-left (wobbles gently with fluidTime!)
    val wobbleX = sin(node.fluidTime * 1.3f + node.phaseSeed) * r * 0.04f
    val wobbleY = cos(node.fluidTime * 1.1f + node.phaseSeed) * r * 0.03f
    val specX = cx - r * 0.30f + wobbleX
    val specY = cy - r * 0.31f + wobbleY
    val specAlpha = if (node.voice.muted) 0.36f * orbReveal else 0.90f * orbReveal

    nc.save()
    nc.translate(specX, specY)
    nc.rotate(-36f)
    fillPaint.shader = RadialGradient(
        0f,
        0f,
        (r * 0.42f).coerceAtLeast(1f),
        intArrayOf(
            Color.White.copy(alpha = specAlpha).toArgb(),
            Color.White.copy(alpha = specAlpha * 0.48f).toArgb(),
            Color.Transparent.toArgb()
        ),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    nc.drawOval(-r * 0.36f, -r * 0.17f, r * 0.36f, r * 0.17f, fillPaint)
    nc.restore()

    // Secondary crisp pinpoint wet reflection
    if (!node.voice.muted) {
        fillPaint.shader = null
        fillPaint.color = Color.White.copy(alpha = 0.78f * orbReveal).toArgb()
        nc.drawCircle(cx - r * 0.44f + wobbleX * 0.6f, cy - r * 0.05f + wobbleY * 0.6f, r * 0.095f, fillPaint)
    }

    nc.restore()

    // 4. Wetting meniscus contact rim (dark lower-right anchor, delicate upper-left lit edge)
    rimPaint.strokeWidth = (if (node.isSelected || node.isDragging) 1.25f else 0.95f) * density
    rimPaint.shader = LinearGradient(
        cx - r, cy - r, cx + r, cy + r,
        intArrayOf(
            Color.White.copy(alpha = 0.45f * reveal).toArgb(),
            Color.Black.copy(alpha = 0.18f * reveal).toArgb(),
            Color.Black.copy(alpha = 0.42f * reveal).toArgb()
        ),
        floatArrayOf(0f, 0.52f, 1f),
        Shader.TileMode.CLAMP
    )
    nc.drawPath(path, rimPaint)
}

private fun drawMetaballBridge(
    nativeCanvas: android.graphics.Canvas,
    a: PhysicalOrbNode,
    b: PhysicalOrbNode,
    path: Path,
    fillPaint: Paint,
    rimPaint: Paint,
    rimWidthPx: Float,
    reveal: Float
) {
    val c1 = a.center
    val c2 = b.center
    val r1 = a.baseRadius * 0.94f
    val r2 = b.baseRadius * 0.94f

    val d = hypot(c2.x - c1.x, c2.y - c1.y)
    val maxDist = (r1 + r2) * 2.55f
    if (d >= maxDist || d <= abs(r1 - r2) + 2f) return

    val proximity = (1f - (d / maxDist)).coerceIn(0f, 1f)
    val spreadFactor = 0.52f

    val u1: Float
    val u2: Float
    if (d < r1 + r2) {
        val cosU1 = ((r1 * r1 + d * d - r2 * r2) / (2f * r1 * d)).coerceIn(-1f, 1f)
        val cosU2 = ((r2 * r2 + d * d - r1 * r1) / (2f * r2 * d)).coerceIn(-1f, 1f)
        u1 = acos(cosU1)
        u2 = acos(cosU2)
    } else {
        u1 = 0f
        u2 = 0f
    }

    val angleBetween = atan2(c2.y - c1.y, c2.x - c1.x)
    val maxSpread = acos(((r1 - r2) / d).coerceIn(-1f, 1f))

    val angle1 = angleBetween + u1 + (maxSpread - u1) * spreadFactor
    val angle2 = angleBetween - u1 - (maxSpread - u1) * spreadFactor
    val angle3 = angleBetween + PI.toFloat() - u2 - (PI.toFloat() - u2 - maxSpread) * spreadFactor
    val angle4 = angleBetween - PI.toFloat() + u2 + (PI.toFloat() - u2 - maxSpread) * spreadFactor

    val p1x = c1.x + cos(angle1) * r1
    val p1y = c1.y + sin(angle1) * r1
    val p2x = c1.x + cos(angle2) * r1
    val p2y = c1.y + sin(angle2) * r1
    val p3x = c2.x + cos(angle3) * r2
    val p3y = c2.y + sin(angle3) * r2
    val p4x = c2.x + cos(angle4) * r2
    val p4y = c2.y + sin(angle4) * r2

    val totalRadius = r1 + r2
    val handleScale = min(spreadFactor * 2.4f, hypot(p1x - p3x, p1y - p3y) / totalRadius)
    val d2 = handleScale * min(1f, (d * 2f) / totalRadius)

    val h1 = r1 * d2
    val h2 = r2 * d2

    val halfPi = (PI * 0.5).toFloat()
    val c13x = p1x + cos(angle1 - halfPi) * h1
    val c13y = p1y + sin(angle1 - halfPi) * h1
    val c31x = p3x + cos(angle3 + halfPi) * h2
    val c31y = p3y + sin(angle3 + halfPi) * h2

    val c42x = p4x + cos(angle4 - halfPi) * h2
    val c42y = p4y + sin(angle4 - halfPi) * h2
    val c24x = p2x + cos(angle2 + halfPi) * h1
    val c24y = p2y + sin(angle2 + halfPi) * h1

    path.reset()
    path.moveTo(p1x, p1y)
    path.cubicTo(c13x, c13y, c31x, c31y, p3x, p3y)
    path.lineTo(p4x, p4y)
    path.cubicTo(c42x, c42y, c24x, c24y, p2x, p2y)
    path.close()

    val baseAlpha = (proximity * proximity * 0.56f * reveal).coerceIn(0.05f, 0.58f)
    fillPaint.shader = LinearGradient(
        c1.x, c1.y, c2.x, c2.y,
        a.liquidTint.copy(alpha = baseAlpha).toArgb(),
        b.liquidTint.copy(alpha = baseAlpha).toArgb(),
        Shader.TileMode.CLAMP
    )
    nativeCanvas.drawPath(path, fillPaint)

    // Wet specular meniscus highlight along the fused liquid neck
    rimPaint.strokeWidth = rimWidthPx
    rimPaint.shader = null
    rimPaint.color = Color.White.copy(alpha = (proximity * proximity * 0.55f * reveal).coerceIn(0f, 0.55f)).toArgb()
    nativeCanvas.drawPath(path, rimPaint)
}
