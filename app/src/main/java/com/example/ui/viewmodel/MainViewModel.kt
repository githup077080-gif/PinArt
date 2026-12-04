package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PinArtApplication
import com.example.data.db.AssetEntity
import com.example.data.db.ExportEntity
import com.example.data.db.ProjectEntity
import com.example.data.settings.PinArtAppSettings
import com.example.storage.StorageStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PinArtApplication).container

    val settings: StateFlow<PinArtAppSettings> = container.settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PinArtAppSettings())

    val recentProjects: StateFlow<List<ProjectEntity>> = container.projectDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAssets: StateFlow<List<AssetEntity>> = container.assetDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exports: StateFlow<List<ExportEntity>> = container.exportDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _storageStats = MutableStateFlow(StorageStats(0, 0, 0, 0))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    init {
        refreshStorageStats()
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = container.storageManager.computeStorageStats()
        }
    }

    fun deleteExport(exportId: String) {
        viewModelScope.launch {
            container.exportDao.deleteById(exportId)
            refreshStorageStats()
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            container.projectDao.deleteById(projectId)
            refreshStorageStats()
        }
    }
}
