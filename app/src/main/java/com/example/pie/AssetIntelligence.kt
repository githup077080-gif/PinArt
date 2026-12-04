package com.example.pie

import com.example.model.AssetCategory
import com.example.model.ImageFormat
import com.example.model.PromptAnalysis
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

data class AssetIndexRecord(
    val id: String,
    val title: String,
    val category: AssetCategory,
    val format: ImageFormat,
    val isTransparent: Boolean,
    val isSticker: Boolean,
    val tags: List<String>,
    val filePath: String,
    val width: Int,
    val height: Int,
    val sha256: String,
    val dHash: String = ""
)

/**
 * PIE Module 2: Asset Intelligence 2.0.
 * Classifies, indexes, deduplicates (SHA-256 + perceptual dHash similarity),
 * recommends stickers/backgrounds, and ranks assets for Smart Design Workflows.
 */
class AssetIntelligence {

    fun classifyCategory(
        title: String,
        tags: List<String>,
        hintCategory: AssetCategory? = null,
        isTransparent: Boolean = false
    ): AssetCategory {
        val text = (title + " " + tags.joinToString(" ")).lowercase(Locale.ROOT)
        var best = hintCategory ?: AssetCategory.MINIMALIST_GRAPHICS
        var bestScore = 0
        AssetCategory.entries.forEach { category ->
            val score = category.keywords.count { text.contains(it) }
            if (score > bestScore) {
                bestScore = score
                best = category
            }
        }
        if (bestScore == 0 && isTransparent && hintCategory == null) {
            return AssetCategory.TRANSPARENT_OBJECTS
        }
        return best
    }

    fun extractTags(title: String, category: AssetCategory, isTransparent: Boolean): List<String> {
        val words = title
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .split(Regex("""\s+"""))
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.length >= 3 }
        val base = (words + category.shortName.lowercase(Locale.ROOT)).toMutableList()
        if (isTransparent) base += "transparent"
        return base.distinct().take(10)
    }

    fun rankAssetsForPrompt(
        assets: List<AssetIndexRecord>,
        analysis: PromptAnalysis
    ): List<AssetIndexRecord> {
        if (assets.isEmpty()) return emptyList()
        val subjectTerms = analysis.subjects.map { it.lowercase(Locale.ROOT) }
        return assets.sortedByDescending { asset ->
            var score = 0
            if (asset.category == analysis.primaryCategory) score += 35
            if (analysis.preferTransparentAssets && asset.isTransparent) score += 25
            if (asset.isSticker && analysis.preferTransparentAssets) score += 12
            val haystack = (asset.title + " " + asset.tags.joinToString(" ")).lowercase(Locale.ROOT)
            subjectTerms.forEach { term ->
                if (haystack.contains(term)) score += 18
            }
            if (asset.width >= 500 && asset.height >= 500) score += 5
            score
        }
    }

    fun recommendStickersForProject(
        assets: List<AssetIndexRecord>,
        analysis: PromptAnalysis,
        limit: Int = 8
    ): List<AssetIndexRecord> {
        val stickers = assets.filter { it.isSticker || it.isTransparent }
        return rankAssetsForPrompt(stickers, analysis).take(limit)
    }

    fun recommendBackgroundsForProject(
        assets: List<AssetIndexRecord>,
        analysis: PromptAnalysis,
        limit: Int = 6
    ): List<AssetIndexRecord> {
        val backdrops = assets.filter { !it.isTransparent || !it.isSticker }
        return rankAssetsForPrompt(backdrops, analysis).take(limit)
    }

    fun dHashHammingDistance(hashA: String, hashB: String): Int {
        if (hashA.length != 16 || hashB.length != 16) return 64
        val a = hashA.toULongOrNull(16) ?: return 64
        val b = hashB.toULongOrNull(16) ?: return 64
        return (a xor b).countOneBits()
    }

    fun areVisuallySimilar(a: AssetIndexRecord, b: AssetIndexRecord, maxHammingDist: Int = 8): Boolean {
        if (a.sha256.isNotBlank() && a.sha256 == b.sha256) return true
        if (a.dHash.isNotBlank() && b.dHash.isNotBlank()) {
            return dHashHammingDistance(a.dHash, b.dHash) <= maxHammingDist
        }
        return false
    }

    fun searchAssets(
        assets: List<AssetIndexRecord>,
        query: String,
        category: AssetCategory? = null,
        transparentOnly: Boolean = false
    ): List<AssetIndexRecord> {
        val q = query.trim().lowercase(Locale.ROOT)
        return assets.filter { asset ->
            val matchesCat = category == null || asset.category == category
            val matchesTransparency = !transparentOnly || asset.isTransparent
            val matchesQuery = q.isEmpty() ||
                asset.title.lowercase(Locale.ROOT).contains(q) ||
                asset.tags.any { it.contains(q) } ||
                asset.category.displayName.lowercase(Locale.ROOT).contains(q)
            matchesCat && matchesTransparency && matchesQuery
        }
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { stream ->
            updateDigest(digest, stream)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(bytes)
        return hash.joinToString("") { "%02x".format(it) }
    }

    private fun updateDigest(digest: MessageDigest, input: InputStream) {
        val buffer = ByteArray(8192)
        var read = input.read(buffer)
        while (read != -1) {
            digest.update(buffer, 0, read)
            read = input.read(buffer)
        }
    }
}
