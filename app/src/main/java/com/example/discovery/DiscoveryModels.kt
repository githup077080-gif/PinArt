package com.example.discovery

import com.example.model.AssetCategory
import com.example.model.ImageFormat
import kotlin.math.max

enum class DiscoveryTopicFilter(
    val id: String,
    val label: String,
    val queryBoost: String,
    val mappedCategory: AssetCategory
) {
    ANIME("anime", "Anime", "anime illustration character", AssetCategory.ANIME_CHARACTERS),
    FOOTBALL("football", "Football", "football soccer player match", AssetCategory.FOOTBALL_PLAYERS),
    MINIMALIST("minimalist", "Minimalist", "minimalist geometric abstract", AssetCategory.MINIMALIST_GRAPHICS),
    DARK_FANTASY("dark_fantasy", "Dark Fantasy", "dark fantasy gothic dragon castle", AssetCategory.DARK_FANTASY),
    GAMING("gaming", "Gaming", "gaming esports cyberpunk neon", AssetCategory.GAMING),
    NATURE("nature", "Nature", "nature mountain forest aurora", AssetCategory.NATURE),
    CHARACTERS("characters", "Characters", "character portrait concept art", AssetCategory.ANIME_CHARACTERS),
    LOGOS("logos", "Logos", "club crest logo badge emblem png", AssetCategory.FOOTBALL_CLUBS_BADGES),
    BACKGROUNDS("backgrounds", "Backgrounds", "wallpaper dark backdrop gradient", AssetCategory.CINEMATIC_ELEMENTS),
    STICKERS("stickers", "Stickers", "transparent sticker decal png", AssetCategory.ANIME_STICKERS),
    CINEMATIC("cinematic", "Cinematic", "cinematic lighting flare smoke", AssetCategory.CINEMATIC_ELEMENTS);

    companion object {
        fun fromCategory(category: AssetCategory?): DiscoveryTopicFilter? = when (category) {
            AssetCategory.ANIME_CHARACTERS -> ANIME
            AssetCategory.ANIME_STICKERS -> STICKERS
            AssetCategory.FOOTBALL_PLAYERS -> FOOTBALL
            AssetCategory.FOOTBALL_CLUBS_BADGES -> LOGOS
            AssetCategory.MINIMALIST_GRAPHICS -> MINIMALIST
            AssetCategory.DARK_FANTASY -> DARK_FANTASY
            AssetCategory.GAMING -> GAMING
            AssetCategory.NATURE -> NATURE
            AssetCategory.CINEMATIC_ELEMENTS -> CINEMATIC
            AssetCategory.TRANSPARENT_OBJECTS -> STICKERS
            AssetCategory.DECORATIVE_EFFECTS -> BACKGROUNDS
            null -> null
        }
    }
}

data class RemoteAssetItem(
    val id: String,
    val title: String,
    val sourceId: String,
    val sourceName: String,
    val previewUrl: String,
    val downloadUrl: String,
    val format: ImageFormat,
    val likelyTransparent: Boolean,
    val isSticker: Boolean = likelyTransparent,
    val width: Int,
    val height: Int,
    val sizeBytes: Long = 0L,
    val suggestedCategory: AssetCategory,
    val author: String = "",
    val license: String = "",
    val pageUrl: String = ""
) {
    val resolutionTier: String
        get() {
            val maxDim = max(width, height)
            return when {
                maxDim >= 2160 -> "4K"
                maxDim >= 1440 -> "Full HD"
                maxDim >= 720 -> "HD"
                maxDim > 0 -> "SD"
                else -> "Auto"
            }
        }
}

data class SourceSearchReport(
    val sourceId: String,
    val sourceName: String,
    val itemCount: Int,
    val latencyMs: Long,
    val success: Boolean,
    val autoDisabled: Boolean = false,
    val message: String
)

data class MultiSourceSearchResult(
    val items: List<RemoteAssetItem>,
    val sourceReports: List<SourceSearchReport>,
    val hasNextPage: Boolean,
    val currentPage: Int
)
