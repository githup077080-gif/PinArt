package com.example.discovery.adapter

import com.example.data.db.ImageSourceConfigEntity
import com.example.discovery.DiscoveryTopicFilter
import com.example.discovery.RemoteAssetItem
import com.example.model.ImageFormat
import okhttp3.OkHttpClient

data class ProviderQueryContext(
    val query: String,
    val topicFilter: DiscoveryTopicFilter?,
    val formatFilter: ImageFormat?,
    val transparentOnly: Boolean,
    val page: Int,
    val pageSize: Int,
    val config: ImageSourceConfigEntity,
    val apiKey: String,
    val httpClient: OkHttpClient
)

data class ProviderSearchOutcome(
    val items: List<RemoteAssetItem> = emptyList(),
    val hasMore: Boolean = false,
    val httpCode: Int? = null,
    val errorMessage: String? = null,
    val shouldAutoDisable: Boolean = false
)

data class ProviderConnectionStatus(
    val reachable: Boolean,
    val httpCode: Int?,
    val latencyMs: Long,
    val message: String
)

/**
 * Modular adapter contract for every external image/sticker platform.
 * New platforms can be added by implementing this interface and registering in ProviderAdapterRegistry.
 */
interface ImageProviderAdapter {
    val sourceId: String
    val defaultConfig: ImageSourceConfigEntity

    suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome

    suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus
}

class ProviderAdapterRegistry(
    adapters: List<ImageProviderAdapter>
) {
    private val map = LinkedHashMap<String, ImageProviderAdapter>()

    init {
        adapters.forEach { map[it.sourceId] = it }
    }

    fun register(adapter: ImageProviderAdapter) {
        map[adapter.sourceId] = adapter
    }

    fun getAll(): List<ImageProviderAdapter> = map.values.toList()

    fun getById(sourceId: String): ImageProviderAdapter? = map[sourceId]
}
