package com.platitalk.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.platitalk.app.ui.theme.LiquidGlassBackdrop
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme

/**
 * Full-screen Liquid Glass lock gate displayed before mounting any financial UI
 * whenever App Lock is active.
 */
@Composable
fun AppLockOverlay(
    errorMessage: String?,
    autoPromptKey: Int,
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val haptics = LocalPlatitalkHaptics.current

    LaunchedEffect(autoPromptKey) {
        onUnlockClick()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LiquidGlassBackdrop(modifier = Modifier.fillMaxSize())

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth(),
                strong = true,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(colors.glassBgStrong)
                            .border(1.dp, colors.hairline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = PlatitalkIcons.Lock,
                            contentDescription = "Platitalk bloqueada",
                            tint = colors.inkPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Text(
                        text = "Platitalk está protegida",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.inkPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Verifica tu huella, rostro o PIN del dispositivo para ver tus finanzas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary,
                        textAlign = TextAlign.Center
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.danger,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(colors.primaryBg)
                            .clickable {
                                haptics.navClick()
                                onUnlockClick()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Desbloquear",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryInk
                        )
                    }
                }
            }
        }
    }
}
