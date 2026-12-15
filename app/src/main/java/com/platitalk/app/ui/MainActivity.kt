package com.platitalk.app.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.domain.model.AppThemeMode
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.UserPreferences
import com.platitalk.app.notifications.NotificationHelper
import com.platitalk.app.ui.components.EditTransactionSheet
import com.platitalk.app.ui.components.FloatingPillDock
import com.platitalk.app.ui.components.PlatitalkTab
import com.platitalk.app.ui.components.SubscriptionSheet
import com.platitalk.app.ui.components.UpdateBottomSheet
import com.platitalk.app.ui.components.UpdateViewModel
import com.platitalk.app.ui.components.VoiceBottomSheet
import com.platitalk.app.ui.screens.charts.ChartsScreen
import com.platitalk.app.ui.screens.charts.ChartsViewModel
import com.platitalk.app.ui.screens.home.HomeScreen
import com.platitalk.app.ui.screens.home.HomeViewModel
import com.platitalk.app.ui.screens.settings.SettingsScreen
import com.platitalk.app.ui.screens.settings.SettingsViewModel
import com.platitalk.app.ui.theme.LocalHazeState
import com.platitalk.app.ui.theme.PlatitalkTheme
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesDataStore: PreferencesDataStore

    private val openVoiceSignal = mutableStateOf(false)
    private val openUpdateSignal = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleLaunchIntent(intent)

        setContent {
            val prefs by preferencesDataStore.userPreferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val isDark = prefs.themeMode == AppThemeMode.GRAFITO

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            PlatitalkTheme(
                themeMode = prefs.themeMode,
                glassIntensity = prefs.glassIntensity
            ) {
                PlatitalkRoot(
                    openVoiceFromIntent = openVoiceSignal.value,
                    onConsumeOpenVoiceIntent = { openVoiceSignal.value = false },
                    openUpdateFromIntent = openUpdateSignal.value,
                    onConsumeOpenUpdateIntent = { openUpdateSignal.value = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_VOICE, false) == true) {
            openVoiceSignal.value = true
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_VOICE)
        }
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_UPDATE, false) == true) {
            openUpdateSignal.value = true
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_UPDATE)
        }
    }
}

