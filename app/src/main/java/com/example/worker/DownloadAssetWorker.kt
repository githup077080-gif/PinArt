package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.PinArtApplication
import com.example.data.db.AssetEntity
import com.example.discovery.RemoteAssetItem
import com.example.model.AssetCategory
import java.io.File
import java.util.UUID

class DownloadAssetWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val url = inputData.getString(KEY_URL) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "PinArt Asset"
        val sourceName = inputData.getString(KEY_SOURCE_NAME) ?: "Discovery"
        val categoryId = inputData.getString(KEY_CATEGORY_ID) ?: AssetCategory.MINIMALIST_GRAPHICS.id
        val formatExt = inputData.getString(KEY_FORMAT) ?: "png"
        val isSticker = inputData.getBoolean(KEY_IS_STICKER, false)
        val author = inputData.getString(KEY_AUTHOR).orEmpty()

        val container = (applicationContext as PinArtApplication).container
        val existingByUrl = container.assetDao.findBySourceUrl(url)
        if (existingByUrl != null) {
            return Result.success(workDataOf(KEY_RESULT_STATUS to "duplicate_url", KEY_ASSET_ID to existingByUrl.id))
        }

        val assetId = "dl_${UUID.randomUUID().toString().take(8)}"
        val tempFile = File(applicationContext.cacheDir, "dl_$assetId.$formatExt")
        val downloadRes = container.multiSourceSearchEngine.downloadOriginalToFile(url, tempFile) { progress ->
            setProgressAsync(workDataOf(KEY_PROGRESS to progress))
        }
        val downloaded = downloadRes.getOrElse {
            tempFile.delete()
            return Result.failure(workDataOf(KEY_ERROR to (it.message ?: "Download failed")))
        }

        val sha256 = container.assetIntelligence.computeSha256(downloaded)
        val duplicate = container.assetDao.findBySha256(sha256)
        if (duplicate != null) {
            downloaded.delete()
            return Result.success(workDataOf(KEY_RESULT_STATUS to "duplicate_hash", KEY_ASSET_ID to duplicate.id))
        }

        val analysis = container.imageIntelligence.analyzeFile(downloaded)
        val finalExt = analysis?.format?.extension ?: formatExt
        val assetsDir = File(applicationContext.filesDir, "assets").apply { mkdirs() }
        val finalFile = File(assetsDir, "$assetId.$finalExt")
        // Preserve original quality & bytes verbatim (no re-encoding!)
        downloaded.copyTo(finalFile, overwrite = true)
        downloaded.delete()

        val hintCategory = AssetCategory.fromId(categoryId)
        val isTransparent = analysis?.isGenuinelyTransparent ?: (finalExt == "png")
        val finalCategory = container.assetIntelligence.classifyCategory(
            title = title,
            tags = listOfNotNull(sourceName.lowercase(), author.lowercase().takeIf { it.isNotBlank() }),
            hintCategory = hintCategory,
            isTransparent = isTransparent
        )
        val tags = container.assetIntelligence.extractTags(title, finalCategory, isTransparent)

        container.assetDao.upsert(
            AssetEntity(
                id = assetId,
                title = title,
                categoryId = finalCategory.id,
                format = finalExt,
                isTransparent = isTransparent,
                isSticker = isSticker || isTransparent,
                tagsCsv = tags.joinToString(","),
                filePath = finalFile.absolutePath,
                sourceUrl = url,
                width = analysis?.width ?: 512,
                height = analysis?.height ?: 512,
                fileSizeBytes = finalFile.length(),
                sha256 = sha256,
                isFavorite = false,
                isLocalGenerated = false,
                sourcePlatform = sourceName
            )
        )

        return Result.success(workDataOf(KEY_RESULT_STATUS to "saved", KEY_ASSET_ID to assetId))
    }

    companion object {
        const val KEY_URL = "url"
        const val KEY_TITLE = "title"
        const val KEY_SOURCE_NAME = "source_name"
        const val KEY_CATEGORY_ID = "category_id"
        const val KEY_FORMAT = "format"
        const val KEY_IS_STICKER = "is_sticker"
        const val KEY_AUTHOR = "author"
        const val KEY_PROGRESS = "progress"
        const val KEY_RESULT_STATUS = "result_status"
        const val KEY_ASSET_ID = "asset_id"
        const val KEY_ERROR = "error"

        fun buildInput(item: RemoteAssetItem): Data = workDataOf(
            KEY_URL to item.downloadUrl,
            KEY_TITLE to item.title,
            KEY_SOURCE_NAME to item.sourceName,
            KEY_CATEGORY_ID to item.suggestedCategory.id,
            KEY_FORMAT to item.format.extension,
            KEY_IS_STICKER to (item.isSticker || item.likelyTransparent),
            KEY_AUTHOR to item.author
        )
    }
}
