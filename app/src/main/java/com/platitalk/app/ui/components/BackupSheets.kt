package com.platitalk.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.platitalk.app.data.backup.BackupEnvelopeHeader
import com.platitalk.app.data.backup.BackupPayload
import com.platitalk.app.data.backup.BackupSummary
import com.platitalk.app.data.backup.RestoreMode
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.tabularNumbers
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface RestoreSheetState {
    data class NeedsPassword(
        val header: BackupEnvelopeHeader,
        val rawBytes: ByteArray,
        val errorMessage: String? = null,
        val isBusy: Boolean = false
    ) : RestoreSheetState

    data class Preview(
        val header: BackupEnvelopeHeader,
        val payload: BackupPayload,
        val isBusy: Boolean = false
    ) : RestoreSheetState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBackupSheet(
    summary: BackupSummary,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmExport: (password: CharArray?, includePreferences: Boolean) -> Unit
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var encryptWithPassword by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var includePreferences by remember { mutableStateOf(true) }

    val passwordValid = !encryptWithPassword || (password.length >= 6 && password == confirmPassword)
    val passwordMismatch = encryptWithPassword && confirmPassword.isNotEmpty() && password != confirmPassword
    val passwordTooShort = encryptWithPassword && password.isNotEmpty() && password.length < 6

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        containerColor = colors.glassSheetBg,
        contentColor = colors.inkPrimary,
        scrimColor = colors.glassSheetScrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.glassBgStrong)
                        .border(1.dp, colors.hairline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PlatitalkIcons.Shield,
                        contentDescription = null,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column {
                    Text(
                        text = "Crear copia de seguridad completa",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Archivo .platitalk listo para tu teléfono o Google Drive",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }

            // Content summary pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.glassBg)
                    .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Contenido incluido",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkSecondary
                )
                Text(
                    text = buildString {
                        append("${summary.transactionsCount} movimientos")
                        append(" · ${summary.subscriptionsCount} gastos fijos")
                        if (summary.budgetOverridesCount > 0) {
                            append(" · ${summary.budgetOverridesCount} límites de presupuesto")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).tabularNumbers(),
                    color = colors.inkPrimary
                )
            }

            // Encryption toggle
            SheetSwitchRow(
                title = "Cifrar con contraseña (AES-256)",
                subtitle = "Recomendado si guardarás el archivo en Google Drive o la nube",
                checked = encryptWithPassword,
                onCheckedChange = { encryptWithPassword = it }
            )

            AnimatedVisibility(visible = encryptWithPassword) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPasswordField(
                        label = "Contraseña (mínimo 6 caracteres)",
                        value = password,
                        onValueChange = { password = it.take(64) }
                    )
                    GlassPasswordField(
                        label = "Confirmar contraseña",
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it.take(64) }
                    )
                    if (passwordTooShort) {
                        Text(
                            text = "Usa al menos 6 caracteres para una protección sólida.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.danger
                        )
                    } else if (passwordMismatch) {
                        Text(
                            text = "Las contraseñas no coinciden.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.danger
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.glassBgStrong)
                            .border(1.dp, colors.hairline, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Platitalk es 100% offline: si olvidas esta contraseña no es posible recuperar el contenido del archivo.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkSecondary
                        )
                    }
                }
            }

            GlassHairlineHorizontal()

            SheetSwitchRow(
                title = "Incluir ajustes y recordatorios",
                subtitle = "Tema, intensidad de vidrio, horarios de aviso y tono del coach",
                checked = includePreferences,
                onCheckedChange = { includePreferences = it }
            )

            Spacer(modifier = Modifier.height(2.dp))

            val canSubmit = passwordValid && !isBusy
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(if (canSubmit) colors.primaryBg else colors.primaryBg.copy(alpha = 0.3f))
                    .clickable(enabled = canSubmit) {
                        haptics.success()
                        val pwdChars = if (encryptWithPassword) password.toCharArray() else null
                        onConfirmExport(pwdChars, includePreferences)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isBusy) "Preparando copia…" else "Elegir destino y guardar",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryInk
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestoreBackupSheet(
    state: RestoreSheetState,
    onDismiss: () -> Unit,
    onUnlockWithPassword: (CharArray) -> Unit,
    onConfirmRestore: (payload: BackupPayload, mode: RestoreMode, restorePreferences: Boolean) -> Unit
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isBusy = when (state) {
        is RestoreSheetState.NeedsPassword -> state.isBusy
        is RestoreSheetState.Preview -> state.isBusy
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        containerColor = colors.glassSheetBg,
        contentColor = colors.inkPrimary,
        scrimColor = colors.glassSheetScrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { SheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (state) {
                is RestoreSheetState.NeedsPassword -> {
                    var password by remember { mutableStateOf("") }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.glassBgStrong)
                                .border(1.dp, colors.hairline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = PlatitalkIcons.Key,
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Copia de seguridad cifrada",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = formatBackupHeaderMeta(state.header),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }

                    GlassPasswordField(
                        label = "Ingresa la contraseña de la copia",
                        value = password,
                        onValueChange = { password = it.take(64) }
                    )

                    if (!state.errorMessage.isNullOrBlank()) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.danger
                        )
                    }

                    val canUnlock = password.isNotEmpty() && !state.isBusy
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(if (canUnlock) colors.primaryBg else colors.primaryBg.copy(alpha = 0.3f))
                            .clickable(enabled = canUnlock) {
                                haptics.navClick()
                                onUnlockWithPassword(password.toCharArray())
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.isBusy) "Descifrando…" else "Desbloquear copia",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryInk
                        )
                    }
                }

                is RestoreSheetState.Preview -> {
                    var restoreMode by remember { mutableStateOf(RestoreMode.MERGE) }
                    var restorePreferences by remember { mutableStateOf(state.payload.preferences != null) }
                    var confirmedReplace by remember { mutableStateOf(false) }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.glassBgStrong)
                                .border(1.dp, colors.hairline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = PlatitalkIcons.Shield,
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Restaurar copia de seguridad",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = formatBackupHeaderMeta(state.header),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }

                    // Preview counts
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.glassBg)
                            .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Resumen de la copia",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary
                        )
                        Text(
                            text = "${state.payload.transactions.size} movimientos · ${state.payload.subscriptions.size} gastos fijos · ${state.payload.budgetOverrides.size} límites de presupuesto",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium).tabularNumbers(),
                            color = colors.inkPrimary
                        )
                        Text(
                            text = if (state.header.encrypted) {
                                "Integridad verificada · Cifrada con AES-256"
                            } else {
                                "Integridad verificada (SHA-256) · Sin contraseña"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.income
                        )
                    }

                    Text(
                        text = "Modo de restauración",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                    SlidingSegmentedControl(
                        options = RestoreMode.entries,
                        selected = restoreMode,
                        labelProvider = { it.label },
                        onSelect = {
                            restoreMode = it
                            if (it == RestoreMode.MERGE) confirmedReplace = false
                        },
                        embedded = true
                    )

                    Text(
                        text = if (restoreMode == RestoreMode.MERGE) {
                            "Agrega los registros de esta copia conservando tus datos actuales y omitiendo duplicados."
                        } else {
                            "Borra todos los movimientos, gastos fijos y presupuestos actuales en este teléfono y los sustituye por los de esta copia."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (restoreMode == RestoreMode.REPLACE_ALL) colors.danger else colors.inkSecondary
                    )

                    AnimatedVisibility(visible = restoreMode == RestoreMode.REPLACE_ALL) {
                        SheetSwitchRow(
                            title = "Confirmar reemplazo total",
                            subtitle = "Entiendo que los datos actuales de este dispositivo se reemplazarán",
                            checked = confirmedReplace,
                            onCheckedChange = { confirmedReplace = it }
                        )
                    }

                    if (state.payload.preferences != null) {
                        GlassHairlineHorizontal()
                        SheetSwitchRow(
                            title = "Restaurar ajustes y recordatorios",
                            subtitle = "Aplica tema, efecto vidrio, horarios y estado del coach",
                            checked = restorePreferences,
                            onCheckedChange = { restorePreferences = it }
                        )
                    }

                    val canRestore = !state.isBusy && (restoreMode == RestoreMode.MERGE || confirmedReplace)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(if (canRestore) colors.primaryBg else colors.primaryBg.copy(alpha = 0.3f))
                            .clickable(enabled = canRestore) {
                                haptics.success()
                                onConfirmRestore(state.payload, restoreMode, restorePreferences)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                state.isBusy -> "Restaurando…"
                                restoreMode == RestoreMode.REPLACE_ALL -> "Reemplazar y restaurar"
                                else -> "Combinar datos ahora"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetDragHandle() {
    val colors = PlatitalkTheme.colors
    Box(
        modifier = Modifier
            .padding(top = 12.dp, bottom = 8.dp)
            .width(36.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(colors.inkSecondary.copy(alpha = 0.35f))
    )
}

@Composable
private fun SheetSwitchRow(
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
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = {
                haptics.toggle()
                onCheckedChange(it)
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

@Composable
private fun GlassPasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    val colors = PlatitalkTheme.colors
    var visible by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.inkSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.glassBg)
                .border(1.dp, colors.hairline, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.inkPrimary),
                cursorBrush = SolidColor(colors.inkPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (visible) PlatitalkIcons.EyeOff else PlatitalkIcons.Eye,
                contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña",
                tint = colors.inkSecondary,
                modifier = Modifier
                    .size(19.dp)
                    .clickable { visible = !visible }
            )
        }
    }
}

private fun formatBackupHeaderMeta(header: BackupEnvelopeHeader): String {
    val dateLabel = if (header.createdAtEpochMs > 0L) {
        runCatching {
            val zdt = Instant.ofEpochMilli(header.createdAtEpochMs).atZone(ZoneId.systemDefault())
            DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale("es", "CO")).format(zdt)
        }.getOrDefault("Fecha desconocida")
    } else {
        "Fecha desconocida"
    }
    return "$dateLabel · Platitalk v${header.appVersionName}"
}
