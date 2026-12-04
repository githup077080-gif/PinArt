package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.DesignLayer
import com.example.processing.BrushStroke
import com.example.processing.BrushStrokePoint
import com.example.processing.StudioBrushMode
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive Background Studio Editor:
 * - Finger-painted Eraser Brush, Restore Brush (from original image), & Smart Object Heal
 * - Adjustable brush size, edge softness, auto-cutout tolerance, and edge feathering
 */
@Composable
fun BackgroundStudioDialog(
    layer: DesignLayer.ImageLayer,
    onAutoRemoveBg: (tolerance: Float, featherPx: Float) -> Unit,
    onApplyBrushEdits: (strokes: List<BrushStroke>, featherPx: Float) -> Unit,
    onRestoreOriginal: () -> Unit,
    onDismiss: () -> Unit
) {
    var brushMode by remember { mutableStateOf(StudioBrushMode.ERASER) }
    var brushRadius by remember { mutableFloatStateOf(0.05f) }
    var tolerance by remember { mutableFloatStateOf(42f) }
    var featherPx by remember { mutableFloatStateOf(layer.edgeFeatherPx.coerceAtLeast(2f)) }
    val strokes = remember { mutableStateListOf<BrushStroke>() }
    var activePoints by remember { mutableStateOf<List<BrushStrokePoint>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Background & Mask Studio") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    CheckerboardBackground(Modifier.fillMaxSize())
                    AsyncImage(
                        model = File(layer.filePath),
                        contentDescription = "Mask editor canvas",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(brushMode, brushRadius) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val pt = BrushStrokePoint(
                                            (start.x / max(1f, size.width.toFloat())).coerceIn(0f, 1f),
                                            (start.y / max(1f, size.height.toFloat())).coerceIn(0f, 1f)
                                        )
                                        activePoints = listOf(pt)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pt = BrushStrokePoint(
                                            (change.position.x / max(1f, size.width.toFloat())).coerceIn(0f, 1f),
                                            (change.position.y / max(1f, size.height.toFloat())).coerceIn(0f, 1f)
                                        )
                                        activePoints = activePoints + pt
                                    },
                                    onDragEnd = {
                                        if (activePoints.isNotEmpty()) {
                                            strokes += BrushStroke(
                                                mode = brushMode,
                                                points = activePoints,
                                                radiusFraction = brushRadius,
                                                softness = 0.45f
                                            )
                                            activePoints = emptyList()
                                        }
                                    }
                                )
                            }
                    ) {
                        val allStrokes = strokes + if (activePoints.isNotEmpty()) {
                            listOf(BrushStroke(brushMode, activePoints, brushRadius))
                        } else emptyList()

                        allStrokes.forEach { stroke ->
                            val rPx = (stroke.radiusFraction * minOf(size.width, size.height)).coerceAtLeast(6f)
                            val strokeColor = when (stroke.mode) {
                                StudioBrushMode.ERASER -> Color(0x88EF4444)
                                StudioBrushMode.RESTORE -> Color(0x8810B981)
                                StudioBrushMode.SMART_HEAL -> Color(0x8822D3EE)
                            }
                            stroke.points.forEach { pt ->
                                drawCircle(
                                    color = strokeColor,
                                    radius = rPx,
                                    center = Offset(pt.xFraction * size.width, pt.yFraction * size.height)
                                )
                            }
                        }
                    }
                }

                // Tool selection
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = brushMode == StudioBrushMode.ERASER,
                        onClick = { brushMode = StudioBrushMode.ERASER },
                        label = { Text("Eraser") },
                        leadingIcon = { Icon(Icons.Filled.Brush, null, Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = brushMode == StudioBrushMode.RESTORE,
                        onClick = { brushMode = StudioBrushMode.RESTORE },
                        label = { Text("Restore") },
                        leadingIcon = { Icon(Icons.Filled.Restore, null, Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = brushMode == StudioBrushMode.SMART_HEAL,
                        onClick = { brushMode = StudioBrushMode.SMART_HEAL },
                        label = { Text("Smart Heal") },
                        leadingIcon = { Icon(Icons.Filled.Healing, null, Modifier.size(16.dp)) }
                    )
                }

                Text("Brush Size: ${(brushRadius * 100).roundToInt()}%  •  Strokes: ${strokes.size}", style = MaterialTheme.typography.labelSmall)
                Slider(value = brushRadius, onValueChange = { brushRadius = it }, valueRange = 0.02f..0.14f)

                Text("Edge Feathering: ${String.format("%.1f", featherPx)}px  •  Auto Cutout Tol: ${tolerance.roundToInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(value = featherPx, onValueChange = { featherPx = it }, valueRange = 0f..8f)
                Slider(value = tolerance, onValueChange = { tolerance = it }, valueRange = 18f..85f)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onAutoRemoveBg(tolerance, featherPx)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).testTag("bg_studio_auto_isolate_btn")
                    ) {
                        Icon(Icons.Filled.AutoFixHigh, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Auto Isolate")
                    }
                    OutlinedButton(
                        onClick = {
                            if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                        },
                        enabled = strokes.isNotEmpty()
                    ) { Text("Undo Stroke") }
                }

                if (layer.originalFilePath != null) {
                    TextButton(onClick = {
                        onRestoreOriginal()
                        onDismiss()
                    }) {
                        Text("Restore Original Untouched Image")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApplyBrushEdits(strokes.toList(), featherPx)
                    onDismiss()
                },
                modifier = Modifier.testTag("bg_studio_apply_btn")
            ) {
                Text("Apply Mask")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
