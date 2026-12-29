package com.vijay.aiphone.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vijay.aiphone.core.model.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.vijayDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vijay_ai_phone_prefs",
)

data class UserPreferences(
    val language: AppLanguage = AppLanguage.HINGLISH,
    val voiceOutputEnabled: Boolean = true,
    val memoryOptInEnabled: Boolean = false, // Opt-in by default for privacy
    val memoryRetentionDays: Int = 30,
    val floatingBubbleEnabled: Boolean = false,
)

@Singleton
class UserPreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_code")
        val VOICE_OUTPUT = booleanPreferencesKey("voice_output_enabled")
        val MEMORY_OPT_IN = booleanPreferencesKey("memory_opt_in_enabled")
        val MEMORY_RETENTION_DAYS = intPreferencesKey("memory_retention_days")
        val FLOATING_BUBBLE = booleanPreferencesKey("floating_bubble_enabled")
    }

    val preferences: Flow<UserPreferences> = context.vijayDataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.HINGLISH.code
        UserPreferences(
            language = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.HINGLISH,
            voiceOutputEnabled = prefs[Keys.VOICE_OUTPUT] ?: true,
            memoryOptInEnabled = prefs[Keys.MEMORY_OPT_IN] ?: false,
            memoryRetentionDays = (prefs[Keys.MEMORY_RETENTION_DAYS] ?: 30).coerceIn(1, 365),
            floatingBubbleEnabled = prefs[Keys.FLOATING_BUBBLE] ?: false,
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.vijayDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setVoiceOutputEnabled(enabled: Boolean) {
        context.vijayDataStore.edit { it[Keys.VOICE_OUTPUT] = enabled }
    }

    suspend fun setMemoryOptInEnabled(enabled: Boolean) {
        context.vijayDataStore.edit { it[Keys.MEMORY_OPT_IN] = enabled }
    }

    suspend fun setMemoryRetentionDays(days: Int) {
        context.vijayDataStore.edit { it[Keys.MEMORY_RETENTION_DAYS] = days.coerceIn(1, 365) }
    }

    suspend fun setFloatingBubbleEnabled(enabled: Boolean) {
        context.vijayDataStore.edit { it[Keys.FLOATING_BUBBLE] = enabled }
    }
}
