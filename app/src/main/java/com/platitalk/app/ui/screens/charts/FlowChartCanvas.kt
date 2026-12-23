package com.platitalk.app.ui.screens.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.FlowPoint
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.tabularNumbers
import kotlin.math.abs

/**
 * Interactive Liquid Glass cumulative cash-flow area chart.
 * Supports smooth cubic Bézier interpolation, tap and horizontal drag scrubbing,
 * dashed zero-baseline reference, and animated reveal at 120 Hz.
 */
@Composable
fun FlowChartCanvas(
    points: List<FlowPoint>,
    selectedDate: String?,
    onSelectPoint: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return

    val colors = PlatitalkTheme.colors
    val revealProgress = remember(points) { Animatable(0f) }

    LaunchedEffect(points) {
        revealProgress.snapTo(0f)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
    }

    val minValue = remember(points) {
        minOf(0L, points.minOf { it.cumulativeBalance })
    }
    val maxValue = remember(points) {
        maxOf(0L, points.maxOf { it.cumulativeBalance })
    }
    val span = (maxValue - minValue).coerceAtLeast(1L).toFloat()
    val endsPositive = points.last().cumulativeBalance >= 0L
    val lineColor = if (endsPositive) colors.income else colors.inkPrimary
    val selectedIndex = remember(points, selectedDate) {
        points.indexOfFirst { it.date == selectedDate }.takeIf { it >= 0 } ?: points.lastIndex
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
                .pointerInput(points) {
                    val horizontalPad = 14.dp.toPx()
                    fun pickNearest(xPos: Float) {
                        if (points.size == 1) {
                            onSelectPoint(points.first().date)
                            return
                        }
                        val usableW = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
                        val stepX = usableW / (points.size - 1).toFloat()
                        val idx = ((xPos - horizontalPad) / stepX)
                            .toInt()
                            .coerceIn(0, points.lastIndex)
                        val clampedIdx = if (idx < points.lastIndex) {
                            val dCur = abs(xPos - (horizontalPad + idx * stepX))
                            val dNext = abs(xPos - (horizontalPad + (idx + 1) * stepX))
                            if (dNext < dCur) idx + 1 else idx
                        } else {
                            idx
                        }
                        onSelectPoint(points[clampedIdx].date)
                    }

                    detectTapGestures { offset -> pickNearest(offset.x) }
                }
                .pointerInput(points) {
                    val horizontalPad = 14.dp.toPx()
                    var lastPicked: String? = null
                    detectHorizontalDragGestures(
                        onDragEnd = { lastPicked = null },
                        onDragCancel = { lastPicked = null },
                        onHorizontalDrag = { change, _ ->
                            if (points.size <= 1) return@detectHorizontalDragGestures
                            val usableW = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
                            val stepX = usableW / (points.size - 1).toFloat()
                            val rawIdx = ((change.position.x - horizontalPad) / stepX + 0.5f)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            val date = points[rawIdx].date
                            if (date != lastPicked) {
                                lastPicked = date
                                onSelectPoint(date)
                            }
                        }
                    )
                }
        ) {
            val padX = 14.dp.toPx()
            val padTop = 14.dp.toPx()
            val padBottom = 14.dp.toPx()
            val chartW = (size.width - padX * 2f).coerceAtLeast(1f)
            val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val progress = revealProgress.value

            fun yFor(value: Long): Float {
                val normalized = (value - minValue).toFloat() / span
                val animatedNorm = normalized * progress + ((0L - minValue).toFloat() / span) * (1f - progress)
                return padTop + chartH * (1f - animatedNorm)
            }

            val zeroY = padTop + chartH * (1f - (0L - minValue).toFloat() / span)

            // Dashed zero reference line
            drawLine(
                color = colors.hairline.copy(alpha = (colors.hairline.alpha * 2.2f).coerceAtMost(0.45f)),
                start = Offset(padX, zeroY),
                end = Offset(size.width - padX, zeroY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )

            val coords = points.mapIndexed { idx, pt ->
                val x = if (points.size == 1) {
                    size.width / 2f
                } else {
                    padX + (chartW * idx.toFloat() / (points.size - 1).toFloat())
                }
                Offset(x, yFor(pt.cumulativeBalance))
            }

            if (coords.size >= 2) {
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.lastIndex) {
                        val p0 = coords[i]
                        val p1 = coords[i + 1]
                        val cx = (p0.x + p1.x) * 0.5f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, size.height - padBottom)
                    lineTo(coords.first().x, size.height - padBottom)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = if (colors.isDark) 0.24f else 0.16f),
                            lineColor.copy(alpha = 0.02f),
                            Color.Transparent
                        ),
                        startY = padTop,
                        endY = size.height - padBottom
                    )
                )

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(
                        width = 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // Selected vertical guide & luminous ring
            val activeCoord = coords[selectedIndex]
            drawLine(
                color = colors.inkSecondary.copy(alpha = 0.30f),
                start = Offset(activeCoord.x, padTop),
                end = Offset(activeCoord.x, size.height - padBottom),
                strokeWidth = 1.dp.toPx()
            )

            drawCircle(
                color = lineColor.copy(alpha = 0.22f),
                radius = 9.dp.toPx(),
                center = activeCoord
            )
            drawCircle(
                color = colors.bgCanvas,
                radius = 5.dp.toPx(),
                center = activeCoord
            )
            drawCircle(
                color = lineColor,
                radius = 3.5.dp.toPx(),
                center = activeCoord
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().label,
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = colors.inkSecondary
            )
            if (points.size >= 3) {
                Text(
                    text = points[points.size / 2].label,
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = colors.inkSecondary
                )
            }
            Text(
                text = if (points.size > 1) points.last().label else Formatters.formatCompactAmount(points.first().cumulativeBalance),
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = colors.inkSecondary
            )
        }
    }
}
