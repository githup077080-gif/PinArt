package com.example.model

enum class AssetCategory(
    val id: String,
    val displayName: String,
    val shortName: String,
    val keywords: List<String>,
    val defaultSearchQuery: String
) {
    FOOTBALL_PLAYERS(
        id = "football_players",
        displayName = "Football & Players",
        shortName = "Football",
        keywords = listOf("football", "soccer", "player", "striker", "goal", "messi", "ronaldo", "athlete", "stadium", "pitch", "jersey"),
        defaultSearchQuery = "football player soccer match"
    ),
    FOOTBALL_CLUBS_BADGES(
        id = "football_clubs",
        displayName = "Clubs, Logos & Badges",
        shortName = "Badges",
        keywords = listOf("club", "logo", "badge", "crest", "emblem", "shield", "fc", "team", "trophy", "league"),
        defaultSearchQuery = "football club crest badge logo png"
    ),
    ANIME_CHARACTERS(
        id = "anime_characters",
        displayName = "Anime Characters",
        shortName = "Anime",
        keywords = listOf("anime", "manga", "character", "samurai", "ninja", "hero", "otaku", "chibi", "cosplay", "illustration"),
        defaultSearchQuery = "anime character art"
    ),
    ANIME_STICKERS(
        id = "anime_stickers",
        displayName = "Anime Stickers",
        shortName = "Stickers",
        keywords = listOf("sticker", "chibi", "kawaii", "decal", "emote", "mascot", "cutout", "icon"),
        defaultSearchQuery = "anime sticker transparent icon"
    ),
    MINIMALIST_GRAPHICS(
        id = "minimalist_graphics",
        displayName = "Minimalist Graphics",
        shortName = "Minimal",
        keywords = listOf("minimal", "minimalist", "geometric", "abstract", "clean", "bauhaus", "line", "monochrome", "shape", "modern"),
        defaultSearchQuery = "minimalist geometric abstract graphic"
    ),
    DARK_FANTASY(
        id = "dark_fantasy",
        displayName = "Dark Fantasy",
        shortName = "Fantasy",
        keywords = listOf("dark", "fantasy", "dragon", "castle", "gothic", "knight", "magic", "mystic", "demon", "moon", "sword"),
        defaultSearchQuery = "dark fantasy gothic castle dragon art"
    ),
    GAMING(
        id = "gaming",
        displayName = "Gaming",
        shortName = "Gaming",
        keywords = listOf("gaming", "esports", "cyberpunk", "controller", "neon", "arcade", "fps", "rpg", "mech", "sci-fi"),
        defaultSearchQuery = "gaming esports cyberpunk neon controller"
    ),
    NATURE(
        id = "nature",
        displayName = "Nature",
        shortName = "Nature",
        keywords = listOf("nature", "mountain", "forest", "ocean", "sky", "sunset", "flower", "galaxy", "aurora", "waterfall"),
        defaultSearchQuery = "dramatic mountain aurora nature landscape"
    ),
    CINEMATIC_ELEMENTS(
        id = "cinematic_elements",
        displayName = "Cinematic Elements",
        shortName = "Cinematic",
        keywords = listOf("cinematic", "film", "lens", "flare", "smoke", "particles", "bokeh", "dramatic", "spotlight", "poster"),
        defaultSearchQuery = "cinematic dramatic lighting smoke particles"
    ),
    TRANSPARENT_OBJECTS(
        id = "transparent_objects",
        displayName = "Transparent Objects",
        shortName = "PNG Objects",
        keywords = listOf("transparent", "png", "cutout", "isolated", "object", "render", "3d", "crystal", "crown", "trophy"),
        defaultSearchQuery = "isolated transparent object png"
    ),
    DECORATIVE_EFFECTS(
        id = "decorative_effects",
        displayName = "Decorative Effects",
        shortName = "Effects",
        keywords = listOf("glow", "frame", "border", "sparkle", "gradient", "overlay", "texture", "light", "aura", "ornament"),
        defaultSearchQuery = "ornament frame glow decorative png"
    );

    companion object {
        fun fromId(id: String?): AssetCategory =
            entries.firstOrNull { it.id == id } ?: MINIMALIST_GRAPHICS
    }
}

enum class ImageFormat(val extension: String, val mimeType: String, val label: String) {
    PNG("png", "image/png", "PNG"),
    JPG("jpg", "image/jpeg", "JPG"),
    WEBP("webp", "image/webp", "WEBP");

    companion object {
        fun fromMimeOrUrl(mime: String?, urlOrName: String): ImageFormat {
            val lowerMime = mime.orEmpty().lowercase()
            val lowerPath = urlOrName.lowercase()
            return when {
                lowerMime.contains("png") || lowerPath.endsWith(".png") -> PNG
                lowerMime.contains("webp") || lowerPath.endsWith(".webp") -> WEBP
                else -> JPG
            }
        }

        fun fromExtension(ext: String?): ImageFormat =
            entries.firstOrNull { it.extension.equals(ext, ignoreCase = true) } ?: PNG
    }
}

enum class ExportPreset(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
    val qualityLabel: String
) {
    PINTEREST_HD("pin_hd", "Pinterest 2:3 HD", 1000, 1500, "HD"),
    PINTEREST_FHD("pin_fhd", "Pinterest 2:3 Full HD", 1440, 2160, "Full HD"),
    PINTEREST_4K("pin_4k", "Pinterest 2:3 4K", 2160, 3240, "4K"),
    SQUARE_HD("square_hd", "Square 1:1 HD", 1080, 1080, "HD"),
    LANDSCAPE_HD("land_hd", "Wide 16:9 Full HD", 1920, 1080, "Full HD"),
    LANDSCAPE_4K("land_4k", "Wide 16:9 4K", 3840, 2160, "4K"),
    CUSTOM("custom", "Custom Size", 1000, 1500, "Custom");

    companion object {
        fun fromId(id: String): ExportPreset =
            entries.firstOrNull { it.id == id } ?: PINTEREST_HD
    }
}
