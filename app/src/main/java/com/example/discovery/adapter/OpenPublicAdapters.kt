package com.example.discovery.adapter

import com.example.data.db.ImageSourceConfigEntity
import com.example.discovery.DiscoveryTopicFilter
import com.example.discovery.RemoteAssetItem
import com.example.model.AssetCategory
import com.example.model.ImageFormat
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class WikimediaCommonsAdapter : ImageProviderAdapter {
    override val sourceId = "wikimedia_commons"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Wikimedia Commons",
        endpointUrl = "https://commons.wikimedia.org/w/api.php",
        requiresApiKey = false,
        apiKeyLabel = "None required",
        authModeDescription = "Public MediaWiki API (supports PNG, WEBP, JPG, transparent graphics)",
        isEnabled = true,
        priority = 1
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        val q = AdapterHelpers.effectiveQuery(context).let {
            if (context.transparentOnly && !it.contains("png", true)) "$it png" else it
        }
        val offset = (context.page - 1) * context.pageSize
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("action", "query")
            ?.addQueryParameter("generator", "search")
            ?.addQueryParameter("gsrnamespace", "6")
            ?.addQueryParameter("gsrsearch", q)
            ?.addQueryParameter("gsrlimit", context.pageSize.coerceIn(5, 25).toString())
            ?.addQueryParameter("gsroffset", offset.coerceAtLeast(0).toString())
            ?.addQueryParameter("prop", "imageinfo")
            ?.addQueryParameter("iiprop", "url|size|mime|extmetadata")
            ?.addQueryParameter("iiurlwidth", "720")
            ?.addQueryParameter("format", "json")
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Wikimedia endpoint", shouldAutoDisable = true)

        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(httpCode = resp.code, errorMessage = "Wikimedia HTTP ${resp.code}")
            }
            val json = JSONObject(resp.body?.string().orEmpty())
            val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val pageObj = pages.getJSONObject(key)
                val info = pageObj.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = info.optString("mime")
                if (!mime.startsWith("image/") || mime.contains("svg") || mime.contains("tiff")) continue
                val fullUrl = info.optString("url")
                if (fullUrl.isBlank()) continue
                val thumbUrl = info.optString("thumburl").ifBlank { fullUrl }
                val format = ImageFormat.fromMimeOrUrl(mime, fullUrl)
                val title = pageObj.optString("title")
                    .removePrefix("File:")
                    .substringBeforeLast(".")
                    .replace("_", " ")
                    .trim()
                val license = info.optJSONObject("extmetadata")
                    ?.optJSONObject("LicenseShortName")
                    ?.optString("value").orEmpty()
                val likelyTrans = format == ImageFormat.PNG ||
                    title.contains("logo", true) ||
                    title.contains("badge", true) ||
                    title.contains("transparent", true)
                items += RemoteAssetItem(
                    id = "wiki_$key",
                    title = title.ifBlank { "Commons Asset" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = thumbUrl,
                    downloadUrl = fullUrl,
                    format = format,
                    likelyTransparent = likelyTrans,
                    isSticker = likelyTrans,
                    width = info.optInt("width", 512),
                    height = info.optInt("height", 512),
                    sizeBytes = info.optLong("size", 0L),
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    license = license
                )
            }
            ProviderSearchOutcome(items = items, hasMore = items.size >= 5, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ) = AdapterHelpers.probeUrl(
        httpClient,
        config,
        "${config.endpointUrl}?action=query&meta=siteinfo&format=json"
    )
}

class OpenverseAdapter : ImageProviderAdapter {
    override val sourceId = "openverse"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Openverse",
        endpointUrl = "https://api.openverse.org/v1/images/",
        requiresApiKey = false,
        apiKeyLabel = "Optional Bearer Token",
        authModeDescription = "Public Creative Commons search (optional OAuth token for higher limits)",
        isEnabled = true,
        priority = 2
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        val urlBuilder = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", AdapterHelpers.effectiveQuery(context))
            ?.addQueryParameter("page", context.page.toString())
            ?.addQueryParameter("page_size", context.pageSize.coerceIn(5, 20).toString())
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Openverse URL", shouldAutoDisable = true)

        if (context.transparentOnly || context.formatFilter == ImageFormat.PNG) {
            urlBuilder.addQueryParameter("extension", "png")
        } else if (context.formatFilter == ImageFormat.WEBP) {
            urlBuilder.addQueryParameter("extension", "webp")
        }

