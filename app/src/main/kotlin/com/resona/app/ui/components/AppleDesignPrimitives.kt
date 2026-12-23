package com.resona.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.resona.app.ui.haptics.rememberResonaHaptics
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.ResonaMotion
import com.resona.app.ui.theme.rememberResonaReducedMotion
import com.resona.app.ui.theme.TintedPressingTokens
import com.resona.app.ui.theme.VinylPressingTint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tactile spring-scaled interactive wrapper with physical haptic response.
 */
@Composable
fun SpringScaleClickable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(9999.dp),
    pressedScale: Float = 0.94f,
    confirmHaptic: Boolean = false,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptics = rememberResonaHaptics()

    LaunchedEffect(isPressed) {
        if (isPressed && enabled) {
            if (confirmHaptic) haptics.confirm() else haptics.pressDown()
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "tintedSpringScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.38f
            }
            .clip(shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Tinted Pressing 0.6dp warm hairline separator (#D9CCB6 light / #43352A dark).
 */
@Composable
fun TintedHairline(modifier: Modifier = Modifier) {
    val tp = LocalTintedPressing.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.6.dp)
            .background(tp.hairline)
    )
}

/**
 * Tinted Pressing Paper Circle Button:
 * 44-48dp paper circle (#FBF5E9), 0.6dp ink 10% hairline, ink glyph, soft warm shadow.
 * When active=true, inverts to solid espresso ink (#2B1C12) with paper glyph.
 */
@Composable
fun TintedPaperCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    size: Dp = 44.dp,
    iconSize: Dp = 19.dp,
    animateIconChange: Boolean = false
) {
    val tp = LocalTintedPressing.current
    val reducedMotion = rememberResonaReducedMotion()
    val colorSpec = tween<Color>(
        durationMillis = if (reducedMotion) 0 else ResonaMotion.DurationSwap,
        easing = ResonaMotion.EaseSmoothOut
    )
    val bgState = animateColorAsState(if (active) tp.ink else tp.paper, colorSpec, label = "circleBtnBg")
    val tint by animateColorAsState(if (active) tp.paper else tp.ink, colorSpec, label = "circleBtnTint")
    val borderState = animateColorAsState(
        tp.ink.copy(alpha = if (active) 0f else 0.10f),
        colorSpec,
        label = "circleBtnBorder"
    )

    SpringScaleClickable(
        onClick = onClick,
        confirmHaptic = active,
        shape = CircleShape,
        pressedScale = 0.90f,
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = if (tp.isDark) 3.dp else 5.dp,
                    shape = CircleShape,
                    ambientColor = tp.ink.copy(alpha = 0.14f),
                    spotColor = tp.ink.copy(alpha = 0.14f)
                )
                .drawBehind {
                    val r = this.size.minDimension * 0.5f
                    drawCircle(color = bgState.value, radius = r)
                    val bc = borderState.value
                    if (bc.alpha > 0.005f) {
                        val sw = 0.6.dp.toPx()
                        drawCircle(color = bc, radius = r - sw * 0.5f, style = Stroke(width = sw))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (animateIconChange) {
                AnimatedContent(
                    targetState = icon,
                    transitionSpec = { ResonaMotion.iconSwap(reducedMotion) },
                    label = "circleBtnIconSwap"
                ) { currentIcon ->
                    Icon(
                        imageVector = currentIcon,
                        contentDescription = contentDescription,
                        tint = tint,
                        modifier = Modifier.size(iconSize)
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

/**
 * Tinted Pressing Ink Pill (solid espresso ink fill, cream paper label) or Paper Pill (with hairline).
 */
@Composable
fun TintedPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    solidInk: Boolean = true,
    enabled: Boolean = true,
    height: Dp = 46.dp,
    content: @Composable RowScope.() -> Unit
) {
    val tp = LocalTintedPressing.current
    val reducedMotion = rememberResonaReducedMotion()
    val colorSpec = tween<Color>(
        durationMillis = if (reducedMotion) 0 else ResonaMotion.DurationSwap,
        easing = ResonaMotion.EaseSmoothOut
    )
    val bgState = animateColorAsState(if (solidInk) tp.ink else tp.paper, colorSpec, label = "pillBtnBg")
    val borderState = animateColorAsState(
        if (solidInk) Color.Transparent else tp.ink.copy(alpha = 0.22f),
        colorSpec,
        label = "pillBtnBorder"
    )
    SpringScaleClickable(
        onClick = onClick,
        enabled = enabled,
        confirmHaptic = solidInk,
        shape = RoundedCornerShape(9999.dp),
        modifier = modifier.height(height)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val cr = CornerRadius(this.size.height * 0.5f, this.size.height * 0.5f)
                    drawRoundRect(color = bgState.value, cornerRadius = cr)
                    val bc = borderState.value
                    if (bc.alpha > 0.005f) {
                        val sw = 0.6.dp.toPx()
                        drawRoundRect(
                            color = bc,
                            topLeft = Offset(sw * 0.5f, sw * 0.5f),
                            size = Size(this.size.width - sw, this.size.height - sw),
                            cornerRadius = cr,
                            style = Stroke(width = sw)
                        )
                    }
                }
                .padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/**
 * Clean uncoated paper input field with 0.6dp warm hairline.
 */
@Composable
fun TintedInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5
) {
    val tp = LocalTintedPressing.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tp.paper)
            .border(0.6.dp, tp.hairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyMedium,
                color = tp.tertiary
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = tp.ink),
            cursorBrush = SolidColor(tp.ink),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Signature Tinted Pressing 89-Tick Vinyl Groove Scrubber:
 * Vertical ticks read as grooves seen side-on; played ticks are deep vinyl tint with
 * uneven heights, unplayed ticks are ink at 26%, track boundaries are taller.
 * Playhead is a 20dp translucent tint disc with a paper center.
 */
@Composable
fun TintedGrooveScrubber(
    value: Float,
    onValueChange: (Float) -> Unit,
    pressing: VinylPressingTint,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f
) {
    val tp = LocalTintedPressing.current
    val haptics = rememberResonaHaptics()
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentRange by rememberUpdatedState(valueRange)
    var lastNotch by remember { mutableIntStateOf(-1) }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-5f)
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    // Precompute deterministic organic groove heights (89 ticks, taller track boundaries)
    val tickHeights = remember {
        FloatArray(89) { i ->
            when {
                i == 0 || i == 22 || i == 44 || i == 66 || i == 88 -> 0.96f
                else -> {
                    val h = ((sin(i * 1.73f) * 0.5f + 0.5f) * 0.45f + (cos(i * 0.61f) * 0.5f + 0.5f) * 0.35f + 0.16f)
                    h.coerceIn(0.24f, 0.86f)
                }
            }
        }
    }

    fun updateFromX(x: Float, width: Float) {
        if (width <= 0f) return
        val pad = 12f
        val frac = ((x - pad) / (width - pad * 2f)).coerceIn(0f, 1f)
        val mapped = currentRange.start + frac * (currentRange.endInclusive - currentRange.start)
        val notch = (frac * 20f).roundToInt()
        if (notch != lastNotch) {
            if (notch == 0 || notch == 20) haptics.pressDown() else haptics.tick()
            lastNotch = notch
        }
        currentOnChange(mapped)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    haptics.pressDown()
                    updateFromX(offset.x, size.width.toFloat())
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        haptics.pressDown()
                        updateFromX(offset.x, size.width.toFloat())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        updateFromX(change.position.x, size.width.toFloat())
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 10.dp.toPx()
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val cy = size.height / 2f
            val maxTickH = size.height * 0.78f
            val tickStroke = 1.4.dp.toPx()
            val thumbX = pad + usableW * normalized

            val count = tickHeights.size
            for (i in 0 until count) {
                val tx = pad + (i.toFloat() / (count - 1)) * usableW
                val h = maxTickH * tickHeights[i]
                val played = tx <= thumbX
                drawLine(
                    color = if (played) pressing.deep else tp.ink.copy(alpha = 0.24f),
                    start = Offset(tx, cy - h / 2f),
                    end = Offset(tx, cy + h / 2f),
                    strokeWidth = tickStroke,
                    cap = StrokeCap.Round
                )
            }

            // 20dp translucent vinyl tint playhead disc with paper center
            val thumbR = 10.dp.toPx()
            drawCircle(
                color = pressing.tint.copy(alpha = 0.88f),
                radius = thumbR,
                center = Offset(thumbX, cy)
            )
            drawCircle(
                color = pressing.deep,
                radius = thumbR,
                center = Offset(thumbX, cy),
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = tp.paper,
                radius = 3.5.dp.toPx(),
                center = Offset(thumbX, cy)
            )
        }
    }
}

/**
 * Draws a Tinted Pressing translucent colored vinyl disc directly onto any DrawScope:
 * - Coloured caustic shadow offset down-left (-0.05r, +0.10r)
 * - Radial gradient body (74% center -> 82% at 0.8r -> 90% deep at rim)
 * - Fine concentric grooves (0.37r..0.965r) interrupted by track gaps
 * - Two-wedge conic light sheen + lit upper-right rim arc
 * - Paper center label (0.30r) with lower-third tint flood, ink rule, mono side/catalogue, spindle hole
 */
fun DrawScope.drawTranslucentVinylDisc(
    center: Offset,
    radius: Float,
    pressing: VinylPressingTint,
    tp: TintedPressingTokens,
    rotationDegrees: Float = 0f,
    catalogueCode: String = "${pressing.codePrefix}-01",
    showLabelText: Boolean = true,
    labelMeasurer: androidx.compose.ui.text.TextMeasurer? = null,
    drawCausticShadow: Boolean = true,
    pressingVariant: Int = 0,
    dimOverlayAlpha: Float = 0f,
    reusableLabelPath: Path? = null
) {
    // 1-5. Single hardware-accelerated SrcOver texture blit (shadow + translucent body + 96 grooves + rim + sheen).
    // Fixed 512px texture keyed ONLY by (pressing, isDark, drawCausticShadow) -> ZERO swipe cache misses,
    // ZERO Bitmap allocations on drag/swipe, ZERO BlendMode.Multiply/Screen FBO switches!
    val cachedDisc = VinylDiscBodyCache.getOrBakeDisc(
        pressing = pressing,
        tp = tp,
        withShadow = drawCausticShadow
    )
    // Disc occupies inner 1 / 1.16 of the padded 512px texture so caustic shadow fits cleanly inside the same blit
    val paddedHalf = radius * VinylDiscBodyCache.PAD_RATIO
    val dstLeft = (center.x - paddedHalf).roundToInt()
    val dstTop = (center.y - paddedHalf).roundToInt()
    val dstSize = (paddedHalf * 2f).roundToInt().coerceAtLeast(2)
    drawImage(
        image = cachedDisc,
        dstOffset = IntOffset(dstLeft, dstTop),
        dstSize = IntSize(dstSize, dstSize)
    )

    // 6. Rotating paper center label: single cached 192px texture blit (ZERO clipPath, ZERO TextMeasurer/drawText per frame!)
    val labelR = radius * 0.30f
    val cachedLabel = VinylDiscBodyCache.getOrBakeLabel(
        pressing = pressing,
        tp = tp,
        catalogueCode = if (showLabelText) catalogueCode else "",
        showText = showLabelText && labelR >= 18.dp.toPx()
    )
    val lblLeft = (center.x - labelR).roundToInt()
    val lblTop = (center.y - labelR).roundToInt()
    val lblSize = (labelR * 2f).roundToInt().coerceAtLeast(2)
    rotate(degrees = rotationDegrees, pivot = center) {
        drawImage(
            image = cachedLabel,
            dstOffset = IntOffset(lblLeft, lblTop),
            dstSize = IntSize(lblSize, lblSize)
        )
    }

    // 7. Canvas-coloured spindle hole
    val spindleR = (radius * 0.044f).coerceIn(2.6.dp.toPx(), 6.2.dp.toPx())
    drawCircle(
        color = tp.canvas,
        radius = spindleR,
        center = center
    )
    drawCircle(
        color = tp.ink.copy(alpha = 0.16f),
        radius = spindleR,
        center = center,
        style = Stroke(width = 0.6.dp.toPx())
    )

    if (dimOverlayAlpha > 0.005f) {
        drawCircle(
            color = tp.canvas.copy(alpha = dimOverlayAlpha.coerceIn(0f, 0.40f)),
            radius = radius,
            center = center
        )
    }
}

/**
 * Draws the crisp rotating paper center label and machined metallic spindle pin
 * on top of the GPU AGSL micro-groove vinyl disc.
 */
fun DrawScope.drawVinylCenterLabelAndSpindle(
    center: Offset,
    radius: Float,
    pressing: VinylPressingTint,
    tp: TintedPressingTokens,
    rotationDegrees: Float = 0f,
    catalogueCode: String = "${pressing.codePrefix}-01",
    showLabelText: Boolean = true,
    labelMeasurer: androidx.compose.ui.text.TextMeasurer? = null,
    dimOverlayAlpha: Float = 0f
) {
    val isLarge = radius > 140f
    val labelR = radius * 0.30f

    rotate(degrees = rotationDegrees, pivot = center) {
        val labelPath = Path().apply {
            addOval(
                androidx.compose.ui.geometry.Rect(
                    center.x - labelR,
                    center.y - labelR,
                    center.x + labelR,
                    center.y + labelR
                )
            )
        }
        clipPath(labelPath) {
            drawCircle(color = tp.paper, radius = labelR, center = center)
            drawRect(
                color = pressing.tint,
                topLeft = Offset(center.x - labelR, center.y + labelR * 0.28f),
                size = Size(labelR * 2f, labelR * 0.76f)
            )
            drawLine(
                color = tp.ink.copy(alpha = 0.45f),
                start = Offset(center.x - labelR, center.y + labelR * 0.28f),
                end = Offset(center.x + labelR, center.y + labelR * 0.28f),
                strokeWidth = 0.7.dp.toPx()
            )
            if (isLarge) {
                drawCircle(
                    color = tp.ink.copy(alpha = 0.18f),
                    radius = labelR * 0.89f,
                    center = center,
                    style = Stroke(width = 0.55.dp.toPx())
                )
            }
            if (showLabelText && labelMeasurer != null && labelR >= 36f) {
                val rpmStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = (labelR * 0.15f).coerceIn(6.5f, 9.5f).sp,
                    color = tp.ink.copy(alpha = 0.68f),
                    letterSpacing = 1.1.sp
                )
                val rpmLayout = labelMeasurer.measure("33⅓ RPM", rpmStyle)
                drawText(
                    textLayoutResult = rpmLayout,
                    topLeft = Offset(
                        center.x - rpmLayout.size.width / 2f,
                        center.y - labelR * 0.58f
                    )
                )
                val codeStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (labelR * 0.135f).coerceIn(6.5f, 9f).sp,
                    color = tp.paper,
                    letterSpacing = 0.9.sp
                )
                val codeLayout = labelMeasurer.measure(catalogueCode, codeStyle)
                drawText(
                    textLayoutResult = codeLayout,
                    topLeft = Offset(
                        center.x - codeLayout.size.width / 2f,
                        center.y + labelR * 0.44f
                    )
                )
            }
        }
        drawCircle(
            color = tp.ink.copy(alpha = 0.20f),
            radius = labelR,
            center = center,
            style = Stroke(width = 0.65.dp.toPx())
        )
    }

    val spindleR = (radius * 0.044f).coerceIn(2.6.dp.toPx(), 6.5.dp.toPx())
    drawCircle(
        color = Color.Black.copy(alpha = 0.48f),
        radius = spindleR * 1.24f,
        center = center
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFF3EFE8),
                0.45f to Color(0xFFB8B0A4),
                0.85f to Color(0xFF5D554C),
                1.0f to Color(0xFF342E28)
            ),
            center = Offset(center.x - spindleR * 0.28f, center.y - spindleR * 0.28f),
            radius = spindleR * 1.35f
        ),
        radius = spindleR,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.82f),
        radius = spindleR * 0.24f,
        center = Offset(center.x - spindleR * 0.26f, center.y - spindleR * 0.28f)
    )

    if (dimOverlayAlpha > 0.005f) {
        drawCircle(
            color = tp.canvas.copy(alpha = dimOverlayAlpha.coerceIn(0f, 0.55f)),
            radius = labelR,
            center = center
        )
    }
}

