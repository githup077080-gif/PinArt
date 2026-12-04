package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.AssetEntity
import com.example.data.settings.PinArtAppSettings
import com.example.model.BackgroundType
import com.example.model.CanvasBackground
import com.example.model.ColorAdjustments
import com.example.model.CompositionVariant
import com.example.model.CropRect
import com.example.model.DesignFixAction
import com.example.model.DesignLayer
import com.example.model.DesignTemplatePreset
import com.example.model.ExportPreset
import com.example.model.ImageFormat
import com.example.model.LayerBlendMode
import com.example.model.LayerStyleEffects
import com.example.model.LightingEffectType
import com.example.model.SmartWorkflowStage
import com.example.model.StudioFilterPreset
import com.example.processing.BrushStroke
import com.example.processing.ImageProcessingEngine
import com.example.ui.viewmodel.LayerAlignment
import com.example.ui.viewmodel.StudioUiState

private enum class StudioDockTab(val label: String) {
    PIE("Smart PIE"),
    LAYERS("Layers"),
    ADD("Add"),
    BG("BG Studio"),
    EDIT("Pro FX"),
    CANVAS("Transform")
}

data class StudioActions(
    val onRunPieCompose: (String, Boolean) -> Unit,
    val onStartSmartWorkflow: (String, Boolean) -> Unit,
    val onToggleWorkflowAsset: (String) -> Unit,
    val onBuildWorkflowVariants: () -> Unit,
    val onSelectWorkflowVariant: (CompositionVariant) -> Unit,
    val onLoadTemplate: (DesignTemplatePreset) -> Unit,
    val onRollbackWorkflowStage: (SmartWorkflowStage) -> Unit,
    val onApplyPieVisualFix: (DesignFixAction) -> Unit,
    val onRunExternalImageAi: (String) -> Unit,
    val onRunExternalAiEdit: (String) -> Unit,
    val onSelectLayer: (String?) -> Unit,
    val onToggleMultiSelect: () -> Unit,
    val onToggleSnapGuides: () -> Unit,
    val onToggleBeforeComparison: () -> Unit,
    val onAlignSelected: (LayerAlignment) -> Unit,
    val onMoveMultiSelectedLive: (Float, Float) -> Unit,
    val onDeleteSelectedLayers: () -> Unit,
    val onDuplicateLayer: (String) -> Unit,
    val onUpdateTitle: (String) -> Unit,
    val onUpdateCanvasDimensions: (ExportPreset, Int, Int) -> Unit,
    val onUpdateBackground: (CanvasBackground) -> Unit,
    val onSetBackgroundFromAsset: (AssetEntity) -> Unit,
    val onSetBackgroundFromPhotoPicker: (Uri) -> Unit,
    val onAddAssetLayer: (AssetEntity) -> Unit,
    val onImportPhotoPickerBatch: (List<Uri>) -> Unit,
    val onAddTextLayer: (String) -> Unit,
    val onAddEffectLayer: (LightingEffectType) -> Unit,
    val onSnapshotUndo: () -> Unit,
    val onUpdateLayerLive: (String, (DesignLayer) -> DesignLayer) -> Unit,
    val onUpdateLayerCommitted: (String, (DesignLayer) -> DesignLayer) -> Unit,
    val onMoveLayerOrder: (String, Int) -> Unit,
    val onDeleteLayer: (String) -> Unit,
    val onRemoveBackground: (Boolean, Float, Float) -> Unit,
    val onApplyBackgroundBrushStrokes: (String, List<BrushStroke>, Float) -> Unit,
    val onRestoreOriginalLayer: (String) -> Unit,
    val onApplyCrop: (CropRect) -> Unit,
    val onUpdateColorAdjustments: (ColorAdjustments) -> Unit,
    val onUpdateStyleEffects: (LayerStyleEffects) -> Unit,
    val onUpdateBlendMode: (LayerBlendMode) -> Unit,
    val onApplyFilterPreset: (StudioFilterPreset) -> Unit,
    val onRestoreDraft: () -> Unit,
    val onDismissDraft: () -> Unit,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onSaveProject: () -> Unit,
    val onExport: (Int, Int, ImageFormat, Int, Boolean, Boolean) -> Unit,
    val onClearBanner: () -> Unit
)

