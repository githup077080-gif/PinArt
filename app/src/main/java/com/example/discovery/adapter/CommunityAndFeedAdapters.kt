package com.example.discovery.adapter

import com.example.data.db.ImageSourceConfigEntity
import com.example.discovery.RemoteAssetItem
import com.example.model.ImageFormat
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class RedditAdapter : ImageProviderAdapter {
    override val sourceId = "reddit"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Reddit Public Images",
        endpointUrl = "https://www.reddit.com/search.json",
        requiresApiKey = false,
        apiKeyLabel = "Optional OAuth Bearer Token",
        authModeDescription = "Public image posts from Reddit search (optional OAuth token)",
        isEnabled = true,
        priority = 7
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.page > 1) return ProviderSearchOutcome()
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", "${AdapterHelpers.effectiveQuery(context)} (site:i.redd.it OR site:i.imgur.com)")
            ?.addQueryParameter("sort", "relevance")
            ?.addQueryParameter("limit", context.pageSize.coerceIn(10, 30).toString())
            ?.addQueryParameter("raw_json", "1")
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Reddit URL", shouldAutoDisable = true)

        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", AdapterHelpers.USER_AGENT)
        if (context.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${context.apiKey}")
        }

        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                val disable = resp.code == 401 || resp.code == 403 || resp.code == 429
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Reddit HTTP ${resp.code} (rate-limited or restricted)",
                    shouldAutoDisable = disable
                )
            }
            val children = JSONObject(resp.body?.string().orEmpty())
                .optJSONObject("data")
                ?.optJSONArray("children")
                ?: return ProviderSearchOutcome()

            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until children.length()) {
                val data = children.getJSONObject(i).optJSONObject("data") ?: continue
                if (data.optBoolean("over_18", false)) continue
                val imgUrl = data.optString("url_overridden_by_dest").ifBlank { data.optString("url") }
                if (!imgUrl.startsWith("http")) continue
                val isDirectImage = imgUrl.endsWith(".png", true) || imgUrl.endsWith(".jpg", true) ||
                    imgUrl.endsWith(".jpeg", true) || imgUrl.endsWith(".webp", true)
                if (!isDirectImage) continue
                val sourceObj = data.optJSONObject("preview")
                    ?.optJSONArray("images")
                    ?.optJSONObject(0)
                    ?.optJSONObject("source")
                val w = sourceObj?.optInt("width", 1080) ?: 1080
                val h = sourceObj?.optInt("height", 1080) ?: 1080
                val fmt = ImageFormat.fromMimeOrUrl(null, imgUrl)
                items += RemoteAssetItem(
                    id = "reddit_${data.optString("id", i.toString())}",
                    title = data.optString("title", "Reddit Artwork"),
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = imgUrl,
                    downloadUrl = imgUrl,
                    format = fmt,
                    likelyTransparent = fmt == ImageFormat.PNG,
                    width = w,
                    height = h,
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = "u/${data.optString("author")}",
                    pageUrl = "https://www.reddit.com${data.optString("permalink")}"
                )
            }
            ProviderSearchOutcome(items = items, hasMore = false, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ) = AdapterHelpers.probeUrl(
        httpClient,
        config,
        "${config.endpointUrl}?q=minimal&limit=1",
        headerName = if (apiKey.isNotBlank()) "Authorization" else null,
        headerValue = if (apiKey.isNotBlank()) "Bearer $apiKey" else null
    )
}

