package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PinArtApplication
import com.example.data.db.AssetEntity
import com.example.data.db.ExportEntity
import com.example.data.db.ProjectEntity
import com.example.model.AiCapability
import com.example.model.BackgroundType
import com.example.model.CanvasBackground
import com.example.model.ColorAdjustments
import com.example.model.CompositionBalanceReport
import com.example.model.CompositionVariant
import com.example.model.CropRect
import com.example.model.DesignDocument
import com.example.model.DesignFixAction
import com.example.model.DesignFixSuggestion
import com.example.model.DesignLayer
import com.example.model.DesignTemplatePreset
import com.example.model.ExportPreset
import com.example.model.ImageFormat
import com.example.model.LayerBlendMode
import com.example.model.LayerStyleEffects
import com.example.model.LightingEffectType
import com.example.model.PromptAnalysis
import com.example.model.SmartWorkflowStage
import com.example.model.StudioFilterPreset
import com.example.model.WorkflowState
import com.example.pie.AssetIndexRecord
import com.example.processing.BrushStroke
import com.example.storage.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class LayerAlignment {
    LEFT, CENTER_H, RIGHT, TOP, CENTER_V, BOTTOM
}

data class SmartWorkflowUiState(
    val stage: SmartWorkflowStage = SmartWorkflowStage.PROMPT_AND_BRIEF,
    val promptInput: String = "",
    val analysis: PromptAnalysis? = null,
    val matchedAssets: List<AssetIndexRecord> = emptyList(),
    val selectedAssetIds: Set<String> = emptySet(),
    val variants: List<CompositionVariant> = emptyList()
)

