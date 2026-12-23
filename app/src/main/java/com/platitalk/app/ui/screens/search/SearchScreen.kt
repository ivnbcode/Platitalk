package com.platitalk.app.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.platitalk.app.ui.components.GlassHairlineHorizontal
import com.platitalk.app.ui.components.LiquidGlassCard
import com.platitalk.app.ui.components.SlidingSegmentedControl
import com.platitalk.app.ui.screens.home.DayTransactionGroup
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.contentSurface
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.liquidPressScale
import com.platitalk.app.ui.theme.tabularNumbers

@Composable
fun SearchScreen(
    uiState: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onFilterSelected: (TransactionFilter) -> Unit,
    onCategoryToggled: (String?) -> Unit,
    onClearAll: () -> Unit,
    onTransactionClick: (Transaction) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current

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
                    text = "Buscar",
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

        // Liquid Glass Search Pill Bar
        item(key = "search_input", contentType = "search_input") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = CircleShape, strong = false, elevation = 4.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = PlatitalkIcons.Search,
                    contentDescription = null,
                    tint = colors.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (uiState.query.isEmpty()) {
                        Text(
                            text = "Buscar por concepto, categoría, monto o fecha…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = uiState.query,
                        onValueChange = onQueryChanged,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.inkPrimary),
                        cursorBrush = SolidColor(colors.inkPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (uiState.query.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = PlatitalkIcons.Close,
                        contentDescription = "Limpiar búsqueda",
                        tint = colors.inkSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onQueryChanged("") }
                    )
                }
            }
        }

        // Sliding segmented type filter
        item(key = "search_filter", contentType = "filter") {
            SlidingSegmentedControl(
                options = TransactionFilter.entries,
                selected = uiState.filter,
                labelProvider = { it.label },
                onSelect = onFilterSelected
            )
        }

        // Category quick filter chips
        if (uiState.categories.isNotEmpty()) {
            item(key = "search_categories", contentType = "categories") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val allSelected = uiState.selectedCategory == null
                    CategoryFilterPill(
                        label = "Todas",
                        selected = allSelected,
                        onClick = {
                            haptics.tick()
                            onCategoryToggled(null)
                        }
                    )
                    uiState.categories.forEach { category ->
                        CategoryFilterPill(
                            label = category,
                            selected = uiState.selectedCategory == category,
                            onClick = {
                                haptics.tick()
                                onCategoryToggled(category)
                            }
                        )
                    }
                }
            }
        }

        // Compact live summary of matched items (Content Layer for clear tabular figures)
        item(key = "search_summary", contentType = "summary") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .contentSurface(shape = RoundedCornerShape(18.dp), elevation = 2.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (uiState.matchCount == 1) "1 movimiento" else "${uiState.matchCount} movimientos",
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                        color = colors.inkSecondary
                    )
                    if (uiState.hasActiveCriteria) {
                        Text(
                            text = "Limpiar",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.inkPrimary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(0.75.dp, colors.hairline, CircleShape)
                                .clickable {
                                    haptics.tick()
                                    onClearAll()
                                }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = Formatters.formatAmount(uiState.matchedNetTotal, showPlus = true),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                    color = if (uiState.matchedNetTotal > 0L) colors.income else colors.inkPrimary
                )
            }
        }

        // Results or Empty State
        if (uiState.groupedResults.isEmpty()) {
            item(key = "search_empty", contentType = "empty") {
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
                            text = "Sin coincidencias",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Prueba con otro concepto, categoría, monto o cambia el filtro.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSecondary
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.groupedResults,
                key = { it.date },
                contentType = { "search_day_group" }
            ) { group ->
                SearchDayGroupCard(
                    group = group,
                    onTransactionClick = { tx ->
                        haptics.navClick()
                        onTransactionClick(tx)
                    }
                )
            }
        }
        }
    }
}

@Composable
private fun CategoryFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.primaryBg else colors.glassBg)
            .border(1.dp, if (selected) colors.primaryBg else colors.hairline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) colors.primaryInk else colors.inkSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SearchDayGroupCard(
    group: DayTransactionGroup,
    onTransactionClick: (Transaction) -> Unit
) {
    val colors = PlatitalkTheme.colors
    val formattedDate = remember(group.date) { Formatters.formatDateHeader(group.date) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            group.transactions.forEachIndexed { index, tx ->
                SearchTransactionRow(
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
private fun SearchTransactionRow(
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
