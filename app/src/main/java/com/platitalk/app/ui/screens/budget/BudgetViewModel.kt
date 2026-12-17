package com.platitalk.app.ui.screens.budget

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.domain.budget.BudgetEngine
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.BudgetMacroCategory
import com.platitalk.app.domain.model.BudgetOverrideKeys
import com.platitalk.app.domain.model.MonthlyBudgetSnapshot
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.UserPreferences
import com.platitalk.app.domain.repository.BudgetRepository
import com.platitalk.app.domain.repository.SubscriptionRepository
import com.platitalk.app.domain.repository.TransactionRepository
import com.platitalk.app.domain.usecase.EvaluateBudgetEventsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class BudgetUiState(
    val isUnlocked: Boolean = false,
    val showUnlockCelebration: Boolean = false,
    val snapshot: MonthlyBudgetSnapshot = MonthlyBudgetSnapshot(),
    val coachTone: BudgetCoachTone = BudgetCoachTone.CON_CARACTER,
    val notificationsEnabled: Boolean = true
)

@HiltViewModel
class BudgetViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
    subscriptionRepository: SubscriptionRepository,
    private val budgetRepository: BudgetRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val evaluateBudgetEventsUseCase: EvaluateBudgetEventsUseCase
) : ViewModel() {

    val uiState: StateFlow<BudgetUiState> = combine(
        transactionRepository.observeAll(),
        subscriptionRepository.observeAll(),
        budgetRepository.observeOverrides(),
        preferencesDataStore.userPreferences
    ) { transactions: List<Transaction>,
        subscriptions: List<Subscription>,
        overrides: Map<String, Long>,
        prefs: UserPreferences ->
        val budgetPrefs = prefs.budget
        val snapshot = BudgetEngine.computeMonthlySnapshot(
            allTransactions = transactions,
            subscriptions = subscriptions,
            customOverrides = overrides,
            coachTone = budgetPrefs.coachTone,
            alreadyUnlocked = budgetPrefs.unlocked
        )
        val effectiveUnlocked = budgetPrefs.unlocked || snapshot.confidence.unlocked
        val shouldCelebrate = effectiveUnlocked && !budgetPrefs.unlockCelebrated

        BudgetUiState(
            isUnlocked = effectiveUnlocked,
            showUnlockCelebration = shouldCelebrate,
            snapshot = snapshot,
            coachTone = budgetPrefs.coachTone,
            notificationsEnabled = budgetPrefs.notificationsEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BudgetUiState()
    )

    init {
        evaluateMilestonesSilently()
    }

    fun evaluateMilestonesSilently() {
        viewModelScope.launch {
            runCatching {
                evaluateBudgetEventsUseCase(
                    emitSystemNotifications = false,
                    includeUpcomingFixedBills = false
                )
            }
        }
    }

    fun dismissUnlockCelebration() {
        viewModelScope.launch {
            preferencesDataStore.markBudgetUnlockCelebrated()
        }
    }

    fun saveCategoryLimit(macro: BudgetMacroCategory, amount: Long) {
        viewModelScope.launch {
            if (amount > 0L) {
                budgetRepository.setOverride(macro.key, amount)
            } else {
                budgetRepository.clearOverride(macro.key)
            }
        }
    }

    fun resetCategoryLimit(macro: BudgetMacroCategory) {
        viewModelScope.launch {
            budgetRepository.clearOverride(macro.key)
        }
    }

    fun saveSavingsGoal(amount: Long) {
        viewModelScope.launch {
            if (amount > 0L) {
                budgetRepository.setOverride(BudgetOverrideKeys.SAVINGS_GOAL, amount)
            } else {
                budgetRepository.clearOverride(BudgetOverrideKeys.SAVINGS_GOAL)
            }
        }
    }
}
