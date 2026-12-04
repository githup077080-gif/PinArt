package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.ImageSourceConfigEntity
import com.example.data.db.SourceLogEntity
import com.example.discovery.DownloadQueueEntry
import com.example.discovery.DownloadQueueStatus

@Composable
fun DiscoverySourcesDialog(
    sources: List<ImageSourceConfigEntity>,
    logs: List<SourceLogEntity>,
    testingSourceId: String?,
    getMaskedKey: (String) -> String,
    onToggleEnabled: (String, Boolean) -> Unit,
    onEditSource: (ImageSourceConfigEntity) -> Unit,
    onTestConnection: (String) -> Unit,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    var showLogs by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Discovery Sources (${sources.count { it.isEnabled }}/${sources.size} Active)") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showLogs = !showLogs }) {
                        Text(if (showLogs) "Show Platforms" else "Source Logs (${logs.size})")
                    }
                    if (showLogs && logs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) { Text("Clear Logs") }
                    }
                }

                if (showLogs) {
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (logs.isEmpty()) {
                            item { Text("No source requests logged yet.", style = MaterialTheme.typography.bodyMedium) }
                        } else {
                            items(logs.take(50), key = { it.id }) { log ->
                                Text(
                                    text = "[${if (log.success) "OK" else "ERR"}] ${log.sourceName} (${log.action}, ${log.latencyMs}ms): ${log.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (log.success) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sources, key = { it.id }) { src ->
                            val maskedKey = getMaskedKey(src.id)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(src.displayName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                src.authModeDescription,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (maskedKey.isNotBlank()) {
                                                Text("Key: $maskedKey", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            } else if (src.requiresApiKey) {
                                                Text("Requires ${src.apiKeyLabel}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                        Switch(
                                            checked = src.isEnabled,
                                            onCheckedChange = { onToggleEnabled(src.id, it) }
                                        )
                                    }
                                    if (src.autoDisabled && !src.autoDisabledReason.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                            Text(
                                                src.autoDisabledReason,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedButton(
                                            onClick = { onTestConnection(src.id) },
                                            enabled = testingSourceId != src.id
                                        ) {
                                            if (testingSourceId == src.id) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(14.dp))
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Text("Test")
                                        }
                                        OutlinedButton(onClick = { onEditSource(src) }) {
                                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Config")
                                        }
                                        src.lastLatencyMs?.let { ms ->
                                            Text("${ms}ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun ImageSourceEditorDialog(
    source: ImageSourceConfigEntity,
    maskedKey: String,
    onSave: (ImageSourceConfigEntity, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var endpoint by remember { mutableStateOf(source.endpointUrl) }
    var apiKeyInput by remember { mutableStateOf("") }
    var timeout by remember { mutableIntStateOf(source.timeoutSeconds) }
    var retries by remember { mutableIntStateOf(source.maxRetries) }
    var customParams by remember { mutableStateOf(source.customParamsJson) }
    var enabled by remember { mutableStateOf(source.isEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure ${source.displayName}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(source.authModeDescription, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = {
                        Text(if (maskedKey.isNotBlank()) "${source.apiKeyLabel} ($maskedKey)" else source.apiKeyLabel)
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = timeout.toString(),
                        onValueChange = { timeout = it.toIntOrNull()?.coerceIn(5, 60) ?: 20 },
                        label = { Text("Timeout (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = retries.toString(),
                        onValueChange = { retries = it.toIntOrNull()?.coerceIn(0, 3) ?: 1 },
                        label = { Text("Retries") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = customParams,
                    onValueChange = { customParams = it },
                    label = { Text("Custom Params JSON") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enabled", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    source.copy(
                        endpointUrl = endpoint.trim(),
                        timeoutSeconds = timeout,
                        maxRetries = retries,
                        customParamsJson = customParams.ifBlank { "{}" },
                        isEnabled = enabled,
                        autoDisabled = false,
                        autoDisabledReason = null
                    ),
                    apiKeyInput.takeIf { it.isNotBlank() }
                )
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun DownloadQueueDialog(
    queue: List<DownloadQueueEntry>,
    onRetry: (String) -> Unit,
    onClearCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download Queue (${queue.size})") },
        text = {
            if (queue.isEmpty()) {
                Text("No queued or recent imports. Tap any asset's download icon to queue it.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(queue, key = { it.queueId }) { entry ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${entry.item.sourceName} • ${entry.message}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (entry.status == DownloadQueueStatus.FAILED) {
                                        IconButton(onClick = { onRetry(entry.queueId) }) {
                                            Icon(Icons.Filled.Refresh, contentDescription = "Retry download")
                                        }
                                    }
                                }
                                if (entry.status == DownloadQueueStatus.DOWNLOADING || entry.status == DownloadQueueStatus.QUEUED) {
                                    LinearProgressIndicator(progress = { entry.progress }, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        },
        dismissButton = {
            if (queue.isNotEmpty()) {
                TextButton(onClick = onClearCompleted) { Text("Clear Finished") }
            }
        }
    )
}

@Composable
fun DirectUrlImportDialog(
    isImporting: Boolean,
    onImport: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Direct Image URL") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Direct Image URL (.png, .webp, .jpg)") },
                    placeholder = { Text("https://example.com/sticker.png") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Optional Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (url.startsWith("http")) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        CheckerboardBackground(Modifier.matchParentSize())
                        AsyncImage(
                            model = url,
                            contentDescription = "URL Preview",
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onImport(url, title)
                    onDismiss()
                },
                enabled = url.startsWith("http") && !isImporting
            ) {
                Text("Import Original")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