/**
 * Tinted Pressing Square Printed Sleeve (2dp corners) with translucent vinyl disc peeking out on the right.
 */
@Composable
fun TintedVinylSleeve(
    pressing: VinylPressingTint,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val tp = LocalTintedPressing.current
    Canvas(
        modifier = modifier
            .width(size * 1.32f)
            .height(size)
    ) {
        val sleeveS = this.size.height
        val discR = sleeveS * 0.45f
        val discCenter = Offset(sleeveS * 0.86f, sleeveS * 0.5f)

        // Peeking translucent vinyl disc on the right
        drawTranslucentVinylDisc(
            center = discCenter,
            radius = discR,
            pressing = pressing,
            tp = tp,
            showLabelText = false,
            drawCausticShadow = false
        )

        // Soft ink shadow under sleeve
        drawRoundRect(
            color = tp.ink.copy(alpha = if (tp.isDark) 0.40f else 0.18f),
            topLeft = Offset(1.dp.toPx(), 2.dp.toPx()),
            size = Size(sleeveS, sleeveS),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        // Square sleeve stock (#F7EEDC, 2dp corners)
        val sleevePath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = 0f,
                    top = 0f,
                    right = sleeveS,
                    bottom = sleeveS,
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            )
        }
        clipPath(sleevePath) {
            drawRect(color = tp.sleeve, size = Size(sleeveS, sleeveS))
            // Two-ink geometric sleeve print
            when (pressing.motifVariant % 5) {
                0 -> {
                    // Sun over horizon rules (Persimmon)
                    drawCircle(
                        color = pressing.tint,
                        radius = sleeveS * 0.24f,
                        center = Offset(sleeveS * 0.52f, sleeveS * 0.42f)
                    )
                    for (r in 0..4) {
                        val y = sleeveS * (0.70f + r * 0.065f)
                        drawLine(
                            color = pressing.deep,
                            start = Offset(0f, y),
                            end = Offset(sleeveS, y),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
                1 -> {
                    // Tide arcs (Bottle)
                    for (k in 1..4) {
                        drawCircle(
                            color = if (k % 2 == 0) pressing.tint else pressing.deep,
                            radius = sleeveS * (k * 0.22f),
                            center = Offset(0f, sleeveS),
                            style = Stroke(width = 3.2.dp.toPx())
                        )
                    }
                }
                2 -> {
                    // Rain dots grid (Plum)
                    for (gx in 0..4) {
                        for (gy in 0..4) {
                            val r = sleeveS * (0.028f + (gx + gy) * 0.005f)
                            drawCircle(
                                color = if ((gx + gy) % 2 == 0) pressing.tint else pressing.deep,
                                radius = r,
                                center = Offset(
                                    sleeveS * (0.14f + gx * 0.18f),
                                    sleeveS * (0.14f + gy * 0.18f)
                                )
                            )
                        }
                    }
                }
                3 -> {
                    // Diagonal bands (Citron)
                    val bandW = sleeveS * 0.16f
                    for (b in -1..3) {
                        val x = b * bandW * 1.9f
                        val p = Path().apply {
                            moveTo(x, 0f)
                            lineTo(x + bandW, 0f)
                            lineTo(x + bandW + sleeveS * 0.5f, sleeveS)
                            lineTo(x + sleeveS * 0.5f, sleeveS)
                            close()
                        }
                        drawPath(p, color = if (b % 2 == 0) pressing.tint else pressing.deep.copy(alpha = 0.65f))
                    }
                }
                else -> {
                    // Overlapped moons (Cobalt)
                    drawCircle(
                        color = pressing.tint.copy(alpha = 0.80f),
                        radius = sleeveS * 0.30f,
                        center = Offset(sleeveS * 0.38f, sleeveS * 0.50f)
                    )
                    drawCircle(
                        color = pressing.deep.copy(alpha = 0.72f),
                        radius = sleeveS * 0.30f,
                        center = Offset(sleeveS * 0.64f, sleeveS * 0.50f)
                    )
                }
            }
        }
        drawRoundRect(
            color = tp.ink.copy(alpha = 0.12f),
            topLeft = Offset.Zero,
            size = Size(sleeveS, sleeveS),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = 0.6.dp.toPx())
        )
    }
}

/**
 * Minimal 3-bar live audio indicator tinted in vinyl deep or espresso ink.
 */
@Composable
fun LiveMiniEqualizer(
    isPlaying: Boolean,
    color: Color = LocalTintedPressing.current.ink,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "miniEq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPhase"
    )

    Canvas(
        modifier = modifier
            .width(12.dp)
            .height(11.dp)
    ) {
        val barWidth = 2.dp.toPx()
        val gap = (size.width - barWidth * 3) / 2f
        for (i in 0 until 3) {
            val frac = if (isPlaying) {
                0.22f + 0.78f * (sin(phase + i * 1.6f) * 0.5f + 0.5f)
            } else {
                0.22f
            }
            val barH = size.height * frac
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(x, size.height - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}


/**
 * Zero-miss fixed-resolution offscreen cache for Tinted Pressing vinyl discs & rotating paper labels.
 * - Disc texture: fixed 512x512 ARGB_8888 keyed ONLY by (codePrefix, isDark, withShadow) -> max 10 tiny entries,
 *   NEVER re-baked during swipes or scaling, GPU bilinear filtering handles smooth zoom at ~0.1ms/frame!
 * - Label texture: fixed 192x192 ARGB_8888 keyed by (codePrefix, isDark, catalogueCode) -> eliminates
 *   per-frame clipPath + TextMeasurer.measure + drawText completely!
 */
private object VinylDiscBodyCache {
    const val PAD_RATIO = 1.16f
    private const val DISC_TEX_SIZE = 512
    private const val LABEL_TEX_SIZE = 192

    private data class DiscKey(val codePrefix: String, val isDark: Boolean, val withShadow: Boolean)
    private data class LabelKey(val codePrefix: String, val isDark: Boolean, val code: String)

    private val discCache = object : LinkedHashMap<DiscKey, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<DiscKey, ImageBitmap>?): Boolean = size > 12
    }
    private val labelCache = object : LinkedHashMap<LabelKey, ImageBitmap>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<LabelKey, ImageBitmap>?): Boolean = size > 20
    }

    private fun toArgb(c: Color, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        val rr = (c.red * 255f).roundToInt()
        val gg = (c.green * 255f).roundToInt()
        val bb = (c.blue * 255f).roundToInt()
        return android.graphics.Color.argb(a, rr, gg, bb)
    }

    private fun multiplyOverCanvas(bg: Color, fg: Color, alpha: Float): Color {
        val r = bg.red * (1f - alpha + fg.red * alpha)
        val g = bg.green * (1f - alpha + fg.green * alpha)
        val b = bg.blue * (1f - alpha + fg.blue * alpha)
        return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
    }

    @Synchronized
    fun getOrBakeDisc(
        pressing: VinylPressingTint,
        tp: TintedPressingTokens,
        withShadow: Boolean
    ): ImageBitmap {
        val key = DiscKey(pressing.codePrefix, tp.isDark, withShadow)
        discCache[key]?.let { return it }

        val bmp = android.graphics.Bitmap.createBitmap(DISC_TEX_SIZE, DISC_TEX_SIZE, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val cx = DISC_TEX_SIZE * 0.5f
        val cy = DISC_TEX_SIZE * 0.5f
        val r = (DISC_TEX_SIZE * 0.5f) / PAD_RATIO

        // 1. Pre-baked coloured caustic shadow (SrcOver, zero FBO copy!)
        if (withShadow) {
            val sx = cx - r * 0.045f
            val sy = cy + r * 0.090f
            val sr = r * 1.07f
            val shBase = if (tp.isDark) pressing.tint else multiplyOverCanvas(tp.canvas, pressing.tint, 0.85f)
            val shadowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.FILL
                shader = android.graphics.RadialGradient(
                    sx, sy, sr,
                    intArrayOf(
                        toArgb(shBase, if (tp.isDark) 0.24f else 0.34f),
                        toArgb(shBase, if (tp.isDark) 0.16f else 0.24f),
                        toArgb(shBase, if (tp.isDark) 0.06f else 0.09f),
                        0
                    ),
                    floatArrayOf(0.0f, 0.76f, 0.92f, 1.0f),
                    android.graphics.Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(sx, sy, sr, shadowPaint)
        }

        // 2. Translucent vinyl body pre-matched to tp.canvas (exact match with AGSL sampleVinylAt, zero BlendMode.Multiply FBO!)
        val c0 = if (tp.isDark) pressing.tint else multiplyOverCanvas(tp.canvas, pressing.tint, 0.74f)
        val c1 = if (tp.isDark) pressing.tint else multiplyOverCanvas(tp.canvas, pressing.tint, 0.82f)
        val c2 = if (tp.isDark) pressing.deep else multiplyOverCanvas(tp.canvas, pressing.deep, 0.90f)
        val c3 = if (tp.isDark) pressing.deep else multiplyOverCanvas(tp.canvas, pressing.deep, 0.92f)
        val a0 = if (tp.isDark) 0.80f else 0.93f
        val a1 = if (tp.isDark) 0.88f else 0.96f
        val a2 = if (tp.isDark) 0.94f else 0.98f
        val a3 = if (tp.isDark) 0.96f else 0.99f

        val bodyPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
            shader = android.graphics.RadialGradient(
                cx, cy, r,
                intArrayOf(toArgb(c0, a0), toArgb(c1, a1), toArgb(c2, a2), toArgb(c3, a3)),
                floatArrayOf(0.0f, 0.78f, 0.96f, 1.0f),
                android.graphics.Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, bodyPaint)

        // 3. 96 concentric tactile micro-grooves + 5 glossy track gaps + micro-ridge highlights
        val grooveCount = 96
        val grooveWidth = (r * 0.0046f).coerceAtLeast(0.9f)
        val ridgeWidth = (r * 0.0028f).coerceAtLeast(0.6f)
        val troughBase = if (tp.isDark) lerp(pressing.deep, Color.Black, 0.52f) else pressing.deep
        val groovePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = grooveWidth
        }
        val ridgePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = ridgeWidth
            color = toArgb(Color.White, if (tp.isDark) 0.055f else 0.095f)
        }
        for (i in 0 until grooveCount) {
            val frac = 0.37f + (i.toFloat() / grooveCount) * 0.595f
            if (i in 17..18 || i in 36..37 || i in 55..56 || i in 73..74 || i in 86..87) continue
            val bandTone = 0.76f + 0.24f * sin(i * 0.31f)
            val microVar = ((i * 37 + 13) % 11) / 10f
            val grooveAlpha = ((0.16f + microVar * 0.24f) * bandTone).coerceIn(0.12f, 0.44f)
            groovePaint.color = toArgb(troughBase, grooveAlpha)
            canvas.drawCircle(cx, cy, r * frac, groovePaint)
            if (i % 3 == 0) {
                canvas.drawCircle(cx, cy, r * frac + grooveWidth * 0.65f, ridgePaint)
            }
        }
        groovePaint.strokeWidth = grooveWidth * 1.15f
        groovePaint.color = toArgb(troughBase, 0.26f)
        canvas.drawCircle(cx, cy, r * 0.338f, groovePaint)

        // 4. Two opposed silky conic white sheen wedges baked right into the disc (zero per-frame SweepGradient / BlendMode.Screen!)
        val sheenHi = toArgb(Color.White, if (tp.isDark) 0.18f else 0.30f)
        val sheenMid = toArgb(Color.White, if (tp.isDark) 0.08f else 0.13f)
        val sheenSub = toArgb(Color.White, if (tp.isDark) 0.12f else 0.20f)
        val sheenBandInner = r * 0.36f
        val sheenBandOuter = r * 0.985f
        val sheenPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = sheenBandOuter - sheenBandInner
            shader = android.graphics.SweepGradient(
                cx, cy,
                intArrayOf(0, sheenMid, sheenHi, sheenMid, 0, 0, sheenMid, sheenSub, sheenMid, 0, 0),
                floatArrayOf(0.00f, 0.05f, 0.12f, 0.19f, 0.28f, 0.50f, 0.56f, 0.62f, 0.68f, 0.77f, 1.00f)
            )
        }
        canvas.save()
        canvas.rotate(-34f, cx, cy)
        canvas.drawCircle(cx, cy, (sheenBandInner + sheenBandOuter) * 0.5f, sheenPaint)
        canvas.restore()

        // 5. Crisp deep rim + delicate lit upper-right arc
        val rimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = (r * 0.007f).coerceAtLeast(1.2f)
            color = toArgb(pressing.deep, 0.82f)
        }
        canvas.drawCircle(cx, cy, r, rimPaint)

        val arcInset = (r * 0.007f).coerceAtLeast(1.2f)
        val arcRect = android.graphics.RectF(cx - r + arcInset, cy - r + arcInset, cx + r - arcInset, cy + r - arcInset)
        val litPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = (r * 0.0075f).coerceAtLeast(1.3f)
            strokeCap = android.graphics.Paint.Cap.ROUND
            color = toArgb(Color.White, if (tp.isDark) 0.32f else 0.44f)
        }
        canvas.drawArc(arcRect, -72f, 74f, false, litPaint)

        val img = bmp.asImageBitmap()
        discCache[key] = img
        return img
    }

    @Synchronized
    fun getOrBakeLabel(
        pressing: VinylPressingTint,
        tp: TintedPressingTokens,
        catalogueCode: String,
        showText: Boolean
    ): ImageBitmap {
        val codeKey = if (showText) catalogueCode else ""
        val key = LabelKey(pressing.codePrefix, tp.isDark, codeKey)
        labelCache[key]?.let { return it }

        val bmp = android.graphics.Bitmap.createBitmap(LABEL_TEX_SIZE, LABEL_TEX_SIZE, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val cx = LABEL_TEX_SIZE * 0.5f
        val cy = LABEL_TEX_SIZE * 0.5f
        val r = LABEL_TEX_SIZE * 0.5f - 1.5f

        val clip = android.graphics.Path().apply { addCircle(cx, cy, r, android.graphics.Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        val paperPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
            color = toArgb(tp.paper, 1f)
        }
        canvas.drawCircle(cx, cy, r, paperPaint)

        val tintPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
            color = toArgb(pressing.tint, 1f)
        }
        canvas.drawRect(cx - r, cy + r * 0.28f, cx + r, cy + r * 1.04f, tintPaint)

        val rulePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 1.4f
            color = toArgb(tp.ink, 0.42f)
        }
        canvas.drawLine(cx - r, cy + r * 0.28f, cx + r, cy + r * 0.28f, rulePaint)

        if (showText) {
            val rpmPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface = android.graphics.Typeface.MONOSPACE
                textSize = r * 0.21f
                textAlign = android.graphics.Paint.Align.CENTER
                letterSpacing = 0.08f
                color = toArgb(tp.ink, 0.72f)
            }
            canvas.drawText("33⅓ RPM", cx, cy - r * 0.36f, rpmPaint)

            val codePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
                textSize = r * 0.20f
                textAlign = android.graphics.Paint.Align.CENTER
                letterSpacing = 0.07f
                color = toArgb(tp.paper, 1f)
            }
            canvas.drawText(catalogueCode, cx, cy + r * 0.64f, codePaint)
        }
        canvas.restore()

        val borderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 1.2f
            color = toArgb(tp.ink, 0.16f)
        }
        canvas.drawCircle(cx, cy, r, borderPaint)

        val img = bmp.asImageBitmap()
        labelCache[key] = img
        return img
    }
}
