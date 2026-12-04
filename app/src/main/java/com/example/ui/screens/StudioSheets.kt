package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.AssetEntity
import com.example.model.CropRect
import com.example.model.ExportPreset
import com.example.model.ImageFormat
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AssetPickerDialog(
    assets: List<AssetEntity>,
    onSelectAsset: (AssetEntity) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Asset from Library") },
        text = {
            if (assets.isEmpty()) {
                Text("No local assets available yet. Download from Explore or import via Photo Picker.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(assets, key = { it.id }) { asset ->
                        Card(
                            modifier = Modifier.clickable { onSelectAsset(asset) },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                ) {
                                    if (asset.isTransparent) CheckerboardBackground(Modifier.matchParentSize())
                                    AsyncImage(
                                        model = File(asset.filePath),
                                        contentDescription = asset.title,
                                        modifier = Modifier.matchParentSize().padding(6.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                Text(
                                    text = asset.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(8.dp)
                                )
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

@Composable
fun CropLayerDialog(
    imagePath: String,
    onApplyCrop: (CropRect) -> Unit,
    onDismiss: () -> Unit
) {
    var left by remember { mutableFloatStateOf(0f) }
    var top by remember { mutableFloatStateOf(0f) }
    var right by remember { mutableFloatStateOf(1f) }
    var bottom by remember { mutableFloatStateOf(1f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crop Image Layer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    CheckerboardBackground(Modifier.matchParentSize())
                    AsyncImage(
                        model = File(imagePath),
                        contentDescription = "Crop preview",
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Fit
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { left = 0f; top = 0f; right = 1f; bottom = 1f },
                            label = { Text("Full") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { left = 0.16f; top = 0f; right = 0.84f; bottom = 1f },
                            label = { Text("2:3 Pin") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { left = 0.12f; top = 0.12f; right = 0.88f; bottom = 0.88f },
                            label = { Text("Center Focus") }
                        )
                    }
                }
                Text("Left ${(left * 100).roundToInt()}% — Right ${(right * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(value = left, onValueChange = { left = it.coerceAtMost(right - 0.15f) }, valueRange = 0f..0.7f)
                Slider(value = right, onValueChange = { right = it.coerceAtLeast(left + 0.15f) }, valueRange = 0.3f..1f)
                Text("Top ${(top * 100).roundToInt()}% — Bottom ${(bottom * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(value = top, onValueChange = { top = it.coerceAtMost(bottom - 0.15f) }, valueRange = 0f..0.7f)
                Slider(value = bottom, onValueChange = { bottom = it.coerceAtLeast(top + 0.15f) }, valueRange = 0.3f..1f)
            }
        },
        confirmButton = {
            Button(onClick = {
                onApplyCrop(CropRect(left, top, right, bottom))
                onDismiss()
            }) {
                Text("Apply Crop")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ExportDesignDialog(
    initialWidth: Int,
    initialHeight: Int,
    defaultFormat: ImageFormat,
    defaultQuality: Int,
    defaultTransparent: Boolean,
    onExport: (width: Int, height: Int, format: ImageFormat, quality: Int, transparent: Boolean, externalAiUpscale: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedPreset by remember {
        mutableStateOf(
            ExportPreset.entries.firstOrNull { it.width == initialWidth && it.height == initialHeight }
                ?: ExportPreset.PINTEREST_HD
        )
    }
    var customW by remember { mutableStateOf(initialWidth.toString()) }
    var customH by remember { mutableStateOf(initialHeight.toString()) }
    var format by remember { mutableStateOf(defaultFormat) }
    var quality by remember { mutableIntStateOf(defaultQuality) }
    var transparentBg by remember { mutableStateOf(defaultTransparent) }
    var useExternalUpscaler by remember { mutableStateOf(false) }

    val targetW = if (selectedPreset == ExportPreset.CUSTOM) customW.toIntOrNull() ?: initialWidth else selectedPreset.width
    val targetH = if (selectedPreset == ExportPreset.CUSTOM) customH.toIntOrNull() ?: initialHeight else selectedPreset.height

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export Design") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Resolution Preset", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ExportPreset.entries) { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = { selectedPreset = preset },
                            label = {
                                Text(
                                    if (preset == ExportPreset.CUSTOM) "Custom" else "${preset.qualityLabel} ${preset.width}×${preset.height}"
                                )
                            }
                        )
                    }
                }

                if (selectedPreset == ExportPreset.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customW,
                            onValueChange = { customW = it.filter(Char::isDigit) },
                            label = { Text("Width") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customH,
                            onValueChange = { customH = it.filter(Char::isDigit) },
                            label = { Text("Height") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Format", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = { format = fmt },
                            label = { Text(fmt.label) }
                        )
                    }
                }

                if (format != ImageFormat.JPG) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Transparent PNG/WEBP", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("Omit canvas backdrop and preserve alpha", style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(checked = transparentBg, onCheckedChange = { transparentBg = it })
                    }
                }

                Text("Compression Quality: $quality%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = quality.toFloat(),
                    onValueChange = { quality = it.roundToInt() },
                    valueRange = 10f..100f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("External AI Upscaling", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (useExternalUpscaler) "Uses configured external AI Upscaler API when enabled" else "Local resizing uses standard Lanczos/Bicubic interpolation (not AI)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = useExternalUpscaler, onCheckedChange = { useExternalUpscaler = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onExport(
                        targetW.coerceIn(256, 4096),
                        targetH.coerceIn(256, 4096),
                        format,
                        quality,
                        transparentBg && format != ImageFormat.JPG,
                        useExternalUpscaler
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_export_button")
            ) {
                Text("Export ${targetW}×${targetH}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ColorSwatchRow(
    selectedHex: Long,
    onSelect: (Long) -> Unit,
    colors: List<Long> = listOf(
        0xFF08070CL, 0xFF1E1B4BL, 0xFF3B0764L, 0xFF6D28D9L,
        0xFF8B5CF6L, 0xFFA855F7L, 0xFFC084FCL, 0xFF22D3EEL,
        0xFFF472B6L, 0xFFFBBF24L, 0xFF10B981L, 0xFFF5F3FFL
    )
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(colors) { hex ->
            val selected = hex == selectedHex
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(hex))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) Color.White else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelect(hex) }
            )
        }
    }
}
