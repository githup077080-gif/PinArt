package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.db.AiProviderEntity
import com.example.model.AiCapability
import java.util.UUID

@Composable
fun ApiProviderEditorDialog(
    initialProvider: AiProviderEntity?,
    existingMaskedKey: String,
    onSave: (AiProviderEntity, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialProvider?.name ?: "Custom Provider") }
    var capability by remember {
        mutableStateOf(
            initialProvider?.let { AiCapability.fromId(it.capabilityId) } ?: AiCapability.TEXT_GENERATION
        )
    }
    var endpointUrl by remember { mutableStateOf(initialProvider?.endpointUrl ?: "https://") }
    var modelName by remember { mutableStateOf(initialProvider?.modelName ?: "") }
    var apiKeyInput by remember { mutableStateOf("") }
    var authHeaderName by remember { mutableStateOf(initialProvider?.authHeaderName ?: "Authorization") }
    var authPrefix by remember { mutableStateOf(initialProvider?.authPrefix ?: "Bearer ") }
    var customParamsJson by remember { mutableStateOf(initialProvider?.customParamsJson ?: "{}") }
    var timeoutSec by remember { mutableIntStateOf(initialProvider?.timeoutSeconds ?: 30) }
    var maxRetries by remember { mutableIntStateOf(initialProvider?.maxRetries ?: 1) }
    var priority by remember { mutableIntStateOf(initialProvider?.priority ?: 1) }
    var isEnabled by remember { mutableStateOf(initialProvider?.isEnabled ?: true) }
    var isActive by remember { mutableStateOf(initialProvider?.isActiveForCapability ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialProvider == null) "Add External AI Provider" else "Edit AI Provider") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Quick Endpoint Templates", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        OutlinedButton(onClick = {
                            name = "OpenAI Compatible"
                            capability = AiCapability.IMAGE_GENERATION
                            endpointUrl = "https://api.openai.com/v1/images/generations"
                            modelName = "gpt-image-1"
                            authHeaderName = "Authorization"
                            authPrefix = "Bearer "
                            customParamsJson = """{"size":"1024x1536","response_format":"b64_json"}"""
                        }) { Text("OpenAI Img") }
                    }
                    item {
                        OutlinedButton(onClick = {
                            name = "OpenAI Image Edit"
                            capability = AiCapability.IMAGE_EDITING
                            endpointUrl = "https://api.openai.com/v1/images/edits"
                            modelName = "gpt-image-1"
                            authHeaderName = "Authorization"
                            authPrefix = "Bearer "
                            customParamsJson = """{"strength":0.65,"response_format":"b64_json"}"""
                        }) { Text("OpenAI Edit") }
                    }
                    item {
                        OutlinedButton(onClick = {
                            name = "Remove.bg"
                            capability = AiCapability.BACKGROUND_REMOVAL
                            endpointUrl = "https://api.remove.bg/v1.0/removebg"
                            modelName = "auto"
                            authHeaderName = "X-Api-Key"
                            authPrefix = ""
                            customParamsJson = """{"size":"auto"}"""
                        }) { Text("Remove.bg") }
                    }
                    item {
                        OutlinedButton(onClick = {
                            name = "Local Ollama / OpenAI"
                            capability = AiCapability.TEXT_GENERATION
                            endpointUrl = "https://localhost:11434/v1/chat/completions"
                            modelName = "llama3.2"
                            authHeaderName = "Authorization"
                            authPrefix = "Bearer "
                            customParamsJson = """{"temperature":0.7}"""
                        }) { Text("Local LLM") }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Provider Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Capability", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AiCapability.entries) { cap ->
                        FilterChip(
                            selected = capability == cap,
                            onClick = { capability = cap },
                            label = { Text(cap.displayName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = { Text("Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = {
                        Text(
                            if (existingMaskedKey.isNotBlank()) "API Key (stored: $existingMaskedKey)"
                            else "API Key (stored encrypted in Keystore)"
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = authHeaderName,
                        onValueChange = { authHeaderName = it },
                        label = { Text("Auth Header") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = authPrefix,
                        onValueChange = { authPrefix = it },
                        label = { Text("Prefix") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = customParamsJson,
                    onValueChange = { customParamsJson = it },
                    label = { Text("Custom JSON Parameters") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = timeoutSec.toString(),
                        onValueChange = { timeoutSec = it.toIntOrNull()?.coerceIn(5, 120) ?: 30 },
                        label = { Text("Timeout (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxRetries.toString(),
                        onValueChange = { maxRetries = it.toIntOrNull()?.coerceIn(0, 3) ?: 1 },
                        label = { Text("Retries") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priority.toString(),
                        onValueChange = { priority = it.toIntOrNull()?.coerceIn(1, 99) ?: 1 },
                        label = { Text("Priority") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Provider Enabled", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isEnabled, onCheckedChange = { isEnabled = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Active for ${capability.displayName}", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val entity = AiProviderEntity(
                    id = initialProvider?.id ?: "prv_${UUID.randomUUID().toString().take(8)}",
                    name = name.trim().ifBlank { "Custom Provider" },
                    capabilityId = capability.id,
                    endpointUrl = endpointUrl.trim(),
                    modelName = modelName.trim(),
                    authHeaderName = authHeaderName.trim(),
                    authPrefix = authPrefix,
                    customParamsJson = customParamsJson.ifBlank { "{}" },
                    timeoutSeconds = timeoutSec,
                    maxRetries = maxRetries,
                    priority = priority,
                    isEnabled = isEnabled,
                    isActiveForCapability = isActive
                )
                onSave(entity, apiKeyInput.takeIf { it.isNotBlank() })
                onDismiss()
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
