package com.resona.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.VinylPressingTint
import com.resona.app.ui.theme.pressingForAccent
import com.resona.dsp.model.CustomSynthParams
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin

data class WorkshopLaunchRequest(
    val existingCustomSoundId: String? = null,
    val editTargetVoiceId: String? = null,
    val initialName: String = CustomSynthParams.STARTER_TEMPLATES.first().name,
    val initialAccentHex: Long = CustomSynthParams.STARTER_TEMPLATES.first().accentHex,
    val initialParams: Map<String, Float> = CustomSynthParams.STARTER_TEMPLATES.first().params
)

/**
 * Resona v4.0 — 5-Block Modular Real-Time DSP Sound Workshop (声音工坊).
 * Warm Tinted Pressing studio panel with live 48kHz audition, 5 starter templates,
 * random inspiration, 3 segmented tabs (发声 / 动态 / 空间), custom name & droplet color.
 */
@Composable
fun SoundWorkshopSheetContent(
    request: WorkshopLaunchRequest,
    isPlaying: Boolean,
    previewMeterLevel: Float,
    onStartAudition: (name: String, accentHex: Long, params: Map<String, Float>) -> Unit,
    onUpdateAudition: (name: String, accentHex: Long, params: Map<String, Float>) -> Unit,
    onToggleAuditionPlay: (name: String, accentHex: Long, params: Map<String, Float>) -> Unit,
    onStopAudition: () -> Unit,
    onSave: (
        existingId: String?,
        name: String,
        accentHex: Long,
        params: Map<String, Float>,
        alsoAddToStage: Boolean,
        editTargetVoiceId: String?
    ) -> Unit
) {
    val tp = LocalTintedPressing.current
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.86f).dp

    var soundName by remember(request) { mutableStateOf(request.initialName) }
    var accentHex by remember(request) { mutableLongStateOf(request.initialAccentHex) }
    var params by remember(request) { mutableStateOf(CustomSynthParams.defaults() + request.initialParams) }
    var activeTab by remember { mutableIntStateOf(0) } // 0: 发声, 1: 动态, 2: 空间
    var savedAndClosing by remember { mutableStateOf(false) }

    val pressing = tp.pressingForAccent(accentHex)
    val accentColor = Color(accentHex)

    // Auto-start live 48kHz audition when entering the Workshop
    LaunchedEffect(request) {
        onStartAudition(soundName, accentHex, params)
    }

    // Restore original stage audio if dismissed without saving
    DisposableEffect(Unit) {
        onDispose {
            if (!savedAndClosing) {
                onStopAudition()
            }
        }
    }

    fun updateParam(key: String, value: Float) {
        val next = params.toMutableMap().apply { put(key, value) }
        params = next
        onUpdateAudition(soundName, accentHex, next)
    }

    fun p(key: String, fallback: Float = 0f): Float = params[key] ?: fallback

    val infiniteTransition = rememberInfiniteTransition(label = "workshopWave")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "workshopPhase"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight)
            .padding(horizontal = 22.dp)
    ) {
        // 1. Header: Title + Randomize + Live Audition Play/Pause
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (request.existingCustomSoundId != null || request.editTargetVoiceId != null) {
                        "声音工坊 · 编辑"
                    } else {
                        "声音工坊"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = tp.ink
                )
                Text(
                    text = "5 模块实时合成 · 拖动即听见变化",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = tp.secondary
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpringScaleClickable(
                    onClick = {
                        val (randAccent, randParams) = CustomSynthParams.randomize()
                        accentHex = randAccent
                        params = randParams
                        if (request.existingCustomSoundId == null && request.editTargetVoiceId == null) {
                            val prefix = listOf("微光", "潮汐", "幽谷", "晚风", "星尘", "苔原", "暮霭").random()
                            val suffix = listOf("共振", "回响", "低吟", "声景", "细语", "脉动").random()
                            soundName = "$prefix$suffix"
                        }
                        onStartAudition(soundName, randAccent, randParams)
                    },
                    confirmHaptic = true,
                    shape = RoundedCornerShape(9999.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(tp.paper)
                            .border(0.6.dp, tp.hairline, RoundedCornerShape(9999.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "随机灵感",
                            tint = pressing.deep,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "随机灵感",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = tp.ink
                        )
                    }
                }

                SpringScaleClickable(
                    onClick = { onToggleAuditionPlay(soundName, accentHex, params) },
                    confirmHaptic = true,
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(tp.ink),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "暂停试听" else "开始试听",
                            tint = tp.paper,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 2. Live Audition Preview Card (Droplet + Procedural Waveform + Name + 8-Color Palette)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(tp.paper)
                .border(0.6.dp, tp.hairline, RoundedCornerShape(18.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live pulsing liquid droplet preview
                Box(
                    modifier = Modifier.size(46.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(46.dp)) {
                        val pulse = if (isPlaying) 1f + sin(animPhase * 2f) * 0.06f + previewMeterLevel * 0.14f else 1f
                        val r = (size.minDimension * 0.39f * pulse).coerceAtMost(size.minDimension * 0.48f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.72f),
                                    accentColor.copy(alpha = 0.85f),
                                    accentColor
                                ),
                                center = Offset(center.x - r * 0.28f, center.y - r * 0.28f),
                                radius = r * 1.35f
                            ),
                            radius = r,
                            center = center
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = r * 0.22f,
                            center = Offset(center.x - r * 0.30f, center.y - r * 0.30f)
                        )
                    }
                }

                // Name input + Live waveform oscilloscope strip
                Column(modifier = Modifier.weight(1f)) {
                    TintedInputField(
                        value = soundName,
                        onValueChange = { if (it.length <= 12) soundName = it },
                        placeholder = "为这个音源起个名字（≤12字）",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Real-time procedural waveform preview reflecting primaryWave, cutoff, LFO, scatter
            val primaryWaveIdx = p(CustomSynthParams.PRIMARY_WAVE, 1f).roundToInt()
            val cutoffNorm = (ln(p(CustomSynthParams.CUTOFF_HZ, 1400f).coerceIn(80f, 9000f) / 80f) / ln(9000f / 80f)).coerceIn(0f, 1f)
            val lfoDepth = p(CustomSynthParams.AMP_LFO_DEPTH, 0.28f)
            val scatter = p(CustomSynthParams.SCATTER_DENSITY, 0f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tp.canvas.copy(alpha = 0.65f))
            ) {
                val midY = size.height * 0.5f
                val path = Path()
                val steps = 64
                val ampScale = size.height * (0.28f + previewMeterLevel * 0.22f) * (if (isPlaying) 1f else 0.45f)
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = t * size.width
                    val env = 1f - lfoDepth * 0.55f * (0.5f + 0.5f * sin(t * 2f * PI.toFloat() + animPhase))
                    val carrier = when (primaryWaveIdx) {
                        0, 1, 2 -> {
                            val freq = 3.5f + cutoffNorm * 14f
                            sin(t * freq * PI.toFloat() + animPhase * 2f) * 0.55f +
                                sin(t * (freq * 2.3f) * PI.toFloat() - animPhase * 3f) * (0.25f + cutoffNorm * 0.2f)
                        }
                        3 -> sin(t * 6f * PI.toFloat() + animPhase * 2f)
                        4 -> {
                            val v = (t * 4f + animPhase / (2f * PI.toFloat())) % 1f
                            1f - 4f * kotlin.math.abs(v - 0.5f)
                        }
                        else -> {
                            val s = sin(t * 5f * PI.toFloat() + animPhase * 2f)
                            kotlin.math.tanh((s * 2.4).toDouble()).toFloat()
                        }
                    }
                    val y = midY - carrier * env * ampScale
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = accentColor.copy(alpha = if (isPlaying) 0.9f else 0.5f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                if (scatter > 0.05f) {
                    val dotCount = (scatter * 7f).roundToInt().coerceAtLeast(1)
                    for (d in 0 until dotCount) {
                        val frac = ((d * 0.173f + animPhase * 0.08f) % 1f)
                        val dx = frac * size.width
                        val dy = midY + sin(d * 2.7f + animPhase) * size.height * 0.26f
                        drawCircle(
                            color = accentColor.copy(alpha = 0.7f),
                            radius = 2.2.dp.toPx(),
                            center = Offset(dx, dy)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 8-color droplet accent palette
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CustomSynthParams.ACCENT_PALETTE.forEach { hex ->
                    val selected = accentHex == hex
                    SpringScaleClickable(
                        onClick = {
                            accentHex = hex
                            onUpdateAudition(soundName, hex, params)
                        },
                        shape = CircleShape,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (selected) 2.2.dp else 0.6.dp,
                                    color = if (selected) tp.ink else Color.White.copy(alpha = 0.45f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "已选颜色",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 3. Starter Templates Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CustomSynthParams.STARTER_TEMPLATES.forEach { tpl ->
                val isCurrentTemplate = soundName == tpl.name
                SpringScaleClickable(
                    onClick = {
                        params = CustomSynthParams.defaults() + tpl.params
                        accentHex = tpl.accentHex
                        if (request.existingCustomSoundId == null && request.editTargetVoiceId == null) {
                            soundName = tpl.name
                        }
                        onStartAudition(soundName, accentHex, params)
                    },
                    shape = RoundedCornerShape(9999.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(if (isCurrentTemplate) tp.ink else tp.paper)
                            .border(
                                width = if (isCurrentTemplate) 0.dp else 0.6.dp,
                                color = if (isCurrentTemplate) Color.Transparent else tp.hairline,
                                shape = RoundedCornerShape(9999.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(tpl.accentHex))
                        )
                        Text(
                            text = tpl.name,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (isCurrentTemplate) tp.paper else tp.ink
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4. 3-Tab Segmented Control (发声 / 动态 / 空间)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(tp.paper)
                .border(0.6.dp, tp.hairline, RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("发声", "动态", "空间").forEachIndexed { idx, label ->
                val selected = activeTab == idx
                SpringScaleClickable(
                    onClick = { activeTab = idx },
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

        Spacer(modifier = Modifier.height(10.dp))

        // 5. Scrollable Modular Parameters Body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        ) {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                label = "workshopTabContent"
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (tab) {
                        0 -> {
                            // === Tab 0: 发声 (Block 1: Dual Source + Block 2: Filter & Formant) ===
                            WorkshopSectionHeader("双层发声体")
                            val primaryWave = p(CustomSynthParams.PRIMARY_WAVE, 1f).roundToInt().coerceIn(0, 5)
                            val secondaryWave = p(CustomSynthParams.SECONDARY_WAVE, 3f).roundToInt().coerceIn(0, 5)
                            val secondaryMix = p(CustomSynthParams.SECONDARY_MIX, 0.25f)
                            val isTonalActive = primaryWave >= 3 || (secondaryWave >= 3 && secondaryMix > 0.02f)

                            WorkshopChipRow(
                                label = "主层波形",
                                options = CustomSynthParams.WAVE_LABELS,
                                selectedIndex = primaryWave,
                                onSelect = { updateParam(CustomSynthParams.PRIMARY_WAVE, it.toFloat()) }
                            )
                            WorkshopChipRow(
                                label = "副层波形",
                                options = CustomSynthParams.WAVE_LABELS,
                                selectedIndex = secondaryWave,
                                onSelect = { updateParam(CustomSynthParams.SECONDARY_WAVE, it.toFloat()) }
                            )
                            WorkshopParamSlider(
                                label = "副层混合",
                                value = secondaryMix,
                                min = 0f,
                                max = 1f,
                                displayValue = "${(secondaryMix * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.SECONDARY_MIX, it) }
                            )

                            if (isTonalActive) {
                                val baseFreq = p(CustomSynthParams.BASE_FREQ_HZ, 174f).coerceIn(55f, 660f)
                                WorkshopLogParamSlider(
                                    label = "音调基频",
                                    value = baseFreq,
                                    min = 55f,
                                    max = 660f,
                                    displayValue = "${baseFreq.roundToInt()} Hz",
                                    pressing = pressing,
                                    onValueChange = { updateParam(CustomSynthParams.BASE_FREQ_HZ, it) }
                                )
                                val semi = p(CustomSynthParams.SECONDARY_SEMITONES, 7f).coerceIn(-24f, 24f)
                                val semiRounded = semi.roundToInt()
                                WorkshopParamSlider(
                                    label = "副层音程偏移",
                                    value = semi,
                                    min = -24f,
                                    max = 24f,
                                    displayValue = if (semiRounded > 0) "+$semiRounded 半音" else "$semiRounded 半音",
                                    pressing = pressing,
                                    onValueChange = { updateParam(CustomSynthParams.SECONDARY_SEMITONES, it.roundToInt().toFloat()) }
                                )
                                val detune = p(CustomSynthParams.DETUNE_CENTS, 8f).coerceIn(0f, 35f)
                                WorkshopParamSlider(
                                    label = "微失谐厚度",
                                    value = detune,
                                    min = 0f,
                                    max = 35f,
                                    displayValue = "${detune.roundToInt()} ct",
                                    pressing = pressing,
                                    onValueChange = { updateParam(CustomSynthParams.DETUNE_CENTS, it) }
                                )
                            }

                            TintedHairline()
                            WorkshopSectionHeader("滤波与共振腔")
                            val filterMode = p(CustomSynthParams.FILTER_MODE, 0f).roundToInt().coerceIn(0, 3)
                            WorkshopChipRow(
                                label = "滤波模式",
                                options = CustomSynthParams.FILTER_LABELS,
                                selectedIndex = filterMode,
                                onSelect = { updateParam(CustomSynthParams.FILTER_MODE, it.toFloat()) }
                            )
                            val cutoff = p(CustomSynthParams.CUTOFF_HZ, 1400f).coerceIn(80f, 9000f)
                            WorkshopLogParamSlider(
                                label = "截止频率",
                                value = cutoff,
                                min = 80f,
                                max = 9000f,
                                displayValue = if (cutoff >= 1000f) String.format(Locale.US, "%.1f kHz", cutoff / 1000f) else "${cutoff.roundToInt()} Hz",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.CUTOFF_HZ, it) }
                            )
                            val resQ = p(CustomSynthParams.RESONANCE_Q, 1.4f).coerceIn(0.5f, 12f)
                            WorkshopParamSlider(
                                label = "共振度 Q",
                                value = resQ,
                                min = 0.5f,
                                max = 12f,
                                displayValue = String.format(Locale.US, "%.1f", resQ),
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.RESONANCE_Q, it) }
                            )
                            val combAmt = p(CustomSynthParams.COMB_AMOUNT, 0.15f).coerceIn(0f, 0.75f)
                            WorkshopParamSlider(
                                label = "共振腔染色",
                                value = combAmt,
                                min = 0f,
                                max = 0.75f,
                                displayValue = "${((combAmt / 0.75f) * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.COMB_AMOUNT, it) }
                            )
                            val combMs = p(CustomSynthParams.COMB_DELAY_MS, 7.5f).coerceIn(1.5f, 24f)
                            WorkshopParamSlider(
                                label = "共振腔长度",
                                value = combMs,
                                min = 1.5f,
                                max = 24f,
                                displayValue = String.format(Locale.US, "%.1f ms", combMs),
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.COMB_DELAY_MS, it) }
                            )
                        }

                        1 -> {
                            // === Tab 1: 动态 (Block 3: Dual LFO + Block 4: Poisson Scatter) ===
                            WorkshopSectionHeader("双路 LFO 呼吸与漂移")
                            val ampLfoWave = p(CustomSynthParams.AMP_LFO_WAVE, 0f).roundToInt().coerceIn(0, 2)
                            WorkshopChipRow(
                                label = "呼吸波形",
                                options = CustomSynthParams.LFO_WAVE_LABELS,
                                selectedIndex = ampLfoWave,
                                onSelect = { updateParam(CustomSynthParams.AMP_LFO_WAVE, it.toFloat()) }
                            )
                            val ampRate = p(CustomSynthParams.AMP_LFO_RATE, 0.22f).coerceIn(0.03f, 4f)
                            WorkshopLogParamSlider(
                                label = "呼吸速率",
                                value = ampRate,
                                min = 0.03f,
                                max = 4f,
                                displayValue = String.format(Locale.US, "%.2f Hz", ampRate),
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.AMP_LFO_RATE, it) }
                            )
                            val ampDepth = p(CustomSynthParams.AMP_LFO_DEPTH, 0.28f).coerceIn(0f, 0.85f)
                            WorkshopParamSlider(
                                label = "呼吸深度",
                                value = ampDepth,
                                min = 0f,
                                max = 0.85f,
                                displayValue = "${((ampDepth / 0.85f) * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.AMP_LFO_DEPTH, it) }
                            )
                            val driftRate = p(CustomSynthParams.DRIFT_LFO_RATE, 0.18f).coerceIn(0.04f, 3f)
                            WorkshopLogParamSlider(
                                label = "滤波漂移速率",
                                value = driftRate,
                                min = 0.04f,
                                max = 3f,
                                displayValue = String.format(Locale.US, "%.2f Hz", driftRate),
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.DRIFT_LFO_RATE, it) }
                            )
                            val driftDepth = p(CustomSynthParams.DRIFT_LFO_DEPTH, 0.25f).coerceIn(0f, 0.85f)
                            WorkshopParamSlider(
                                label = "滤波 / 音高漂移",
                                value = driftDepth,
                                min = 0f,
                                max = 0.85f,
                                displayValue = "${((driftDepth / 0.85f) * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.DRIFT_LFO_DEPTH, it) }
                            )

                            TintedHairline()
                            WorkshopSectionHeader("泊松离散事件层（水滴 / 火星 / 敲击）")
                            val scatterDensity = p(CustomSynthParams.SCATTER_DENSITY, 0f).coerceIn(0f, 1f)
                            WorkshopParamSlider(
                                label = "事件密度",
                                value = scatterDensity,
                                min = 0f,
                                max = 1f,
                                displayValue = if (scatterDensity < 0.01f) "关闭" else "${(scatterDensity * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.SCATTER_DENSITY, it) }
                            )
                            val scatterSpan = p(CustomSynthParams.SCATTER_PITCH_SPAN, 0.5f).coerceIn(0f, 1f)
                            WorkshopParamSlider(
                                label = "颗粒音高跨度",
                                value = scatterSpan,
                                min = 0f,
                                max = 1f,
                                displayValue = "${(scatterSpan * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.SCATTER_PITCH_SPAN, it) }
                            )
                            val scatterDecay = p(CustomSynthParams.SCATTER_DECAY_MS, 90f).coerceIn(15f, 320f)
                            WorkshopParamSlider(
                                label = "颗粒尾音",
                                value = scatterDecay,
                                min = 15f,
                                max = 320f,
                                displayValue = "${scatterDecay.roundToInt()} ms",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.SCATTER_DECAY_MS, it) }
                            )
                            val scatterBright = p(CustomSynthParams.SCATTER_BRIGHTNESS, 0.5f).coerceIn(0f, 1f)
                            WorkshopParamSlider(
                                label = "颗粒亮度",
                                value = scatterBright,
                                min = 0f,
                                max = 1f,
                                displayValue = "${(scatterBright * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.SCATTER_BRIGHTNESS, it) }
                            )
                        }

                        else -> {
                            // === Tab 2: 空间 (Block 5: Analog Texture & Stereo Space) ===
                            WorkshopSectionHeader("模拟质感")
                            val warmth = p(CustomSynthParams.WARMTH, 0.25f).coerceIn(0f, 1f)
                            WorkshopParamSlider(
                                label = "磁带饱和暖度",
                                value = warmth,
                                min = 0f,
                                max = 1f,
                                displayValue = "${(warmth * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.WARMTH, it) }
                            )
                            val crackle = p(CustomSynthParams.CRACKLE, 0f).coerceIn(0f, 1f)
                            WorkshopParamSlider(
                                label = "黑胶微尘爆裂",
                                value = crackle,
                                min = 0f,
                                max = 1f,
                                displayValue = if (crackle < 0.01f) "关闭" else "${(crackle * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.CRACKLE, it) }
                            )

                            TintedHairline()
                            WorkshopSectionHeader("立体声扩散与空间")
                            val spaceMix = p(CustomSynthParams.SPACE_MIX, 0.22f).coerceIn(0f, 0.65f)
                            WorkshopParamSlider(
                                label = "空间尾韵",
                                value = spaceMix,
                                min = 0f,
                                max = 0.65f,
                                displayValue = "${((spaceMix / 0.65f) * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.SPACE_MIX, it) }
                            )
                            val spaceDelay = p(CustomSynthParams.SPACE_DELAY_MS, 110f).coerceIn(25f, 260f)
                            WorkshopParamSlider(
                                label = "空间回响时长",
                                value = spaceDelay,
                                min = 25f,
                                max = 260f,
                                displayValue = "${spaceDelay.roundToInt()} ms",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.SPACE_DELAY_MS, it) }
                            )
                            val stereoWidth = p(CustomSynthParams.STEREO_WIDTH, 0.55f).coerceIn(0f, 1f)
                            WorkshopParamSlider(
                                label = "立体声宽度",
                                value = stereoWidth,
                                min = 0f,
                                max = 1f,
                                displayValue = "${(stereoWidth * 100).roundToInt()}%",
                                pressing = pressing,
                                onValueChange = { updateParam(CustomSynthParams.STEREO_WIDTH, it) }
                            )
                        }
                    }
                }
            }
        }

        // 6. Sticky Bottom Action Bar
        TintedHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TintedPillButton(
                onClick = {
                    savedAndClosing = true
                    onSave(
                        request.existingCustomSoundId,
                        soundName,
                        accentHex,
                        params,
                        false,
                        null
                    )
                },
                solidInk = false,
                height = 46.dp,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (request.existingCustomSoundId != null) "更新音源库" else "仅保存音源",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                    color = tp.ink
                )
            }

            TintedPillButton(
                onClick = {
                    savedAndClosing = true
                    onSave(
                        request.existingCustomSoundId,
                        soundName,
                        accentHex,
                        params,
                        true,
                        request.editTargetVoiceId
                    )
                },
                solidInk = true,
                height = 46.dp,
                modifier = Modifier.weight(1.25f)
            ) {
                Text(
                    text = if (request.editTargetVoiceId != null) "保存并应用" else "保存并落盘",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                    color = tp.paper
                )
            }
        }
    }
}

