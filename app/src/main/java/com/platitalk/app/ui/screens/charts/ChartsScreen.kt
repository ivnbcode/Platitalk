package com.platitalk.app.ui.screens.charts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.CategoryBreakdown
import com.platitalk.app.domain.model.ChartFocus
import com.platitalk.app.domain.model.ChartPeriod
import com.platitalk.app.domain.model.DailyComparison
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.ui.components.GlassHairlineHorizontal
import com.platitalk.app.ui.components.LiquidGlassCard
import com.platitalk.app.ui.components.MonthSelectorPill
import com.platitalk.app.ui.components.SlidingSegmentedControl
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.liquidPressScale
import com.platitalk.app.ui.theme.tabularNumbers
import java.time.YearMonth
import kotlin.math.abs

@Composable
fun ChartsScreen(
    uiState: ChartsUiState,
    onPeriodSelected: (ChartPeriod) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onFocusSelected: (ChartFocus) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onDaySelected: (String) -> Unit,
    onFlowPointSelected: (String) -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val stats = uiState.stats
    val periodSubtitle = if (uiState.period == ChartPeriod.MONTH) {
        Formatters.formatMonthLabel(uiState.selectedMonth)
    } else {
        uiState.period.label
    }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    com.platitalk.app.ui.theme.FrostedTopBarLayout(
        listState = listState,
        headerHeight = 52.dp,
        modifier = modifier,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Gráficos",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary
                )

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

        // Period, optional Month selector & Focus segmented pills
        item(key = "charts_filters", contentType = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SlidingSegmentedControl(
                    options = ChartPeriod.entries,
                    selected = uiState.period,
                    labelProvider = { it.label },
                    onSelect = onPeriodSelected
                )
                AnimatedVisibility(visible = uiState.period == ChartPeriod.MONTH) {
                    MonthSelectorPill(
                        selectedMonth = uiState.selectedMonth,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        canGoNext = uiState.canGoNextMonth
                    )
                }
                SlidingSegmentedControl(
                    options = ChartFocus.entries,
                    selected = uiState.focus,
                    labelProvider = { it.label },
                    onSelect = onFocusSelected
                )
            }
        }

        // 1. 2x2 KPI Grid
        item(key = "kpi_grid", contentType = "kpi_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Promedio diario",
                        value = Formatters.formatAmount(stats.dailyAverage),
                        subtitle = uiState.focus.label,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Mayor movimiento",
                        value = stats.largestTransaction?.let { Formatters.formatAmount(it.amount) } ?: "$0",
                        subtitle = stats.largestTransaction?.description ?: "Sin datos",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Categoría principal",
                        value = stats.topCategory?.category ?: "—",
                        subtitle = stats.topCategory?.let { "${"%.1f".format(it.percentage)}% del total" } ?: "Sin datos",
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Balance del período",
                        value = Formatters.formatAmount(stats.periodBalance, showPlus = true),
                        subtitle = periodSubtitle,
                        valueIsIncome = stats.periodBalance > 0,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Interactive Category Donut + breakdown list + expandable detail panel
        item(key = "donut_module") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                Text(
                    text = if (uiState.focus == ChartFocus.INCOME) "Ingresos por categoría" else "Gastos por categoría",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))

                if (stats.categoryBreakdowns.isEmpty()) {
                    Text(
                        text = "Sin movimientos para este período",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        DonutCanvas(
                            breakdowns = stats.categoryBreakdowns,
                            selectedCategory = uiState.selectedCategory,
                            centerLabelDefault = if (uiState.focus == ChartFocus.INCOME) "Ingresos" else "Gastos",
                            onSelectCategory = { cat ->
                                haptics.tick()
                                onCategorySelected(cat)
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val palette = colors.chartPalette
                    stats.categoryBreakdowns.forEachIndexed { index, breakdown ->
                        val isSelected = uiState.selectedCategory == breakdown.category
                        val dotColor = palette[index % palette.size]

                        CategoryBreakdownRow(
                            breakdown = breakdown,
                            dotColor = dotColor,
                            isSelected = isSelected,
                            onClick = {
                                haptics.tick()
                                onCategorySelected(breakdown.category)
                            }
                        )

                        AnimatedVisibility(visible = isSelected) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.glassBgStrong)
                                    .padding(vertical = 4.dp)
                            ) {
                                breakdown.transactions.forEachIndexed { txIdx, tx ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptics.navClick()
                                                onTransactionClick(tx)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tx.description,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = colors.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${tx.date} · ${tx.time}",
                                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                                color = colors.inkSecondary
                                            )
                                        }
                                        Text(
                                            text = Formatters.formatAmount(tx.amount),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                                            color = colors.inkPrimary
                                        )
                                    }
                                    if (txIdx < breakdown.transactions.lastIndex) {
                                        GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 12.dp))
                                    }
                                }
                            }
                        }

                        if (index < stats.categoryBreakdowns.lastIndex) {
                            GlassHairlineHorizontal()
                        }
                    }
                }
            }
        }

        // 3. Daily Grouped Comparison Bars
        item(key = "daily_bars_module") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                val selectedDay = stats.dailyComparisons.firstOrNull { it.date == uiState.selectedDayDate }
                    ?: stats.dailyComparisons.lastOrNull()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Comparativa diaria",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    if (selectedDay != null) {
                        Text(
                            text = selectedDay.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                    }
                }

                if (selectedDay != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = Formatters.formatSignedIncome(selectedDay.income),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                            color = colors.income
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                        Text(
                            text = Formatters.formatSignedExpense(selectedDay.expense),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                            color = colors.inkPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (stats.dailyComparisons.isEmpty()) {
                    Text(
                        text = "Sin comparativa disponible",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                } else {
                    DailyGroupedBarsCanvas(
                        days = stats.dailyComparisons,
                        selectedDate = selectedDay?.date,
                        onSelectDay = { day ->
                            haptics.tick()
                            onDaySelected(day)
                        }
                    )
                }
            }
        }

        // 4. Interactive Cash Flow Chart
        item(key = "flow_chart_module", contentType = "flow_chart") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                val selectedPoint = stats.flowPoints.firstOrNull { it.date == uiState.selectedFlowDate }
                    ?: stats.flowPoints.lastOrNull()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Gráfico de flujo",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        if (selectedPoint != null) {
                            Text(
                                text = "Acumulado al ${selectedPoint.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                    if (selectedPoint != null) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = Formatters.formatAmount(selectedPoint.cumulativeBalance, showPlus = true),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                                color = if (selectedPoint.cumulativeBalance > 0) colors.income else colors.inkPrimary
                            )
                            Text(
                                text = "Día ${Formatters.formatAmount(selectedPoint.netChange, showPlus = true)}",
                                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                color = if (selectedPoint.netChange > 0) colors.income else colors.inkSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (stats.flowPoints.isEmpty()) {
                    Text(
                        text = "Sin datos de flujo en este período",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                } else {
                    FlowChartCanvas(
                        points = stats.flowPoints,
                        selectedDate = selectedPoint?.date,
                        onSelectPoint = { pt ->
                            haptics.tick()
                            onFlowPointSelected(pt)
                        }
                    )
                }
            }
        }

        // 5. Monthly Balances Overview (tap any month to filter)
        item(key = "monthly_summary_module", contentType = "monthly_summary") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Balances mensuales",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "${stats.monthlySummaries.size} ${if (stats.monthlySummaries.size == 1) "mes" else "meses"}",
                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                        color = colors.inkSecondary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (stats.monthlySummaries.isEmpty()) {
                    Text(
                        text = "Aún no hay balances mensuales registrados",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                } else {
                    stats.monthlySummaries.forEachIndexed { idx, summary ->
                        val isCurrentSelected = uiState.period == ChartPeriod.MONTH &&
                            uiState.selectedMonth == summary.yearMonth
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .then(
                                    if (isCurrentSelected) Modifier.background(colors.glassLensBg) else Modifier
                                )
                                .clickable {
                                    haptics.tick()
                                    onSelectMonth(summary.yearMonth)
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = summary.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isCurrentSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = colors.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = Formatters.formatSignedIncome(summary.income),
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        color = colors.income
                                    )
                                    Text(
                                        text = "·",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkSecondary
                                    )
                                    Text(
                                        text = Formatters.formatSignedExpense(summary.expense),
                                        style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                        color = colors.inkSecondary
                                    )
                                }
                            }

                            Text(
                                text = Formatters.formatAmount(summary.net, showPlus = true),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ).tabularNumbers(),
                                color = if (summary.net > 0) colors.income else colors.inkPrimary
                            )
                        }

                        if (idx < stats.monthlySummaries.lastIndex) {
                            GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 10.dp))
                        }
                    }
                }
            }
        }

        // 5. Top 5 Expenses Ranking
        item(key = "top_expenses_module") {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp)
            ) {
                Text(
                    text = "Top 5 gastos del período",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (stats.topExpenses.isEmpty()) {
                    Text(
                        text = "Sin gastos registrados en este período",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                } else {
                    val maxExpense = stats.topExpenses.first().amount.coerceAtLeast(1L).toFloat()
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        stats.topExpenses.forEachIndexed { idx, tx ->
                            val fraction = (tx.amount.toFloat() / maxExpense).coerceIn(0.05f, 1f)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptics.navClick()
                                        onTransactionClick(tx)
                                    },
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                                            color = colors.inkSecondary
                                        )
                                        Text(
                                            text = tx.description,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = colors.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = Formatters.formatSignedExpense(tx.amount),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                                        color = colors.inkPrimary
                                    )
                                }

                                // Thin 3.dp proportional progress bar
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(colors.hairline)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(colors.chartPalette[idx % colors.chartPalette.size])
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    valueIsIncome: Boolean = false
) {
    val colors = PlatitalkTheme.colors
    LiquidGlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
            color = if (valueIsIncome) colors.income else colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CategoryBreakdownRow(
    breakdown: CategoryBreakdown,
    dotColor: androidx.compose.ui.graphics.Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = breakdown.category,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${"%.0f".format(breakdown.percentage)}%",
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = colors.inkSecondary
            )
            Text(
                text = Formatters.formatAmount(breakdown.totalAmount),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                color = colors.inkPrimary
            )
        }
    }
}

