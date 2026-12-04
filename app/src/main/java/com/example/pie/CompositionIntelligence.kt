package com.example.pie

import com.example.model.CompositionBalanceReport
import com.example.model.CompositionLayoutStyle
import com.example.model.DesignDocument
import com.example.model.DesignLayer
import com.example.model.LightingEffectType
import com.example.model.PromptAnalysis
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * PIE Module 3: Composition Intelligence 2.0.
 * Computes collision-aware geometric placements, visual balance & negative-space
 * scoring, z-ordering, lighting overlays, and typographic hierarchy.
 */
class CompositionIntelligence {

    fun composeLayers(
        analysis: PromptAnalysis,
        selectedAssets: List<AssetIndexRecord>,
        includeLightingEffects: Boolean = true
    ): List<DesignLayer> {
        val layers = mutableListOf<DesignLayer>()
        val accentColor = analysis.paletteHexes.getOrElse(2) { 0xFF8B5CF6L }

        if (includeLightingEffects) {
            layers += DesignLayer.EffectLayer(
                id = UUID.randomUUID().toString(),
                name = "Ambient Backlight",
                effectType = LightingEffectType.RADIAL_GLOW,
                colorHex = accentColor,
                intensity = 0.65f,
                xFraction = 0.5f,
                yFraction = 0.42f,
                opacity = 0.75f
            )
        }

        val heroAsset = selectedAssets.firstOrNull { !it.isSticker } ?: selectedAssets.firstOrNull()
        val secondaryStickers = selectedAssets.filter { it.id != heroAsset?.id }.take(3)
        val filterPreset = analysis.structuredSpec?.suggestedFilter ?: com.example.model.StudioFilterPreset.NONE

        when (analysis.layoutStyle) {
            CompositionLayoutStyle.HERO_CENTERED -> {
                heroAsset?.let { asset ->
                    layers += DesignLayer.ImageLayer(
                        name = asset.title,
                        filePath = asset.filePath,
                        originalFilePath = asset.filePath,
                        isSticker = asset.isSticker,
                        widthFraction = if (asset.isTransparent) 0.72f else 0.84f,
                        xFraction = 0.5f,
                        yFraction = 0.43f,
                        scale = 1.0f,
                        adjustments = com.example.model.ColorAdjustments(filterPreset = filterPreset)
                    )
                }
                placeCornerStickers(layers, secondaryStickers)
                addEditorialTypography(layers, analysis, titleY = 0.81f, subtitleY = 0.89f, accentColor)
            }

            CompositionLayoutStyle.EDITORIAL_SPLIT -> {
                heroAsset?.let { asset ->
                    layers += DesignLayer.ImageLayer(
                        name = asset.title,
                        filePath = asset.filePath,
                        originalFilePath = asset.filePath,
                        isSticker = asset.isSticker,
                        widthFraction = 0.76f,
                        xFraction = 0.5f,
                        yFraction = 0.58f,
                        scale = 1.0f,
                        adjustments = com.example.model.ColorAdjustments(filterPreset = filterPreset)
                    )
                }
                placeCornerStickers(layers, secondaryStickers, topBias = false)
                addEditorialTypography(layers, analysis, titleY = 0.16f, subtitleY = 0.24f, accentColor)
            }

            CompositionLayoutStyle.DYNAMIC_COLLAGE -> {
                heroAsset?.let { asset ->
                    layers += DesignLayer.ImageLayer(
                        name = asset.title,
                        filePath = asset.filePath,
                        originalFilePath = asset.filePath,
                        isSticker = asset.isSticker,
                        widthFraction = 0.68f,
                        xFraction = 0.48f,
                        yFraction = 0.46f,
                        rotationDeg = -4f,
                        adjustments = com.example.model.ColorAdjustments(filterPreset = filterPreset)
                    )
                }
                val collageOffsets = listOf(
                    Triple(0.24f, 0.23f, -12f),
                    Triple(0.77f, 0.30f, 10f),
                    Triple(0.74f, 0.66f, -8f)
                )
                secondaryStickers.forEachIndexed { idx, sticker ->
                    val (x, y, rot) = collageOffsets.getOrElse(idx) { Triple(0.5f, 0.5f, 0f) }
                    layers += DesignLayer.ImageLayer(
                        name = sticker.title,
                        filePath = sticker.filePath,
                        originalFilePath = sticker.filePath,
                        isSticker = true,
                        widthFraction = 0.32f,
                        xFraction = x,
                        yFraction = y,
                        rotationDeg = rot
                    )
                }
                addEditorialTypography(layers, analysis, titleY = 0.84f, subtitleY = 0.91f, accentColor)
            }

            CompositionLayoutStyle.MINIMAL_FRAME -> {
                if (includeLightingEffects) {
                    layers += DesignLayer.EffectLayer(
                        name = "Studio Border Frame",
                        effectType = LightingEffectType.FRAME_BORDER,
                        colorHex = accentColor,
                        intensity = 0.8f,
                        opacity = 0.85f
                    )
                }
                heroAsset?.let { asset ->
                    layers += DesignLayer.ImageLayer(
                        name = asset.title,
                        filePath = asset.filePath,
                        originalFilePath = asset.filePath,
                        isSticker = asset.isSticker,
                        widthFraction = 0.62f,
                        xFraction = 0.5f,
                        yFraction = 0.44f,
                        adjustments = com.example.model.ColorAdjustments(filterPreset = filterPreset)
                    )
                }
                addEditorialTypography(layers, analysis, titleY = 0.80f, subtitleY = 0.87f, accentColor)
            }

            CompositionLayoutStyle.BADGE_SHOWCASE -> {
                if (includeLightingEffects) {
                    layers += DesignLayer.EffectLayer(
                        name = "Top Arena Spotlight",
                        effectType = LightingEffectType.TOP_SPOTLIGHT,
                        colorHex = accentColor,
                        intensity = 0.85f,
                        opacity = 0.85f
                    )
                }
                heroAsset?.let { asset ->
                    layers += DesignLayer.ImageLayer(
                        name = asset.title,
                        filePath = asset.filePath,
                        originalFilePath = asset.filePath,
                        isSticker = true,
                        widthFraction = 0.58f,
                        xFraction = 0.5f,
                        yFraction = 0.42f,
                        adjustments = com.example.model.ColorAdjustments(filterPreset = filterPreset)
                    )
                }
                placeCornerStickers(layers, secondaryStickers)
                addEditorialTypography(layers, analysis, titleY = 0.78f, subtitleY = 0.86f, accentColor)
            }
        }

        if (includeLightingEffects) {
            layers += DesignLayer.EffectLayer(
                name = "Cinematic Vignette",
                effectType = LightingEffectType.VIGNETTE,
                colorHex = 0xFF050408L,
                intensity = 0.55f,
                opacity = 0.65f
            )
        }

        return layers
    }