        val reqBuilder = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", AdapterHelpers.USER_AGENT)
        if (context.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${context.apiKey}")
        }

        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                val disable = resp.code == 401 || resp.code == 403
                return ProviderSearchOutcome(
                    httpCode = resp.code,
                    errorMessage = "Openverse HTTP ${resp.code}",
                    shouldAutoDisable = disable
                )
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            val results = root.optJSONArray("results") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until results.length()) {
                val obj = results.getJSONObject(i)
                val fullUrl = obj.optString("url")
                if (!fullUrl.startsWith("http")) continue
                val thumb = obj.optString("thumbnail").takeIf { it.startsWith("http") } ?: fullUrl
                val filetype = obj.optString("filetype")
                val fmt = ImageFormat.fromMimeOrUrl(filetype, fullUrl)
                val trans = fmt == ImageFormat.PNG || filetype.equals("png", true)
                items += RemoteAssetItem(
                    id = "ov_${obj.optString("id", i.toString())}",
                    title = obj.optString("title", "Openverse Image").ifBlank { "Openverse Image" },
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = thumb,
                    downloadUrl = fullUrl,
                    format = fmt,
                    likelyTransparent = trans,
                    isSticker = trans,
                    width = obj.optInt("width", 800),
                    height = obj.optInt("height", 800),
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = obj.optString("creator"),
                    license = obj.optString("license"),
                    pageUrl = obj.optString("foreign_landing_url")
                )
            }
            ProviderSearchOutcome(
                items = items,
                hasMore = root.optInt("page_count", 1) > context.page,
                httpCode = resp.code
            )
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ) = AdapterHelpers.probeUrl(
        httpClient,
        config,
        "${config.endpointUrl}?q=minimal&page_size=1",
        headerName = if (apiKey.isNotBlank()) "Authorization" else null,
        headerValue = if (apiKey.isNotBlank()) "Bearer $apiKey" else null
    )
}

class OpenMojiAdapter : ImageProviderAdapter {
    override val sourceId = "openmoji"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "OpenMoji Stickers",
        endpointUrl = "https://raw.githubusercontent.com/hfg-gmuend/openmoji/master/data/openmoji.json",
        requiresApiKey = false,
        apiKeyLabel = "None required",
        authModeDescription = "Open-source CC-BY-SA 512x512 transparent PNG stickers & icons",
        isEnabled = true,
        priority = 3
    )

    @Volatile
    private var cachedCatalog: JSONArray? = null

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.formatFilter != null && context.formatFilter != ImageFormat.PNG) {
            return ProviderSearchOutcome()
        }
        val catalog = cachedCatalog ?: run {
            val req = Request.Builder().url(context.config.endpointUrl).header("User-Agent", AdapterHelpers.USER_AGENT).build()
            AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return ProviderSearchOutcome(httpCode = resp.code, errorMessage = "OpenMoji HTTP ${resp.code}")
                }
                JSONArray(resp.body?.string().orEmpty()).also { cachedCatalog = it }
            }
        }

        val tokens = AdapterHelpers.effectiveQuery(context).lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
        val matches = mutableListOf<RemoteAssetItem>()
        val skip = (context.page - 1) * context.pageSize
        var matchedIndex = 0

        for (i in 0 until catalog.length()) {
            val obj = catalog.getJSONObject(i)
            val annotation = obj.optString("annotation")
            val tags = obj.optString("tags")
            val group = obj.optString("group")
            val haystack = "$annotation $tags $group".lowercase()
            if (tokens.isEmpty() || tokens.any { haystack.contains(it) }) {
                if (matchedIndex >= skip && matches.size < context.pageSize) {
                    val hex = obj.optString("hexcode")
                    if (hex.isNotBlank()) {
                        val pngUrl = "https://cdn.jsdelivr.net/gh/hfg-gmuend/openmoji@latest/color/512x512/$hex.png"
                        matches += RemoteAssetItem(
                            id = "om_$hex",
                            title = annotation.replaceFirstChar { it.uppercase() }.ifBlank { "OpenMoji $hex" },
                            sourceId = sourceId,
                            sourceName = defaultConfig.displayName,
                            previewUrl = pngUrl,
                            downloadUrl = pngUrl,
                            format = ImageFormat.PNG,
                            likelyTransparent = true,
                            isSticker = true,
                            width = 512,
                            height = 512,
                            suggestedCategory = AssetCategory.TRANSPARENT_OBJECTS,
                            author = "OpenMoji",
                            license = "CC BY-SA 4.0"
                        )
                    }
                }
                matchedIndex++
                if (matches.size >= context.pageSize) break
            }
        }
        return ProviderSearchOutcome(items = matches, hasMore = matches.size >= context.pageSize, httpCode = 200)
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ) = AdapterHelpers.probeUrl(httpClient, config, config.endpointUrl)
}

