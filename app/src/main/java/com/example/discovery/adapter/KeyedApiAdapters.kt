package com.example.discovery.adapter

import com.example.data.db.ImageSourceConfigEntity
import com.example.discovery.RemoteAssetItem
import com.example.model.AssetCategory
import com.example.model.ImageFormat
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class UnsplashAdapter : ImageProviderAdapter {
    override val sourceId = "unsplash"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Unsplash",
        endpointUrl = "https://api.unsplash.com/search/photos",
        requiresApiKey = true,
        apiKeyLabel = "Unsplash Access Key (Client-ID)",
        authModeDescription = "High-res photography via Unsplash API (Client-ID authorization)",
        isEnabled = false,
        priority = 10
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.apiKey.isBlank()) {
            return AdapterHelpers.missingKeyOutcome(defaultConfig.displayName, "Access Key")
        }
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("query", AdapterHelpers.effectiveQuery(context))
            ?.addQueryParameter("page", context.page.toString())
            ?.addQueryParameter("per_page", context.pageSize.coerceIn(5, 30).toString())
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Unsplash URL", shouldAutoDisable = true)

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", AdapterHelpers.USER_AGENT)
            .header("Authorization", "Client-ID ${context.apiKey}")
            .build()

        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Unsplash HTTP ${resp.code}",
                    shouldAutoDisable = resp.code == 401 || resp.code == 403
                )
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            val arr = root.optJSONArray("results") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val urls = obj.optJSONObject("urls") ?: continue
                val full = urls.optString("raw").ifBlank { urls.optString("full") }
                val preview = urls.optString("regular").ifBlank { urls.optString("small") }
                if (!full.startsWith("http")) continue
                items += RemoteAssetItem(
                    id = "uns_${obj.optString("id", i.toString())}",
                    title = obj.optString("alt_description").ifBlank { obj.optString("description") }.ifBlank { "Unsplash Photo" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = preview,
                    downloadUrl = full,
                    format = ImageFormat.JPG,
                    likelyTransparent = false,
                    width = obj.optInt("width", 1920),
                    height = obj.optInt("height", 1080),
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = obj.optJSONObject("user")?.optString("name").orEmpty(),
                    license = "Unsplash License",
                    pageUrl = obj.optJSONObject("links")?.optString("html").orEmpty()
                )
            }
            ProviderSearchOutcome(
                items = items,
                hasMore = root.optInt("total_pages", 1) > context.page,
                httpCode = resp.code
            )
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus {
        if (apiKey.isBlank()) {
            return ProviderConnectionStatus(false, null, 0, "API key required")
        }
        return AdapterHelpers.probeUrl(
            httpClient, config, "${config.endpointUrl}?query=minimal&per_page=1",
            "Authorization", "Client-ID $apiKey"
        )
    }
}

class PexelsAdapter : ImageProviderAdapter {
    override val sourceId = "pexels"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Pexels",
        endpointUrl = "https://api.pexels.com/v1/search",
        requiresApiKey = true,
        apiKeyLabel = "Pexels API Key",
        authModeDescription = "Original high-resolution stock imagery via Pexels API",
        isEnabled = false,
        priority = 11
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.apiKey.isBlank()) {
            return AdapterHelpers.missingKeyOutcome(defaultConfig.displayName, "API Key")
        }
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("query", AdapterHelpers.effectiveQuery(context))
            ?.addQueryParameter("page", context.page.toString())
            ?.addQueryParameter("per_page", context.pageSize.coerceIn(5, 30).toString())
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Pexels URL", shouldAutoDisable = true)

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", AdapterHelpers.USER_AGENT)
            .header("Authorization", context.apiKey)
            .build()

        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Pexels HTTP ${resp.code}",
                    shouldAutoDisable = resp.code == 401 || resp.code == 403
                )
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            val photos = root.optJSONArray("photos") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until photos.length()) {
                val obj = photos.getJSONObject(i)
                val src = obj.optJSONObject("src") ?: continue
                val original = src.optString("original")
                val preview = src.optString("medium").ifBlank { original }
                if (!original.startsWith("http")) continue
                items += RemoteAssetItem(
                    id = "pxl_${obj.optLong("id", i.toLong())}",
                    title = obj.optString("alt").ifBlank { "Pexels Photo" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = preview,
                    downloadUrl = original,
                    format = ImageFormat.JPG,
                    likelyTransparent = false,
                    width = obj.optInt("width", 1920),
                    height = obj.optInt("height", 1280),
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = obj.optString("photographer"),
                    license = "Pexels License",
                    pageUrl = obj.optString("url")
                )
            }
            ProviderSearchOutcome(items = items, hasMore = root.has("next_page"), httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus {
        if (apiKey.isBlank()) return ProviderConnectionStatus(false, null, 0, "API key required")
        return AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl}?query=nature&per_page=1", "Authorization", apiKey)
    }
}