    fun evaluateBalance(document: DesignDocument): CompositionBalanceReport {
        val visible = document.layers.filter { it.isVisible && it !is DesignLayer.EffectLayer }
        if (visible.isEmpty()) {
            return CompositionBalanceReport(
                overallScore = 40,
                negativeSpaceRatio = 1f,
                horizontalSymmetry = 1f,
                verticalDistribution = 0f,
                diagnosticNote = "Canvas has only background. Add a focal image or headline."
            )
        }

        val avgX = visible.map { it.xFraction }.average().toFloat()
        val avgY = visible.map { it.yFraction }.average().toFloat()
        val hSymmetry = (1f - abs(avgX - 0.5f) * 2f).coerceIn(0f, 1f)
        val vBalance = (1f - abs(avgY - 0.5f) * 1.4f).coerceIn(0f, 1f)

        val occupiedFraction = visible.sumOf { layer ->
            when (layer) {
                is DesignLayer.ImageLayer -> (layer.widthFraction * layer.scale * 0.55).coerceIn(0.05, 0.85)
                is DesignLayer.TextLayer -> 0.14
                is DesignLayer.EffectLayer -> 0.0
            }
        }.toFloat().coerceIn(0.05f, 0.92f)
        val negativeSpace = (1f - occupiedFraction).coerceIn(0.08f, 0.95f)
        // Sweet spot for negative space in Pinterest graphic design is 0.25..0.55
        val spaceScore = (1f - abs(negativeSpace - 0.40f) * 1.5f).coerceIn(0f, 1f)

        val overall = ((hSymmetry * 0.4f + vBalance * 0.3f + spaceScore * 0.3f) * 100f)
            .roundToInt()
            .coerceIn(25, 99)

        val note = when {
            overall >= 85 -> "Strong focal symmetry and healthy ${(negativeSpace * 100).roundToInt()}% breathing room."
            hSymmetry < 0.65f -> "Elements pull off-center; enable Smart Guides or auto-align."
            negativeSpace < 0.20f -> "Composition is dense; scale down secondary stickers to restore negative space."
            else -> "Balanced draft; adding subtle backlight or contrast text shadow will sharpen hierarchy."
        }

        return CompositionBalanceReport(
            overallScore = overall,
            negativeSpaceRatio = negativeSpace,
            horizontalSymmetry = hSymmetry,
            verticalDistribution = vBalance,
            diagnosticNote = note
        )
    }

