package com.example.discovery

import com.example.data.db.AssetDao
import com.example.data.db.AssetEntity
import com.example.data.db.ImageSourceConfigEntity
import com.example.data.db.ImageSourceDao
import com.example.data.db.SourceLogDao
import com.example.data.db.SourceLogEntity
import com.example.data.security.SecureCredentialVault
import com.example.discovery.adapter.AdapterHelpers
import com.example.discovery.adapter.DeviantArtAdapter
import com.example.discovery.adapter.FlickrAdapter
import com.example.discovery.adapter.GiphyAdapter
import com.example.discovery.adapter.ImageProviderAdapter
import com.example.discovery.adapter.ImgurAdapter
import com.example.discovery.adapter.InternetArchiveAdapter
import com.example.discovery.adapter.JikanAnimeAdapter
import com.example.discovery.adapter.OpenMojiAdapter
import com.example.discovery.adapter.OpenverseAdapter
import com.example.discovery.adapter.PexelsAdapter
import com.example.discovery.adapter.PinterestAdapter
import com.example.discovery.adapter.PixabayAdapter
import com.example.discovery.adapter.ProviderAdapterRegistry
import com.example.discovery.adapter.ProviderConnectionStatus
import com.example.discovery.adapter.ProviderQueryContext
import com.example.discovery.adapter.ProviderSearchOutcome
import com.example.discovery.adapter.RedditAdapter
import com.example.discovery.adapter.TenorAdapter
import com.example.discovery.adapter.TheSportsDbAdapter
import com.example.discovery.adapter.UnsplashAdapter
import com.example.discovery.adapter.WikimediaCommonsAdapter
import com.example.model.AssetCategory
import com.example.model.ImageFormat
import com.example.pie.AssetIntelligence
import com.example.pie.ImageIntelligence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

