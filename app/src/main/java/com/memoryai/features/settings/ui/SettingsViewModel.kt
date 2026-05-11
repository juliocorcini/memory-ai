package com.memoryai.features.settings.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.model.CloudAudioStrategy
import com.memoryai.core.database.dao.AiProcessingLogDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.dao.SyncQueueDao
import com.memoryai.core.network.BetaCheckInManager
import com.memoryai.features.settings.data.ExportManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val userName: String = "Memory AI",
    val userEmail: String = "",
    val userPhotoUri: String = "",
    val memoryCount: Int = 0,
    val peopleCount: Int = 0,
    val avgInferenceMs: Float = 0f,
    val notificationsEnabled: Boolean = true,
    val locationEnabled: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val theme: String = "system",
    val preferredLanguage: String = "auto",
    val exporting: Boolean = false,
    val exportUri: Uri? = null,
    val error: String? = null,
    val pendingSyncCount: Int = 0,
    val aiProcessingMode: String = "balanced",
    val cloudFallbackEnabled: Boolean = true,
    val enabledCloudProviders: Set<String> = setOf("gemini", "groq", "cerebras"),
    val cloudAudioStrategy: String = CloudAudioStrategy.AUTO,
    val betaTesterName: String = "",
    val betaTesterEmail: String = "",
    val betaCheckInLastSentAtMillis: Long = 0L,
    val betaCheckInSaving: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val exportManager: ExportManager,
    private val memoryDao: MemoryDao,
    private val personDao: PersonDao,
    private val aiLogDao: AiProcessingLogDao,
    private val syncQueueDao: SyncQueueDao,
    private val userPreferences: UserPreferences,
    private val betaCheckInManager: BetaCheckInManager,
    private val dispatchers: AppDispatchers
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadStats()
        viewModelScope.launch {
            userPreferences.settings.collect { settings ->
                _uiState.update {
                    it.copy(
                        userName = settings.userName,
                        userEmail = settings.userEmail,
                        userPhotoUri = settings.userPhotoUri,
                        notificationsEnabled = settings.notificationsEnabled,
                        locationEnabled = settings.locationEnabled,
                        autoBackupEnabled = settings.autoBackupEnabled,
                        theme = settings.theme,
                        preferredLanguage = settings.preferredLanguage,
                        aiProcessingMode = settings.aiProcessingMode,
                        cloudFallbackEnabled = settings.cloudFallbackEnabled,
                        enabledCloudProviders = settings.enabledCloudProviders,
                        cloudAudioStrategy = settings.cloudAudioStrategy,
                        betaTesterName = settings.betaTesterName,
                        betaTesterEmail = settings.betaTesterEmail,
                        betaCheckInLastSentAtMillis = settings.betaCheckInLastSentAtMillis,
                    )
                }
            }
        }
        viewModelScope.launch {
            syncQueueDao.observePendingCount().collect { count ->
                _uiState.update { it.copy(pendingSyncCount = count) }
            }
        }
    }

    private fun loadStats() {
        viewModelScope.launch(dispatchers.io) {
            try {
                val memories = memoryDao.getAll().size
                val avg = aiLogDao.averageInferenceMs() ?: 0f
                _uiState.value = _uiState.value.copy(
                    memoryCount = memories,
                    avgInferenceMs = avg
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load stats", e)
            }
        }
    }

    fun exportJson(context: Context) = export(context) { exportManager.exportToJson(it) }
    fun exportMarkdown(context: Context) = export(context) { exportManager.exportToMarkdown(it) }
    fun exportCsv(context: Context) = export(context) { exportManager.exportToCsv(it) }

    private fun export(context: Context, block: (Context) -> Uri) {
        viewModelScope.launch(dispatchers.io) {
            _uiState.value = _uiState.value.copy(exporting = true, error = null)
            try {
                val uri = block(context)
                _uiState.value = _uiState.value.copy(exporting = false, exportUri = uri)
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                _uiState.value = _uiState.value.copy(exporting = false, error = e.message)
            }
        }
    }

    fun shareExport(context: Context) {
        val uri = _uiState.value.exportUri ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Export"))
        _uiState.value = _uiState.value.copy(exportUri = null)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateNotificationsEnabled(enabled)
        }
    }

    fun toggleLocation(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateLocationEnabled(enabled)
        }
    }

    fun toggleAutoBackup(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateAutoBackupEnabled(enabled)
        }
    }

    fun setTheme(theme: String) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateTheme(theme)
        }
    }

    fun setPreferredLanguage(language: String) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updatePreferredLanguage(language)
        }
    }

    fun setAiProcessingMode(mode: String) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateAiProcessingMode(mode)
        }
    }

    fun setCloudFallbackEnabled(enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateCloudFallbackEnabled(enabled)
        }
    }

    fun toggleCloudProvider(provider: String, enabled: Boolean) {
        viewModelScope.launch(dispatchers.io) {
            val current = _uiState.value.enabledCloudProviders.toMutableSet()
            if (enabled) current.add(provider) else current.remove(provider)
            userPreferences.updateEnabledCloudProviders(current)
        }
    }

    fun setCloudAudioStrategy(strategy: String) {
        viewModelScope.launch(dispatchers.io) {
            userPreferences.updateCloudAudioStrategy(strategy)
        }
    }

    fun saveBetaTester(name: String, email: String) {
        viewModelScope.launch(dispatchers.io) {
            _uiState.update { it.copy(betaCheckInSaving = true, error = null) }
            try {
                betaCheckInManager.saveTesterAndCheckIn(name, email)
                _uiState.update { it.copy(betaCheckInSaving = false) }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save beta tester check-in", e)
                _uiState.update {
                    it.copy(
                        betaCheckInSaving = false,
                        error = e.message ?: "Unable to save beta tester info"
                    )
                }
            }
        }
    }

    companion object {
        private const val TAG = "SettingsViewModel"
    }
}
