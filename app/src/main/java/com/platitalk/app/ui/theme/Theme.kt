package com.platitalk.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.platitalk.app.domain.model.AppThemeMode
import com.platitalk.app.domain.model.GlassIntensity

private val LocalPlatitalkColors = staticCompositionLocalOf {
    porcelanaColors(GlassIntensity.EQUILIBRADO)
}

private val LocalGlassIntensity = staticCompositionLocalOf {
    GlassIntensity.EQUILIBRADO
}

private val LocalReduceTransparency = staticCompositionLocalOf {
    false
}

object PlatitalkTheme {
    val colors: PlatitalkColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPlatitalkColors.current

    val glassIntensity: GlassIntensity
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassIntensity.current

    val reduceTransparency: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReduceTransparency.current
}

@Composable
fun resolveIsDarkTheme(themeMode: AppThemeMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (themeMode) {
        AppThemeMode.SISTEMA -> systemDark
        AppThemeMode.PORCELANA -> false
        AppThemeMode.GRAFITO -> true
    }
}

@Composable
fun PlatitalkTheme(
    themeMode: AppThemeMode = AppThemeMode.SISTEMA,
    glassIntensity: GlassIntensity = GlassIntensity.EQUILIBRADO,
    reduceTransparency: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = resolveIsDarkTheme(themeMode)
    val customColors = remember(isDark, glassIntensity, reduceTransparency) {
        if (isDark) {
            grafitoColors(glassIntensity, reduceTransparency)
        } else {
            porcelanaColors(glassIntensity, reduceTransparency)
        }
    }

    val m3Scheme = remember(customColors) {
        if (customColors.isDark) {
            darkColorScheme(
                primary = customColors.primaryBg,
                onPrimary = customColors.primaryInk,
                background = customColors.bgCanvas,
                onBackground = customColors.inkPrimary,
                surface = customColors.contentSurface,
                onSurface = customColors.inkPrimary,
                surfaceVariant = customColors.glassBase,
                onSurfaceVariant = customColors.inkSecondary,
                outline = customColors.hairline,
                error = customColors.danger,
                onError = customColors.primaryInk
            )
        } else {
            lightColorScheme(
                primary = customColors.primaryBg,
                onPrimary = customColors.primaryInk,
                background = customColors.bgCanvas,
                onBackground = customColors.inkPrimary,
                surface = customColors.contentSurface,
                onSurface = customColors.inkPrimary,
                surfaceVariant = customColors.glassBase,
                onSurfaceVariant = customColors.inkSecondary,
                outline = customColors.hairline,
                error = customColors.danger,
                onError = customColors.primaryInk
            )
        }
    }

    CompositionLocalProvider(
        LocalPlatitalkColors provides customColors,
        LocalGlassIntensity provides glassIntensity,
        LocalReduceTransparency provides reduceTransparency
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = PlatitalkTypography,
            content = content
        )
    }
}