class MultiSourceSearchEngine(
    private val baseClient: OkHttpClient,
    private val imageSourceDao: ImageSourceDao,
    private val sourceLogDao: SourceLogDao,
    private val credentialVault: SecureCredentialVault,
    private val assetDao: AssetDao,
    private val assetIntelligence: AssetIntelligence,
    private val imageIntelligence: ImageIntelligence,
    private val assetsDirProvider: () -> File
) {
    val registry = ProviderAdapterRegistry(
        listOf(
            WikimediaCommonsAdapter(),
            OpenverseAdapter(),
            OpenMojiAdapter(),
            TheSportsDbAdapter(),
            JikanAnimeAdapter(),
            InternetArchiveAdapter(),
            RedditAdapter(),
            FlickrAdapter(),
            DeviantArtAdapter(),
            UnsplashAdapter(),
            PexelsAdapter(),
            PixabayAdapter(),
            ImgurAdapter(),
            GiphyAdapter(),
            TenorAdapter(),
            PinterestAdapter()
        )
    )

    private val searchCache = LinkedHashMap<String, MultiSourceSearchResult>(24, 0.75f, true)

    val sourcesFlow: Flow<List<ImageSourceConfigEntity>> = imageSourceDao.observeAll()
    val logsFlow: Flow<List<SourceLogEntity>> = sourceLogDao.observeRecent()

    fun registerAdapter(adapter: ImageProviderAdapter) {
        registry.register(adapter)
    }

    suspend fun ensureDefaultSourcesRegistered() = withContext(Dispatchers.IO) {
        val defaults = registry.getAll().map { it.defaultConfig }
        imageSourceDao.insertIfAbsent(defaults)
    }

    suspend fun setSourceEnabled(sourceId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        imageSourceDao.setEnabled(sourceId, enabled)
    }

    suspend fun updateSourceConfig(config: ImageSourceConfigEntity, newApiKey: String?) = withContext(Dispatchers.IO) {
        imageSourceDao.upsert(config)
        if (newApiKey != null) {
            credentialVault.saveApiKey(sourceKeyId(config.id), newApiKey)
        }
    }

    fun getMaskedApiKey(sourceId: String): String = credentialVault.getMaskedKey(sourceKeyId(sourceId))

    suspend fun clearSourceLogs() = withContext(Dispatchers.IO) {
        sourceLogDao.clearAll()
    }

    suspend fun testConnection(sourceId: String): ProviderConnectionStatus = withContext(Dispatchers.IO) {
        val adapter = registry.getById(sourceId)
            ?: return@withContext ProviderConnectionStatus(false, null, 0L, "Adapter not registered")
        val config = imageSourceDao.getById(sourceId) ?: adapter.defaultConfig
        val apiKey = credentialVault.getApiKey(sourceKeyId(sourceId))
        val status = adapter.testConnection(baseClient, config, apiKey)
        imageSourceDao.updateTelemetry(sourceId, status.latencyMs)
        sourceLogDao.insert(
            SourceLogEntity(
                sourceId = sourceId,
                sourceName = config.displayName,
                action = "TEST_CONNECTION",
                success = status.reachable,
                httpCode = status.httpCode,
                latencyMs = status.latencyMs,
                message = status.message
            )
        )
        status
    }

    suspend fun searchAllEnabled(
        query: String,
        topicFilter: DiscoveryTopicFilter?,
        formatFilter: ImageFormat? = null,
        transparentOnly: Boolean = false,
        page: Int = 1,
        pageSize: Int = 16,
        offlineMode: Boolean = false
    ): MultiSourceSearchResult = withContext(Dispatchers.IO) {
        if (offlineMode) {
            return@withContext MultiSourceSearchResult(
                items = emptyList(),
                sourceReports = listOf(
                    SourceSearchReport(
                        sourceId = "system",
                        sourceName = "Multi-Source Engine",
                        itemCount = 0,
                        latencyMs = 0L,
                        success = false,
                        message = "Offline mode enabled in Settings."
                    )
                ),
                hasNextPage = false,
                currentPage = page
            )
        }

        ensureDefaultSourcesRegistered()
        val configs = imageSourceDao.getAllOnce().filter { it.isEnabled }
        if (configs.isEmpty()) {
            return@withContext MultiSourceSearchResult(
                items = emptyList(),
                sourceReports = listOf(
                    SourceSearchReport(
                        sourceId = "system",
                        sourceName = "Multi-Source Engine",
                        itemCount = 0,
                        latencyMs = 0L,
                        success = false,
                        message = "All discovery sources are currently disabled. Enable at least one in Sources."
                    )
                ),
                hasNextPage = false,
                currentPage = page
            )
        }

        val enabledKey = configs.joinToString(",") { it.id }
        val cacheKey = "$query|${topicFilter?.id}|${formatFilter?.extension}|$transparentOnly|$page|$pageSize|$enabledKey"
        searchCache[cacheKey]?.let { return@withContext it }

        val perSourceResults: List<Pair<ProviderSearchOutcome, SourceSearchReport>> = coroutineScope {
            configs.map { config ->
                async {
                    executeSingleAdapter(
                        config = config,
                        query = query,
                        topicFilter = topicFilter,
                        formatFilter = formatFilter,
                        transparentOnly = transparentOnly,
                        page = page,
                        pageSize = pageSize
                    )
                }
            }.awaitAll()
        }

        // Round-robin interleave items across providers for unified gallery diversity
        val perSourceFilteredLists = perSourceResults.map { (outcome, _) ->
            outcome.items.filter { item ->
                val fmtOk = formatFilter == null || item.format == formatFilter
                val transOk = !transparentOnly || item.likelyTransparent || item.format == ImageFormat.PNG || item.format == ImageFormat.WEBP
                fmtOk && transOk
            }
        }

        val unified = mutableListOf<RemoteAssetItem>()
        val seenUrls = HashSet<String>()
        val maxLen = perSourceFilteredLists.maxOfOrNull { it.size } ?: 0
        for (idx in 0 until maxLen) {
            for (list in perSourceFilteredLists) {
                if (idx < list.size) {
                    val item = list[idx]
                    if (seenUrls.add(item.downloadUrl)) {
                        unified += item
                    }
                }
            }
        }

        val reports = perSourceResults.map { it.second }
        val hasMore = perSourceResults.any { it.first.hasMore }
        val result = MultiSourceSearchResult(
            items = unified,
            sourceReports = reports,
            hasNextPage = hasMore,
            currentPage = page
        )

        if (unified.isNotEmpty()) {
            if (searchCache.size >= 24) {
                searchCache.keys.firstOrNull()?.let { searchCache.remove(it) }
            }
            searchCache[cacheKey] = result
        }
        result
    }

    private suspend fun executeSingleAdapter(
        config: ImageSourceConfigEntity,
        query: String,
        topicFilter: DiscoveryTopicFilter?,
        formatFilter: ImageFormat?,
        transparentOnly: Boolean,
        page: Int,
        pageSize: Int
    ): Pair<ProviderSearchOutcome, SourceSearchReport> {
        val adapter = registry.getById(config.id)
            ?: return ProviderSearchOutcome() to SourceSearchReport(
                config.id, config.displayName, 0, 0, false, false, "Adapter missing"
            )

        val apiKey = credentialVault.getApiKey(sourceKeyId(config.id))
        val ctx = ProviderQueryContext(
            query = query,
            topicFilter = topicFilter,
            formatFilter = formatFilter,
            transparentOnly = transparentOnly,
            page = page,
            pageSize = pageSize,
            config = config,
            apiKey = apiKey,
            httpClient = baseClient
        )

        val start = System.currentTimeMillis()
        val attempts = (config.maxRetries + 1).coerceIn(1, 3)
        var outcome = ProviderSearchOutcome(errorMessage = "Unknown error")

        for (attempt in 1..attempts) {
            outcome = try {
                adapter.search(ctx)
            } catch (e: Exception) {
                ProviderSearchOutcome(
                    errorMessage = e.message ?: "Network failure",
                    shouldAutoDisable = false
                )
            }
            if (outcome.errorMessage == null) break
            if (outcome.shouldAutoDisable) break
            if (attempt < attempts) delay(250L * attempt)
        }

        val latency = System.currentTimeMillis() - start
        val success = outcome.errorMessage == null
        var autoDisabledNow = false

        if (!success && outcome.shouldAutoDisable) {
            autoDisabledNow = true
            imageSourceDao.markAutoDisabled(
                id = config.id,
                reason = outcome.errorMessage ?: "Unavailable or unauthorized"
            )
        } else if (success) {
            imageSourceDao.updateTelemetry(config.id, latency)
        }

        val logMsg = if (success) {
            "Returned ${outcome.items.size} items in ${latency}ms"
        } else {
            outcome.errorMessage ?: "Search failed"
        }

        sourceLogDao.insert(
            SourceLogEntity(
                sourceId = config.id,
                sourceName = config.displayName,
                action = "SEARCH",
                success = success,
                httpCode = outcome.httpCode,
                latencyMs = latency,
                message = logMsg
            )
        )

        return outcome to SourceSearchReport(
            sourceId = config.id,
            sourceName = config.displayName,
            itemCount = outcome.items.size,
            latencyMs = latency,
            success = success,
            autoDisabled = autoDisabledNow,
            message = logMsg
        )
    }

    suspend fun downloadOriginalToFile(
        url: String,
        destFile: File,
        timeoutSeconds: Int = 30,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val client = baseClient.newBuilder()
                .connectTimeout(timeoutSeconds.toLong().coerceIn(5, 90), TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds.toLong().coerceIn(5, 90), TimeUnit.SECONDS)
                .build()
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", AdapterHelpers.USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${resp.code}"))
                }
                val body = resp.body ?: return@withContext Result.failure(IllegalStateException("Empty body"))
                val total = body.contentLength()
                destFile.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(8192)
                        var downloaded = 0L
                        var read = input.read(buffer)
                        while (read != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            } else {
                                onProgress(0.5f)
                            }
                            read = input.read(buffer)
                        }
                    }
                }
                onProgress(1f)
                Result.success(destFile)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Direct Image URL import: downloads original bytes, verifies SHA-256 duplicate,
     * inspects resolution/format/alpha via PIE ImageIntelligence, and imports to Assets.
     */
    suspend fun importDirectUrl(
        directUrl: String,
        customTitle: String = "",
        categoryHint: AssetCategory? = null
    ): Result<AssetEntity> = withContext(Dispatchers.IO) {
        val cleanUrl = directUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http/https image URL"))
        }
        assetDao.findBySourceUrl(cleanUrl)?.let { existing ->
            return@withContext Result.success(existing)
        }

        val id = "url_${UUID.randomUUID().toString().take(8)}"
        val extGuess = ImageFormat.fromMimeOrUrl(null, cleanUrl).extension
        val tempFile = File.createTempFile("pinart_url_", ".$extGuess")
        val dl = downloadOriginalToFile(cleanUrl, tempFile, 30) {}
        val downloaded = dl.getOrElse {
            tempFile.delete()
            return@withContext Result.failure(it)
        }

        val sha256 = assetIntelligence.computeSha256(downloaded)
        assetDao.findBySha256(sha256)?.let { dup ->
            downloaded.delete()
            return@withContext Result.success(dup)
        }

        val analysis = imageIntelligence.analyzeFile(downloaded)
            ?: run {
                downloaded.delete()
                return@withContext Result.failure(IllegalArgumentException("URL did not return a valid image"))
            }

        val finalFile = File(assetsDirProvider(), "$id.${analysis.format.extension}")
        finalFile.parentFile?.mkdirs()
        downloaded.copyTo(finalFile, overwrite = true)
        downloaded.delete()

        val title = customTitle.trim().ifBlank {
            cleanUrl.substringAfterLast("/").substringBefore("?").substringBeforeLast(".").replace("_", " ").ifBlank { "Direct URL Asset" }
        }
        val category = assetIntelligence.classifyCategory(
            title = title,
            tags = emptyList(),
            hintCategory = categoryHint,
            isTransparent = analysis.isGenuinelyTransparent
        )
        val tags = assetIntelligence.extractTags(title, category, analysis.isGenuinelyTransparent)

        val entity = AssetEntity(
            id = id,
            title = title,
            categoryId = category.id,
            format = analysis.format.extension,
            isTransparent = analysis.isGenuinelyTransparent,
            isSticker = analysis.isGenuinelyTransparent,
            tagsCsv = tags.joinToString(","),
            filePath = finalFile.absolutePath,
            sourceUrl = cleanUrl,
            width = analysis.width,
            height = analysis.height,
            fileSizeBytes = finalFile.length(),
            sha256 = sha256,
            isFavorite = false,
            isLocalGenerated = false,
            sourcePlatform = "Direct URL"
        )
        assetDao.upsert(entity)
        Result.success(entity)
    }

    fun clearCache() {
        searchCache.clear()
    }

    private fun sourceKeyId(sourceId: String) = "img_src_$sourceId"
}
