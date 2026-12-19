package com.platitalk.app.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.platitalk.app.data.backup.BackupException
import com.platitalk.app.data.backup.BackupInspection
import com.platitalk.app.data.backup.BackupManager
import com.platitalk.app.data.backup.BackupPayload
import com.platitalk.app.data.backup.BackupSummary
import com.platitalk.app.data.backup.RestoreMode
import com.platitalk.app.data.csv.CsvExporter
import com.platitalk.app.data.local.BackupStatusInfo
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.data.spreadsheet.SpreadsheetImporter
import com.platitalk.app.data.spreadsheet.XlsxExporter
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
import com.platitalk.app.security.AppLockManager
import com.platitalk.app.security.AutoLockTimeout
import com.platitalk.app.security.SecurityPreferences
import com.platitalk.app.security.SecuritySettings
import com.platitalk.app.ui.components.RestoreSheetState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Arrays
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val security: SecuritySettings = SecuritySettings(),
    val backupStatus: BackupStatusInfo = BackupStatusInfo(),
    val subscriptions: List<Subscription> = emptyList(),
    val feedbackMessage: String? = null,
    val showExportBackupSheet: Boolean = false,
    val exportBackupSummary: BackupSummary? = null,
    val restoreSheetState: RestoreSheetState? = null,
    val isBackupBusy: Boolean = false
)

