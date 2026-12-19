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
     * Ultraclear optical profile: minimal frost sigma (~3px CSS equiv.) so rim refraction stays razor-sharp.
     */
    SUTIL(
        label = "Sutil",
        blurDp = 1.5f,
        overlayBlurDp = 8f,
        refractionStrength = 0.80f,
        dispersionStrength = 0.20f,
        lightAlpha = 0.10f,
        darkAlpha = 0.12f,
        specularStrength = 0.95f
    ),

    /**
     * Balanced iOS 27 reference profile (Android sigma 3dp ~= CSS/Figma frost 6, overlay 12dp, refraction 0.72).
     */
    EQUILIBRADO(
        label = "Equilibrado",
        blurDp = 3f,
        overlayBlurDp = 12f,
        refractionStrength = 0.72f,
        dispersionStrength = 0.16f,
        lightAlpha = 0.16f,
        darkAlpha = 0.18f,
        specularStrength = 1.0f
    ),

    /**
     * Tinted / higher-diffusion profile for stronger separation over busy content.
     */
    INTENSO(
        label = "Intenso",
        blurDp = 6.5f,
        overlayBlurDp = 18f,
        refractionStrength = 0.54f,
        dispersionStrength = 0.08f,
        lightAlpha = 0.32f,
        darkAlpha = 0.34f,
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