class PixabayAdapter : ImageProviderAdapter {
    override val sourceId = "pixabay"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Pixabay",
        endpointUrl = "https://pixabay.com/api/",
        requiresApiKey = true,
        apiKeyLabel = "Pixabay API Key",
        authModeDescription = "Supports transparent PNG illustrations, vectors, and photos",
        isEnabled = false,
        priority = 12
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.apiKey.isBlank()) {
            return AdapterHelpers.missingKeyOutcome(defaultConfig.displayName, "API Key")
        }
        val builder = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("key", context.apiKey)
            ?.addQueryParameter("q", AdapterHelpers.effectiveQuery(context))
            ?.addQueryParameter("page", context.page.toString())
            ?.addQueryParameter("per_page", context.pageSize.coerceIn(5, 30).toString())
            ?.addQueryParameter("safesearch", "true")
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Pixabay URL", shouldAutoDisable = true)

        if (context.transparentOnly) {
            builder.addQueryParameter("colors", "transparent")
            builder.addQueryParameter("image_type", "illustration")
        }

        val req = Request.Builder().url(builder.build()).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Pixabay HTTP ${resp.code}",
                    shouldAutoDisable = resp.code == 400 || resp.code == 401 || resp.code == 403
                )
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            val hits = root.optJSONArray("hits") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until hits.length()) {
                val obj = hits.getJSONObject(i)
                val full = obj.optString("largeImageURL").ifBlank { obj.optString("webformatURL") }
                val preview = obj.optString("webformatURL").ifBlank { full }
                if (!full.startsWith("http")) continue
                val fmt = ImageFormat.fromMimeOrUrl(null, full)
                val trans = fmt == ImageFormat.PNG || context.transparentOnly
                items += RemoteAssetItem(
                    id = "pxb_${obj.optLong("id", i.toLong())}",
                    title = obj.optString("tags", "Pixabay Asset").substringBefore(",").trim().ifBlank { "Pixabay Asset" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = preview,
                    downloadUrl = full,
                    format = fmt,
                    likelyTransparent = trans,
                    isSticker = trans,
                    width = obj.optInt("imageWidth", 1280),
                    height = obj.optInt("imageHeight", 1280),
                    sizeBytes = obj.optLong("imageSize", 0L),
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = obj.optString("user"),
                    license = "Pixabay Content License",
                    pageUrl = obj.optString("pageURL")
                )
            }
            ProviderSearchOutcome(items = items, hasMore = items.size >= context.pageSize, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus {
        if (apiKey.isBlank()) return ProviderConnectionStatus(false, null, 0, "API key required")
        return AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl}?key=$apiKey&q=art&per_page=3")
    }
}

