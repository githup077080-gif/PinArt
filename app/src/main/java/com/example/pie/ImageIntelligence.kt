package com.example.pie

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.model.ImageAnalysisReport
import com.example.model.ImageFormat
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * PIE Module 5: Image Intelligence 2.0.
 * Performs memory-safe bitmap inspection, transparency verification,
 * dominant color quantization, luminance profiling, and 64-bit perceptual dHash calculation.
 */
class ImageIntelligence {

    fun analyzeFile(file: File, maxSampleDimension: Int = 256): ImageAnalysisReport? {
        if (!file.exists() || file.length() == 0L) return null

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        val width = boundsOpts.outWidth
        val height = boundsOpts.outHeight
        if (width <= 0 || height <= 0) return null

        val format = ImageFormat.fromMimeOrUrl(boundsOpts.outMimeType, file.name)
        val sampleSize = calculateInSampleSize(width, height, maxSampleDimension, maxSampleDimension)
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val sampled = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        return try {
            analyzeBitmap(sampled, width, height, format)
        } finally {
            sampled.recycle()
        }
    }

    fun analyzeBitmap(
        bitmap: Bitmap,
        originalWidth: Int = bitmap.width,
        originalHeight: Int = bitmap.height,
        format: ImageFormat = if (bitmap.hasAlpha()) ImageFormat.PNG else ImageFormat.JPG
    ): ImageAnalysisReport {
        val w = bitmap.width
        val h = bitmap.height
        val totalPixels = max(1, w * h)
        val pixels = IntArray(totalPixels)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var transparentCount = 0
        var luminanceSum = 0.0
        val colorBuckets = HashMap<Int, Int>()

        val step = max(1, totalPixels / 4096)
        var sampledCount = 0
        var idx = 0
        while (idx < totalPixels) {
            val px = pixels[idx]
            val alpha = Color.alpha(px)
            if (alpha < 245) {
                transparentCount++
            }
            if (alpha > 32) {
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                luminanceSum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
                val qr = (r shr 5) shl 5
                val qg = (g shr 5) shl 5
                val qb = (b shr 5) shl 5
                val bucketKey = (0xFF shl 24) or (qr shl 16) or (qg shl 8) or qb
                colorBuckets[bucketKey] = (colorBuckets[bucketKey] ?: 0) + 1
            }
            sampledCount++
            idx += step
        }

        val transparentRatio = transparentCount.toFloat() / max(1, sampledCount)
        val hasAlpha = bitmap.hasAlpha()
        val genuinelyTransparent = hasAlpha && transparentRatio > 0.02f
        val avgLuminance = (luminanceSum / max(1, sampledCount)).toFloat().coerceIn(0f, 1f)

        val dominant = colorBuckets.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { it.key.toLong() and 0xFFFFFFFFL }
            .ifEmpty { listOf(0xFF8B5CF6L) }

        val ratio = originalWidth.toFloat() / max(1, originalHeight).toFloat()
        val aspectLabel = when {
            kotlin.math.abs(ratio - (2f / 3f)) < 0.06f -> "2:3 Pinterest"
            kotlin.math.abs(ratio - 1f) < 0.06f -> "1:1 Square"
            kotlin.math.abs(ratio - (16f / 9f)) < 0.1f -> "16:9 Wide"
            ratio < 1f -> "Vertical"
            else -> "Horizontal"
        }

        val dHash = computePerceptualDHash(bitmap)

        return ImageAnalysisReport(
            width = originalWidth,
            height = originalHeight,
            format = format,
            hasAlphaChannel = hasAlpha,
            transparentPixelRatio = transparentRatio,
            isGenuinelyTransparent = genuinelyTransparent,
            dominantColors = dominant,
            averageLuminance = avgLuminance,
            aspectRatioLabel = aspectLabel,
            estimatedMemoryBytes = originalWidth.toLong() * originalHeight.toLong() * 4L,
            perceptualDHash = dHash
        )
    }

    /**
     * Computes a compact 64-bit difference hash (dHash) over a 9x8 downsampled luma grid
     * for visual similarity detection across re-encoded PNG/JPG/WEBP images.
     */
    fun computePerceptualDHash(bitmap: Bitmap): String {
        val scaled = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        var hash = 0L
        var bit = 0
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val left = luma(scaled.getPixel(x, y))
                val right = luma(scaled.getPixel(x + 1, y))
                if (left > right) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        if (scaled !== bitmap) scaled.recycle()
        return hash.toULong().toString(16).padStart(16, '0')
    }

    private fun luma(px: Int): Float =
        0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)

    companion object {
        fun calculateInSampleSize(
            rawWidth: Int,
            rawHeight: Int,
            reqWidth: Int,
            reqHeight: Int
        ): Int {
            var inSampleSize = 1
            if (rawHeight > reqHeight || rawWidth > reqWidth) {
                val halfHeight = rawHeight / 2
                val halfWidth = rawWidth / 2
                while ((halfHeight / inSampleSize) >= reqHeight &&
                    (halfWidth / inSampleSize) >= reqWidth
                ) {
                    inSampleSize *= 2
                }
            }
            return max(1, inSampleSize)
        }

        fun safeDecodeSampledBitmap(
            path: String,
            maxDimension: Int = 1600
        ): Bitmap? {
            val file = File(path)
            if (!file.exists()) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, maxDimension, maxDimension)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            return BitmapFactory.decodeFile(path, decodeOpts)
        }

        fun formatDimensions(w: Int, h: Int): String = "${w}×${h}"

        fun formatTransparencyPercent(ratio: Float): Int =
            min(100, max(0, (ratio * 100f).roundToInt()))
    }
}
