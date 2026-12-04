package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AssetDao {
    @Query("SELECT * FROM assets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<AssetEntity>

    @Query("SELECT * FROM assets WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun observeFavorites(): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets WHERE sha256 = :sha256 LIMIT 1")
    suspend fun findBySha256(sha256: String): AssetEntity?

    @Query("SELECT * FROM assets WHERE sourceUrl = :url LIMIT 1")
    suspend fun findBySourceUrl(url: String): AssetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(asset: AssetEntity)

    @Query("UPDATE assets SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("DELETE FROM assets WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM assets")
    suspend fun deleteAll()
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY createdAt DESC")
    fun observeAllCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collection_asset_cross_ref")
    fun observeAllCrossRefs(): Flow<List<CollectionAssetCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollection(collection: CollectionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAssetToCollection(ref: CollectionAssetCrossRef)

    @Query("DELETE FROM collection_asset_cross_ref WHERE collectionId = :collectionId AND assetId = :assetId")
    suspend fun removeAssetFromCollection(collectionId: String, assetId: String)

    @Query("DELETE FROM collections WHERE id = :collectionId")
    suspend fun deleteCollection(collectionId: String)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ExportDao {
    @Query("SELECT * FROM exports ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ExportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(export: ExportEntity)

    @Query("DELETE FROM exports WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ProviderDao {
    @Query("SELECT * FROM ai_providers ORDER BY capabilityId ASC, priority ASC")
    fun observeAll(): Flow<List<AiProviderEntity>>

    @Query("SELECT * FROM ai_providers WHERE capabilityId = :capabilityId ORDER BY isActiveForCapability DESC, priority ASC")
    suspend fun getByCapabilityOnce(capabilityId: String): List<AiProviderEntity>

    @Query("SELECT * FROM ai_providers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AiProviderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(provider: AiProviderEntity)

    @Update
    suspend fun update(provider: AiProviderEntity)

    @Query("UPDATE ai_providers SET isActiveForCapability = 0 WHERE capabilityId = :capabilityId")
    suspend fun clearActiveForCapability(capabilityId: String)

    @Query("UPDATE ai_providers SET isActiveForCapability = 1 WHERE id = :id")
    suspend fun setActive(id: String)

    @Query("DELETE FROM ai_providers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ApiLogDao {
    @Query("SELECT * FROM api_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<ApiLogEntity>>

    @Insert
    suspend fun insert(log: ApiLogEntity)

    @Query("DELETE FROM api_logs")
    suspend fun clearAll()
}

@Dao
interface ImageSourceDao {
    @Query("SELECT * FROM image_sources ORDER BY priority ASC, displayName ASC")
    fun observeAll(): Flow<List<ImageSourceConfigEntity>>

    @Query("SELECT * FROM image_sources ORDER BY priority ASC, displayName ASC")
    suspend fun getAllOnce(): List<ImageSourceConfigEntity>

    @Query("SELECT * FROM image_sources WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ImageSourceConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(source: ImageSourceConfigEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(sources: List<ImageSourceConfigEntity>)

    @Query("UPDATE image_sources SET isEnabled = :enabled, autoDisabled = 0, autoDisabledReason = NULL WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("UPDATE image_sources SET isEnabled = 0, autoDisabled = 1, autoDisabledReason = :reason, lastCheckedAt = :timestamp WHERE id = :id")
    suspend fun markAutoDisabled(id: String, reason: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE image_sources SET lastLatencyMs = :latencyMs, lastCheckedAt = :timestamp WHERE id = :id")
    suspend fun updateTelemetry(id: String, latencyMs: Long, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface SourceLogDao {
    @Query("SELECT * FROM source_logs ORDER BY timestamp DESC LIMIT 250")
    fun observeRecent(): Flow<List<SourceLogEntity>>

    @Query("SELECT * FROM source_logs WHERE sourceId = :sourceId ORDER BY timestamp DESC LIMIT 50")
    fun observeForSource(sourceId: String): Flow<List<SourceLogEntity>>

    @Insert
    suspend fun insert(log: SourceLogEntity)

    @Query("DELETE FROM source_logs")
    suspend fun clearAll()
}