@Composable
private fun DailyGroupedBarsCanvas(
    days: List<DailyComparison>,
    selectedDate: String?,
    onSelectDay: (String) -> Unit
) {
    val colors = PlatitalkTheme.colors
    val visibleDays = days.takeLast(14)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .pointerInput(visibleDays) {
                detectTapGestures { tapOffset ->
                    if (visibleDays.isEmpty()) return@detectTapGestures
                    val groupWidth = size.width / visibleDays.size.toFloat()
                    val index = (tapOffset.x / groupWidth).toInt().coerceIn(0, visibleDays.lastIndex)
                    onSelectDay(visibleDays[index].date)
                }
            }
    ) {
        if (visibleDays.isEmpty()) return@Canvas

        val maxVal = visibleDays.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1L).toFloat()
        val topPad = 10.dp.toPx()
        val bottomPad = 12.dp.toPx()
        val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val groupWidth = size.width / visibleDays.size.toFloat()
        val barWidth = (groupWidth * 0.24f).coerceIn(4.dp.toPx(), 10.dp.toPx())
        val gapBetweenBars = 3.dp.toPx()

        // Base hairline
        drawLine(
            color = colors.hairline,
            start = Offset(0f, size.height - bottomPad),
            end = Offset(size.width, size.height - bottomPad),
            strokeWidth = 1.dp.toPx()
        )

        visibleDays.forEachIndexed { idx, day ->
            val centerX = groupWidth * idx + groupWidth / 2f
            val isSelected = day.date == selectedDate
            val alpha = if (selectedDate == null || isSelected) 1f else 0.35f

            if (isSelected) {
                drawRoundRect(
                    color = colors.hairline,
                    topLeft = Offset(centerX - barWidth - gapBetweenBars - 4.dp.toPx(), topPad - 4.dp.toPx()),
                    size = Size((barWidth * 2f) + gapBetweenBars + 8.dp.toPx(), chartHeight + 8.dp.toPx()),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
            }

            // Income bar (semantic green)
            if (day.income > 0L) {
                val h = ((day.income / maxVal) * chartHeight).coerceAtLeast(4.dp.toPx())
                drawRoundRect(
                    color = colors.income.copy(alpha = alpha),
                    topLeft = Offset(centerX - barWidth - gapBetweenBars / 2f, size.height - bottomPad - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }

            // Expense bar (primary ink)
            if (day.expense > 0L) {
                val h = ((day.expense / maxVal) * chartHeight).coerceAtLeast(4.dp.toPx())
                drawRoundRect(
                    color = colors.inkPrimary.copy(alpha = alpha),
                    topLeft = Offset(centerX + gapBetweenBars / 2f, size.height - bottomPad - h),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}
