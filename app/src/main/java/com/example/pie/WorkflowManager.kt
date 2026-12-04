package com.example.pie

import com.example.data.db.AssetEntity
import com.example.model.AiCapability
import com.example.model.AssetCategory
import com.example.model.CompositionVariant
import com.example.model.ImageFormat
import com.example.model.PieEngineSettings
import com.example.model.PromptAnalysis
import com.example.model.SmartWorkflowStage
import com.example.model.WorkflowCheckpoint
import com.example.model.WorkflowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * PIE Module 7: Workflow Intelligence 2.0.
 * Coordinates PromptIntelligence 2.0, AssetIntelligence 2.0, CompositionIntelligence 2.0,
 * DesignIntelligence 2.0, and optional ApiIntelligenceManager with staged checkpoints and rollback.
 */
class WorkflowManager(
    val promptIntelligence: PromptIntelligence,
    val assetIntelligence: AssetIntelligence,
    val imageIntelligence: ImageIntelligence,
    val compositionIntelligence: CompositionIntelligence,
    val designIntelligence: DesignIntelligence,
    val apiIntelligenceManager: ApiIntelligenceManager
) {
    private val _workflowState = MutableStateFlow<WorkflowState>(WorkflowState.Idle)
    val workflowState: StateFlow<WorkflowState> = _workflowState.asStateFlow()

    private val _checkpoints = MutableStateFlow<List<WorkflowCheckpoint>>(emptyList())
    val checkpoints: StateFlow<List<WorkflowCheckpoint>> = _checkpoints.asStateFlow()

    private val _currentStage = MutableStateFlow(SmartWorkflowStage.PROMPT_AND_BRIEF)
    val currentStage: StateFlow<SmartWorkflowStage> = _currentStage.asStateFlow()

    suspend fun analyzePromptAndMatchAssets(
        prompt: String,
        libraryAssets: List<AssetEntity>,
        defaultWidth: Int,
        defaultHeight: Int,
        settings: PieEngineSettings,
        useExternalPromptAi: Boolean
    ): Pair<PromptAnalysis, List<AssetIndexRecord>> = withContext(Dispatchers.Default) {
        var effectivePrompt = prompt.trim()
        if (useExternalPromptAi && apiIntelligenceManager.hasEnabledProviderFor(AiCapability.TEXT_GENERATION)) {
            val enhanced = apiIntelligenceManager.enhancePrompt(effectivePrompt)
            if (enhanced.success && !enhanced.textOutput.isNullOrBlank()) {
                effectivePrompt = "$effectivePrompt — ${enhanced.textOutput.take(180)}"
            }
        }
        val analysis = promptIntelligence.analyze(
            prompt = effectivePrompt,
            defaultWidth = defaultWidth,
            defaultHeight = defaultHeight,
            preferredLayout = if (effectivePrompt.isBlank()) settings.preferredLayoutStyle else null
        )
        val records = toIndexRecords(libraryAssets)
        val matched = assetIntelligence.rankAssetsForPrompt(records, analysis).take(12)
        recordCheckpoint(SmartWorkflowStage.ASSET_MATCHING, "Analyzed brief & matched ${matched.size} assets")
        analysis to matched
    }

    suspend fun buildLayoutVariants(
        analysis: PromptAnalysis,
        selectedAssets: List<AssetIndexRecord>,
        settings: PieEngineSettings
    ): List<CompositionVariant> = withContext(Dispatchers.Default) {
        val variants = designIntelligence.generateDesignVariants(
            analysis = analysis,
            selectedAssets = selectedAssets,
            settings = settings
        )
        recordCheckpoint(
            SmartWorkflowStage.COMPOSITION_VARIANTS,
            "Generated ${variants.size} layout variants",
            variants.firstOrNull()?.document
        )
        variants
    }

    suspend fun generateStudioDraftFromPrompt(
        prompt: String,
        libraryAssets: List<AssetEntity>,
        defaultWidth: Int,
        defaultHeight: Int,
        settings: PieEngineSettings,
        useExternalPromptAi: Boolean = settings.preferExternalAiWhenEnabled
    ): WorkflowState = withContext(Dispatchers.Default) {
        try {
            _workflowState.value = WorkflowState.Running("Analyzing prompt intent...", 0.2f)
            var effectivePrompt = prompt.trim()
            if (useExternalPromptAi && apiIntelligenceManager.hasEnabledProviderFor(AiCapability.TEXT_GENERATION)) {
                _workflowState.value = WorkflowState.Running("Enhancing prompt via configured AI...", 0.35f)
                val enhanced = apiIntelligenceManager.enhancePrompt(effectivePrompt)
                if (enhanced.success && !enhanced.textOutput.isNullOrBlank()) {
                    effectivePrompt = "$effectivePrompt — ${enhanced.textOutput.take(180)}"
                }
            }

            val analysis = promptIntelligence.analyze(
                prompt = effectivePrompt,
                defaultWidth = defaultWidth,
                defaultHeight = defaultHeight,
                preferredLayout = if (effectivePrompt.isBlank()) settings.preferredLayoutStyle else null
            )

            _workflowState.value = WorkflowState.Running("Indexing & matching local assets...", 0.55f)
            val indexRecords = toIndexRecords(libraryAssets)

            _workflowState.value = WorkflowState.Running("Composing intelligent multi-layer layout...", 0.8f)
            val document = designIntelligence.generateDesignDocument(
                analysis = analysis,
                availableAssets = indexRecords,
                settings = settings
            )

            recordCheckpoint(SmartWorkflowStage.STUDIO_READY, "Built ${analysis.layoutStyle.displayName}", document)

            val done = WorkflowState.Completed(
                summary = "PIE 2.0 built ${analysis.layoutStyle.displayName} (${document.layers.size} layers) for ${analysis.primaryCategory.shortName}.",
                document = document
            )
            _workflowState.value = done
            done
        } catch (e: Exception) {
            val failed = WorkflowState.Failed(e.message ?: "PIE workflow failed")
            _workflowState.value = failed
            failed
        }
    }

    fun rollbackToStage(stage: SmartWorkflowStage): WorkflowCheckpoint? {
        _currentStage.value = stage
        val list = _checkpoints.value
        val target = list.lastOrNull { it.stage == stage }
        if (target != null) {
            _checkpoints.value = list.filter { it.stage.stepIndex <= stage.stepIndex }
        }
        return target
    }

    fun recordCheckpoint(
        stage: SmartWorkflowStage,
        summary: String,
        documentSnapshot: com.example.model.DesignDocument? = null
    ) {
        _currentStage.value = stage
        val next = _checkpoints.value.filter { it.stage != stage } + WorkflowCheckpoint(
            stage = stage,
            summary = summary,
            documentSnapshot = documentSnapshot
        )
        _checkpoints.value = next.sortedBy { it.stage.stepIndex }
    }

    fun toIndexRecords(libraryAssets: List<AssetEntity>): List<AssetIndexRecord> =
        libraryAssets.map { entity ->
            AssetIndexRecord(
                id = entity.id,
                title = entity.title,
                category = AssetCategory.fromId(entity.categoryId),
                format = ImageFormat.fromExtension(entity.format),
                isTransparent = entity.isTransparent,
                isSticker = entity.isSticker,
                tags = entity.tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                filePath = entity.filePath,
                width = entity.width,
                height = entity.height,
                sha256 = entity.sha256
            )
        }

    fun reset() {
        _workflowState.value = WorkflowState.Idle
        _currentStage.value = SmartWorkflowStage.PROMPT_AND_BRIEF
        _checkpoints.value = emptyList()
    }
}
