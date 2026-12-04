package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.AssetEntity
import com.example.model.AssetCategory
import com.example.storage.StorageManager
import com.example.ui.viewmodel.AssetsUiState
import java.io.File

@Composable
fun AssetsScreen(
    uiState: AssetsUiState,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (AssetCategory?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleTransparentOnly: () -> Unit,
    onSelectCollection: (String?) -> Unit,
    onCreateCollection: (String) -> Unit,
    onAssignToCollection: (String, String) -> Unit,
    onToggleFavorite: (AssetEntity) -> Unit,
    onDeleteAsset: (AssetEntity) -> Unit,
    onUseInStudio: (AssetEntity) -> Unit,
    onImportImageUri: (android.net.Uri) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var newCollectionName by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onImportImageUri)
    }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Filter local library...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("assets_import_button")
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Import from device")
                    Spacer(Modifier.width(4.dp))
                    Text("Import")
                }
            }

            Spacer(Modifier.height(8.dp))

            // Quick filters + Collections
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.favoritesOnly,
                        onClick = onToggleFavoritesOnly,
                        label = { Text("Favorites") }
                    )
                }
                item {
                    FilterChip(
                        selected = uiState.transparentOnly,
                        onClick = onToggleTransparentOnly,
                        label = { Text("Transparent α") }
                    )
                }
                items(uiState.collections, key = { it.id }) { col ->
                    FilterChip(
                        selected = uiState.selectedCollectionId == col.id,
                        onClick = {
                            onSelectCollection(if (uiState.selectedCollectionId == col.id) null else col.id)
                        },
                        label = { Text(col.name) }
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showNewCollectionDialog = true },
                        label = { Text("+ Collection") },
                        leadingIcon = {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }
            }

            // Categories
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = uiState.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("All (${uiState.assets.size})") }
                    )
                }
                items(AssetCategory.entries) { cat ->
                    FilterChip(
                        selected = uiState.selectedCategory == cat,
                        onClick = { onSelectCategory(if (uiState.selectedCategory == cat) null else cat) },
                        label = { Text(cat.shortName) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (uiState.assets.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No matching assets in library. Download from Explore or import via Photo Picker.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(162.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.assets, key = { it.id }) { asset ->
                        var showColMenu by remember { mutableStateOf(false) }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUseInStudio(asset) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                ) {
                                    if (asset.isTransparent) {
                                        CheckerboardBackground(Modifier.fillMaxSize())
                                    }
                                    AsyncImage(
                                        model = File(asset.filePath),
                                        contentDescription = asset.title,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                    IconButton(
                                        onClick = { onToggleFavorite(asset) },
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Icon(
                                            imageVector = if (asset.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                            contentDescription = "Favorite",
                                            tint = if (asset.isFavorite) Color(0xFFF472B6) else Color.White
                                        )
                                    }
                                }

                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(
                                        text = asset.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${asset.width}×${asset.height} • ${StorageManager.formatBytes(asset.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(onClick = { onUseInStudio(asset) }) {
                                            Icon(
                                                Icons.Filled.Brush,
                                                contentDescription = "Add to Studio",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Box {
                                            IconButton(onClick = { showColMenu = true }) {
                                                Icon(Icons.Filled.FolderSpecial, contentDescription = "Add to collection")
                                            }
                                            DropdownMenu(
                                                expanded = showColMenu,
                                                onDismissRequest = { showColMenu = false }
                                            ) {
                                                if (uiState.collections.isEmpty()) {
                                                    DropdownMenuItem(
                                                        text = { Text("Create collection first") },
                                                        onClick = {
                                                            showColMenu = false
                                                            showNewCollectionDialog = true
                                                        }
                                                    )
                                                } else {
                                                    uiState.collections.forEach { col ->
                                                        DropdownMenuItem(
                                                            text = { Text(col.name) },
                                                            onClick = {
                                                                onAssignToCollection(col.id, asset.id)
                                                                showColMenu = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        IconButton(onClick = { onDeleteAsset(asset) }) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete asset",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewCollectionDialog) {
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text("New Asset Collection") },
            text = {
                OutlinedTextField(
                    value = newCollectionName,
                    onValueChange = { newCollectionName = it },
                    label = { Text("Collection Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateCollection(newCollectionName)
                    newCollectionName = ""
                    showNewCollectionDialog = false
                }) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollectionDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
