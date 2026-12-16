package com.platitalk.app.ui.screens.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionFilter
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.nlp.ParsedTransactionDraft
import com.platitalk.app.domain.nlp.SpanishNlpParser
import com.platitalk.app.domain.repository.SubscriptionRepository
import com.platitalk.app.domain.repository.TransactionRepository
import com.platitalk.app.domain.usecase.ProcessSubscriptionsUseCase
import com.platitalk.app.notifications.NotificationHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@Immutable
data class DayTransactionGroup(
    val date: String,
    val transactions: List<Transaction>,
    val dayNet: Long
)

@Immutable
data class HomeUiState(
    val netBalance: Long = 0L,
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val selectedMonth: YearMonth? = YearMonth.now(),
    val canGoNextMonth: Boolean = false,
    val filter: TransactionFilter = TransactionFilter.ALL,
    val groupedTransactions: List<DayTransactionGroup> = emptyList(),
    val allTransactions: List<Transaction> = emptyList(),
    val existingCategories: List<String> = emptyList(),
    val remindersActive: Boolean = false,
    val nlpInput: String = "",
    val statusBanner: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val processSubscriptionsUseCase: ProcessSubscriptionsUseCase,
    private val preferencesDataStore: PreferencesDataStore,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val selectedMonth = MutableStateFlow<YearMonth?>(YearMonth.now())
    private val selectedFilter = MutableStateFlow(TransactionFilter.ALL)
    private val nlpInput = MutableStateFlow("")
    private val statusBanner = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        transactionRepository.observeAll(),
        transactionRepository.observeDistinctCategories(),
        selectedMonth,
        selectedFilter,
        nlpInput,
        preferencesDataStore.userPreferences,
        statusBanner
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val all = values[0] as List<Transaction>
        @Suppress("UNCHECKED_CAST")
        val categories = values[1] as List<String>
        val month = values[2] as YearMonth?
        val filter = values[3] as TransactionFilter
        val input = values[4] as String
        val prefs = values[5] as com.platitalk.app.domain.model.UserPreferences
        val banner = values[6] as String?

        val currentMonth = YearMonth.now()
        val latestTxMonth = all.asSequence()
            .mapNotNull { runCatching { YearMonth.from(LocalDate.parse(it.date)) }.getOrNull() }
            .maxOrNull() ?: currentMonth
        val maxMonth = if (latestTxMonth.isAfter(currentMonth)) latestTxMonth else currentMonth

        val scopedTransactions = if (month == null) {
            all
        } else {
            all.filter { tx ->
                val txMonth = runCatching { YearMonth.from(LocalDate.parse(tx.date)) }.getOrNull()
                txMonth == month
            }
        }

        val activeForBalance = scopedTransactions.filter { !it.ignored }
        val totalIncome = activeForBalance
            .filter { it.type == TransactionType.INGRESO }
            .sumOf { it.amount }
        val totalExpense = activeForBalance
            .filter { it.type == TransactionType.GASTO }
            .sumOf { it.amount }

        val filtered = when (filter) {
            TransactionFilter.ALL -> scopedTransactions.filter { !it.ignored }
            TransactionFilter.EXPENSES -> scopedTransactions.filter { !it.ignored && it.type == TransactionType.GASTO }
            TransactionFilter.INCOME -> scopedTransactions.filter { !it.ignored && it.type == TransactionType.INGRESO }
            TransactionFilter.IGNORED -> scopedTransactions.filter { it.ignored }
        }

        val groups = filtered
            .groupBy { it.date }
            .entries
            .sortedByDescending { it.key }
            .map { (date, list) ->
                val dayNet = list.filter { !it.ignored }.sumOf { tx ->
                    if (tx.type == TransactionType.INGRESO) tx.amount else -tx.amount
                }
                DayTransactionGroup(date = date, transactions = list, dayNet = dayNet)
            }

        HomeUiState(
            netBalance = totalIncome - totalExpense,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            selectedMonth = month,
            canGoNextMonth = month != null && month.isBefore(maxMonth),
            filter = filter,
            groupedTransactions = groups,
            allTransactions = all,
            existingCategories = categories,
            remindersActive = prefs.reminderConfig.enabled,
            nlpInput = input,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    init {
        checkDueSubscriptions()
    }

    fun checkDueSubscriptions() {
        viewModelScope.launch {
            val registered = processSubscriptionsUseCase()
            if (registered.isNotEmpty()) {
                registered.forEach { result ->
                    notificationHelper.showSubscriptionRegisteredNotification(
                        result.subscription.description,
                        result.transaction.amount
                    )
                }
                statusBanner.value = if (registered.size == 1) {
                    "Suscripción registrada: ${registered.first().subscription.description}"
                } else {
                    "${registered.size} suscripciones registradas automáticamente"
                }
            }
        }
    }

    fun onPreviousMonth() {
        val current = selectedMonth.value ?: YearMonth.now()
        selectedMonth.value = current.minusMonths(1)
    }

    fun onNextMonth() {
        val current = selectedMonth.value ?: return
        selectedMonth.value = current.plusMonths(1)
    }

    fun onToggleAllTime() {
        selectedMonth.value = if (selectedMonth.value == null) YearMonth.now() else null
    }

    fun onFilterSelected(filter: TransactionFilter) {
        selectedFilter.value = filter
    }

    fun onNlpInputChanged(value: String) {
        nlpInput.value = value
    }

    fun clearStatusBanner() {
        statusBanner.value = null
    }

    fun submitNaturalLanguageInput() {
        val text = nlpInput.value.trim()
        if (text.isEmpty()) return

        val state = uiState.value
        val drafts = SpanishNlpParser.parse(
            input = text,
            history = state.allTransactions,
            existingCategories = state.existingCategories
        )

        if (drafts.isEmpty()) {
            statusBanner.value = "No detecté un monto. Ejemplo: «almuerzo 15 mil»"
            return
        }

        nlpInput.value = ""
        saveParsedDrafts(drafts)
    }

    fun saveParsedDrafts(drafts: List<ParsedTransactionDraft>) {
        if (drafts.isEmpty()) return
        viewModelScope.launch {
            var createdSubs = 0
            for (draft in drafts) {
                var subId: Long? = null
                if (draft.isRecurring && draft.type == TransactionType.GASTO) {
                    val day = draft.recurrenceDayOfMonth
                        ?: runCatching { LocalDate.parse(draft.date).dayOfMonth }.getOrDefault(LocalDate.now().dayOfMonth)
                    val currentMonth = runCatching { YearMonth.from(LocalDate.parse(draft.date)) }
                        .getOrDefault(YearMonth.now())
                        .format(DateTimeFormatter.ofPattern("yyyy-MM"))

                    subId = subscriptionRepository.insert(
                        Subscription(
                            description = draft.description,
                            category = draft.category.ifBlank { "Suscripciones" },
                            amount = draft.amount,
                            currency = draft.currency,
                            dayOfMonth = day.coerceIn(1, 31),
                            billingTime = draft.time,
                            lastRegisteredMonth = currentMonth,
                            active = true
                        )
                    )
                    createdSubs++
                }
                transactionRepository.insert(draft.toTransaction(subscriptionId = subId))
            }
            statusBanner.value = when {
                createdSubs > 0 -> "Guardado y programado como suscripción mensual"
                drafts.size == 1 -> "Registrado: ${drafts.first().description}"
                else -> "${drafts.size} movimientos registrados"
            }
        }
    }

    fun saveEditedTransaction(
        transaction: Transaction,
        createMonthlySubscription: Boolean,
        subscriptionDay: Int
    ) {
        viewModelScope.launch {
            var finalTx = transaction
            if (createMonthlySubscription && transaction.type == TransactionType.GASTO && transaction.subscriptionId == null) {
                val monthKey = runCatching { YearMonth.from(LocalDate.parse(transaction.date)) }
                    .getOrDefault(YearMonth.now())
                    .format(DateTimeFormatter.ofPattern("yyyy-MM"))

                val subId = subscriptionRepository.insert(
                    Subscription(
                        description = transaction.description,
                        category = transaction.category.ifBlank { "Suscripciones" },
                        amount = transaction.amount,
                        currency = transaction.currency,
                        dayOfMonth = subscriptionDay.coerceIn(1, 31),
                        billingTime = transaction.time,
                        lastRegisteredMonth = monthKey,
                        active = true
                    )
                )
                finalTx = transaction.copy(subscriptionId = subId)
            }

            if (finalTx.id == 0L) {
                transactionRepository.insert(finalTx)
            } else {
                transactionRepository.update(finalTx)
            }

            statusBanner.value = if (createMonthlySubscription) {
                "Movimiento guardado y suscripción mensual activada"
            } else {
                "Cambios guardados"
            }
        }
    }

    fun deleteTransaction(transaction: Transaction) {
        viewModelScope.launch {
            transactionRepository.delete(transaction)
            statusBanner.value = "Movimiento eliminado"
        }
    }
}
