package com.platitalk.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.platitalk.app.data.csv.CsvExporter
import com.platitalk.app.data.csv.CsvImporter
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.domain.model.AppThemeMode
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.GlassIntensity
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.UserPreferences
import com.platitalk.app.domain.repository.SubscriptionRepository
import com.platitalk.app.domain.repository.TransactionRepository
import com.platitalk.app.domain.usecase.EvaluateBudgetEventsUseCase
import com.platitalk.app.domain.usecase.ProcessSubscriptionsUseCase
import com.platitalk.app.notifications.NotificationHelper
import com.platitalk.app.notifications.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val subscriptions: List<Subscription> = emptyList(),
    val feedbackMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesDataStore: PreferencesDataStore,
    private val subscriptionRepository: SubscriptionRepository,
    private val transactionRepository: TransactionRepository,
    private val processSubscriptionsUseCase: ProcessSubscriptionsUseCase,
    private val evaluateBudgetEventsUseCase: EvaluateBudgetEventsUseCase,
    private val csvExporter: CsvExporter,
    private val csvImporter: CsvImporter,
    private val reminderScheduler: ReminderScheduler,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val feedbackMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesDataStore.userPreferences,
        subscriptionRepository.observeAll(),
        feedbackMessage
    ) { prefs, subs, msg ->
        SettingsUiState(
            preferences = prefs,
            subscriptions = subs,
            feedbackMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun clearFeedback() {
        feedbackMessage.value = null
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesDataStore.setThemeMode(mode)
        }
    }

    fun setGlassIntensity(intensity: GlassIntensity) {
        viewModelScope.launch {
            preferencesDataStore.setGlassIntensity(intensity)
        }
    }

    fun setReduceTransparency(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setReduceTransparency(enabled)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setHapticsEnabled(enabled)
        }
    }

    fun setBudgetCoachTone(tone: BudgetCoachTone) {
        viewModelScope.launch {
            preferencesDataStore.setBudgetCoachTone(tone)
        }
    }

    fun setBudgetNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.setBudgetNotificationsEnabled(enabled)
        }
    }

    fun toggleRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val updated = preferencesDataStore.updateReminderConfig { it.copy(enabled = enabled) }
            reminderScheduler.rescheduleAll(updated)
        }
    }

    fun addReminderTime(hhmm: String) {
        viewModelScope.launch {
            val updated = preferencesDataStore.updateReminderConfig { cfg ->
                cfg.copy(times = (cfg.times + hhmm).distinct().sorted())
            }
            reminderScheduler.rescheduleAll(updated)
        }
    }

    fun removeReminderTime(hhmm: String) {
        viewModelScope.launch {
            val updated = preferencesDataStore.updateReminderConfig { cfg ->
                cfg.copy(times = cfg.times.filterNot { it == hhmm })
            }
            reminderScheduler.rescheduleAll(updated)
        }
    }

    fun toggleReminderDay(dayOfWeek: Int) {
        viewModelScope.launch {
            val updated = preferencesDataStore.updateReminderConfig { cfg ->
                val nextDays = if (dayOfWeek in cfg.daysOfWeek) {
                    if (cfg.daysOfWeek.size > 1) cfg.daysOfWeek - dayOfWeek else cfg.daysOfWeek
                } else {
                    cfg.daysOfWeek + dayOfWeek
                }
                cfg.copy(daysOfWeek = nextDays)
            }
            reminderScheduler.rescheduleAll(updated)
        }
    }

    fun toggleSmartMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.updateReminderConfig { it.copy(smartModeOnlyIfNoEntriesToday = enabled) }
        }
    }

    fun toggleQuickReply(enabled: Boolean) {
        viewModelScope.launch {
            preferencesDataStore.updateReminderConfig { it.copy(quickReplyEnabled = enabled) }
        }
    }

    fun sendTestNotification() {
        val quickReply = uiState.value.preferences.reminderConfig.quickReplyEnabled
        notificationHelper.showDailyReminderNotification(quickReplyEnabled = quickReply)
        feedbackMessage.value = "Notificación de prueba enviada"
    }

    fun saveSubscription(subscription: Subscription) {
        viewModelScope.launch {
            if (subscription.id == 0L) {
                subscriptionRepository.insert(subscription)
            } else {
                subscriptionRepository.update(subscription)
            }
            val registered = processSubscriptionsUseCase()
            runCatching { evaluateBudgetEventsUseCase(emitSystemNotifications = false) }
            feedbackMessage.value = if (registered.isNotEmpty()) {
                "Gasto fijo guardado y registrado para este mes"
            } else {
                "Gasto fijo guardado"
            }
        }
    }

    fun toggleSubscriptionActive(subscription: Subscription, active: Boolean) {
        viewModelScope.launch {
            subscriptionRepository.update(subscription.copy(active = active))
        }
    }

    fun deleteSubscription(subscription: Subscription) {
        viewModelScope.launch {
            subscriptionRepository.delete(subscription)
            feedbackMessage.value = "Gasto fijo eliminado"
        }
    }

    fun defaultExportFileName(): String = CsvExporter.defaultFileName()

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val transactions = transactionRepository.getAllSnapshot()
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        csvExporter.writeToStream(transactions, out)
                    } ?: error("No se pudo abrir el destino para escritura")
                }
                transactions.size
            }.onSuccess { count ->
                feedbackMessage.value = "CSV exportado correctamente ($count registros)"
            }.onFailure { err ->
                feedbackMessage.value = "Error al exportar CSV: ${err.localizedMessage ?: "desconocido"}"
            }
        }
    }

    fun importCsvFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        csvImporter.importFromStream(input)
                    } ?: error("No se pudo abrir el archivo CSV")
                }
            }.onSuccess { result ->
                // Evaluate surprise unlock immediately if imported CSV spans >= 1 month
                runCatching {
                    evaluateBudgetEventsUseCase(emitSystemNotifications = true)
                }
                feedbackMessage.value = buildString {
                    append("Importados: ${result.importedCount}")
                    if (result.skippedDuplicates > 0) append(" · Duplicados omitidos: ${result.skippedDuplicates}")
                    if (result.skippedInvalid > 0) append(" · Inválidos: ${result.skippedInvalid}")
                }
            }.onFailure { err ->
                feedbackMessage.value = "Error al importar CSV: ${err.localizedMessage ?: "desconocido"}"
            }
        }
    }
}
