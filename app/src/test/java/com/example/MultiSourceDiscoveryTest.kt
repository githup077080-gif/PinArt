package com.example

import com.example.data.db.ImageSourceConfigEntity
import com.example.discovery.DiscoveryTopicFilter
import com.example.discovery.RemoteAssetItem
import com.example.discovery.adapter.DeviantArtAdapter
import com.example.discovery.adapter.FlickrAdapter
import com.example.discovery.adapter.GiphyAdapter
import com.example.discovery.adapter.ImageProviderAdapter
import com.example.discovery.adapter.ImgurAdapter
import com.example.discovery.adapter.InternetArchiveAdapter
import com.example.discovery.adapter.JikanAnimeAdapter
import com.example.discovery.adapter.OpenMojiAdapter
import com.example.discovery.adapter.OpenverseAdapter
import com.example.discovery.adapter.PexelsAdapter
import com.example.discovery.adapter.PinterestAdapter
import com.example.discovery.adapter.PixabayAdapter
import com.example.discovery.adapter.ProviderAdapterRegistry
import com.example.discovery.adapter.ProviderConnectionStatus
import com.example.discovery.adapter.ProviderQueryContext
import com.example.discovery.adapter.ProviderSearchOutcome
import com.example.discovery.adapter.RedditAdapter
import com.example.discovery.adapter.TenorAdapter
import com.example.discovery.adapter.TheSportsDbAdapter
import com.example.discovery.adapter.UnsplashAdapter
import com.example.discovery.adapter.WikimediaCommonsAdapter
import com.example.model.AssetCategory
import com.example.model.ImageFormat
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiSourceDiscoveryTest {

    @Test
    fun registryContainsAllSixteenPlatformsAndSupportsExtensibility() {
        val registry = ProviderAdapterRegistry(
            listOf(
                WikimediaCommonsAdapter(),
                UnsplashAdapter(),
                PexelsAdapter(),
                PixabayAdapter(),
                OpenverseAdapter(),
                FlickrAdapter(),
                PinterestAdapter(),
                DeviantArtAdapter(),
                RedditAdapter(),
                ImgurAdapter(),
                GiphyAdapter(),
                TenorAdapter(),
                OpenMojiAdapter(),
                TheSportsDbAdapter(),
                JikanAnimeAdapter(),
                InternetArchiveAdapter()
            )
        )
        assertEquals(16, registry.getAll().size)

        val customAdapter = object : ImageProviderAdapter {
            override val sourceId = "custom_test"
            override val defaultConfig = ImageSourceConfigEntity(
                id = "custom_test",
                displayName = "Custom Source",
                endpointUrl = "https://example.com",
                requiresApiKey = false,
                apiKeyLabel = "None",
                authModeDescription = "Test",
                isEnabled = true
            )
            override suspend fun search(context: ProviderQueryContext) = ProviderSearchOutcome()
            override suspend fun testConnection(
                httpClient: OkHttpClient,
                config: ImageSourceConfigEntity,
                apiKey: String
            ) = ProviderConnectionStatus(true, 200, 10L, "OK")
        }
        registry.register(customAdapter)
        assertEquals(17, registry.getAll().size)
        assertNotNull(registry.getById("custom_test"))
    }

    @Test
    fun pinterestAndKeyedAdaptersReportMissingKeyHonestyWithoutCrashing() = runTest {
        val pinterest = PinterestAdapter()
        val client = OkHttpClient()
        val ctx = ProviderQueryContext(
            query = "cyberpunk",
            topicFilter = DiscoveryTopicFilter.GAMING,
            formatFilter = null,
            transparentOnly = false,
            page = 1,
            pageSize = 10,
            config = pinterest.defaultConfig,
            apiKey = "",
            httpClient = client
        )
        val outcome = pinterest.search(ctx)
        assertTrue(outcome.items.isEmpty())
        assertTrue(outcome.shouldAutoDisable)
        assertNotNull(outcome.errorMessage)
    }

    @Test
    fun topicFiltersCoverAllRequiredCategoriesAndResolutionTiers() {
        val requiredLabels = setOf(
            "Anime", "Football", "Minimalist", "Dark Fantasy",
            "Gaming", "Nature", "Characters", "Logos", "Backgrounds"
        )
        val actualLabels = DiscoveryTopicFilter.entries.map { it.label }.toSet()
        assertTrue(actualLabels.containsAll(requiredLabels))

        val item4k = RemoteAssetItem(
            id = "1", title = "4K", sourceId = "s", sourceName = "Test",
            previewUrl = "", downloadUrl = "", format = ImageFormat.PNG,
            likelyTransparent = true, width = 2160, height = 3240,
            suggestedCategory = AssetCategory.DARK_FANTASY
        )
        assertEquals("4K", item4k.resolutionTier)
    }
}