@Composable
fun CreateStudioScreen(
    uiState: StudioUiState,
    libraryAssets: List<AssetEntity>,
    templates: List<DesignTemplatePreset>,
    settings: PinArtAppSettings,
    actions: StudioActions,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val processingEngine = remember(context) { ImageProcessingEngine(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(StudioDockTab.PIE) }
    var viewportPanMode by remember { mutableStateOf(false) }
    var showAssetPicker by remember { mutableStateOf(false) }
    var showBgAssetPicker by remember { mutableStateOf(false) }
    var showBackgroundStudio by remember { mutableStateOf(false) }
    var showSmartWorkflow by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    var piePromptInput by remember(uiState.document.prompt) { mutableStateOf(uiState.document.prompt) }
    var useExternalTextAi by remember { mutableStateOf(settings.pieSettings.preferExternalAiWhenEnabled) }

    val batchPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) actions.onImportPhotoPickerBatch(uris)
    }

    val bgPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(actions.onSetBackgroundFromPhotoPicker)
    }

    LaunchedEffect(uiState.statusBanner) {
        uiState.statusBanner?.let {
            snackbarHostState.showSnackbar(it)
            actions.onClearBanner()
        }
    }

    val selectedLayer = uiState.document.layers.firstOrNull { it.id == uiState.selectedLayerId }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 1. Pro Studio Top Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showRenameDialog = true }
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = uiState.document.title.ifBlank { "Untitled Pin" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "${uiState.document.canvasWidth}×${uiState.document.canvasHeight} • ${uiState.document.layers.size} layers",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = actions.onToggleBeforeComparison,
                    modifier = Modifier.testTag("studio_compare_btn")
                ) {
                    Icon(
                        Icons.Filled.Compare,
                        contentDescription = "Before/After Compare",
                        tint = if (uiState.showBeforeComparison) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = actions.onToggleSnapGuides,
                    modifier = Modifier.testTag("studio_snap_btn")
                ) {
                    Icon(
                        Icons.Filled.GridOn,
                        contentDescription = "Snap & Smart Guides",
                        tint = if (uiState.snapGuidesEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = actions.onToggleMultiSelect,
                    modifier = Modifier.testTag("studio_multiselect_btn")
                ) {
                    Icon(
                        Icons.Filled.SelectAll,
                        contentDescription = "Multi-Select Layers",
                        tint = if (uiState.multiSelectMode) Color(0xFF22D3EE) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = actions.onUndo,
                    enabled = uiState.canUndo,
                    modifier = Modifier.testTag("studio_undo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = actions.onRedo,
                    enabled = uiState.canRedo,
                    modifier = Modifier.testTag("studio_redo_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }
                IconButton(
                    onClick = actions.onSaveProject,
                    modifier = Modifier.testTag("studio_save_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Save Project")
                }
                Button(
                    onClick = { showExportDialog = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("studio_export_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export")
                }
            }

            // 2. Auto-Save Draft Recovery Banner
            if (uiState.hasRecoverableDraft) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Auto-saved studio draft available",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = actions.onRestoreDraft,
                            modifier = Modifier.testTag("studio_restore_draft_btn")
                        ) { Text("Restore") }
                        TextButton(onClick = actions.onDismissDraft) { Text("Dismiss") }
                    }
                }
            }

            // 3. Adaptive Canvas + Dock + Inspector Workspace
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWideLayout = maxWidth >= 820.dp

                val dockAndInspector: @Composable (Modifier) -> Unit = { containerMod ->
                    Column(modifier = containerMod) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(StudioDockTab.entries) { tab ->
                                FilterChip(
                                    selected = activeTab == tab,
                                    onClick = { activeTab = tab },
                                    label = { Text(tab.label) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (tab) {
                                                StudioDockTab.PIE -> Icons.Filled.AutoAwesome
                                                StudioDockTab.LAYERS -> Icons.Filled.Layers
                                                StudioDockTab.ADD -> Icons.Filled.Collections
                                                StudioDockTab.BG -> Icons.Filled.AutoFixHigh
                                                StudioDockTab.EDIT -> Icons.Filled.Tune
                                                StudioDockTab.CANVAS -> Icons.Filled.AspectRatio
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            when (activeTab) {
                                StudioDockTab.PIE -> SmartPieInspectorPanel(
                                    uiState = uiState,
                                    promptInput = piePromptInput,
                                    useExternalTextAi = useExternalTextAi,
                                    selectedLayer = selectedLayer,
                                    onPromptChange = { piePromptInput = it },
                                    onToggleExternalTextAi = { useExternalTextAi = it },
                                    onOpenSmartWorkflow = { showSmartWorkflow = true },
                                    onRunPieCompose = actions.onRunPieCompose,
                                    onRunExternalImageAi = actions.onRunExternalImageAi,
                                    onRunExternalAiEdit = actions.onRunExternalAiEdit,
                                    onApplyPieVisualFix = actions.onApplyPieVisualFix
                                )

                                StudioDockTab.LAYERS -> LayersInspectorPanel(
                                    uiState = uiState,
                                    onSelectLayer = actions.onSelectLayer,
                                    onMoveLayerOrder = actions.onMoveLayerOrder,
                                    onDuplicateLayer = actions.onDuplicateLayer,
                                    onDeleteLayer = actions.onDeleteLayer,
                                    onDeleteSelectedLayers = actions.onDeleteSelectedLayers,
                                    onAlignSelected = actions.onAlignSelected,
                                    onUpdateLayerCommitted = actions.onUpdateLayerCommitted,
                                    onUpdateBlendMode = actions.onUpdateBlendMode
                                )

                                StudioDockTab.ADD -> AddInspectorPanel(
                                    onOpenAssetPicker = { showAssetPicker = true },
                                    onLaunchMultiPhotoPicker = {
                                        batchPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    onAddTextLayer = {
                                        actions.onAddTextLayer(it)
                                        activeTab = StudioDockTab.EDIT
                                    },
                                    onAddEffectLayer = actions.onAddEffectLayer,
                                    onOpenBgAssetPicker = { showBgAssetPicker = true },
                                    onLaunchBgPhotoPicker = {
                                        bgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                )

                                StudioDockTab.BG -> BgStudioInspectorPanel(
                                    selectedLayer = selectedLayer,
                                    document = uiState.document,
                                    onOpenBackgroundStudio = { showBackgroundStudio = true },
                                    onQuickAutoRemoveBg = {
                                        actions.onRemoveBackground(settings.pieSettings.preferExternalAiWhenEnabled, 42f, 2.5f)
                                    },
                                    onOpenCrop = { showCropDialog = true },
                                    onRestoreOriginal = actions.onRestoreOriginalLayer,
                                    onUpdateBackground = actions.onUpdateBackground,
                                    onOpenBgAssetPicker = { showBgAssetPicker = true },
                                    onLaunchBgPhotoPicker = {
                                        bgPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    }
                                )

                                StudioDockTab.EDIT -> ProAdjustFxInspectorPanel(
                                    layer = selectedLayer,
                                    onUpdateLayerLive = actions.onUpdateLayerLive,
                                    onUpdateLayerCommitted = actions.onUpdateLayerCommitted,
                                    onUpdateColorAdjustments = actions.onUpdateColorAdjustments,
                                    onUpdateStyleEffects = actions.onUpdateStyleEffects,
                                    onApplyFilterPreset = actions.onApplyFilterPreset
                                )

                                StudioDockTab.CANVAS -> TransformAndCanvasInspectorPanel(
                                    document = uiState.document,
                                    selectedLayer = selectedLayer,
                                    onUpdateLayerLive = actions.onUpdateLayerLive,
                                    onAlignSelected = actions.onAlignSelected,
                                    onUpdateCanvasDimensions = actions.onUpdateCanvasDimensions
                                )
                            }
                        }
                    }
                }

                if (isWideLayout) {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1.35f).fillMaxHeight()) {
                            ProCanvasWorkspace(
                                document = uiState.document,
                                selectedLayerId = uiState.selectedLayerId,
                                selectedLayerIds = uiState.selectedLayerIds,
                                snapGuidesEnabled = uiState.snapGuidesEnabled,
                                showBeforeComparison = uiState.showBeforeComparison,
                                viewportPanMode = viewportPanMode,
                                processingEngine = processingEngine,
                                onSelectLayer = actions.onSelectLayer,
                                onSnapshotUndo = actions.onSnapshotUndo,
                                onUpdateLayerLive = actions.onUpdateLayerLive,
                                onMoveSelectedLive = actions.onMoveMultiSelectedLive,
                                onToggleViewportPanMode = { viewportPanMode = !viewportPanMode }
                            )
                        }
                        dockAndInspector(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            ProCanvasWorkspace(
                                document = uiState.document,
                                selectedLayerId = uiState.selectedLayerId,
                                selectedLayerIds = uiState.selectedLayerIds,
                                snapGuidesEnabled = uiState.snapGuidesEnabled,
                                showBeforeComparison = uiState.showBeforeComparison,
                                viewportPanMode = viewportPanMode,
                                processingEngine = processingEngine,
                                onSelectLayer = actions.onSelectLayer,
                                onSnapshotUndo = actions.onSnapshotUndo,
                                onUpdateLayerLive = actions.onUpdateLayerLive,
                                onMoveSelectedLive = actions.onMoveMultiSelectedLive,
                                onToggleViewportPanMode = { viewportPanMode = !viewportPanMode }
                            )
                        }
                        dockAndInspector(Modifier.fillMaxWidth().height(250.dp))
                    }
                }

                if (uiState.isBusy) {
                    Card(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(16.dp)),
                        colors = CardDefaults.cardColors(containerColor = Color(0xEE0B0912))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Text(uiState.busyMessage, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    if (showAssetPicker) {
        AssetPickerDialog(
            assets = libraryAssets,
            onSelectAsset = {
                actions.onAddAssetLayer(it)
                showAssetPicker = false
            },
            onDismiss = { showAssetPicker = false }
        )
    }

    if (showBgAssetPicker) {
        AssetPickerDialog(
            assets = libraryAssets,
            onSelectAsset = {
                actions.onSetBackgroundFromAsset(it)
                showBgAssetPicker = false
            },
            onDismiss = { showBgAssetPicker = false }
        )
    }

    if (showBackgroundStudio && selectedLayer is DesignLayer.ImageLayer) {
        BackgroundStudioDialog(
            layer = selectedLayer,
            onAutoRemoveBg = { tol, feather ->
                actions.onRemoveBackground(settings.pieSettings.preferExternalAiWhenEnabled, tol, feather)
            },
            onApplyBrushEdits = { strokes, feather ->
                actions.onApplyBackgroundBrushStrokes(selectedLayer.id, strokes, feather)
            },
            onRestoreOriginal = { actions.onRestoreOriginalLayer(selectedLayer.id) },
            onDismiss = { showBackgroundStudio = false }
        )
    }

    if (showSmartWorkflow) {
        SmartWorkflowDialog(
            workflowState = uiState.smartWorkflow,
            templates = templates,
            useExternalAiDefault = settings.pieSettings.preferExternalAiWhenEnabled,
            onAnalyzeStep1 = actions.onStartSmartWorkflow,
            onToggleAsset = actions.onToggleWorkflowAsset,
            onBuildVariants = actions.onBuildWorkflowVariants,
            onSelectVariant = actions.onSelectWorkflowVariant,
            onLoadTemplate = actions.onLoadTemplate,
            onRollbackStage = actions.onRollbackWorkflowStage,
            onDismiss = { showSmartWorkflow = false }
        )
    }

    if (showCropDialog && selectedLayer is DesignLayer.ImageLayer) {
        CropLayerDialog(
            imagePath = selectedLayer.filePath,
            onApplyCrop = actions.onApplyCrop,
            onDismiss = { showCropDialog = false }
        )
    }

    if (showExportDialog) {
        ExportDesignDialog(
            initialWidth = uiState.document.canvasWidth,
            initialHeight = uiState.document.canvasHeight,
            defaultFormat = settings.defaultExportFormat,
            defaultQuality = settings.defaultExportQuality,
            defaultTransparent = settings.defaultTransparentExport || uiState.document.background.type == BackgroundType.TRANSPARENT,
            onExport = actions.onExport,
            onDismiss = { showExportDialog = false }
        )
    }

    if (showRenameDialog) {
        var draftTitle by remember { mutableStateOf(uiState.document.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Project Title") },
            text = {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    actions.onUpdateTitle(draftTitle)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }
}
