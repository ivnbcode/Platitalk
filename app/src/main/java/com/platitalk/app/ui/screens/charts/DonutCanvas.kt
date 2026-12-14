package com.platitalk.app.ui.screens.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.CategoryBreakdown
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.tabularNumbers
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun DonutCanvas(
    breakdowns: List<CategoryBreakdown>,
    selectedCategory: String?,
    centerLabelDefault: String,
    onSelectCategory: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val palette = colors.chartPalette
    val totalAmount = remember(breakdowns) { breakdowns.sumOf { it.totalAmount } }
    val selectedBreakdown = remember(breakdowns, selectedCategory) {
        breakdowns.firstOrNull { it.category == selectedCategory }
    }

    val sweepProgress = remember(breakdowns) { Animatable(0f) }
    LaunchedEffect(breakdowns) {
        sweepProgress.snapTo(0f)
        sweepProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    // Precompute angle ranges for accurate tap detection
    val slices = remember(breakdowns, totalAmount) {
        if (totalAmount <= 0L) emptyList()
        else {
            var currentAngle = -90f
            breakdowns.mapIndexed { index, item ->
                val sweep = (item.totalAmount.toFloat() / totalAmount.toFloat()) * 360f
                val slice = DonutSlice(
                    breakdown = item,
                    startAngle = currentAngle,
                    sweepAngle = sweep,
                    color = palette[index % palette.size]
                )
                currentAngle += sweep
                slice
            }
        }
    }

    Box(
        modifier = modifier.size(204.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(204.dp)
                .pointerInput(slices) {
                    detectTapGestures { tapOffset ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = tapOffset.x - center.x
                        val dy = tapOffset.y - center.y
                        val distance = hypot(dx, dy)
                        val outerRadius = size.width / 2f
                        val innerRadius = outerRadius * 0.48f

                        if (distance < innerRadius) {
                            onSelectCategory(null)
                            return@detectTapGestures
                        }
                        if (distance > outerRadius) return@detectTapGestures

                        // Convert atan2 angle to start from -90 deg (top) clockwise in [0, 360)
                        var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                        angleDeg = (angleDeg + 450f) % 360f

                        val hit = slices.firstOrNull { slice ->
                            val relStart = (slice.startAngle + 450f) % 360f
                            val relEnd = relStart + slice.sweepAngle
                            angleDeg >= relStart && angleDeg <= relEnd
                        }
                        onSelectCategory(hit?.breakdown?.category)
                    }
                }
        ) {
            val baseStroke = 22.dp.toPx()
            val selectedStroke = 28.dp.toPx()
            val padding = selectedStroke / 2f + 4.dp.toPx()
            val arcSize = Size(size.width - padding * 2f, size.height - padding * 2f)
            val topLeft = Offset(padding, padding)

            if (slices.isEmpty()) {
                drawArc(
                    color = colors.hairline,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke)
                )
            } else {
                val gap = if (slices.size > 1) 2.2f else 0f
                slices.forEach { slice ->
                    val isSelected = selectedCategory == slice.breakdown.category
                    val alpha = when {
                        selectedCategory == null -> 1f
                        isSelected -> 1f
                        else -> 0.28f
                    }
                    val drawSweep = ((slice.sweepAngle - gap).coerceAtLeast(1.5f)) * sweepProgress.value
                    drawArc(
                        color = slice.color.copy(alpha = alpha),
                        startAngle = slice.startAngle + gap / 2f,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isSelected) selectedStroke else baseStroke,
                            cap = StrokeCap.Butt
                        )
                    )
                }
            }
        }

        // Dynamic center readout
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = selectedBreakdown?.category ?: centerLabelDefault,
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = Formatters.formatAmount(selectedBreakdown?.totalAmount ?: totalAmount),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                color = colors.inkPrimary,
                maxLines = 1
            )
            if (selectedBreakdown != null) {
                Text(
                    text = "${"%.1f".format(selectedBreakdown.percentage)}%",
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = colors.inkSecondary
                )
            }
        }
    }
}

private data class DonutSlice(
    val breakdown: CategoryBreakdown,
    val startAngle: Float,
    val sweepAngle: Float,
    val color: androidx.compose.ui.graphics.Color
)
