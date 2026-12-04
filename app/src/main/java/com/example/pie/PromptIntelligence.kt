package com.example.pie

import com.example.model.AssetCategory
import com.example.model.CanvasTexturePreset
import com.example.model.CompositionLayoutStyle
import com.example.model.PromptAnalysis
import com.example.model.StructuredDesignSpec
import com.example.model.StudioFilterPreset
import java.util.Locale

/**
 * PIE Module 1: Prompt Intelligence 2.0.
 * Performs structured local NLP analysis: extracts subjects, styles, color harmony,
 * mood, target dimensions, produces a StructuredDesignSpec, and detects missing
 * prompt details with actionable one-tap refinement suggestions.
 */
class PromptIntelligence {

    private val styleKeywords = mapOf(
        "cyberpunk" to "Cyberpunk Neon",
        "neon" to "Electric Neon",
        "minimal" to "Minimalist Editorial",
        "minimalist" to "Minimalist Editorial",
        "dark fantasy" to "Dark Fantasy",
        "gothic" to "Gothic Noir",
        "vintage" to "Retro Vintage",
        "retro" to "Retro Vapor",
        "cinematic" to "Cinematic Dramatic",
        "futuristic" to "Futuristic Glass",
        "anime" to "Anime Dynamic",
        "3d" to "3D Glossy Render",
        "grunge" to "Urban Grunge",
        "clean" to "Clean Studio"
    )

    private val moodKeywords = mapOf(
        "dramatic" to "Dramatic",
        "epic" to "Epic",
        "energetic" to "High Energy",
        "calm" to "Serene",
        "serene" to "Serene",
        "mysterious" to "Mysterious",
        "dark" to "Dark & Moody",
        "bold" to "Bold Contrast",
        "luxury" to "Luxury Sleek",
        "sleek" to "Luxury Sleek",
        "electric" to "Electric"
    )

    private val colorPaletteMap = mapOf(
        "purple" to listOf(0xFF0A0714L, 0xFF5B21B6L, 0xFFA855F7L),
        "violet" to listOf(0xFF090612L, 0xFF6D28D9L, 0xFFC084FCL),
        "cyber" to listOf(0xFF050814L, 0xFF4C1D95L, 0xFF22D3EEL),
        "neon" to listOf(0xFF070612L, 0xFF7C3AEDL, 0xFFF472B6L),
        "gold" to listOf(0xFF0D0B08L, 0xFF422006L, 0xFFFBBF24L),
        "red" to listOf(0xFF100608L, 0xFF7F1D1DL, 0xFFEF4444L),
        "crimson" to listOf(0xFF10060AL, 0xFF881337L, 0xFFF43F5EL),
        "blue" to listOf(0xFF060A14L, 0xFF1E3A8AL, 0xFF38BDF8L),
        "green" to listOf(0xFF05100CL, 0xFF064E3BL, 0xFF10B981L),
        "emerald" to listOf(0xFF04100CL, 0xFF065F46L, 0xFF34D399L),
        "monochrome" to listOf(0xFF09090BL, 0xFF27272AL, 0xFFF4F4F5L),
        "black" to listOf(0xFF050507L, 0xFF18181BL, 0xFF8B5CF6L),
        "white" to listOf(0xFFF8FAFC, 0xFFE2E8F0, 0xFF6D28D9L)
    )

    private val stopWords = setOf(
        "a", "an", "the", "with", "for", "and", "or", "in", "on", "of", "to",
        "create", "make", "design", "poster", "pin", "pinterest", "image", "style", "background"
    )

    fun analyze(
        prompt: String,
        defaultWidth: Int = 1000,
        defaultHeight: Int = 1500,
        preferredLayout: CompositionLayoutStyle? = null
    ): PromptAnalysis {
        val normalized = prompt.trim().lowercase(Locale.ROOT)

        val (width, height) = extractDimensions(normalized, defaultWidth, defaultHeight)
        val primaryCategory = detectCategory(normalized)
        val matchedStyles = styleKeywords.entries
            .filter { normalized.contains(it.key) }
            .map { it.value }
            .distinct()
        val styles = matchedStyles.ifEmpty { listOf("Futuristic Editorial") }

        val matchedMood = moodKeywords.entries
            .firstOrNull { normalized.contains(it.key) }
            ?.value
        val mood = matchedMood ?: when (primaryCategory) {
            AssetCategory.DARK_FANTASY -> "Mysterious"
            AssetCategory.FOOTBALL_PLAYERS, AssetCategory.GAMING -> "High Energy"
            AssetCategory.NATURE -> "Serene"
            else -> "Bold Contrast"
        }

        val palette = extractPalette(normalized, primaryCategory)
        val subjects = extractSubjects(prompt)
        val layout = preferredLayout ?: inferLayoutStyle(normalized, primaryCategory)
        val preferTransparent = normalized.contains("transparent") ||
            normalized.contains("sticker") ||
            normalized.contains("png") ||
            normalized.contains("badge") ||
            normalized.contains("logo")

        val headline = buildHeadline(subjects, primaryCategory)
        val subtitle = "${styles.first()} • $mood"

        val structuredSpec = buildStructuredSpec(
            subjects = subjects,
            primaryCategory = primaryCategory,
            styles = styles,
            layout = layout,
            normalizedPrompt = normalized
        )

        val missingSuggestions = detectMissingDetails(
            normalized = normalized,
            hasExplicitStyle = matchedStyles.isNotEmpty(),
            hasExplicitMood = matchedMood != null,
            hasExplicitColor = colorPaletteMap.keys.any { normalized.contains(it) },
            hasExplicitSize = hasExplicitDimensionHint(normalized)
        )

        val enhanced = buildString {
            append(prompt.trim().ifEmpty { primaryCategory.displayName })
            append(" | Subject: ")
            append(structuredSpec.primarySubject)
            append(" | Style: ")
            append(styles.joinToString(", "))
            append(" | Mood: ")
            append(mood)
            append(" | Filter: ")
            append(structuredSpec.suggestedFilter.displayName)
            append(" | Canvas: ${width}x$height")
        }

        return PromptAnalysis(
            rawPrompt = prompt,
            enhancedPrompt = enhanced,
            subjects = subjects,
            primaryCategory = primaryCategory,
            styles = styles,
            mood = mood,
            paletteHexes = palette,
            layoutStyle = layout,
            targetWidth = width,
            targetHeight = height,
            headlineText = headline,
            subtitleText = subtitle,
            preferTransparentAssets = preferTransparent,
            structuredSpec = structuredSpec,
            missingDetailSuggestions = missingSuggestions
        )
    }

