package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PinArtApplication
import com.example.data.db.AssetEntity
import com.example.data.db.CollectionAssetCrossRef
import com.example.data.db.CollectionEntity
import com.example.model.AssetCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class AssetsUiState(
    val searchQuery: String = "",
    val selectedCategory: AssetCategory? = null,
    val favoritesOnly: Boolean = false,
    val transparentOnly: Boolean = false,
    val selectedCollectionId: String? = null,
    val assets: List<AssetEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val crossRefs: List<CollectionAssetCrossRef> = emptyList(),
    val statusMessage: String? = null
)

class AssetsViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PinArtApplication).container

    private val filterState = MutableStateFlow(AssetsFilter())

    val uiState: StateFlow<AssetsUiState> = combine(
        filterState,
        container.assetDao.observeAll(),
        container.collectionDao.observeAllCollections(),
        container.collectionDao.observeAllCrossRefs()
    ) { filter, allAssets, collections, crossRefs ->
        val filtered = allAssets.filter { asset ->
            val catOk = filter.category == null || asset.categoryId == filter.category.id
            val favOk = !filter.favoritesOnly || asset.isFavorite
            val transOk = !filter.transparentOnly || asset.isTransparent
            val colOk = filter.collectionId == null || crossRefs.any {
                it.collectionId == filter.collectionId && it.assetId == asset.id
            }
            val q = filter.query.trim().lowercase()
            val qOk = q.isEmpty() ||
                asset.title.lowercase().contains(q) ||
                asset.tagsCsv.lowercase().contains(q)
            catOk && favOk && transOk && colOk && qOk
        }
        AssetsUiState(
            searchQuery = filter.query,
            selectedCategory = filter.category,
            favoritesOnly = filter.favoritesOnly,
            transparentOnly = filter.transparentOnly,
            selectedCollectionId = filter.collectionId,
            assets = filtered,
            collections = collections,
            crossRefs = crossRefs,
            statusMessage = filter.statusMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssetsUiState())

    fun setSearchQuery(q: String) = filterState.update { it.copy(query = q) }
    fun selectCategory(cat: AssetCategory?) = filterState.update { it.copy(category = cat) }
    fun toggleFavoritesOnly() = filterState.update { it.copy(favoritesOnly = !it.favoritesOnly) }
    fun toggleTransparentOnly() = filterState.update { it.copy(transparentOnly = !it.transparentOnly) }
    fun selectCollection(id: String?) = filterState.update { it.copy(collectionId = id) }
    fun clearMessage() = filterState.update { it.copy(statusMessage = null) }

    fun toggleFavorite(asset: AssetEntity) {
        viewModelScope.launch {
            container.assetDao.setFavorite(asset.id, !asset.isFavorite)
        }
    }

    fun deleteAsset(asset: AssetEntity) {
        viewModelScope.launch {
            runCatching { File(asset.filePath).delete() }
            container.assetDao.deleteById(asset.id)
            filterState.update { it.copy(statusMessage = "Deleted '${asset.title}'") }
        }
    }

    fun createCollection(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            container.collectionDao.insertCollection(
                CollectionEntity(
                    id = "col_${UUID.randomUUID().toString().take(8)}",
                    name = name.trim()
                )
            )
            filterState.update { it.copy(statusMessage = "Created collection '$name'") }
        }
    }

    fun assignAssetToCollection(collectionId: String, assetId: String) {
        viewModelScope.launch {
            container.collectionDao.addAssetToCollection(
                CollectionAssetCrossRef(collectionId = collectionId, assetId = assetId)
            )
            filterState.update { it.copy(statusMessage = "Added asset to collection") }
        }
    }

    fun importLocalImage(uri: Uri) {
        viewModelScope.launch {
            val res = container.storageManager.importFromPhotoPickerUri(uri, filterState.value.category)
            res.onSuccess { imported ->
                filterState.update { it.copy(statusMessage = "Imported '${imported.title}'") }
            }.onFailure { err ->
                filterState.update { it.copy(statusMessage = err.message ?: "Import failed") }
            }
        }
    }

    private data class AssetsFilter(
        val query: String = "",
        val category: AssetCategory? = null,
        val favoritesOnly: Boolean = false,
        val transparentOnly: Boolean = false,
        val collectionId: String? = null,
        val statusMessage: String? = null
    )
}
