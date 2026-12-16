package com.platitalk.app.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.tabularNumbers
import java.util.Locale

@Composable
fun UpdateAvailableBanner(
    updateState: UpdateUiState,
    onOpenSheet: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val info = updateState.activeUpdateInfo ?: return

    val subtitle = when (val status = updateState.status) {
        is UpdateStatus.Downloading -> {
            if (status.progress >= 0f) {
                "Descargando… ${(status.progress * 100).toInt()}%"
            } else {
                "Descargando actualización…"
            }
        }
        is UpdateStatus.ReadyToInstall -> "Lista para instalar · Toca aquí"
        else -> "Platitalk v${info.versionName} lista para descargar"
    }

    val actionLabel = when (updateState.status) {
        is UpdateStatus.Downloading -> "Ver"
        is UpdateStatus.ReadyToInstall -> "Instalar"
        else -> "Actualizar"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape = RoundedCornerShape(18.dp), strong = true)
            .clickable { onOpenSheet() }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = PlatitalkIcons.Download,
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(18.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Nueva actualización",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.inkPrimary,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                color = colors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.primaryBg)
                .clickable { onOpenSheet() }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primaryInk
            )
        }

        Icon(
            imageVector = PlatitalkIcons.Close,
            contentDescription = "Cerrar aviso",
            tint = colors.inkSecondary,
            modifier = Modifier
                .size(16.dp)
                .clickable { onDismiss() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateBottomSheet(
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallNow: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val info = updateState.activeUpdateInfo ?: return

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassSheetBg,
        contentColor = colors.inkPrimary,
        scrimColor = colors.glassSheetScrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.inkSecondary.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Nueva versión disponible",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "v${updateState.currentVersionName}  →  v${info.versionName}",
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                        color = colors.inkSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.glassBg)
                        .border(1.dp, colors.hairline, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PlatitalkIcons.Download,
                        contentDescription = null,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Changelog card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.glassBg)
                    .border(1.dp, colors.hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Novedades",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inkSecondary
                )
                Text(
                    text = info.changelog,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkPrimary
                )
            }

            // Progress / status block
            when (val status = updateState.status) {
                is UpdateStatus.Downloading -> {
                    val progress = status.progress.coerceIn(0f, 1f)
                    val downloadedMb = status.downloadedBytes / (1024f * 1024f)
                    val totalText = if (status.totalBytes > 0L) {
                        val totalMb = status.totalBytes / (1024f * 1024f)
                        String.format(Locale.US, "%.1f / %.1f MB · %d%%", downloadedMb, totalMb, (progress * 100).toInt())
                    } else {
                        String.format(Locale.US, "%.1f MB descargados", downloadedMb)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Descargando APK…",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = totalText,
                                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                                color = colors.inkSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.hairline)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(if (status.progress >= 0f) progress.coerceAtLeast(0.04f) else 0.45f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.inkPrimary)
                            )
                        }
                    }
                }

                is UpdateStatus.ReadyToInstall -> {
                    Text(
                        text = if (updateState.needsInstallPermissionHint) {
                            "Activa «Permitir desde esta fuente» para Platitalk en Ajustes y luego toca «Instalar ahora»."
                        } else {
                            "Descarga completada. Tus datos y movimientos se conservan al actualizar."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }

                is UpdateStatus.Error -> {
                    Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.danger
                    )
                }

                else -> {
                    Text(
                        text = "La actualización se descarga directo en tu dispositivo sin perder tus registros.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
            }

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(colors.glassBg)
                        .border(1.dp, colors.hairline, CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Más tarde",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary
                    )
                }

                val isDownloading = updateState.status is UpdateStatus.Downloading
                val isReady = updateState.status is UpdateStatus.ReadyToInstall
                val primaryText = when (updateState.status) {
                    is UpdateStatus.Downloading -> "Descargando…"
                    is UpdateStatus.ReadyToInstall -> "Instalar ahora"
                    is UpdateStatus.Error -> "Reintentar"
                    else -> "Descargar y actualizar"
                }

                Box(
                    modifier = Modifier
                        .weight(1.5f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDownloading) colors.primaryBg.copy(alpha = 0.4f) else colors.primaryBg
                        )
                        .clickable(enabled = !isDownloading) {
                            if (isReady) onInstallNow() else onStartDownload()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = primaryText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryInk
                    )
                }
            }
        }
    }
}