data class StudioUiState(
    val document: DesignDocument = DesignDocument(),
    val selectedLayerId: String? = null,
    val selectedLayerIds: Set<String> = emptySet(),
    val multiSelectMode: Boolean = false,
    val snapGuidesEnabled: Boolean = true,
    val showBeforeComparison: Boolean = false,
    val hasRecoverableDraft: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoDepth: Int = 0,
    val isBusy: Boolean = false,
    val busyMessage: String = "",
    val statusBanner: String? = null,
    val pieWorkflowState: WorkflowState = WorkflowState.Idle,
    val smartWorkflow: SmartWorkflowUiState = SmartWorkflowUiState(),
    val balanceReport: CompositionBalanceReport? = null,
    val visualFixes: List<DesignFixSuggestion> = emptyList(),
    val exportSuccessUri: String? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as PinArtApplication).container

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val libraryAssets: StateFlow<List<AssetEntity>> = container.assetDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: List<DesignTemplatePreset> = container.designIntelligence.getTemplateCatalog()

    private val undoStack = ArrayDeque<DesignDocument>()
    private val redoStack = ArrayDeque<DesignDocument>()
    private var autoSaveJob: Job? = null
    private var recoverableDraftJson: String? = null

    init {
        viewModelScope.launch {
            val settings = container.settingsDataStore.settingsFlow.first()
            container.apiIntelligenceManager.setExternalServicesAllowed(settings.externalAiEnabled && !settings.offlineMode)

            val savedDraft = container.settingsDataStore.autoSavedDraftFlow.first()
            val hasDraft = savedDraft.isNotBlank() && runCatching {
                DesignDocument.fromJson(savedDraft).layers.isNotEmpty()
            }.getOrDefault(false)
            if (hasDraft) recoverableDraftJson = savedDraft

            _uiState.update {
                val baseDoc = it.document.copy(
                    canvasWidth = settings.defaultCanvasWidth,
                    canvasHeight = settings.defaultCanvasHeight,
                    background = if (settings.defaultTransparentExport) {
                        CanvasBackground(type = BackgroundType.TRANSPARENT)
                    } else {
                        CanvasBackground()
                    }
                )
                it.copy(
                    document = baseDoc,
                    hasRecoverableDraft = hasDraft,
                    balanceReport = container.compositionIntelligence.evaluateBalance(baseDoc),
                    visualFixes = container.designIntelligence.suggestVisualImprovements(baseDoc)
                )
            }
        }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null, exportSuccessUri = null) }
    }

    fun restoreAutoSavedDraft() {
        val raw = recoverableDraftJson ?: return
        runCatching { DesignDocument.fromJson(raw) }.onSuccess { restored ->
            undoStack.clear()
            redoStack.clear()
            applyDocumentState(restored, selectId = restored.layers.lastOrNull()?.id)
            _uiState.update {
                it.copy(
                    hasRecoverableDraft = false,
                    statusBanner = "Restored auto-saved draft '${restored.title}'"
                )
            }
        }
    }

    fun dismissRecoverableDraft() {
        recoverableDraftJson = null
        _uiState.update { it.copy(hasRecoverableDraft = false) }
        viewModelScope.launch { container.settingsDataStore.saveAutoSaveDraft("") }
    }

    fun newBlankCanvas() {
        viewModelScope.launch {
            val settings = container.settingsDataStore.settingsFlow.first()
            commitDocument(
                DesignDocument(
                    title = "New PinArt Canvas",
                    canvasWidth = settings.defaultCanvasWidth,
                    canvasHeight = settings.defaultCanvasHeight
                )
            )
        }
    }

    fun loadTemplate(preset: DesignTemplatePreset) {
        viewModelScope.launch {
            runPieAutoCompose(preset.defaultPrompt, useExternalAi = false)
        }
    }

    fun loadProject(projectId: String) {
        viewModelScope.launch {
            val entity = container.projectDao.getById(projectId) ?: return@launch
            runCatching { DesignDocument.fromJson(entity.documentJson) }.onSuccess { doc ->
                undoStack.clear()
                redoStack.clear()
                applyDocumentState(doc, selectId = doc.layers.lastOrNull()?.id)
                _uiState.update {
                    it.copy(statusBanner = "Loaded project '${doc.title}'")
                }
            }
        }
    }

    // --- SMART DESIGN WORKFLOW (PIE 2.0) ---

    fun startSmartWorkflowStep1(prompt: String, useExternalAi: Boolean) {
        viewModelScope.launch {
            val settings = container.settingsDataStore.settingsFlow.first()
            val assets = container.assetDao.getAllOnce()
            _uiState.update { it.copy(isBusy = true, busyMessage = "PIE 2.0 analyzing prompt & assets...") }
            val (analysis, matched) = container.workflowManager.analyzePromptAndMatchAssets(
                prompt = prompt,
                libraryAssets = assets,
                defaultWidth = _uiState.value.document.canvasWidth,
                defaultHeight = _uiState.value.document.canvasHeight,
                settings = settings.pieSettings,
                useExternalPromptAi = useExternalAi
            )
            val preselected = matched.take(3).map { it.id }.toSet()
            _uiState.update {
                it.copy(
                    isBusy = false,
                    smartWorkflow = SmartWorkflowUiState(
                        stage = SmartWorkflowStage.ASSET_MATCHING,
                        promptInput = prompt,
                        analysis = analysis,
                        matchedAssets = matched,
                        selectedAssetIds = preselected
                    )
                )
            }
        }
    }

    fun toggleSmartWorkflowAsset(assetId: String) {
        _uiState.update { state ->
            val current = state.smartWorkflow.selectedAssetIds
            val next = if (current.contains(assetId)) current - assetId else current + assetId
            state.copy(smartWorkflow = state.smartWorkflow.copy(selectedAssetIds = next))
        }
    }

    fun generateSmartWorkflowVariants() {
        val sw = _uiState.value.smartWorkflow
        val analysis = sw.analysis ?: return
        viewModelScope.launch {
            val settings = container.settingsDataStore.settingsFlow.first()
            _uiState.update { it.copy(isBusy = true, busyMessage = "Synthesizing balanced layouts...") }
            val chosen = sw.matchedAssets.filter { it.id in sw.selectedAssetIds }
                .ifEmpty { sw.matchedAssets.take(2) }
            val variants = container.workflowManager.buildLayoutVariants(analysis, chosen, settings.pieSettings)
            _uiState.update {
                it.copy(
                    isBusy = false,
                    smartWorkflow = it.smartWorkflow.copy(
                        stage = SmartWorkflowStage.COMPOSITION_VARIANTS,
                        variants = variants
                    )
                )
            }
        }
    }

    fun applySmartWorkflowVariant(variant: CompositionVariant) {
        commitDocument(variant.document, selectId = variant.document.layers.lastOrNull()?.id)
        container.workflowManager.recordCheckpoint(
            SmartWorkflowStage.STUDIO_READY,
            "Opened ${variant.label} in Editor",
            variant.document
        )
        _uiState.update {
            it.copy(
                smartWorkflow = it.smartWorkflow.copy(stage = SmartWorkflowStage.STUDIO_READY),
                statusBanner = "Applied '${variant.label}' (Balance Score: ${variant.balanceReport.overallScore}/100)"
            )
        }
    }

    fun rollbackWorkflowStage(stage: SmartWorkflowStage) {
        val checkpoint = container.workflowManager.rollbackToStage(stage)
        _uiState.update {
            it.copy(
                smartWorkflow = it.smartWorkflow.copy(stage = stage),
                statusBanner = checkpoint?.summary ?: "Returned to ${stage.label}"
            )
        }
    }

    fun runPieAutoCompose(prompt: String, useExternalAi: Boolean) {
        viewModelScope.launch {
            val settings = container.settingsDataStore.settingsFlow.first()
            val assets = container.assetDao.getAllOnce()
            _uiState.update { it.copy(isBusy = true, busyMessage = "PIE 2.0 composing layout...") }
            val result = container.workflowManager.generateStudioDraftFromPrompt(
                prompt = prompt,
                libraryAssets = assets,
                defaultWidth = _uiState.value.document.canvasWidth,
                defaultHeight = _uiState.value.document.canvasHeight,
                settings = settings.pieSettings,
                useExternalPromptAi = useExternalAi
            )
            when (result) {
                is WorkflowState.Completed -> {
                    commitDocument(result.document)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            pieWorkflowState = result,
                            statusBanner = result.summary
                        )
                    }
                }
                is WorkflowState.Failed -> {
                    _uiState.update {
                        it.copy(isBusy = false, pieWorkflowState = result, statusBanner = result.error)
                    }
                }
                else -> _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun applyPieVisualFix(action: DesignFixAction) {
        val fixed = container.designIntelligence.applyDesignFix(_uiState.value.document, action)
        commitDocument(fixed)
        _uiState.update { it.copy(statusBanner = "PIE 2.0 applied visual enhancement") }
    }

    // --- EXTERNAL AI ---

    fun generateExternalAiImageLayer(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Requesting external Image AI...") }
            val doc = _uiState.value.document
            val res = container.apiIntelligenceManager.generateImage(prompt, doc.canvasWidth, doc.canvasHeight)
            if (res.success && res.imageBytes != null) {
                val outFile = File(container.storageManager.assetsDir, "ai_${UUID.randomUUID().toString().take(8)}.png")
                withContext(Dispatchers.IO) { outFile.writeBytes(res.imageBytes) }
                addImageLayerFromFile(outFile.absolutePath, "AI: ${prompt.take(18)}", isSticker = false)
                _uiState.update { it.copy(isBusy = false, statusBanner = "Added AI layer from ${res.providerName}") }
            } else {
                _uiState.update {
                    it.copy(isBusy = false, statusBanner = res.errorMessage ?: "External Image AI unavailable")
                }
            }
        }
    }

    fun applyExternalAiEditOnSelectedLayer(editPrompt: String) {
        val layer = getSelectedImageLayer() ?: return
        if (editPrompt.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Editing layer with External AI...") }
            val bytes = withContext(Dispatchers.IO) { File(layer.filePath).readBytes() }
            val res = container.apiIntelligenceManager.editImageRemote(bytes, editPrompt)
            if (res.success && res.imageBytes != null) {
                val outFile = File(container.storageManager.assetsDir, "aiedit_${UUID.randomUUID().toString().take(8)}.png")
                withContext(Dispatchers.IO) { outFile.writeBytes(res.imageBytes) }
                updateLayerCommitted(layer.id) {
                    val img = it as DesignLayer.ImageLayer
                    img.copy(
                        filePath = outFile.absolutePath,
                        originalFilePath = img.originalFilePath ?: img.filePath
                    )
                }
                _uiState.update { it.copy(isBusy = false, statusBanner = "AI Edit applied via ${res.providerName}") }
            } else {
                _uiState.update {
                    it.copy(isBusy = false, statusBanner = res.errorMessage ?: "External Image Edit unavailable")
                }
            }
        }
    }

    // --- LAYER SELECTION, MULTI-SELECT, SMART GUIDES & BEFORE/AFTER ---

    fun selectLayer(layerId: String?) {
        _uiState.update { state ->
            if (state.multiSelectMode && layerId != null) {
                val nextSet = if (state.selectedLayerIds.contains(layerId)) {
                    state.selectedLayerIds - layerId
                } else {
                    state.selectedLayerIds + layerId
                }
                state.copy(
                    selectedLayerId = layerId,
                    selectedLayerIds = nextSet.ifEmpty { setOf(layerId) }
                )
            } else {
                state.copy(
                    selectedLayerId = layerId,
                    selectedLayerIds = if (layerId != null) setOf(layerId) else emptySet()
                )
            }
        }
    }

    fun toggleMultiSelectMode() {
        _uiState.update { state ->
            val nextMode = !state.multiSelectMode
            val initialSet = if (nextMode && state.selectedLayerId != null) {
                setOf(state.selectedLayerId)
            } else if (!nextMode && state.selectedLayerId != null) {
                setOf(state.selectedLayerId)
            } else emptySet()
            state.copy(multiSelectMode = nextMode, selectedLayerIds = initialSet)
        }
    }

    fun toggleSnapGuides() {
        _uiState.update { it.copy(snapGuidesEnabled = !it.snapGuidesEnabled) }
    }

    fun toggleBeforeComparison() {
        _uiState.update { it.copy(showBeforeComparison = !it.showBeforeComparison) }
    }

    fun alignSelectedLayers(alignment: LayerAlignment) {
        val targets = _uiState.value.selectedLayerIds.ifEmpty {
            listOfNotNull(_uiState.value.selectedLayerId).toSet()
        }
        if (targets.isEmpty()) return
        val updatedLayers = _uiState.value.document.layers.map { layer ->
            if (layer.id !in targets || layer.isLocked) layer
            else {
                val newX = when (alignment) {
                    LayerAlignment.LEFT -> 0.22f
                    LayerAlignment.CENTER_H -> 0.5f
                    LayerAlignment.RIGHT -> 0.78f
                    else -> layer.xFraction
                }
                val newY = when (alignment) {
                    LayerAlignment.TOP -> 0.18f
                    LayerAlignment.CENTER_V -> 0.5f
                    LayerAlignment.BOTTOM -> 0.82f
                    else -> layer.yFraction
                }
                updateLayerCoords(layer, newX, newY)
            }
        }
        commitDocument(_uiState.value.document.copy(layers = updatedLayers))
    }

    fun moveMultiSelectedLayersLive(dxFraction: Float, dyFraction: Float) {
        val targets = _uiState.value.selectedLayerIds.ifEmpty {
            listOfNotNull(_uiState.value.selectedLayerId).toSet()
        }
        val doc = _uiState.value.document
        val updated = doc.layers.map { layer ->
            if (layer.id in targets && !layer.isLocked) {
                updateLayerCoords(
                    layer,
                    (layer.xFraction + dxFraction).coerceIn(0f, 1f),
                    (layer.yFraction + dyFraction).coerceIn(0f, 1f)
                )
            } else layer
        }
        _uiState.update { it.copy(document = doc.copy(layers = updated)) }
    }

    fun deleteSelectedLayers() {
        val targets = _uiState.value.selectedLayerIds.ifEmpty {
            listOfNotNull(_uiState.value.selectedLayerId).toSet()
        }
        if (targets.isEmpty()) return
        val remaining = _uiState.value.document.layers.filterNot { it.id in targets }
        commitDocument(_uiState.value.document.copy(layers = remaining), selectId = remaining.lastOrNull()?.id)
    }

    fun duplicateLayer(layerId: String) {
        val doc = _uiState.value.document
        val target = doc.layers.firstOrNull { it.id == layerId } ?: return
        val newId = UUID.randomUUID().toString()
        val copy: DesignLayer = when (target) {
            is DesignLayer.ImageLayer -> target.copy(
                id = newId,
                name = "${target.name} Copy",
                xFraction = (target.xFraction + 0.05f).coerceIn(0.05f, 0.95f),
                yFraction = (target.yFraction + 0.05f).coerceIn(0.05f, 0.95f)
            )
            is DesignLayer.TextLayer -> target.copy(
                id = newId,
                name = "${target.name} Copy",
                xFraction = (target.xFraction + 0.05f).coerceIn(0.05f, 0.95f),
                yFraction = (target.yFraction + 0.05f).coerceIn(0.05f, 0.95f)
            )
            is DesignLayer.EffectLayer -> target.copy(
                id = newId,
                name = "${target.name} Copy"
            )
        }
        commitDocument(doc.copy(layers = doc.layers + copy), selectId = newId)
    }

    private fun updateLayerCoords(layer: DesignLayer, newX: Float, newY: Float): DesignLayer = when (layer) {
        is DesignLayer.ImageLayer -> layer.copy(xFraction = newX, yFraction = newY)
        is DesignLayer.TextLayer -> layer.copy(xFraction = newX, yFraction = newY)
        is DesignLayer.EffectLayer -> layer.copy(xFraction = newX, yFraction = newY)
    }

    fun updateTitle(title: String) {
        _uiState.update { it.copy(document = it.document.copy(title = title)) }
        scheduleAutoSave()
    }

    fun updateCanvasDimensions(preset: ExportPreset, customW: Int = preset.width, customH: Int = preset.height) {
        val w = if (preset == ExportPreset.CUSTOM) customW.coerceIn(256, 4096) else preset.width
        val h = if (preset == ExportPreset.CUSTOM) customH.coerceIn(256, 4096) else preset.height
        commitDocument(_uiState.value.document.copy(canvasWidth = w, canvasHeight = h))
    }

    fun updateBackground(bg: CanvasBackground) {
        commitDocument(_uiState.value.document.copy(background = bg))
    }

    fun setBackgroundFromAsset(asset: AssetEntity) {
        updateBackground(
            _uiState.value.document.background.copy(
                type = BackgroundType.IMAGE,
                imagePath = asset.filePath
            )
        )
        _uiState.update { it.copy(statusBanner = "Set '${asset.title}' as Canvas background") }
    }

    fun setBackgroundFromPhotoPicker(uri: Uri) {
        viewModelScope.launch {
            val res = container.storageManager.importFromPhotoPickerUri(uri)
            res.onSuccess { asset -> setBackgroundFromAsset(asset) }
                .onFailure { err -> _uiState.update { it.copy(statusBanner = err.message ?: "Background import failed") } }
        }
    }

    fun addAssetLayer(asset: AssetEntity) {
        addImageLayerFromFile(asset.filePath, asset.title, asset.isSticker || asset.isTransparent)
    }

    fun importPhotoPickerLayer(uri: Uri) {
        importPhotoPickerBatch(listOf(uri))
    }

    fun importPhotoPickerBatch(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Importing ${uris.size} image(s)...") }
            var addedCount = 0
            var currentDoc = _uiState.value.document
            var lastLayerId: String? = null
            uris.forEachIndexed { idx, uri ->
                val res = container.storageManager.importFromPhotoPickerUri(uri)
                res.getOrNull()?.let { asset ->
                    val offset = (idx % 4) * 0.04f
                    val newLayer = DesignLayer.ImageLayer(
                        name = asset.title,
                        filePath = asset.filePath,
                        originalFilePath = asset.filePath,
                        isSticker = asset.isSticker || asset.isTransparent,
                        widthFraction = if (asset.isSticker) 0.45f else 0.70f,
                        xFraction = (0.5f + offset - 0.04f).coerceIn(0.15f, 0.85f),
                        yFraction = (0.5f + offset - 0.04f).coerceIn(0.15f, 0.85f)
                    )
                    currentDoc = currentDoc.copy(layers = currentDoc.layers + newLayer)
                    lastLayerId = newLayer.id
                    addedCount++
                }
            }
            if (addedCount > 0) {
                commitDocument(currentDoc, selectId = lastLayerId)
            }
            _uiState.update {
                it.copy(
                    isBusy = false,
                    statusBanner = if (addedCount > 0) "Imported $addedCount layer(s) to canvas" else "Import failed"
                )
            }
        }
    }

    fun addImageLayerFromFile(filePath: String, name: String, isSticker: Boolean) {
        val newLayer = DesignLayer.ImageLayer(
            name = name,
            filePath = filePath,
            originalFilePath = filePath,
            isSticker = isSticker,
            widthFraction = if (isSticker) 0.48f else 0.72f
        )
        val doc = _uiState.value.document
        commitDocument(doc.copy(layers = doc.layers + newLayer), selectId = newLayer.id)
    }

    fun addTextLayer(text: String = "PINART STUDIO") {
        val newLayer = DesignLayer.TextLayer(
            name = "Text: ${text.take(12)}",
            text = text,
            yFraction = 0.78f
        )
        val doc = _uiState.value.document
        commitDocument(doc.copy(layers = doc.layers + newLayer), selectId = newLayer.id)
    }

    fun addEffectLayer(effectType: LightingEffectType) {
        val newLayer = DesignLayer.EffectLayer(
            name = effectType.displayName,
            effectType = effectType,
            colorHex = if (effectType == LightingEffectType.VIGNETTE) 0xFF050408L else 0xFF8B5CF6L
        )
        val doc = _uiState.value.document
        commitDocument(doc.copy(layers = doc.layers + newLayer), selectId = newLayer.id)
    }

    fun updateLayerLive(layerId: String, transform: (DesignLayer) -> DesignLayer) {
        val doc = _uiState.value.document
        val updated = doc.layers.map { if (it.id == layerId) transform(it) else it }
        _uiState.update { it.copy(document = doc.copy(layers = updated)) }
    }

    fun snapshotForUndoBeforeGesture() {
        pushUndo(_uiState.value.document)
    }

    fun updateLayerCommitted(layerId: String, transform: (DesignLayer) -> DesignLayer) {
        val doc = _uiState.value.document
        val updated = doc.layers.map { if (it.id == layerId) transform(it) else it }
        commitDocument(doc.copy(layers = updated), selectId = layerId)
    }

    fun moveLayerOrder(layerId: String, delta: Int) {
        val layers = _uiState.value.document.layers.toMutableList()
        val idx = layers.indexOfFirst { it.id == layerId }
        if (idx == -1) return
        val newIdx = (idx + delta).coerceIn(0, layers.lastIndex)
        if (idx == newIdx) return
        val item = layers.removeAt(idx)
        layers.add(newIdx, item)
        commitDocument(_uiState.value.document.copy(layers = layers), selectId = layerId)
    }

    fun deleteLayer(layerId: String) {
        val doc = _uiState.value.document
        val remaining = doc.layers.filterNot { it.id == layerId }
        commitDocument(doc.copy(layers = remaining), selectId = remaining.lastOrNull()?.id)
    }

    // --- BACKGROUND STUDIO OPERATIONS ---

    fun removeBackgroundOnSelectedLayer(
        preferRemoteAi: Boolean = false,
        tolerance: Float = 42f,
        featherPx: Float = 2.5f
    ) {
        val layer = getSelectedImageLayer() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Isolating subject edges...") }
            val outFile = File(container.storageManager.assetsDir, "nobg_${UUID.randomUUID().toString().take(8)}.png")

            val remoteSuccess = if (preferRemoteAi && container.apiIntelligenceManager.hasEnabledProviderFor(AiCapability.BACKGROUND_REMOVAL)) {
                val bytes = withContext(Dispatchers.IO) { File(layer.filePath).readBytes() }
                val res = container.apiIntelligenceManager.removeBackgroundRemote(bytes)
                if (res.success && res.imageBytes != null) {
                    withContext(Dispatchers.IO) { outFile.writeBytes(res.imageBytes) }
                    true
                } else false
            } else false

            val ok = if (remoteSuccess) {
                true
            } else {
                container.imageProcessingEngine.removeBackgroundLocal(
                    sourcePath = layer.filePath,
                    outputFile = outFile,
                    tolerance = tolerance,
                    featherPx = featherPx
                ).isSuccess
            }

            if (ok) {
                container.imageProcessingEngine.clearPreviewCache()
                updateLayerCommitted(layer.id) {
                    val img = it as DesignLayer.ImageLayer
                    img.copy(
                        filePath = outFile.absolutePath,
                        originalFilePath = img.originalFilePath ?: img.filePath,
                        edgeFeatherPx = featherPx,
                        isSticker = true
                    )
                }
                _uiState.update { it.copy(isBusy = false, statusBanner = "Background removed with edge feathering") }
            } else {
                _uiState.update { it.copy(isBusy = false, statusBanner = "Background removal failed") }
            }
        }
    }

    fun applyBackgroundBrushStrokes(
        layerId: String,
        strokes: List<BrushStroke>,
        featherPx: Float
    ) {
        val layer = _uiState.value.document.layers.firstOrNull { it.id == layerId } as? DesignLayer.ImageLayer ?: return
        if (strokes.isEmpty() && kotlin.math.abs(featherPx - layer.edgeFeatherPx) < 0.2f) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Refining mask & edges...") }
            val outFile = File(container.storageManager.assetsDir, "mask_${UUID.randomUUID().toString().take(8)}.png")
            val res = container.imageProcessingEngine.applyBackgroundBrushEdits(
                currentPath = layer.filePath,
                originalSourcePath = layer.originalFilePath,
                strokes = strokes,
                featherPx = featherPx,
                outputFile = outFile
            )
            res.onSuccess {
                container.imageProcessingEngine.clearPreviewCache()
                updateLayerCommitted(layer.id) {
                    val img = it as DesignLayer.ImageLayer
                    img.copy(
                        filePath = outFile.absolutePath,
                        originalFilePath = img.originalFilePath ?: img.filePath,
                        edgeFeatherPx = featherPx,
                        isSticker = true
                    )
                }
                _uiState.update { it.copy(isBusy = false, statusBanner = "Mask & brush refinement applied") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusBanner = err.message ?: "Mask edit failed") }
            }
        }
    }

    fun restoreOriginalLayerImage(layerId: String) {
        val layer = _uiState.value.document.layers.firstOrNull { it.id == layerId } as? DesignLayer.ImageLayer ?: return
        val orig = layer.originalFilePath ?: return
        container.imageProcessingEngine.clearPreviewCache()
        updateLayerCommitted(layerId) {
            (it as DesignLayer.ImageLayer).copy(filePath = orig, edgeFeatherPx = 0f)
        }
        _uiState.update { it.copy(statusBanner = "Restored original unedited image") }
    }

    fun applyCropToSelectedLayer(cropRect: CropRect) {
        val layer = getSelectedImageLayer() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Cropping image...") }
            val outFile = File(container.storageManager.assetsDir, "crop_${UUID.randomUUID().toString().take(8)}.png")
            val res = container.imageProcessingEngine.cropImageToFile(layer.filePath, cropRect, outFile)
            res.onSuccess {
                container.imageProcessingEngine.clearPreviewCache()
                updateLayerCommitted(layer.id) {
                    val img = it as DesignLayer.ImageLayer
                    img.copy(
                        filePath = outFile.absolutePath,
                        originalFilePath = img.originalFilePath ?: img.filePath,
                        cropRect = CropRect()
                    )
                }
                _uiState.update { it.copy(isBusy = false, statusBanner = "Layer cropped") }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, statusBanner = err.message ?: "Crop failed") }
            }
        }
    }

    fun updateSelectedColorAdjustments(adj: ColorAdjustments) {
        val layer = getSelectedImageLayer() ?: return
        updateLayerLive(layer.id) { (it as DesignLayer.ImageLayer).copy(adjustments = adj) }
    }

    fun updateSelectedStyleEffects(fx: LayerStyleEffects) {
        val layer = getSelectedImageLayer() ?: return
        updateLayerLive(layer.id) { (it as DesignLayer.ImageLayer).copy(styleEffects = fx) }
    }

    fun updateSelectedBlendMode(blendMode: LayerBlendMode) {
        val layerId = _uiState.value.selectedLayerId ?: return
        updateLayerCommitted(layerId) { l ->
            when (l) {
                is DesignLayer.ImageLayer -> l.copy(blendMode = blendMode)
                is DesignLayer.TextLayer -> l.copy(blendMode = blendMode)
                is DesignLayer.EffectLayer -> l.copy(blendMode = blendMode)
            }
        }
    }

    fun applyFilterPreset(preset: StudioFilterPreset) {
        val layer = getSelectedImageLayer() ?: return
        updateLayerCommitted(layer.id) {
            val img = it as DesignLayer.ImageLayer
            img.copy(adjustments = img.adjustments.copy(filterPreset = preset))
        }
    }

    // --- UNLIMITED BOUNDED UNDO/REDO (100 STATES) & AUTO-SAVE ---

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value.document
        redoStack.addLast(current)
        val prev = undoStack.removeLast()
        applyDocumentState(prev, selectId = prev.layers.lastOrNull()?.id)
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value.document
        undoStack.addLast(current)
        val next = redoStack.removeLast()
        applyDocumentState(next, selectId = next.layers.lastOrNull()?.id)
    }

    fun saveProject() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Saving editable project...") }
            val doc = _uiState.value.document.copy(updatedAt = System.currentTimeMillis())
            val thumbFile = File(container.storageManager.projectsDir, "${doc.id}_thumb.png")
            val thumbPath = container.imageProcessingEngine.renderThumbnail(doc, thumbFile)
            container.projectDao.upsert(
                ProjectEntity(
                    id = doc.id,
                    title = doc.title.ifBlank { "Untitled Pin" },
                    prompt = doc.prompt,
                    canvasWidth = doc.canvasWidth,
                    canvasHeight = doc.canvasHeight,
                    documentJson = doc.toJson(),
                    thumbnailPath = thumbPath,
                    updatedAt = doc.updatedAt
                )
            )
            container.settingsDataStore.saveAutoSaveDraft(doc.toJson())
            _uiState.update {
                it.copy(
                    document = doc,
                    hasRecoverableDraft = false,
                    isBusy = false,
                    statusBanner = "Project '${doc.title}' saved"
                )
            }
        }
    }

    fun exportDesign(
        width: Int,
        height: Int,
        format: ImageFormat,
        qualityPercent: Int,
        transparentBg: Boolean,
        upscaleViaExternalAi: Boolean = false
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyMessage = "Rendering ${width}×${height} ${format.label}...") }
            val doc = _uiState.value.document
            val res = container.imageProcessingEngine.renderAndExport(
                document = doc,
                targetWidth = width,
                targetHeight = height,
                format = format,
                qualityPercent = qualityPercent,
                transparentBackground = transparentBg,
                outputDir = container.storageManager.exportsDir,
                saveToMediaStore = true
            )

            res.onSuccess { outcome ->
                var finalFile = outcome.internalFile
                var finalBytes = outcome.fileSizeBytes
                var qualityNote = when {
                    width >= 2160 -> "4K (${width}×${height})"
                    width >= 1440 -> "Full HD (${width}×${height})"
                    else -> "HD (${width}×${height})"
                }

                if (upscaleViaExternalAi && container.apiIntelligenceManager.hasEnabledProviderFor(AiCapability.IMAGE_UPSCALING)) {
                    _uiState.update { it.copy(busyMessage = "Running external AI upscaler...") }
                    val rawBytes = withContext(Dispatchers.IO) { finalFile.readBytes() }
                    val aiRes = container.apiIntelligenceManager.upscaleImageRemote(rawBytes, 2)
                    if (aiRes.success && aiRes.imageBytes != null) {
                        withContext(Dispatchers.IO) { finalFile.writeBytes(aiRes.imageBytes) }
                        finalBytes = finalFile.length()
                        qualityNote = "AI Upscaled via ${aiRes.providerName}"
                    }
                } else if (width > doc.canvasWidth || height > doc.canvasHeight) {
                    qualityNote = "$qualityNote • Lanczos/Bicubic Resample"
                }

                container.exportDao.upsert(
                    ExportEntity(
                        id = UUID.randomUUID().toString(),
                        title = doc.title.ifBlank { "PinArt Export" },
                        filePath = finalFile.absolutePath,
                        mediaUri = outcome.mediaUri,
                        format = format.extension,
                        isTransparent = transparentBg && format != ImageFormat.JPG,
                        width = outcome.width,
                        height = outcome.height,
                        fileSizeBytes = finalBytes,
                        qualityLabel = qualityNote
                    )
                )
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        statusBanner = "Exported ${format.label} (${StorageManager.formatBytes(finalBytes)}) to Gallery & Pictures/PinArt",
                        exportSuccessUri = finalFile.absolutePath
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, statusBanner = err.message ?: "Export failed")
                }
            }
        }
    }

    private fun getSelectedImageLayer(): DesignLayer.ImageLayer? {
        val id = _uiState.value.selectedLayerId
        return _uiState.value.document.layers.firstOrNull { it.id == id } as? DesignLayer.ImageLayer
    }

    private fun pushUndo(doc: DesignDocument) {
        if (undoStack.size >= MAX_UNDO_HISTORY) undoStack.removeFirst()
        undoStack.addLast(doc)
        redoStack.clear()
    }

    private fun commitDocument(newDoc: DesignDocument, selectId: String? = _uiState.value.selectedLayerId) {
        pushUndo(_uiState.value.document)
        applyDocumentState(newDoc, selectId)
        scheduleAutoSave()
    }

    private fun applyDocumentState(newDoc: DesignDocument, selectId: String?) {
        val validSelection = if (selectId != null && newDoc.layers.any { it.id == selectId }) {
            selectId
        } else {
            newDoc.layers.lastOrNull()?.id
        }
        val balance = container.compositionIntelligence.evaluateBalance(newDoc)
        val fixes = container.designIntelligence.suggestVisualImprovements(newDoc)
        _uiState.update {
            it.copy(
                document = newDoc,
                selectedLayerId = validSelection,
                selectedLayerIds = if (validSelection != null) setOf(validSelection) else emptySet(),
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                undoDepth = undoStack.size,
                balanceReport = balance,
                visualFixes = fixes
            )
        }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(800)
            val doc = _uiState.value.document
            container.settingsDataStore.saveAutoSaveDraft(doc.toJson())
        }
    }

    companion object {
        private const val MAX_UNDO_HISTORY = 100
    }
}