class TheSportsDbAdapter : ImageProviderAdapter {
    override val sourceId = "thesportsdb"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "TheSportsDB",
        endpointUrl = "https://www.thesportsdb.com/api/v1/json",
        requiresApiKey = false,
        apiKeyLabel = "Optional Tier Key (default: 3)",
        authModeDescription = "Public football club PNG badges/logos & football player cutouts",
        isEnabled = true,
        priority = 4
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        if (context.page > 1) return ProviderSearchOutcome()
        val topic = context.topicFilter
        if (topic != null && topic != DiscoveryTopicFilter.FOOTBALL && topic != DiscoveryTopicFilter.LOGOS && topic != DiscoveryTopicFilter.CHARACTERS) {
            return ProviderSearchOutcome()
        }

        val tierKey = context.apiKey.ifBlank { "3" }
        val isLogoMode = topic == DiscoveryTopicFilter.LOGOS || context.query.contains("club", true) || context.query.contains("logo", true) || context.query.contains("badge", true)
        val searchTerm = context.query.trim().ifBlank { if (isLogoMode) "Arsenal" else "Messi" }
        val path = if (isLogoMode) "searchteams.php" else "searchplayers.php"
        val param = if (isLogoMode) "t" else "p"

        val url = "${context.config.endpointUrl.trimEnd('/')}/$tierKey/$path".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter(param, searchTerm)
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid TheSportsDB URL", shouldAutoDisable = true)

        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(httpCode = resp.code, errorMessage = "TheSportsDB HTTP ${resp.code}")
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            val arr = root.optJSONArray(if (isLogoMode) "teams" else "player") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until minOf(arr.length(), context.pageSize)) {
                val obj = arr.getJSONObject(i)
                if (isLogoMode) {
                    val badge = obj.optString("strBadge").takeIf { it.startsWith("http") }
                        ?: obj.optString("strLogo").takeIf { it.startsWith("http") }
                        ?: continue
                    items += RemoteAssetItem(
                        id = "tsdb_t_${obj.optString("idTeam", i.toString())}",
                        title = "${obj.optString("strTeam", "Club")} Crest",
                        sourceId = sourceId,
                        sourceName = defaultConfig.displayName,
                        previewUrl = badge,
                        downloadUrl = badge,
                        format = ImageFormat.PNG,
                        likelyTransparent = true,
                        isSticker = true,
                        width = 512,
                        height = 512,
                        suggestedCategory = AssetCategory.FOOTBALL_CLUBS_BADGES
                    )
                } else {
                    val cutout = obj.optString("strCutout").takeIf { it.startsWith("http") }
                    val render = obj.optString("strRender").takeIf { it.startsWith("http") }
                    val thumb = obj.optString("strThumb").takeIf { it.startsWith("http") }
                    val imgUrl = cutout ?: render ?: thumb ?: continue
                    val trans = cutout != null || render != null || imgUrl.endsWith(".png", true)
                    items += RemoteAssetItem(
                        id = "tsdb_p_${obj.optString("idPlayer", i.toString())}",
                        title = obj.optString("strPlayer", "Football Player"),
                        sourceId = sourceId,
                        sourceName = defaultConfig.displayName,
                        previewUrl = imgUrl,
                        downloadUrl = imgUrl,
                        format = ImageFormat.fromMimeOrUrl(null, imgUrl),
                        likelyTransparent = trans,
                        isSticker = trans,
                        width = 800,
                        height = 1000,
                        suggestedCategory = AssetCategory.FOOTBALL_PLAYERS
                    )
                }
            }
            ProviderSearchOutcome(items = items, hasMore = false, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ): ProviderConnectionStatus {
        val tier = apiKey.ifBlank { "3" }
        return AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl.trimEnd('/')}/$tier/searchteams.php?t=Arsenal")
    }
}

