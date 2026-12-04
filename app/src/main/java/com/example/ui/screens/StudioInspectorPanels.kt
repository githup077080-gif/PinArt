package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignCenter
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BackgroundType
import com.example.model.CanvasBackground
import com.example.model.CanvasTexturePreset
import com.example.model.ColorAdjustments
import com.example.model.DesignDocument
import com.example.model.DesignFixAction
import com.example.model.DesignLayer
import com.example.model.ExportPreset
import com.example.model.LayerBlendMode
import com.example.model.LayerStyleEffects
import com.example.model.LightingEffectType
import com.example.model.StudioFilterPreset
import com.example.ui.theme.StudioFontOption
import com.example.ui.viewmodel.LayerAlignment
import com.example.ui.viewmodel.StudioUiState
import kotlin.math.roundToInt

private enum class ProEditSubTab(val label: String) {
    FILTERS("Filters"),
    TONE("Tone & EV"),
    CURVES_HSL("Curves & HSL"),
    FX("FX & Blur"),
    STYLE_3D("3D & Shadow")
}

@Composable
fun SmartPieInspectorPanel(
    uiState: StudioUiState,
    promptInput: String,
    useExternalTextAi: Boolean,
    selectedLayer: DesignLayer?,
    onPromptChange: (String) -> Unit,
    onToggleExternalTextAi: (Boolean) -> Unit,
    onOpenSmartWorkflow: () -> Unit,
    onRunPieCompose: (String, Boolean) -> Unit,
    onRunExternalImageAi: (String) -> Unit,
    onRunExternalAiEdit: (String) -> Unit,
    onApplyPieVisualFix: (DesignFixAction) -> Unit
) {
    var aiEditPrompt by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = promptInput,
                onValueChange = onPromptChange,
                label = { Text("PIE 2.0 Creative Prompt") },
                placeholder = { Text("e.g. Dark fantasy anime striker 2:3") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("studio_pie_prompt")
            )
            OutlinedButton(
                onClick = onOpenSmartWorkflow,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .testTag("studio_smart_workflow_btn")
            ) {
                Text("4-Step Flow")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enhance with External Text AI (if enabled)", style = MaterialTheme.typography.bodySmall)
            Switch(checked = useExternalTextAi, onCheckedChange = onToggleExternalTextAi)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    onRunPieCompose(
                        promptInput.ifBlank { "Futuristic electric purple studio pin 2:3" },
                        useExternalTextAi
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("studio_pie_compose_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Auto-Compose")
            }
            OutlinedButton(
                onClick = { onRunExternalImageAi(promptInput) },
                modifier = Modifier.weight(1f)
            ) {
                Text("External Image AI")
            }
        }

        uiState.balanceReport?.let { report ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "PIE Balance Score: ${report.overallScore}/100",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Free space ${(report.negativeSpaceRatio * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Text(report.diagnosticNote, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (uiState.visualFixes.isNotEmpty()) {
            Text("PIE One-Tap Enhancements", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(uiState.visualFixes, key = { it.id }) { fix ->
                    FilterChip(
                        selected = false,
                        onClick = { onApplyPieVisualFix(fix.actionType) },
                        label = { Text(fix.title) },
                        leadingIcon = { Icon(Icons.Filled.AutoFixHigh, null, Modifier.size(14.dp)) }
                    )
                }
            }
        }

        if (selectedLayer is DesignLayer.ImageLayer) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = aiEditPrompt,
                    onValueChange = { aiEditPrompt = it },
                    label = { Text("Remote AI Edit Selected Layer") },
                    placeholder = { Text("e.g. Cyberpunk neon armor") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onRunExternalAiEdit(aiEditPrompt) },
                    enabled = aiEditPrompt.isNotBlank()
                ) {
                    Text("Apply")
                }
            }
        }
    }
}