@Composable
private fun PlatitalkRoot(
    openVoiceFromIntent: Boolean,
    onConsumeOpenVoiceIntent: () -> Unit,
    openUpdateFromIntent: Boolean,
    onConsumeOpenUpdateIntent: () -> Unit,
    homeViewModel: HomeViewModel = hiltViewModel(),
    chartsViewModel: ChartsViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val chartsState by chartsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(PlatitalkTab.HOME) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var editingSubscription by remember { mutableStateOf<Subscription?>(null) }
    var showNewSubscriptionSheet by remember { mutableStateOf(false) }

    LaunchedEffect(openVoiceFromIntent) {
        if (openVoiceFromIntent) {
            selectedTab = PlatitalkTab.HOME
            showVoiceSheet = true
            onConsumeOpenVoiceIntent()
        }
    }

    LaunchedEffect(openUpdateFromIntent) {
        if (openUpdateFromIntent) {
            updateViewModel.checkSilently(openSheetIfAvailable = true)
            onConsumeOpenUpdateIntent()
        }
    }

    val hazeState = remember { HazeState() }
    val colors = PlatitalkTheme.colors

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle architectural atmospheric backdrop (no neon, no saturated colors) as HazeSource
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.bgCanvasAtmosphereTop,
                                colors.bgCanvas,
                                colors.bgCanvasAtmosphereBottom
                            )
                        )
                    )
            ) {
                Crossfade(
                    targetState = selectedTab,
                    label = "tab_crossfade"
                ) { tab ->
                    when (tab) {
                        PlatitalkTab.HOME -> HomeScreen(
                            uiState = homeState,
                            updateState = updateState,
                            onFilterSelected = homeViewModel::onFilterSelected,
                            onNlpInputChanged = homeViewModel::onNlpInputChanged,
                            onSubmitNlp = homeViewModel::submitNaturalLanguageInput,
                            onTransactionClick = { editingTransaction = it },
                            onBellClick = { selectedTab = PlatitalkTab.SETTINGS },
                            onDismissBanner = homeViewModel::clearStatusBanner,
                            onOpenUpdateSheet = updateViewModel::openUpdateSheet,
                            onDismissUpdateBanner = updateViewModel::dismissBanner
                        )

                        PlatitalkTab.CHARTS -> ChartsScreen(
                            uiState = chartsState,
                            onPeriodSelected = chartsViewModel::onPeriodSelected,
                            onFocusSelected = chartsViewModel::onFocusSelected,
                            onCategorySelected = chartsViewModel::onCategorySelected,
                            onDaySelected = chartsViewModel::onDaySelected,
                            onFlowPointSelected = chartsViewModel::onFlowPointSelected,
                            onTransactionClick = { editingTransaction = it }
                        )

                        PlatitalkTab.SETTINGS -> SettingsScreen(
                            uiState = settingsState,
                            updateState = updateState,
                            onThemeModeSelected = settingsViewModel::setThemeMode,
                            onGlassIntensitySelected = settingsViewModel::setGlassIntensity,
                            onToggleReminders = settingsViewModel::toggleRemindersEnabled,
                            onAddReminderTime = settingsViewModel::addReminderTime,
                            onRemoveReminderTime = settingsViewModel::removeReminderTime,
                            onToggleReminderDay = settingsViewModel::toggleReminderDay,
                            onToggleSmartMode = settingsViewModel::toggleSmartMode,
                            onToggleQuickReply = settingsViewModel::toggleQuickReply,
                            onSendTestNotification = settingsViewModel::sendTestNotification,
                            onOpenNewSubscription = { showNewSubscriptionSheet = true },
                            onEditSubscription = { editingSubscription = it },
                            onToggleSubscriptionActive = settingsViewModel::toggleSubscriptionActive,
                            onExportCsvUri = settingsViewModel::exportCsvToUri,
                            onImportCsvUri = settingsViewModel::importCsvFromUri,
                            defaultExportFileName = settingsViewModel::defaultExportFileName,
                            onClearFeedback = settingsViewModel::clearFeedback,
                            onCheckForUpdate = updateViewModel::checkManually
                        )
                    }
                }
            }

            // Floating Liquid Glass Pill Dock + Voice Orb
            FloatingPillDock(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it },
                onVoiceClick = { showVoiceSheet = true },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Voice bottom sheet
        if (showVoiceSheet) {
            VoiceBottomSheet(
                history = homeState.allTransactions,
                existingCategories = homeState.existingCategories,
                autoStartListening = true,
                onDismiss = { showVoiceSheet = false },
                onConfirmDrafts = { drafts ->
                    homeViewModel.saveParsedDrafts(drafts)
                    showVoiceSheet = false
                }
            )
        }

        // Edit transaction sheet
        editingTransaction?.let { tx ->
            EditTransactionSheet(
                transaction = tx,
                existingCategories = homeState.existingCategories,
                onDismiss = { editingTransaction = null },
                onSave = { updated, createSub, subDay ->
                    homeViewModel.saveEditedTransaction(updated, createSub, subDay)
                    editingTransaction = null
                },
                onDelete = { toDelete ->
                    homeViewModel.deleteTransaction(toDelete)
                    editingTransaction = null
                }
            )
        }

        // Create/Edit subscription sheet
        if (showNewSubscriptionSheet || editingSubscription != null) {
            SubscriptionSheet(
                subscription = editingSubscription,
                onDismiss = {
                    showNewSubscriptionSheet = false
                    editingSubscription = null
                },
                onSave = { sub ->
                    settingsViewModel.saveSubscription(sub)
                    showNewSubscriptionSheet = false
                    editingSubscription = null
                },
                onDelete = editingSubscription?.let { sub ->
                    {
                        settingsViewModel.deleteSubscription(sub)
                        editingSubscription = null
                    }
                }
            )
        }

        // In-app Update bottom sheet
        if (updateState.showSheet && updateState.activeUpdateInfo != null) {
            UpdateBottomSheet(
                updateState = updateState,
                onDismiss = updateViewModel::dismissSheet,
                onStartDownload = { updateViewModel.startDownload(context) },
                onInstallNow = { updateViewModel.installReadyApk(context) }
            )
        }
    }
}
