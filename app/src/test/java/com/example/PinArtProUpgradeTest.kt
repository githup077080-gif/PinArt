package com.example

import com.example.model.AssetCategory
import com.example.model.BackgroundType
import com.example.model.CanvasBackground
import com.example.model.CanvasTexturePreset
import com.example.model.ColorAdjustments
import com.example.model.DesignDocument
import com.example.model.DesignFixAction
import com.example.model.DesignLayer
import com.example.model.ExportPreset
import com.example.model.ImageFormat
import com.example.model.LayerBlendMode
import com.example.model.LayerStyleEffects
import com.example.model.PieEngineSettings
import com.example.model.StudioFilterPreset
import com.example.pie.AssetIndexRecord
import com.example.pie.AssetIntelligence
import com.example.pie.CompositionIntelligence
import com.example.pie.DesignIntelligence
import com.example.pie.PromptIntelligence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinArtProUpgradeTest {

    private fun sampleAssets(): List<AssetIndexRecord> = listOf(
        AssetIndexRecord(
            id = "sticker_1",
            title = "Anime Cyber Striker Cutout",
            category = AssetCategory.ANIME_STICKERS,
            format = ImageFormat.PNG,
            isTransparent = true,
            isSticker = true,
            tags = listOf("anime", "cyber", "sticker", "neon"),
            filePath = "/tmp/sticker_1.png",
            width = 800,
            height = 800,
            sha256 = "sha_1",
            dHash = "ffff0000ffff0000"
        ),
        AssetIndexRecord(
            id = "sticker_dup",
            title = "Anime Cyber Cutout Near Duplicate",
            category = AssetCategory.ANIME_STICKERS,
            format = ImageFormat.PNG,
            isTransparent = true,
            isSticker = true,
            tags = listOf("anime", "sticker"),
            filePath = "/tmp/sticker_dup.png",
            width = 800,
            height = 800,
            sha256 = "sha_dup",
            dHash = "ffff0000ffff0001"
        ),
        AssetIndexRecord(
            id = "bg_1",
            title = "Dark Neon Cityscape Backdrop",
            category = AssetCategory.DARK_FANTASY,
            format = ImageFormat.JPG,
            isTransparent = false,
            isSticker = false,
            tags = listOf("dark", "neon", "backdrop", "landscape"),
            filePath = "/tmp/bg_1.jpg",
            width = 1920,
            height = 1080,
            sha256 = "sha_bg",
            dHash = "0000ffff0000ffff"
        )
    )

    @Test
    fun promptIntelligence2ExtractsStructuredSpecAndSuggestions() {
        val pi = PromptIntelligence()
        val sparse = pi.analyze("Dragon")
        assertNotNull(sparse.structuredSpec)
        assertTrue(sparse.missingDetailSuggestions.isNotEmpty())

        val rich = pi.analyze("Dark fantasy anime samurai poster 4k")
        assertEquals(StudioFilterPreset.DARK_FANTASY, rich.structuredSpec!!.suggestedFilter)
        assertEquals(2160, rich.targetWidth)
        assertEquals(3240, rich.targetHeight)

        val wide4k = pi.analyze("Cyber gaming banner 16:9 4k")
        assertEquals(ExportPreset.LANDSCAPE_4K.width, wide4k.targetWidth)
        assertEquals(ExportPreset.LANDSCAPE_4K.height, wide4k.targetHeight)
    }

    @Test
    fun assetIntelligence2PerceptualDHashAndStickerRecommendations() {
        val ai = AssetIntelligence()
        val pi = PromptIntelligence()
        val assets = sampleAssets()

        assertEquals(1, ai.dHashHammingDistance("ffff0000ffff0000", "ffff0000ffff0001"))
        assertTrue(ai.areVisuallySimilar(assets[0], assets[1]))
        assertFalse(ai.areVisuallySimilar(assets[0], assets[2]))

        val animeAnalysis = pi.analyze("anime cyber sticker neon")
        val stickers = ai.recommendStickersForProject(assets, animeAnalysis, limit = 4)
        assertTrue(stickers.isNotEmpty())
        assertTrue(stickers.all { it.isSticker || it.isTransparent })

        val darkAnalysis = pi.analyze("dark neon backdrop")
        val bgs = ai.recommendBackgroundsForProject(assets, darkAnalysis, limit = 2)
        assertEquals("bg_1", bgs.first().id)
    }

    @Test
    fun designIntelligence2GeneratesMultiVariantBalancedLayoutsAndVisualFixes() {
        val pi = PromptIntelligence()
        val ai = AssetIntelligence()
        val ci = CompositionIntelligence()
        val di = DesignIntelligence(ai, ci)

        val analysis = pi.analyze("Minimalist obsidian anime showcase")
        val variants = di.generateDesignVariants(analysis, sampleAssets(), PieEngineSettings())
        assertTrue(variants.size >= 3)
        assertTrue(variants.all { it.balanceReport.overallScore in 1..100 })
        assertTrue(variants.first().balanceReport.overallScore >= variants.last().balanceReport.overallScore)

        val baseDoc = variants.first().document
        val fixed = di.applyDesignFix(baseDoc, DesignFixAction.ADD_STUDIO_FRAME)
        assertTrue(fixed.layers.size >= baseDoc.layers.size)
        assertTrue(di.getTemplateCatalog().size >= 4)
    }
}
