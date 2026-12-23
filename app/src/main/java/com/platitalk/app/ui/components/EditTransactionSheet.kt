package com.platitalk.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.tabularNumbers
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionSheet(
    transaction: Transaction,
    existingCategories: List<String>,
    onDismiss: () -> Unit,
    onSave: (Transaction, createMonthlySubscription: Boolean, subscriptionDay: Int) -> Unit,
    onDelete: (Transaction) -> Unit
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember(transaction.id) { mutableStateOf(transaction.type) }
    var description by remember(transaction.id) { mutableStateOf(transaction.description) }
    var amountText by remember(transaction.id) { mutableStateOf(transaction.amount.toString()) }
    var category by remember(transaction.id) { mutableStateOf(transaction.category) }
    var date by remember(transaction.id) { mutableStateOf(transaction.date) }
    var time by remember(transaction.id) { mutableStateOf(transaction.time) }
    var ignored by remember(transaction.id) { mutableStateOf(transaction.ignored) }
    var repeatMonthly by remember(transaction.id) { mutableStateOf(false) }

    val dayOfMonth = remember(date) {
        runCatching { LocalDate.parse(date).dayOfMonth }.getOrDefault(LocalDate.now().dayOfMonth)
    }

    val suggestedCategories = remember(existingCategories) {
        (existingCategories + listOf("Comida", "Transporte", "Mercado", "Suscripciones", "Servicios", "Salud", "Salario", "Subsidios"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (transaction.id == 0L) "Nuevo movimiento" else "Editar movimiento",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.inkPrimary
                )
                if (transaction.id != 0L) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                haptics.warning()
                                onDelete(transaction)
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

            // Type selector
            SlidingSegmentedControl(
                options = TransactionType.entries,
                selected = type,
                labelProvider = { it.csvLabel },
                onSelect = { type = it },
                embedded = true
            )

            // Amount field with inline calculator operators (+, −, ×, ÷, %, =)
            AmountExpressionField(
                label = "Monto (${transaction.currency})",
                value = amountText,
                onValueChange = { amountText = it },
                allowNegativeResult = false
            )

            // Description field
            GlassInputField(
                label = "Descripción",
                value = description,
                onValueChange = { description = it }
            )

            // Category field + quick chips
            GlassInputField(
                label = "Categoría (texto o emoji)",
                value = category,
                onValueChange = { category = it }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestedCategories.forEach { chip ->
                    val selected = chip.equals(category.trim(), ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) colors.primaryBg else colors.glassBg)
                            .border(1.dp, if (selected) colors.primaryBg else colors.hairline, CircleShape)
                            .clickable {
                                haptics.tick()
                                category = chip
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = chip,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colors.primaryInk else colors.inkSecondary
                        )
                    }
                }
            }

            // Date & Time row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassInputField(
                    label = "Fecha (YYYY-MM-DD)",
                    value = date,
                    onValueChange = { date = it },
                    modifier = Modifier.weight(1.2f),
                    isTabular = true
                )
                GlassInputField(
                    label = "Hora (HH:mm)",
                    value = time,
                    onValueChange = { time = it },
                    modifier = Modifier.weight(0.8f),
                    isTabular = true
                )
            }

            // Ignored toggle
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
                        text = "Ignorar en balance y gráficos",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Se conserva en el historial y CSV",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
                Switch(
                    checked = ignored,
                    onCheckedChange = {
                        haptics.toggle()
                        ignored = it
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.primaryInk,
                        checkedTrackColor = colors.primaryBg,
                        uncheckedThumbColor = colors.inkSecondary,
                        uncheckedTrackColor = colors.hairline
                    )
                )
            }

            // Optional recurring monthly subscription toggle for expenses not already linked
            if (type == TransactionType.GASTO && transaction.subscriptionId == null) {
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
                            text = "Repetir automáticamente cada mes el día $dayOfMonth",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Crea una suscripción mensual 100% offline",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary
                        )
                    }
                    Switch(
                        checked = repeatMonthly,
                        onCheckedChange = {
                            haptics.toggle()
                            repeatMonthly = it
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.primaryInk,
                            checkedTrackColor = colors.primaryBg,
                            uncheckedThumbColor = colors.inkSecondary,
                            uncheckedTrackColor = colors.hairline
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            val parsedAmount = com.platitalk.app.domain.nlp.MathExpressionEvaluator.evaluateExpression(amountText)
                ?: amountText.toLongOrNull()
                ?: 0L
            val isValid = parsedAmount > 0L && description.isNotBlank() &&
                date.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) &&
                time.matches(Regex("^\\d{2}:\\d{2}$"))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(if (isValid) colors.primaryBg else colors.primaryBg.copy(alpha = 0.3f))
                    .clickable(enabled = isValid) {
                        haptics.success()
                        val updated = transaction.copy(
                            type = type,
                            description = description.trim(),
                            category = category.trim().ifBlank { "General" },
                            amount = parsedAmount,
                            date = date.trim(),
                            time = time.trim(),
                            ignored = ignored
                        )
                        onSave(updated, repeatMonthly, dayOfMonth)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Guardar cambios",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryInk
                )
            }
        }
    }
}

@Composable
internal fun GlassInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isTabular: Boolean = false
) {
    val colors = PlatitalkTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.glassBg)
                .border(1.dp, colors.hairline, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            val baseStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.inkPrimary)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = if (isTabular) baseStyle.tabularNumbers() else baseStyle,
                cursorBrush = SolidColor(colors.inkPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
