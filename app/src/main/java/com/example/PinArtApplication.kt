package com.example

import android.app.Application
import android.content.Context
import com.example.data.db.PinArtDatabase
import com.example.data.security.SecureCredentialVault
import com.example.data.settings.SettingsDataStore
import com.example.discovery.DownloadQueueManager
import com.example.discovery.LocalAssetGenerator
import com.example.discovery.MultiSourceSearchEngine
import com.example.pie.ApiIntelligenceManager
import com.example.pie.AssetIntelligence
import com.example.pie.CompositionIntelligence
import com.example.pie.DesignIntelligence
import com.example.pie.ImageIntelligence
import com.example.pie.PromptIntelligence
import com.example.pie.WorkflowManager
import com.example.processing.ImageProcessingEngine
import com.example.storage.StorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class PinArtAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: PinArtDatabase = PinArtDatabase.getInstance(appContext)
    val assetDao = database.assetDao()
    val collectionDao = database.collectionDao()
    val projectDao = database.projectDao()
    val exportDao = database.exportDao()
    val providerDao = database.providerDao()
    val apiLogDao = database.apiLogDao()
    val imageSourceDao = database.imageSourceDao()
    val sourceLogDao = database.sourceLogDao()

    val settingsDataStore = SettingsDataStore(appContext)
    val credentialVault = SecureCredentialVault(appContext)

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    // 7 Independent PIE Modules
    val promptIntelligence = PromptIntelligence()
    val assetIntelligence = AssetIntelligence()
    val imageIntelligence = ImageIntelligence()
    val compositionIntelligence = CompositionIntelligence()
    val designIntelligence = DesignIntelligence(assetIntelligence, compositionIntelligence)
    val apiIntelligenceManager = ApiIntelligenceManager(
        providerDao = providerDao,
        apiLogDao = apiLogDao,
        credentialVault = credentialVault,
        baseHttpClient = okHttpClient
    )
    val workflowManager = WorkflowManager(
        promptIntelligence = promptIntelligence,
        assetIntelligence = assetIntelligence,
        imageIntelligence = imageIntelligence,
        compositionIntelligence = compositionIntelligence,
        designIntelligence = designIntelligence,
        apiIntelligenceManager = apiIntelligenceManager
    )

    val storageManager = StorageManager(appContext, assetDao, assetIntelligence, imageIntelligence)
    val multiSourceSearchEngine = MultiSourceSearchEngine(
        baseClient = okHttpClient,
        imageSourceDao = imageSourceDao,
        sourceLogDao = sourceLogDao,
        credentialVault = credentialVault,
        assetDao = assetDao,
        assetIntelligence = assetIntelligence,
        imageIntelligence = imageIntelligence,
        assetsDirProvider = { storageManager.assetsDir }
    )
    val downloadQueueManager = DownloadQueueManager(appContext)
    val localAssetGenerator = LocalAssetGenerator(appContext, assetDao, assetIntelligence)
    val imageProcessingEngine = ImageProcessingEngine(appContext)
}

class PinArtApplication : Application(), androidx.work.Configuration.Provider {
    lateinit var container: PinArtAppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: androidx.work.Configuration
        get() = androidx.work.Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        container = PinArtAppContainer(this)
        appScope.launch {
            container.localAssetGenerator.ensureStarterAssetsSeeded()
            container.apiIntelligenceManager.ensureDefaultTemplatesIfEmpty()
            container.multiSourceSearchEngine.ensureDefaultSourcesRegistered()
        }
    }
}