@Composable
fun LayersInspectorPanel(
    uiState: StudioUiState,
    onSelectLayer: (String?) -> Unit,
    onMoveLayerOrder: (String, Int) -> Unit,
    onDuplicateLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onDeleteSelectedLayers: () -> Unit,
    onAlignSelected: (LayerAlignment) -> Unit,
    onUpdateLayerCommitted: (String, (DesignLayer) -> DesignLayer) -> Unit,
    onUpdateBlendMode: (LayerBlendMode) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (uiState.document.layers.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No layers yet. Use Add or PIE AI to populate the canvas.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        // Alignment & Multi-Select Bar
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            item {
                IconButton(onClick = { onAlignSelected(LayerAlignment.LEFT) }) {
                    Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, "Align Left", Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = { onAlignSelected(LayerAlignment.CENTER_H) }) {
                    Icon(Icons.Filled.FormatAlignCenter, "Center Horizontally", Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = { onAlignSelected(LayerAlignment.RIGHT) }) {
                    Icon(Icons.AutoMirrored.Filled.FormatAlignRight, "Align Right", Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = { onAlignSelected(LayerAlignment.TOP) }) {
                    Icon(Icons.Filled.VerticalAlignTop, "Align Top", Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = { onAlignSelected(LayerAlignment.CENTER_V) }) {
                    Icon(Icons.Filled.VerticalAlignCenter, "Center Vertically", Modifier.size(18.dp))
                }
            }
            item {
                IconButton(onClick = { onAlignSelected(LayerAlignment.BOTTOM) }) {
                    Icon(Icons.Filled.VerticalAlignBottom, "Align Bottom", Modifier.size(18.dp))
                }
            }
            if (uiState.selectedLayerIds.size > 1) {
                item {
                    OutlinedButton(onClick = onDeleteSelectedLayers) {
                        Text("Delete (${uiState.selectedLayerIds.size})")
                    }
                }
            }
        }

        val activeLayer = uiState.document.layers.firstOrNull { it.id == uiState.selectedLayerId }
        if (activeLayer != null) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LayerBlendMode.entries) { bm ->
                    FilterChip(
                        selected = activeLayer.blendMode == bm,
                        onClick = { onUpdateBlendMode(bm) },
                        label = { Text(bm.displayName) }
                    )
                }
            }
        }

        uiState.document.layers.asReversed().forEach { layer ->
            val isSelected = layer.id == uiState.selectedLayerId || layer.id in uiState.selectedLayerIds
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectLayer(layer.id) },
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = layer.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${layer.blendMode.displayName} • ${(layer.opacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onMoveLayerOrder(layer.id, 1) }) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Bring Forward", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onMoveLayerOrder(layer.id, -1) }) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Send Backward", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onDuplicateLayer(layer.id) }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate Layer", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = {
                        onUpdateLayerCommitted(layer.id) { l ->
                            when (l) {
                                is DesignLayer.ImageLayer -> l.copy(isVisible = !l.isVisible)
                                is DesignLayer.TextLayer -> l.copy(isVisible = !l.isVisible)
                                is DesignLayer.EffectLayer -> l.copy(isVisible = !l.isVisible)
                            }
                        }
                    }) {
                        Icon(
                            if (layer.isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = "Toggle Visibility",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = {
                        onUpdateLayerCommitted(layer.id) { l ->
                            when (l) {
                                is DesignLayer.ImageLayer -> l.copy(isLocked = !l.isLocked)
                                is DesignLayer.TextLayer -> l.copy(isLocked = !l.isLocked)
                                is DesignLayer.EffectLayer -> l.copy(isLocked = !l.isLocked)
                            }
                        }
                    }) {
                        Icon(
                            if (layer.isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                            contentDescription = "Toggle Lock",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { onDeleteLayer(layer.id) }) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Layer", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AddInspectorPanel(
    onOpenAssetPicker: () -> Unit,
    onLaunchMultiPhotoPicker: () -> Unit,
    onAddTextLayer: (String) -> Unit,
    onAddEffectLayer: (LightingEffectType) -> Unit,
    onOpenBgAssetPicker: () -> Unit,
    onLaunchBgPhotoPicker: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onOpenAssetPicker,
                modifier = Modifier
                    .weight(1f)
                    .testTag("studio_add_asset_button")
            ) {
                Icon(Icons.Filled.Collections, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Asset Library")
            }
            OutlinedButton(
                onClick = onLaunchMultiPhotoPicker,
                modifier = Modifier
                    .weight(1f)
                    .testTag("studio_batch_photo_picker_btn")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import Photos")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onAddTextLayer("PINART PRO") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("studio_add_text_button")
            ) {
                Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Text")
            }
            OutlinedButton(onClick = onOpenBgAssetPicker, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("BG Library")
            }
        }

        OutlinedButton(onClick = onLaunchBgPhotoPicker, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Choose Canvas Background Image from Phone")
        }

        Text("Lighting & Atmospheric Overlays", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LightingEffectType.entries) { eff ->
                OutlinedButton(onClick = { onAddEffectLayer(eff) }) {
                    Icon(Icons.Filled.Flare, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(eff.displayName)
                }
            }
        }
    }
}

@Composable
fun BgStudioInspectorPanel(
    selectedLayer: DesignLayer?,
    document: DesignDocument,
    onOpenBackgroundStudio: () -> Unit,
    onQuickAutoRemoveBg: () -> Unit,
    onOpenCrop: () -> Unit,
    onRestoreOriginal: (String) -> Unit,
    onUpdateBackground: (CanvasBackground) -> Unit,
    onOpenBgAssetPicker: () -> Unit,
    onLaunchBgPhotoPicker: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (selectedLayer is DesignLayer.ImageLayer) {
            Text("Subject Cutout & Masking (${selectedLayer.name})", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenBackgroundStudio,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("studio_open_bg_brush_btn")
                ) {
                    Icon(Icons.Filled.Brush, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Brush & Mask Studio")
                }
                OutlinedButton(
                    onClick = onQuickAutoRemoveBg,
                    modifier = Modifier.testTag("studio_remove_bg_button")
                ) {
                    Icon(Icons.Filled.AutoFixHigh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Isolate")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onOpenCrop,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("studio_crop_button")
                ) {
                    Icon(Icons.Filled.Crop, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Crop Layer")
                }
                if (selectedLayer.originalFilePath != null) {
                    OutlinedButton(onClick = { onRestoreOriginal(selectedLayer.id) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Restore, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore Raw")
                    }
                }
            }
            HorizontalDivider()
        }

        Text("Canvas Background Replacement", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = document.background.type == BackgroundType.TRANSPARENT,
                    onClick = { onUpdateBackground(document.background.copy(type = BackgroundType.TRANSPARENT)) },
                    label = { Text("Transparent") }
                )
            }
            item {
                FilterChip(
                    selected = document.background.type == BackgroundType.SOLID,
                    onClick = { onUpdateBackground(document.background.copy(type = BackgroundType.SOLID)) },
                    label = { Text("Solid") }
                )
            }
            item {
                FilterChip(
                    selected = document.background.type == BackgroundType.GRADIENT,
                    onClick = { onUpdateBackground(document.background.copy(type = BackgroundType.GRADIENT)) },
                    label = { Text("Gradient") }
                )
            }
            item {
                FilterChip(
                    selected = document.background.type == BackgroundType.TEXTURE,
                    onClick = {
                        val tex = if (document.background.texturePreset == CanvasTexturePreset.NONE) CanvasTexturePreset.CYBER_GRID else document.background.texturePreset
                        onUpdateBackground(document.background.copy(type = BackgroundType.TEXTURE, texturePreset = tex))
                    },
                    label = { Text("Texture") }
                )
            }
            item {
                FilterChip(
                    selected = document.background.type == BackgroundType.IMAGE,
                    onClick = onOpenBgAssetPicker,
                    label = { Text("Library Image") }
                )
            }
        }

        if (document.background.type == BackgroundType.TEXTURE) {
            Text("Surface Texture", style = MaterialTheme.typography.labelSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CanvasTexturePreset.entries.filter { it != CanvasTexturePreset.NONE }) { tex ->
                    FilterChip(
                        selected = document.background.texturePreset == tex,
                        onClick = { onUpdateBackground(document.background.copy(type = BackgroundType.TEXTURE, texturePreset = tex)) },
                        label = { Text(tex.displayName) }
                    )
                }
            }
        }

        if (document.background.type == BackgroundType.IMAGE) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenBgAssetPicker, modifier = Modifier.weight(1f)) {
                    Text("Pick From Library")
                }
                OutlinedButton(onClick = onLaunchBgPhotoPicker, modifier = Modifier.weight(1f)) {
                    Text("Pick From Phone")
                }
            }
        }

        if (document.background.type != BackgroundType.TRANSPARENT && document.background.type != BackgroundType.IMAGE) {
            Text("Primary Backdrop Color", style = MaterialTheme.typography.labelSmall)
            ColorSwatchRow(
                selectedHex = document.background.primaryColorHex,
                onSelect = { onUpdateBackground(document.background.copy(primaryColorHex = it)) }
            )
        }
        if (document.background.type == BackgroundType.GRADIENT || document.background.type == BackgroundType.TEXTURE) {
            Text("Secondary Gradient Color", style = MaterialTheme.typography.labelSmall)
            ColorSwatchRow(
                selectedHex = document.background.secondaryColorHex,
                onSelect = { onUpdateBackground(document.background.copy(secondaryColorHex = it)) }
            )
        }
    }
}

