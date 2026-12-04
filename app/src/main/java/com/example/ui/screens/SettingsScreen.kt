package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.AiProviderEntity
import com.example.data.db.ApiLogEntity
import com.example.data.db.ImageSourceConfigEntity
import com.example.data.db.SourceLogEntity
import com.example.data.settings.AppLanguage
import com.example.data.settings.PinArtAppSettings
import com.example.model.AiCapability
import com.example.model.CompositionLayoutStyle
import com.example.model.ExportPreset
import com.example.model.ImageFormat
import com.example.storage.StorageManager
import com.example.storage.StorageStats
import com.example.ui.theme.PinArtThemePreset
import com.example.ui.theme.ThemeModeOption
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: PinArtAppSettings,
    storageStats: StorageStats,
    providers: List<AiProviderEntity>,
    apiLogs: List<ApiLogEntity>,
    apiUsage: com.example.model.ApiUsageSummary,
    imageSources: List<ImageSourceConfigEntity>,
    sourceLogs: List<SourceLogEntity>,
    testingProviderId: String?,
    testingSourceId: String?,
    statusMessage: String?,
    getMaskedKey: (String) -> String,
    getMaskedSourceKey: (String) -> String,
    onUpdateSettings: ((PinArtAppSettings) -> PinArtAppSettings) -> Unit,
    onSaveProvider: (AiProviderEntity, String?) -> Unit,
    onToggleProviderEnabled: (String, Boolean) -> Unit,
    onSetActiveProvider: (String) -> Unit,
    onDeleteProvider: (String) -> Unit,
    onTestProvider: (AiProviderEntity) -> Unit,
    onToggleSourceEnabled: (String, Boolean) -> Unit,
    onSaveSourceConfig: (ImageSourceConfigEntity, String?) -> Unit,
    onTestSourceConnection: (String) -> Unit,
    onClearSourceLogs: () -> Unit,
    onClearCache: () -> Unit,
    onClearApiLogs: () -> Unit,
    onClearStoredKeys: () -> Unit,
    onResetSettings: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var editingProvider by remember { mutableStateOf<AiProviderEntity?>(null) }
    var showAddProviderDialog by remember { mutableStateOf(false) }
    var selectedCapabilityFilter by remember { mutableStateOf<AiCapability?>(null) }
    var showLogsSection by remember { mutableStateOf(false) }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<ImageSourceConfigEntity?>(null) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1 & 2. Appearance, Theme & Dark/Light Mode
            item {
                SettingsGroupCard("Appearance & Theme") {
                    Text("Theme Preset", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PinArtThemePreset.entries) { preset ->
                            FilterChip(
                                selected = settings.themePreset == preset,
                                onClick = { onUpdateSettings { it.copy(themePreset = preset) } },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    Text("Color Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeModeOption.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }

            // 3. Language Selection
            item {
                SettingsGroupCard("Language") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AppLanguage.entries) { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { onUpdateSettings { it.copy(language = lang) } },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                }
            }

            // 4. Download & Network Preferences
            item {
                SettingsGroupCard("Downloads & Network") {
                    SettingSwitchRow(
                        title = "Wi-Fi Only Downloads",
                        subtitle = "Restrict remote asset downloads to unmetered networks",
                        checked = settings.wifiOnlyDownloads,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyDownloads = v) } }
                    )
                    SettingSwitchRow(
                        title = "Auto-Categorize Downloads",
                        subtitle = "Use PIE Asset Intelligence to tag & classify files",
                        checked = settings.autoCategorizeDownloads,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoCategorizeDownloads = v) } }
                    )
                    SettingSwitchRow(
                        title = "SHA-256 Duplicate Detection",
                        subtitle = "Skip saving identical files already in your library",
                        checked = settings.detectDuplicates,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(detectDuplicates = v) } }
                    )
                    SettingSwitchRow(
                        title = "Offline Mode",
                        subtitle = "Keep all discovery local without network requests",
                        checked = settings.offlineMode,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(offlineMode = v) } }
                    )
                    Text("Request Timeout: ${settings.networkTimeoutSeconds}s • Page Size: ${settings.discoveryPageSize}", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = settings.networkTimeoutSeconds.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(networkTimeoutSeconds = v.roundToInt()) } },
                        valueRange = 5f..60f
                    )
                    Slider(
                        value = settings.discoveryPageSize.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(discoveryPageSize = v.roundToInt()) } },
                        valueRange = 10f..40f
                    )
                }
            }

            // 6, 7, 8. Image Quality, Export Format & Default Canvas
            item {
                SettingsGroupCard("Image Quality, Export & Canvas") {
                    Text("Default Export Format", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImageFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = settings.defaultExportFormat == fmt,
                                onClick = { onUpdateSettings { it.copy(defaultExportFormat = fmt) } },
                                label = { Text(fmt.label) }
                            )
                        }
                    }
                    SettingSwitchRow(
                        title = "Default Transparent Background",
                        subtitle = "Start new PNG/WEBP exports with alpha transparency",
                        checked = settings.defaultTransparentExport,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(defaultTransparentExport = v) } }
                    )
                    Text("Compression Quality: ${settings.defaultExportQuality}%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.defaultExportQuality.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(defaultExportQuality = v.roundToInt()) } },
                        valueRange = 20f..100f
                    )
                    Text("Default Canvas Dimensions", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExportPreset.entries.filter { it != ExportPreset.CUSTOM }) { preset ->
                            FilterChip(
                                selected = settings.defaultCanvasPreset == preset,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            defaultCanvasPreset = preset,
                                            defaultCanvasWidth = preset.width,
                                            defaultCanvasHeight = preset.height
                                        )
                                    }
                                },
                                label = { Text("${preset.qualityLabel} ${preset.width}×${preset.height}") }
                            )
                        }
                    }
                }
            }

            // 10. PIE Engine Configuration
            item {
                SettingsGroupCard("PinArt Intelligence Engine (PIE)") {
                    Text("Default Auto-Composition Layout", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CompositionLayoutStyle.entries) { style ->
                            FilterChip(
                                selected = settings.pieSettings.preferredLayoutStyle == style,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(pieSettings = it.pieSettings.copy(preferredLayoutStyle = style))
                                    }
                                },
                                label = { Text(style.displayName) }
                            )
                        }
                    }
                    SettingSwitchRow(
                        title = "Auto Lighting & Vignette",
                        subtitle = "Add radial glow and studio framing automatically",
                        checked = settings.pieSettings.autoLightingEffects,
                        onCheckedChange = { v ->
                            onUpdateSettings { it.copy(pieSettings = it.pieSettings.copy(autoLightingEffects = v)) }
                        }
                    )
                    SettingSwitchRow(
                        title = "Strict Alpha Transparency Scan",
                        subtitle = "Verify real pixel transparency when indexing PNGs",
                        checked = settings.pieSettings.strictTransparencyCheck,
                        onCheckedChange = { v ->
                            onUpdateSettings { it.copy(pieSettings = it.pieSettings.copy(strictTransparencyCheck = v)) }
                        }
                    )
                    SettingSwitchRow(
                        title = "Prefer External AI When Enabled",
                        subtitle = "App stays 100% functional locally when disabled",
                        checked = settings.pieSettings.preferExternalAiWhenEnabled,
                        onCheckedChange = { v ->
                            onUpdateSettings { it.copy(pieSettings = it.pieSettings.copy(preferExternalAiWhenEnabled = v)) }
                        }
                    )
                }
            }

            // 9. External AI API Management 2.0
            item {
                SettingsGroupCard("External AI API Providers 2.0") {
                    SettingSwitchRow(
                        title = "Enable External AI Services",
                        subtitle = if (settings.externalAiEnabled && !settings.offlineMode)
                            "External AI active for enabled capabilities (${apiUsage.enabledProviders} enabled)"
                        else
                            "Disabled — PIE 2.0 operates 100% locally without external calls",
                        checked = settings.externalAiEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(externalAiEnabled = v) } }
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Calls: ${apiUsage.totalCalls}", style = MaterialTheme.typography.labelMedium)
                            Text("Success: ${apiUsage.successRatePercent}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                            Text("Avg: ${apiUsage.avgLatencyMs}ms", style = MaterialTheme.typography.labelMedium)
                            Text("Active: ${apiUsage.enabledProviders}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Replaceable runtime endpoints • Encrypted keys",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { showAddProviderDialog = true },
                            modifier = Modifier.testTag("settings_add_provider_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add API")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCapabilityFilter == null,
                                onClick = { selectedCapabilityFilter = null },
                                label = { Text("All (${providers.size})") }
                            )
                        }
                        items(AiCapability.entries) { cap ->
                            FilterChip(
                                selected = selectedCapabilityFilter == cap,
                                onClick = {
                                    selectedCapabilityFilter = if (selectedCapabilityFilter == cap) null else cap
                                },
                                label = { Text(cap.displayName) }
                            )
                        }
                    }

                    val filteredProviders = providers.filter {
                        selectedCapabilityFilter == null || it.capabilityId == selectedCapabilityFilter?.id
                    }

                    filteredProviders.forEach { provider ->
                        val cap = AiCapability.fromId(provider.capabilityId)
                        val masked = getMaskedKey(provider.id)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(provider.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${cap.displayName} • Priority ${provider.priority} • ${provider.modelName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (masked.isNotBlank()) "Key: $masked" else "No API key set",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = provider.isEnabled,
                                        onCheckedChange = { onToggleProviderEnabled(provider.id, it) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onTestProvider(provider) },
                                        enabled = testingProviderId != provider.id
                                    ) {
                                        if (testingProviderId == provider.id) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        Text("Test")
                                    }
                                    OutlinedButton(
                                        onClick = { onSetActiveProvider(provider.id) },
                                        enabled = !provider.isActiveForCapability
                                    ) {
                                        if (provider.isActiveForCapability) {
                                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Active")
                                        } else {
                                            Text("Set Active")
                                        }
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(onClick = { editingProvider = provider }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit provider")
                                    }
                                    IconButton(onClick = { onDeleteProvider(provider.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete provider", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showLogsSection = !showLogsSection }) {
                            Text(if (showLogsSection) "Hide Usage & Error Logs (${apiLogs.size})" else "View Usage & Error Logs (${apiLogs.size})")
                        }
                        if (apiLogs.isNotEmpty()) {
                            TextButton(onClick = onClearApiLogs) { Text("Clear Logs") }
                        }
                    }

                    if (showLogsSection) {
                        if (apiLogs.isEmpty()) {
                            Text("No API calls logged yet.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            apiLogs.take(15).forEach { log ->
                                Text(
                                    text = "[${if (log.success) "OK" else "ERR"}] ${log.providerName} (${log.latencyMs}ms): ${log.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (log.success) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // 9B. Multi-Source Image Discovery Platforms (16 Adapters)
            item {
                SettingsGroupCard("Image Discovery Platforms (${imageSources.count { it.isEnabled }}/${imageSources.size} Active)") {
                    Text(
                        "Configure Wikimedia, Unsplash, Pexels, Pixabay, Openverse, Flickr, Pinterest, DeviantArt, Reddit, Imgur, Giphy, Tenor, OpenMoji, TheSportsDB, Jikan Anime, and Internet Archive.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showSourcesDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("settings_manage_sources_button")
                    ) {
                        Text("Manage All ${imageSources.size} Image Sources & API Keys")
                    }
                }
            }

            // 5 & 12. Storage & Cache Management
            item {
                SettingsGroupCard("Storage & Cache Management") {
                    Text(
                        "Assets: ${StorageManager.formatBytes(storageStats.assetsBytes)} • Projects: ${StorageManager.formatBytes(storageStats.projectsBytes)}\n" +
                            "Exports: ${StorageManager.formatBytes(storageStats.exportsBytes)} • Cache: ${StorageManager.formatBytes(storageStats.cacheBytes)}\n" +
                            "Total Used: ${StorageManager.formatBytes(storageStats.totalBytes)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(onClick = onClearCache, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear Image & Discovery Cache")
                    }
                }
            }

            // 13. Privacy & Security
            item {
                SettingsGroupCard("Privacy & Security") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "API keys are encrypted at rest via Android Keystore AES-256-GCM. No keys are bundled in the APK.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onClearStoredKeys, modifier = Modifier.weight(1f)) {
                            Text("Wipe API Keys")
                        }
                        OutlinedButton(onClick = onResetSettings, modifier = Modifier.weight(1f)) {
                            Text("Reset Settings")
                        }
                    }
                }
            }

            // 14. About & Version
            item {
                SettingsGroupCard("About PinArt") {
                    Text("PinArt Studio v1.0.0", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Powered by PinArt Intelligence Engine (PIE v1.0) • Local-first multi-layer design studio, multi-platform asset discovery, and modular external AI integration.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showAddProviderDialog) {
        ApiProviderEditorDialog(
            initialProvider = null,
            existingMaskedKey = "",
            onSave = onSaveProvider,
            onDismiss = { showAddProviderDialog = false }
        )
    }

    editingProvider?.let { target ->
        ApiProviderEditorDialog(
            initialProvider = target,
            existingMaskedKey = getMaskedKey(target.id),
            onSave = onSaveProvider,
            onDismiss = { editingProvider = null }
        )
    }

    if (showSourcesDialog) {
        DiscoverySourcesDialog(
            sources = imageSources,
            logs = sourceLogs,
            testingSourceId = testingSourceId,
            getMaskedKey = getMaskedSourceKey,
            onToggleEnabled = onToggleSourceEnabled,
            onEditSource = { editingSource = it },
            onTestConnection = onTestSourceConnection,
            onClearLogs = onClearSourceLogs,
            onDismiss = { showSourcesDialog = false }
        )
    }

    editingSource?.let { src ->
        ImageSourceEditorDialog(
            source = src,
            maskedKey = getMaskedSourceKey(src.id),
            onSave = onSaveSourceConfig,
            onDismiss = { editingSource = null }
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
