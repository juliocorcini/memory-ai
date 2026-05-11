package com.memoryai.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.memoryai.core.language.AppLanguages
import com.memoryai.core.model.CloudAudioStrategy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "memory_ai_preferences")

data class UserSettings(
    val userName: String = "Memory AI",
    val userEmail: String = "",
    val userPhotoUri: String = "",
    val processingMode: String = "quality",
    val aiModelPreference: String = "gemma-4-e2b",
    val notificationsEnabled: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val locationEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val theme: String = "system",
    val preferredLanguage: String = AppLanguages.AUTO,
    val aiProcessingMode: String = "balanced",
    val cloudFallbackEnabled: Boolean = true,
    val enabledCloudProviders: Set<String> = setOf("gemini", "groq", "cerebras"),
    val aiInteractionLoggingEnabled: Boolean = false,
    /** `"auto"`, `"gemini_multimodal"`, or `"fast_split"` — see [com.memoryai.core.model.CloudAudioStrategy]. */
    val cloudAudioStrategy: String = CloudAudioStrategy.AUTO,
    val betaTesterName: String = "",
    val betaTesterEmail: String = "",
    val betaTesterConsentAtMillis: Long = 0L,
    val betaCheckInInstallId: String = "",
    val betaCheckInLastSentAtMillis: Long = 0L,
)

@Singleton
class UserPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val PROCESSING_MODE = stringPreferencesKey("processing_mode")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_PHOTO_URI = stringPreferencesKey("user_photo_uri")
        val AI_MODEL_PREFERENCE = stringPreferencesKey("ai_model_preference")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LOCATION_ENABLED = booleanPreferencesKey("location_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME = stringPreferencesKey("theme")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val AI_PROCESSING_MODE = stringPreferencesKey("ai_processing_mode")
        val CLOUD_FALLBACK_ENABLED = booleanPreferencesKey("cloud_fallback_enabled")
        val ENABLED_CLOUD_PROVIDERS = stringSetPreferencesKey("enabled_cloud_providers")
        val AI_INTERACTION_LOGGING = booleanPreferencesKey("ai_interaction_logging_enabled")
        val CLOUD_AUDIO_STRATEGY = stringPreferencesKey("cloud_audio_strategy")
        val BETA_TESTER_NAME = stringPreferencesKey("beta_tester_name")
        val BETA_TESTER_EMAIL = stringPreferencesKey("beta_tester_email")
        val BETA_TESTER_CONSENT_AT = longPreferencesKey("beta_tester_consent_at")
        val BETA_CHECKIN_INSTALL_ID = stringPreferencesKey("beta_checkin_install_id")
        val BETA_CHECKIN_LAST_SENT_AT = longPreferencesKey("beta_checkin_last_sent_at")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            userName = prefs[Keys.USER_NAME] ?: "Memory AI",
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            userPhotoUri = prefs[Keys.USER_PHOTO_URI] ?: "",
            processingMode = prefs[Keys.PROCESSING_MODE] ?: "quality",
            aiModelPreference = prefs[Keys.AI_MODEL_PREFERENCE] ?: "gemma-4-e2b",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            locationEnabled = prefs[Keys.LOCATION_ENABLED] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            theme = prefs[Keys.THEME] ?: "system",
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE]
                ?.let(AppLanguages::normalizeTag)
                ?: AppLanguages.defaultFromDevice(),
            aiProcessingMode = prefs[Keys.AI_PROCESSING_MODE] ?: "balanced",
            cloudFallbackEnabled = prefs[Keys.CLOUD_FALLBACK_ENABLED] ?: true,
            enabledCloudProviders = prefs[Keys.ENABLED_CLOUD_PROVIDERS]
                ?: setOf("gemini", "groq", "cerebras"),
            aiInteractionLoggingEnabled = prefs[Keys.AI_INTERACTION_LOGGING] ?: false,
            cloudAudioStrategy = CloudAudioStrategy.normalize(
                prefs[Keys.CLOUD_AUDIO_STRATEGY]
            ),
            betaTesterName = prefs[Keys.BETA_TESTER_NAME] ?: "",
            betaTesterEmail = prefs[Keys.BETA_TESTER_EMAIL] ?: "",
            betaTesterConsentAtMillis = prefs[Keys.BETA_TESTER_CONSENT_AT] ?: 0L,
            betaCheckInInstallId = prefs[Keys.BETA_CHECKIN_INSTALL_ID] ?: "",
            betaCheckInLastSentAtMillis = prefs[Keys.BETA_CHECKIN_LAST_SENT_AT] ?: 0L,
        )
    }

    suspend fun updateProcessingMode(mode: String) {
        context.dataStore.edit { it[Keys.PROCESSING_MODE] = mode }
    }

    suspend fun updateUserName(name: String) {
        context.dataStore.edit { it[Keys.USER_NAME] = name.trim().ifBlank { "Memory AI" } }
    }

    suspend fun updateUserEmail(email: String) {
        context.dataStore.edit { it[Keys.USER_EMAIL] = email.trim() }
    }

    suspend fun updateUserPhotoUri(uri: String) {
        context.dataStore.edit { it[Keys.USER_PHOTO_URI] = uri }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun updateAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun updateLocationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCATION_ENABLED] = enabled }
    }

    suspend fun updateOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateTheme(theme: String) {
        context.dataStore.edit { it[Keys.THEME] = theme }
    }

    suspend fun updatePreferredLanguage(language: String) {
        context.dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = AppLanguages.normalizeTag(language) }
    }

    suspend fun updateAiProcessingMode(mode: String) {
        context.dataStore.edit { it[Keys.AI_PROCESSING_MODE] = mode }
    }

    suspend fun updateCloudFallbackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLOUD_FALLBACK_ENABLED] = enabled }
    }

    suspend fun updateEnabledCloudProviders(providers: Set<String>) {
        context.dataStore.edit { it[Keys.ENABLED_CLOUD_PROVIDERS] = providers }
    }

    suspend fun updateAiInteractionLogging(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AI_INTERACTION_LOGGING] = enabled }
    }

    suspend fun updateCloudAudioStrategy(strategy: String) {
        val normalized = CloudAudioStrategy.normalize(strategy)
        context.dataStore.edit { it[Keys.CLOUD_AUDIO_STRATEGY] = normalized }
    }

    suspend fun updateBetaTesterInfo(name: String, email: String, consentAtMillis: Long) {
        context.dataStore.edit {
            it[Keys.BETA_TESTER_NAME] = name.trim()
            it[Keys.BETA_TESTER_EMAIL] = email.trim()
            it[Keys.BETA_TESTER_CONSENT_AT] = consentAtMillis
        }
    }

    suspend fun ensureBetaCheckInInstallId(): String {
        val updated = context.dataStore.edit { prefs ->
            if (prefs[Keys.BETA_CHECKIN_INSTALL_ID].isNullOrBlank()) {
                prefs[Keys.BETA_CHECKIN_INSTALL_ID] = UUID.randomUUID().toString()
            }
        }
        return updated[Keys.BETA_CHECKIN_INSTALL_ID].orEmpty()
    }

    suspend fun updateBetaCheckInLastSentAt(sentAtMillis: Long) {
        context.dataStore.edit { it[Keys.BETA_CHECKIN_LAST_SENT_AT] = sentAtMillis }
    }
}
