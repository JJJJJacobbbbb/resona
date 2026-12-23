package com.resona.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.resona.app.ui.theme.LocalTintedPressing
import com.resona.app.ui.theme.ResonaMotion
import com.resona.app.ui.theme.pressingForIndex
import com.resona.app.ui.theme.rememberResonaReducedMotion
import com.resona.audio.timer.TimerMode
import com.resona.audio.timer.TimerState
import com.resona.data.model.FocusSessionRecord
import java.util.Calendar
import java.util.Locale

/**
 * Single-Screen Non-Scrollable Listening & Timer Screen (聆听):
 * Cleanly fits concentric groove chart, 3-column stats, Sleep Timer, and Pomodoro on one calm screen.
 */
@Composable
fun TimerAndStatsSheetContent(
    timerState: TimerState,
    recentSessions: List<FocusSessionRecord>,
    onStartSleep: (Int) -> Unit,
    onStartPomodoro: (Int, Int) -> Unit,
    onCancelTimer: () -> Unit
) {
    val tp = LocalTintedPressing.current
    val reducedMotion = rememberResonaReducedMotion()

    val ringReveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            ringReveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(420, easing = ResonaMotion.EaseSmoothOut)
            )
        }
    }

    val totalFocus = recentSessions.filter { it.sessionType == "FOCUS" }.sumOf { it.durationMinutes }
    val totalSleep = recentSessions.filter { it.sessionType == "SLEEP" }.sumOf { it.durationMinutes }
    val totalMinutes = totalFocus + totalSleep

    val dayBuckets = IntArray(7)
    val now = Calendar.getInstance()
    recentSessions.forEach { rec ->
        val diffDays = ((now.timeInMillis - rec.completedAtMillis) / (24L * 3600L * 1000L)).toInt()
        if (diffDays in 0..6) {
            dayBuckets[6 - diffDays] += rec.durationMinutes
        }
    }
    val activeDays = dayBuckets.count { it > 0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 4.dp)
    ) {
        Text(
            text = "聆听",
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 32.sp),
            color = tp.ink
        )

        // Concentric Vinyl Groove Chart adapts smoothly to available vertical space (zero scroll!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(214.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val reveal = ringReveal.value
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerR = size.minDimension * 0.47f
                        val innerR = size.minDimension * 0.21f
                        val maxDay = (dayBuckets.maxOrNull() ?: 0).coerceAtLeast(30)

                        drawCircle(
                            color = tp.paper.copy(alpha = 0.65f),
                            radius = outerR + 4.dp.toPx(),
                            center = center
                        )

                        val ringCount = 7
                        val step = (outerR - innerR) / ringCount
                        for (i in 0 until ringCount) {
                            val r = outerR - i * step - step * 0.35f
                            val pressing = tp.pressingForIndex(i)
                            val topLeft = Offset(center.x - r, center.y - r)
                            val arcSize = Size(r * 2f, r * 2f)

                            drawCircle(
                                color = tp.ink.copy(alpha = 0.08f),
                                radius = r,
                                center = center,
                                style = Stroke(width = 3.dp.toPx())
                            )

                            val targetSweep = if (timerState.isActive && i == 0) {
                                ((1f - timerState.progress).coerceIn(0.05f, 1f)) * 340f
                            } else {
                                val v = dayBuckets[6 - i]
                                if (v > 0) (v.toFloat() / maxDay).coerceIn(0.12f, 1f) * 330f else 18f
                            }
                            val sweep = targetSweep * reveal
                            val alpha = if (timerState.isActive && i == 0) 0.95f else if (dayBuckets[6 - i] > 0) 0.88f else 0.22f

                            drawArc(
                                color = pressing.tint.copy(alpha = alpha),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        drawLine(
                            color = tp.ink.copy(alpha = 0.55f),
                            start = Offset(center.x, center.y - outerR - 4.dp.toPx()),
                            end = Offset(center.x, center.y - innerR + 2.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )

                        drawCircle(
                            color = tp.paper,
                            radius = innerR,
                            center = center
                        )
                        drawCircle(
                            color = tp.hairline,
                            radius = innerR,
                            center = center,
                            style = Stroke(width = 0.6.dp.toPx())
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (timerState.isActive) {
                                formatTimerSeconds(timerState.remainingSeconds)
                            } else {
                                "$totalMinutes"
                            },
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = if (timerState.isActive) 21.sp else 28.sp
                            ),
                            color = tp.ink
                        )
                        Text(
                            text = if (timerState.isActive) {
                                when (timerState.mode) {
                                    TimerMode.SLEEP -> "助眠"
                                    TimerMode.POMODORO_FOCUS -> "专注"
                                    TimerMode.POMODORO_BREAK -> "休息"
                                    TimerMode.IDLE -> ""
                                }
                            } else {
                                "分钟"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = tp.secondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier.height(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = timerState.isActive,
                        enter = ResonaMotion.subtlePopEnter(reducedMotion),
                        exit = ResonaMotion.subtlePopExit(reducedMotion)
                    ) {
                        TintedPillButton(
                            onClick = onCancelTimer,
                            solidInk = false,
                            height = 36.dp,
                            modifier = Modifier.width(124.dp)
                        ) {
                            Text(
                                text = "取消定时",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                                color = tp.ink
                            )
                        }
                    }
                }
            }
        }

        // 3-Column Hairline-Split Stat Band
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RotationStatCell(
                figure = "$totalFocus",
                label = "专注分钟",
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(0.6.dp)
                    .height(34.dp)
                    .background(tp.hairline)
            )
            RotationStatCell(
                figure = "$totalSleep",
                label = "助眠分钟",
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(0.6.dp)
                    .height(34.dp)
                    .background(tp.hairline)
            )
            RotationStatCell(
                figure = "$activeDays/7",
                label = "活跃天数",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        TintedHairline()
        Spacer(modifier = Modifier.height(14.dp))

        // Sleep Timer (single crisp row)
        Text(
            text = "助眠定时（分钟）",
            style = MaterialTheme.typography.titleMedium,
            color = tp.ink
        )
        Spacer(modifier = Modifier.height(10.dp))
        val colorSpec = tween<androidx.compose.ui.graphics.Color>(
            durationMillis = if (reducedMotion) 0 else ResonaMotion.DurationSwap,
            easing = ResonaMotion.EaseSmoothOut
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(15, 30, 45, 60, 90).forEach { mins ->
                val active = timerState.mode == TimerMode.SLEEP && timerState.totalSeconds == mins * 60
                val chipBg by animateColorAsState(if (active) tp.ink else tp.paper, colorSpec, label = "sleepBg")
                val chipFg by animateColorAsState(if (active) tp.paper else tp.ink, colorSpec, label = "sleepFg")
                val chipBorder by animateColorAsState(if (active) tp.ink else tp.hairline, colorSpec, label = "sleepBorder")
                SpringScaleClickable(
                    onClick = { onStartSleep(mins) },
                    confirmHaptic = true,
                    shape = RoundedCornerShape(9999.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9999.dp))
                            .background(chipBg)
                            .border(
                                width = 0.6.dp,
                                color = chipBorder,
                                shape = RoundedCornerShape(9999.dp)
                            )
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$mins",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                            color = chipFg
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Pomodoro Focus
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "番茄专注",
                style = MaterialTheme.typography.titleMedium,
                color = tp.ink
            )
            Text(
                text = "阶段结束响起颂钵提示音",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = tp.secondary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val is25Active = timerState.mode == TimerMode.POMODORO_FOCUS && timerState.totalSeconds == 25 * 60
            val is50Active = timerState.mode == TimerMode.POMODORO_FOCUS && timerState.totalSeconds == 50 * 60
            TintedPillButton(
                onClick = { onStartPomodoro(25, 5) },
                solidInk = is25Active || !is50Active,
                height = 44.dp,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    "25 / 5 标准",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (is25Active || !is50Active) tp.paper else tp.ink
                )
            }
            TintedPillButton(
                onClick = { onStartPomodoro(50, 10) },
                solidInk = is50Active,
                height = 44.dp,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    "50 / 10 深度",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (is50Active) tp.paper else tp.ink
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun RotationStatCell(
    figure: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val tp = LocalTintedPressing.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = figure,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp),
            color = tp.ink
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
            color = tp.secondary
        )
    }
}

fun formatTimerSeconds(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val mins = s / 60
    val secs = s % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
