package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.CompositionVariant
import com.example.model.DesignTemplatePreset
import com.example.model.SmartWorkflowStage
import com.example.ui.viewmodel.SmartWorkflowUiState
import java.io.File

/**
 * Guided Smart Design Workflow powered by PIE 2.0:
 * Step 1: Enter prompt / brief -> Missing details suggestions & structured spec
 * Step 2: Review & toggle matched stickers/assets
 * Step 3: Pick from multi-variant balanced compositions -> Open in Pro Editor
 */
@Composable
fun SmartWorkflowDialog(
    workflowState: SmartWorkflowUiState,
    templates: List<DesignTemplatePreset>,
    useExternalAiDefault: Boolean,
    onAnalyzeStep1: (String, Boolean) -> Unit,
    onToggleAsset: (String) -> Unit,
    onBuildVariants: () -> Unit,
    onSelectVariant: (CompositionVariant) -> Unit,
    onLoadTemplate: (DesignTemplatePreset) -> Unit,
    onRollbackStage: (SmartWorkflowStage) -> Unit,
    onDismiss: () -> Unit
) {
    var promptDraft by remember(workflowState.promptInput) { mutableStateOf(workflowState.promptInput) }
    var useExternalAi by remember { mutableStateOf(useExternalAiDefault) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PIE 2.0 Smart Design Workflow") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Stage breadcrumbs allowing rollback
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SmartWorkflowStage.entries.take(3)) { st ->
                        val active = workflowState.stage == st
                        val reachable = st.stepIndex <= workflowState.stage.stepIndex
                        FilterChip(
                            selected = active,
                            enabled = reachable,
                            onClick = { onRollbackStage(st) },
                            label = { Text("${st.stepIndex}. ${st.label}") }
                        )
                    }
                }

                when (workflowState.stage) {
                    SmartWorkflowStage.PROMPT_AND_BRIEF, SmartWorkflowStage.STUDIO_READY -> {
                        OutlinedTextField(
                            value = promptDraft,
                            onValueChange = { promptDraft = it },
                            label = { Text("Describe Your Design") },
                            placeholder = { Text("e.g. Dark fantasy anime striker neon purple 2:3") },
                            modifier = Modifier.fillMaxWidth().testTag("smart_workflow_prompt")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enhance with External LLM (if configured)", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = useExternalAi, onCheckedChange = { useExternalAi = it })
                        }
                        Text("Starter Templates", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(templates) { tpl ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onLoadTemplate(tpl)
                                        onDismiss()
                                    },
                                    label = { Text(tpl.name) }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                onAnalyzeStep1(
                                    promptDraft.ifBlank { "Futuristic electric purple studio poster 2:3" },
                                    useExternalAi
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("smart_workflow_step1_btn")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analyze Intent & Match Assets")
                        }
                    }

                    SmartWorkflowStage.ASSET_MATCHING -> {
                        val analysis = workflowState.analysis
                        if (analysis != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "Category: ${analysis.primaryCategory.displayName} • Mood: ${analysis.mood}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        "Style: ${analysis.styles.joinToString()} • ${analysis.targetWidth}×${analysis.targetHeight}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            if (analysis.missingDetailSuggestions.isNotEmpty()) {
                                Text("PIE Refinement Hints (Tap to add)", style = MaterialTheme.typography.labelMedium)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(analysis.missingDetailSuggestions) { hint ->
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                val keyword = hint.substringAfter(":").substringBefore(",").replace("'", "").trim()
                                                promptDraft = "$promptDraft $keyword".trim()
                                                onAnalyzeStep1(promptDraft, useExternalAi)
                                            },
                                            label = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        )
                                    }
                                }
                            }
                        }

                        Text("Select Assets & Stickers (${workflowState.selectedAssetIds.size} selected)", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(workflowState.matchedAssets, key = { it.id }) { item ->
                                val picked = item.id in workflowState.selectedAssetIds
                                Card(
                                    modifier = Modifier
                                        .width(104.dp)
                                        .clickable { onToggleAsset(item.id) }
                                        .then(
                                            if (picked) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                            else Modifier
                                        ),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(Modifier.padding(6.dp)) {
                                        Box(Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(8.dp))) {
                                            if (item.isTransparent) CheckerboardBackground(Modifier.fillMaxSize())
                                            AsyncImage(
                                                model = File(item.filePath),
                                                contentDescription = item.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Fit
                                            )
                                            if (picked) {
                                                Icon(
                                                    Icons.Filled.CheckCircle,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.align(Alignment.TopEnd).size(18.dp)
                                                )
                                            }
                                        }
                                        Text(item.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onBuildVariants,
                            modifier = Modifier.fillMaxWidth().testTag("smart_workflow_step2_btn")
                        ) {
                            Text("Generate Balanced Layouts →")
                        }
                    }

                    SmartWorkflowStage.COMPOSITION_VARIANTS -> {
                        Text("Pick a Composition Variant", style = MaterialTheme.typography.labelLarge)
                        workflowState.variants.forEach { variant ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectVariant(variant)
                                        onDismiss()
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(variant.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            "Balance ${variant.balanceReport.overallScore}/100",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(variant.rationale, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${variant.document.layers.size} layers • ${variant.balanceReport.diagnosticNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
