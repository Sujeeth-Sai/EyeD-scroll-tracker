package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.eyeDDataStore: DataStore<Preferences> by preferencesDataStore(name = "eyed_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACCESSIBILITY_CONSENT = booleanPreferencesKey("accessibility_consent")
        val DAILY_LIMIT_MINUTES = intPreferencesKey("daily_limit_minutes")
        val CONTINUOUS_REMINDER_ENABLED = booleanPreferencesKey("continuous_reminder_enabled")
        val CONTINUOUS_REMINDER_MINUTES = intPreferencesKey("continuous_reminder_minutes")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LIMIT_80_NOTIFIED_DATE = stringPreferencesKey("limit_80_notified_date")
        val LIMIT_100_NOTIFIED_DATE = stringPreferencesKey("limit_100_notified_date")
        val LAST_SERVICE_HEARTBEAT_MS = longPreferencesKey("last_service_heartbeat_ms")
        val WAS_TRACKING_PREVIOUSLY_ENABLED = booleanPreferencesKey("was_tracking_previously_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = context.eyeDDataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            accessibilityConsentAccepted = prefs[Keys.ACCESSIBILITY_CONSENT] ?: false,
            dailyLimitMinutes = (prefs[Keys.DAILY_LIMIT_MINUTES] ?: 45).coerceIn(10, 240),
            continuousReminderEnabled = prefs[Keys.CONTINUOUS_REMINDER_ENABLED] ?: true,
            continuousReminderMinutes = (prefs[Keys.CONTINUOUS_REMINDER_MINUTES] ?: 15).coerceIn(5, 60),
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE]),
            limit80NotifiedDate = prefs[Keys.LIMIT_80_NOTIFIED_DATE] ?: "",
            limit100NotifiedDate = prefs[Keys.LIMIT_100_NOTIFIED_DATE] ?: "",
            lastServiceHeartbeatMs = prefs[Keys.LAST_SERVICE_HEARTBEAT_MS] ?: 0L,
            wasTrackingPreviouslyEnabled = prefs[Keys.WAS_TRACKING_PREVIOUSLY_ENABLED] ?: false
        )
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.eyeDDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setAccessibilityConsent(accepted: Boolean) {
        context.eyeDDataStore.edit { it[Keys.ACCESSIBILITY_CONSENT] = accepted }
    }

    suspend fun setDailyLimitMinutes(minutes: Int) {
        context.eyeDDataStore.edit { it[Keys.DAILY_LIMIT_MINUTES] = minutes.coerceIn(10, 240) }
    }

    suspend fun setContinuousReminderEnabled(enabled: Boolean) {
        context.eyeDDataStore.edit { it[Keys.CONTINUOUS_REMINDER_ENABLED] = enabled }
    }

    suspend fun setContinuousReminderMinutes(minutes: Int) {
        context.eyeDDataStore.edit { it[Keys.CONTINUOUS_REMINDER_MINUTES] = minutes.coerceIn(5, 60) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.eyeDDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun markLimit80Notified(dateKey: String) {
        context.eyeDDataStore.edit { it[Keys.LIMIT_80_NOTIFIED_DATE] = dateKey }
    }

    suspend fun markLimit100Notified(dateKey: String) {
        context.eyeDDataStore.edit { it[Keys.LIMIT_100_NOTIFIED_DATE] = dateKey }
    }

    suspend fun recordServiceHeartbeat(timestampMs: Long, enabled: Boolean) {
        context.eyeDDataStore.edit {
            it[Keys.LAST_SERVICE_HEARTBEAT_MS] = timestampMs
            it[Keys.WAS_TRACKING_PREVIOUSLY_ENABLED] = enabled
        }
    }

    suspend fun resetNotificationDates() {
        context.eyeDDataStore.edit {
            it[Keys.LIMIT_80_NOTIFIED_DATE] = ""
            it[Keys.LIMIT_100_NOTIFIED_DATE] = ""
        }
    }
}