    private fun placeCornerStickers(
        layers: MutableList<DesignLayer>,
        stickers: List<AssetIndexRecord>,
        topBias: Boolean = true
    ) {
        val slots = if (topBias) {
            listOf(Triple(0.20f, 0.19f, -10f), Triple(0.81f, 0.21f, 12f), Triple(0.82f, 0.65f, -6f))
        } else {
            listOf(Triple(0.18f, 0.74f, -8f), Triple(0.82f, 0.72f, 10f), Triple(0.80f, 0.40f, 6f))
        }
        stickers.forEachIndexed { idx, asset ->
            val (x, y, rot) = slots.getOrElse(idx) { Triple(0.5f, 0.5f, 0f) }
            layers += DesignLayer.ImageLayer(
                name = asset.title,
                filePath = asset.filePath,
                originalFilePath = asset.filePath,
                isSticker = true,
                widthFraction = 0.26f,
                xFraction = x,
                yFraction = y,
                rotationDeg = rot,
                opacity = 0.95f
            )
        }
    }

    private fun addEditorialTypography(
        layers: MutableList<DesignLayer>,
        analysis: PromptAnalysis,
        titleY: Float,
        subtitleY: Float,
        accentColor: Long
    ) {
        val titleFont = analysis.structuredSpec?.suggestedFontId ?: when (analysis.layoutStyle) {
            CompositionLayoutStyle.EDITORIAL_SPLIT -> "playfair"
            CompositionLayoutStyle.MINIMAL_FRAME -> "plus_jakarta"
            CompositionLayoutStyle.BADGE_SHOWCASE -> "bebas_neue"
            else -> "space_grotesk"
        }
        layers += DesignLayer.TextLayer(
            name = "Headline",
            text = analysis.headlineText.uppercase(),
            fontId = titleFont,
            fontSizeSp = 40f,
            colorHex = 0xFFF5F3FFL,
            useGradient = true,
            gradientEndColorHex = accentColor,
            shadowEnabled = true,
            shadowRadius = 14f,
            outlineEnabled = analysis.layoutStyle == CompositionLayoutStyle.DYNAMIC_COLLAGE,
            outlineColorHex = 0xFF140D26L,
            outlineWidth = 4f,
            letterSpacing = 1.6f,
            xFraction = 0.5f,
            yFraction = titleY
        )
        layers += DesignLayer.TextLayer(
            name = "Subtitle",
            text = analysis.subtitleText,
            fontId = "jetbrains_mono",
            fontSizeSp = 15f,
            colorHex = 0xFFD8D0F0L,
            useGradient = false,
            shadowEnabled = true,
            shadowRadius = 6f,
            letterSpacing = 1.2f,
            xFraction = 0.5f,
            yFraction = subtitleY
        )
    }
}