class JikanAnimeAdapter : ImageProviderAdapter {
    override val sourceId = "jikan_anime"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Jikan Anime",
        endpointUrl = "https://api.jikan.moe/v4/characters",
        requiresApiKey = false,
        apiKeyLabel = "None required",
        authModeDescription = "Public MyAnimeList v4 API for anime characters & artwork",
        isEnabled = true,
        priority = 5
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        val topic = context.topicFilter
        if (topic != null && topic != DiscoveryTopicFilter.ANIME && topic != DiscoveryTopicFilter.CHARACTERS && topic != DiscoveryTopicFilter.STICKERS) {
            return ProviderSearchOutcome()
        }
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", context.query.trim().ifBlank { "cyber" })
            ?.addQueryParameter("page", context.page.toString())
            ?.addQueryParameter("limit", context.pageSize.coerceIn(5, 20).toString())
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Jikan URL", shouldAutoDisable = true)

        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(httpCode = resp.code, errorMessage = "Jikan HTTP ${resp.code}")
            }
            val root = JSONObject(resp.body?.string().orEmpty())
            val data = root.optJSONArray("data") ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until data.length()) {
                val obj = data.getJSONObject(i)
                val images = obj.optJSONObject("images")
                val webpUrl = images?.optJSONObject("webp")?.optString("image_url")?.takeIf { it.startsWith("http") }
                val jpgUrl = images?.optJSONObject("jpg")?.optString("image_url")?.takeIf { it.startsWith("http") }
                val chosen = if (context.formatFilter == ImageFormat.JPG) jpgUrl ?: webpUrl else webpUrl ?: jpgUrl
                if (chosen.isNullOrBlank()) continue
                items += RemoteAssetItem(
                    id = "jikan_${obj.optInt("mal_id", i)}",
                    title = obj.optString("name", "Anime Character"),
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = chosen,
                    downloadUrl = chosen,
                    format = ImageFormat.fromMimeOrUrl(null, chosen),
                    likelyTransparent = false,
                    isSticker = false,
                    width = 450,
                    height = 700,
                    suggestedCategory = AssetCategory.ANIME_CHARACTERS,
                    pageUrl = obj.optString("url")
                )
            }
            val hasNext = root.optJSONObject("pagination")?.optBoolean("has_next_page") ?: false
            ProviderSearchOutcome(items = items, hasMore = hasNext, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ) = AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl}?q=sakura&limit=1")
}

class InternetArchiveAdapter : ImageProviderAdapter {
    override val sourceId = "internet_archive"
    override val defaultConfig = ImageSourceConfigEntity(
        id = sourceId,
        displayName = "Internet Archive",
        endpointUrl = "https://archive.org/advancedsearch.php",
        requiresApiKey = false,
        apiKeyLabel = "None required",
        authModeDescription = "Public domain artworks, vintage posters, and high-res photography",
        isEnabled = true,
        priority = 6
    )

    override suspend fun search(context: ProviderQueryContext): ProviderSearchOutcome {
        val q = "(${AdapterHelpers.effectiveQuery(context)}) AND mediatype:(image)"
        val url = context.config.endpointUrl.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", q)
            ?.addQueryParameter("fl[]", "identifier,title,creator,format")
            ?.addQueryParameter("rows", context.pageSize.coerceIn(5, 20).toString())
            ?.addQueryParameter("page", context.page.toString())
            ?.addQueryParameter("output", "json")
            ?.build()
            ?: return ProviderSearchOutcome(errorMessage = "Invalid Archive.org URL", shouldAutoDisable = true)

        val req = Request.Builder().url(url).header("User-Agent", AdapterHelpers.USER_AGENT).build()
        return AdapterHelpers.customClient(context.httpClient, context.config).newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                return ProviderSearchOutcome(httpCode = resp.code, errorMessage = "Internet Archive HTTP ${resp.code}")
            }
            val docs = JSONObject(resp.body?.string().orEmpty())
                .optJSONObject("response")
                ?.optJSONArray("docs")
                ?: return ProviderSearchOutcome()
            val items = mutableListOf<RemoteAssetItem>()
            for (i in 0 until docs.length()) {
                val doc = docs.getJSONObject(i)
                val identifier = doc.optString("identifier")
                if (identifier.isBlank()) continue
                val title = doc.optString("title", identifier)
                val thumbUrl = "https://archive.org/services/img/$identifier"
                items += RemoteAssetItem(
                    id = "ia_$identifier",
                    title = title,
                    sourceId = sourceId,
                    sourceName = defaultConfig.displayName,
                    previewUrl = thumbUrl,
                    downloadUrl = thumbUrl,
                    format = ImageFormat.JPG,
                    likelyTransparent = false,
                    width = 800,
                    height = 1000,
                    suggestedCategory = AdapterHelpers.targetCategory(context),
                    author = doc.optString("creator"),
                    license = "Public Domain / Archive",
                    pageUrl = "https://archive.org/details/$identifier"
                )
            }
            ProviderSearchOutcome(items = items, hasMore = items.size >= 5, httpCode = resp.code)
        }
    }

    override suspend fun testConnection(
        httpClient: OkHttpClient,
        config: ImageSourceConfigEntity,
        apiKey: String
    ) = AdapterHelpers.probeUrl(httpClient, config, "${config.endpointUrl}?q=mediatype:image&rows=1&output=json")
}
