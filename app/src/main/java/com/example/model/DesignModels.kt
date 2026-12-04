package com.example.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class StudioFilterPreset(val id: String, val displayName: String) {
    NONE("none", "Original"),
    NEON_CYBER("neon_cyber", "Neon Cyber"),
    CINEMATIC("cinematic", "Cinematic"),
    ANIME("anime", "Anime Pop"),
    DARK_FANTASY("dark_fantasy", "Dark Fantasy"),
    MINIMAL("minimal", "Minimal Clean"),
    NOIR("noir", "Obsidian Noir"),
    VIBRANT("vibrant", "Vibrant Pop"),
    MATTE_DARK("matte_dark", "Matte Dark"),
    WARM_GOLD("warm_gold", "Golden Hour");

    companion object {
        fun fromId(id: String): StudioFilterPreset =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class LayerBlendMode(val id: String, val displayName: String) {
    NORMAL("normal", "Normal"),
    MULTIPLY("multiply", "Multiply"),
    SCREEN("screen", "Screen"),
    OVERLAY("overlay", "Overlay"),
    DARKEN("darken", "Darken"),
    LIGHTEN("lighten", "Lighten"),
    ADD("add", "Additive Glow");

    companion object {
        fun fromId(id: String): LayerBlendMode =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

data class ColorAdjustments(
    val brightness: Float = 0f,           // -100f..100f
    val contrast: Float = 1f,             // 0.5f..2.0f
    val saturation: Float = 1f,           // 0f..2.0f
    val warmth: Float = 0f,               // -50f..50f
    val exposure: Float = 0f,             // -2f..2f (EV stops)
    val gamma: Float = 1f,                // 0.4f..2.2f
    val hslHueShift: Float = 0f,          // -180f..180f deg
    val hslSaturation: Float = 0f,        // -1f..1f
    val hslLightness: Float = 0f,         // -0.5f..0.5f
    val colorBalanceRed: Float = 0f,      // -40f..40f
    val colorBalanceGreen: Float = 0f,    // -40f..40f
    val colorBalanceBlue: Float = 0f,     // -40f..40f
    val curvesShadow: Float = 0f,         // -0.5f..0.5f
    val curvesMidtone: Float = 0f,        // -0.5f..0.5f
    val curvesHighlight: Float = 0f,      // -0.5f..0.5f
    val blurRadius: Float = 0f,           // 0f..16f
    val sharpenAmount: Float = 0f,        // 0f..2f
    val glowIntensity: Float = 0f,        // 0f..1f
    val bloomIntensity: Float = 0f,       // 0f..1f
    val vignetteIntensity: Float = 0f,    // 0f..1f
    val grainIntensity: Float = 0f,       // 0f..1f
    val filterPreset: StudioFilterPreset = StudioFilterPreset.NONE
) {
    val requiresPixelPipeline: Boolean
        get() = kotlin.math.abs(exposure) > 0.02f ||
            kotlin.math.abs(gamma - 1f) > 0.02f ||
            kotlin.math.abs(hslHueShift) > 1f ||
            kotlin.math.abs(hslSaturation) > 0.02f ||
            kotlin.math.abs(hslLightness) > 0.02f ||
            kotlin.math.abs(colorBalanceRed) > 0.5f ||
            kotlin.math.abs(colorBalanceGreen) > 0.5f ||
            kotlin.math.abs(colorBalanceBlue) > 0.5f ||
            kotlin.math.abs(curvesShadow) > 0.02f ||
            kotlin.math.abs(curvesMidtone) > 0.02f ||
            kotlin.math.abs(curvesHighlight) > 0.02f ||
            blurRadius > 0.3f ||
            sharpenAmount > 0.05f ||
            glowIntensity > 0.03f ||
            bloomIntensity > 0.03f ||
            vignetteIntensity > 0.03f ||
            grainIntensity > 0.03f
}

data class LayerStyleEffects(
    val dropShadowEnabled: Boolean = false,
    val dropShadowRadius: Float = 14f,
    val dropShadowColorHex: Long = 0xBB000000L,
    val dropShadowOffsetX: Float = 6f,
    val dropShadowOffsetY: Float = 10f,
    val strokeEnabled: Boolean = false,
    val strokeWidth: Float = 6f,
    val strokeColorHex: Long = 0xFF8B5CF6L,
    val effect3dDepth: Float = 0f,        // 0f..1f
    val perspectiveX: Float = 0f,         // -35f..35f
    val perspectiveY: Float = 0f,         // -35f..35f
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false
) {
    val hasRasterStyle: Boolean
        get() = dropShadowEnabled || strokeEnabled || effect3dDepth > 0.02f ||
            kotlin.math.abs(perspectiveX) > 0.5f || kotlin.math.abs(perspectiveY) > 0.5f ||
            flipHorizontal || flipVertical
}

data class CropRect(
    val left: Float = 0f,    // normalized 0..1
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isFull: Boolean get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f
}

enum class LightingEffectType(val id: String, val displayName: String) {
    RADIAL_GLOW("radial_glow", "Electric Aura"),
    TOP_SPOTLIGHT("top_spotlight", "Top Spotlight"),
    VIGNETTE("vignette", "Dark Vignette"),
    DUO_RIM("duo_rim", "Neon Rim Light"),
    FRAME_BORDER("frame_border", "Studio Frame");

    companion object {
        fun fromId(id: String): LightingEffectType =
            entries.firstOrNull { it.id == id } ?: RADIAL_GLOW
    }
}

enum class BackgroundType(val id: String) {
    TRANSPARENT("transparent"),
    SOLID("solid"),
    GRADIENT("gradient"),
    TEXTURE("texture"),
    IMAGE("image");

    companion object {
        fun fromId(id: String): BackgroundType =
            entries.firstOrNull { it.id == id } ?: GRADIENT
    }
}

enum class CanvasTexturePreset(val id: String, val displayName: String) {
    NONE("none", "Smooth"),
    CYBER_GRID("cyber_grid", "Cyber Grid"),
    HALFTONE_DOTS("halftone_dots", "Halftone Matrix"),
    DARK_NOISE("dark_noise", "Obsidian Grain"),
    DIAGONAL_MESH("diagonal_mesh", "Carbon Weave"),
    STARFIELD_DUST("starfield_dust", "Cosmic Dust");

    companion object {
        fun fromId(id: String): CanvasTexturePreset =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class CanvasBackground(
    val type: BackgroundType = BackgroundType.GRADIENT,
    val primaryColorHex: Long = 0xFF0C0A14,
    val secondaryColorHex: Long = 0xFF2B1055,
    val gradientAngleDeg: Float = 135f,
    val texturePreset: CanvasTexturePreset = CanvasTexturePreset.NONE,
    val imagePath: String? = null
)

sealed interface DesignLayer {
    val id: String
    val name: String
    val xFraction: Float      // 0f..1f center position relative to canvas width
    val yFraction: Float      // 0f..1f center position relative to canvas height
    val scale: Float          // 0.1f..4.0f
    val rotationDeg: Float    // -360f..360f
    val opacity: Float        // 0f..1f
    val isVisible: Boolean
    val isLocked: Boolean
    val blendMode: LayerBlendMode

    data class ImageLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String,
        val filePath: String,
        val originalFilePath: String? = null,
        val maskPath: String? = null,
        val isSticker: Boolean = false,
        val widthFraction: Float = 0.65f,
        override val xFraction: Float = 0.5f,
        override val yFraction: Float = 0.5f,
        override val scale: Float = 1f,
        override val rotationDeg: Float = 0f,
        override val opacity: Float = 1f,
        override val isVisible: Boolean = true,
        override val isLocked: Boolean = false,
        override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
        val adjustments: ColorAdjustments = ColorAdjustments(),
        val styleEffects: LayerStyleEffects = LayerStyleEffects(),
        val edgeFeatherPx: Float = 0f,
        val cropRect: CropRect = CropRect()
    ) : DesignLayer

    data class TextLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String = "Typography",
        val text: String,
        val fontId: String = "space_grotesk",
        val fontSizeSp: Float = 38f,
        val colorHex: Long = 0xFFF5F3FF,
        val useGradient: Boolean = false,
        val gradientEndColorHex: Long = 0xFFA855F7,
        val shadowEnabled: Boolean = true,
        val shadowColorHex: Long = 0xAA000000,
        val shadowRadius: Float = 10f,
        val outlineEnabled: Boolean = false,
        val outlineColorHex: Long = 0xFF8B5CF6,
        val outlineWidth: Float = 3f,
        val effect3dDepth: Float = 0f,
        val letterSpacing: Float = 0.5f,
        override val xFraction: Float = 0.5f,
        override val yFraction: Float = 0.8f,
        override val scale: Float = 1f,
        override val rotationDeg: Float = 0f,
        override val opacity: Float = 1f,
        override val isVisible: Boolean = true,
        override val isLocked: Boolean = false,
        override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL
    ) : DesignLayer

    data class EffectLayer(
        override val id: String = UUID.randomUUID().toString(),
        override val name: String,
        val effectType: LightingEffectType,
        val colorHex: Long = 0xFF8B5CF6,
        val intensity: Float = 0.55f,
        override val xFraction: Float = 0.5f,
        override val yFraction: Float = 0.5f,
        override val scale: Float = 1f,
        override val rotationDeg: Float = 0f,
        override val opacity: Float = 0.7f,
        override val isVisible: Boolean = true,
        override val isLocked: Boolean = false,
        override val blendMode: LayerBlendMode = LayerBlendMode.SCREEN
    ) : DesignLayer
}

data class DesignDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Pin",
    val prompt: String = "",
    val canvasWidth: Int = 1000,
    val canvasHeight: Int = 1500,
    val background: CanvasBackground = CanvasBackground(),
    val layers: List<DesignLayer> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toJson(): String {
        val root = JSONObject()
        root.put("id", id)
        root.put("title", title)
        root.put("prompt", prompt)
        root.put("canvasWidth", canvasWidth)
        root.put("canvasHeight", canvasHeight)
        root.put("updatedAt", updatedAt)

        val bgJson = JSONObject().apply {
            put("type", background.type.id)
            put("primaryColorHex", background.primaryColorHex)
            put("secondaryColorHex", background.secondaryColorHex)
            put("gradientAngleDeg", background.gradientAngleDeg.toDouble())
            put("texturePreset", background.texturePreset.id)
            put("imagePath", background.imagePath ?: "")
        }
        root.put("background", bgJson)

        val layersArr = JSONArray()
        layers.forEach { layer ->
            val obj = JSONObject()
            obj.put("id", layer.id)
            obj.put("name", layer.name)
            obj.put("xFraction", layer.xFraction.toDouble())
            obj.put("yFraction", layer.yFraction.toDouble())
            obj.put("scale", layer.scale.toDouble())
            obj.put("rotationDeg", layer.rotationDeg.toDouble())
            obj.put("opacity", layer.opacity.toDouble())
            obj.put("isVisible", layer.isVisible)
            obj.put("isLocked", layer.isLocked)
            obj.put("blendMode", layer.blendMode.id)

            when (layer) {
                is DesignLayer.ImageLayer -> {
                    obj.put("kind", "image")
                    obj.put("filePath", layer.filePath)
                    obj.put("originalFilePath", layer.originalFilePath ?: "")
                    obj.put("maskPath", layer.maskPath ?: "")
                    obj.put("isSticker", layer.isSticker)
                    obj.put("widthFraction", layer.widthFraction.toDouble())
                    obj.put("edgeFeatherPx", layer.edgeFeatherPx.toDouble())
                    obj.put("brightness", layer.adjustments.brightness.toDouble())
                    obj.put("contrast", layer.adjustments.contrast.toDouble())
                    obj.put("saturation", layer.adjustments.saturation.toDouble())
                    obj.put("warmth", layer.adjustments.warmth.toDouble())
                    obj.put("exposure", layer.adjustments.exposure.toDouble())
                    obj.put("gamma", layer.adjustments.gamma.toDouble())
                    obj.put("hslHueShift", layer.adjustments.hslHueShift.toDouble())
                    obj.put("hslSaturation", layer.adjustments.hslSaturation.toDouble())
                    obj.put("hslLightness", layer.adjustments.hslLightness.toDouble())
                    obj.put("cbRed", layer.adjustments.colorBalanceRed.toDouble())
                    obj.put("cbGreen", layer.adjustments.colorBalanceGreen.toDouble())
                    obj.put("cbBlue", layer.adjustments.colorBalanceBlue.toDouble())
                    obj.put("curvesShadow", layer.adjustments.curvesShadow.toDouble())
                    obj.put("curvesMidtone", layer.adjustments.curvesMidtone.toDouble())
                    obj.put("curvesHighlight", layer.adjustments.curvesHighlight.toDouble())
                    obj.put("blurRadius", layer.adjustments.blurRadius.toDouble())
                    obj.put("sharpenAmount", layer.adjustments.sharpenAmount.toDouble())
                    obj.put("glowIntensity", layer.adjustments.glowIntensity.toDouble())
                    obj.put("bloomIntensity", layer.adjustments.bloomIntensity.toDouble())
                    obj.put("vignetteIntensity", layer.adjustments.vignetteIntensity.toDouble())
                    obj.put("grainIntensity", layer.adjustments.grainIntensity.toDouble())
                    obj.put("filterPreset", layer.adjustments.filterPreset.id)
                    obj.put("dropShadowEnabled", layer.styleEffects.dropShadowEnabled)
                    obj.put("dropShadowRadius", layer.styleEffects.dropShadowRadius.toDouble())
                    obj.put("dropShadowColorHex", layer.styleEffects.dropShadowColorHex)
                    obj.put("dropShadowOffsetX", layer.styleEffects.dropShadowOffsetX.toDouble())
                    obj.put("dropShadowOffsetY", layer.styleEffects.dropShadowOffsetY.toDouble())
                    obj.put("strokeEnabled", layer.styleEffects.strokeEnabled)
                    obj.put("strokeWidth", layer.styleEffects.strokeWidth.toDouble())
                    obj.put("strokeColorHex", layer.styleEffects.strokeColorHex)
                    obj.put("effect3dDepth", layer.styleEffects.effect3dDepth.toDouble())
                    obj.put("perspectiveX", layer.styleEffects.perspectiveX.toDouble())
                    obj.put("perspectiveY", layer.styleEffects.perspectiveY.toDouble())
                    obj.put("flipHorizontal", layer.styleEffects.flipHorizontal)
                    obj.put("flipVertical", layer.styleEffects.flipVertical)
                    obj.put("cropLeft", layer.cropRect.left.toDouble())
                    obj.put("cropTop", layer.cropRect.top.toDouble())
                    obj.put("cropRight", layer.cropRect.right.toDouble())
                    obj.put("cropBottom", layer.cropRect.bottom.toDouble())
                }
                is DesignLayer.TextLayer -> {
                    obj.put("kind", "text")
                    obj.put("text", layer.text)
                    obj.put("fontId", layer.fontId)
                    obj.put("fontSizeSp", layer.fontSizeSp.toDouble())
                    obj.put("colorHex", layer.colorHex)
                    obj.put("useGradient", layer.useGradient)
                    obj.put("gradientEndColorHex", layer.gradientEndColorHex)
                    obj.put("shadowEnabled", layer.shadowEnabled)
                    obj.put("shadowColorHex", layer.shadowColorHex)
                    obj.put("shadowRadius", layer.shadowRadius.toDouble())
                    obj.put("outlineEnabled", layer.outlineEnabled)
                    obj.put("outlineColorHex", layer.outlineColorHex)
                    obj.put("outlineWidth", layer.outlineWidth.toDouble())
                    obj.put("effect3dDepth", layer.effect3dDepth.toDouble())
                    obj.put("letterSpacing", layer.letterSpacing.toDouble())
                }
                is DesignLayer.EffectLayer -> {
                    obj.put("kind", "effect")
                    obj.put("effectType", layer.effectType.id)
                    obj.put("colorHex", layer.colorHex)
                    obj.put("intensity", layer.intensity.toDouble())
                }
            }
            layersArr.put(obj)
        }
        root.put("layers", layersArr)
        return root.toString()
    }

    companion object {
        fun fromJson(json: String): DesignDocument {
            val root = JSONObject(json)
            val bgObj = root.optJSONObject("background")
            val bg = if (bgObj != null) {
                CanvasBackground(
                    type = BackgroundType.fromId(bgObj.optString("type", "gradient")),
                    primaryColorHex = bgObj.optLong("primaryColorHex", 0xFF0C0A14),
                    secondaryColorHex = bgObj.optLong("secondaryColorHex", 0xFF2B1055),
                    gradientAngleDeg = bgObj.optDouble("gradientAngleDeg", 135.0).toFloat(),
                    texturePreset = CanvasTexturePreset.fromId(bgObj.optString("texturePreset", "none")),
                    imagePath = bgObj.optString("imagePath").takeIf { it.isNotBlank() }
                )
            } else {
                CanvasBackground()
            }

            val layers = mutableListOf<DesignLayer>()
            val arr = root.optJSONArray("layers") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val kind = obj.optString("kind")
                val id = obj.optString("id", UUID.randomUUID().toString())
                val name = obj.optString("name", "Layer")
                val x = obj.optDouble("xFraction", 0.5).toFloat()
                val y = obj.optDouble("yFraction", 0.5).toFloat()
                val scale = obj.optDouble("scale", 1.0).toFloat()
                val rot = obj.optDouble("rotationDeg", 0.0).toFloat()
                val opacity = obj.optDouble("opacity", 1.0).toFloat()
                val visible = obj.optBoolean("isVisible", true)
                val locked = obj.optBoolean("isLocked", false)
                val blendMode = LayerBlendMode.fromId(obj.optString("blendMode", "normal"))

                when (kind) {
                    "image" -> layers += DesignLayer.ImageLayer(
                        id = id,
                        name = name,
                        filePath = obj.optString("filePath"),
                        originalFilePath = obj.optString("originalFilePath").takeIf { it.isNotBlank() },
                        maskPath = obj.optString("maskPath").takeIf { it.isNotBlank() },
                        isSticker = obj.optBoolean("isSticker", false),
                        widthFraction = obj.optDouble("widthFraction", 0.65).toFloat(),
                        xFraction = x,
                        yFraction = y,
                        scale = scale,
                        rotationDeg = rot,
                        opacity = opacity,
                        isVisible = visible,
                        isLocked = locked,
                        blendMode = blendMode,
                        edgeFeatherPx = obj.optDouble("edgeFeatherPx", 0.0).toFloat(),
                        adjustments = ColorAdjustments(
                            brightness = obj.optDouble("brightness", 0.0).toFloat(),
                            contrast = obj.optDouble("contrast", 1.0).toFloat(),
                            saturation = obj.optDouble("saturation", 1.0).toFloat(),
                            warmth = obj.optDouble("warmth", 0.0).toFloat(),
                            exposure = obj.optDouble("exposure", 0.0).toFloat(),
                            gamma = obj.optDouble("gamma", 1.0).toFloat(),
                            hslHueShift = obj.optDouble("hslHueShift", 0.0).toFloat(),
                            hslSaturation = obj.optDouble("hslSaturation", 0.0).toFloat(),
                            hslLightness = obj.optDouble("hslLightness", 0.0).toFloat(),
                            colorBalanceRed = obj.optDouble("cbRed", 0.0).toFloat(),
                            colorBalanceGreen = obj.optDouble("cbGreen", 0.0).toFloat(),
                            colorBalanceBlue = obj.optDouble("cbBlue", 0.0).toFloat(),
                            curvesShadow = obj.optDouble("curvesShadow", 0.0).toFloat(),
                            curvesMidtone = obj.optDouble("curvesMidtone", 0.0).toFloat(),
                            curvesHighlight = obj.optDouble("curvesHighlight", 0.0).toFloat(),
                            blurRadius = obj.optDouble("blurRadius", 0.0).toFloat(),
                            sharpenAmount = obj.optDouble("sharpenAmount", 0.0).toFloat(),
                            glowIntensity = obj.optDouble("glowIntensity", 0.0).toFloat(),
                            bloomIntensity = obj.optDouble("bloomIntensity", 0.0).toFloat(),
                            vignetteIntensity = obj.optDouble("vignetteIntensity", 0.0).toFloat(),
                            grainIntensity = obj.optDouble("grainIntensity", 0.0).toFloat(),
                            filterPreset = StudioFilterPreset.fromId(obj.optString("filterPreset", "none"))
                        ),
                        styleEffects = LayerStyleEffects(
                            dropShadowEnabled = obj.optBoolean("dropShadowEnabled", false),
                            dropShadowRadius = obj.optDouble("dropShadowRadius", 14.0).toFloat(),
                            dropShadowColorHex = obj.optLong("dropShadowColorHex", 0xBB000000L),
                            dropShadowOffsetX = obj.optDouble("dropShadowOffsetX", 6.0).toFloat(),
                            dropShadowOffsetY = obj.optDouble("dropShadowOffsetY", 10.0).toFloat(),
                            strokeEnabled = obj.optBoolean("strokeEnabled", false),
                            strokeWidth = obj.optDouble("strokeWidth", 6.0).toFloat(),
                            strokeColorHex = obj.optLong("strokeColorHex", 0xFF8B5CF6L),
                            effect3dDepth = obj.optDouble("effect3dDepth", 0.0).toFloat(),
                            perspectiveX = obj.optDouble("perspectiveX", 0.0).toFloat(),
                            perspectiveY = obj.optDouble("perspectiveY", 0.0).toFloat(),
                            flipHorizontal = obj.optBoolean("flipHorizontal", false),
                            flipVertical = obj.optBoolean("flipVertical", false)
                        ),
                        cropRect = CropRect(
                            left = obj.optDouble("cropLeft", 0.0).toFloat(),
                            top = obj.optDouble("cropTop", 0.0).toFloat(),
                            right = obj.optDouble("cropRight", 1.0).toFloat(),
                            bottom = obj.optDouble("cropBottom", 1.0).toFloat()
                        )
                    )
                    "text" -> layers += DesignLayer.TextLayer(
                        id = id,
                        name = name,
                        text = obj.optString("text", "PinArt"),
                        fontId = obj.optString("fontId", "space_grotesk"),
                        fontSizeSp = obj.optDouble("fontSizeSp", 38.0).toFloat(),
                        colorHex = obj.optLong("colorHex", 0xFFF5F3FF),
                        useGradient = obj.optBoolean("useGradient", false),
                        gradientEndColorHex = obj.optLong("gradientEndColorHex", 0xFFA855F7),
                        shadowEnabled = obj.optBoolean("shadowEnabled", true),
                        shadowColorHex = obj.optLong("shadowColorHex", 0xAA000000),
                        shadowRadius = obj.optDouble("shadowRadius", 10.0).toFloat(),
                        outlineEnabled = obj.optBoolean("outlineEnabled", false),
                        outlineColorHex = obj.optLong("outlineColorHex", 0xFF8B5CF6),
                        outlineWidth = obj.optDouble("outlineWidth", 3.0).toFloat(),
                        effect3dDepth = obj.optDouble("effect3dDepth", 0.0).toFloat(),
                        letterSpacing = obj.optDouble("letterSpacing", 0.5).toFloat(),
                        xFraction = x,
                        yFraction = y,
                        scale = scale,
                        rotationDeg = rot,
                        opacity = opacity,
                        isVisible = visible,
                        isLocked = locked,
                        blendMode = blendMode
                    )
                    "effect" -> layers += DesignLayer.EffectLayer(
                        id = id,
                        name = name,
                        effectType = LightingEffectType.fromId(obj.optString("effectType", "radial_glow")),
                        colorHex = obj.optLong("colorHex", 0xFF8B5CF6),
                        intensity = obj.optDouble("intensity", 0.55).toFloat(),
                        xFraction = x,
                        yFraction = y,
                        scale = scale,
                        rotationDeg = rot,
                        opacity = opacity,
                        isVisible = visible,
                        isLocked = locked,
                        blendMode = blendMode
                    )
                }
            }

            return DesignDocument(
                id = root.optString("id", UUID.randomUUID().toString()),
                title = root.optString("title", "Untitled Pin"),
                prompt = root.optString("prompt", ""),
                canvasWidth = root.optInt("canvasWidth", 1000),
                canvasHeight = root.optInt("canvasHeight", 1500),
                background = bg,
                layers = layers,
                updatedAt = root.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }
}
