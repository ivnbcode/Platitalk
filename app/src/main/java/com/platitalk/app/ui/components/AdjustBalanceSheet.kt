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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.tabularNumbers
import kotlin.math.abs

/**
 * Guilt-free balance reconciliation sheet ("Ajustar saldo").
 * Available from Day 1 with zero budget spoilers so users never abandon the app
 * after forgetting to log expenses for a few days.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustBalanceSheet(
    currentBalance: Long,
    periodLabel: String,
    onDismiss: () -> Unit,
    onConfirmRealBalance: (Long) -> Unit
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var realBalanceText by remember { mutableStateOf("") }
    var isNegative by remember { mutableStateOf(false) }

    val rawAbs = realBalanceText.toLongOrNull()
    val parsedRealBalance = rawAbs?.let { if (isNegative) -it else it }
    val diff = parsedRealBalance?.let { currentBalance - it }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.glassBgStrong)
                        .border(1.dp, colors.hairline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PlatitalkIcons.Scale,
                        contentDescription = null,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Ajustar saldo sin estrés",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "¿Olvidaste anotar unos días? Cuadramos la diferencia en un toque.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.glassBg)
                    .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saldo en Platitalk ($periodLabel)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
                Text(
                    text = Formatters.formatAmount(currentBalance),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                    color = colors.inkPrimary
                )
            }

            GlassInputField(
                label = "¿Cuánto dinero tienes realmente hoy? (COP)",
                value = realBalanceText,
                onValueChange = { input ->
                    if (input.startsWith("-")) {
                        isNegative = true
                    }
                    realBalanceText = input.filter { it.isDigit() }.take(12)
                },
                keyboardType = KeyboardType.Number,
                isTabular = true
            )

            // Live reconciliation preview
            if (diff != null) {
                val previewText = when {
                    diff == 0L -> "Tu saldo ya coincide exactamente con Platitalk."
                    diff > 0L -> "Se registrará un gasto de ${Formatters.formatAmount(diff)} en «Sin registrar» para cuadrar tu saldo."
                    else -> "Se registrará un ingreso de ${Formatters.formatAmount(abs(diff))} en «Ajuste de saldo»."
                }
                val accentColor = when {
                    diff == 0L -> colors.inkSecondary
                    diff > 0L -> colors.inkPrimary
                    else -> colors.income
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.glassBgStrong)
                        .border(1.dp, colors.hairline, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            val canSubmit = parsedRealBalance != null && diff != null && diff != 0L
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(if (canSubmit) colors.primaryBg else colors.primaryBg.copy(alpha = 0.3f))
                    .clickable(enabled = canSubmit) {
                        haptics.success()
                        parsedRealBalance?.let(onConfirmRealBalance)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Cuadrar saldo ahora",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryInk
                )
            }
        }
    }
}
