package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "assets",
    indices = [Index(value = ["sha256"]), Index(value = ["categoryId"])]
)
data class AssetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val categoryId: String,
    val format: String,
    val isTransparent: Boolean,
    val isSticker: Boolean,
    val tagsCsv: String,
    val filePath: String,
    val sourceUrl: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val sha256: String,
    val isFavorite: Boolean = false,
    val isLocalGenerated: Boolean = false,
    val sourcePlatform: String = "Local Studio",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "collection_asset_cross_ref",
    primaryKeys = ["collectionId", "assetId"]
)
data class CollectionAssetCrossRef(
    val collectionId: String,
    val assetId: String
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val prompt: String,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val documentJson: String,
    val thumbnailPath: String?,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "exports")
data class ExportEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val mediaUri: String?,
    val format: String,
    val isTransparent: Boolean,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val qualityLabel: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_providers")
data class AiProviderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val capabilityId: String,
    val endpointUrl: String,
    val modelName: String,
    val authHeaderName: String = "Authorization",
    val authPrefix: String = "Bearer ",
    val customParamsJson: String = "{}",
    val timeoutSeconds: Int = 30,
    val maxRetries: Int = 1,
    val priority: Int = 1,
    val isEnabled: Boolean = false,
    val isActiveForCapability: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "api_logs")
data class ApiLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val providerId: String,
    val providerName: String,
    val capabilityId: String,
    val success: Boolean,
    val httpCode: Int?,
    val latencyMs: Long,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "image_sources")
data class ImageSourceConfigEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val endpointUrl: String,
    val requiresApiKey: Boolean,
    val apiKeyLabel: String,
    val authModeDescription: String,
    val isEnabled: Boolean,
    val autoDisabled: Boolean = false,
    val autoDisabledReason: String? = null,
    val timeoutSeconds: Int = 20,
    val maxRetries: Int = 1,
    val customParamsJson: String = "{}",
    val priority: Int = 10,
    val lastLatencyMs: Long? = null,
    val lastCheckedAt: Long? = null
)

@Entity(tableName = "source_logs")
data class SourceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val sourceName: String,
    val action: String,
    val success: Boolean,
    val httpCode: Int?,
    val latencyMs: Long,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)
