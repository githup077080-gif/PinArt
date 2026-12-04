package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PinArtApplication
import com.example.data.db.AiProviderEntity
import com.example.data.db.ApiLogEntity
import com.example.data.db.ImageSourceConfigEntity
import com.example.data.db.SourceLogEntity
import com.example.data.settings.PinArtAppSettings
import com.example.model.ApiUsageSummary
import com.example.storage.StorageStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PinArtApplication).container

    val settings: StateFlow<PinArtAppSettings> = container.settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PinArtAppSettings())

    val providers: StateFlow<List<AiProviderEntity>> = container.apiIntelligenceManager.providersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val apiLogs: StateFlow<List<ApiLogEntity>> = container.apiIntelligenceManager.logsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val apiUsageSummary: StateFlow<ApiUsageSummary> = container.apiIntelligenceManager.usageSummaryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ApiUsageSummary())

    val imageSources: StateFlow<List<ImageSourceConfigEntity>> = container.multiSourceSearchEngine.sourcesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sourceLogs: StateFlow<List<SourceLogEntity>> = container.multiSourceSearchEngine.logsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storageStats = MutableStateFlow(StorageStats(0, 0, 0, 0))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _testingProviderId = MutableStateFlow<String?>(null)
    val testingProviderId: StateFlow<String?> = _testingProviderId.asStateFlow()

    private val _testingSourceId = MutableStateFlow<String?>(null)
    val testingSourceId: StateFlow<String?> = _testingSourceId.asStateFlow()

    init {
        refreshStorage()
        viewModelScope.launch {
            container.settingsDataStore.settingsFlow.collect { s ->
                container.apiIntelligenceManager.setExternalServicesAllowed(s.externalAiEnabled && !s.offlineMode)
            }
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun updateSettings(transform: (PinArtAppSettings) -> PinArtAppSettings) {
        viewModelScope.launch {
            container.settingsDataStore.updateSettings(transform)
        }
    }

    fun disableAllExternalAiProviders() {
        viewModelScope.launch {
            container.settingsDataStore.updateSettings { it.copy(externalAiEnabled = false) }
            _statusMessage.value = "All external AI services disabled. PIE 2.0 continues locally."
        }
    }

    fun refreshStorage() {
        viewModelScope.launch {
            _storageStats.value = container.storageManager.computeStorageStats()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = container.storageManager.clearCache()
            container.multiSourceSearchEngine.clearCache()
            container.imageProcessingEngine.clearPreviewCache()
            refreshStorage()
            _statusMessage.value = "Cleared ${com.example.storage.StorageManager.formatBytes(freed)} cache"
        }
    }

    fun saveProvider(provider: AiProviderEntity, newApiKey: String?) {
        viewModelScope.launch {
            container.apiIntelligenceManager.saveProvider(provider, newApiKey)
            _statusMessage.value = "Saved provider '${provider.name}'"
        }
    }

    fun toggleProviderEnabled(providerId: String, enabled: Boolean) {
        viewModelScope.launch {
            container.apiIntelligenceManager.setProviderEnabled(providerId, enabled)
        }
    }

    fun setActiveProvider(providerId: String) {
        viewModelScope.launch {
            container.apiIntelligenceManager.setActiveProvider(providerId)
            _statusMessage.value = "Updated active provider"
        }
    }

    fun deleteProvider(providerId: String) {
        viewModelScope.launch {
            container.apiIntelligenceManager.deleteProvider(providerId)
            _statusMessage.value = "Provider deleted"
        }
    }

    fun testProviderConnection(provider: AiProviderEntity) {
        viewModelScope.launch {
            _testingProviderId.value = provider.id
            val result = container.apiIntelligenceManager.testConnection(provider)
            _testingProviderId.value = null
            _statusMessage.value = if (result.success) {
                "${provider.name}: Connected (${result.latencyMs}ms)"
            } else {
                "${provider.name}: ${result.errorMessage}"
            }
        }
    }

    fun getMaskedKey(providerId: String): String =
        container.apiIntelligenceManager.getMaskedKey(providerId)

    fun clearApiLogs() {
        viewModelScope.launch {
            container.apiIntelligenceManager.clearLogs()
            _statusMessage.value = "API logs cleared"
        }
    }

    fun toggleImageSourceEnabled(sourceId: String, enabled: Boolean) {
        viewModelScope.launch {
            container.multiSourceSearchEngine.setSourceEnabled(sourceId, enabled)
            container.multiSourceSearchEngine.clearCache()
        }
    }

    fun saveImageSourceConfig(config: ImageSourceConfigEntity, newApiKey: String?) {
        viewModelScope.launch {
            container.multiSourceSearchEngine.updateSourceConfig(config, newApiKey)
            container.multiSourceSearchEngine.clearCache()
            _statusMessage.value = "Saved ${config.displayName} settings"
        }
    }

    fun testImageSourceConnection(sourceId: String) {
        viewModelScope.launch {
            _testingSourceId.value = sourceId
            val status = container.multiSourceSearchEngine.testConnection(sourceId)
            _testingSourceId.value = null
            _statusMessage.value = status.message
        }
    }

    fun getMaskedSourceKey(sourceId: String): String =
        container.multiSourceSearchEngine.getMaskedApiKey(sourceId)

    fun clearSourceLogs() {
        viewModelScope.launch {
            container.multiSourceSearchEngine.clearSourceLogs()
            _statusMessage.value = "Discovery source logs cleared"
        }
    }

    fun clearAllStoredKeys() {
        viewModelScope.launch {
            container.apiIntelligenceManager.clearAllCredentials()
            _statusMessage.value = "All stored API keys wiped from keystore"
        }
    }

    fun resetSettingsToDefaults() {
        viewModelScope.launch {
            container.settingsDataStore.resetAll()
            _statusMessage.value = "Settings reset to defaults"
        }
    }
}
