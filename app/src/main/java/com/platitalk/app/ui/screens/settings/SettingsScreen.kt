package com.platitalk.app.ui.screens.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.platitalk.app.data.backup.BackupPayload
import com.platitalk.app.data.backup.RestoreMode
import com.platitalk.app.data.spreadsheet.XlsxExporter
import com.platitalk.app.domain.model.AppThemeMode
import com.platitalk.app.domain.model.BudgetCoachTone
import com.platitalk.app.domain.model.GlassIntensity
import com.platitalk.app.domain.model.Subscription
import com.platitalk.app.security.AutoLockTimeout
import com.platitalk.app.security.BiometricAuthHelper
import com.platitalk.app.ui.components.ExportBackupSheet
import com.platitalk.app.ui.components.GlassHairlineHorizontal
import com.platitalk.app.ui.components.LiquidGlassCard
import com.platitalk.app.ui.components.RestoreBackupSheet
import com.platitalk.app.ui.components.SlidingSegmentedControl
import com.platitalk.app.ui.components.UpdateStatus
import com.platitalk.app.ui.components.UpdateUiState
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.liquidPressScale
import com.platitalk.app.ui.theme.tabularNumbers
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    updateState: UpdateUiState,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onGlassIntensitySelected: (GlassIntensity) -> Unit,
    onToggleReduceTransparency: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onBudgetCoachToneSelected: (BudgetCoachTone) -> Unit,
    onToggleBudgetNotifications: (Boolean) -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onAddReminderTime: (String) -> Unit,
    onRemoveReminderTime: (String) -> Unit,
    onToggleReminderDay: (Int) -> Unit,
    onToggleSmartMode: (Boolean) -> Unit,
    onToggleQuickReply: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onOpenNewSubscription: () -> Unit,
    onEditSubscription: (Subscription) -> Unit,
    onToggleSubscriptionActive: (Subscription, Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onAutoLockTimeoutSelected: (AutoLockTimeout) -> Unit,
    onToggleScreenSecurity: (Boolean) -> Unit,
    onToggleHideAmountsInNotifications: (Boolean) -> Unit,
    onToggleAllowQuickReplyWhenLocked: (Boolean) -> Unit,
    onSuppressNextLock: () -> Unit,
    onShowFeedback: (String) -> Unit,
    onOpenExportBackupSheet: () -> Unit,
    onDismissExportBackupSheet: () -> Unit,
    onPrepareBackupExport: (CharArray?, Boolean) -> Unit,
    onCancelPendingBackupExport: () -> Unit,
    onCompleteBackupExportUri: (Uri) -> Unit,
    onInspectBackupUri: (Uri) -> Unit,
    onUnlockRestoreBackup: (CharArray) -> Unit,
    onConfirmRestoreBackup: (BackupPayload, RestoreMode, Boolean) -> Unit,
    onDismissRestoreSheet: () -> Unit,
    defaultBackupFileName: () -> String,
    onExportXlsxUri: (Uri) -> Unit,
    defaultXlsxFileName: () -> String,
    onExportCsvUri: (Uri) -> Unit,
    onImportSpreadsheetUri: (Uri) -> Unit,
    defaultExportFileName: () -> String,
    onClearFeedback: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val reminderConfig = uiState.preferences.reminderConfig
    val security = uiState.security

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (msg != null) {
            if (msg.contains("error", ignoreCase = true) || msg.contains("no se pudo", ignoreCase = true)) {
                haptics.warning()
            } else {
                haptics.success()
            }
            delay(3600)
            onClearFeedback()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleReminders(granted)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            onCompleteBackupExportUri(uri)
        } else {
            onCancelPendingBackupExport()
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInspectBackupUri(uri)
    }

    val exportXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(XlsxExporter.MIME_TYPE_XLSX)
    ) { uri ->
        if (uri != null) onExportXlsxUri(uri)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsvUri(uri)
    }

    val importSpreadsheetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportSpreadsheetUri(uri)
    }

    fun handleAppLockToggle(enable: Boolean) {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            onShowFeedback("No se pudo iniciar la verificación biométrica")
            return
        }
        if (enable && !BiometricAuthHelper.canAuthenticate(context)) {
            onShowFeedback("Configura primero una huella, rostro o PIN en tu teléfono")
            return
        }
        BiometricAuthHelper.authenticate(
            activity = activity,
            title = if (enable) "Activar bloqueo de Platitalk" else "Desactivar bloqueo de Platitalk",
            subtitle = if (enable) {
                "Confirma tu identidad para proteger tus finanzas"
            } else {
                "Confirma tu identidad para quitar el bloqueo"
            },
            onSuccess = { onToggleAppLock(enable) },
            onError = { err -> onShowFeedback(err) }
        )
    }

    fun handleRemindersToggle(enable: Boolean) {
        if (!enable) {
            onToggleReminders(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onToggleReminders(true)
            } else {
                onSuppressNextLock()
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onToggleReminders(true)
        }
    }

    fun openTimePicker() {
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
                onAddReminderTime(formatted)
            },
            19,
            0,
            true
        ).show()
    }

    val dayLabels = listOf(
        1 to "L",
        2 to "M",
        3 to "X",
        4 to "J",
        5 to "V",
        6 to "S",
        7 to "D"
    )

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    com.platitalk.app.ui.theme.FrostedTopBarLayout(
        listState = listState,
        headerHeight = 52.dp,
        modifier = modifier,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val backInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .liquidPressScale(backInteraction, pressedScale = 0.91f)
                        .liquidGlass(
                            shape = CircleShape,
                            strong = false,
                            elevation = 3.dp,
                            interactionSource = backInteraction
                        )
                        .clickable(
                            interactionSource = backInteraction,
                            indication = null
                        ) {
                            haptics.navClick()
                            onBackClick()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PlatitalkIcons.ArrowLeft,
                        contentDescription = "Volver",
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary
                )
            }
        }
    ) { topContentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = topContentPadding,
                bottom = 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {

        // Feedback banner
        item(key = "feedback_banner") {
            AnimatedVisibility(visible = uiState.feedbackMessage != null) {
                uiState.feedbackMessage?.let { msg ->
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
                                .clickable { onClearFeedback() }
                        )
                    }
                }
            }
        }

        // 1. Appearance (Liquid Glass)
        item(key = "section_appearance") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Apariencia · Liquid Glass")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "Tema",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SlidingSegmentedControl(
                        options = AppThemeMode.entries,
                        selected = uiState.preferences.themeMode,
                        labelProvider = { it.label },
                        onSelect = onThemeModeSelected,
                        embedded = true
                    )
                    if (uiState.preferences.themeMode == AppThemeMode.SISTEMA) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Se adapta automáticamente al modo claro (Porcelana) u oscuro (Grafito) de tu teléfono.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Intensidad de vidrio",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SlidingSegmentedControl(
                        options = GlassIntensity.entries,
                        selected = uiState.preferences.glassIntensity,
                        labelProvider = { it.label },
                        onSelect = onGlassIntensitySelected,
                        embedded = true,
                        modifier = Modifier.alpha(if (uiState.preferences.reduceTransparency) 0.45f else 1f)
                    )
                    if (uiState.preferences.reduceTransparency) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Anulado mientras «Reducir transparencia» está activado.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    GlassHairlineHorizontal()
                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = "Reducir transparencia",
                        subtitle = "Usa superficies opacas de alto contraste para máxima legibilidad",
                        checked = uiState.preferences.reduceTransparency,
                        onCheckedChange = onToggleReduceTransparency
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    GlassHairlineHorizontal()
                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = "Respuesta háptica",
                        subtitle = "Vibraciones sutiles al navegar, dictar y registrar",
                        checked = uiState.preferences.hapticsEnabled,
                        onCheckedChange = onToggleHaptics
                    )
                }
            }
        }

        // 1b. Budget & Coach settings — strictly hidden during Month 1 (zero spoilers)
        if (uiState.preferences.budget.unlocked) {
            item(key = "section_budget_coach") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Presupuesto y Coach")
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Text(
                            text = "Tono del coach financiero",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SlidingSegmentedControl(
                            options = BudgetCoachTone.entries,
                            selected = uiState.preferences.budget.coachTone,
                            labelProvider = { it.label },
                            onSelect = onBudgetCoachToneSelected,
                            embedded = true
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (uiState.preferences.budget.coachTone == BudgetCoachTone.CON_CARACTER) {
                                "Felicitaciones efusivas y regaños cariñosos cuando te pasas de la meta."
                            } else {
                                "Mensajes calmados y alentadores sobre tu ritmo de gasto."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        GlassHairlineHorizontal()
                        Spacer(modifier = Modifier.height(12.dp))

                        SettingsSwitchRow(
                            title = "Avisos de presupuesto y logros",
                            subtitle = "Alertas al cruzar 80%/100%, ascensos de confianza y cierre mensual",
                            checked = uiState.preferences.budget.notificationsEnabled,
                            onCheckedChange = onToggleBudgetNotifications
                        )
                    }
                }
            }
        }

        // 2. Recurring Monthly Fixed Expenses & Subscriptions
        item(key = "section_subscriptions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("Gastos fijos y suscripciones")
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.primaryBg)
                            .clickable {
                                haptics.navClick()
                                onOpenNewSubscription()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.Plus,
                            contentDescription = "Nuevo gasto fijo",
                            tint = colors.primaryInk,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Nuevo",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryInk
                        )
                    }
                }

                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    if (uiState.subscriptions.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Sin gastos fijos automáticos",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "Agrega arriendo, internet, cuotas o suscripciones. Se registran solos cada mes, 100% offline.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkSecondary
                            )
                        }
                    } else {
                        uiState.subscriptions.forEachIndexed { index, sub ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptics.navClick()
                                        onEditSubscription(sub)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = sub.description,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (sub.active) colors.inkPrimary else colors.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Día ${sub.dayOfMonth} de cada mes · ${Formatters.formatAmount(sub.amount)}",
                                        style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                                        color = colors.inkSecondary
                                    )
                                }
                                Switch(
                                    checked = sub.active,
                                    onCheckedChange = {
                                        haptics.toggle()
                                        onToggleSubscriptionActive(sub, it)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.primaryInk,
                                        checkedTrackColor = colors.primaryBg,
                                        uncheckedThumbColor = colors.inkSecondary,
                                        uncheckedTrackColor = colors.hairline
                                    )
                                )
                            }
                            if (index < uiState.subscriptions.lastIndex) {
                                GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))
                            }
                        }
                    }
                }
            }
        }

        // 3. Offline Reminders & Quick Reply
        item(key = "section_reminders") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Recordatorios locales")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    SettingsSwitchRow(
                        title = "Recordatorios diarios",
                        subtitle = "Alertas locales sin conexión a internet",
                        checked = reminderConfig.enabled,
                        onCheckedChange = { handleRemindersToggle(it) }
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    GlassHairlineHorizontal()
                    Spacer(modifier = Modifier.height(14.dp))

                    // Editable time pills
                    Text(
                        text = "Horarios",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        reminderConfig.times.forEach { hhmm ->
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.glassBgStrong)
                                    .border(1.dp, colors.hairline, CircleShape)
                                    .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = hhmm,
                                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                    color = colors.inkPrimary
                                )
                                Icon(
                                    imageVector = PlatitalkIcons.Close,
                                    contentDescription = "Quitar $hhmm",
                                    tint = colors.inkSecondary,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            haptics.tick()
                                            onRemoveReminderTime(hhmm)
                                        }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(1.dp, colors.hairline, CircleShape)
                                .clickable {
                                    haptics.tick()
                                    openTimePicker()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = PlatitalkIcons.Plus,
                                contentDescription = "Añadir hora",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Hora",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Circular Day-of-week selector (L M X J V S D)
                    Text(
                        text = "Días activos",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dayLabels.forEach { (dayNum, label) ->
                            val selected = dayNum in reminderConfig.daysOfWeek
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.primaryBg else colors.glassBg)
                                    .border(1.dp, if (selected) colors.primaryBg else colors.hairline, CircleShape)
                                    .clickable {
                                        haptics.tick()
                                        onToggleReminderDay(dayNum)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (selected) colors.primaryInk else colors.inkSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    GlassHairlineHorizontal()
                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = "Modo inteligente",
                        subtitle = "Solo avisar si no hay registros hoy",
                        checked = reminderConfig.smartModeOnlyIfNoEntriesToday,
                        onCheckedChange = onToggleSmartMode
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SettingsSwitchRow(
                        title = "Respuesta rápida en notificación",
                        subtitle = "Registra escribiendo desde la barra sin abrir la app",
                        checked = reminderConfig.quickReplyEnabled,
                        onCheckedChange = onToggleQuickReply
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(CircleShape)
                            .border(1.dp, colors.hairline, CircleShape)
                            .clickable { onSendTestNotification() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Probar notificación ahora",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkPrimary
                        )
                    }
                }
            }
        }

        // 4. Security & Privacy
        item(key = "section_security") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Seguridad y privacidad")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    SettingsSwitchRow(
                        title = "Bloqueo con huella o PIN",
                        subtitle = "Usa la biometría o clave de tu teléfono para abrir Platitalk",
                        checked = security.appLockEnabled,
                        onCheckedChange = { handleAppLockToggle(it) }
                    )

                    AnimatedVisibility(visible = security.appLockEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(14.dp))
                            GlassHairlineHorizontal()
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Bloqueo automático al salir",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SlidingSegmentedControl(
                                options = AutoLockTimeout.entries,
                                selected = security.autoLockTimeout,
                                labelProvider = { it.label },
                                onSelect = onAutoLockTimeoutSelected,
                                embedded = true
                            )

                            Spacer(modifier = Modifier.height(14.dp))
                            SettingsSwitchRow(
                                title = "Permitir respuesta rápida con bloqueo",
                                subtitle = "Registra gastos desde la notificación sin desbloquear la app",
                                checked = security.allowQuickReplyWhenLocked,
                                onCheckedChange = onToggleAllowQuickReplyWhenLocked
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    GlassHairlineHorizontal()
                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = "Bloquear capturas y recientes",
                        subtitle = "Impide capturas de pantalla y oculta tus saldos en apps recientes",
                        checked = security.screenSecurityEnabled,
                        onCheckedChange = onToggleScreenSecurity
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    GlassHairlineHorizontal()
                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsSwitchRow(
                        title = "Ocultar montos en notificaciones",
                        subtitle = "Muestra avisos genéricos sin valores ni descripciones",
                        checked = security.hideAmountsInNotifications,
                        onCheckedChange = onToggleHideAmountsInNotifications
                    )
                }
            }
        }

        // 5. Complete Encrypted Backups (.platitalk) & Native Excel (.xlsx) / CSV
        item(key = "section_backup_and_spreadsheets") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Copias de seguridad y hojas de cálculo")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    // Last backup status indicator
                    val lastBackupLabel = formatLastBackupStatus(
                        timestampMs = uiState.backupStatus.lastBackupAtEpochMs,
                        encrypted = uiState.backupStatus.lastBackupEncrypted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.Shield,
                            contentDescription = null,
                            tint = if (uiState.backupStatus.lastBackupAtEpochMs != null) {
                                colors.income
                            } else {
                                colors.inkSecondary
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = lastBackupLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                    }

                    GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))

                    SettingsActionRow(
                        icon = PlatitalkIcons.Lock,
                        title = "Crear copia completa (.platitalk)",
                        subtitle = "Respalda todo: movimientos, gastos fijos, presupuesto y ajustes (AES-256)",
                        enabled = !uiState.isBackupBusy,
                        onClick = {
                            haptics.navClick()
                            onOpenExportBackupSheet()
                        }
                    )

                    GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))

                    SettingsActionRow(
                        icon = PlatitalkIcons.Key,
                        title = "Restaurar copia completa (.platitalk)",
                        subtitle = "Vista previa antes de combinar o reemplazar tus datos",
                        enabled = !uiState.isBackupBusy,
                        onClick = {
                            haptics.navClick()
                            onSuppressNextLock()
                            importBackupLauncher.launch(
                                arrayOf(
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        }
                    )

                    GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))

                    Text(
                        text = "Excel y Google Sheets (Local o Google Drive)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                    )

                    SettingsActionRow(
                        icon = PlatitalkIcons.FileSpreadsheet,
                        title = "Exportar a Excel (.xlsx)",
                        subtitle = "3 hojas: Movimientos, Gastos fijos y Resumen mensual",
                        onClick = {
                            haptics.navClick()
                            onSuppressNextLock()
                            exportXlsxLauncher.launch(defaultXlsxFileName())
                        }
                    )

                    GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))

                    SettingsActionRow(
                        icon = PlatitalkIcons.Download,
                        title = "Importar Excel o CSV (.xlsx / .csv)",
                        subtitle = "Detecta el formato automáticamente, omite duplicados y preserva emojis",
                        onClick = {
                            haptics.navClick()
                            onSuppressNextLock()
                            importSpreadsheetLauncher.launch(
                                arrayOf(
                                    XlsxExporter.MIME_TYPE_XLSX,
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/plain",
                                    "application/octet-stream"
                                )
                            )
                        }
                    )

                    GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))

                    SettingsActionRow(
                        icon = PlatitalkIcons.Upload,
                        title = "Exportar CSV (UTF-8)",
                        subtitle = "Solo movimientos · Formato ligero de texto plano",
                        onClick = {
                            haptics.navClick()
                            onSuppressNextLock()
                            exportCsvLauncher.launch(defaultExportFileName())
                        }
                    )
                }
            }
        }

        // 5. In-app Updates
        item(key = "section_updates") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Actualizaciones")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    val info = updateState.activeUpdateInfo
                    val subtitle = when (val st = updateState.status) {
                        is UpdateStatus.Checking -> "Buscando nueva versión…"
                        is UpdateStatus.Available -> "Nueva versión v${st.info.versionName} disponible"
                        is UpdateStatus.Downloading -> "Descargando v${st.info.versionName}…"
                        is UpdateStatus.ReadyToInstall -> "v${st.info.versionName} lista para instalar"
                        else -> updateState.manualStatusMessage ?: "Versión instalada v${updateState.currentVersionName}"
                    }
                    val buttonLabel = when (updateState.status) {
                        is UpdateStatus.Checking -> "Buscando…"
                        is UpdateStatus.Available -> "Actualizar a v${info?.versionName}"
                        is UpdateStatus.Downloading -> "Ver descarga"
                        is UpdateStatus.ReadyToInstall -> "Instalar ahora"
                        else -> "Buscar actualizaciones"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Platitalk v${updateState.currentVersionName}",
                                style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                                color = colors.inkPrimary
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (info != null) colors.income else colors.inkSecondary
                            )
                        }
                        if (info != null) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.income)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(if (info != null) colors.primaryBg else colors.glassBg)
                            .border(1.dp, if (info != null) colors.primaryBg else colors.hairline, CircleShape)
                            .clickable(enabled = updateState.status !is UpdateStatus.Checking) {
                                onCheckForUpdate()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = buttonLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (info != null) colors.primaryInk else colors.inkPrimary
                        )
                    }
                }
            }
        }

        // 6. Creator / Social Links
        item(key = "section_social_links") {
            fun openExternalUrl(url: String) {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("Creador y redes")
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    SocialLinkRow(
                        icon = PlatitalkIcons.GitHub,
                        title = "GitHub",
                        handle = "@ivnbcode",
                        onClick = { openExternalUrl("https://github.com/ivnbcode") }
                    )
                    GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))
                    SocialLinkRow(
                        icon = PlatitalkIcons.YouTube,
                        title = "YouTube",
                        handle = "@ivanbtz",
                        onClick = { openExternalUrl("https://www.youtube.com/@ivanbtz") }
                    )
                    GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))
                    SocialLinkRow(
                        icon = PlatitalkIcons.Instagram,
                        title = "Instagram",
                        handle = "@ivanbtz6",
                        onClick = { openExternalUrl("https://www.instagram.com/ivanbtz6") }
                    )
                }
            }
        }

        // Minimalist footer
        item(key = "about_footer") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Platitalk v${updateState.currentVersionName} · Liquid Glass · 120 Hz",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }
        }
        }
    }

    if (uiState.showExportBackupSheet && uiState.exportBackupSummary != null) {
        ExportBackupSheet(
            summary = uiState.exportBackupSummary,
            isBusy = uiState.isBackupBusy,
            onDismiss = onDismissExportBackupSheet,
            onConfirmExport = { password, includePreferences ->
                onPrepareBackupExport(password, includePreferences)
                onSuppressNextLock()
                exportBackupLauncher.launch(defaultBackupFileName())
            }
        )
    }

    uiState.restoreSheetState?.let { restoreState ->
        RestoreBackupSheet(
            state = restoreState,
            onDismiss = onDismissRestoreSheet,
            onUnlockWithPassword = onUnlockRestoreBackup,
            onConfirmRestore = onConfirmRestoreBackup
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.inkPrimary,
                modifier = Modifier.size(19.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
            }
        }
        Icon(
            imageVector = PlatitalkIcons.ChevronRight,
            contentDescription = null,
            tint = colors.inkSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun formatLastBackupStatus(timestampMs: Long?, encrypted: Boolean): String {
    if (timestampMs == null) return "Aún no has creado una copia de seguridad completa"
    val formatted = runCatching {
        val zdt = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault())
        DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale("es", "CO")).format(zdt)
    }.getOrDefault("reciente")
    val tag = if (encrypted) "Cifrada AES-256" else "Sin contraseña"
    return "Última copia: $formatted · $tag"
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

@Composable
private fun SocialLinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    handle: String,
    onClick: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = colors.inkPrimary,
                modifier = Modifier.size(19.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Text(
                    text = handle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
            }
        }
        Icon(
            imageVector = PlatitalkIcons.ArrowUpRight,
            contentDescription = "Abrir $title",
            tint = colors.inkSecondary,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
        color = PlatitalkTheme.colors.inkSecondary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                haptics.toggle()
                onCheckedChange(next)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.primaryInk,
                checkedTrackColor = colors.primaryBg,
                uncheckedThumbColor = colors.inkSecondary,
                uncheckedTrackColor = colors.hairline
            )
        )
    }
}
