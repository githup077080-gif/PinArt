package com.example.pie

import com.example.model.AssetCategory
import com.example.model.BackgroundType
import com.example.model.CanvasBackground
import com.example.model.CanvasTexturePreset
import com.example.model.CompositionLayoutStyle
import com.example.model.CompositionVariant
import com.example.model.DesignDocument
import com.example.model.DesignFixAction
import com.example.model.DesignFixSuggestion
import com.example.model.DesignLayer
import com.example.model.DesignTemplatePreset
import com.example.model.LightingEffectType
import com.example.model.PieEngineSettings
import com.example.model.PromptAnalysis
import com.example.model.StudioFilterPreset
import java.util.UUID

/**
 * PIE Module 4: Design Intelligence 2.0.
 * Synthesizes complete DesignDocuments, multi-variant layout candidates,
 * diagnostic visual improvement fixes, and editable project templates.
 */
class DesignIntelligence(
    private val assetIntelligence: AssetIntelligence,
    private val compositionIntelligence: CompositionIntelligence
) {

    fun generateDesignDocument(
        analysis: PromptAnalysis,
        availableAssets: List<AssetIndexRecord>,
        settings: PieEngineSettings = PieEngineSettings()
    ): DesignDocument {
        val rankedAssets = assetIntelligence.rankAssetsForPrompt(availableAssets, analysis)
            .take(4)

        return buildDocumentForStyle(analysis, rankedAssets, settings)
    }

    fun generateDesignVariants(
        analysis: PromptAnalysis,
        selectedAssets: List<AssetIndexRecord>,
        settings: PieEngineSettings = PieEngineSettings()
    ): List<CompositionVariant> {
        val candidateStyles = listOf(
            analysis.layoutStyle,
            CompositionLayoutStyle.HERO_CENTERED,
            CompositionLayoutStyle.EDITORIAL_SPLIT,
            CompositionLayoutStyle.DYNAMIC_COLLAGE,
            CompositionLayoutStyle.MINIMAL_FRAME
        ).distinct().take(4)

        return candidateStyles.mapIndexed { idx, style ->
            val variantAnalysis = analysis.copy(layoutStyle = style)
            val doc = buildDocumentForStyle(variantAnalysis, selectedAssets, settings)
            val balance = compositionIntelligence.evaluateBalance(doc)
            val rationale = when (style) {
                CompositionLayoutStyle.HERO_CENTERED -> "Strong central focal subject with studio glow and lower headline"
                CompositionLayoutStyle.EDITORIAL_SPLIT -> "Magazine header at top with balanced visual anchor below"
                CompositionLayoutStyle.DYNAMIC_COLLAGE -> "Angled hero graphic framed by multi-sticker diagonal accents"
                CompositionLayoutStyle.MINIMAL_FRAME -> "Spacious negative margins with crisp vector studio border"
                CompositionLayoutStyle.BADGE_SHOWCASE -> "Top arena spotlight tuned for crests, badges, and cutouts"
            }
            CompositionVariant(
                id = "var_${idx}_${style.id}",
                style = style,
                label = style.displayName,
                rationale = rationale,
                balanceReport = balance,
                document = doc
            )
        }.sortedByDescending { it.balanceReport.overallScore }
    }

    fun suggestVisualImprovements(document: DesignDocument): List<DesignFixSuggestion> {
        val suggestions = mutableListOf<DesignFixSuggestion>()
        val hasBacklight = document.layers.any {
            it is DesignLayer.EffectLayer && it.effectType == LightingEffectType.RADIAL_GLOW
        }
        val hasVignette = document.layers.any {
            it is DesignLayer.EffectLayer && it.effectType == LightingEffectType.VIGNETTE
        }
        val textLayers = document.layers.filterIsInstance<DesignLayer.TextLayer>()
        if (textLayers.any { !it.shadowEnabled || !it.outlineEnabled }) {
            suggestions += DesignFixSuggestion(
                id = "fix_text_contrast",
                title = "Boost Headline Pop",
                description = "Enable rich drop shadow and violet gradient contrast on typography.",
                actionType = DesignFixAction.ENHANCE_TEXT_CONTRAST
            )
        }
        if (!hasBacklight) {
            suggestions += DesignFixSuggestion(
                id = "fix_backlight",
                title = "Add Electric Backlight",
                description = "Place a radial purple studio aura behind foreground subjects.",
                actionType = DesignFixAction.ADD_AMBIENT_BACKLIGHT
            )
        }
        if (!hasVignette) {
            suggestions += DesignFixSuggestion(
                id = "fix_vignette",
                title = "Add Cinematic Vignette",
                description = "Darken outer edges to pull eye focus toward center layers.",
                actionType = DesignFixAction.ADD_CINEMATIC_VIGNETTE
            )
        }
        val imageLayers = document.layers.filterIsInstance<DesignLayer.ImageLayer>()
        if (imageLayers.any { it.adjustments.filterPreset == StudioFilterPreset.NONE }) {
            suggestions += DesignFixSuggestion(
                id = "fix_filter",
                title = "Apply Cinematic Grade",
                description = "Apply subtle contrast and color grading to raw image layers.",
                actionType = DesignFixAction.APPLY_RECOMMENDED_FILTER
            )
        }
        val balance = compositionIntelligence.evaluateBalance(document)
        if (balance.horizontalSymmetry < 0.72f) {
            suggestions += DesignFixSuggestion(
                id = "fix_align",
                title = "Center Align Focal Layers",
                description = "Snap horizontal drift back to balanced center axis.",
                actionType = DesignFixAction.AUTO_ALIGN_CENTER
            )
        }
        return suggestions
    }

    fun applyDesignFix(document: DesignDocument, action: DesignFixAction): DesignDocument {
        return when (action) {
            DesignFixAction.ENHANCE_TEXT_CONTRAST -> document.copy(
                layers = document.layers.map { layer ->
                    if (layer is DesignLayer.TextLayer) {
                        layer.copy(
                            shadowEnabled = true,
                            shadowRadius = 14f,
                            useGradient = true,
                            gradientEndColorHex = 0xFFA855F7L
                        )
                    } else layer
                }
            )
            DesignFixAction.ADD_AMBIENT_BACKLIGHT -> {
                val glow = DesignLayer.EffectLayer(
                    name = "Electric Backlight",
                    effectType = LightingEffectType.RADIAL_GLOW,
                    colorHex = 0xFF8B5CF6L,
                    intensity = 0.7f,
                    yFraction = 0.44f
                )
                document.copy(layers = listOf(glow) + document.layers)
            }
            DesignFixAction.ADD_CINEMATIC_VIGNETTE -> {
                val vig = DesignLayer.EffectLayer(
                    name = "Cinematic Vignette",
                    effectType = LightingEffectType.VIGNETTE,
                    colorHex = 0xFF050408L,
                    intensity = 0.6f
                )
                document.copy(layers = document.layers + vig)
            }
            DesignFixAction.APPLY_RECOMMENDED_FILTER -> document.copy(
                layers = document.layers.map { layer ->
                    if (layer is DesignLayer.ImageLayer && layer.adjustments.filterPreset == StudioFilterPreset.NONE) {
                        layer.copy(adjustments = layer.adjustments.copy(filterPreset = StudioFilterPreset.CINEMATIC))
                    } else layer
                }
            )
            DesignFixAction.AUTO_ALIGN_CENTER -> document.copy(
                layers = document.layers.map { layer ->
                    when (layer) {
                        is DesignLayer.ImageLayer -> if (!layer.isSticker) layer.copy(xFraction = 0.5f) else layer
                        is DesignLayer.TextLayer -> layer.copy(xFraction = 0.5f)
                        is DesignLayer.EffectLayer -> layer
                    }
                }
            )
            DesignFixAction.ADD_STUDIO_FRAME -> {
                val frame = DesignLayer.EffectLayer(
                    name = "Studio Border Frame",
                    effectType = LightingEffectType.FRAME_BORDER,
                    colorHex = 0xFFA855F7L,
                    intensity = 0.85f
                )
                document.copy(layers = document.layers + frame)
            }
        }
    }

    fun getTemplateCatalog(): List<DesignTemplatePreset> = listOf(
        DesignTemplatePreset(
            id = "tpl_pin_cyber",
            name = "Cyber Neon Pin 2:3",
            category = AssetCategory.GAMING,
            style = CompositionLayoutStyle.HERO_CENTERED,
            defaultPrompt = "Cyberpunk neon violet gaming poster 2:3",
            width = 1000,
            height = 1500
        ),
        DesignTemplatePreset(
            id = "tpl_pin_football",
            name = "Matchday Crest 2:3",
            category = AssetCategory.FOOTBALL_CLUBS_BADGES,
            style = CompositionLayoutStyle.BADGE_SHOWCASE,
            defaultPrompt = "Dramatic football club badge arena spotlight 2:3",
            width = 1000,
            height = 1500
        ),
        DesignTemplatePreset(
            id = "tpl_pin_anime",
            name = "Anime Sticker Collage",
            category = AssetCategory.ANIME_STICKERS,
            style = CompositionLayoutStyle.DYNAMIC_COLLAGE,
            defaultPrompt = "Vibrant anime character sticker collage 2:3",
            width = 1440,
            height = 2160
        ),
        DesignTemplatePreset(
            id = "tpl_land_dark",
            name = "Dark Fantasy Banner 16:9",
            category = AssetCategory.DARK_FANTASY,
            style = CompositionLayoutStyle.EDITORIAL_SPLIT,
            defaultPrompt = "Dark fantasy gothic cinematic banner 16:9",
            width = 1920,
            height = 1080
        )
    )

    private fun buildDocumentForStyle(
        analysis: PromptAnalysis,
        selectedAssets: List<AssetIndexRecord>,
        settings: PieEngineSettings
    ): DesignDocument {
        val primaryColor = analysis.paletteHexes.getOrElse(0) { 0xFF0A0812L }
        val secondaryColor = analysis.paletteHexes.getOrElse(1) { 0xFF2E1065L }
        val suggestedTexture = analysis.structuredSpec?.suggestedTexture ?: CanvasTexturePreset.NONE

        val background = if (analysis.rawPrompt.contains("transparent background", ignoreCase = true)) {
            CanvasBackground(type = BackgroundType.TRANSPARENT)
        } else {
            CanvasBackground(
                type = if (suggestedTexture != CanvasTexturePreset.NONE) BackgroundType.TEXTURE else BackgroundType.GRADIENT,
                primaryColorHex = primaryColor,
                secondaryColorHex = secondaryColor,
                gradientAngleDeg = 140f,
                texturePreset = suggestedTexture
            )
        }

        val layers = compositionIntelligence.composeLayers(
            analysis = analysis,
            selectedAssets = selectedAssets,
            includeLightingEffects = settings.autoLightingEffects
        )

        return DesignDocument(
            id = UUID.randomUUID().toString(),
            title = analysis.headlineText.ifBlank { "PIE Studio Design" },
            prompt = analysis.rawPrompt,
            canvasWidth = analysis.targetWidth,
            canvasHeight = analysis.targetHeight,
            background = background,
            layers = layers,
            updatedAt = System.currentTimeMillis()
        )
    }
}
