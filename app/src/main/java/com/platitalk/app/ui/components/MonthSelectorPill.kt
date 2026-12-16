package com.platitalk.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.liquidPressScale
import java.time.YearMonth

/**
 * Compact Liquid Glass month selector pill (‹ Diciembre 2026 ›) with optional "Todo" toggle.
 */
@Composable
fun MonthSelectorPill(
    selectedMonth: YearMonth?,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    canGoNext: Boolean,
    onToggleAllTime: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val isAllTime = selectedMonth == null

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .liquidGlass(shape = CircleShape, strong = false, elevation = 3.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val prevInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .liquidPressScale(prevInteraction, pressedScale = 0.88f)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = prevInteraction,
                        indication = null
                    ) {
                        haptics.tick()
                        onPreviousMonth()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = PlatitalkIcons.ChevronLeft,
                    contentDescription = "Mes anterior",
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedContent(
                targetState = selectedMonth,
                transitionSpec = {
                    val target = targetState
                    val initial = initialState
                    val forward = target != null && initial != null && target.isAfter(initial)
                    val offset = if (forward) 1 else -1
                    (fadeIn(tween(150)) + slideInHorizontally(tween(180)) { it / 5 * offset }) togetherWith
                        (fadeOut(tween(120)) + slideOutHorizontally(tween(150)) { -it / 5 * offset })
                },
                label = "month_label_transition"
            ) { month ->
                Text(
                    text = month?.let { Formatters.formatMonthLabel(it) } ?: "Todo el historial",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkPrimary
                )
            }

            val nextInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .alpha(if (canGoNext) 1f else 0.30f)
                    .liquidPressScale(nextInteraction, pressedScale = 0.88f)
                    .clip(CircleShape)
                    .clickable(
                        enabled = canGoNext,
                        interactionSource = nextInteraction,
                        indication = null
                    ) {
                        haptics.tick()
                        onNextMonth()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = PlatitalkIcons.ChevronRight,
                    contentDescription = "Mes siguiente",
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (onToggleAllTime != null) {
            val allInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .liquidPressScale(allInteraction, pressedScale = 0.94f)
                    .liquidGlass(shape = CircleShape, strong = isAllTime, elevation = 3.dp)
                    .then(
                        if (isAllTime) Modifier.background(colors.glassLensBg) else Modifier
                    )
                    .clickable(
                        interactionSource = allInteraction,
                        indication = null
                    ) {
                        haptics.tick()
                        onToggleAllTime()
                    }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isAllTime) "Mes" else "Todo",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isAllTime) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isAllTime) colors.inkPrimary else colors.inkSecondary
                )
            }
        }
    }
}
