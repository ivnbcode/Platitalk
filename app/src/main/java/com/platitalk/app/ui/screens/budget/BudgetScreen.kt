package com.platitalk.app.ui.screens.budget

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.BudgetCoachMood
import com.platitalk.app.domain.model.BudgetConfidenceTier
import com.platitalk.app.domain.model.BudgetMacroCategory
import com.platitalk.app.domain.model.BudgetStatus
import com.platitalk.app.domain.model.CategoryBudget
import com.platitalk.app.ui.components.GlassHairlineHorizontal
import com.platitalk.app.ui.components.GlassHairlineVertical
import com.platitalk.app.ui.components.GlassInputField
import com.platitalk.app.ui.components.LiquidGlassCard
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.liquidPressScale
import com.platitalk.app.ui.theme.tabularNumbers

@Composable
fun BudgetScreen(
    uiState: BudgetUiState,
    onSaveCategoryLimit: (BudgetMacroCategory, Long) -> Unit,
    onResetCategoryLimit: (BudgetMacroCategory) -> Unit,
    onSaveSavingsGoal: (Long) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val snapshot = uiState.snapshot
    val confidence = snapshot.confidence
    val available = snapshot.availableToSpend

    var showConfidenceDetails by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryBudget?>(null) }
    var showSavingsGoalSheet by remember { mutableStateOf(false) }

    val warningColor = Color(0xFFD97706)
    val globalAccent = when (snapshot.globalStatus) {
        BudgetStatus.ON_TRACK -> colors.income
        BudgetStatus.WARNING -> warningColor
        BudgetStatus.EXCEEDED -> colors.danger
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    com.platitalk.app.ui.theme.FrostedTopBarLayout(
        listState = listState,
        headerHeight = 64.dp,
        modifier = modifier,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Presupuesto",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = Formatters.formatMonthLabel(snapshot.yearMonth),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Interactive confidence pill
                    val confidenceInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .liquidPressScale(confidenceInteraction, pressedScale = 0.94f)
                            .liquidGlass(
                                shape = CircleShape,
                                strong = false,
                                elevation = 3.dp,
                                interactionSource = confidenceInteraction
                            )
                            .clickable(
                                interactionSource = confidenceInteraction,
                                indication = null
                            ) {
                                haptics.tick()
                                showConfidenceDetails = !showConfidenceDetails
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.Trophy,
                            contentDescription = "Confianza",
                            tint = if (confidence.tier == BudgetConfidenceTier.MASTER) colors.income else colors.inkPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${confidence.tier.label} · ${confidence.score}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                            color = colors.inkPrimary
                        )
                    }

                    val settingsInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidPressScale(settingsInteraction, pressedScale = 0.91f)
                            .liquidGlass(
                                shape = CircleShape,
                                strong = false,
                                elevation = 3.dp,
                                interactionSource = settingsInteraction
                            )
                            .clickable(
                                interactionSource = settingsInteraction,
                                indication = null
                            ) {
                                haptics.navClick()
                                onSettingsClick()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.Settings,
                            contentDescription = "Ajustes",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    ) { topContentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = topContentPadding,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

        // Confidence progression card (motivational path to Master 100%)
        item(key = "confidence_card") {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.tick()
                        showConfidenceDetails = !showConfidenceDetails
                    },
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Confianza Nivel ${confidence.tier.level} · ${confidence.tier.label}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.inkPrimary
                            )
                            Text(
                                text = confidence.tier.headline,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                        Text(
                            text = "${confidence.score}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold).tabularNumbers(),
                            color = if (confidence.score >= 80) colors.income else colors.inkPrimary
                        )
                    }

                    // 4-step confidence bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(colors.hairline)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((confidence.score / 100f).coerceIn(0.05f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    if (confidence.score >= 80) colors.income else colors.primaryBg
                                )
                        )
                    }

                    // Tier labels row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val tiers = listOf(
                            BudgetConfidenceTier.CALIBRATING,
                            BudgetConfidenceTier.IN_FOCUS,
                            BudgetConfidenceTier.PRECISE,
                            BudgetConfidenceTier.MASTER
                        )
                        tiers.forEach { t ->
                            val reached = confidence.tier.level >= t.level
                            Text(
                                text = t.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (t == confidence.tier) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (reached) colors.inkPrimary else colors.inkSecondary.copy(alpha = 0.55f)
                            )
                        }
                    }

                    Text(
                        text = confidence.motivationHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )

                    AnimatedVisibility(visible = showConfidenceDetails) {
                        Column(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GlassHairlineHorizontal()
                            Spacer(modifier = Modifier.height(2.dp))
                            DetailRow(
                                label = "Meses con actividad constante",
                                value = "${confidence.completedActiveMonths} de 6 para Maestro"
                            )
                            DetailRow(
                                label = "Días registrados (últimos 30 días)",
                                value = "${confidence.activeDaysLast30} de 18 ideales"
                            )
                            DetailRow(
                                label = "Ingresos detectados",
                                value = if (confidence.hasIncomeData) "Sí (+5%)" else "Pendiente (+5%)"
                            )
                            DetailRow(
                                label = "Gastos fijos identificados",
                                value = if (confidence.hasFixedExpenses) "Sí (+5%)" else "Pendiente (+5%)"
                            )
                        }
                    }
                }
            }
        }

        // Hero Card: Disponible Real (Monthly + Weekly + Daily)
        item(key = "available_hero") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                strong = true,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (available.isProjectedIncome) {
                                "Disponible real (estimado)"
                            } else {
                                "Disponible real este mes"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                        Text(
                            text = "${available.remainingDaysInMonth} días restantes",
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = colors.inkSecondary
                        )
                    }

                    Text(
                        text = Formatters.formatAmount(available.availableTotal),
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                        color = if (available.availableTotal >= 0L) colors.inkPrimary else colors.danger,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Weekly & Daily split capsule
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.glassBg)
                            .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
                            .padding(vertical = 11.dp, horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Libre por semana",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                            Text(
                                text = Formatters.formatAmount(available.availablePerWeek),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                                color = if (available.availablePerWeek >= 0L) colors.income else colors.danger
                            )
                        }
                        GlassHairlineVertical(
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .height(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Libre hoy / día",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                            Text(
                                text = Formatters.formatAmount(available.availablePerDay),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                                color = if (available.availablePerDay >= 0L) colors.inkPrimary else colors.danger
                            )
                        }
                    }

                    GlassHairlineHorizontal()

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailRow(
                            label = if (available.isProjectedIncome) "Ingreso base proyectado" else "Ingresos del mes",
                            value = Formatters.formatAmount(available.effectiveIncomeBase)
                        )
                        DetailRow(
                            label = "Gastos registrados",
                            value = Formatters.formatSignedExpense(available.spentSoFar)
                        )
                        DetailRow(
                            label = "Fijos pendientes (${snapshot.pendingFixedSubscriptions.size})",
                            value = if (available.pendingFixedExpenses > 0L) {
                                Formatters.formatSignedExpense(available.pendingFixedExpenses)
                            } else {
                                "$0"
                            }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptics.navClick()
                                    showSavingsGoalSheet = true
                                }
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Meta de ahorro mensual (toca para editar)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                            Text(
                                text = if (available.savingsGoal > 0L) {
                                    Formatters.formatAmount(available.savingsGoal)
                                } else {
                                    "Definir"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                                color = colors.inkPrimary
                            )
                        }
                    }
                }
            }
        }

        // Coach Financiero card (praise / warning / scold + streak)
        item(key = "coach_card") {
            val moodAccent = when (snapshot.coachMessage.mood) {
                BudgetCoachMood.CELEBRATION, BudgetCoachMood.PRAISE -> colors.income
                BudgetCoachMood.WARNING -> warningColor
                BudgetCoachMood.SCOLD -> colors.danger
                BudgetCoachMood.NEUTRAL -> colors.inkPrimary
            }
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = snapshot.coachMessage.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = moodAccent
                        )
                        if (snapshot.streakMonthsMet > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.income.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Racha: ${snapshot.streakMonthsMet} ${if (snapshot.streakMonthsMet == 1) "mes" else "meses"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.income
                                )
                            }
                        }
                    }
                    Text(
                        text = snapshot.coachMessage.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkPrimary
                    )

                    Spacer(modifier = Modifier.height(2.dp))
                    PaceProgressBar(
                        progressRatio = snapshot.globalProgressRatio,
                        expectedMonthPace = snapshot.expectedMonthPace,
                        barColor = globalAccent
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Gastado: ${Formatters.formatAmount(snapshot.totalSpent)}",
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = colors.inkSecondary
                        )
                        Text(
                            text = "Meta: ${Formatters.formatAmount(snapshot.totalBudgetLimit)}",
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        }

        // Section label for the 6 macro-categories
        item(key = "macro_section_title") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tus 6 categorías de presupuesto",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.inkSecondary
                )
                Text(
                    text = "Toca para ajustar tope",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }
        }

        items(
            items = snapshot.categories,
            key = { it.macroCategory.key }
        ) { cat ->
            val catColor = when (cat.status) {
                BudgetStatus.ON_TRACK -> colors.income
                BudgetStatus.WARNING -> warningColor
                BudgetStatus.EXCEEDED -> colors.danger
            }

            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.navClick()
                        editingCategory = cat
                    },
                contentPadding = PaddingValues(15.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = cat.macroCategory.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.inkPrimary
                                )
                                if (cat.isCustomOverride) {
                                    Text(
                                        text = "Personalizado",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                            Text(
                                text = cat.macroCategory.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatAmount(cat.spentAmount),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                                color = if (cat.status == BudgetStatus.EXCEEDED) colors.danger else colors.inkPrimary
                            )
                            Text(
                                text = "de ${Formatters.formatAmount(cat.effectiveLimit)}",
                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                color = colors.inkSecondary
                            )
                        }
                    }

                    PaceProgressBar(
                        progressRatio = cat.progressRatio,
                        expectedMonthPace = snapshot.expectedMonthPace,
                        barColor = catColor
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val statusText = when {
                            cat.remainingAmount < 0L -> "Te pasaste por ${Formatters.formatAmount(-cat.remainingAmount)}"
                            cat.effectiveLimit <= 0L -> "Sin tope asignado aún"
                            else -> "Quedan ${Formatters.formatAmount(cat.remainingAmount)}"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = if (cat.remainingAmount < 0L) colors.danger else colors.inkSecondary
                        )
                        Text(
                            text = "${(cat.progressRatio * 100f).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                            color = catColor
                        )
                    }
                }
            }
        }
        }
    }

    // Edit category limit sheet
    editingCategory?.let { cat ->
        BudgetAmountEditorSheet(
            title = "Tope de ${cat.macroCategory.label}",
            subtitle = "Sugerido automático: ${Formatters.formatAmount(cat.suggestedLimit)}",
            initialAmount = cat.effectiveLimit,
            showResetButton = cat.isCustomOverride,
            onDismiss = { editingCategory = null },
            onSave = { newAmount ->
                onSaveCategoryLimit(cat.macroCategory, newAmount)
                editingCategory = null
            },
            onReset = {
                onResetCategoryLimit(cat.macroCategory)
                editingCategory = null
            }
        )
    }

    // Edit monthly savings goal sheet
    if (showSavingsGoalSheet) {
        BudgetAmountEditorSheet(
            title = "Meta de ahorro mensual",
            subtitle = "Se aparta automáticamente de tu Disponible real del mes.",
            initialAmount = available.savingsGoal,
            showResetButton = available.savingsGoal > 0L,
            resetLabel = "Quitar meta de ahorro",
            onDismiss = { showSavingsGoalSheet = false },
            onSave = { amount ->
                onSaveSavingsGoal(amount)
                showSavingsGoalSheet = false
            },
            onReset = {
                onSaveSavingsGoal(0L)
                showSavingsGoalSheet = false
            }
        )
    }
}

