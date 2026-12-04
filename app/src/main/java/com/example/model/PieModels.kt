package com.example.model

enum class CompositionLayoutStyle(val id: String, val displayName: String) {
    HERO_CENTERED("hero_centered", "Centered Hero Poster"),
    EDITORIAL_SPLIT("editorial_split", "Editorial Typography"),
    DYNAMIC_COLLAGE("dynamic_collage", "Dynamic Multi-Layer"),
    MINIMAL_FRAME("minimal_frame", "Minimalist Framed"),
    BADGE_SHOWCASE("badge_showcase", "Crest & Badge Showcase");

    companion object {
        fun fromId(id: String): CompositionLayoutStyle =
            entries.firstOrNull { it.id == id } ?: HERO_CENTERED
    }
}

data class StructuredDesignSpec(
    val primarySubject: String,
    val secondaryElements: List<String>,
    val aestheticStyle: String,
    val colorHarmonyLabel: String,
    val suggestedFilter: StudioFilterPreset,
    val suggestedTexture: CanvasTexturePreset,
    val suggestedFontId: String
)

data class PromptAnalysis(
    val rawPrompt: String,
    val enhancedPrompt: String,
    val subjects: List<String>,
    val primaryCategory: AssetCategory,
    val styles: List<String>,
    val mood: String,
    val paletteHexes: List<Long>,
    val layoutStyle: CompositionLayoutStyle,
    val targetWidth: Int,
    val targetHeight: Int,
    val headlineText: String,
    val subtitleText: String,
    val preferTransparentAssets: Boolean,
    val structuredSpec: StructuredDesignSpec? = null,
    val missingDetailSuggestions: List<String> = emptyList()
)

data class CompositionBalanceReport(
    val overallScore: Int,           // 0..100
    val negativeSpaceRatio: Float,   // 0..1
    val horizontalSymmetry: Float,   // 0..1
    val verticalDistribution: Float, // 0..1
    val diagnosticNote: String
)

data class CompositionVariant(
    val id: String,
    val style: CompositionLayoutStyle,
    val label: String,
    val rationale: String,
    val balanceReport: CompositionBalanceReport,
    val document: DesignDocument
)

data class DesignFixSuggestion(
    val id: String,
    val title: String,
    val description: String,
    val actionType: DesignFixAction
)

enum class DesignFixAction {
    ENHANCE_TEXT_CONTRAST,
    ADD_AMBIENT_BACKLIGHT,
    ADD_CINEMATIC_VIGNETTE,
    APPLY_RECOMMENDED_FILTER,
    AUTO_ALIGN_CENTER,
    ADD_STUDIO_FRAME
}

data class DesignTemplatePreset(
    val id: String,
    val name: String,
    val category: AssetCategory,
    val style: CompositionLayoutStyle,
    val defaultPrompt: String,
    val width: Int,
    val height: Int
)

data class ImageAnalysisReport(
    val width: Int,
    val height: Int,
    val format: ImageFormat,
    val hasAlphaChannel: Boolean,
    val transparentPixelRatio: Float,
    val isGenuinelyTransparent: Boolean,
    val dominantColors: List<Long>,
    val averageLuminance: Float,
    val aspectRatioLabel: String,
    val estimatedMemoryBytes: Long,
    val perceptualDHash: String = ""
)

data class PieEngineSettings(
    val preferredLayoutStyle: CompositionLayoutStyle = CompositionLayoutStyle.HERO_CENTERED,
    val autoLightingEffects: Boolean = true,
    val strictTransparencyCheck: Boolean = true,
    val maxBitmapMemoryMb: Int = 64,
    val autoCategorizeDownloads: Boolean = true,
    val preferExternalAiWhenEnabled: Boolean = false
)

enum class SmartWorkflowStage(val stepIndex: Int, val label: String) {
    PROMPT_AND_BRIEF(1, "Brief & Intent"),
    ASSET_MATCHING(2, "Assets & Stickers"),
    COMPOSITION_VARIANTS(3, "Layout Variants"),
    STUDIO_READY(4, "Pro Editor");
}

data class WorkflowCheckpoint(
    val stage: SmartWorkflowStage,
    val summary: String,
    val documentSnapshot: DesignDocument? = null,
    val timestamp: Long = System.currentTimeMillis()
)

sealed interface WorkflowState {
    data object Idle : WorkflowState
    data class Running(val stepName: String, val progress: Float) : WorkflowState
    data class Completed(val summary: String, val document: DesignDocument) : WorkflowState
    data class Failed(val error: String) : WorkflowState
}
