package com.platitalk.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionSheet(
    subscription: Subscription?,
    onDismiss: () -> Unit,
    onSave: (Subscription) -> Unit,
    onDelete: ((Subscription) -> Unit)? = null
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var description by remember(subscription?.id) { mutableStateOf(subscription?.description ?: "") }
    var category by remember(subscription?.id) { mutableStateOf(subscription?.category ?: "Suscripciones") }
    var amountText by remember(subscription?.id) {
        mutableStateOf(subscription?.amount?.takeIf { it > 0 }?.toString() ?: "")
    }
    var dayText by remember(subscription?.id) {
        mutableStateOf((subscription?.dayOfMonth ?: LocalDate.now().dayOfMonth).toString())
    }
    var billingTime by remember(subscription?.id) { mutableStateOf(subscription?.billingTime ?: "09:00") }
    var active by remember(subscription?.id) { mutableStateOf(subscription?.active ?: true) }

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
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (subscription == null || subscription.id == 0L) "Nuevo gasto fijo" else "Editar gasto fijo",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                if (subscription != null && subscription.id != 0L && onDelete != null) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                haptics.warning()
                                onDelete(subscription)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.Trash,
                            contentDescription = "Eliminar",
                            tint = colors.danger,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Eliminar",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.danger
                        )
                    }
                }
            }

            GlassInputField(
                label = "Nombre (ej. Arriendo, Internet, Spotify)",
                value = description,
                onValueChange = { description = it }
            )

            GlassInputField(
                label = "Monto mensual (COP)",
                value = amountText,
                onValueChange = { input -> amountText = input.filter { it.isDigit() } },
                keyboardType = KeyboardType.Number,
                isTabular = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassInputField(
                    label = "Día de cobro (1–31)",
                    value = dayText,
                    onValueChange = { input -> dayText = input.filter { it.isDigit() }.take(2) },
                    keyboardType = KeyboardType.Number,
                    isTabular = true,
                    modifier = Modifier.weight(1f)
                )
                GlassInputField(
                    label = "Hora (HH:mm)",
                    value = billingTime,
                    onValueChange = { billingTime = it },
                    isTabular = true,
                    modifier = Modifier.weight(1f)
                )
            }

            GlassInputField(
                label = "Categoría (ej. Servicios, Suscripciones)",
                value = category,
                onValueChange = { category = it }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.glassBg)
                    .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cobro automático activo",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Pausa sin perder tu configuración mensual",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
                Switch(
                    checked = active,
                    onCheckedChange = {
                        haptics.toggle()
                        active = it
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.primaryInk,
                        checkedTrackColor = colors.primaryBg,
                        uncheckedThumbColor = colors.inkSecondary,
                        uncheckedTrackColor = colors.hairline
                    )
                )
            }

            val parsedAmount = amountText.toLongOrNull() ?: 0L
            val parsedDay = dayText.toIntOrNull() ?: 0
            val valid = description.isNotBlank() && parsedAmount > 0L && parsedDay in 1..31 &&
                billingTime.matches(Regex("^\\d{2}:\\d{2}$"))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(if (valid) colors.primaryBg else colors.primaryBg.copy(alpha = 0.3f))
                    .clickable(enabled = valid) {
                        haptics.success()
                        val updated = (subscription ?: Subscription(
                            description = description.trim(),
                            amount = parsedAmount,
                            dayOfMonth = parsedDay
                        )).copy(
                            description = description.trim(),
                            category = category.trim().ifBlank { "Suscripciones" },
                            amount = parsedAmount,
                            dayOfMonth = parsedDay,
                            billingTime = billingTime.trim(),
                            active = active
                        )
                        onSave(updated)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Guardar gasto fijo",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryInk
                )
            }
        }
    }
}
