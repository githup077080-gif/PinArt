package com.example.pie

import android.util.Base64
import com.example.data.db.AiProviderEntity
import com.example.data.db.ApiLogDao
import com.example.data.db.ApiLogEntity
import com.example.data.db.ProviderDao
import com.example.data.security.SecureCredentialVault
import com.example.model.AiCapability
import com.example.model.AiExecutionResult
import com.example.model.ApiUsageSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * PIE Module 6: API Intelligence Manager 2.0.
 * Modular, provider-agnostic external AI orchestrator with:
 * - Runtime swappable endpoints/models/params without source changes
 * - Android Keystore encrypted keys
 * - Active provider selection & priority fallback
 * - Edit Image, Generate Image, Text Enhance, BG Removal, Upscale
 * - Usage telemetry & master offline/external-disable switch
 */
class ApiIntelligenceManager(
    private val providerDao: ProviderDao,
    private val apiLogDao: ApiLogDao,
    private val credentialVault: SecureCredentialVault,
    private val baseHttpClient: OkHttpClient
) {
    val providersFlow: Flow<List<AiProviderEntity>> = providerDao.observeAll()
    val logsFlow: Flow<List<ApiLogEntity>> = apiLogDao.observeRecent()

    private val externalServicesAllowed = MutableStateFlow(true)

    val usageSummaryFlow: Flow<ApiUsageSummary> = combine(providersFlow, logsFlow) { providers, logs ->
        val total = logs.size
        val ok = logs.count { it.success }
        val avgLat = if (total > 0) logs.map { it.latencyMs }.average().toLong() else 0L
        ApiUsageSummary(
            totalCalls = total,
            successCalls = ok,
            failedCalls = total - ok,
            avgLatencyMs = avgLat,
            enabledProviders = providers.count { it.isEnabled }
        )
    }

    fun setExternalServicesAllowed(allowed: Boolean) {
        externalServicesAllowed.value = allowed
    }

    fun isExternalServicesAllowed(): Boolean = externalServicesAllowed.value

    suspend fun ensureDefaultTemplatesIfEmpty() = withContext(Dispatchers.IO) {
        val existing = AiCapability.entries.flatMap { providerDao.getByCapabilityOnce(it.id) }
        if (existing.isNotEmpty()) return@withContext

        val templates = listOf(
            AiProviderEntity(
                id = "tpl_text_openai_compat",
                name = "OpenAI-Compatible LLM",
                capabilityId = AiCapability.TEXT_GENERATION.id,
                endpointUrl = "https://api.openai.com/v1/chat/completions",
                modelName = "gpt-4o-mini",
                authHeaderName = "Authorization",
                authPrefix = "Bearer ",
                customParamsJson = """{"temperature":0.7,"max_tokens":280}""",
                timeoutSeconds = 25,
                maxRetries = 1,
                priority = 1,
                isEnabled = false,
                isActiveForCapability = false
            ),
            AiProviderEntity(
                id = "tpl_image_gen_compat",
                name = "Custom Image Gen API",
                capabilityId = AiCapability.IMAGE_GENERATION.id,
                endpointUrl = "https://api.openai.com/v1/images/generations",
                modelName = "gpt-image-1",
                authHeaderName = "Authorization",
                authPrefix = "Bearer ",
                customParamsJson = """{"size":"1024x1536","response_format":"b64_json"}""",
                timeoutSeconds = 45,
                maxRetries = 1,
                priority = 1,
                isEnabled = false,
                isActiveForCapability = false
            ),
            AiProviderEntity(
                id = "tpl_image_edit_compat",
                name = "Custom Image Edit API",
                capabilityId = AiCapability.IMAGE_EDITING.id,
                endpointUrl = "https://api.openai.com/v1/images/edits",
                modelName = "gpt-image-1",
                authHeaderName = "Authorization",
                authPrefix = "Bearer ",
                customParamsJson = """{"strength":0.65,"response_format":"b64_json"}""",
                timeoutSeconds = 45,
                maxRetries = 1,
                priority = 1,
                isEnabled = false,
                isActiveForCapability = false
            ),
            AiProviderEntity(
                id = "tpl_bg_remove_compat",
                name = "Custom Background Removal API",
                capabilityId = AiCapability.BACKGROUND_REMOVAL.id,
                endpointUrl = "https://api.remove.bg/v1.0/removebg",
                modelName = "auto",
                authHeaderName = "X-Api-Key",
                authPrefix = "",
                customParamsJson = """{"size":"auto"}""",
                timeoutSeconds = 35,
                maxRetries = 1,
                priority = 1,
                isEnabled = false,
                isActiveForCapability = false
            ),
            AiProviderEntity(
                id = "tpl_upscale_compat",
                name = "Custom AI Upscaler API",
                capabilityId = AiCapability.IMAGE_UPSCALING.id,
                endpointUrl = "https://api.example.com/v1/upscale",
                modelName = "esrgan-x2",
                authHeaderName = "Authorization",
                authPrefix = "Bearer ",
                customParamsJson = """{"scale":2}""",
                timeoutSeconds = 45,
                maxRetries = 1,
                priority = 1,
                isEnabled = false,
                isActiveForCapability = false
            )
        )
        templates.forEach { providerDao.upsert(it) }
    }

    suspend fun saveProvider(provider: AiProviderEntity, newApiKey: String?) = withContext(Dispatchers.IO) {
        val finalId = provider.id.ifBlank { UUID.randomUUID().toString() }
        val normalized = provider.copy(id = finalId)
        if (normalized.isActiveForCapability) {
            providerDao.clearActiveForCapability(normalized.capabilityId)
        }
        providerDao.upsert(normalized)
        if (newApiKey != null) {
            credentialVault.saveApiKey(finalId, newApiKey)
        }
    }

    suspend fun setProviderEnabled(providerId: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val current = providerDao.getById(providerId) ?: return@withContext
        providerDao.update(current.copy(isEnabled = enabled))
    }

    suspend fun setActiveProvider(providerId: String) = withContext(Dispatchers.IO) {
        val current = providerDao.getById(providerId) ?: return@withContext
        providerDao.clearActiveForCapability(current.capabilityId)
        providerDao.setActive(providerId)
        if (!current.isEnabled) {
            providerDao.update(current.copy(isEnabled = true, isActiveForCapability = true))
        }
    }

    suspend fun deleteProvider(providerId: String) = withContext(Dispatchers.IO) {
        providerDao.deleteById(providerId)
        credentialVault.deleteApiKey(providerId)
    }

    fun getMaskedKey(providerId: String): String = credentialVault.getMaskedKey(providerId)
    fun hasApiKey(providerId: String): Boolean = credentialVault.hasApiKey(providerId)

    suspend fun clearLogs() = withContext(Dispatchers.IO) {
        apiLogDao.clearAll()
    }

    suspend fun clearAllCredentials() = withContext(Dispatchers.IO) {
        credentialVault.clearAllKeys()
    }

    suspend fun hasEnabledProviderFor(capability: AiCapability): Boolean = withContext(Dispatchers.IO) {
        if (!externalServicesAllowed.value) return@withContext false
        providerDao.getByCapabilityOnce(capability.id).any { it.isEnabled && it.endpointUrl.isNotBlank() }
    }

    suspend fun testConnection(provider: AiProviderEntity): AiExecutionResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val capability = AiCapability.fromId(provider.capabilityId)
        if (!externalServicesAllowed.value) {
            return@withContext AiExecutionResult(
                success = false,
                providerName = provider.name,
                capability = capability,
                errorMessage = "External AI services are disabled in Settings. PIE continues locally."
            )
        }
        if (provider.endpointUrl.isBlank()) {
            return@withContext recordAndReturn(
                provider = provider,
                capability = capability,
                success = false,
                httpCode = null,
                latencyMs = 0L,
                message = "Endpoint URL is empty"
            )
        }
        val apiKey = credentialVault.getApiKey(provider.id)
        val client = baseHttpClient.newBuilder()
            .connectTimeout(provider.timeoutSeconds.toLong().coerceIn(5, 60), TimeUnit.SECONDS)
            .readTimeout(provider.timeoutSeconds.toLong().coerceIn(5, 60), TimeUnit.SECONDS)
            .build()

        return@withContext try {
            val reqBuilder = Request.Builder().url(provider.endpointUrl)
            if (apiKey.isNotBlank() && provider.authHeaderName.isNotBlank()) {
                reqBuilder.addHeader(provider.authHeaderName, "${provider.authPrefix}$apiKey")
            }
            if (capability == AiCapability.TEXT_GENERATION) {
                val bodyJson = buildTextPayload(provider, "Reply with OK.")
                reqBuilder.post(bodyJson.toString().toRequestBody(JSON_MEDIA))
            } else {
                reqBuilder.head()
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                val reachable = resp.code in 200..299 || (capability != AiCapability.TEXT_GENERATION && resp.code in listOf(400, 405))
                val msg = if (reachable) {
                    "Connected (HTTP ${resp.code}, ${latency}ms)"
                } else {
                    val errBody = resp.body?.string()?.take(180).orEmpty()
                    "HTTP ${resp.code}: ${errBody.ifBlank { resp.message }}"
                }
                recordAndReturn(provider, capability, reachable, resp.code, latency, msg)
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            recordAndReturn(provider, capability, false, null, latency, e.message ?: "Connection failed")
        }
    }

    suspend fun enhancePrompt(prompt: String): AiExecutionResult =
        executeWithFallback(AiCapability.TEXT_GENERATION) { provider, apiKey ->
            val payload = buildTextPayload(
                provider,
                "Enhance this graphic design poster prompt with vivid lighting, colors, and composition in 1 concise paragraph: $prompt"
            )
            val request = buildJsonPostRequest(provider, apiKey, payload)
            executeRequest(provider, apiKey, request) { bodyText ->
                extractTextResponse(bodyText)
            }
        }

    suspend fun generateImage(prompt: String, width: Int, height: Int): AiExecutionResult =
        executeWithFallback(AiCapability.IMAGE_GENERATION) { provider, apiKey ->
            val payload = mergeCustomParams(provider.customParamsJson, JSONObject().apply {
                if (provider.modelName.isNotBlank()) put("model", provider.modelName)
                put("prompt", prompt)
                put("width", width)
                put("height", height)
            })
            val request = buildJsonPostRequest(provider, apiKey, payload)
            executeImageRequest(provider, apiKey, request)
        }

    suspend fun editImageRemote(imageBytes: ByteArray, editPrompt: String): AiExecutionResult =
        executeWithFallback(AiCapability.IMAGE_EDITING) { provider, apiKey ->
            val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val payload = mergeCustomParams(provider.customParamsJson, JSONObject().apply {
                if (provider.modelName.isNotBlank()) put("model", provider.modelName)
                put("prompt", editPrompt)
                put("image_b64", b64)
            })
            val request = buildJsonPostRequest(provider, apiKey, payload)
            executeImageRequest(provider, apiKey, request)
        }

    suspend fun removeBackgroundRemote(imageBytes: ByteArray): AiExecutionResult =
        executeWithFallback(AiCapability.BACKGROUND_REMOVAL) { provider, apiKey ->
            val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val payload = mergeCustomParams(provider.customParamsJson, JSONObject().apply {
                put("image_file_b64", b64)
                if (provider.modelName.isNotBlank()) put("model", provider.modelName)
            })
            val request = buildJsonPostRequest(provider, apiKey, payload)
            executeImageRequest(provider, apiKey, request)
        }

    suspend fun upscaleImageRemote(imageBytes: ByteArray, scaleFactor: Int): AiExecutionResult =
        executeWithFallback(AiCapability.IMAGE_UPSCALING) { provider, apiKey ->
            val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val payload = mergeCustomParams(provider.customParamsJson, JSONObject().apply {
                put("image_b64", b64)
                put("scale", scaleFactor)
                if (provider.modelName.isNotBlank()) put("model", provider.modelName)
            })
            val request = buildJsonPostRequest(provider, apiKey, payload)
            executeImageRequest(provider, apiKey, request)
        }

    private suspend fun executeWithFallback(
        capability: AiCapability,
        block: suspend (AiProviderEntity, String) -> AiExecutionResult
    ): AiExecutionResult = withContext(Dispatchers.IO) {
        if (!externalServicesAllowed.value) {
            return@withContext AiExecutionResult(
                success = false,
                providerName = "Local PIE 2.0",
                capability = capability,
                errorMessage = "External AI services are disabled. PIE 2.0 is running locally."
            )
        }
        val candidates = providerDao.getByCapabilityOnce(capability.id)
            .filter { it.isEnabled && it.endpointUrl.isNotBlank() }

        if (candidates.isEmpty()) {
            return@withContext AiExecutionResult(
                success = false,
                providerName = "Local PIE 2.0",
                capability = capability,
                errorMessage = "No enabled external provider for ${capability.displayName}. Running locally."
            )
        }

        var lastResult: AiExecutionResult? = null
        for (provider in candidates) {
            val apiKey = credentialVault.getApiKey(provider.id)
            val attempts = (provider.maxRetries + 1).coerceIn(1, 4)
            for (attempt in 1..attempts) {
                val res = block(provider, apiKey)
                if (res.success) return@withContext res
                lastResult = res
                if (attempt < attempts) delay(350L * attempt)
            }
        }
        lastResult ?: AiExecutionResult(
            success = false,
            providerName = "External AI",
            capability = capability,
            errorMessage = "All providers failed"
        )
    }

    private fun buildTextPayload(provider: AiProviderEntity, prompt: String): JSONObject {
        val base = JSONObject().apply {
            if (provider.modelName.isNotBlank()) put("model", provider.modelName)
            put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", prompt)
                )
            )
            put("prompt", prompt)
        }
        return mergeCustomParams(provider.customParamsJson, base)
    }

    private fun mergeCustomParams(customJson: String, base: JSONObject): JSONObject {
        return try {
            val extra = JSONObject(customJson.ifBlank { "{}" })
            val keys = extra.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                base.put(k, extra.get(k))
            }
            base
        } catch (_: Exception) {
            base
        }
    }

    private fun buildJsonPostRequest(
        provider: AiProviderEntity,
        apiKey: String,
        payload: JSONObject
    ): Request {
        val builder = Request.Builder()
            .url(provider.endpointUrl)
            .post(payload.toString().toRequestBody(JSON_MEDIA))
        if (apiKey.isNotBlank() && provider.authHeaderName.isNotBlank()) {
            builder.addHeader(provider.authHeaderName, "${provider.authPrefix}$apiKey")
        }
        return builder.build()
    }

    private suspend fun executeRequest(
        provider: AiProviderEntity,
        @Suppress("UNUSED_PARAMETER") apiKey: String,
        request: Request,
        parser: (String) -> String?
    ): AiExecutionResult {
        val capability = AiCapability.fromId(provider.capabilityId)
        val start = System.currentTimeMillis()
        val client = baseHttpClient.newBuilder()
            .connectTimeout(provider.timeoutSeconds.toLong().coerceIn(5, 120), TimeUnit.SECONDS)
            .readTimeout(provider.timeoutSeconds.toLong().coerceIn(5, 120), TimeUnit.SECONDS)
            .build()

        return try {
            client.newCall(request).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return recordAndReturn(
                        provider, capability, false, resp.code, latency,
                        "HTTP ${resp.code}: ${bodyStr.take(180)}"
                    )
                }
                val parsed = parser(bodyStr)
                if (parsed.isNullOrBlank()) {
                    recordAndReturn(provider, capability, false, resp.code, latency, "Empty response text")
                } else {
                    recordAndReturn(
                        provider, capability, true, resp.code, latency,
                        "Completed in ${latency}ms", textOutput = parsed
                    )
                }
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            recordAndReturn(provider, capability, false, null, latency, e.message ?: "Request failed")
        }
    }

    private suspend fun executeImageRequest(
        provider: AiProviderEntity,
        @Suppress("UNUSED_PARAMETER") apiKey: String,
        request: Request
    ): AiExecutionResult {
        val capability = AiCapability.fromId(provider.capabilityId)
        val start = System.currentTimeMillis()
        val client = baseHttpClient.newBuilder()
            .connectTimeout(provider.timeoutSeconds.toLong().coerceIn(5, 120), TimeUnit.SECONDS)
            .readTimeout(provider.timeoutSeconds.toLong().coerceIn(5, 120), TimeUnit.SECONDS)
            .build()

        return try {
            client.newCall(request).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                if (!resp.isSuccessful) {
                    val err = resp.body?.string()?.take(180).orEmpty()
                    return recordAndReturn(provider, capability, false, resp.code, latency, "HTTP ${resp.code}: $err")
                }
                val contentType = resp.header("Content-Type").orEmpty()
                val rawBytes = resp.body?.bytes() ?: ByteArray(0)
                val imageBytes = if (contentType.contains("image")) {
                    rawBytes
                } else {
                    extractBase64ImageFromJson(String(rawBytes))
                }
                if (imageBytes != null && imageBytes.isNotEmpty()) {
                    recordAndReturn(
                        provider, capability, true, resp.code, latency,
                        "Image received (${imageBytes.size / 1024} KB)", imageBytes = imageBytes
                    )
                } else {
                    recordAndReturn(provider, capability, false, resp.code, latency, "No image payload returned")
                }
            }
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - start
            recordAndReturn(provider, capability, false, null, latency, e.message ?: "Image request failed")
        }
    }

    private fun extractTextResponse(bodyText: String): String? {
        return try {
            val json = JSONObject(bodyText)
            val choices = json.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                val first = choices.getJSONObject(0)
                first.optJSONObject("message")?.optString("content")
                    ?: first.optString("text")
            } else {
                json.optString("output").takeIf { it.isNotBlank() }
                    ?: json.optString("text").takeIf { it.isNotBlank() }
                    ?: json.optString("result").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            bodyText.takeIf { it.isNotBlank() }
        }
    }

    private fun extractBase64ImageFromJson(bodyText: String): ByteArray? {
        return try {
            val json = JSONObject(bodyText)
            val b64 = json.optJSONArray("data")?.optJSONObject(0)?.optString("b64_json")
                ?: json.optString("image_b64").takeIf { it.isNotBlank() }
                ?: json.optString("image").takeIf { it.isNotBlank() }
                ?: json.optString("b64_json").takeIf { it.isNotBlank() }
            if (b64.isNullOrBlank()) null else Base64.decode(b64, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun recordAndReturn(
        provider: AiProviderEntity,
        capability: AiCapability,
        success: Boolean,
        httpCode: Int?,
        latencyMs: Long,
        message: String,
        textOutput: String? = null,
        imageBytes: ByteArray? = null
    ): AiExecutionResult {
        apiLogDao.insert(
            ApiLogEntity(
                providerId = provider.id,
                providerName = provider.name,
                capabilityId = capability.id,
                success = success,
                httpCode = httpCode,
                latencyMs = latencyMs,
                message = message
            )
        )
        return AiExecutionResult(
            success = success,
            providerName = provider.name,
            capability = capability,
            textOutput = textOutput,
            imageBytes = imageBytes,
            latencyMs = latencyMs,
            httpCode = httpCode,
            errorMessage = if (success) null else message
        )
    }

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
