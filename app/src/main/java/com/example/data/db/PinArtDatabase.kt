package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AssetEntity::class,
        CollectionEntity::class,
        CollectionAssetCrossRef::class,
        ProjectEntity::class,
        ExportEntity::class,
        AiProviderEntity::class,
        ApiLogEntity::class,
        ImageSourceConfigEntity::class,
        SourceLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PinArtDatabase : RoomDatabase() {
    abstract fun assetDao(): AssetDao
    abstract fun collectionDao(): CollectionDao
    abstract fun projectDao(): ProjectDao
    abstract fun exportDao(): ExportDao
    abstract fun providerDao(): ProviderDao
    abstract fun apiLogDao(): ApiLogDao
    abstract fun imageSourceDao(): ImageSourceDao
    abstract fun sourceLogDao(): SourceLogDao

    companion object {
        @Volatile
        private var INSTANCE: PinArtDatabase? = null

        fun getInstance(context: Context): PinArtDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PinArtDatabase::class.java,
                    "pinart_studio.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
