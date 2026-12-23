package com.platitalk.app.ui

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.platitalk.app.data.local.PreferencesDataStore
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.UserPreferences
import com.platitalk.app.notifications.NotificationHelper
import com.platitalk.app.security.AppLockManager
import com.platitalk.app.security.BiometricAuthHelper
import com.platitalk.app.security.SecurityPreferences
import com.platitalk.app.security.SecuritySettings
import com.platitalk.app.ui.components.AdjustBalanceSheet
import com.platitalk.app.ui.components.AppLockOverlay
import com.platitalk.app.ui.components.BudgetUnlockCelebrationSheet
import com.platitalk.app.ui.components.EditTransactionSheet
import com.platitalk.app.ui.components.FloatingPillDock
import com.platitalk.app.ui.components.PlatitalkTab
import com.platitalk.app.ui.components.SubscriptionSheet
import com.platitalk.app.ui.components.UpdateBottomSheet
import com.platitalk.app.ui.components.UpdateViewModel
import com.platitalk.app.ui.components.VoiceBottomSheet
import com.platitalk.app.ui.screens.budget.BudgetScreen
import com.platitalk.app.ui.screens.budget.BudgetViewModel
import com.platitalk.app.ui.screens.charts.ChartsScreen
import com.platitalk.app.ui.screens.charts.ChartsViewModel
import com.platitalk.app.ui.screens.home.HomeScreen
import com.platitalk.app.ui.screens.home.HomeViewModel
import com.platitalk.app.ui.screens.search.SearchScreen
import com.platitalk.app.ui.screens.search.SearchViewModel
import com.platitalk.app.ui.screens.settings.SettingsScreen
import com.platitalk.app.ui.screens.settings.SettingsViewModel
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LiquidGlassBackdrop
import com.platitalk.app.ui.theme.LiquidLayerSource
import com.platitalk.app.ui.theme.LocalBackdropHazeState
import com.platitalk.app.ui.theme.LocalBackdropLayerSource
import com.platitalk.app.ui.theme.LocalContentHazeState
import com.platitalk.app.ui.theme.LocalContentLayerSource
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.recordLiquidLayerSource
import com.platitalk.app.ui.theme.rememberPlatitalkHaptics
import com.platitalk.app.ui.theme.resolveIsDarkTheme
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var preferencesDataStore: PreferencesDataStore
    @Inject lateinit var securityPreferences: SecurityPreferences
    @Inject lateinit var appLockManager: AppLockManager

    private val openVoiceSignal = mutableStateOf(false)
    private val openUpdateSignal = mutableStateOf(false)
    private val openBudgetSignal = mutableStateOf(false)
    private val lockPromptNonce = mutableIntStateOf(0)
    private var latestSecuritySettings: SecuritySettings? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AdaptiveOrientationPolicy.applyTo(this)
        requestMaxRefreshRate()
        handleLaunchIntent(intent)

        setContent {
            val prefs by preferencesDataStore.userPreferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val security by securityPreferences.settings.collectAsStateWithLifecycle(
                initialValue = null
            )
            val isLocked by appLockManager.isLocked.collectAsStateWithLifecycle()
            var lockSynced by remember { mutableStateOf(false) }
            var lockError by remember { mutableStateOf<String?>(null) }

            val isDark = resolveIsDarkTheme(prefs.themeMode)

            LaunchedEffect(security) {
                val sec = security ?: return@LaunchedEffect
                latestSecuritySettings = sec
                appLockManager.syncInitialState(sec.appLockEnabled)
                applyScreenSecurity(sec.screenSecurityEnabled)
                lockSynced = true
            }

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

            val haptics = rememberPlatitalkHaptics(enabled = prefs.hapticsEnabled)

            PlatitalkTheme(
                themeMode = prefs.themeMode,
                glassIntensity = prefs.glassIntensity,
                reduceTransparency = prefs.reduceTransparency
            ) {
                CompositionLocalProvider(LocalPlatitalkHaptics provides haptics) {
                    val loadedSecurity = security
                    when {
                        loadedSecurity == null || !lockSynced -> {
                            // Keep sensitive financial UI unmounted until security preferences & lock state load
                            LiquidGlassBackdrop(modifier = Modifier.fillMaxSize())
                        }
                        loadedSecurity.appLockEnabled && isLocked -> {
                            AppLockOverlay(
                                errorMessage = lockError,
                                autoPromptKey = lockPromptNonce.intValue,
                                onUnlockClick = {
                                    lockError = null
                                    BiometricAuthHelper.authenticate(
                                        activity = this@MainActivity,
                                        title = "Desbloquear Platitalk",
                                        subtitle = "Verifica tu identidad para continuar",
                                        onSuccess = {
                                            lockError = null
                                            appLockManager.markUnlocked()
                                        },
                                        onError = { err ->
                                            lockError = err
                                        }
                                    )
                                }
                            )
                        }
                        else -> {
                            PlatitalkRoot(
                                openVoiceFromIntent = openVoiceSignal.value,
                                onConsumeOpenVoiceIntent = { openVoiceSignal.value = false },
                                openUpdateFromIntent = openUpdateSignal.value,
                                onConsumeOpenUpdateIntent = { openUpdateSignal.value = false },
                                openBudgetFromIntent = openBudgetSignal.value,
                                onConsumeOpenBudgetIntent = { openBudgetSignal.value = false }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        latestSecuritySettings?.let { sec ->
            appLockManager.onActivityStarted(sec.appLockEnabled, sec.autoLockTimeout)
            if (sec.appLockEnabled && appLockManager.isLocked.value) {
                lockPromptNonce.intValue += 1
            }
        }
    }

    override fun onStop() {
        super.onStop()
        latestSecuritySettings?.let { sec ->
            appLockManager.onActivityStopped(sec.appLockEnabled, isChangingConfigurations)
        }
    }

    override fun onResume() {
        super.onResume()
        AdaptiveOrientationPolicy.applyTo(this)
        requestMaxRefreshRate()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AdaptiveOrientationPolicy.applyTo(this, newConfig)
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        AdaptiveOrientationPolicy.applyTo(this, newConfig)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun applyScreenSecurity(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /**
     * Explicitly requests the display's highest supported refresh rate (e.g. 120 Hz / 144 Hz)
     * at the native panel resolution so OEMs do not cap Platitalk at 60 Hz.
     */
    private fun requestMaxRefreshRate() {
        runCatching {
            val currentDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val activeMode = currentDisplay?.mode ?: return
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == activeMode.physicalWidth &&
                        it.physicalHeight == activeMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: currentDisplay.supportedModes.maxByOrNull { it.refreshRate }
                ?: return

            val params = window.attributes
            if (params.preferredDisplayModeId != bestMode.modeId ||
                params.preferredRefreshRate != bestMode.refreshRate
            ) {
                params.preferredDisplayModeId = bestMode.modeId
                params.preferredRefreshRate = bestMode.refreshRate
                window.attributes = params
            }
        }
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
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_BUDGET, false) == true) {
            openBudgetSignal.value = true
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_BUDGET)
        }
    }
}

@Composable
private fun PlatitalkRoot(
    openVoiceFromIntent: Boolean,
    onConsumeOpenVoiceIntent: () -> Unit,
    openUpdateFromIntent: Boolean,
    onConsumeOpenUpdateIntent: () -> Unit,
    openBudgetFromIntent: Boolean,
    onConsumeOpenBudgetIntent: () -> Unit,
    homeViewModel: HomeViewModel = hiltViewModel(),
    budgetViewModel: BudgetViewModel = hiltViewModel(),
    chartsViewModel: ChartsViewModel = hiltViewModel(),
    searchViewModel: SearchViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    updateViewModel: UpdateViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val budgetState by budgetViewModel.uiState.collectAsStateWithLifecycle()
    val chartsState by chartsViewModel.uiState.collectAsStateWithLifecycle()
    val searchState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(PlatitalkTab.HOME) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showAdjustBalanceSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var editingSubscription by remember { mutableStateOf<Subscription?>(null) }
    var showNewSubscriptionSheet by remember { mutableStateOf(false) }

    // Ensure selectedTab never stays on BUDGET if locked
    LaunchedEffect(budgetState.isUnlocked) {
        if (!budgetState.isUnlocked && selectedTab == PlatitalkTab.BUDGET) {
            selectedTab = PlatitalkTab.HOME
        }
    }

    val isAnySheetOpen = showVoiceSheet ||
        showAdjustBalanceSheet ||
        budgetState.showUnlockCelebration ||
        editingTransaction != null ||
        showNewSubscriptionSheet ||
        editingSubscription != null ||
        settingsState.showExportBackupSheet ||
        settingsState.restoreSheetState != null ||
        (updateState.showSheet && updateState.activeUpdateInfo != null)

    val colors = PlatitalkTheme.colors
    val reduceTransparency = PlatitalkTheme.reduceTransparency
    val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val enableOpticalCapture = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !reduceTransparency

    val sheetBackdropBlur by animateDpAsState(
        targetValue = if (isAnySheetOpen && supportsHardwareBlur && !reduceTransparency) 10.dp else 0.dp,
        animationSpec = tween(durationMillis = 160),
        label = "sheet_backdrop_blur"
    )

    BackHandler(enabled = showSettings) {
        showSettings = false
    }

    LaunchedEffect(openVoiceFromIntent) {
        if (openVoiceFromIntent) {
            showSettings = false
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

    LaunchedEffect(openBudgetFromIntent, budgetState.isUnlocked) {
        if (openBudgetFromIntent && budgetState.isUnlocked) {
            showSettings = false
            selectedTab = PlatitalkTab.BUDGET
            onConsumeOpenBudgetIntent()
        }
    }

    // Two-tier optical capture architecture for genuine Liquid Glass at locked 120 FPS:
    // - Android 13+ (API 33+): GraphicsLayer sources drive real AGSL SDF rim refraction.
    // - Android 12 (API 31–32): HazeState drives GPU RenderEffect blur fallback.
    // 1) backdropSource: architectural light field (Layer 1) for controls inside scrollable screens
    // 2) contentSource: Layer 1 + Layer 2 composite for floating Layer 3 controls (FloatingPillDock)
    val backdropHazeState = remember { HazeState() }
    val contentHazeState = remember { HazeState() }
    val backdropGraphicsLayer = rememberGraphicsLayer()
    val contentGraphicsLayer = rememberGraphicsLayer()
    val backdropLayerSource = remember(backdropGraphicsLayer) { LiquidLayerSource(backdropGraphicsLayer) }
    val contentLayerSource = remember(contentGraphicsLayer) { LiquidLayerSource(contentGraphicsLayer) }

    CompositionLocalProvider(
        LocalBackdropHazeState provides backdropHazeState,
        LocalContentHazeState provides contentHazeState,
        LocalBackdropLayerSource provides if (enableOpticalCapture) backdropLayerSource else null,
        LocalContentLayerSource provides if (enableOpticalCapture) contentLayerSource else null
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (sheetBackdropBlur > 0.dp) Modifier.blur(sheetBackdropBlur) else Modifier)
        ) {
            // Composite container recorded for Layer 3 (FloatingPillDock) real-time optical refraction
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (enableOpticalCapture) {
                            Modifier.recordLiquidLayerSource(contentLayerSource)
                        } else {
                            Modifier
                        }
                    )
            ) {
                // Layer 1: Architectural diffused light backdrop (source for in-screen controls)
                LiquidGlassBackdrop(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (enableOpticalCapture) {
                                Modifier.recordLiquidLayerSource(backdropLayerSource)
                            } else {
                                Modifier
                            }
                        )
                        .hazeSource(state = backdropHazeState)
                        .hazeSource(state = contentHazeState, zIndex = 0f)
                )

                // Layer 2: Active screen content (centered max-width 720dp on tablets / Samsung DeX)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = contentHazeState, zIndex = 1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val activeDestination = if (showSettings) "SETTINGS" else selectedTab.name
                    AnimatedContent(
                        targetState = activeDestination,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize(),
                        transitionSpec = {
                            val order = mapOf(
                                PlatitalkTab.HOME.name to 0,
                                PlatitalkTab.BUDGET.name to 1,
                                PlatitalkTab.CHARTS.name to 2,
                                PlatitalkTab.SEARCH.name to 3,
                                "SETTINGS" to 4
                            )
                            val from = order[initialState] ?: 0
                            val to = order[targetState] ?: 0
                            if (targetState == "SETTINGS" || initialState == "SETTINGS") {
                                val dir = if (targetState == "SETTINGS") 1 else -1
                                (fadeIn(tween(180)) + slideInHorizontally(tween(210)) { (it * 0.08f * dir).toInt() }) togetherWith
                                    (fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { (-it * 0.05f * dir).toInt() })
                            } else {
                                val dir = if (to >= from) 1 else -1
                                (fadeIn(tween(170)) + slideInHorizontally(tween(200)) { (it * 0.07f * dir).toInt() }) togetherWith
                                    (fadeOut(tween(130)) + slideOutHorizontally(tween(170)) { (-it * 0.05f * dir).toInt() })
                            }
                        },
                        label = "screen_transition"
                    ) { destination ->
                        when (destination) {
                            "SETTINGS" -> SettingsScreen(
                                uiState = settingsState,
                                updateState = updateState,
                                onThemeModeSelected = settingsViewModel::setThemeMode,
                                onGlassIntensitySelected = settingsViewModel::setGlassIntensity,
                                onToggleReduceTransparency = settingsViewModel::setReduceTransparency,
                                onToggleHaptics = settingsViewModel::setHapticsEnabled,
                                onBudgetCoachToneSelected = settingsViewModel::setBudgetCoachTone,
                                onToggleBudgetNotifications = settingsViewModel::setBudgetNotificationsEnabled,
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
                                onToggleAppLock = settingsViewModel::setAppLockEnabled,
                                onAutoLockTimeoutSelected = settingsViewModel::setAutoLockTimeout,
                                onToggleScreenSecurity = settingsViewModel::setScreenSecurityEnabled,
                                onToggleHideAmountsInNotifications = settingsViewModel::setHideAmountsInNotifications,
                                onToggleAllowQuickReplyWhenLocked = settingsViewModel::setAllowQuickReplyWhenLocked,
                                onSuppressNextLock = settingsViewModel::suppressNextBackgroundLock,
                                onShowFeedback = settingsViewModel::showFeedback,
                                onOpenExportBackupSheet = settingsViewModel::openExportBackupSheet,
                                onDismissExportBackupSheet = settingsViewModel::dismissExportBackupSheet,
                                onPrepareBackupExport = settingsViewModel::prepareBackupExport,
                                onCancelPendingBackupExport = settingsViewModel::cancelPendingBackupExport,
                                onCompleteBackupExportUri = settingsViewModel::completeBackupExportToUri,
                                onInspectBackupUri = settingsViewModel::inspectBackupFromUri,
                                onUnlockRestoreBackup = settingsViewModel::unlockRestoreBackup,
                                onConfirmRestoreBackup = settingsViewModel::confirmRestoreBackup,
                                onDismissRestoreSheet = settingsViewModel::dismissRestoreSheet,
                                defaultBackupFileName = settingsViewModel::defaultBackupFileName,
                                onExportXlsxUri = settingsViewModel::exportXlsxToUri,
                                defaultXlsxFileName = settingsViewModel::defaultXlsxFileName,
                                onExportCsvUri = settingsViewModel::exportCsvToUri,
                                onImportSpreadsheetUri = settingsViewModel::importSpreadsheetFromUri,
                                defaultExportFileName = settingsViewModel::defaultExportFileName,
                                onClearFeedback = settingsViewModel::clearFeedback,
                                onCheckForUpdate = updateViewModel::checkManually,
                                onBackClick = { showSettings = false }
                            )

                            PlatitalkTab.BUDGET.name -> BudgetScreen(
                                uiState = budgetState,
                                onSaveCategoryLimit = budgetViewModel::saveCategoryLimit,
                                onResetCategoryLimit = budgetViewModel::resetCategoryLimit,
                                onSaveSavingsGoal = budgetViewModel::saveSavingsGoal,
                                onSettingsClick = { showSettings = true }
                            )

                            PlatitalkTab.CHARTS.name -> ChartsScreen(
                                uiState = chartsState,
                                onPeriodSelected = chartsViewModel::onPeriodSelected,
                                onPreviousMonth = chartsViewModel::onPreviousMonth,
                                onNextMonth = chartsViewModel::onNextMonth,
                                onSelectMonth = chartsViewModel::onSelectMonth,
                                onFocusSelected = chartsViewModel::onFocusSelected,
                                onCategorySelected = chartsViewModel::onCategorySelected,
                                onDaySelected = chartsViewModel::onDaySelected,
                                onFlowPointSelected = chartsViewModel::onFlowPointSelected,
                                onTransactionClick = { editingTransaction = it },
                                onSettingsClick = { showSettings = true }
                            )

                            PlatitalkTab.SEARCH.name -> SearchScreen(
                                uiState = searchState,
                                onQueryChanged = searchViewModel::onQueryChanged,
                                onFilterSelected = searchViewModel::onFilterSelected,
                                onCategoryToggled = searchViewModel::onCategoryToggled,
                                onClearAll = searchViewModel::clearAll,
                                onTransactionClick = { editingTransaction = it },
                                onSettingsClick = { showSettings = true }
                            )

                            else -> HomeScreen(
                                uiState = homeState,
                                updateState = updateState,
                                budgetState = budgetState,
                                onPreviousMonth = homeViewModel::onPreviousMonth,
                                onNextMonth = homeViewModel::onNextMonth,
                                onToggleAllTime = homeViewModel::onToggleAllTime,
                                onFilterSelected = homeViewModel::onFilterSelected,
                                onNlpInputChanged = homeViewModel::onNlpInputChanged,
                                onSubmitNlp = homeViewModel::submitNaturalLanguageInput,
                                onTransactionClick = { editingTransaction = it },
                                onBellClick = { showSettings = true },
                                onDismissBanner = homeViewModel::clearStatusBanner,
                                onOpenUpdateSheet = updateViewModel::openUpdateSheet,
                                onDismissUpdateBanner = updateViewModel::dismissBanner,
                                onOpenBudget = { selectedTab = PlatitalkTab.BUDGET },
                                onOpenAdjustBalance = { showAdjustBalanceSheet = true }
                            )
                        }
                    }
                }
            }

            // Top Frosted Edge Effect: progressively blurs scrolling content like frosted crystal at top edge
            com.platitalk.app.ui.theme.TopFrostedEdgeOverlay(
                reduceTransparency = reduceTransparency,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Bottom Scroll Edge Effect: softens scrolling rows entering the floating dock zone
            // while keeping Layer 3 refractive controls visually distinct.
            AnimatedVisibility(
                visible = !showSettings,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                        .background(
                            Brush.verticalGradient(
                                0.0f to ComposeColor.Transparent,
                                0.52f to colors.scrollEdgeScrim.copy(alpha = if (reduceTransparency) 0.85f else 0.30f),
                                1.0f to colors.scrollEdgeScrim.copy(alpha = if (reduceTransparency) 0.98f else 0.68f)
                            )
                        )
                )
            }

            // Layer 3: Floating Liquid Glass Pill Dock (3 tabs in Month 1; 4th dynamic Meta tab after unlock)
            AnimatedVisibility(
                visible = !showSettings,
                enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
                exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                FloatingPillDock(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it },
                    onVoiceClick = { showVoiceSheet = true },
                    showBudgetTab = budgetState.isUnlocked
                )
            }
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

        // Guilt-free balance adjustment sheet
        if (showAdjustBalanceSheet) {
            val periodLabel = homeState.selectedMonth?.let { Formatters.formatMonthLabel(it) } ?: "Total"
            AdjustBalanceSheet(
                currentBalance = homeState.netBalance,
                periodLabel = periodLabel,
                onDismiss = { showAdjustBalanceSheet = false },
                onConfirmRealBalance = { realBalance ->
                    homeViewModel.adjustBalanceTo(realBalance)
                    showAdjustBalanceSheet = false
                }
            )
        }

        // One-time surprise achievement celebration sheet after Month 1 unlock
        if (budgetState.showUnlockCelebration) {
            BudgetUnlockCelebrationSheet(
                snapshot = budgetState.snapshot,
                onDismiss = budgetViewModel::dismissUnlockCelebration,
                onExploreBudget = {
                    budgetViewModel.dismissUnlockCelebration()
                    showSettings = false
                    selectedTab = PlatitalkTab.BUDGET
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

        // Create/Edit fixed expense / subscription sheet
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
                onStartDownload = {
                    settingsViewModel.suppressNextBackgroundLock()
                    updateViewModel.startDownload(context)
                },
                onInstallNow = {
                    settingsViewModel.suppressNextBackgroundLock()
                    updateViewModel.installReadyApk(context)
                }
            )
        }
    }
}
