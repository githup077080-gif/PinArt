package com.example

import com.example.model.AssetCategory
import com.example.model.ImageFormat
import com.example.pie.AssetIndexRecord
import com.example.pie.AssetIntelligence
import com.example.pie.PromptIntelligence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun promptIntelligenceExtractsDimensionsAndCategory() {
        val pi = PromptIntelligence()
        val analysis = pi.analyze("Dark fantasy dragon poster 4k")
        assertEquals(2160, analysis.targetWidth)
        assertEquals(3240, analysis.targetHeight)
        assertEquals(AssetCategory.DARK_FANTASY, analysis.primaryCategory)
        assertTrue(analysis.styles.any { it.contains("Dark Fantasy", ignoreCase = true) })
    }

    @Test
    fun assetIntelligenceRanksAndSearchesAccurately() {
        val ai = AssetIntelligence()
        val assets = listOf(
            AssetIndexRecord(
                id = "1",
                title = "Samurai Anime Sticker",
                category = AssetCategory.ANIME_STICKERS,
                format = ImageFormat.PNG,
                isTransparent = true,
                isSticker = true,
                tags = listOf("anime", "sticker", "transparent"),
                filePath = "/tmp/1.png",
                width = 800,
                height = 800,
                sha256 = "h1"
            ),
            AssetIndexRecord(
                id = "2",
                title = "Alpine Mountain",
                category = AssetCategory.NATURE,
                format = ImageFormat.JPG,
                isTransparent = false,
                isSticker = false,
                tags = listOf("mountain", "nature"),
                filePath = "/tmp/2.jpg",
                width = 1200,
                height = 800,
                sha256 = "h2"
            )
        )
        val filtered = ai.searchAssets(assets, "samurai", transparentOnly = true)
        assertEquals(1, filtered.size)
        assertEquals("1", filtered.first().id)
    }
}
