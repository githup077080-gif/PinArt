package com.example.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CompositionLayoutStyle
import com.example.model.ExportPreset
import com.example.model.ImageFormat
import com.example.model.PieEngineSettings
import com.example.ui.theme.PinArtThemePreset
import com.example.ui.theme.ThemeModeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pinArtDataStore: DataStore<Preferences> by preferencesDataStore(name = "pinart_settings")

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    GERMAN("de", "Deutsch"),
    ARABIC("ar", "العربية"),
    PERSIAN("fa", "فارسی");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class PinArtAppSettings(
    val themePreset: PinArtThemePreset = PinArtThemePreset.ELECTRIC_DARK,
    val themeMode: ThemeModeOption = ThemeModeOption.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val wifiOnlyDownloads: Boolean = false,
    val autoCategorizeDownloads: Boolean = true,
    val detectDuplicates: Boolean = true,
    val defaultExportQuality: Int = 92,
    val defaultExportFormat: ImageFormat = ImageFormat.PNG,
    val defaultTransparentExport: Boolean = false,
    val defaultCanvasPreset: ExportPreset = ExportPreset.PINTEREST_HD,
    val defaultCanvasWidth: Int = 1000,
    val defaultCanvasHeight: Int = 1500,
    val pieSettings: PieEngineSettings = PieEngineSettings(),
    val networkTimeoutSeconds: Int = 20,
    val discoveryPageSize: Int = 20,
    val offlineMode: Boolean = false,
    val externalAiEnabled: Boolean = true
)

class SettingsDataStore(context: Context) {