private data class SettingsTransientState(
    val feedbackMessage: String? = null,
    val showExportBackupSheet: Boolean = false,
    val exportBackupSummary: BackupSummary? = null,
    val restoreSheetState: RestoreSheetState? = null,
    val isBackupBusy: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesDataStore: PreferencesDataStore,
    private val securityPreferences: SecurityPreferences,
    private val appLockManager: AppLockManager,
    private val subscriptionRepository: SubscriptionRepository,
    private val transactionRepository: TransactionRepository,
    private val processSubscriptionsUseCase: ProcessSubscriptionsUseCase,
    private val evaluateBudgetEventsUseCase: EvaluateBudgetEventsUseCase,
    private val backupManager: BackupManager,
    private val xlsxExporter: XlsxExporter,
    private val spreadsheetImporter: SpreadsheetImporter,
    private val csvExporter: CsvExporter,
    private val reminderScheduler: ReminderScheduler,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val transientState = MutableStateFlow(SettingsTransientState())

    private var pendingBackupPassword: CharArray? = null
    private var pendingIncludePreferences: Boolean = true

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesDataStore.userPreferences,
        securityPreferences.settings,
        preferencesDataStore.backupStatus,
        subscriptionRepository.observeAll(),
        transientState
    ) { prefs, security, backupStatus, subs, transient ->
        SettingsUiState(
            preferences = prefs,
            security = security,
            backupStatus = backupStatus,
            subscriptions = subs,
            feedbackMessage = transient.feedbackMessage,
            showExportBackupSheet = transient.showExportBackupSheet,
            exportBackupSummary = transient.exportBackupSummary,
            restoreSheetState = transient.restoreSheetState,
            isBackupBusy = transient.isBackupBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    override fun onCleared() {
        clearPendingBackupCredentials()
        super.onCleared()
    }

    fun clearFeedback() {
        transientState.update { it.copy(feedbackMessage = null) }
    }

    fun showFeedback(message: String) {
        transientState.update { it.copy(feedbackMessage = message) }
    }

    fun suppressNextBackgroundLock() {
        appLockManager.suppressNextBackgroundLock()
    }

    // --- Security settings ---

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityPreferences.setAppLockEnabled(enabled)
            appLockManager.onLockEnabledToggled(enabled)
            showFeedback(
                if (enabled) "Bloqueo de aplicación activado" else "Bloqueo de aplicación desactivado"
            )
        }
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        viewModelScope.launch {
            securityPreferences.setAutoLockTimeout(timeout)
        }
    }

    fun setScreenSecurityEnabled(enabled: Boolean) {
        viewModelScope.launch {
            securityPreferences.setScreenSecurityEnabled(enabled)
        }
    }

    fun setHideAmountsInNotifications(enabled: Boolean) {
        viewModelScope.launch {
            securityPreferences.setHideAmountsInNotifications(enabled)
        }
    }

    fun setAllowQuickReplyWhenLocked(allowed: Boolean) {
        viewModelScope.launch {
            securityPreferences.setAllowQuickReplyWhenLocked(allowed)
        }
    }

    // --- Appearance & Coach ---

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

    // --- Reminders ---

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
        val state = uiState.value
        val effectiveQuickReply = state.preferences.reminderConfig.quickReplyEnabled &&
            (!state.security.appLockEnabled || state.security.allowQuickReplyWhenLocked)
        notificationHelper.showDailyReminderNotification(quickReplyEnabled = effectiveQuickReply)
        showFeedback("Notificación de prueba enviada")
    }

    // --- Subscriptions ---

    fun saveSubscription(subscription: Subscription) {
        viewModelScope.launch {
            if (subscription.id == 0L) {
                subscriptionRepository.insert(subscription)
            } else {
                subscriptionRepository.update(subscription)
            }
            val registered = processSubscriptionsUseCase()
            runCatching { evaluateBudgetEventsUseCase(emitSystemNotifications = false) }
            showFeedback(
                if (registered.isNotEmpty()) {
                    "Gasto fijo guardado y registrado para este mes"
                } else {
                    "Gasto fijo guardado"
                }
            )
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
            showFeedback("Gasto fijo eliminado")
        }
    }

    // --- Complete Encrypted Backups (.platitalk) ---

    fun defaultBackupFileName(): String = BackupManager.defaultBackupFileName()

    fun openExportBackupSheet() {
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) { backupManager.collectCurrentSummary() }
            transientState.update {
                it.copy(
                    exportBackupSummary = summary,
                    showExportBackupSheet = true
                )
            }
        }
    }

    fun dismissExportBackupSheet() {
        transientState.update { it.copy(showExportBackupSheet = false) }
    }

    fun prepareBackupExport(password: CharArray?, includePreferences: Boolean) {
        clearPendingBackupCredentials()
        pendingBackupPassword = password?.copyOf()
        if (password != null) Arrays.fill(password, '\u0000')
        pendingIncludePreferences = includePreferences
        transientState.update { it.copy(showExportBackupSheet = false) }
    }

    fun cancelPendingBackupExport() {
        clearPendingBackupCredentials()
    }

    fun completeBackupExportToUri(uri: Uri) {
        val passwordCopy = pendingBackupPassword?.copyOf()
        val includePrefs = pendingIncludePreferences
        clearPendingBackupCredentials()

        viewModelScope.launch {
            transientState.update { it.copy(isBackupBusy = true) }
            try {
                val summary = withContext(Dispatchers.Default) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        backupManager.exportBackup(
                            outputStream = out,
                            password = passwordCopy,
                            includePreferences = includePrefs
                        )
                    } ?: error("No se pudo abrir el destino para escritura")
                }
                val encTag = if (passwordCopy != null && passwordCopy.isNotEmpty()) "cifrada" else "sin cifrar"
                showFeedback(
                    "Copia completa $encTag guardada (${summary.transactionsCount} mov. · ${summary.subscriptionsCount} gastos fijos)"
                )
            } catch (err: Throwable) {
                showFeedback("Error al crear copia: ${err.localizedMessage ?: "desconocido"}")
            } finally {
                if (passwordCopy != null) Arrays.fill(passwordCopy, '\u0000')
                transientState.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun inspectBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            transientState.update { it.copy(isBackupBusy = true) }
            try {
                val inspection = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        backupManager.readAndInspect(input)
                    } ?: error("No se pudo abrir el archivo de respaldo")
                }
                val sheetState = when (inspection) {
                    is BackupInspection.NeedsPassword -> RestoreSheetState.NeedsPassword(
                        header = inspection.header,
                        rawBytes = inspection.rawBytes
                    )
                    is BackupInspection.Ready -> RestoreSheetState.Preview(
                        header = inspection.header,
                        payload = inspection.payload
                    )
                }
                transientState.update {
                    it.copy(restoreSheetState = sheetState, isBackupBusy = false)
                }
            } catch (err: Throwable) {
                transientState.update { it.copy(isBackupBusy = false) }
                showFeedback("No se pudo leer la copia: ${err.localizedMessage ?: "archivo inválido"}")
            }
        }
    }

    fun unlockRestoreBackup(password: CharArray) {
        val current = transientState.value.restoreSheetState as? RestoreSheetState.NeedsPassword ?: run {
            Arrays.fill(password, '\u0000')
            return
        }
        val passwordCopy = password.copyOf()
        Arrays.fill(password, '\u0000')

        viewModelScope.launch {
            transientState.update {
                it.copy(restoreSheetState = current.copy(isBusy = true, errorMessage = null))
            }
            try {
                val ready = withContext(Dispatchers.Default) {
                    backupManager.decryptBackup(current.rawBytes, passwordCopy)
                }
                transientState.update {
                    it.copy(
                        restoreSheetState = RestoreSheetState.Preview(
                            header = ready.header,
                            payload = ready.payload
                        )
                    )
                }
            } catch (err: BackupException) {
                transientState.update {
                    it.copy(
                        restoreSheetState = current.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Contraseña incorrecta"
                        )
                    )
                }
            } catch (err: Throwable) {
                transientState.update {
                    it.copy(
                        restoreSheetState = current.copy(
                            isBusy = false,
                            errorMessage = err.localizedMessage ?: "No se pudo descifrar la copia"
                        )
                    )
                }
            } finally {
                Arrays.fill(passwordCopy, '\u0000')
            }
        }
    }

    fun confirmRestoreBackup(
        payload: BackupPayload,
        mode: RestoreMode,
        restorePreferences: Boolean
    ) {
        val current = transientState.value.restoreSheetState as? RestoreSheetState.Preview ?: return
        viewModelScope.launch {
            transientState.update {
                it.copy(restoreSheetState = current.copy(isBusy = true))
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    backupManager.restoreBackup(
                        payload = payload,
                        mode = mode,
                        restorePreferences = restorePreferences
                    )
                }
            }.onSuccess { result ->
                transientState.update { it.copy(restoreSheetState = null) }
                showFeedback(
                    buildString {
                        append("Copia restaurada: ${result.transactionsImported} mov.")
                        if (result.subscriptionsImported > 0) append(" · ${result.subscriptionsImported} gastos fijos")
                        if (result.transactionsSkipped > 0) append(" · ${result.transactionsSkipped} duplicados omitidos")
                    }
                )
            }.onFailure { err ->
                transientState.update { it.copy(restoreSheetState = current.copy(isBusy = false)) }
                showFeedback("Error al restaurar copia: ${err.localizedMessage ?: "desconocido"}")
            }
        }
    }

    fun dismissRestoreSheet() {
        transientState.update { it.copy(restoreSheetState = null) }
    }

    private fun clearPendingBackupCredentials() {
        pendingBackupPassword?.let { Arrays.fill(it, '\u0000') }
        pendingBackupPassword = null
        pendingIncludePreferences = true
    }

    // --- Spreadsheets: Native Excel (.xlsx) & CSV ---

    fun defaultXlsxFileName(): String = XlsxExporter.defaultFileName()

    fun defaultExportFileName(): String = CsvExporter.defaultFileName()

    fun exportXlsxToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val transactions = transactionRepository.getAllSnapshot()
                val subscriptions = subscriptionRepository.getAllSnapshot()
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        xlsxExporter.writeToStream(transactions, subscriptions, out)
                    } ?: error("No se pudo abrir el destino para escritura")
                }
                transactions.size to subscriptions.size
            }.onSuccess { (txCount, subCount) ->
                showFeedback(
                    "Excel (.xlsx) exportado: $txCount movimientos y $subCount gastos fijos (3 hojas)"
                )
            }.onFailure { err ->
                showFeedback("Error al exportar Excel: ${err.localizedMessage ?: "desconocido"}")
            }
        }
    }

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
                showFeedback("CSV exportado correctamente ($count registros)")
            }.onFailure { err ->
                showFeedback("Error al exportar CSV: ${err.localizedMessage ?: "desconocido"}")
            }
        }
    }

    fun importSpreadsheetFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        spreadsheetImporter.importFromStream(input)
                    } ?: error("No se pudo abrir la hoja de cálculo")
                }
            }.onSuccess { result ->
                // Evaluate surprise unlock immediately if imported data spans >= 1 month
                runCatching {
                    evaluateBudgetEventsUseCase(emitSystemNotifications = true)
                }
                showFeedback(
                    buildString {
                        append("${result.formatLabel} importado: ${result.importedCount}")
                        if (result.skippedDuplicates > 0) append(" · Duplicados omitidos: ${result.skippedDuplicates}")
                        if (result.skippedInvalid > 0) append(" · Inválidos: ${result.skippedInvalid}")
                    }
                )
            }.onFailure { err ->
                showFeedback("Error al importar archivo: ${err.localizedMessage ?: "desconocido"}")
            }
        }
    }
}