@Composable
private fun WorkshopSectionHeader(title: String) {
    val tp = LocalTintedPressing.current
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
        color = tp.secondary
    )
}

@Composable
private fun WorkshopChipRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val tp = LocalTintedPressing.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
            color = tp.ink
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEachIndexed { idx, text ->
                val selected = idx == selectedIndex
                SpringScaleClickable(
                    onClick = { onSelect(idx) },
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
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (selected) tp.paper else tp.ink
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkshopParamSlider(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    displayValue: String,
    pressing: VinylPressingTint,
    onValueChange: (Float) -> Unit
) {
    val tp = LocalTintedPressing.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp), color = tp.ink)
            Text(text = displayValue, style = MaterialTheme.typography.labelMedium, color = tp.secondary)
        }
        Spacer(modifier = Modifier.height(3.dp))
        TintedGrooveScrubber(
            value = value.coerceIn(min, max),
            valueRange = min..max,
            pressing = pressing,
            onValueChange = onValueChange
        )
    }
}

/** Logarithmic slider mapping for frequencies (Hz) so low-end adjustments have fine musical control. */
@Composable
private fun WorkshopLogParamSlider(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    displayValue: String,
    pressing: VinylPressingTint,
    onValueChange: (Float) -> Unit
) {
    val logMin = ln(min.coerceAtLeast(1e-4f))
    val logMax = ln(max.coerceAtLeast(min + 1e-4f))
    val norm = ((ln(value.coerceIn(min, max)) - logMin) / (logMax - logMin)).coerceIn(0f, 1f)
    WorkshopParamSlider(
        label = label,
        value = norm,
        min = 0f,
        max = 1f,
        displayValue = displayValue,
        pressing = pressing,
        onValueChange = { t ->
            val mapped = exp(logMin + t.coerceIn(0f, 1f) * (logMax - logMin)).coerceIn(min, max)
            onValueChange(mapped)
        }
    )
}
