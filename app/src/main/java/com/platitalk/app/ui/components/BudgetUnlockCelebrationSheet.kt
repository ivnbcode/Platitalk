package com.platitalk.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.MonthlyBudgetSnapshot
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.tabularNumbers

/**
 * One-time Liquid Glass surprise celebration modal displayed when the user unlocks
 * the Progressive Budget achievement after their first month of records.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetUnlockCelebrationSheet(
    snapshot: MonthlyBudgetSnapshot,
    onDismiss: () -> Unit,
    onExploreBudget: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val confidence = snapshot.confidence
    val available = snapshot.availableToSpend

    LaunchedEffect(Unit) {
        haptics.success()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassSheetBg,
        contentColor = colors.inkPrimary,
        scrimColor = colors.glassSheetScrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.inkSecondary.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colors.income.copy(alpha = 0.14f))
                    .border(1.2.dp, colors.income.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = PlatitalkIcons.Trophy,
                    contentDescription = "Logro desbloqueado",
                    tint = colors.income,
                    modifier = Modifier.size(30.dp)
                )
            }

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.glassBgStrong)
                    .border(1.dp, colors.hairline, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "LOGRO SORPRESA DESBLOQUEADO",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.income
                )
            }

            Text(
                text = "¡Tu Presupuesto Inteligente está listo!",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.inkPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Gracias a tu constancia durante este primer mes, Platitalk aprendió tus hábitos y armó un presupuesto automático con disponible semanal y coach financiero.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )

            // Snapshot preview capsule
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.glassBg)
                    .border(1.dp, colors.hairline, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Nivel inicial de confianza",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                    Text(
                        text = "Nivel ${confidence.tier.level} · ${confidence.tier.label} (${confidence.score}%)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                        color = colors.inkPrimary
                    )
                }

                GlassHairlineHorizontal()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Disponible real sugerido",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                        Text(
                            text = "${Formatters.formatAmount(available.availablePerWeek)} / semana",
                            style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                            color = colors.inkSecondary
                        )
                    }
                    Text(
                        text = Formatters.formatAmount(available.availableTotal),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                        color = if (available.availableTotal >= 0L) colors.income else colors.danger
                    )
                }
            }

            Text(
                text = "Sigue registrando cada semana para subir tu confianza hasta Nivel Maestro (100%).",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(colors.primaryBg)
                    .clickable {
                        haptics.success()
                        onExploreBudget()
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Explorar mi presupuesto",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryInk
                )
            }
        }
    }
}
