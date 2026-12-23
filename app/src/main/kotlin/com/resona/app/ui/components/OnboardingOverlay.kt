package com.resona.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.ResonaMotion
import com.resona.app.ui.theme.pressingForIndex
import com.resona.app.ui.theme.rememberResonaReducedMotion

@Composable
fun OnboardingOverlay(onFinish: () -> Unit) {
    val tp = LocalTintedPressing.current
    val reducedMotion = rememberResonaReducedMotion()
    val travelPx = with(LocalDensity.current) { 16.dp.roundToPx() }
    val steps = listOf(
        "半透彩胶里的算法声景" to "Resona 不含任何 MP3 文件。每一张半透黑胶都由 13 种内置声学模型与 5 模块声音工坊现场合成，永无循环接缝。",
        "黑胶旋转 · 360° 空间环绕" to "声源球直接落在黑胶唱盘上：拿起上浮、松手垂直落盘回弹；开启旋转环绕后，唱片转动会带动声源球围绕听者平滑环绕。",
        "唱片箱与短口令压片" to "点按任意声源球可进入调音台微调底层参数，也可将整张唱片压制成几百字节的短口令分享。"
    )
    var stepIndex by remember { mutableIntStateOf(0) }

    val enterProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(ResonaMotion.DurationOpen, easing = ResonaMotion.EaseSmoothOut)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tp.canvas.copy(alpha = 0.94f * enterProgress.value)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .graphicsLayer {
                    val p = enterProgress.value
                    val s = 0.96f + 0.04f * p
                    scaleX = s
                    scaleY = s
                    alpha = p
                }
                .clip(RoundedCornerShape(24.dp))
                .background(tp.paper)
                .border(0.6.dp, tp.hairline, RoundedCornerShape(24.dp))
                .padding(26.dp)
        ) {
            AnimatedContent(
                targetState = stepIndex,
                transitionSpec = {
                    ResonaMotion.sideBySide(
                        forward = targetState >= initialState,
                        travelPx = travelPx,
                        reduced = reducedMotion
                    )
                },
                label = "onboardingStep"
            ) { idx ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RESONA · 0${idx + 1} / 0${steps.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tp.tertiary
                        )
                        TintedVinylSleeve(pressing = tp.pressingForIndex(idx), size = 44.dp)
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = steps[idx].first,
                        style = MaterialTheme.typography.headlineSmall,
                        color = tp.ink
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = steps[idx].second,
                        style = MaterialTheme.typography.bodyMedium,
                        color = tp.secondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            TintedHairline()
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TintedPillButton(
                    onClick = onFinish,
                    solidInk = false,
                    modifier = Modifier.width(92.dp)
                ) {
                    Text("跳过", style = MaterialTheme.typography.labelLarge, color = tp.ink)
                }
                TintedPillButton(
                    onClick = {
                        if (stepIndex < steps.lastIndex) stepIndex++ else onFinish()
                    },
                    solidInk = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (stepIndex < steps.lastIndex) "继续" else "放上唱针",
                        style = MaterialTheme.typography.labelLarge,
                        color = tp.paper
                    )
                }
            }
        }
    }
}