    private fun buildStructuredSpec(
        subjects: List<String>,
        primaryCategory: AssetCategory,
        styles: List<String>,
        layout: CompositionLayoutStyle,
        normalizedPrompt: String
    ): StructuredDesignSpec {
        val suggestedFilter = when {
            normalizedPrompt.contains("dark fantasy") || primaryCategory == AssetCategory.DARK_FANTASY -> StudioFilterPreset.DARK_FANTASY
            normalizedPrompt.contains("anime") || primaryCategory == AssetCategory.ANIME_CHARACTERS -> StudioFilterPreset.ANIME
            normalizedPrompt.contains("cyber") || normalizedPrompt.contains("neon") -> StudioFilterPreset.NEON_CYBER
            normalizedPrompt.contains("cinematic") -> StudioFilterPreset.CINEMATIC
            normalizedPrompt.contains("minimal") || primaryCategory == AssetCategory.MINIMALIST_GRAPHICS -> StudioFilterPreset.MINIMAL
            normalizedPrompt.contains("gold") -> StudioFilterPreset.WARM_GOLD
            else -> StudioFilterPreset.CINEMATIC
        }

        val suggestedTexture = when {
            normalizedPrompt.contains("cyber") || primaryCategory == AssetCategory.GAMING -> CanvasTexturePreset.CYBER_GRID
            normalizedPrompt.contains("anime") || normalizedPrompt.contains("collage") -> CanvasTexturePreset.HALFTONE_DOTS
            normalizedPrompt.contains("fantasy") || normalizedPrompt.contains("space") -> CanvasTexturePreset.STARFIELD_DUST
            normalizedPrompt.contains("minimal") -> CanvasTexturePreset.NONE
            else -> CanvasTexturePreset.DARK_NOISE
        }

        val suggestedFont = when (layout) {
            CompositionLayoutStyle.EDITORIAL_SPLIT -> "playfair"
            CompositionLayoutStyle.MINIMAL_FRAME -> "plus_jakarta"
            CompositionLayoutStyle.BADGE_SHOWCASE -> "bebas_neue"
            else -> "space_grotesk"
        }

        val harmony = when {
            normalizedPrompt.contains("gold") -> "Obsidian & Amber Gold"
            normalizedPrompt.contains("cyber") -> "Deep Indigo & Cyber Cyan"
            normalizedPrompt.contains("emerald") || normalizedPrompt.contains("green") -> "Emerald Nocturne"
            else -> "Near-Black & Electric Violet"
        }

        return StructuredDesignSpec(
            primarySubject = subjects.firstOrNull() ?: primaryCategory.shortName,
            secondaryElements = subjects.drop(1).ifEmpty { listOf("Glow Aura", "Editorial Type") },
            aestheticStyle = styles.first(),
            colorHarmonyLabel = harmony,
            suggestedFilter = suggestedFilter,
            suggestedTexture = suggestedTexture,
            suggestedFontId = suggestedFont
        )
    }

    private fun detectMissingDetails(
        normalized: String,
        hasExplicitStyle: Boolean,
        hasExplicitMood: Boolean,
        hasExplicitColor: Boolean,
        hasExplicitSize: Boolean
    ): List<String> {
        val suggestions = mutableListOf<String>()
        if (normalized.length < 8) {
            suggestions += "Add main subject (e.g. 'anime samurai' or 'football crest')"
        }
        if (!hasExplicitStyle) {
            suggestions += "Specify style: 'cyberpunk', 'cinematic', 'dark fantasy', or 'minimalist'"
        }
        if (!hasExplicitColor) {
            suggestions += "Add palette accent: 'electric purple', 'cyber cyan', or 'gold'"
        }
        if (!hasExplicitMood) {
            suggestions += "Include lighting mood: 'dramatic spotlight', 'neon glow', or 'serene'"
        }
        if (!hasExplicitSize) {
            suggestions += "Pin target ratio: '2:3 Pinterest', '16:9 landscape', or '4K'"
        }
        return suggestions
    }

