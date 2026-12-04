package com.example.discovery.adapter

import com.example.data.db.ImageSourceConfigEntity
import com.example.discovery.DiscoveryTopicFilter
import com.example.model.AssetCategory
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

internal object AdapterHelpers {
    const val USER_AGENT = "PinArtStudio/1.0 (Android; MultiSourceImageStudio)"

    fun effectiveQuery(ctx: ProviderQueryContext): String {
        val raw = ctx.query.trim()
        val boost = ctx.topicFilter?.queryBoost.orEmpty()
        return when {
            raw.isNotBlank() && boost.isNotBlank() -> "$raw ${boost.split(" ").first()}"
            raw.isNotBlank() -> raw
            boost.isNotBlank() -> boost
            else -> "minimalist graphic art"
        }
    }

    fun targetCategory(ctx: ProviderQueryContext): AssetCategory =
        ctx.topicFilter?.mappedCategory ?: AssetCategory.MINIMALIST_GRAPHICS

    fun customClient(base: OkHttpClient, config: ImageSourceConfigEntity): OkHttpClient {
        val t = config.timeoutSeconds.toLong().coerceIn(5, 60)
        return base.newBuilder()
            .connectTimeout(t, TimeUnit.SECONDS)
            .readTimeout(t, TimeUnit.SECONDS)
            .build()
    }

    fun parseCustomParams(json: String): Map<String, String> {
        return try {
            val obj = JSONObject(json.ifBlank { "{}" })
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k)
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun missingKeyOutcome(sourceName: String, authHint: String): ProviderSearchOutcome =
        ProviderSearchOutcome(
            items = emptyList(),
            hasMore = false,
            httpCode = null,
            errorMessage = "$sourceName requires credentials ($authHint). Configure in Settings -> Discovery Sources.",
            shouldAutoDisable = true
        )

    fun probeUrl(
        client: OkHttpClient,
        config: ImageSourceConfigEntity,
        url: String,
        headerName: String? = null,
        headerValue: String? = null
    ): ProviderConnectionStatus {
        val start = System.currentTimeMillis()
        return try {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
            if (!headerName.isNullOrBlank() && !headerValue.isNullOrBlank()) {
                builder.header(headerName, headerValue)
            }
            customClient(client, config).newCall(builder.build()).execute().use { resp ->
                val latency = System.currentTimeMillis() - start
                val ok = resp.isSuccessful
                ProviderConnectionStatus(
                    reachable = ok,
                    httpCode = resp.code,
                    latencyMs = latency,
                    message = if (ok) "Connected (HTTP ${resp.code}, ${latency}ms)"
                    else "HTTP ${resp.code}: ${resp.message}"
                )
            }
        } catch (e: Exception) {
            ProviderConnectionStatus(
                reachable = false,
                httpCode = null,
                latencyMs = System.currentTimeMillis() - start,
                message = e.message ?: "Connection failed"
            )
        }
    }
}
