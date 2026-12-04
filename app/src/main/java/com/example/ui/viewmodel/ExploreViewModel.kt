package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PinArtApplication
import com.example.data.db.ImageSourceConfigEntity
import com.example.data.db.SourceLogEntity
import com.example.discovery.DiscoveryTopicFilter
import com.example.discovery.DownloadQueueEntry
import com.example.discovery.RemoteAssetItem
import com.example.discovery.SourceSearchReport
import com.example.model.AssetCategory
import com.example.model.ImageFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExploreUiState(
    val query: String = "",
    val selectedTopic: DiscoveryTopicFilter? = null,
    val formatFilter: ImageFormat? = null,
    val transparentOnly: Boolean = false,
    val items: List<RemoteAssetItem> = emptyList(),
    val sourceReports: List<SourceSearchReport> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val hasNextPage: Boolean = false,
    val previewItem: RemoteAssetItem? = null,
    val statusMessage: String? = null,
    val testingSourceId: String? = null,
    val isImportingUrl: Boolean = false
)

class ExploreViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PinArtApplication).container
    private val searchEngine = container.multiSourceSearchEngine
    private val queueManager = container.downloadQueueManager

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    val sources: StateFlow<List<ImageSourceConfigEntity>> = searchEngine.sourcesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sourceLogs: StateFlow<List<SourceLogEntity>> = searchEngine.logsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadQueue: StateFlow<List<DownloadQueueEntry>> = queueManager.queue

    init {
        viewModelScope.launch {
            searchEngine.ensureDefaultSourcesRegistered()
            search(resetPage = true)
        }
    }

    fun updateQuery(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun selectTopic(topic: DiscoveryTopicFilter?) {
        _uiState.update { it.copy(selectedTopic = topic) }
        search(resetPage = true)
    }

    fun selectCategory(category: AssetCategory?) {
        selectTopic(DiscoveryTopicFilter.fromCategory(category))
    }

    fun selectFormat(format: ImageFormat?) {
        _uiState.update { it.copy(formatFilter = format) }
        search(resetPage = true)
    }

    fun toggleTransparentOnly(enabled: Boolean) {
        _uiState.update { it.copy(transparentOnly = enabled) }
        search(resetPage = true)
    }

    fun setPreviewItem(item: RemoteAssetItem?) {
        _uiState.update { it.copy(previewItem = item) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun search(resetPage: Boolean = true) {
        viewModelScope.launch {
            val state = _uiState.value
            val pageToLoad = if (resetPage) 1 else state.currentPage + 1
            _uiState.update {
                if (resetPage) it.copy(isLoading = true) else it.copy(isLoadingMore = true)
            }
            val settings = container.settingsDataStore.settingsFlow.first()
            val result = searchEngine.searchAllEnabled(
                query = state.query,
                topicFilter = state.selectedTopic,
                formatFilter = state.formatFilter,
                transparentOnly = state.transparentOnly,
                page = pageToLoad,
                pageSize = settings.discoveryPageSize.coerceIn(8, 20),
                offlineMode = settings.offlineMode
            )

            val autoDisabledSources = result.sourceReports.filter { it.autoDisabled }
            val autoMsg = if (autoDisabledSources.isNotEmpty()) {
                "Auto-disabled unavailable source(s): ${autoDisabledSources.joinToString { it.sourceName }}"
            } else null

            _uiState.update { curr ->
                val merged = if (resetPage) result.items else (curr.items + result.items).distinctBy { it.downloadUrl }
                curr.copy(
                    items = merged,
                    sourceReports = result.sourceReports,
                    isLoading = false,
                    isLoadingMore = false,
                    currentPage = pageToLoad,
                    hasNextPage = result.hasNextPage,
                    statusMessage = autoMsg ?: curr.statusMessage
                )
            }
        }
    }

    fun enqueueImport(item: RemoteAssetItem) {
        viewModelScope.launch {
            val settings = container.settingsDataStore.settingsFlow.first()
            queueManager.enqueue(item, settings.wifiOnlyDownloads)
            _uiState.update {
                it.copy(
                    previewItem = null,
                    statusMessage = "Queued '${item.title}' from ${item.sourceName}"
                )
            }
        }
    }

    fun retryDownload(queueId: String) {
        viewModelScope.launch {
            val settings = container.settingsDataStore.settingsFlow.first()
            queueManager.retry(queueId, settings.wifiOnlyDownloads)
        }
    }

    fun clearCompletedDownloads() {
        queueManager.clearCompleted()
    }

    fun importDirectUrl(url: String, title: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImportingUrl = true) }
            val res = searchEngine.importDirectUrl(url, title, _uiState.value.selectedTopic?.mappedCategory)
            res.onSuccess { asset ->
                _uiState.update {
                    it.copy(
                        isImportingUrl = false,
                        statusMessage = "Imported '${asset.title}' (${asset.width}×${asset.height} ${asset.format.uppercase()})"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isImportingUrl = false,
                        statusMessage = err.message ?: "Direct URL import failed"
                    )
                }
            }
        }
    }

    fun toggleSourceEnabled(sourceId: String, enabled: Boolean) {
        viewModelScope.launch {
            searchEngine.setSourceEnabled(sourceId, enabled)
            searchEngine.clearCache()
        }
    }

    fun updateSourceConfig(config: ImageSourceConfigEntity, newApiKey: String?) {
        viewModelScope.launch {
            searchEngine.updateSourceConfig(config, newApiKey)
            searchEngine.clearCache()
            _uiState.update { it.copy(statusMessage = "Updated ${config.displayName}") }
        }
    }

    fun testSourceConnection(sourceId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(testingSourceId = sourceId) }
            val status = searchEngine.testConnection(sourceId)
            _uiState.update {
                it.copy(
                    testingSourceId = null,
                    statusMessage = status.message
                )
            }
        }
    }

    fun getMaskedSourceKey(sourceId: String): String = searchEngine.getMaskedApiKey(sourceId)

    fun clearSourceLogs() {
        viewModelScope.launch {
            searchEngine.clearSourceLogs()
        }
    }
}
