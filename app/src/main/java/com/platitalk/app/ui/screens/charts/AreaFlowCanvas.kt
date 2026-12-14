package com.platitalk.app.ui.screens.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.FlowPoint
import com.platitalk.app.ui.theme.PlatitalkTheme
import kotlin.math.abs

@Composable
fun AreaFlowCanvas(
    points: List<FlowPoint>,
    selectedDate: String?,
    onSelectPoint: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(168.dp)
            .pointerInput(points) {
                detectTapGestures { tapOffset ->
                    if (points.isEmpty()) return@detectTapGestures
                    val horizontalPad = 14.dp.toPx()
                    val usableWidth = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
                    val nearest = points.indices.minByOrNull { idx ->
                        val x = if (points.size == 1) {
                            size.width / 2f
                        } else {
                            horizontalPad + usableWidth * (idx.toFloat() / (points.size - 1).toFloat())
                        }
                        abs(tapOffset.x - x)
                    }
                    if (nearest != null) {
                        onSelectPoint(points[nearest].date)
                    }
                }
            }
    ) {
        if (points.isEmpty()) return@Canvas

        val horizontalPad = 14.dp.toPx()
        val topPad = 16.dp.toPx()
        val bottomPad = 18.dp.toPx()
        val usableWidth = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
        val usableHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val minVal = minOf(0L, points.minOf { it.cumulativeBalance })
        val maxVal = maxOf(0L, points.maxOf { it.cumulativeBalance })
        val span = (maxVal - minVal).coerceAtLeast(1L).toFloat()

        fun mapY(value: Long): Float {
            val fraction = (value - minVal).toFloat() / span
            return topPad + usableHeight * (1f - fraction)
        }

        // Subtle zero baseline hairline
        val zeroY = mapY(0L)
        drawLine(
            color = colors.hairline,
            start = Offset(horizontalPad, zeroY),
            end = Offset(size.width - horizontalPad, zeroY),
            strokeWidth = 1.dp.toPx()
        )

        val offsets = points.mapIndexed { idx, pt ->
            val x = if (points.size == 1) {
                size.width / 2f
            } else {
                horizontalPad + usableWidth * (idx.toFloat() / (points.size - 1).toFloat())
            }
            Offset(x, mapY(pt.cumulativeBalance))
        }

        val strokeColor = if ((points.lastOrNull()?.cumulativeBalance ?: 0L) >= 0L) {
            colors.income
        } else {
            colors.inkPrimary
        }

        if (offsets.size >= 2) {
            val linePath = Path().apply {
                moveTo(offsets.first().x, offsets.first().y)
                for (i in 0 until offsets.lastIndex) {
                    val p0 = offsets[i]
                    val p1 = offsets[i + 1]
                    val controlX = (p0.x + p1.x) / 2f
                    cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(offsets.last().x, size.height - bottomPad)
                lineTo(offsets.first().x, size.height - bottomPad)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        strokeColor.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    startY = topPad,
                    endY = size.height - bottomPad
                )
            )

            drawPath(
                path = linePath,
                color = strokeColor,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Draw selectable nodes
        offsets.forEachIndexed { idx, offset ->
            val pt = points[idx]
            val isSelected = pt.date == selectedDate
            if (isSelected) {
                drawLine(
                    color = colors.hairline,
                    start = Offset(offset.x, topPad),
                    end = Offset(offset.x, size.height - bottomPad),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = strokeColor.copy(alpha = 0.22f),
                    radius = 9.dp.toPx(),
                    center = offset
                )
                drawCircle(
                    color = strokeColor,
                    radius = 4.5.dp.toPx(),
                    center = offset
                )
                drawCircle(
                    color = colors.bgCanvas,
                    radius = 2.dp.toPx(),
                    center = offset
                )
            } else {
                drawCircle(
                    color = strokeColor.copy(alpha = 0.7f),
                    radius = 2.8.dp.toPx(),
                    center = offset
                )
            }
        }
    }
}
