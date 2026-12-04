package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.ImageSourceConfigEntity
import com.example.data.db.SourceLogEntity
import com.example.discovery.DiscoveryTopicFilter
import com.example.discovery.DownloadQueueEntry
import com.example.discovery.DownloadQueueStatus
import com.example.discovery.RemoteAssetItem
import com.example.model.ImageFormat
import com.example.storage.StorageManager
import com.example.ui.viewmodel.ExploreUiState

@Composable
fun ExploreScreen(
    uiState: ExploreUiState,
    sources: List<ImageSourceConfigEntity>,
    sourceLogs: List<SourceLogEntity>,
    downloadQueue: List<DownloadQueueEntry>,
    getMaskedSourceKey: (String) -> String,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSelectTopic: (DiscoveryTopicFilter?) -> Unit,
    onSelectFormat: (ImageFormat?) -> Unit,
    onToggleTransparentOnly: (Boolean) -> Unit,
    onLoadMore: () -> Unit,
    onPreviewItem: (RemoteAssetItem?) -> Unit,
    onEnqueueImport: (RemoteAssetItem) -> Unit,
    onRetryDownload: (String) -> Unit,
    onClearCompletedDownloads: () -> Unit,
    onImportDirectUrl: (String, String) -> Unit,
    onToggleSourceEnabled: (String, Boolean) -> Unit,
    onUpdateSourceConfig: (ImageSourceConfigEntity, String?) -> Unit,
    onTestSourceConnection: (String) -> Unit,
    onClearSourceLogs: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<ImageSourceConfigEntity?>(null) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showDirectUrlDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
    }

    val activeSourcesCount = sources.count { it.isEnabled }
    val activeQueueCount = downloadQueue.count {
        it.status == DownloadQueueStatus.QUEUED || it.status == DownloadQueueStatus.DOWNLOADING
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Multi-source search across ${activeSourcesCount} platforms...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                trailingIcon = {
                    IconButton(
                        onClick = onSearchSubmit,
                        modifier = Modifier.testTag("explore_search_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search across platforms")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input"),
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(Modifier.height(8.dp))

            // Multi-Source Toolbar: Sources Manager, Queue, Direct URL
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showSourcesDialog = true },
                    modifier = Modifier.weight(1f).testTag("explore_sources_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sources ($activeSourcesCount/${sources.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showQueueDialog = true },
                    modifier = Modifier.testTag("explore_queue_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.DownloadForOffline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (activeQueueCount > 0) "Queue ($activeQueueCount)" else "Queue (${downloadQueue.size})")
                }
                OutlinedButton(
                    onClick = { showDirectUrlDialog = true },
                    modifier = Modifier.testTag("explore_direct_url_button"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("URL")
                }
            }

            Spacer(Modifier.height(6.dp))

            // Format & Transparency filter chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.transparentOnly,
                        onClick = { onToggleTransparentOnly(!uiState.transparentOnly) },
                        label = { Text("Transparent PNG/WEBP") },
                        modifier = Modifier.testTag("explore_transparent_filter")
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.formatFilter == null,
                        onClick = { onSelectFormat(null) },
                        label = { Text("All Formats") }
                    )
                }
                items(ImageFormat.entries) { fmt ->
                    FilterChip(
                        selected = uiState.formatFilter == fmt,
                        onClick = { onSelectFormat(if (uiState.formatFilter == fmt) null else fmt) },
                        label = { Text(fmt.label) }
                    )
                }
            }

            // Topic filters: Anime, Football, Minimalist, Dark Fantasy, Gaming, Nature, Characters, Logos, Backgrounds, Stickers, Cinematic
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedTopic == null,
                        onClick = { onSelectTopic(null) },
                        label = { Text("All Topics") }
                    )
                }
                items(DiscoveryTopicFilter.entries) { topic ->
                    FilterChip(
                        selected = uiState.selectedTopic == topic,
                        onClick = { onSelectTopic(if (uiState.selectedTopic == topic) null else topic) },
                        label = { Text(topic.label) }
                    )
                }
            }

            // Live Per-Source Reports Strip
            if (uiState.sourceReports.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    items(uiState.sourceReports, key = { it.sourceId }) { report ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (report.success) MaterialTheme.colorScheme.surfaceContainerHigh
                                    else MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                                )
                                .clickable { showSourcesDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (report.success) "${report.sourceName}: ${report.itemCount}"
                                else "${report.sourceName}: ${if (report.autoDisabled) "Disabled" else "Err"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (report.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text("Querying $activeSourcesCount image platforms...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else if (uiState.items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "No results matched across enabled sources. Adjust filters or configure more platforms in Sources.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onSearchSubmit) { Text("Retry Search") }
                            OutlinedButton(onClick = { showSourcesDialog = true }) { Text("Manage Sources") }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(164.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.items, key = { it.id + it.downloadUrl }) { item ->
                        val queueEntry = downloadQueue.firstOrNull { it.item.downloadUrl == item.downloadUrl }
                        val isDownloading = queueEntry?.status == DownloadQueueStatus.DOWNLOADING ||
                            queueEntry?.status == DownloadQueueStatus.QUEUED

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPreviewItem(item) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(152.dp)
                                ) {
                                    if (item.likelyTransparent) {
                                        CheckerboardBackground(modifier = Modifier.fillMaxSize())
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        )
                                    }
                                    AsyncImage(
                                        model = item.previewUrl,
                                        contentDescription = item.title,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                    // Top-left: Source Platform badge
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xCC09080E))
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = item.sourceName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                    // Bottom-right: Format + Transparency + Resolution badge
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xCC09080E))
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "${item.format.label}${if (item.likelyTransparent) " α" else ""} • ${item.resolutionTier}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                if (isDownloading && queueEntry != null) {
                                    LinearProgressIndicator(
                                        progress = { queueEntry.progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.width}×${item.height} • ${if (item.likelyTransparent) "Transparent" else "Opaque"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = { onEnqueueImport(item) },
                                        enabled = !isDownloading
                                    ) {
                                        Icon(
                                            Icons.Filled.CloudDownload,
                                            contentDescription = "Import ${item.title}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.hasNextPage) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (uiState.isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                } else {
                                    OutlinedButton(
                                        onClick = onLoadMore,
                                        modifier = Modifier.testTag("explore_load_more_button")
                                    ) {
                                        Text("Load Next Page")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Preview Modal before Importing
    uiState.previewItem?.let { item ->
        AlertDialog(
            onDismissRequest = { onPreviewItem(null) },
            title = { Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        if (item.likelyTransparent) CheckerboardBackground(Modifier.fillMaxSize())
                        AsyncImage(
                            model = item.previewUrl,
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize().padding(8.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                    Text(
                        text = buildString {
                            append("Platform: ${item.sourceName}\n")
                            append("Dimensions: ${item.width} × ${item.height} (${item.resolutionTier})\n")
                            append("Format: ${item.format.label} • ${if (item.likelyTransparent) "Transparent Background (α)" else "Opaque"}\n")
                            if (item.author.isNotBlank()) append("Creator: ${item.author}\n")
                            if (item.license.isNotBlank()) append("License: ${item.license}\n")
                            if (item.sizeBytes > 0) append("Original Size: ${StorageManager.formatBytes(item.sizeBytes)}")
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(onClick = { onEnqueueImport(item) }) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import to Assets")
                }
            },
            dismissButton = {
                TextButton(onClick = { onPreviewItem(null) }) { Text("Close") }
            }
        )
    }

    if (showSourcesDialog) {
        DiscoverySourcesDialog(
            sources = sources,
            logs = sourceLogs,
            testingSourceId = uiState.testingSourceId,
            getMaskedKey = getMaskedSourceKey,
            onToggleEnabled = onToggleSourceEnabled,
            onEditSource = { editingSource = it },
            onTestConnection = onTestSourceConnection,
            onClearLogs = onClearSourceLogs,
            onDismiss = {
                showSourcesDialog = false
                onSearchSubmit()
            }
        )
    }

    editingSource?.let { src ->
        ImageSourceEditorDialog(
            source = src,
            maskedKey = getMaskedSourceKey(src.id),
            onSave = onUpdateSourceConfig,
            onDismiss = { editingSource = null }
        )
    }

    if (showQueueDialog) {
        DownloadQueueDialog(
            queue = downloadQueue,
            onRetry = onRetryDownload,
            onClearCompleted = onClearCompletedDownloads,
            onDismiss = { showQueueDialog = false }
        )
    }

    if (showDirectUrlDialog) {
        DirectUrlImportDialog(
            isImporting = uiState.isImportingUrl,
            onImport = onImportDirectUrl,
            onDismiss = { showDirectUrlDialog = false }
        )
    }
}
