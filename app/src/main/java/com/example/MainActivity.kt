package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.LocalizedLabels
import com.example.ui.localizedLabels
import com.example.ui.screens.AssetsScreen
import com.example.ui.screens.CreateStudioScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioActions
import com.example.ui.theme.PinArtTheme
import com.example.ui.viewmodel.AssetsViewModel
import com.example.ui.viewmodel.ExploreViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.StudioViewModel

enum class PinArtDestination(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val labelSelector: (LocalizedLabels) -> String
) {
    HOME("home", Icons.Filled.Home, Icons.Outlined.Home, { it.navHome }),
    EXPLORE("explore", Icons.Filled.Explore, Icons.Outlined.Explore, { it.navExplore }),
    ASSETS("assets", Icons.Filled.Collections, Icons.Outlined.Collections, { it.navAssets }),
    CREATE("create", Icons.Filled.Brush, Icons.Outlined.Brush, { it.navCreate }),
    GALLERY("gallery", Icons.Filled.PhotoLibrary, Icons.Outlined.PhotoLibrary, { it.navGallery }),
    SETTINGS("settings", Icons.Filled.Settings, Icons.Outlined.Settings, { it.navSettings })
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PinArtAppRoot()
        }
    }
}

@Composable
fun PinArtAppRoot(
    mainViewModel: MainViewModel = viewModel(),
    exploreViewModel: ExploreViewModel = viewModel(),
    assetsViewModel: AssetsViewModel = viewModel(),
    studioViewModel: StudioViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val recentProjects by mainViewModel.recentProjects.collectAsStateWithLifecycle()
    val allAssets by mainViewModel.allAssets.collectAsStateWithLifecycle()
    val exports by mainViewModel.exports.collectAsStateWithLifecycle()

    val exploreState by exploreViewModel.uiState.collectAsStateWithLifecycle()
    val exploreSources by exploreViewModel.sources.collectAsStateWithLifecycle()
    val exploreSourceLogs by exploreViewModel.sourceLogs.collectAsStateWithLifecycle()
    val downloadQueue by exploreViewModel.downloadQueue.collectAsStateWithLifecycle()

    val assetsState by assetsViewModel.uiState.collectAsStateWithLifecycle()
    val studioState by studioViewModel.uiState.collectAsStateWithLifecycle()
    val studioAssets by studioViewModel.libraryAssets.collectAsStateWithLifecycle()

    val providers by settingsViewModel.providers.collectAsStateWithLifecycle()
    val apiLogs by settingsViewModel.apiLogs.collectAsStateWithLifecycle()
    val apiUsage by settingsViewModel.apiUsageSummary.collectAsStateWithLifecycle()
    val imageSources by settingsViewModel.imageSources.collectAsStateWithLifecycle()
    val settingsSourceLogs by settingsViewModel.sourceLogs.collectAsStateWithLifecycle()
    val storageStats by settingsViewModel.storageStats.collectAsStateWithLifecycle()
    val testingProviderId by settingsViewModel.testingProviderId.collectAsStateWithLifecycle()
    val testingSourceId by settingsViewModel.testingSourceId.collectAsStateWithLifecycle()
    val settingsStatusMsg by settingsViewModel.statusMessage.collectAsStateWithLifecycle()

    val studioActions = remember(studioViewModel) {
        StudioActions(
            onRunPieCompose = studioViewModel::runPieAutoCompose,
            onStartSmartWorkflow = studioViewModel::startSmartWorkflowStep1,
            onToggleWorkflowAsset = studioViewModel::toggleSmartWorkflowAsset,
            onBuildWorkflowVariants = studioViewModel::generateSmartWorkflowVariants,
            onSelectWorkflowVariant = studioViewModel::applySmartWorkflowVariant,
            onLoadTemplate = studioViewModel::loadTemplate,
            onRollbackWorkflowStage = studioViewModel::rollbackWorkflowStage,
            onApplyPieVisualFix = studioViewModel::applyPieVisualFix,
            onRunExternalImageAi = studioViewModel::generateExternalAiImageLayer,
            onRunExternalAiEdit = studioViewModel::applyExternalAiEditOnSelectedLayer,
            onSelectLayer = studioViewModel::selectLayer,
            onToggleMultiSelect = studioViewModel::toggleMultiSelectMode,
            onToggleSnapGuides = studioViewModel::toggleSnapGuides,
            onToggleBeforeComparison = studioViewModel::toggleBeforeComparison,
            onAlignSelected = studioViewModel::alignSelectedLayers,
            onMoveMultiSelectedLive = studioViewModel::moveMultiSelectedLayersLive,
            onDeleteSelectedLayers = studioViewModel::deleteSelectedLayers,
            onDuplicateLayer = studioViewModel::duplicateLayer,
            onUpdateTitle = studioViewModel::updateTitle,
            onUpdateCanvasDimensions = studioViewModel::updateCanvasDimensions,
            onUpdateBackground = studioViewModel::updateBackground,
            onSetBackgroundFromAsset = studioViewModel::setBackgroundFromAsset,
            onSetBackgroundFromPhotoPicker = studioViewModel::setBackgroundFromPhotoPicker,
            onAddAssetLayer = studioViewModel::addAssetLayer,
            onImportPhotoPickerBatch = studioViewModel::importPhotoPickerBatch,
            onAddTextLayer = studioViewModel::addTextLayer,
            onAddEffectLayer = studioViewModel::addEffectLayer,
            onSnapshotUndo = studioViewModel::snapshotForUndoBeforeGesture,
            onUpdateLayerLive = studioViewModel::updateLayerLive,
            onUpdateLayerCommitted = studioViewModel::updateLayerCommitted,
            onMoveLayerOrder = studioViewModel::moveLayerOrder,
            onDeleteLayer = studioViewModel::deleteLayer,
            onRemoveBackground = studioViewModel::removeBackgroundOnSelectedLayer,
            onApplyBackgroundBrushStrokes = studioViewModel::applyBackgroundBrushStrokes,
            onRestoreOriginalLayer = studioViewModel::restoreOriginalLayerImage,
            onApplyCrop = studioViewModel::applyCropToSelectedLayer,
            onUpdateColorAdjustments = studioViewModel::updateSelectedColorAdjustments,
            onUpdateStyleEffects = studioViewModel::updateSelectedStyleEffects,
            onUpdateBlendMode = studioViewModel::updateSelectedBlendMode,
            onApplyFilterPreset = studioViewModel::applyFilterPreset,
            onRestoreDraft = studioViewModel::restoreAutoSavedDraft,
            onDismissDraft = studioViewModel::dismissRecoverableDraft,
            onUndo = studioViewModel::undo,
            onRedo = studioViewModel::redo,
            onSaveProject = studioViewModel::saveProject,
            onExport = studioViewModel::exportDesign,
            onClearBanner = studioViewModel::clearStatusBanner
        )
    }

    val labels = localizedLabels(settings.language)
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: PinArtDestination.HOME.route

    fun navigateTo(dest: PinArtDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    PinArtTheme(
        themePreset = settings.themePreset,
        themeMode = settings.themeMode
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            PinArtDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val label = dest.labelSelector(labels)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    alwaysShowLabel = true,
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            PinArtDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val label = dest.labelSelector(labels)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = PinArtDestination.HOME.route,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        composable(PinArtDestination.HOME.route) {
                            HomeScreen(
                                labels = labels,
                                recentProjects = recentProjects,
                                recentDownloads = allAssets,
                                onQuickPieCreate = { prompt ->
                                    studioViewModel.runPieAutoCompose(
                                        prompt = prompt,
                                        useExternalAi = settings.pieSettings.preferExternalAiWhenEnabled
                                    )
                                    navigateTo(PinArtDestination.CREATE)
                                },
                                onOpenStudioBlank = {
                                    studioViewModel.newBlankCanvas()
                                    navigateTo(PinArtDestination.CREATE)
                                },
                                onOpenProject = { project ->
                                    studioViewModel.loadProject(project.id)
                                    navigateTo(PinArtDestination.CREATE)
                                },
                                onDeleteProject = mainViewModel::deleteProject,
                                onOpenCategoryInExplore = { category ->
                                    exploreViewModel.selectCategory(category)
                                    navigateTo(PinArtDestination.EXPLORE)
                                },
                                onOpenAssetInStudio = { asset ->
                                    studioViewModel.addAssetLayer(asset)
                                    navigateTo(PinArtDestination.CREATE)
                                },
                                onNavigateExplore = { navigateTo(PinArtDestination.EXPLORE) }
                            )
                        }

                        composable(PinArtDestination.EXPLORE.route) {
                            ExploreScreen(
                                uiState = exploreState,
                                sources = exploreSources,
                                sourceLogs = exploreSourceLogs,
                                downloadQueue = downloadQueue,
                                getMaskedSourceKey = exploreViewModel::getMaskedSourceKey,
                                onQueryChange = exploreViewModel::updateQuery,
                                onSearchSubmit = { exploreViewModel.search(resetPage = true) },
                                onSelectTopic = exploreViewModel::selectTopic,
                                onSelectFormat = exploreViewModel::selectFormat,
                                onToggleTransparentOnly = exploreViewModel::toggleTransparentOnly,
                                onLoadMore = { exploreViewModel.search(resetPage = false) },
                                onPreviewItem = exploreViewModel::setPreviewItem,
                                onEnqueueImport = exploreViewModel::enqueueImport,
                                onRetryDownload = exploreViewModel::retryDownload,
                                onClearCompletedDownloads = exploreViewModel::clearCompletedDownloads,
                                onImportDirectUrl = exploreViewModel::importDirectUrl,
                                onToggleSourceEnabled = exploreViewModel::toggleSourceEnabled,
                                onUpdateSourceConfig = exploreViewModel::updateSourceConfig,
                                onTestSourceConnection = exploreViewModel::testSourceConnection,
                                onClearSourceLogs = exploreViewModel::clearSourceLogs,
                                onDismissMessage = exploreViewModel::clearStatusMessage
                            )
                        }

                        composable(PinArtDestination.ASSETS.route) {
                            AssetsScreen(
                                uiState = assetsState,
                                onSearchChange = assetsViewModel::setSearchQuery,
                                onSelectCategory = assetsViewModel::selectCategory,
                                onToggleFavoritesOnly = assetsViewModel::toggleFavoritesOnly,
                                onToggleTransparentOnly = assetsViewModel::toggleTransparentOnly,
                                onSelectCollection = assetsViewModel::selectCollection,
                                onCreateCollection = assetsViewModel::createCollection,
                                onAssignToCollection = assetsViewModel::assignAssetToCollection,
                                onToggleFavorite = assetsViewModel::toggleFavorite,
                                onDeleteAsset = assetsViewModel::deleteAsset,
                                onUseInStudio = { asset ->
                                    studioViewModel.addAssetLayer(asset)
                                    navigateTo(PinArtDestination.CREATE)
                                },
                                onImportImageUri = assetsViewModel::importLocalImage,
                                onDismissMessage = assetsViewModel::clearMessage
                            )
                        }

                        composable(PinArtDestination.CREATE.route) {
                            CreateStudioScreen(
                                uiState = studioState,
                                libraryAssets = studioAssets,
                                templates = studioViewModel.templates,
                                settings = settings,
                                actions = studioActions
                            )
                        }

                        composable(PinArtDestination.GALLERY.route) {
                            GalleryScreen(
                                exports = exports,
                                onDeleteExport = mainViewModel::deleteExport,
                                onOpenStudio = { navigateTo(PinArtDestination.CREATE) }
                            )
                        }

                        composable(PinArtDestination.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                storageStats = storageStats,
                                providers = providers,
                                apiLogs = apiLogs,
                                apiUsage = apiUsage,
                                imageSources = imageSources,
                                sourceLogs = settingsSourceLogs,
                                testingProviderId = testingProviderId,
                                testingSourceId = testingSourceId,
                                statusMessage = settingsStatusMsg,
                                getMaskedKey = settingsViewModel::getMaskedKey,
                                getMaskedSourceKey = settingsViewModel::getMaskedSourceKey,
                                onUpdateSettings = settingsViewModel::updateSettings,
                                onSaveProvider = settingsViewModel::saveProvider,
                                onToggleProviderEnabled = settingsViewModel::toggleProviderEnabled,
                                onSetActiveProvider = settingsViewModel::setActiveProvider,
                                onDeleteProvider = settingsViewModel::deleteProvider,
                                onTestProvider = settingsViewModel::testProviderConnection,
                                onToggleSourceEnabled = settingsViewModel::toggleImageSourceEnabled,
                                onSaveSourceConfig = settingsViewModel::saveImageSourceConfig,
                                onTestSourceConnection = settingsViewModel::testImageSourceConnection,
                                onClearSourceLogs = settingsViewModel::clearSourceLogs,
                                onClearCache = settingsViewModel::clearCache,
                                onClearApiLogs = settingsViewModel::clearApiLogs,
                                onClearStoredKeys = settingsViewModel::clearAllStoredKeys,
                                onResetSettings = settingsViewModel::resetSettingsToDefaults,
                                onDismissMessage = settingsViewModel::clearMessage
                            )
                        }
                    }
                }
            }
        }
    }
}
