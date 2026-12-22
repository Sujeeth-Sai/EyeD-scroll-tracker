package com.example.data.prefs

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System");

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: LIGHT
    }
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val accessibilityConsentAccepted: Boolean = false,
    val dailyLimitMinutes: Int = 45,
    val continuousReminderEnabled: Boolean = true,
    val continuousReminderMinutes: Int = 15,
    val escalatingNudgesEnabled: Boolean = true,
    val trackReelsEnabled: Boolean = true,
    val trackShortsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val limit80NotifiedDate: String = "",
    val limit100NotifiedDate: String = "",
    val nudgesSnoozedUntilMs: Long = 0L,
    val nudgesMutedDate: String = "",
    val lastOverLimitNudgeMs: Long = 0L,
    val overLimitNudgeCount: Int = 0,
    val overLimitNudgeDate: String = "",
    val continuousNudgeCount: Int = 0,
    val lastServiceHeartbeatMs: Long = 0L,
    val wasTrackingPreviouslyEnabled: Boolean = false
)