class FlickrAdapter : ImageProviderAdapter {
    override val sourceId = "flickr"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Flickr",
        endpointUrl = "https://www.flickr.com/services/rest/",
        requiresApiKey = false,
        apiKeyLabel = "Optional Flickr API Key (uses public feed if blank)",
        authModeDescription = "Official Flickr REST API with key, or public JSON tag feed without key",
        isEnabled = true,
        priority = 8
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        val tagQuery = AdapterHelpers.effectiveQuery(context)
        return if (context.apiKey.isNotBlank()) {
            searchOfficialApi(context, tagQuery)
        } else {
            if (context.page > 1) return ProviderSearchOutcome()
            searchPublicFeed(context, tagQuery)
        }
    }

    private fun searchOfficialApi(context: ProviderQueryContext, query: String): ProviderSearchOutcome {
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("method", "flickr.photos.search")
            ?.addQueryParameter("api_key", context.apiKey)
            ?.addQueryParameter("text", query)
            ?.addQueryParameter("extras", "url_o,url_l,url_m,o_dims,owner_name")
            ?.addQueryParameter("per_page", context.pageSize.coerceIn(5, 25).toString())
            ?.addQueryParameter("page", context.page.toString())
            ?.addQueryParameter("format", "json")
            ?.addQueryParameter("nojsoncallback", "1")
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Flickr URL", shouldAutoDisable = true)

        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(httpCode = resp.code, errorMessage = "Flickr HTTP ${resp.code}")
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            if (root.optString("stat") == "fail") {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Flickr: ${root.optString("message")}",
                    shouldAutoDisable = true
                )
            }
            val photos = root.optJSONObject("photos")?.optJSONArray("photo") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until photos.length()) {
                val obj = photos.getJSONObject(i)
                val full = obj.optString("url_o").takeIf { it.startsWith("http") }
                    ?: obj.optString("url_l").takeIf { it.startsWith("http") }
                    ?: obj.optString("url_m").takeIf { it.startsWith("http") }
                    ?: continue
                val preview = obj.optString("url_m").takeIf { it.startsWith("http") } ?: full
                val w = obj.optInt("width_o", obj.optInt("width_l", 1024))
                val h = obj.optInt("height_o", obj.optInt("height_l", 1024))
                val fmt = ImageFormat.fromMimeOrUrl(null, full)
                items += RemoteAssetItem(
                    id = "flickr_${obj.optString("id", i.toString())}",
                    title = obj.optString("title", "Flickr Photo").ifBlank { "Flickr Photo" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = preview,
                    downloadUrl = full,
                    format = fmt,
                    likelyTransparent = fmt == ImageFormat.PNG,
                    width = w,
                    height = h,
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = obj.optString("ownername")
                )
            }
            val pages = root.optJSONObject("photos")?.optInt("pages", 1) ?: 1
            ProviderSearchOutcome(items = items, hasMore = context.page < pages, httpCode = resp.code)
        }
    }

    private fun searchPublicFeed(context: ProviderQueryContext, query: String): ProviderSearchOutcome {
        val tags = query.split(Regex("\\s+")).take(3).joinToString(",")
        val url = "https://www.flickr.com/services/feeds/photos_public.gne".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("tags", tags)
            .addQueryParameter("format", "json")
            .addQueryParameter("nojsoncallback", "1")
            .build()
        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(httpCode = resp.code, errorMessage = "Flickr feed HTTP ${resp.code}")
            }
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val mUrl = obj.optJSONObject("media")?.optString("m")?.takeIf { it.startsWith("http") } ?: continue
                val largeUrl = mUrl.replace("_m.", "_b.")
                items += RemoteAssetItem(
                    id = "flickr_feed_$i",
                    title = obj.optString("title", "Flickr Public").ifBlank { "Flickr Public" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = mUrl,
                    downloadUrl = largeUrl,
                    format = ImageFormat.fromMimeOrUrl(null, largeUrl),
                    likelyTransparent = false,
                    width = 1024,
                    height = 768,
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = obj.optString("author"),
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
        val url = if (apiKey.isNotBlank()) {
            "${config.endpointUrl}?method=flickr.test.echo&api_key=$apiKey&format=json&nojsoncallback=1"
        } else {
            "https://www.flickr.com/services/feeds/photos_public.gne?format=json&nojsoncallback=1"
        }
        return AdapterHelpers.probeUrl(httpClient, config, url)
    }
}