class ImgurAdapter : ImageProviderAdapter {
    override val sourceId = "imgur"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Imgur",
        endpointUrl = "https://api.imgur.com/3/gallery/search/top/all",
        requiresApiKey = true,
        apiKeyLabel = "Imgur Client-ID",
        authModeDescription = "Imgur Gallery Search API (Client-ID header)",
        isEnabled = false,
        priority = 13
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.apiKey.isBlank()) {
            return AdapterHelpers.missingKeyOutcome(defaultConfig.displayName, "Client-ID")
        }
        val url = "${context.config.endpointUrl.trimEnd('/')}/${context.page - 1}".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", AdapterHelpers.effectiveQuery(context))
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Imgur URL", shouldAutoDisable = true)

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", AdapterHelpers.USER_AGENT)
            .header("Authorization", "Client-ID ${context.apiKey}")
            .build()

        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Imgur HTTP ${resp.code}",
                    shouldAutoDisable = resp.code == 401 || resp.code == 403
                )
            }
            val data = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until minOf(data.length(), context.pageSize)) {
                val item = data.getJSONObject(i)
                val firstImg = item.optJSONArray("images")?.optJSONObject(0) ?: item
                val link = firstImg.optString("link")
                val mime = firstImg.optString("type")
                if (!link.startsWith("http") || mime.startsWith("video/")) continue
                val fmt = ImageFormat.fromMimeOrUrl(mime, link)
                items += RemoteAssetItem(
                    id = "imgur_${firstImg.optString("id", i.toString())}",
                    title = item.optString("title", "Imgur Graphic").ifBlank { "Imgur Graphic" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = link,
                    downloadUrl = link,
                    format = fmt,
                    likelyTransparent = fmt == ImageFormat.PNG,
                    width = firstImg.optInt("width", 1024),
                    height = firstImg.optInt("height", 1024),
                    sizeBytes = firstImg.optLong("size", 0L),
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    pageUrl = item.optString("link")
                )
            }
            ProviderSearchOutcome(items = items, hasMore = items.size >= 5, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus {
        if (apiKey.isBlank()) return ProviderConnectionStatus(false, null, 0, "Client-ID required")
        return AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl}/0?q=art", "Authorization", "Client-ID $apiKey")
    }
}

class GiphyAdapter : ImageProviderAdapter {
    override val sourceId = "giphy"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Giphy Stickers",
        endpointUrl = "https://api.giphy.com/v1/stickers/search",
        requiresApiKey = true,
        apiKeyLabel = "Giphy API Key",
        authModeDescription = "Transparent WEBP/PNG stickers via Giphy Stickers API",
        isEnabled = false,
        priority = 14
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.apiKey.isBlank()) {
            return AdapterHelpers.missingKeyOutcome(defaultConfig.displayName, "API Key")
        }
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("api_key", context.apiKey)
            ?.addQueryParameter("q", AdapterHelpers.effectiveQuery(context))
            ?.addQueryParameter("limit", context.pageSize.coerceIn(5, 25).toString())
            ?.addQueryParameter("offset", ((context.page - 1) * context.pageSize).toString())
            ?.addQueryParameter("rating", "g")
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Giphy URL", shouldAutoDisable = true)

        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Giphy HTTP ${resp.code}",
                    shouldAutoDisable = resp.code == 401 || resp.code == 403
                )
            }
            val data = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until data.length()) {
                val obj = data.getJSONObject(i)
                val images = obj.optJSONObject("images") ?: continue
                val still = images.optJSONObject("original_still")?.optString("url")
                val orig = images.optJSONObject("original")
                val webp = orig?.optString("webp")?.takeIf { it.startsWith("http") }
                val dl = still?.takeIf { it.startsWith("http") } ?: webp ?: orig?.optString("url") ?: continue
                val fmt = ImageFormat.fromMimeOrUrl(null, dl)
                items += RemoteAssetItem(
                    id = "giphy_${obj.optString("id", i.toString())}",
                    title = obj.optString("title", "Giphy Sticker").ifBlank { "Giphy Sticker" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = webp ?: dl,
                    downloadUrl = dl,
                    format = fmt,
                    likelyTransparent = true,
                    isSticker = true,
                    width = orig?.optInt("width", 480) ?: 480,
                    height = orig?.optInt("height", 480) ?: 480,
                    suggestedCategory = AssetCategory.DECORATIVE_EFFECTS
                )
            }
            ProviderSearchOutcome(items = items, hasMore = items.size >= context.pageSize, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus {
        if (apiKey.isBlank()) return ProviderConnectionStatus(false, null, 0, "API key required")
        return AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl}?api_key=$apiKey&q=glow&limit=1")
    }
}

