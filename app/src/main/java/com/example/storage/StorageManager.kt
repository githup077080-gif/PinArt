package com.example.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.db.AssetDao
import com.example.data.db.AssetEntity
import com.example.model.AssetCategory
import com.example.pie.AssetIntelligence
import com.example.pie.ImageIntelligence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class StorageStats(
    val assetsBytes: Long,
    val projectsBytes: Long,
    val exportsBytes: Long,
    val cacheBytes: Long
) {
    val totalBytes: Long get() = assetsBytes + projectsBytes + exportsBytes + cacheBytes
}

class StorageManager(
    private val context: Context,
    private val assetDao: AssetDao,
    private val assetIntelligence: AssetIntelligence,
    private val imageIntelligence: ImageIntelligence
) {
    val assetsDir: File get() = File(context.filesDir, "assets").apply { mkdirs() }
    val projectsDir: File get() = File(context.filesDir, "projects").apply { mkdirs() }
    val exportsDir: File get() = File(context.filesDir, "exports").apply { mkdirs() }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        StorageStats(
            assetsBytes = dirSize(assetsDir),
            projectsBytes = dirSize(projectsDir),
            exportsBytes = dirSize(exportsDir),
            cacheBytes = dirSize(context.cacheDir)
        )
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        val before = dirSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        before
    }

    /**
     * Zero-permission Android Photo Picker import.
     * Reads URI via ContentResolver, detects duplicate SHA-256, inspects transparency, and stores in Assets.
     */
    suspend fun importFromPhotoPickerUri(
        uri: Uri,
        hintCategory: AssetCategory? = null
    ): Result<AssetEntity> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val displayName = resolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            } ?: "Imported_${System.currentTimeMillis().toString().takeLast(5)}"

            val mime = resolver.getType(uri)
            val ext = when {
                mime?.contains("png") == true -> "png"
                mime?.contains("webp") == true -> "webp"
                else -> "jpg"
            }

            val id = "imp_${UUID.randomUUID().toString().take(8)}"
            val tempFile = File(context.cacheDir, "import_$id.$ext")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected image"))

            val sha256 = assetIntelligence.computeSha256(tempFile)
            val existing = assetDao.findBySha256(sha256)
            if (existing != null) {
                tempFile.delete()
                return@withContext Result.success(existing)
            }

            val analysis = imageIntelligence.analyzeFile(tempFile)
            val finalExt = analysis?.format?.extension ?: ext
            val finalFile = File(assetsDir, "$id.$finalExt")
            tempFile.copyTo(finalFile, overwrite = true)
            tempFile.delete()

            val cleanTitle = displayName.substringBeforeLast(".").replace("_", " ").ifBlank { "Imported Graphic" }
            val isTransparent = analysis?.isGenuinelyTransparent ?: (finalExt == "png")
            val category = assetIntelligence.classifyCategory(
                title = cleanTitle,
                tags = emptyList(),
                hintCategory = hintCategory,
                isTransparent = isTransparent
            )
            val tags = assetIntelligence.extractTags(cleanTitle, category, isTransparent)

            val entity = AssetEntity(
                id = id,
                title = cleanTitle,
                categoryId = category.id,
                format = finalExt,
                isTransparent = isTransparent,
                isSticker = isTransparent,
                tagsCsv = tags.joinToString(","),
                filePath = finalFile.absolutePath,
                sourceUrl = uri.toString(),
                width = analysis?.width ?: 512,
                height = analysis?.height ?: 512,
                fileSizeBytes = finalFile.length(),
                sha256 = sha256,
                isFavorite = false,
                isLocalGenerated = false
            )
            assetDao.upsert(entity)
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format("%.1f KB", kb)
            val mb = kb / 1024.0
            return String.format("%.2f MB", mb)
        }
    }
}