@Composable
fun ProAdjustFxInspectorPanel(
    layer: DesignLayer?,
    onUpdateLayerLive: (String, (DesignLayer) -> DesignLayer) -> Unit,
    onUpdateLayerCommitted: (String, (DesignLayer) -> DesignLayer) -> Unit,
    onUpdateColorAdjustments: (ColorAdjustments) -> Unit,
    onUpdateStyleEffects: (LayerStyleEffects) -> Unit,
    onApplyFilterPreset: (StudioFilterPreset) -> Unit
) {
    if (layer == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Tap any layer on the canvas or Layers tab to edit.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    var subTab by remember { mutableStateOf(ProEditSubTab.FILTERS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when (layer) {
            is DesignLayer.ImageLayer -> {
                val adj = layer.adjustments
                val fx = layer.styleEffects

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProEditSubTab.entries) { tab ->
                        FilterChip(
                            selected = subTab == tab,
                            onClick = { subTab = tab },
                            label = { Text(tab.label) }
                        )
                    }
                }

                when (subTab) {
                    ProEditSubTab.FILTERS -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Artistic & Pro Filters", style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = {
                                onUpdateColorAdjustments(ColorAdjustments())
                                onUpdateStyleEffects(LayerStyleEffects())
                            }) { Text("Reset All") }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(StudioFilterPreset.entries) { preset ->
                                FilterChip(
                                    selected = adj.filterPreset == preset,
                                    onClick = { onApplyFilterPreset(preset) },
                                    label = { Text(preset.displayName) }
                                )
                            }
                        }
                    }

                    ProEditSubTab.TONE -> {
                        LabeledSlider("Brightness", adj.brightness, -80f..80f, "${adj.brightness.roundToInt()}") {
                            onUpdateColorAdjustments(adj.copy(brightness = it))
                        }
                        LabeledSlider("Contrast", adj.contrast, 0.5f..1.8f, String.format("%.2f", adj.contrast)) {
                            onUpdateColorAdjustments(adj.copy(contrast = it))
                        }
                        LabeledSlider("Saturation", adj.saturation, 0f..2f, String.format("%.2f", adj.saturation)) {
                            onUpdateColorAdjustments(adj.copy(saturation = it))
                        }
                        LabeledSlider("Warmth", adj.warmth, -45f..45f, "${adj.warmth.roundToInt()}") {
                            onUpdateColorAdjustments(adj.copy(warmth = it))
                        }
                        LabeledSlider("Exposure (EV)", adj.exposure, -1.8f..1.8f, String.format("%+.2f", adj.exposure)) {
                            onUpdateColorAdjustments(adj.copy(exposure = it))
                        }
                        LabeledSlider("Gamma", adj.gamma, 0.5f..2.0f, String.format("%.2f", adj.gamma)) {
                            onUpdateColorAdjustments(adj.copy(gamma = it))
                        }
                    }

                    ProEditSubTab.CURVES_HSL -> {
                        Text("Tone Curves", style = MaterialTheme.typography.labelLarge)
                        LabeledSlider("Shadows", adj.curvesShadow, -0.45f..0.45f, String.format("%+.2f", adj.curvesShadow)) {
                            onUpdateColorAdjustments(adj.copy(curvesShadow = it))
                        }
                        LabeledSlider("Midtones", adj.curvesMidtone, -0.45f..0.45f, String.format("%+.2f", adj.curvesMidtone)) {
                            onUpdateColorAdjustments(adj.copy(curvesMidtone = it))
                        }
                        LabeledSlider("Highlights", adj.curvesHighlight, -0.45f..0.45f, String.format("%+.2f", adj.curvesHighlight)) {
                            onUpdateColorAdjustments(adj.copy(curvesHighlight = it))
                        }
                        Text("HSL & Color Balance", style = MaterialTheme.typography.labelLarge)
                        LabeledSlider("Hue Shift", adj.hslHueShift, -180f..180f, "${adj.hslHueShift.roundToInt()}°") {
                            onUpdateColorAdjustments(adj.copy(hslHueShift = it))
                        }
                        LabeledSlider("HSL Saturation", adj.hslSaturation, -0.8f..0.8f, String.format("%+.2f", adj.hslSaturation)) {
                            onUpdateColorAdjustments(adj.copy(hslSaturation = it))
                        }
                        LabeledSlider("HSL Lightness", adj.hslLightness, -0.4f..0.4f, String.format("%+.2f", adj.hslLightness)) {
                            onUpdateColorAdjustments(adj.copy(hslLightness = it))
                        }
                        LabeledSlider("Red Balance", adj.colorBalanceRed, -35f..35f, "${adj.colorBalanceRed.roundToInt()}") {
                            onUpdateColorAdjustments(adj.copy(colorBalanceRed = it))
                        }
                        LabeledSlider("Green Balance", adj.colorBalanceGreen, -35f..35f, "${adj.colorBalanceGreen.roundToInt()}") {
                            onUpdateColorAdjustments(adj.copy(colorBalanceGreen = it))
                        }
                        LabeledSlider("Blue Balance", adj.colorBalanceBlue, -35f..35f, "${adj.colorBalanceBlue.roundToInt()}") {
                            onUpdateColorAdjustments(adj.copy(colorBalanceBlue = it))
                        }
                    }

                    ProEditSubTab.FX -> {
                        LabeledSlider("Gaussian Blur", adj.blurRadius, 0f..14f, "${adj.blurRadius.roundToInt()}px") {
                            onUpdateColorAdjustments(adj.copy(blurRadius = it))
                        }
                        LabeledSlider("Unsharp Sharpen", adj.sharpenAmount, 0f..2f, String.format("%.2f", adj.sharpenAmount)) {
                            onUpdateColorAdjustments(adj.copy(sharpenAmount = it))
                        }
                        LabeledSlider("Neon Glow", adj.glowIntensity, 0f..1f, "${(adj.glowIntensity * 100).roundToInt()}%") {
                            onUpdateColorAdjustments(adj.copy(glowIntensity = it))
                        }
                        LabeledSlider("Highlight Bloom", adj.bloomIntensity, 0f..1f, "${(adj.bloomIntensity * 100).roundToInt()}%") {
                            onUpdateColorAdjustments(adj.copy(bloomIntensity = it))
                        }
                        LabeledSlider("Layer Vignette", adj.vignetteIntensity, 0f..1f, "${(adj.vignetteIntensity * 100).roundToInt()}%") {
                            onUpdateColorAdjustments(adj.copy(vignetteIntensity = it))
                        }
                        LabeledSlider("Film Grain", adj.grainIntensity, 0f..1f, "${(adj.grainIntensity * 100).roundToInt()}%") {
                            onUpdateColorAdjustments(adj.copy(grainIntensity = it))
                        }
                    }

                    ProEditSubTab.STYLE_3D -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = fx.dropShadowEnabled,
                                onClick = { onUpdateStyleEffects(fx.copy(dropShadowEnabled = !fx.dropShadowEnabled)) },
                                label = { Text("Drop Shadow") }
                            )
                            FilterChip(
                                selected = fx.strokeEnabled,
                                onClick = { onUpdateStyleEffects(fx.copy(strokeEnabled = !fx.strokeEnabled)) },
                                label = { Text("Outline Stroke") }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onUpdateStyleEffects(fx.copy(flipHorizontal = !fx.flipHorizontal)) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Flip, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (fx.flipHorizontal) "Flip H: ON" else "Flip H")
                            }
                            OutlinedButton(
                                onClick = { onUpdateStyleEffects(fx.copy(flipVertical = !fx.flipVertical)) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (fx.flipVertical) "Flip V: ON" else "Flip V")
                            }
                        }
                        if (fx.strokeEnabled) {
                            Text("Stroke Color", style = MaterialTheme.typography.labelSmall)
                            ColorSwatchRow(
                                selectedHex = fx.strokeColorHex,
                                onSelect = { onUpdateStyleEffects(fx.copy(strokeColorHex = it)) }
                            )
                            LabeledSlider("Stroke Width", fx.strokeWidth, 2f..18f, "${fx.strokeWidth.roundToInt()}px") {
                                onUpdateStyleEffects(fx.copy(strokeWidth = it))
                            }
                        }
                        LabeledSlider("3D Extrude Depth", fx.effect3dDepth, 0f..1f, "${(fx.effect3dDepth * 100).roundToInt()}%") {
                            onUpdateStyleEffects(fx.copy(effect3dDepth = it))
                        }
                        LabeledSlider("3D Tilt X", fx.perspectiveX, -32f..32f, "${fx.perspectiveX.roundToInt()}°") {
                            onUpdateStyleEffects(fx.copy(perspectiveX = it))
                        }
                        LabeledSlider("3D Tilt Y", fx.perspectiveY, -32f..32f, "${fx.perspectiveY.roundToInt()}°") {
                            onUpdateStyleEffects(fx.copy(perspectiveY = it))
                        }
                    }
                }
            }

            is DesignLayer.TextLayer -> {
                OutlinedTextField(
                    value = layer.text,
                    onValueChange = { txt ->
                        onUpdateLayerLive(layer.id) { (it as DesignLayer.TextLayer).copy(text = txt) }
                    },
                    label = { Text("Text Content") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Font Family", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StudioFontOption.entries) { opt ->
                        FilterChip(
                            selected = layer.fontId == opt.id,
                            onClick = {
                                onUpdateLayerCommitted(layer.id) { (it as DesignLayer.TextLayer).copy(fontId = opt.id) }
                            },
                            label = { Text(opt.displayName) }
                        )
                    }
                }
                Text("Text Color", style = MaterialTheme.typography.labelSmall)
                ColorSwatchRow(
                    selectedHex = layer.colorHex,
                    onSelect = { hex ->
                        onUpdateLayerCommitted(layer.id) { (it as DesignLayer.TextLayer).copy(colorHex = hex) }
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = layer.useGradient,
                        onClick = { onUpdateLayerCommitted(layer.id) { (it as DesignLayer.TextLayer).copy(useGradient = !layer.useGradient) } },
                        label = { Text("Gradient") }
                    )
                    FilterChip(
                        selected = layer.shadowEnabled,
                        onClick = { onUpdateLayerCommitted(layer.id) { (it as DesignLayer.TextLayer).copy(shadowEnabled = !layer.shadowEnabled) } },
                        label = { Text("Shadow") }
                    )
                    FilterChip(
                        selected = layer.outlineEnabled,
                        onClick = { onUpdateLayerCommitted(layer.id) { (it as DesignLayer.TextLayer).copy(outlineEnabled = !layer.outlineEnabled) } },
                        label = { Text("Outline") }
                    )
                }
                if (layer.useGradient) {
                    Text("Gradient End Color", style = MaterialTheme.typography.labelSmall)
                    ColorSwatchRow(
                        selectedHex = layer.gradientEndColorHex,
                        onSelect = { hex ->
                            onUpdateLayerCommitted(layer.id) { (it as DesignLayer.TextLayer).copy(gradientEndColorHex = hex) }
                        }
                    )
                }
                LabeledSlider("Font Size", layer.fontSizeSp, 14f..76f, "${layer.fontSizeSp.roundToInt()}sp") { sz ->
                    onUpdateLayerLive(layer.id) { (it as DesignLayer.TextLayer).copy(fontSizeSp = sz) }
                }
                LabeledSlider("3D Text Depth", layer.effect3dDepth, 0f..1f, "${(layer.effect3dDepth * 100).roundToInt()}%") { d ->
                    onUpdateLayerLive(layer.id) { (it as DesignLayer.TextLayer).copy(effect3dDepth = d) }
                }
                LabeledSlider("Rotation", layer.rotationDeg, -180f..180f, "${layer.rotationDeg.roundToInt()}°") { r ->
                    onUpdateLayerLive(layer.id) { (it as DesignLayer.TextLayer).copy(rotationDeg = r) }
                }
            }

            is DesignLayer.EffectLayer -> {
                Text("${layer.effectType.displayName} Color", style = MaterialTheme.typography.labelLarge)
                ColorSwatchRow(
                    selectedHex = layer.colorHex,
                    onSelect = { hex ->
                        onUpdateLayerCommitted(layer.id) { (it as DesignLayer.EffectLayer).copy(colorHex = hex) }
                    }
                )
                LabeledSlider("Intensity", layer.intensity, 0.1f..1f, "${(layer.intensity * 100).roundToInt()}%") { v ->
                    onUpdateLayerLive(layer.id) { (it as DesignLayer.EffectLayer).copy(intensity = v) }
                }
                LabeledSlider("Opacity", layer.opacity, 0.1f..1f, "${(layer.opacity * 100).roundToInt()}%") { v ->
                    onUpdateLayerLive(layer.id) { (it as DesignLayer.EffectLayer).copy(opacity = v) }
                }
            }
        }
    }
}