    private fun hasExplicitDimensionHint(text: String): Boolean {
        val explicitRegex = Regex("""(\d{3,4})\s*[x×*]\s*(\d{3,4})""")
        return explicitRegex.containsMatchIn(text) ||
            text.contains("4k") ||
            text.contains("full hd") ||
            text.contains("1440") ||
            text.contains("square") ||
            text.contains("1:1") ||
            text.contains("landscape") ||
            text.contains("16:9") ||
            text.contains("2:3") ||
            text.contains("pinterest") ||
            text.contains("vertical")
    }

    private fun extractDimensions(text: String, defaultW: Int, defaultH: Int): Pair<Int, Int> {
        val explicitRegex = Regex("""(\d{3,4})\s*[x×*]\s*(\d{3,4})""")
        explicitRegex.find(text)?.let { match ->
            val w = match.groupValues[1].toIntOrNull()?.coerceIn(256, 4096) ?: defaultW
            val h = match.groupValues[2].toIntOrNull()?.coerceIn(256, 4096) ?: defaultH
            return w to h
        }
        return when {
            text.contains("4k") && (text.contains("landscape") || text.contains("16:9")) -> 3840 to 2160
            text.contains("4k") -> 2160 to 3240
            text.contains("full hd") || text.contains("1440") -> 1440 to 2160
            text.contains("square") || text.contains("1:1") -> 1080 to 1080
            text.contains("landscape") || text.contains("16:9") || text.contains("banner") -> 1920 to 1080
            text.contains("2:3") || text.contains("pinterest") || text.contains("vertical") -> 1000 to 1500
            else -> defaultW to defaultH
        }
    }

    private fun detectCategory(text: String): AssetCategory {
        if (text.isBlank()) return AssetCategory.MINIMALIST_GRAPHICS
        var bestCategory = AssetCategory.MINIMALIST_GRAPHICS
        var bestScore = 0
        AssetCategory.entries.forEach { category ->
            val score = category.keywords.count { kw -> text.contains(kw) }
            if (score > bestScore) {
                bestScore = score
                bestCategory = category
            }
        }
        return bestCategory
    }

    private fun extractPalette(text: String, category: AssetCategory): List<Long> {
        colorPaletteMap.entries.firstOrNull { text.contains(it.key) }?.let {
            return it.value
        }
        return when (category) {
            AssetCategory.FOOTBALL_PLAYERS, AssetCategory.FOOTBALL_CLUBS_BADGES ->
                listOf(0xFF090810L, 0xFF3B0764L, 0xFFA855F7L)
            AssetCategory.ANIME_CHARACTERS, AssetCategory.ANIME_STICKERS ->
                listOf(0xFF0A0814L, 0xFF6D28D9L, 0xFFF472B6L)
            AssetCategory.DARK_FANTASY ->
                listOf(0xFF07050EL, 0xFF311042L, 0xFFC084FCL)
            AssetCategory.GAMING ->
                listOf(0xFF050811L, 0xFF4C1D95L, 0xFF22D3EEL)
            AssetCategory.NATURE ->
                listOf(0xFF07110EL, 0xFF115E59L, 0xFF2DD4BFL)
            else -> listOf(0xFF0A0812L, 0xFF2E1065L, 0xFF8B5CF6L)
        }
    }

    private fun extractSubjects(prompt: String): List<String> {
        val tokens = prompt
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .split(Regex("""\s+"""))
            .map { it.trim() }
            .filter { it.length > 2 && !stopWords.contains(it.lowercase(Locale.ROOT)) }
        return tokens.distinct().take(6).ifEmpty { listOf("Studio", "Pin") }
    }

    private fun inferLayoutStyle(text: String, category: AssetCategory): CompositionLayoutStyle {
        return when {
            text.contains("badge") || text.contains("logo") || text.contains("crest") ||
                category == AssetCategory.FOOTBALL_CLUBS_BADGES -> CompositionLayoutStyle.BADGE_SHOWCASE
            text.contains("collage") || text.contains("sticker") ||
                category == AssetCategory.ANIME_STICKERS -> CompositionLayoutStyle.DYNAMIC_COLLAGE
            text.contains("editorial") || text.contains("magazine") || text.contains("typography") ->
                CompositionLayoutStyle.EDITORIAL_SPLIT
            text.contains("minimal") || category == AssetCategory.MINIMALIST_GRAPHICS ->
                CompositionLayoutStyle.MINIMAL_FRAME
            else -> CompositionLayoutStyle.HERO_CENTERED
        }
    }

    private fun buildHeadline(subjects: List<String>, category: AssetCategory): String {
        val meaningful = subjects.take(3).joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
        return meaningful.ifBlank { category.shortName.uppercase(Locale.ROOT) }
    }
}
