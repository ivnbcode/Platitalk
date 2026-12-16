package com.platitalk.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass

@Composable
fun <T> SlidingSegmentedControl(
    options: List<T>,
    selected: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 42.dp
) {
    if (options.isEmpty()) return
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val density = LocalDensity.current
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .liquidGlass(shape = CircleShape, strong = false, elevation = 3.dp)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val segmentWidthPx = with(density) { segmentWidth.toPx() }
        val animatedPosition by animateFloatAsState(
            targetValue = selectedIndex.toFloat(),
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = 380f
            ),
            label = "segment_thumb_pos"
        )

        val thumbBorderBrush = remember(colors.glassSpecularBright, colors.glassSpecularBottom) {
            Brush.verticalGradient(
                colors = listOf(colors.glassSpecularBright, colors.glassSpecularBottom)
            )
        }
        val thumbSheenBrush = remember(colors.glassInnerSheen) {
            Brush.verticalGradient(
                colors = listOf(colors.glassInnerSheen, Color.Transparent)
            )
        }

        // Pure GPU-translated liquid crystal thumb with subtle elastic stretch (zero relayouts at 120 Hz)
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val travel = kotlin.math.abs(animatedPosition - selectedIndex.toFloat()).coerceIn(0f, 1f)
                    translationX = animatedPosition * segmentWidthPx
                    scaleX = 1f + (travel * 0.065f)
                    scaleY = 1f - (travel * 0.03f)
                }
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = colors.glassShadow,
                    spotColor = colors.glassShadow
                )
                .clip(CircleShape)
                .background(colors.glassLensBg)
                .background(thumbSheenBrush)
                .border(0.95.dp, thumbBorderBrush, CircleShape)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEach { option ->
                val isSelected = option == selected
                val interactionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            if (!isSelected) haptics.tick()
                            onSelect(option)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelProvider(option),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
