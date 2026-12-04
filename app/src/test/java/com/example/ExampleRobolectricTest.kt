package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.model.AssetCategory
import com.example.model.CompositionLayoutStyle
import com.example.model.DesignDocument
import com.example.model.DesignLayer
import com.example.model.ImageFormat
import com.example.pie.AssetIndexRecord
import com.example.pie.AssetIntelligence
import com.example.pie.CompositionIntelligence
import com.example.pie.DesignIntelligence
import com.example.pie.ImageIntelligence
import com.example.pie.PromptIntelligence
import com.example.processing.ImageProcessingEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun appNameMatchesPinArt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("PinArt", appName)
    }

    @Test
    fun piePipelineComposesAndSerializesProject() {
        val promptIntelligence = PromptIntelligence()
        val assetIntelligence = AssetIntelligence()
        val compositionIntelligence = CompositionIntelligence()
        val designIntelligence = DesignIntelligence(assetIntelligence, compositionIntelligence)

        val analysis = promptIntelligence.analyze("Cyberpunk football club crest neon purple 2:3")
        assertEquals(1000, analysis.targetWidth)
        assertEquals(1500, analysis.targetHeight)
        assertEquals(AssetCategory.FOOTBALL_CLUBS_BADGES, analysis.primaryCategory)
        assertEquals(CompositionLayoutStyle.BADGE_SHOWCASE, analysis.layoutStyle)

        val fakeAssets = listOf(
            AssetIndexRecord(
                id = "a1",
                title = "Neon Club Crest",
                category = AssetCategory.FOOTBALL_CLUBS_BADGES,
                format = ImageFormat.PNG,
                isTransparent = true,
                isSticker = true,
                tags = listOf("club", "crest", "neon"),
                filePath = "/tmp/crest.png",
                width = 512,
                height = 512,
                sha256 = "abc"
            )
        )

        val document = designIntelligence.generateDesignDocument(analysis, fakeAssets)
        assertTrue(document.layers.any { it is DesignLayer.ImageLayer })
        assertTrue(document.layers.any { it is DesignLayer.TextLayer })

        val json = document.toJson()
        val restored = DesignDocument.fromJson(json)
        assertEquals(document.id, restored.id)
        assertEquals(document.canvasWidth, restored.canvasWidth)
        assertEquals(document.layers.size, restored.layers.size)
    }

    @Test
    fun imageIntelligenceDetectsTransparency() {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.TRANSPARENT)
        for (x in 16 until 48) {
            for (y in 16 until 48) {
                bmp.setPixel(x, y, Color.MAGENTA)
            }
        }
        val intel = ImageIntelligence()
        val report = intel.analyzeBitmap(bmp)
        bmp.recycle()
        assertTrue(report.hasAlphaChannel)
        assertTrue(report.isGenuinelyTransparent)
        assertTrue(report.transparentPixelRatio > 0.5f)
    }

    @Test
    fun imageProcessingEngineExportsTransparentPng() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = ImageProcessingEngine(context)
        val doc = DesignDocument(
            title = "Test Export",
            canvasWidth = 400,
            canvasHeight = 600,
            layers = listOf(
                DesignLayer.TextLayer(text = "PINART", xFraction = 0.5f, yFraction = 0.5f)
            )
        )
        val outDir = File(context.cacheDir, "test_exports")
        val res = engine.renderAndExport(
            document = doc,
            targetWidth = 400,
            targetHeight = 600,
            format = ImageFormat.PNG,
            qualityPercent = 90,
            transparentBackground = true,
            outputDir = outDir,
            saveToMediaStore = false
        )
        val outcome = res.getOrNull()
        assertNotNull(outcome)
        assertTrue(outcome!!.internalFile.exists())
        assertEquals(400, outcome.width)
        assertEquals(600, outcome.height)
    }

    @Test
    fun multiSourceSearchEngineAutoDisablesUnavailableSourceAndKeepsOthers() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.db.PinArtDatabase::class.java
        ).allowMainThreadQueries().build()

        val vault = com.example.data.security.SecureCredentialVault(context)
        val engine = com.example.discovery.MultiSourceSearchEngine(
            baseClient = okhttp3.OkHttpClient(),
            imageSourceDao = db.imageSourceDao(),
            sourceLogDao = db.sourceLogDao(),
            credentialVault = vault,
            assetDao = db.assetDao(),
            assetIntelligence = com.example.pie.AssetIntelligence(),
            imageIntelligence = com.example.pie.ImageIntelligence(),
            assetsDirProvider = { File(context.cacheDir, "assets") }
        )
        engine.ensureDefaultSourcesRegistered()

        // Enable Pinterest without OAuth token (restricted) and register a fast healthy test adapter
        engine.setSourceEnabled("pinterest", true)
        engine.registerAdapter(object : com.example.discovery.adapter.ImageProviderAdapter {
            override val sourceId = "mock_healthy"
            override val defaultConfig = com.example.data.db.ImageSourceConfigEntity(
                id = "mock_healthy",
                displayName = "Healthy Adapter",
                endpointUrl = "https://example.com",
                requiresApiKey = false,
                apiKeyLabel = "None",
                authModeDescription = "Test",
                isEnabled = true,
                priority = 0
            )
            override suspend fun search(context: com.example.discovery.adapter.ProviderQueryContext) =
                com.example.discovery.adapter.ProviderSearchOutcome(
                    items = listOf(
                        com.example.discovery.RemoteAssetItem(
                            id = "h1",
                            title = "Transparent Sticker",
                            sourceId = "mock_healthy",
                            sourceName = "Healthy Adapter",
                            previewUrl = "https://example.com/s.png",
                            downloadUrl = "https://example.com/s.png",
                            format = ImageFormat.PNG,
                            likelyTransparent = true,
                            width = 512,
                            height = 512,
                            suggestedCategory = AssetCategory.ANIME_STICKERS
                        )
                    ),
                    httpCode = 200
                )
            override suspend fun testConnection(
                httpClient: okhttp3.OkHttpClient,
                config: com.example.data.db.ImageSourceConfigEntity,
                apiKey: String
            ) = com.example.discovery.adapter.ProviderConnectionStatus(true, 200, 5L, "OK")
        })
        // Disable other live network adapters in this offline test so only pinterest + mock_healthy run
        engine.registry.getAll().forEach {
            if (it.sourceId != "pinterest" && it.sourceId != "mock_healthy") {
                engine.setSourceEnabled(it.sourceId, false)
            }
        }
        db.imageSourceDao().upsert(engine.registry.getById("mock_healthy")!!.defaultConfig)

        val result = engine.searchAllEnabled("sticker", null, page = 1, pageSize = 10)
        assertEquals(1, result.items.size)
        assertEquals("mock_healthy", result.items.first().sourceId)

        val pinterestAfter = db.imageSourceDao().getById("pinterest")
        assertNotNull(pinterestAfter)
        assertEquals(false, pinterestAfter!!.isEnabled)
        assertTrue(pinterestAfter.autoDisabled)
        db.close()
    }

    @Test
    fun proBitmapFiltersAndBackgroundStudioCutoutAndBrushOperateProperly() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val srcFile = File(context.cacheDir, "subject_card.png")
        val cutoutFile = File(context.cacheDir, "subject_cutout.png")
        val brushedFile = File(context.cacheDir, "subject_brushed.png")

        // Create 48x48 white background with solid blue center square
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        for (x in 14 until 34) {
            for (y in 14 until 34) {
                bmp.setPixel(x, y, Color.BLUE)
            }
        }
        srcFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        // 1. Test full Pro pixel pipeline filters
        val filtered = com.example.processing.ProBitmapFilters.applyFullAdjustmentsBitmap(
            bmp,
            com.example.model.ColorAdjustments(
                exposure = 0.4f,
                gamma = 1.2f,
                curvesMidtone = 0.1f,
                hslHueShift = 30f,
                glowIntensity = 0.25f,
                vignetteIntensity = 0.2f
            )
        )
        assertEquals(48, filtered.width)
        val styled = com.example.processing.ProBitmapFilters.applyStyleEffects(
            filtered,
            com.example.model.LayerStyleEffects(
                dropShadowEnabled = true,
                strokeEnabled = true,
                effect3dDepth = 0.3f,
                flipHorizontal = true
            )
        )
        assertTrue(styled.width >= 48)
        filtered.recycle()
        styled.recycle()
        bmp.recycle()

        // 2. Test edge-preserving Background Studio cutout
        val engine = ImageProcessingEngine(context)
        val cutRes = engine.removeBackgroundLocal(srcFile.absolutePath, cutoutFile, tolerance = 35f, featherPx = 2f)
        assertTrue(cutRes.isSuccess)
        val cutBmp = android.graphics.BitmapFactory.decodeFile(cutoutFile.absolutePath)
        assertNotNull(cutBmp)
        // Corner white pixel should become transparent; center blue pixel remains opaque
        assertEquals(0, Color.alpha(cutBmp!!.getPixel(1, 1)))
        assertTrue(Color.alpha(cutBmp.getPixel(24, 24)) > 200)
        cutBmp.recycle()

        // 3. Test Brush edits: Erase center-left, Restore corner, Smart Heal
        val brushRes = engine.applyBackgroundBrushEdits(
            currentPath = cutoutFile.absolutePath,
            originalSourcePath = srcFile.absolutePath,
            strokes = listOf(
                com.example.processing.BrushStroke(
                    mode = com.example.processing.StudioBrushMode.ERASER,
                    points = listOf(com.example.processing.BrushStrokePoint(0.5f, 0.5f)),
                    radiusFraction = 0.08f
                ),
                com.example.processing.BrushStroke(
                    mode = com.example.processing.StudioBrushMode.RESTORE,
                    points = listOf(com.example.processing.BrushStrokePoint(0.05f, 0.05f)),
                    radiusFraction = 0.08f
                )
            ),
            featherPx = 1f,
            outputFile = brushedFile
        )
        assertTrue(brushRes.isSuccess)
        val brushedBmp = android.graphics.BitmapFactory.decodeFile(brushedFile.absolutePath)
        assertNotNull(brushedBmp)
        // Restored corner pixel should have alpha > 0, erased center pixel alpha < 128
        assertTrue(Color.alpha(brushedBmp!!.getPixel(2, 2)) > 150)
        assertTrue(Color.alpha(brushedBmp.getPixel(24, 24)) < 128)
        brushedBmp.recycle()
    }

    @Test
    fun pro4KTextureExportAndOfflineApiGuardWorkCleanly() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = ImageProcessingEngine(context)
        val doc = DesignDocument(
            title = "4K Studio Render",
            canvasWidth = 3840,
            canvasHeight = 2160,
            background = com.example.model.CanvasBackground(
                type = com.example.model.BackgroundType.TEXTURE,
                texturePreset = com.example.model.CanvasTexturePreset.CYBER_GRID
            ),
            layers = listOf(
                DesignLayer.TextLayer(
                    text = "PINART 4K",
                    effect3dDepth = 0.4f,
                    blendMode = com.example.model.LayerBlendMode.SCREEN
                )
            )
        )
        val outDir = File(context.cacheDir, "exports_4k")
        val res = engine.renderAndExport(
            document = doc,
            targetWidth = 3840,
            targetHeight = 2160,
            format = ImageFormat.WEBP,
            qualityPercent = 90,
            transparentBackground = false,
            outputDir = outDir,
            saveToMediaStore = false
        )
        val outcome = res.getOrNull()
        assertNotNull(outcome)
        assertEquals(3840, outcome!!.width)
        assertEquals(2160, outcome.height)
        assertTrue(outcome.internalFile.exists())

        // Verify ApiIntelligenceManager offline external-disabled guard & WorkflowManager checkpoints
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.example.data.db.PinArtDatabase::class.java
        ).allowMainThreadQueries().build()
        val vault = com.example.data.security.SecureCredentialVault(context)
        val apiManager = com.example.pie.ApiIntelligenceManager(
            providerDao = db.providerDao(),
            apiLogDao = db.apiLogDao(),
            credentialVault = vault,
            baseHttpClient = okhttp3.OkHttpClient()
        )
        apiManager.ensureDefaultTemplatesIfEmpty()
        apiManager.setExternalServicesAllowed(false)
        assertEquals(false, apiManager.hasEnabledProviderFor(com.example.model.AiCapability.TEXT_GENERATION))
        val imgEditRes = apiManager.editImageRemote(byteArrayOf(1, 2, 3), "Neon glow")
        assertEquals(false, imgEditRes.success)
        assertTrue(imgEditRes.errorMessage!!.contains("disabled", ignoreCase = true))

        val pi = PromptIntelligence()
        val ai = AssetIntelligence()
        val ci = CompositionIntelligence()
        val wm = com.example.pie.WorkflowManager(
            promptIntelligence = pi,
            assetIntelligence = ai,
            imageIntelligence = ImageIntelligence(),
            compositionIntelligence = ci,
            designIntelligence = DesignIntelligence(ai, ci),
            apiIntelligenceManager = apiManager
        )
        wm.recordCheckpoint(com.example.model.SmartWorkflowStage.PROMPT_AND_BRIEF, "Prompt analyzed")
        wm.recordCheckpoint(com.example.model.SmartWorkflowStage.ASSET_MATCHING, "Assets matched")
        wm.recordCheckpoint(com.example.model.SmartWorkflowStage.COMPOSITION_VARIANTS, "Variants generated", doc)
        val rolled = wm.rollbackToStage(com.example.model.SmartWorkflowStage.ASSET_MATCHING)
        assertNotNull(rolled)
        assertEquals(com.example.model.SmartWorkflowStage.ASSET_MATCHING, rolled!!.stage)
        db.close()
    }

    @Test
    fun proDesignDocumentJsonRoundtripPreservesAllProAttributes() {
        val doc = DesignDocument(
            title = "Pro Studio Test",
            canvasWidth = 2160,
            canvasHeight = 3240,
            background = com.example.model.CanvasBackground(
                type = com.example.model.BackgroundType.TEXTURE,
                primaryColorHex = 0xFF0A0812L,
                secondaryColorHex = 0xFF3B0764L,
                texturePreset = com.example.model.CanvasTexturePreset.CYBER_GRID
            ),
            layers = listOf(
                DesignLayer.ImageLayer(
                    name = "Cutout Hero",
                    filePath = "/tmp/cutout.png",
                    originalFilePath = "/tmp/raw.png",
                    edgeFeatherPx = 3.5f,
                    blendMode = com.example.model.LayerBlendMode.OVERLAY,
                    adjustments = com.example.model.ColorAdjustments(
                        exposure = 0.6f,
                        gamma = 1.25f,
                        hslHueShift = 24f,
                        curvesShadow = -0.15f,
                        glowIntensity = 0.4f,
                        filterPreset = com.example.model.StudioFilterPreset.ANIME
                    ),
                    styleEffects = com.example.model.LayerStyleEffects(
                        dropShadowEnabled = true,
                        strokeEnabled = true,
                        effect3dDepth = 0.35f,
                        perspectiveX = 12f,
                        flipHorizontal = true
                    )
                ),
                DesignLayer.TextLayer(
                    text = "PINART PRO",
                    effect3dDepth = 0.5f,
                    blendMode = com.example.model.LayerBlendMode.SCREEN
                )
            )
        )

        val restored = DesignDocument.fromJson(doc.toJson())
        assertEquals(com.example.model.BackgroundType.TEXTURE, restored.background.type)
        assertEquals(com.example.model.CanvasTexturePreset.CYBER_GRID, restored.background.texturePreset)

        val img = restored.layers[0] as DesignLayer.ImageLayer
        assertEquals("/tmp/raw.png", img.originalFilePath)
        assertEquals(3.5f, img.edgeFeatherPx, 0.01f)
        assertEquals(com.example.model.LayerBlendMode.OVERLAY, img.blendMode)
        assertEquals(0.6f, img.adjustments.exposure, 0.01f)
        assertEquals(com.example.model.StudioFilterPreset.ANIME, img.adjustments.filterPreset)
        assertTrue(img.adjustments.requiresPixelPipeline)
        assertTrue(img.styleEffects.dropShadowEnabled)
        assertTrue(img.styleEffects.flipHorizontal)
        assertEquals(0.35f, img.styleEffects.effect3dDepth, 0.01f)

        val txt = restored.layers[1] as DesignLayer.TextLayer
        assertEquals(0.5f, txt.effect3dDepth, 0.01f)
        assertEquals(com.example.model.LayerBlendMode.SCREEN, txt.blendMode)
    }
}
