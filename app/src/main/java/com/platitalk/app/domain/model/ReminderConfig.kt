package com.platitalk.app.domain.model

enum class AppThemeMode(val label: String) {
    SISTEMA("Sistema"),
    PORCELANA("Porcelana"),
    GRAFITO("Grafito")
}

enum class GlassIntensity(
    val label: String,
    val blurDp: Float,
    val overlayBlurDp: Float,
    val refractionStrength: Float,
    val dispersionStrength: Float,
    val lightAlpha: Float,
    val darkAlpha: Float,
    val specularStrength: Float
) {
    /**
     * Ultraclear optical profile: minimal frost so background lines refract crisply at the rim.
     */
    SUTIL(
        label = "Sutil",
        blurDp = 4f,
        overlayBlurDp = 12f,
        refractionStrength = 0.78f,
        dispersionStrength = 0.20f,
        lightAlpha = 0.11f,
        darkAlpha = 0.13f,
        specularStrength = 0.94f
    ),

    /**
     * Balanced iOS 27 reference profile (frost=6, overlay=16, refraction=0.70, dispersion<=0.20).
     */
    EQUILIBRADO(
        label = "Equilibrado",
        blurDp = 6f,
        overlayBlurDp = 16f,
        refractionStrength = 0.70f,
        dispersionStrength = 0.16f,
        lightAlpha = 0.18f,
        darkAlpha = 0.20f,
        specularStrength = 1.0f
    ),

    /**
     * Tinted / higher-diffusion profile for stronger separation over busy content.
     */
    INTENSO(
        label = "Intenso",
        blurDp = 11f,
        overlayBlurDp = 22f,
        refractionStrength = 0.52f,
        dispersionStrength = 0.08f,
        lightAlpha = 0.34f,
        darkAlpha = 0.36f,
        specularStrength = 1.0f
    )
}

/**
 * Day-of-week indices use java.time.DayOfWeek values: 1 = Monday (L) .. 7 = Sunday (D).
 */
data class ReminderConfig(
    val enabled: Boolean = false,
    val times: List<String> = listOf("13:30", "20:30"),
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val smartModeOnlyIfNoEntriesToday: Boolean = true,
    val quickReplyEnabled: Boolean = true
)

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SISTEMA,
    val glassIntensity: GlassIntensity = GlassIntensity.EQUILIBRADO,
    val reduceTransparency: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val reminderConfig: ReminderConfig = ReminderConfig(),
    val budget: BudgetPreferencesState = BudgetPreferencesState()
)