class DeviantArtAdapter : ImageProviderAdapter {
    override val sourceId = "deviantart"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "DeviantArt",
        endpointUrl = "https://backend.deviantart.com/rss.xml",
        requiresApiKey = false,
        apiKeyLabel = "Optional OAuth Bearer Token",
        authModeDescription = "DeviantArt public MediaRSS feed (or OAuth2 API when Bearer token configured)",
        isEnabled = true,
        priority = 9
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.apiKey.isNotBlank() && context.config.endpointUrl.contains("api/v1")) {
            return searchOfficialOAuthApi(context)
        }
        if (context.page > 1) return ProviderSearchOutcome()

        val url = "https://backend.deviantart.com/rss.xml".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("type", "deviation")
            .addQueryParameter("q", AdapterHelpers.effectiveQuery(context))
            .build()

        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val disable = resp.code == 403 || resp.code == 429
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "DeviantArt HTTP ${resp.code}",
                    shouldAutoDisable = disable
                )
            }
            val xml = resp.body?.string().orEmpty()
            val items = parseMediaRssItems(xml, AdapterHelpers.targetCategory(context))
            ProviderSearchOutcome(items = items, hasMore = false, httpCode = resp.code)
        }
    }

    private fun searchOfficialOAuthApi(context: ProviderQueryContext): ProviderSearchOutcome {
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", AdapterHelpers.effectiveQuery(context))
            ?.addQueryParameter("offset", ((context.page - 1) * context.pageSize).toString())
            ?.addQueryParameter("limit", context.pageSize.coerceIn(5, 24).toString())
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid DeviantArt API URL", shouldAutoDisable = true)

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", AdapterHelpers.USER_AGENT)
            .header("Authorization", "Bearer ${context.apiKey}")
            .build()

        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "DeviantArt API HTTP ${resp.code}",
                    shouldAutoDisable = resp.code == 401 || resp.code == 403
                )
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            val results = root.optJSONArray("results") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until results.length()) {
                val obj = results.getJSONObject(i)
                val content = obj.optJSONObject("content") ?: continue
                val src = content.optString("src").takeIf { it.startsWith("http") } ?: continue
                val preview = obj.optJSONArray("thumbs")?.optJSONObject(0)?.optString("src") ?: src
                val fmt = ImageFormat.fromMimeOrUrl(null, src)
                items += RemoteAssetItem(
                    id = "da_${obj.optString("deviationid", i.toString())}",
                    title = obj.optString("title", "DeviantArt Work"),
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = preview,
                    downloadUrl = src,
                    format = fmt,
                    likelyTransparent = fmt == ImageFormat.PNG,
                    width = content.optInt("width", 1000),
                    height = content.optInt("height", 1000),
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = obj.optJSONObject("author")?.optString("username").orEmpty(),
                    pageUrl = obj.optString("url")
                )
            }
            ProviderSearchOutcome(items = items, hasMore = root.optBoolean("has_more"), httpCode = resp.code)
        }
    }

    private fun parseMediaRssItems(xml: String, category: com.example.model.AssetCategory): List<RemoteAssetItem> {
        val itemRegex = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)
        val titleRegex = Regex("<title><!\\[CDATA\\[(.*?)]]></title>|<title>(.*?)</title>")
        val mediaRegex = Regex("<media:content[^>]+url=\"([^\"]+)\"[^>]*?(?:width=\"(\\d+)\")?[^>]*?(?:height=\"(\\d+)\")?")
        val thumbRegex = Regex("<media:thumbnail[^>]+url=\"([^\"]+)\"")

        val list = mutableListOf<RemoteAssetItem>()
        itemRegex.findAll(xml).take(20).forEachIndexed { idx, match ->
            val block = match.groupValues[1]
            val media = mediaRegex.find(block) ?: return@forEachIndexed
            val fullUrl = media.groupValues[1].replace("&amp;", "&")
            if (!fullUrl.startsWith("http")) return@forEachIndexed
            val preview = thumbRegex.find(block)?.groupValues?.getOrNull(1)?.replace("&amp;", "&") ?: fullUrl
            val tMatch = titleRegex.find(block)
            val title = (tMatch?.groupValues?.getOrNull(1)?.ifBlank { tMatch.groupValues.getOrNull(2) } ?: "DeviantArt")
                .trim()
            val w = media.groupValues.getOrNull(2)?.toIntOrNull() ?: 1000
            val h = media.groupValues.getOrNull(3)?.toIntOrNull() ?: 1000
            val fmt = ImageFormat.fromMimeOrUrl(null, fullUrl)
            list += RemoteAssetItem(
                id = "da_rss_$idx",
                title = title,
                sourceId = sourceId,
                sourceName = defaultConfig.displayName,
                previewUrl = preview,
                downloadUrl = fullUrl,
                format = fmt,
                likelyTransparent = fmt == ImageFormat.PNG,
                width = w,
                height = h,
                suggestedCategory = category
            )
        }
        return list
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ) = AdapterHelpers.probeUrl(
        httpClient,
        config,
        if (apiKey.isNotBlank() && config.endpointUrl.contains("api/v1")) config.endpointUrl
        else "https://backend.deviantart.com/rss.xml?type=deviation&q=minimal",
        headerName = if (apiKey.isNotBlank()) "Authorization" else null,
        headerValue = if (apiKey.isNotBlank()) "Bearer $apiKey" else null
    )
}