class TenorAdapter : ImageProviderAdapter {
    override val sourceId = "tenor"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Tenor Stickers",
        endpointUrl = "https://tenor.googleapis.com/v2/search",
        requiresApiKey = true,
        apiKeyLabel = "Tenor API Key",
        authModeDescription = "Tenor v2 Stickers API (transparent WEBP/PNG stickers)",
        isEnabled = false,
        priority = 15
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.apiKey.isBlank()) {
            return AdapterHelpers.missingKeyOutcome(defaultConfig.displayName, "API Key")
        }
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("key", context.apiKey)
            ?.addQueryParameter("q", AdapterHelpers.effectiveQuery(context))
            ?.addQueryParameter("searchfilter", "sticker")
            ?.addQueryParameter("media_filter", "webp_transparent,png_transparent,tinywebp_transparent")
            ?.addQueryParameter("limit", context.pageSize.coerceIn(5, 25).toString())
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Tenor URL", shouldAutoDisable = true)

        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Tenor HTTP ${resp.code}",
                    shouldAutoDisable = resp.code == 400 || resp.code == 401 || resp.code == 403
                )
            }
            val results = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until results.length()) {
                val obj = results.getJSONObject(i)
                val formats = obj.optJSONObject("media_formats") ?: continue
                val media = formats.optJSONObject("png_transparent")
                    ?: formats.optJSONObject("webp_transparent")
                    ?: formats.optJSONObject("tinywebp_transparent")
                    ?: continue
                val dl = media.optString("url")
                if (!dl.startsWith("http")) continue
                val dims = media.optJSONArray("dims")
                val fmt = ImageFormat.fromMimeOrUrl(null, dl)
                items += RemoteAssetItem(
                    id = "tenor_${obj.optString("id", i.toString())}",
                    title = obj.optString("content_description", "Tenor Sticker").ifBlank { "Tenor Sticker" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = dl,
                    downloadUrl = dl,
                    format = fmt,
                    likelyTransparent = true,
                    isSticker = true,
                    width = dims?.optInt(0, 512) ?: 512,
                    height = dims?.optInt(1, 512) ?: 512,
                    sizeBytes = media.optLong("size", 0L),
                    suggestedCategory = AssetCategory.ANIME_STICKERS
                )
            }
            ProviderSearchOutcome(items = items, hasMore = false, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus {
        if (apiKey.isBlank()) return ProviderConnectionStatus(false, null, 0, "API key required")
        return AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl}?key=$apiKey&q=sticker&limit=1")
    }
}

class PinterestAdapter : ImageProviderAdapter {
    override val sourceId = "pinterest"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Pinterest (OAuth API v5)",
        endpointUrl = "https://api.pinterest.com/v5/pins",
        requiresApiKey = true,
        apiKeyLabel = "Pinterest OAuth 2.0 Bearer Token",
        authModeDescription = "Restricted by Pinterest: requires OAuth Bearer token (no unauthenticated public search API)",
        isEnabled = false,
        priority = 16
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.apiKey.isBlank()) {
            return AdapterHelpers.missingKeyOutcome(
                defaultConfig.displayName,
                "OAuth 2.0 Bearer Token (Pinterest restricts unauthenticated search)"
            )
        }
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("page_size", context.pageSize.coerceIn(5, 25).toString())
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Pinterest URL", shouldAutoDisable = true)

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", AdapterHelpers.USER_AGENT)
            .header("Authorization", "Bearer ${context.apiKey}")
            .build()

        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Pinterest API HTTP ${resp.code} (restricted or expired OAuth token)",
                    shouldAutoDisable = resp.code == 401 || resp.code == 403
                )
            }
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return ProviderSearchOutcome()
            val q = context.query.trim().lowercase()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val title = obj.optString("title").ifBlank { obj.optString("description") }.ifBlank { "Pinterest Pin" }
                if (q.isNotBlank() && !title.lowercase().contains(q)) continue
                val orig = obj.optJSONObject("media")?.optJSONObject("images")?.optJSONObject("originals")
                val imgUrl = orig?.optString("url") ?: continue
                if (!imgUrl.startsWith("http")) continue
                val fmt = ImageFormat.fromMimeOrUrl(null, imgUrl)
                items += RemoteAssetItem(
                    id = "pin_${obj.optString("id", i.toString())}",
                    title = title,
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = imgUrl,
                    downloadUrl = imgUrl,
                    format = fmt,
                    likelyTransparent = fmt == ImageFormat.PNG,
                    width = orig.optInt("width", 1000),
                    height = orig.optInt("height", 1500),
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    pageUrl = obj.optString("link")
                )
            }
            ProviderSearchOutcome(items = items, hasMore = false, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus {
        if (apiKey.isBlank()) {
            return ProviderConnectionStatus(false, null, 0, "OAuth Bearer token required (public search is restricted by Pinterest)")
        }
        return AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl}?page_size=1", "Authorization", "Bearer $apiKey")
    }
}