@Composable
fun TransformAndCanvasInspectorPanel(
    document: DesignDocument,
    selectedLayer: DesignLayer?,
    onUpdateLayerLive: (String, (DesignLayer) -> DesignLayer) -> Unit,
    onAlignSelected: (LayerAlignment) -> Unit,
    onUpdateCanvasDimensions: (ExportPreset, Int, Int) -> Unit
) {
    var customW by remember(document.canvasWidth) { mutableStateOf(document.canvasWidth.toString()) }
    var customH by remember(document.canvasHeight) { mutableStateOf(document.canvasHeight.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (selectedLayer != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Transform: ${selectedLayer.name}", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                TextButton(onClick = {
                    onAlignSelected(LayerAlignment.CENTER_H)
                    onAlignSelected(LayerAlignment.CENTER_V)
                }) { Text("Center") }
            }
            LabeledSlider("Scale", selectedLayer.scale, 0.25f..3.0f, "${(selectedLayer.scale * 100).roundToInt()}%") { s ->
                onUpdateLayerLive(selectedLayer.id) { l ->
                    when (l) {
                        is DesignLayer.ImageLayer -> l.copy(scale = s)
                        is DesignLayer.TextLayer -> l.copy(scale = s)
                        is DesignLayer.EffectLayer -> l.copy(scale = s)
                    }
                }
            }
            LabeledSlider("Rotate", selectedLayer.rotationDeg, -180f..180f, "${selectedLayer.rotationDeg.roundToInt()}°") { r ->
                onUpdateLayerLive(selectedLayer.id) { l ->
                    when (l) {
                        is DesignLayer.ImageLayer -> l.copy(rotationDeg = r)
                        is DesignLayer.TextLayer -> l.copy(rotationDeg = r)
                        is DesignLayer.EffectLayer -> l.copy(rotationDeg = r)
                    }
                }
            }
            LabeledSlider("Opacity", selectedLayer.opacity, 0.05f..1f, "${(selectedLayer.opacity * 100).roundToInt()}%") { a ->
                onUpdateLayerLive(selectedLayer.id) { l ->
                    when (l) {
                        is DesignLayer.ImageLayer -> l.copy(opacity = a)
                        is DesignLayer.TextLayer -> l.copy(opacity = a)
                        is DesignLayer.EffectLayer -> l.copy(opacity = a)
                    }
                }
            }
            LabeledSlider("Position X", selectedLayer.xFraction, 0f..1f, "${(selectedLayer.xFraction * 100).roundToInt()}%") { x ->
                onUpdateLayerLive(selectedLayer.id) { l ->
                    when (l) {
                        is DesignLayer.ImageLayer -> l.copy(xFraction = x)
                        is DesignLayer.TextLayer -> l.copy(xFraction = x)
                        is DesignLayer.EffectLayer -> l.copy(xFraction = x)
                    }
                }
            }
            LabeledSlider("Position Y", selectedLayer.yFraction, 0f..1f, "${(selectedLayer.yFraction * 100).roundToInt()}%") { y ->
                onUpdateLayerLive(selectedLayer.id) { l ->
                    when (l) {
                        is DesignLayer.ImageLayer -> l.copy(yFraction = y)
                        is DesignLayer.TextLayer -> l.copy(yFraction = y)
                        is DesignLayer.EffectLayer -> l.copy(yFraction = y)
                    }
                }
            }
            HorizontalDivider()
        }

        Text("Canvas Aspect & Size Presets", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ExportPreset.entries.filter { it != ExportPreset.CUSTOM }) { preset ->
                FilterChip(
                    selected = document.canvasWidth == preset.width && document.canvasHeight == preset.height,
                    onClick = { onUpdateCanvasDimensions(preset, preset.width, preset.height) },
                    label = { Text("${preset.qualityLabel} ${preset.width}×${preset.height}") }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = customW,
                onValueChange = { customW = it.filter(Char::isDigit) },
                label = { Text("W") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = customH,
                onValueChange = { customH = it.filter(Char::isDigit) },
                label = { Text("H") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                val w = customW.toIntOrNull() ?: document.canvasWidth
                val h = customH.toIntOrNull() ?: document.canvasHeight
                onUpdateCanvasDimensions(ExportPreset.CUSTOM, w, h)
            }) { Text("Set") }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    formattedValue: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(formattedValue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValueChange, valueRange = range)
    }
}
