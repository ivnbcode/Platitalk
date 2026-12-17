package com.platitalk.app.domain.model

enum class AppThemeMode(val label: String) {
    SISTEMA("Sistema"),
    PORCELANA("Porcelana"),
    GRAFITO("Grafito")
}

enum class GlassIntensity(
    val label: String,
    val blurDp: Float,
    val lightAlpha: Float,
    val darkAlpha: Float,
    val specularStrength: Float
) {
    SUTIL("Sutil", 16f, 0.10f, 0.10f, 0.90f),
    EQUILIBRADO("Equilibrado", 24f, 0.16f, 0.15f, 1.0f),
    INTENSO("Intenso", 34f, 0.28f, 0.26f, 1.0f)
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
    val hapticsEnabled: Boolean = true,
    val reminderConfig: ReminderConfig = ReminderConfig(),
    val budget: BudgetPreferencesState = BudgetPreferencesState()
)