@Composable
private fun PaceProgressBar(
    progressRatio: Float,
    expectedMonthPace: Float,
    barColor: Color
) {
    val colors = PlatitalkTheme.colors
    val clampedProgress = progressRatio.coerceIn(0f, 1f)
    val clampedPace = expectedMonthPace.coerceIn(0.05f, 0.96f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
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
                    .background(barColor)
            )
        }

        // Visual "Hoy" marker showing expected pace for the current day of the month
        val markerOffset = maxWidth * clampedPace
        Box(
            modifier = Modifier
                .offset(x = (markerOffset - 1.dp).coerceAtLeast(0.dp))
                .width(2.dp)
                .height(10.dp)
                .clip(CircleShape)
                .background(colors.inkPrimary.copy(alpha = 0.65f))
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = PlatitalkTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).tabularNumbers(),
            color = colors.inkPrimary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetAmountEditorSheet(
    title: String,
    subtitle: String,
    initialAmount: Long,
    showResetButton: Boolean,
    resetLabel: String = "Volver al sugerido automático",
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit,
    onReset: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember(title, initialAmount) {
        mutableStateOf(if (initialAmount > 0L) initialAmount.toString() else "")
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )

            GlassInputField(
                label = "Monto mensual (COP)",
                value = amountText,
                onValueChange = { input -> amountText = input.filter { it.isDigit() }.take(12) },
                keyboardType = KeyboardType.Number,
                isTabular = true
            )

            val parsed = amountText.toLongOrNull() ?: 0L
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(if (parsed > 0L) colors.primaryBg else colors.primaryBg.copy(alpha = 0.3f))
                    .clickable(enabled = parsed > 0L) {
                        haptics.success()
                        onSave(parsed)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Guardar meta",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryInk
                )
            }

            if (showResetButton) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(colors.glassBg)
                        .border(1.dp, colors.hairline, CircleShape)
                        .clickable {
                            haptics.tick()
                            onReset()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = resetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                }
            }
        }
    }
}
