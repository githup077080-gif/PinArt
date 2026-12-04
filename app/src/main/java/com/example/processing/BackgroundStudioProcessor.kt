package com.example.processing

import android.graphics.Bitmap
import android.graphics.Color
import com.example.pie.ImageIntelligence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class StudioBrushMode {
    ERASER,
    RESTORE,
    SMART_HEAL
}

data class BrushStrokePoint(
    val xFraction: Float,
    val yFraction: Float
)

data class BrushStroke(
    val mode: StudioBrushMode,
    val points: List<BrushStrokePoint>,
    val radiusFraction: Float = 0.045f,
    val softness: Float = 0.45f
)

/**
 * PinArt Background Studio Processor:
 * - Multi-seed border + edge-gradient protected background removal with smooth hair/fabric alpha feathering
 * - Interactive Eraser Brush & Restore Brush backed by original source backup
 * - Smart Unwanted Object / Spot Removal (surrounding pixel patch diffusion)
 * - Adjustable edge feathering pass
 */
object BackgroundStudioProcessor {

    suspend fun removeBackgroundEdgePreserving(
        sourcePath: String,
        outputFile: File,
        tolerance: Float = 42f,
        featherPx: Float = 2.5f,
        removeInteriorPockets: Boolean = true
    ): Result<File> = withContext(Dispatchers.Default) {
        try {
            val bmp = ImageIntelligence.safeDecodeSampledBitmap(sourcePath, maxDimension = 1400)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode image"))
            val mutable = bmp.copy(Bitmap.Config.ARGB_8888, true)
            if (bmp != mutable) bmp.recycle()

            val w = mutable.width
            val h = mutable.height
            val pixels = IntArray(w * h)
            mutable.getPixels(pixels, 0, w, 0, 0, w, h)

            // Sample perimeter every few pixels to capture non-uniform backdrop hues
            val borderSamples = mutableListOf<Int>()
            val stepX = max(1, w / 24)
            val stepY = max(1, h / 24)
            for (x in 0 until w step stepX) {
                borderSamples += pixels[x]
                borderSamples += pixels[(h - 1) * w + x]
            }
            for (y in 0 until h step stepY) {
                borderSamples += pixels[y * w]
                borderSamples += pixels[y * w + (w - 1)]
            }

            // Compute perimeter median/mean RGB plus gradient barrier map to protect fine hair & clothing edges
            val avgR = borderSamples.map { Color.red(it) }.average().toFloat()
            val avgG = borderSamples.map { Color.green(it) }.average().toFloat()
            val avgB = borderSamples.map { Color.blue(it) }.average().toFloat()

            // Representative sample clusters (up to 6 distinct backdrop tones along border)
            val clusterSeeds = mutableListOf<Int>()
            borderSamples.forEach { sample ->
                if (Color.alpha(sample) > 40 && clusterSeeds.none { colorDistSq(it, sample) < 900f }) {
                    if (clusterSeeds.size < 6) clusterSeeds += sample
                }
            }
            if (clusterSeeds.isEmpty()) {
                clusterSeeds += Color.rgb(avgR.roundToInt(), avgG.roundToInt(), avgB.roundToInt())
            }

            // Edge strength (Sobel magnitude approximation) protects intricate borders from flood bleed
            val edgeStrength = FloatArray(w * h)
            for (y in 1 until h - 1) {
                val rowOff = y * w
                for (x in 1 until w - 1) {
                    val idx = rowOff + x
                    val gx = lum(pixels[idx + 1]) - lum(pixels[idx - 1])
                    val gy = lum(pixels[idx + w]) - lum(pixels[idx - w])
                    edgeStrength[idx] = sqrt(gx * gx + gy * gy)
                }
            }

            val visited = BooleanArray(w * h)
            val queue = ArrayDeque<Int>()
            val tolSq = tolerance * tolerance
            val edgeBarrier = tolerance * 1.4f

            fun isBackgroundMatch(px: Int, idx: Int): Boolean {
                if (Color.alpha(px) < 20) return true
                val distSq = clusterSeeds.minOf { colorDistSq(px, it) }
                // Tighter tolerance when crossing a sharp edge gradient (preserves hair & clothes)
                val effectiveTolSq = if (edgeStrength[idx] > edgeBarrier) tolSq * 0.45f else tolSq
                return distSq <= effectiveTolSq
            }

            fun enqueueIfBg(idx: Int) {
                if (idx < 0 || idx >= pixels.size || visited[idx]) return
                if (isBackgroundMatch(pixels[idx], idx)) {
                    visited[idx] = true
                    queue.add(idx)
                }
            }

            for (x in 0 until w) {
                enqueueIfBg(x)
                enqueueIfBg((h - 1) * w + x)
            }
            for (y in 0 until h) {
                enqueueIfBg(y * w)
                enqueueIfBg(y * w + (w - 1))
            }

            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                pixels[idx] = pixels[idx] and 0x00FFFFFF
                val x = idx % w
                val y = idx / w
                if (x > 0) enqueueIfBg(idx - 1)
                if (x < w - 1) enqueueIfBg(idx + 1)
                if (y > 0) enqueueIfBg(idx - w)
                if (y < h - 1) enqueueIfBg(idx + w)
            }

            // Optional interior pocket removal (e.g., backdrop trapped between arms/hair loops)
            if (removeInteriorPockets) {
                val strictPocketTolSq = (tolerance * 0.58f) * (tolerance * 0.58f)
                for (idx in pixels.indices) {
                    if (visited[idx]) continue
                    val px = pixels[idx]
                    val distSq = clusterSeeds.minOf { colorDistSq(px, it) }
                    if (distSq < strictPocketTolSq && edgeStrength[idx] < tolerance * 0.6f) {
                        visited[idx] = true
                        pixels[idx] = px and 0x00FFFFFF
                    }
                }
            }

            // Smooth multi-ring alpha edge feathering & color decontamination
            val featherRings = featherPx.roundToInt().coerceIn(1, 8)
            val featherTolSq = (tolerance * 1.55f) * (tolerance * 1.55f)
            var currentBoundary = visited.clone()
            for (ring in 1..featherRings) {
                val nextBoundary = currentBoundary.clone()
                val ringRatioBase = ring.toFloat() / (featherRings + 1f)
                for (y in 1 until h - 1) {
                    val rowOff = y * w
                    for (x in 1 until w - 1) {
                        val idx = rowOff + x
                        if (currentBoundary[idx]) continue
                        val adjacent = currentBoundary[idx - 1] || currentBoundary[idx + 1] ||
                            currentBoundary[idx - w] || currentBoundary[idx + w]
                        if (adjacent) {
                            val px = pixels[idx]
                            val distSq = clusterSeeds.minOf { colorDistSq(px, it) }
                            val colorFactor = if (distSq < featherTolSq) {
                                sqrt(distSq / featherTolSq).coerceIn(0.2f, 1f)
                            } else 1f
                            val blendedAlpha = (Color.alpha(px) * min(1f, ringRatioBase + colorFactor * 0.45f))
                                .roundToInt()
                                .coerceIn(0, 255)
                            pixels[idx] = (blendedAlpha shl 24) or (px and 0x00FFFFFF)
                            nextBoundary[idx] = true
                        }
                    }
                }
                currentBoundary = nextBoundary
            }

            mutable.setPixels(pixels, 0, w, 0, 0, w, h)
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { mutable.compress(Bitmap.CompressFormat.PNG, 100, it) }
            mutable.recycle()
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun applyBrushEdits(
        currentPath: String,
        originalSourcePath: String?,
        strokes: List<BrushStroke>,
        featherPx: Float = 0f,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.Default) {
        try {
            val baseBmp = ImageIntelligence.safeDecodeSampledBitmap(currentPath, maxDimension = 1400)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to decode image"))
            val mutable = baseBmp.copy(Bitmap.Config.ARGB_8888, true)
            if (baseBmp != mutable) baseBmp.recycle()

            val w = mutable.width
            val h = mutable.height
            val pixels = IntArray(w * h)
            mutable.getPixels(pixels, 0, w, 0, 0, w, h)

            var origPixels: IntArray? = null
            if (!originalSourcePath.isNullOrBlank() && strokes.any { it.mode == StudioBrushMode.RESTORE }) {
                val origRaw = ImageIntelligence.safeDecodeSampledBitmap(originalSourcePath, maxDimension = max(w, h))
                if (origRaw != null) {
                    val scaledOrig = if (origRaw.width != w || origRaw.height != h) {
                        Bitmap.createScaledBitmap(origRaw, w, h, true).also { origRaw.recycle() }
                    } else origRaw
                    origPixels = IntArray(w * h)
                    scaledOrig.getPixels(origPixels, 0, w, 0, 0, w, h)
                    scaledOrig.recycle()
                }
            }

            val healMask = BooleanArray(w * h)
            var hasHeal = false

            for (stroke in strokes) {
                val radiusPx = (stroke.radiusFraction * min(w, h)).coerceIn(4f, 180f)
                val radiusSq = radiusPx * radiusPx
                val softEdge = stroke.softness.coerceIn(0.05f, 0.95f)

                for (pt in stroke.points) {
                    val cx = (pt.xFraction * w).roundToInt()
                    val cy = (pt.yFraction * h).roundToInt()
                    val rInt = radiusPx.roundToInt() + 1
                    val yStart = max(0, cy - rInt)
                    val yEnd = min(h - 1, cy + rInt)
                    val xStart = max(0, cx - rInt)
                    val xEnd = min(w - 1, cx + rInt)

                    for (y in yStart..yEnd) {
                        val dy = (y - cy).toFloat()
                        val rowOff = y * w
                        for (x in xStart..xEnd) {
                            val dx = (x - cx).toFloat()
                            val dSq = dx * dx + dy * dy
                            if (dSq > radiusSq) continue
                            val distNorm = sqrt(dSq) / radiusPx
                            val falloff = if (distNorm <= 1f - softEdge) {
                                1f
                            } else {
                                ((1f - distNorm) / softEdge).coerceIn(0f, 1f)
                            }
                            val idx = rowOff + x
                            when (stroke.mode) {
                                StudioBrushMode.ERASER -> {
                                    val px = pixels[idx]
                                    val oldA = Color.alpha(px)
                                    val targetA = (oldA * (1f - falloff)).roundToInt().coerceIn(0, oldA)
                                    pixels[idx] = (targetA shl 24) or (px and 0x00FFFFFF)
                                }
                                StudioBrushMode.RESTORE -> {
                                    val orig = origPixels?.getOrNull(idx)
                                    val curr = pixels[idx]
                                    if (orig != null) {
                                        val origA = Color.alpha(orig).coerceAtLeast(255)
                                        val curA = Color.alpha(curr)
                                        val newA = max(curA, (curA + (origA - curA) * falloff).roundToInt()).coerceIn(0, 255)
                                        val r = lerpInt(Color.red(curr), Color.red(orig), falloff)
                                        val g = lerpInt(Color.green(curr), Color.green(orig), falloff)
                                        val b = lerpInt(Color.blue(curr), Color.blue(orig), falloff)
                                        pixels[idx] = (newA shl 24) or (r shl 16) or (g shl 8) or b
                                    } else {
                                        val oldA = Color.alpha(curr)
                                        val newA = max(oldA, (oldA + (255 - oldA) * falloff).roundToInt()).coerceIn(0, 255)
                                        pixels[idx] = (newA shl 24) or (curr and 0x00FFFFFF)
                                    }
                                }
                                StudioBrushMode.SMART_HEAL -> {
                                    healMask[idx] = true
                                    hasHeal = true
                                }
                            }
                        }
                    }
                }
            }

            // Smart Inpainting / Object Removal: iterative neighbor diffusion into healed mask
            if (hasHeal) {
                val iterations = 18
                val nextPixels = pixels.clone()
                for (iter in 0 until iterations) {
                    for (y in 1 until h - 1) {
                        val rowOff = y * w
                        for (x in 1 until w - 1) {
                            val idx = rowOff + x
                            if (!healMask[idx]) continue
                            val neighbors = intArrayOf(idx - 1, idx + 1, idx - w, idx + w)
                            var sr = 0; var sg = 0; var sb = 0; var sa = 0; var count = 0
                            for (nIdx in neighbors) {
                                if (!healMask[nIdx] || iter > 1) {
                                    val np = pixels[nIdx]
                                    sa += Color.alpha(np)
                                    sr += Color.red(np)
                                    sg += Color.green(np)
                                    sb += Color.blue(np)
                                    count++
                                }
                            }
                            if (count > 0) {
                                nextPixels[idx] = ((sa / count) shl 24) or ((sr / count) shl 16) or ((sg / count) shl 8) or (sb / count)
                            }
                        }
                    }
                    System.arraycopy(nextPixels, 0, pixels, 0, pixels.size)
                }
            }

            // Edge feathering if requested
            if (featherPx > 0.4f) {
                applyAlphaEdgeFeather(pixels, w, h, featherPx.roundToInt().coerceIn(1, 6))
            }

            mutable.setPixels(pixels, 0, w, 0, 0, w, h)
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { mutable.compress(Bitmap.CompressFormat.PNG, 100, it) }
            mutable.recycle()
            Result.success(outputFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun applyAlphaEdgeFeather(pixels: IntArray, w: Int, h: Int, passes: Int) {
        val alphaCopy = IntArray(pixels.size) { Color.alpha(pixels[it]) }
        val nextAlpha = alphaCopy.clone()
        for (p in 0 until passes) {
            for (y in 1 until h - 1) {
                val rowOff = y * w
                for (x in 1 until w - 1) {
                    val idx = rowOff + x
                    val a = alphaCopy[idx]
                    val minN = minOf(alphaCopy[idx - 1], alphaCopy[idx + 1], alphaCopy[idx - w], alphaCopy[idx + w])
                    if (a > 0 && minN == 0) {
                        val avg = (alphaCopy[idx - 1] + alphaCopy[idx + 1] + alphaCopy[idx - w] + alphaCopy[idx + w] + a) / 5
                        nextAlpha[idx] = avg.coerceIn(0, a)
                    }
                }
            }
            System.arraycopy(nextAlpha, 0, alphaCopy, 0, alphaCopy.size)
        }
        for (i in pixels.indices) {
            pixels[i] = (alphaCopy[i] shl 24) or (pixels[i] and 0x00FFFFFF)
        }
    }

    private fun colorDistSq(c1: Int, c2: Int): Float {
        val dr = (Color.red(c1) - Color.red(c2)).toFloat()
        val dg = (Color.green(c1) - Color.green(c2)).toFloat()
        val db = (Color.blue(c1) - Color.blue(c2)).toFloat()
        return dr * dr + dg * dg + db * db
    }

    private fun lum(px: Int): Float =
        0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)

    private fun lerpInt(a: Int, b: Int, t: Float): Int =
        (a + (b - a) * t).roundToInt().coerceIn(0, 255)
}
