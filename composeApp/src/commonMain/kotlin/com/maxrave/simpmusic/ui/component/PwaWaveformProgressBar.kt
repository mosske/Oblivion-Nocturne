package com.oblivion.nocturne.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val WaveGradientColors =
    listOf(
        Color(0xFF38BDF8), // luminous cyan crest
        Color(0xFF818CF8), // electric indigo wave
        Color(0xFFF472B6), // warm magenta highlight
        Color(0xFFFBBF24), // golden amber swell
    )
private val PwaGoldPlayed = Color(0xFFF3C34B)
private val PwaGoldGlow = Color(0xFFFFE08A)
private val PwaUnplayedBar = Color(0xFF7B7E8A)

@Composable
fun PwaWaveformProgressBar(
    progress: Float,
    durationMs: Long,
    isPlaying: Boolean,
    trackSeed: String,
    modifier: Modifier = Modifier,
    barCount: Int = 44,
    barHeight: Dp = 28.dp,
    showTimestamps: Boolean = true,
    playedColor: Color = PwaGoldPlayed,
    unplayedColor: Color = PwaUnplayedBar,
    timestampColor: Color = Color(0xFFE5E7EB),
    onSeekFraction: (Float) -> Unit,
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember(trackSeed) { mutableFloatStateOf(clampedProgress) }

    val activeFraction = if (isScrubbing) scrubFraction else clampedProgress

    val barWeights = remember(trackSeed, barCount) {
        val hash = trackSeed.fold(17L) { acc, ch -> acc * 31L + ch.code.toLong() }
        FloatArray(barCount) { idx ->
            val norm = idx.toFloat() / max(1, barCount - 1)
            val envelope = (0.38f + 0.62f * sin(norm * PI).toFloat()).coerceIn(0.24f, 1f)
            val waveA = abs(sin((idx * 0.43 + (hash and 0xFFL) * 0.03)))
            val waveB = abs(cos((idx * 0.21 - ((hash shr 8) and 0xFFL) * 0.02)))
            val mixed = (0.55f * waveA + 0.45f * waveB).toFloat()
            (0.26f + 0.74f * mixed * envelope).coerceIn(0.22f, 1f)
        }
    }

    val waveTransition = rememberInfiniteTransition(label = "oceanWaveFlow")
    val flowPhase by waveTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "oceanWaveFlowPhase",
    )
    val glowPulse by waveTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "oceanWaveGlowPulse",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(
            modifier =
                Modifier
                    .weight(1f)
                    .height(barHeight)
                    .pointerInput(barCount, onSeekFraction) {
                        detectTapGestures { offset ->
                            val width = size.width.toFloat().coerceAtLeast(1f)
                            val target = (offset.x / width).coerceIn(0f, 1f)
                            scrubFraction = target
                            onSeekFraction(target)
                        }
                    }
                    .pointerInput(barCount, onSeekFraction) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isScrubbing = true
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val target = (offset.x / width).coerceIn(0f, 1f)
                                scrubFraction = target
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val target = (change.position.x / width).coerceIn(0f, 1f)
                                scrubFraction = target
                            },
                            onDragEnd = {
                                isScrubbing = false
                                onSeekFraction(scrubFraction.coerceIn(0f, 1f))
                            },
                            onDragCancel = {
                                isScrubbing = false
                            },
                        )
                    },
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height
            if (canvasWidth <= 0f || canvasHeight <= 0f) return@Canvas

            val effectivePhase = if (isPlaying) flowPhase else flowPhase * 0.2f
            val ampScale = if (isPlaying) 1f else 0.62f
            val centerY = canvasHeight / 2f

            val horizontalBrush =
                Brush.horizontalGradient(
                    colors = WaveGradientColors + WaveGradientColors.first(),
                    startX = -canvasWidth * 0.25f * sin(effectivePhase * 0.5f),
                    endX = canvasWidth * 1.15f,
                )

            // 1. Soft luminous glow aura behind the flowing wave
            val glowPath = Path()
            val crestPath = Path()
            val steps = max(24, barCount)
            for (s in 0..steps) {
                val frac = s.toFloat() / steps.toFloat()
                val x = frac * canvasWidth
                val oceanSwell =
                    sin(frac * PI * 3.0 - effectivePhase).toFloat() * 0.28f +
                        cos(frac * PI * 5.0 + effectivePhase * 0.7f).toFloat() * 0.14f
                val yGlow = (centerY + oceanSwell * canvasHeight * 0.34f * ampScale)
                    .coerceIn(2.dp.toPx(), canvasHeight - 2.dp.toPx())
                val yCrest = (centerY - oceanSwell * canvasHeight * 0.38f * ampScale)
                    .coerceIn(2.dp.toPx(), canvasHeight - 2.dp.toPx())
                if (s == 0) {
                    glowPath.moveTo(x, yGlow)
                    crestPath.moveTo(x, yCrest)
                } else {
                    glowPath.lineTo(x, yGlow)
                    crestPath.lineTo(x, yCrest)
                }
            }

            drawPath(
                path = glowPath,
                brush = horizontalBrush,
                alpha = 0.24f * glowPulse,
                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(
                path = crestPath,
                brush = horizontalBrush,
                alpha = 0.55f * glowPulse,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )

            // 2. Flowing gradient waveform bars with luminous highlight
            val slotWidth = canvasWidth / barCount.toFloat()
            val barWidth = (slotWidth * 0.54f).coerceIn(2.4.dp.toPx(), 6.dp.toPx())
            val minBarHeight = (canvasHeight * 0.22f).coerceAtLeast(3.dp.toPx())
            val maxBarHeight = (canvasHeight * 0.94f).coerceAtLeast(minBarHeight)

            for (i in 0 until barCount) {
                val barCenterX = (i + 0.5f) * slotWidth
                val barFraction = barCenterX / canvasWidth
                val isPlayed = barFraction <= activeFraction

                val waveMotion =
                    sin(effectivePhase + i * 0.42f) * 0.26f +
                        cos(effectivePhase * 1.4f - i * 0.24f) * 0.12f
                val liveFactor = ((1f + waveMotion * ampScale)).coerceIn(0.45f, 1.32f)

                val targetH =
                    ((minBarHeight + (maxBarHeight - minBarHeight) * barWeights[i]) * liveFactor)
                        .coerceIn(minBarHeight, maxBarHeight)

                val left = (barCenterX - barWidth / 2f).coerceIn(0f, max(0f, canvasWidth - barWidth))
                val top = (canvasHeight - targetH) / 2f

                // Outer glow pass for active/played bars
                if (isPlayed) {
                    drawRoundRect(
                        brush = horizontalBrush,
                        topLeft = Offset(left - 1.2.dp.toPx(), top - 1.2.dp.toPx()),
                        size = Size(barWidth + 2.4.dp.toPx(), targetH + 2.4.dp.toPx()),
                        cornerRadius = CornerRadius((barWidth + 2.4.dp.toPx()) / 2f, (barWidth + 2.4.dp.toPx()) / 2f),
                        alpha = 0.28f * glowPulse,
                    )
                }

                val barBrush =
                    if (isPlayed) {
                        horizontalBrush
                    } else {
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    unplayedColor.copy(alpha = 0.65f),
                                    unplayedColor.copy(alpha = 0.35f),
                                ),
                        )
                    }

                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, targetH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    alpha = if (isPlayed) 1f else 0.7f,
                )
            }

            // 3. Playhead indicator with luminous glow
            val headX = (activeFraction * canvasWidth).coerceIn(0f, canvasWidth)
            drawLine(
                color = PwaGoldGlow.copy(alpha = 0.35f * glowPulse),
                start = Offset(headX, 0f),
                end = Offset(headX, canvasHeight),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White,
                start = Offset(headX, 1.dp.toPx()),
                end = Offset(headX, canvasHeight - 1.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        if (showTimestamps && durationMs > 0L) {
            val currentMs = (activeFraction * durationMs).toLong().coerceAtLeast(0L)
            Text(
                text = "${formatPwaDuration(currentMs)} / ${formatPwaDuration(durationMs)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                color = timestampColor,
                maxLines = 1,
            )
        }
    }
}

private fun formatPwaDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
