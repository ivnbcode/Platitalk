package com.platitalk.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.BudgetStatus
import com.platitalk.app.domain.model.MonthlyBudgetSnapshot
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.tabularNumbers

/**
 * Compact Liquid Glass budget summary card rendered on HomeScreen ONLY once
 * the user has unlocked the progressive budget achievement.
 */
@Composable
fun BudgetSummaryCard(
    snapshot: MonthlyBudgetSnapshot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val available = snapshot.availableToSpend
    val confidence = snapshot.confidence

    val statusColor = when (snapshot.globalStatus) {
        BudgetStatus.ON_TRACK -> colors.income
        BudgetStatus.WARNING -> Color(0xFFD97706)
        BudgetStatus.EXCEEDED -> colors.danger
    }

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                haptics.navClick()
                onClick()
            },
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = PlatitalkIcons.Target,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Disponible real",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.inkPrimary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.glassBgStrong)
                        .border(1.dp, colors.hairline, CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${confidence.tier.label} · ${confidence.score}%",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = colors.inkSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = Formatters.formatAmount(available.availablePerWeek),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                        color = if (available.availableTotal >= 0L) colors.inkPrimary else colors.danger
                    )
                    Text(
                        text = "por semana · ${Formatters.formatAmount(available.availableTotal)} libre este mes",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = PlatitalkIcons.ChevronRight,
                    contentDescription = "Ver presupuesto",
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Progress bar with today's pace indicator
            val clampedProgress = snapshot.globalProgressRatio.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(colors.hairline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clampedProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(statusColor)
                )
            }

            if (snapshot.coachMessage.body.isNotBlank()) {
                Text(
                    text = snapshot.coachMessage.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