    private val dataStore = context.applicationContext.pinArtDataStore

    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val AUTO_CATEGORIZE = booleanPreferencesKey("auto_categorize")
        val DETECT_DUPLICATES = booleanPreferencesKey("detect_duplicates")
        val EXPORT_QUALITY = intPreferencesKey("export_quality")
        val EXPORT_FORMAT = stringPreferencesKey("export_format")
        val TRANSPARENT_EXPORT = booleanPreferencesKey("transparent_export")
        val CANVAS_PRESET = stringPreferencesKey("canvas_preset")
        val CANVAS_WIDTH = intPreferencesKey("canvas_width")
        val CANVAS_HEIGHT = intPreferencesKey("canvas_height")
        val PIE_LAYOUT_STYLE = stringPreferencesKey("pie_layout_style")
        val PIE_AUTO_LIGHTING = booleanPreferencesKey("pie_auto_lighting")
        val PIE_STRICT_TRANSPARENCY = booleanPreferencesKey("pie_strict_transparency")
        val PIE_MAX_MEMORY_MB = intPreferencesKey("pie_max_memory_mb")
        val PIE_PREFER_EXTERNAL_AI = booleanPreferencesKey("pie_prefer_external_ai")
        val NETWORK_TIMEOUT = intPreferencesKey("network_timeout")
        val PAGE_SIZE = intPreferencesKey("page_size")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val EXTERNAL_AI_ENABLED = booleanPreferencesKey("external_ai_enabled")
        val AUTOSAVE_DRAFT_JSON = stringPreferencesKey("autosave_draft_json")
    }

    val settingsFlow: Flow<PinArtAppSettings> = dataStore.data.map { prefs ->
        mapPrefsToSettings(prefs)
    }

    val autoSavedDraftFlow: Flow<String> = dataStore.data.map { prefs ->
        prefs[Keys.AUTOSAVE_DRAFT_JSON].orEmpty()
    }

    suspend fun saveAutoSaveDraft(documentJson: String) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTOSAVE_DRAFT_JSON] = documentJson
        }
    }

    suspend fun updateSettings(transform: (PinArtAppSettings) -> PinArtAppSettings) {
        dataStore.edit { prefs ->
            val current = mapPrefsToSettings(prefs)
            val updated = transform(current)
            prefs[Keys.THEME_PRESET] = updated.themePreset.id
            prefs[Keys.THEME_MODE] = updated.themeMode.id
            prefs[Keys.LANGUAGE] = updated.language.code
            prefs[Keys.WIFI_ONLY] = updated.wifiOnlyDownloads
            prefs[Keys.AUTO_CATEGORIZE] = updated.autoCategorizeDownloads
            prefs[Keys.DETECT_DUPLICATES] = updated.detectDuplicates
            prefs[Keys.EXPORT_QUALITY] = updated.defaultExportQuality.coerceIn(10, 100)
            prefs[Keys.EXPORT_FORMAT] = updated.defaultExportFormat.extension
            prefs[Keys.TRANSPARENT_EXPORT] = updated.defaultTransparentExport
            prefs[Keys.CANVAS_PRESET] = updated.defaultCanvasPreset.id
            prefs[Keys.CANVAS_WIDTH] = updated.defaultCanvasWidth.coerceIn(256, 4096)
            prefs[Keys.CANVAS_HEIGHT] = updated.defaultCanvasHeight.coerceIn(256, 4096)
            prefs[Keys.PIE_LAYOUT_STYLE] = updated.pieSettings.preferredLayoutStyle.id
            prefs[Keys.PIE_AUTO_LIGHTING] = updated.pieSettings.autoLightingEffects
            prefs[Keys.PIE_STRICT_TRANSPARENCY] = updated.pieSettings.strictTransparencyCheck
            prefs[Keys.PIE_MAX_MEMORY_MB] = updated.pieSettings.maxBitmapMemoryMb
            prefs[Keys.PIE_PREFER_EXTERNAL_AI] = updated.pieSettings.preferExternalAiWhenEnabled
            prefs[Keys.NETWORK_TIMEOUT] = updated.networkTimeoutSeconds.coerceIn(5, 120)
            prefs[Keys.PAGE_SIZE] = updated.discoveryPageSize.coerceIn(10, 50)
            prefs[Keys.OFFLINE_MODE] = updated.offlineMode
            prefs[Keys.EXTERNAL_AI_ENABLED] = updated.externalAiEnabled
        }
    }

    suspend fun resetAll() {
        dataStore.edit { it.clear() }
    }

    private fun mapPrefsToSettings(prefs: Preferences): PinArtAppSettings = PinArtAppSettings(
        themePreset = PinArtThemePreset.fromId(prefs[Keys.THEME_PRESET] ?: "electric_dark"),
        themeMode = ThemeModeOption.fromId(prefs[Keys.THEME_MODE] ?: "dark"),
        language = AppLanguage.fromCode(prefs[Keys.LANGUAGE] ?: "en"),
        wifiOnlyDownloads = prefs[Keys.WIFI_ONLY] ?: false,
        autoCategorizeDownloads = prefs[Keys.AUTO_CATEGORIZE] ?: true,
        detectDuplicates = prefs[Keys.DETECT_DUPLICATES] ?: true,
        defaultExportQuality = prefs[Keys.EXPORT_QUALITY] ?: 92,
        defaultExportFormat = ImageFormat.fromExtension(prefs[Keys.EXPORT_FORMAT] ?: "png"),
        defaultTransparentExport = prefs[Keys.TRANSPARENT_EXPORT] ?: false,
        defaultCanvasPreset = ExportPreset.fromId(prefs[Keys.CANVAS_PRESET] ?: "pin_hd"),
        defaultCanvasWidth = prefs[Keys.CANVAS_WIDTH] ?: 1000,
        defaultCanvasHeight = prefs[Keys.CANVAS_HEIGHT] ?: 1500,
        pieSettings = PieEngineSettings(
            preferredLayoutStyle = CompositionLayoutStyle.fromId(
                prefs[Keys.PIE_LAYOUT_STYLE] ?: "hero_centered"
            ),
            autoLightingEffects = prefs[Keys.PIE_AUTO_LIGHTING] ?: true,
            strictTransparencyCheck = prefs[Keys.PIE_STRICT_TRANSPARENCY] ?: true,
            maxBitmapMemoryMb = prefs[Keys.PIE_MAX_MEMORY_MB] ?: 64,
            autoCategorizeDownloads = prefs[Keys.AUTO_CATEGORIZE] ?: true,
            preferExternalAiWhenEnabled = prefs[Keys.PIE_PREFER_EXTERNAL_AI] ?: false
        ),
        networkTimeoutSeconds = prefs[Keys.NETWORK_TIMEOUT] ?: 20,
        discoveryPageSize = prefs[Keys.PAGE_SIZE] ?: 20,
        offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
        externalAiEnabled = prefs[Keys.EXTERNAL_AI_ENABLED] ?: true
    )
}
