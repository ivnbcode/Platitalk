package com.platitalk.app.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionFilter
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.ui.components.BudgetSummaryCard
import com.platitalk.app.ui.components.GlassHairlineHorizontal
import com.platitalk.app.ui.components.GlassHairlineVertical
import com.platitalk.app.ui.components.LiquidGlassCard
import com.platitalk.app.ui.components.MonthSelectorPill
import com.platitalk.app.ui.components.SlidingSegmentedControl
import com.platitalk.app.ui.components.UpdateAvailableBanner
import com.platitalk.app.ui.components.UpdateUiState
import com.platitalk.app.ui.screens.budget.BudgetUiState
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.contentSurface
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.liquidPressScale
import com.platitalk.app.ui.theme.tabularNumbers
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    updateState: UpdateUiState,
    budgetState: BudgetUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleAllTime: () -> Unit,
    onFilterSelected: (TransactionFilter) -> Unit,
    onNlpInputChanged: (String) -> Unit,
    onSubmitNlp: () -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onBellClick: () -> Unit,
    onDismissBanner: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    onDismissUpdateBanner: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenAdjustBalance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (msg != null) {
            if (msg.startsWith("No se ", ignoreCase = true) || msg.startsWith("No detecté", ignoreCase = true)) {
                haptics.warning()
            } else {
                haptics.success()
            }
            delay(3600)
            onDismissBanner()
        }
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
                    text = "Platitalk",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
                            onBellClick()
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

        // In-app update notification banner (only shown when a newer release exists)
        if (updateState.shouldShowBanner) {
            item(key = "update_banner", contentType = "banner") {
                UpdateAvailableBanner(
                    updateState = updateState,
                    onOpenSheet = onOpenUpdateSheet,
                    onDismiss = onDismissUpdateBanner
                )
            }
        }

        // Monthly filter selector pill
        item(key = "month_selector", contentType = "month_selector") {
            MonthSelectorPill(
                selectedMonth = uiState.selectedMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                canGoNext = uiState.canGoNextMonth,
                onToggleAllTime = onToggleAllTime
            )
        }

        // Exposed net balance directly on canvas with guilt-free "Ajustar saldo" Liquid Glass pill
        item(key = "balance", contentType = "balance") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.selectedMonth?.let {
                            "Balance de ${Formatters.formatMonthLabel(it)}"
                        } ?: "Balance neto total",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )

                    val adjustInteraction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .liquidPressScale(adjustInteraction, pressedScale = 0.94f)
                            .liquidGlass(
                                shape = CircleShape,
                                strong = false,
                                elevation = 2.dp,
                                interactionSource = adjustInteraction
                            )
                            .clickable(
                                interactionSource = adjustInteraction,
                                indication = null
                            ) {
                                haptics.tick()
                                onOpenAdjustBalance()
                            }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.Scale,
                            contentDescription = "Ajustar saldo",
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Ajustar saldo",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = Formatters.formatAmount(uiState.netBalance, showPlus = false),
                    style = MaterialTheme.typography.displayLarge.tabularNumbers(),
                    color = colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Progressive Budget Summary Card — strictly hidden during Month 1 (zero spoilers)
        if (budgetState.isUnlocked) {
            item(key = "budget_summary_card", contentType = "budget_summary") {
                BudgetSummaryCard(
                    snapshot = budgetState.snapshot,
                    onClick = onOpenBudget
                )
            }
        }

        // Content-layer KPI split capsule for Ingresos / Gastos (clean contrast for tabular figures)
        item(key = "summary_capsule", contentType = "summary") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .contentSurface(shape = RoundedCornerShape(24.dp), elevation = 3.dp)
                    .padding(vertical = 15.dp, horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.ArrowDownLeft,
                            contentDescription = null,
                            tint = colors.income,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Ingresos",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                    }
                    Text(
                        text = Formatters.formatSignedIncome(uiState.totalIncome),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                        color = colors.income,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                GlassHairlineVertical(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .height(34.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.ArrowUpRight,
                            contentDescription = null,
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Gastos",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                    }
                    Text(
                        text = Formatters.formatSignedExpense(uiState.totalExpense),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Single pill bar for natural language input (+ subtle live math preview when calculating)
        item(key = "nlp_bar", contentType = "nlp_bar") {
            val liveMathPreview = remember(uiState.nlpInput) {
                val text = uiState.nlpInput.trim()
                if (text.isEmpty()) {
                    null
                } else {
                    val mathMatch = com.platitalk.app.domain.nlp.MathExpressionEvaluator.extractNaturalMathAmount(text)
                    if (mathMatch != null) {
                        val drafts = com.platitalk.app.domain.nlp.SpanishNlpParser.parse(
                            input = text,
                            history = uiState.allTransactions,
                            existingCategories = uiState.existingCategories
                        )
                        val firstDraft = drafts.firstOrNull()
                        if (drafts.size == 1 && firstDraft != null) {
                            "= ${Formatters.formatAmount(firstDraft.amount)} · ${firstDraft.description}"
                        } else {
                            "= ${Formatters.formatAmount(mathMatch.amount)}"
                        }
                    } else {
                        null
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = CircleShape, strong = false, elevation = 4.dp)
                        .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (uiState.nlpInput.isEmpty()) {
                            Text(
                                text = "Escribe ej: café 4 mil y bus 3500…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = uiState.nlpInput,
                            onValueChange = onNlpInputChanged,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.inkPrimary),
                            cursorBrush = SolidColor(colors.inkPrimary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSubmitNlp() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (uiState.nlpInput.isNotBlank()) colors.primaryBg
                                else colors.hairline
                            )
                            .clickable(enabled = uiState.nlpInput.isNotBlank()) { onSubmitNlp() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.Send,
                            contentDescription = "Registrar",
                            tint = if (uiState.nlpInput.isNotBlank()) colors.primaryInk else colors.inkSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = liveMathPreview != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    liveMathPreview?.let { previewText ->
                        Row(
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .clip(CircleShape)
                                .background(colors.glassBgStrong)
                                .border(0.75.dp, colors.hairline, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = previewText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Subtle inline feedback banner
        item(key = "status_banner") {
            AnimatedVisibility(
                visible = uiState.statusBanner != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                uiState.statusBanner?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(shape = RoundedCornerShape(16.dp), strong = true)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = PlatitalkIcons.Close,
                            contentDescription = "Cerrar",
                            tint = colors.inkSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onDismissBanner() }
                        )
                    }
                }
            }
        }

        // Sliding segmented filter control
        item(key = "filter_control") {
            SlidingSegmentedControl(
                options = TransactionFilter.entries,
                selected = uiState.filter,
                labelProvider = { it.label },
                onSelect = onFilterSelected
            )
        }

        // Empty state or day-grouped Liquid Glass cards
        if (uiState.groupedTransactions.isEmpty()) {
            item(key = "empty_state") {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 32.dp, horizontal = 20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = when (uiState.filter) {
                                TransactionFilter.IGNORED -> "Sin movimientos ignorados"
                                else -> "Sin movimientos registrados"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Dicta con el botón de micrófono o escribe arriba en lenguaje natural.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.groupedTransactions,
                key = { it.date },
                contentType = { "day_group" }
            ) { group ->
                DayGroupCard(
                    group = group,
                    onTransactionClick = { tx ->
                        haptics.navClick()
                        onTransactionClick(tx)
                    },
                    modifier = Modifier.animateItem()
                )
            }
        }
        }
    }
}

@Composable
private fun DayGroupCard(
    group: DayTransactionGroup,
    onTransactionClick: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val formattedDate = androidx.compose.runtime.remember(group.date) {
        Formatters.formatDateHeader(group.date)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Date header row above the day card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSecondary
            )
            if (group.dayNet != 0L) {
                Text(
                    text = Formatters.formatAmount(group.dayNet, showPlus = true),
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    color = if (group.dayNet > 0) colors.income else colors.inkSecondary
                )
            }
        }

        // Single Liquid Glass card per day with internal hairlines
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            group.transactions.forEachIndexed { index, tx ->
                TransactionRow(
                    transaction = tx,
                    onClick = { onTransactionClick(tx) }
                )
                if (index < group.transactions.lastIndex) {
                    GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(
    transaction: Transaction,
    onClick: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    val isIncome = transaction.type == TransactionType.INGRESO

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (transaction.ignored) colors.inkSecondary else colors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (transaction.subscriptionId != null) {
                    Icon(
                        imageVector = PlatitalkIcons.Repeat,
                        contentDescription = "Suscripción",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                }
                if (transaction.ignored) {
                    Icon(
                        imageVector = PlatitalkIcons.EyeOff,
                        contentDescription = "Ignorado",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .border(0.75.dp, colors.hairline, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = transaction.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary,
                        maxLines = 1
                    )
                }
                Text(
                    text = transaction.time,
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = colors.inkSecondary
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = if (isIncome) {
                Formatters.formatSignedIncome(transaction.amount)
            } else {
                Formatters.formatSignedExpense(transaction.amount)
            },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
            color = when {
                transaction.ignored -> colors.inkSecondary
                isIncome -> colors.income
                else -> colors.inkPrimary
            }
        )
    }
}
