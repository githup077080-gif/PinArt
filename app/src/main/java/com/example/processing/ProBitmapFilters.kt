package com.example.processing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import com.example.model.CanvasBackground
import com.example.model.CanvasTexturePreset
import com.example.model.ColorAdjustments
import com.example.model.LayerBlendMode
import com.example.model.LayerStyleEffects
import com.example.model.StudioFilterPreset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin / Android Graphics Pro image pipeline:
 * ColorMatrix presets, Exposure/Gamma/Curves/ColorBalance/HSL LUTs,
 * Separable Blur, Unsharp Sharpen, Glow/Bloom, Vignette, Film Grain,
 * Silhouette Stroke, Drop Shadow, 3D Extrusion, Flip, BlendModes, and Procedural Textures.
 */
object ProBitmapFilters {

    fun buildComposeColorMatrixValues(adj: ColorAdjustments): FloatArray {
        val m = ColorMatrix()

        when (adj.filterPreset) {
            StudioFilterPreset.NONE -> {}
            StudioFilterPreset.NEON_CYBER -> {
                m.setSaturation(1.38f)
                m.postConcat(ColorMatrix(floatArrayOf(
                    1.05f, 0f, 0.14f, 0f, 8f,
                    0f, 0.95f, 0.08f, 0f, 0f,
                    0.18f, 0.05f, 1.28f, 0f, 14f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            StudioFilterPreset.CINEMATIC -> {
                m.setSaturation(0.90f)
                m.postConcat(contrastMatrix(1.20f))
                m.postConcat(ColorMatrix(floatArrayOf(
                    1.04f, 0f, 0f, 0f, 4f,
                    0f, 1.0f, 0.02f, 0f, 2f,
                    0f, 0.04f, 1.08f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            StudioFilterPreset.ANIME -> {
                m.setSaturation(1.48f)
                m.postConcat(contrastMatrix(1.16f))
                m.postConcat(ColorMatrix(floatArrayOf(
                    1.06f, 0f, 0.02f, 0f, 8f,
                    0f, 1.04f, 0.02f, 0f, 6f,
                    0.04f, 0f, 1.08f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            StudioFilterPreset.DARK_FANTASY -> {
                m.setSaturation(0.84f)
                m.postConcat(contrastMatrix(1.30f))
                m.postConcat(ColorMatrix(floatArrayOf(
                    0.95f, 0f, 0.08f, 0f, -4f,
                    0f, 0.86f, 0.04f, 0f, -6f,
                    0.12f, 0.02f, 1.18f, 0f, 12f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            StudioFilterPreset.MINIMAL -> {
                m.setSaturation(0.72f)
                m.postConcat(contrastMatrix(1.06f))
                m.postConcat(ColorMatrix(floatArrayOf(
                    1f, 0f, 0f, 0f, 8f,
                    0f, 1f, 0f, 0f, 8f,
                    0f, 0f, 1f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            StudioFilterPreset.NOIR -> {
                m.setSaturation(0f)
                m.postConcat(contrastMatrix(1.30f))
            }
            StudioFilterPreset.VIBRANT -> {
                m.setSaturation(1.45f)
                m.postConcat(contrastMatrix(1.10f))
            }
            StudioFilterPreset.MATTE_DARK -> {
                m.setSaturation(0.85f)
                m.postConcat(ColorMatrix(floatArrayOf(
                    0.92f, 0f, 0f, 0f, 12f,
                    0f, 0.92f, 0f, 0f, 10f,
                    0f, 0f, 0.96f, 0f, 18f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            StudioFilterPreset.WARM_GOLD -> {
                m.postConcat(ColorMatrix(floatArrayOf(
                    1.15f, 0f, 0f, 0f, 12f,
                    0f, 1.05f, 0f, 0f, 6f,
                    0f, 0f, 0.85f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
        }

        if (abs(adj.saturation - 1f) > 0.01f) {
            val sat = ColorMatrix().apply { setSaturation(adj.saturation.coerceIn(0f, 2f)) }
            m.postConcat(sat)
        }
        if (abs(adj.contrast - 1f) > 0.01f) {
            m.postConcat(contrastMatrix(adj.contrast.coerceIn(0.5f, 2f)))
        }
        val b = adj.brightness
        val w = adj.warmth
        if (abs(b) > 0.5f || abs(w) > 0.5f) {
            m.postConcat(ColorMatrix(floatArrayOf(
                1f, 0f, 0f, 0f, b + w * 0.6f,
                0f, 1f, 0f, 0f, b + w * 0.15f,
                0f, 0f, 1f, 0f, b - w * 0.6f,
                0f, 0f, 0f, 1f, 0f
            )))
        }

        return m.array
    }

    private fun contrastMatrix(contrast: Float): ColorMatrix {
        val translate = (-0.5f * contrast + 0.5f) * 255f
        return ColorMatrix(floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        ))
    }

    fun applyFullAdjustmentsBitmap(src: Bitmap, adj: ColorAdjustments): Bitmap {
        val w = src.width
        val h = src.height

        // Step 1: ColorMatrix pass
        val cmBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(cmBitmap).drawBitmap(src, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(buildComposeColorMatrixValues(adj))
        })

        if (!adj.requiresPixelPipeline) {
            return cmBitmap
        }

        val pixels = IntArray(w * h)
        cmBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // Step 2: Build 256-entry RGB LUT (Exposure + Gamma + Tone Curves + Color Balance)
        val hasLut = abs(adj.exposure) > 0.02f ||
            abs(adj.gamma - 1f) > 0.02f ||
            abs(adj.curvesShadow) > 0.02f ||
            abs(adj.curvesMidtone) > 0.02f ||
            abs(adj.curvesHighlight) > 0.02f ||
            abs(adj.colorBalanceRed) > 0.5f ||
            abs(adj.colorBalanceGreen) > 0.5f ||
            abs(adj.colorBalanceBlue) > 0.5f

        val hasHsl = abs(adj.hslHueShift) > 1f ||
            abs(adj.hslSaturation) > 0.02f ||
            abs(adj.hslLightness) > 0.02f

        if (hasLut || hasHsl) {
            val expMult = 2.0f.pow(adj.exposure.coerceIn(-2f, 2f))
            val invGamma = 1f / adj.gamma.coerceIn(0.4f, 2.2f)
            val lutR = IntArray(256)
            val lutG = IntArray(256)
            val lutB = IntArray(256)

            for (i in 0..255) {
                var norm = (i / 255f) * expMult
                norm = norm.coerceIn(0f, 1f).pow(invGamma)
                // Quadratic weighted tone curve across shadow / midtone / highlight
                val shadowW = (1f - norm) * (1f - norm)
                val midW = 2f * norm * (1f - norm)
                val highW = norm * norm
                val curved = (norm +
                    adj.curvesShadow * 0.45f * shadowW +
                    adj.curvesMidtone * 0.45f * midW +
                    adj.curvesHighlight * 0.45f * highW
                    ).coerceIn(0f, 1f)
                val baseVal = curved * 255f
                lutR[i] = (baseVal + adj.colorBalanceRed).roundToInt().coerceIn(0, 255)
                lutG[i] = (baseVal + adj.colorBalanceGreen).roundToInt().coerceIn(0, 255)
                lutB[i] = (baseVal + adj.colorBalanceBlue).roundToInt().coerceIn(0, 255)
            }

            val hsv = FloatArray(3)
            for (idx in pixels.indices) {
                val px = pixels[idx]
                val a = (px ushr 24) and 0xFF
                if (a == 0) continue
                var r = lutR[(px ushr 16) and 0xFF]
                var g = lutG[(px ushr 8) and 0xFF]
                var b = lutB[px and 0xFF]

                if (hasHsl) {
                    Color.RGBToHSV(r, g, b, hsv)
                    hsv[0] = ((hsv[0] + adj.hslHueShift) % 360f + 360f) % 360f
                    hsv[1] = (hsv[1] + adj.hslSaturation).coerceIn(0f, 1f)
                    hsv[2] = (hsv[2] + adj.hslLightness).coerceIn(0f, 1f)
                    val outRgb = Color.HSVToColor(a, hsv)
                    pixels[idx] = outRgb
                } else {
                    pixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }

        // Step 3: Convolution & Spatial FX
        var working = pixels
        if (adj.blurRadius > 0.3f) {
            working = fastBoxBlurArgb(working, w, h, adj.blurRadius.roundToInt().coerceIn(1, 16))
        }
        if (adj.sharpenAmount > 0.05f) {
            working = applyUnsharpSharpen(working, w, h, adj.sharpenAmount.coerceIn(0f, 2f))
        }
        if (adj.glowIntensity > 0.03f || adj.bloomIntensity > 0.03f) {
            working = applyGlowAndBloom(working, w, h, adj.glowIntensity, adj.bloomIntensity)
        }
        if (adj.vignetteIntensity > 0.03f) {
            applyVignetteInPlace(working, w, h, adj.vignetteIntensity.coerceIn(0f, 1f))
        }
        if (adj.grainIntensity > 0.03f) {
            applyFilmGrainInPlace(working, adj.grainIntensity.coerceIn(0f, 1f))
        }

        cmBitmap.setPixels(working, 0, w, 0, 0, w, h)
        return cmBitmap
    }

    fun applyStyleEffects(src: Bitmap, effects: LayerStyleEffects): Bitmap {
        val w = src.width
        val h = src.height

        var base = src
        if (effects.flipHorizontal || effects.flipVertical) {
            val flipped = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val flipCanvas = Canvas(flipped)
            flipCanvas.save()
            flipCanvas.scale(
                if (effects.flipHorizontal) -1f else 1f,
                if (effects.flipVertical) -1f else 1f,
                w / 2f,
                h / 2f
            )
            flipCanvas.drawBitmap(src, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            flipCanvas.restore()
            base = flipped
        }

        val hasShadowOrStrokeOr3d = effects.dropShadowEnabled || effects.strokeEnabled || effects.effect3dDepth > 0.02f
        if (!hasShadowOrStrokeOr3d) {
            return if (base === src) src.copy(Bitmap.Config.ARGB_8888, false) else base
        }

        val pad = max(
            if (effects.strokeEnabled) effects.strokeWidth.roundToInt() * 2 + 4 else 0,
            if (effects.dropShadowEnabled) (effects.dropShadowRadius * 1.4f).roundToInt() + 16 else 12
        ).coerceIn(8, 64)

        val outW = base.width + pad * 2
        val outH = base.height + pad * 2
        val outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)

        // 1. 3D Extruded Depth Stack
        if (effects.effect3dDepth > 0.02f) {
            val steps = (effects.effect3dDepth * 10f).roundToInt().coerceIn(2, 12)
            val depthBmp = createTintedSilhouette(base, Color.rgb(91, 33, 182))
            val depthPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            for (s in steps downTo 1) {
                val frac = s.toFloat() / steps
                depthPaint.alpha = (120 * (1f - frac * 0.4f)).roundToInt().coerceIn(20, 220)
                canvas.drawBitmap(depthBmp, pad + s * 2.2f, pad + s * 2.2f, depthPaint)
            }
            depthBmp.recycle()
        }

        // 2. Drop Shadow
        if (effects.dropShadowEnabled) {
            val shadowColor = effects.dropShadowColorHex.toInt()
            val tintedShadow = createTintedSilhouette(base, shadowColor)
            val rawShadow = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            Canvas(rawShadow).drawBitmap(
                tintedShadow,
                pad + effects.dropShadowOffsetX,
                pad + effects.dropShadowOffsetY,
                null
            )
            tintedShadow.recycle()
            val blurRad = (effects.dropShadowRadius / 3f).roundToInt().coerceIn(1, 8)
            val fullPx = IntArray(outW * outH)
            rawShadow.getPixels(fullPx, 0, outW, 0, 0, outW, outH)
            val blurred = fastBoxBlurArgb(fullPx, outW, outH, blurRad)
            rawShadow.setPixels(blurred, 0, outW, 0, 0, outW, outH)
            canvas.drawBitmap(rawShadow, 0f, 0f, null)
            rawShadow.recycle()
        }

        // 3. Silhouette Stroke / Outline
        if (effects.strokeEnabled) {
            val strokePx = effects.strokeWidth.roundToInt().coerceIn(2, 24)
            val strokeBmp = createTintedSilhouette(base, effects.strokeColorHex.toInt())
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val angles = 12
            for (i in 0 until angles) {
                val rad = (2.0 * Math.PI * i) / angles
                val ox = (cos(rad) * strokePx).toFloat()
                val oy = (sin(rad) * strokePx).toFloat()
                canvas.drawBitmap(strokeBmp, pad + ox, pad + oy, strokePaint)
            }
            strokeBmp.recycle()
        }

        // 4. Main foreground layer
        canvas.drawBitmap(base, pad.toFloat(), pad.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (base !== src) base.recycle()
        return outBmp
    }

    private fun createTintedSilhouette(src: Bitmap, colorInt: Int): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val baseR = Color.red(colorInt)
        val baseG = Color.green(colorInt)
        val baseB = Color.blue(colorInt)
        val baseA = Color.alpha(colorInt).takeIf { it > 0 } ?: 220
        for (i in px.indices) {
            val srcA = (px[i] ushr 24) and 0xFF
            if (srcA == 0) {
                px[i] = 0
            } else {
                val outA = (srcA * baseA) / 255
                px[i] = (outA shl 24) or (baseR shl 16) or (baseG shl 8) or baseB
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    fun toPorterDuffMode(blendMode: LayerBlendMode): PorterDuff.Mode? = when (blendMode) {
        LayerBlendMode.NORMAL -> null
        LayerBlendMode.MULTIPLY -> PorterDuff.Mode.MULTIPLY
        LayerBlendMode.SCREEN -> PorterDuff.Mode.SCREEN
        LayerBlendMode.OVERLAY -> PorterDuff.Mode.OVERLAY
        LayerBlendMode.DARKEN -> PorterDuff.Mode.DARKEN
        LayerBlendMode.LIGHTEN -> PorterDuff.Mode.LIGHTEN
        LayerBlendMode.ADD -> PorterDuff.Mode.ADD
    }

    fun toComposeBlendMode(blendMode: LayerBlendMode): androidx.compose.ui.graphics.BlendMode = when (blendMode) {
        LayerBlendMode.NORMAL -> androidx.compose.ui.graphics.BlendMode.SrcOver
        LayerBlendMode.MULTIPLY -> androidx.compose.ui.graphics.BlendMode.Multiply
        LayerBlendMode.SCREEN -> androidx.compose.ui.graphics.BlendMode.Screen
        LayerBlendMode.OVERLAY -> androidx.compose.ui.graphics.BlendMode.Overlay
        LayerBlendMode.DARKEN -> androidx.compose.ui.graphics.BlendMode.Darken
        LayerBlendMode.LIGHTEN -> androidx.compose.ui.graphics.BlendMode.Lighten
        LayerBlendMode.ADD -> androidx.compose.ui.graphics.BlendMode.Plus
    }

    fun drawCanvasBackgroundTexture(
        canvas: Canvas,
        width: Int,
        height: Int,
        bg: CanvasBackground
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rad = Math.toRadians(bg.gradientAngleDeg.toDouble())
        val dx = (cos(rad) * width / 2f).toFloat()
        val dy = (sin(rad) * height / 2f).toFloat()
        bgPaint.shader = LinearGradient(
            width / 2f - dx, height / 2f - dy,
            width / 2f + dx, height / 2f + dy,
            bg.primaryColorHex.toInt(),
            bg.secondaryColorHex.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val texPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(48, 192, 132, 252)
            strokeWidth = max(1.2f, min(width, height) * 0.002f)
        }
        when (bg.texturePreset) {
            CanvasTexturePreset.NONE -> Unit
            CanvasTexturePreset.CYBER_GRID -> {
                val step = max(24f, min(width, height) / 14f)
                var x = 0f
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height.toFloat(), texPaint)
                    x += step
                }
                var y = 0f
                while (y < height) {
                    canvas.drawLine(0f, y, width.toFloat(), y, texPaint)
                    y += step
                }
            }
            CanvasTexturePreset.HALFTONE_DOTS -> {
                val step = max(18f, min(width, height) / 22f)
                val dotR = step * 0.14f
                var y = step / 2f
                while (y < height) {
                    var x = step / 2f
                    while (x < width) {
                        canvas.drawCircle(x, y, dotR, texPaint)
                        x += step
                    }
                    y += step
                }
            }
            CanvasTexturePreset.DIAGONAL_MESH -> {
                val step = max(22f, min(width, height) / 18f)
                var i = -height.toFloat()
                while (i < width + height) {
                    canvas.drawLine(i, 0f, i + height, height.toFloat(), texPaint)
                    i += step
                }
            }
            CanvasTexturePreset.DARK_NOISE -> {
                var seed = 421337L
                val count = ((width * height) / 140).coerceIn(250, 4500)
                for (n in 0 until count) {
                    seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
                    val px = (seed % width).toFloat()
                    seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
                    val py = (seed % height).toFloat()
                    texPaint.alpha = (18 + (seed % 42)).toInt()
                    canvas.drawPoint(px, py, texPaint)
                }
            }
            CanvasTexturePreset.STARFIELD_DUST -> {
                var seed = 918273L
                val count = ((width * height) / 900).coerceIn(80, 750)
                for (n in 0 until count) {
                    seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
                    val px = (seed % width).toFloat()
                    seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
                    val py = (seed % height).toFloat()
                    val r = max(1f, ((seed % 4) + 1) * min(width, height) * 0.0012f)
                    texPaint.alpha = (45 + (seed % 140)).toInt()
                    canvas.drawCircle(px, py, r, texPaint)
                }
            }
        }
    }

    private fun fastBoxBlurArgb(src: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val temp = IntArray(src.size)
        val dst = IntArray(src.size)
        val window = radius * 2 + 1

        // Horizontal pass
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (k in -radius..radius) {
                    val sx = (x + k).coerceIn(0, w - 1)
                    val px = src[rowOff + sx]
                    sa += (px ushr 24) and 0xFF
                    sr += (px ushr 16) and 0xFF
                    sg += (px ushr 8) and 0xFF
                    sb += px and 0xFF
                }
                temp[rowOff + x] = ((sa / window) shl 24) or ((sr / window) shl 16) or ((sg / window) shl 8) or (sb / window)
            }
        }
        // Vertical pass
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sa = 0; var sr = 0; var sg = 0; var sb = 0
                for (k in -radius..radius) {
                    val sy = (y + k).coerceIn(0, h - 1)
                    val px = temp[sy * w + x]
                    sa += (px ushr 24) and 0xFF
                    sr += (px ushr 16) and 0xFF
                    sg += (px ushr 8) and 0xFF
                    sb += px and 0xFF
                }
                dst[y * w + x] = ((sa / window) shl 24) or ((sr / window) shl 16) or ((sg / window) shl 8) or (sb / window)
            }
        }
        return dst
    }

    private fun applyUnsharpSharpen(src: IntArray, w: Int, h: Int, amount: Float): IntArray {
        val blurred = fastBoxBlurArgb(src, w, h, 1)
        val out = IntArray(src.size)
        for (i in src.indices) {
            val orig = src[i]
            val blur = blurred[i]
            val a = (orig ushr 24) and 0xFF
            if (a == 0) {
                out[i] = orig
                continue
            }
            val r = (((orig ushr 16) and 0xFF) + (((orig ushr 16) and 0xFF) - ((blur ushr 16) and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            val g = (((orig ushr 8) and 0xFF) + (((orig ushr 8) and 0xFF) - ((blur ushr 8) and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            val b = ((orig and 0xFF) + ((orig and 0xFF) - (blur and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            out[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    private fun applyGlowAndBloom(
        src: IntArray,
        w: Int,
        h: Int,
        glow: Float,
        bloom: Float
    ): IntArray {
        val highlights = IntArray(src.size)
        val threshold = if (bloom > 0.03f) 170 else 90
        for (i in src.indices) {
            val px = src[i]
            val a = (px ushr 24) and 0xFF
            if (a < 20) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val lum = (0.299f * r + 0.587f * g + 0.114f * b)
            if (lum >= threshold) {
                highlights[i] = px
            }
        }
        val blurredGlow = fastBoxBlurArgb(highlights, w, h, 4)
        val strength = (glow * 0.65f + bloom * 0.9f).coerceIn(0f, 1.4f)
        val out = IntArray(src.size)
        for (i in src.indices) {
            val base = src[i]
            val gl = blurredGlow[i]
            val a = (base ushr 24) and 0xFF
            val r = min(255, ((base ushr 16) and 0xFF) + (((gl ushr 16) and 0xFF) * strength).roundToInt())
            val g = min(255, ((base ushr 8) and 0xFF) + (((gl ushr 8) and 0xFF) * strength).roundToInt())
            val b = min(255, (base and 0xFF) + ((gl and 0xFF) * strength).roundToInt())
            out[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    private fun applyVignetteInPlace(pixels: IntArray, w: Int, h: Int, intensity: Float) {
        val cx = w / 2f
        val cy = h / 2f
        val maxDist = sqrt(cx * cx + cy * cy).coerceAtLeast(1f)
        for (y in 0 until h) {
            val dy = y - cy
            val rowOff = y * w
            for (x in 0 until w) {
                val idx = rowOff + x
                val px = pixels[idx]
                val a = (px ushr 24) and 0xFF
                if (a == 0) continue
                val dx = x - cx
                val dist = sqrt(dx * dx + dy * dy) / maxDist
                val factor = (1f - (dist * dist * intensity * 0.92f)).coerceIn(0.15f, 1f)
                val r = (((px ushr 16) and 0xFF) * factor).roundToInt()
                val g = (((px ushr 8) and 0xFF) * factor).roundToInt()
                val b = ((px and 0xFF) * factor).roundToInt()
                pixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun applyFilmGrainInPlace(pixels: IntArray, intensity: Float) {
        var seed = 0x5A17C9L
        val amp = (intensity * 44f).roundToInt()
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            if (a < 16) continue
            seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
            val delta = ((seed % (amp * 2 + 1)).toInt()) - amp
            val r = (((px ushr 16) and 0xFF) + delta).coerceIn(0, 255)
            val g = (((px ushr 8) and 0xFF) + delta).coerceIn(0, 255)
            val b = ((px and 0xFF) + delta).coerceIn(0, 255)
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
}
