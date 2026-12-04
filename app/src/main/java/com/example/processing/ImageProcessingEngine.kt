package com.example.processing

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.BackgroundType
import com.example.model.ColorAdjustments
import com.example.model.CropRect
import com.example.model.DesignDocument
import com.example.model.DesignLayer
import com.example.model.ImageFormat
import com.example.model.LightingEffectType
import com.example.pie.ImageIntelligence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ExportOutcome(
    val internalFile: File,
    val mediaUri: String?,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long
)

/**
 * High-resolution bitmap processing, Background Studio delegation, cropping,
 * OOM-safe preview caching (LRU), and 4K offscreen Design Studio compositor & exporter.
 */
class ImageProcessingEngine(private val context: Context) {

    // Bounded LRU cache for Pro Preview bitmaps (keeps UI 60fps & prevents OOM on low-RAM phones)
    private val previewCache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    fun clearPreviewCache() {
        previewCache.evictAll()
    }

    fun buildComposeColorMatrixValues(adj: ColorAdjustments): FloatArray =
        ProBitmapFilters.buildComposeColorMatrixValues(adj)

    suspend fun getOrRenderLayerPreviewBitmap(
        layer: DesignLayer.ImageLayer,
        maxPreviewDim: Int = 720
    ): Bitmap? = withContext(Dispatchers.Default) {
        val key = "${layer.filePath}_${layer.adjustments.hashCode()}_${layer.styleEffects.hashCode()}_${layer.cropRect.hashCode()}_$maxPreviewDim"
        previewCache.get(key)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        val raw = ImageIntelligence.safeDecodeSampledBitmap(layer.filePath, maxPreviewDim) ?: return@withContext null
        val cropped = cropBitmapIfNeeded(raw, layer.cropRect)
        val filtered = if (layer.adjustments.requiresPixelPipeline) {
            ProBitmapFilters.applyFullAdjustmentsBitmap(cropped, layer.adjustments).also {
                if (it !== cropped) cropped.recycle()
            }
        } else cropped

        val styled = if (layer.styleEffects.hasRasterStyle) {
            ProBitmapFilters.applyStyleEffects(filtered, layer.styleEffects).also {
                if (it !== filtered) filtered.recycle()
            }
        } else filtered

        previewCache.put(key, styled)
        styled
    }

    suspend fun removeBackgroundLocal(
        sourcePath: String,
        outputFile: File,
        tolerance: Float = 42f,
        featherPx: Float = 2.5f
    ): Result<File> = BackgroundStudioProcessor.removeBackgroundEdgePreserving(
        sourcePath = sourcePath,
        outputFile = outputFile,
        tolerance = tolerance,
        featherPx = featherPx,
        removeInteriorPockets = true
    )

    suspend fun applyBackgroundBrushEdits(
        currentPath: String,
        originalSourcePath: String?,
        strokes: List<BrushStroke>,
        featherPx: Float = 0f,
        outputFile: File
    ): Result<File> = BackgroundStudioProcessor.applyBrushEdits(
        currentPath = currentPath,
        originalSourcePath = originalSourcePath,
        strokes = strokes,
        featherPx = featherPx,
        outputFile = outputFile
    )

    suspend fun cropImageToFile(
        sourcePath: String,
        cropRect: CropRect,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.Default) {
        try {
            val bmp = ImageIntelligence.safeDecodeSampledBitmap(sourcePath, maxDimension = 2048)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode image"))
            val cropped = cropBitmapIfNeeded(bmp, cropRect)
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { out ->
                cropped.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            cropped.recycle()
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Renders the complete multi-layer DesignDocument at exact target dimensions (HD, Full HD, 4K)
     * with blend modes, perspective transforms, 3D depth, filters, and OOM-safe bitmap recycling.
     */
    suspend fun renderAndExport(
        document: DesignDocument,
        targetWidth: Int,
        targetHeight: Int,
        format: ImageFormat,
        qualityPercent: Int,
        transparentBackground: Boolean,
        outputDir: File,
        saveToMediaStore: Boolean = true
    ): Result<ExportOutcome> = withContext(Dispatchers.Default) {
        try {
            val safeW = targetWidth.coerceIn(256, 4096)
            val safeH = targetHeight.coerceIn(256, 4096)

            val outBitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBitmap)

            // 1. Background (Transparent, Solid, Gradient, Texture, or Image)
            if (!transparentBackground && document.background.type != BackgroundType.TRANSPARENT) {
                when (document.background.type) {
                    BackgroundType.SOLID -> {
                        canvas.drawColor(document.background.primaryColorHex.toInt())
                    }
                    BackgroundType.GRADIENT, BackgroundType.TEXTURE -> {
                        ProBitmapFilters.drawCanvasBackgroundTexture(canvas, safeW, safeH, document.background)
                    }
                    BackgroundType.IMAGE -> {
                        val bgPath = document.background.imagePath
                        val bgBmp = bgPath?.let { ImageIntelligence.safeDecodeSampledBitmap(it, max(safeW, safeH)) }
                        if (bgBmp != null) {
                            drawCenterCrop(canvas, bgBmp, safeW, safeH)
                            bgBmp.recycle()
                        } else {
                            canvas.drawColor(document.background.primaryColorHex.toInt())
                        }
                    }
                    BackgroundType.TRANSPARENT -> Unit
                }
            }

            // 2. Layers in exact z-order
            for (layer in document.layers) {
                if (!layer.isVisible) continue
                when (layer) {
                    is DesignLayer.ImageLayer -> renderImageLayer(canvas, layer, safeW, safeH)
                    is DesignLayer.EffectLayer -> renderEffectLayer(canvas, layer, safeW, safeH)
                    is DesignLayer.TextLayer -> renderTextLayer(canvas, layer, safeW, safeH)
                }
            }

            // 3. Compress & Save
            outputDir.mkdirs()
            val safeName = document.title
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .ifBlank { "pinart_design" }
            val filename = "${safeName}_${System.currentTimeMillis()}.${format.extension}"
            val outFile = File(outputDir, filename)

            FileOutputStream(outFile).use { fos ->
                val compressFormat = when (format) {
                    ImageFormat.PNG -> Bitmap.CompressFormat.PNG
                    ImageFormat.JPG -> Bitmap.CompressFormat.JPEG
                    ImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSY
                    } else {
                        @Suppress("DEPRECATION")
                        Bitmap.CompressFormat.WEBP
                    }
                }
                outBitmap.compress(compressFormat, qualityPercent.coerceIn(10, 100), fos)
            }
            outBitmap.recycle()

            val mediaUri = if (saveToMediaStore) {
                runCatching { exportToMediaStore(outFile, filename, format.mimeType) }.getOrNull()
            } else null

            Result.success(
                ExportOutcome(
                    internalFile = outFile,
                    mediaUri = mediaUri,
                    width = safeW,
                    height = safeH,
                    fileSizeBytes = outFile.length()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renderThumbnail(document: DesignDocument, outFile: File): String? =
        withContext(Dispatchers.Default) {
            val aspect = document.canvasWidth.toFloat() / max(1, document.canvasHeight).toFloat()
            val thumbW = 360
            val thumbH = (thumbW / aspect).roundToInt().coerceIn(240, 640)
            val result = renderAndExport(
                document = document,
                targetWidth = thumbW,
                targetHeight = thumbH,
                format = ImageFormat.PNG,
                qualityPercent = 85,
                transparentBackground = document.background.type == BackgroundType.TRANSPARENT,
                outputDir = outFile.parentFile ?: context.filesDir,
                saveToMediaStore = false
            )
            result.getOrNull()?.internalFile?.let { rendered ->
                rendered.renameTo(outFile)
                outFile.absolutePath
            }
        }

    private fun cropBitmapIfNeeded(rawBmp: Bitmap, cropRect: CropRect): Bitmap {
        if (cropRect.isFull) return rawBmp
        val l = (cropRect.left * rawBmp.width).roundToInt().coerceIn(0, rawBmp.width - 2)
        val t = (cropRect.top * rawBmp.height).roundToInt().coerceIn(0, rawBmp.height - 2)
        val r = (cropRect.right * rawBmp.width).roundToInt().coerceIn(l + 1, rawBmp.width)
        val b = (cropRect.bottom * rawBmp.height).roundToInt().coerceIn(t + 1, rawBmp.height)
        return Bitmap.createBitmap(rawBmp, l, t, r - l, b - t).also {
            if (it !== rawBmp) rawBmp.recycle()
        }
    }

    private fun renderImageLayer(
        canvas: Canvas,
        layer: DesignLayer.ImageLayer,
        canvasW: Int,
        canvasH: Int
    ) {
        val rawBmp = ImageIntelligence.safeDecodeSampledBitmap(layer.filePath, max(canvasW, canvasH))
            ?: return
        val cropped = cropBitmapIfNeeded(rawBmp, layer.cropRect)

        // Apply pixel pipeline for Pro adjustments + styles
        val adjusted = if (layer.adjustments.requiresPixelPipeline) {
            ProBitmapFilters.applyFullAdjustmentsBitmap(cropped, layer.adjustments).also {
                if (it !== cropped) cropped.recycle()
            }
        } else cropped

        val styled = if (layer.styleEffects.hasRasterStyle) {
            ProBitmapFilters.applyStyleEffects(adjusted, layer.styleEffects).also {
                if (it !== adjusted) adjusted.recycle()
            }
        } else adjusted

        val targetDrawW = canvasW * layer.widthFraction * layer.scale
        val aspect = styled.height.toFloat() / max(1, styled.width).toFloat()
        val targetDrawH = targetDrawW * aspect

        val cx = canvasW * layer.xFraction
        val cy = canvasH * layer.yFraction

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
            if (!layer.adjustments.requiresPixelPipeline) {
                colorFilter = ColorMatrixColorFilter(buildComposeColorMatrixValues(layer.adjustments))
            }
            ProBitmapFilters.toPorterDuffMode(layer.blendMode)?.let { mode ->
                xfermode = PorterDuffXfermode(mode)
            }
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotationDeg)
        if (abs(layer.styleEffects.perspectiveX) > 0.5f || abs(layer.styleEffects.perspectiveY) > 0.5f) {
            val camera = Camera()
            val matrix3d = Matrix()
            camera.save()
            camera.rotateX(layer.styleEffects.perspectiveX)
            camera.rotateY(layer.styleEffects.perspectiveY)
            camera.getMatrix(matrix3d)
            camera.restore()
            canvas.concat(matrix3d)
        }
        val dst = RectF(-targetDrawW / 2f, -targetDrawH / 2f, targetDrawW / 2f, targetDrawH / 2f)
        canvas.drawBitmap(styled, null, dst, paint)
        canvas.restore()
        styled.recycle()
    }

    private fun renderEffectLayer(
        canvas: Canvas,
        layer: DesignLayer.EffectLayer,
        canvasW: Int,
        canvasH: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            ProBitmapFilters.toPorterDuffMode(layer.blendMode)?.let { mode ->
                xfermode = PorterDuffXfermode(mode)
            }
        }
        val alphaInt = (layer.opacity * layer.intensity * 255f).roundToInt().coerceIn(0, 255)
        val baseRgb = layer.colorHex.toInt() and 0x00FFFFFF
        val fullColor = (alphaInt shl 24) or baseRgb

        when (layer.effectType) {
            LightingEffectType.RADIAL_GLOW -> {
                val cx = canvasW * layer.xFraction
                val cy = canvasH * layer.yFraction
                val radius = max(canvasW, canvasH) * 0.55f * layer.scale
                paint.shader = RadialGradient(
                    cx, cy, radius,
                    intArrayOf(fullColor, 0x00000000),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, radius, paint)
            }
            LightingEffectType.TOP_SPOTLIGHT -> {
                val cx = canvasW * 0.5f
                paint.shader = RadialGradient(
                    cx, 0f, canvasH * 0.85f,
                    intArrayOf(fullColor, 0x00000000),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, canvasW.toFloat(), canvasH.toFloat(), paint)
            }
            LightingEffectType.VIGNETTE -> {
                val radius = max(canvasW, canvasH) * 0.78f
                paint.shader = RadialGradient(
                    canvasW / 2f, canvasH / 2f, radius,
                    intArrayOf(0x00000000, fullColor),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, canvasW.toFloat(), canvasH.toFloat(), paint)
            }
            LightingEffectType.DUO_RIM -> {
                paint.shader = LinearGradient(
                    0f, 0f, canvasW.toFloat(), canvasH.toFloat(),
                    intArrayOf(fullColor, 0x00000000, fullColor),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, canvasW.toFloat(), canvasH.toFloat(), paint)
            }
            LightingEffectType.FRAME_BORDER -> {
                val inset = min(canvasW, canvasH) * 0.045f
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(4f, min(canvasW, canvasH) * 0.008f)
                paint.color = fullColor
                canvas.drawRoundRect(
                    inset, inset, canvasW - inset, canvasH - inset,
                    inset * 0.6f, inset * 0.6f, paint
                )
            }
        }
    }

    private fun renderTextLayer(
        canvas: Canvas,
        layer: DesignLayer.TextLayer,
        canvasW: Int,
        canvasH: Int
    ) {
        val fontRes = when (layer.fontId) {
            "playfair" -> R.font.playfair_display
            "bebas_neue" -> R.font.bebas_neue
            "jetbrains_mono" -> R.font.jetbrains_mono
            "plus_jakarta" -> R.font.plus_jakarta_sans
            else -> R.font.space_grotesk
        }
        val typeface = runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD

        val scaleFactor = (canvasW / 400f) * layer.scale
        val textSizePx = layer.fontSizeSp * scaleFactor

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.textSize = textSizePx
            this.textAlign = Paint.Align.CENTER
            this.letterSpacing = layer.letterSpacing * 0.04f
            this.alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
            ProBitmapFilters.toPorterDuffMode(layer.blendMode)?.let { mode ->
                xfermode = PorterDuffXfermode(mode)
            }
        }

        val cx = canvasW * layer.xFraction
        val cy = canvasH * layer.yFraction
        val lines = layer.text.split("\n")
        val lineHeight = textSizePx * 1.15f
        val startY = -((lines.size - 1) * lineHeight) / 2f + textSizePx * 0.35f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(layer.rotationDeg)

        lines.forEachIndexed { idx, line ->
            val y = startY + idx * lineHeight

            // Optional 3D Extruded Text Shadow stack
            if (layer.effect3dDepth > 0.02f) {
                val extrudeSteps = (layer.effect3dDepth * 8f).roundToInt().coerceIn(2, 10)
                paint.clearShadowLayer()
                paint.shader = null
                paint.style = Paint.Style.FILL
                paint.color = android.graphics.Color.argb(145, 76, 29, 149)
                for (step in extrudeSteps downTo 1) {
                    val shift = step * scaleFactor * 0.9f
                    canvas.drawText(line, shift, y + shift, paint)
                }
            }

            if (layer.shadowEnabled) {
                paint.setShadowLayer(
                    layer.shadowRadius * scaleFactor * 0.5f,
                    0f,
                    4f * scaleFactor * 0.4f,
                    layer.shadowColorHex.toInt()
                )
            } else {
                paint.clearShadowLayer()
            }

            if (layer.outlineEnabled) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = layer.outlineWidth * scaleFactor * 0.5f
                paint.color = layer.outlineColorHex.toInt()
                paint.shader = null
                canvas.drawText(line, 0f, y, paint)
            }

            paint.style = Paint.Style.FILL
            if (layer.useGradient) {
                val halfW = max(120f, paint.measureText(line) / 2f)
                paint.shader = LinearGradient(
                    -halfW, y - textSizePx, halfW, y,
                    layer.colorHex.toInt(),
                    layer.gradientEndColorHex.toInt(),
                    Shader.TileMode.CLAMP
                )
            } else {
                paint.shader = null
                paint.color = layer.colorHex.toInt()
            }
            canvas.drawText(line, 0f, y, paint)
        }

        canvas.restore()
    }

    private fun drawCenterCrop(canvas: Canvas, bitmap: Bitmap, targetW: Int, targetH: Int) {
        val srcRatio = bitmap.width.toFloat() / max(1, bitmap.height)
        val dstRatio = targetW.toFloat() / max(1, targetH)
        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (bitmap.height * dstRatio).roundToInt()
            val left = (bitmap.width - cropW) / 2
            Rect(left, 0, left + cropW, bitmap.height)
        } else {
            val cropH = (bitmap.width / dstRatio).roundToInt()
            val top = (bitmap.height - cropH) / 2
            Rect(0, top, bitmap.width, top + cropH)
        }
        canvas.drawBitmap(bitmap, srcRect, Rect(0, 0, targetW, targetH), Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun exportToMediaStore(file: File, displayName: String, mimeType: String): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PinArt")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            file.inputStream().use { input -> input.copyTo(out) }
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri.toString()
    }
}
