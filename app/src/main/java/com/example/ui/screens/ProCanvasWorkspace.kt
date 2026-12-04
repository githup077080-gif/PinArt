package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.BackgroundType
import com.example.model.CanvasTexturePreset
import com.example.model.DesignDocument
import com.example.model.DesignLayer
import com.example.model.LayerBlendMode
import com.example.model.LightingEffectType
import com.example.processing.ImageProcessingEngine
import com.example.processing.ProBitmapFilters
import com.example.ui.theme.StudioFontOption
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Professional interactive multi-layer Canvas viewport supporting:
 * - Viewport Zoom & Pan mode + 1-tap Reset View
 * - Smart Alignment Guides (center X/Y, rule-of-thirds, sibling snapping)
 * - Multi-select highlight + synchronized drag
 * - Full OOM-safe LRU bitmap preview for Pro filters, textures, BlendModes, 3D perspective & Before/After compare
 */
@Composable
fun ProCanvasWorkspace(
    document: DesignDocument,
    selectedLayerId: String?,
    selectedLayerIds: Set<String>,
    snapGuidesEnabled: Boolean,
    showBeforeComparison: Boolean,
    viewportPanMode: Boolean,
    processingEngine: ImageProcessingEngine,
    onSelectLayer: (String?) -> Unit,
    onSnapshotUndo: () -> Unit,
    onUpdateLayerLive: (String, (DesignLayer) -> DesignLayer) -> Unit,
    onMoveSelectedLive: (Float, Float) -> Unit,
    onToggleViewportPanMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var viewportZoom by remember { mutableFloatStateOf(1f) }
    var viewportPanX by remember { mutableFloatStateOf(0f) }
    var viewportPanY by remember { mutableFloatStateOf(0f) }

    var activeGuideX by remember { mutableStateOf<Float?>(null) }
    var activeGuideY by remember { mutableStateOf<Float?>(null) }

    val ratio = document.canvasWidth.toFloat() / max(1, document.canvasHeight).toFloat()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060509))
            .then(
                if (viewportPanMode) {
                    Modifier.pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            viewportZoom = (viewportZoom * zoom).coerceIn(0.6f, 3.5f)
                            viewportPanX = (viewportPanX + pan.x).coerceIn(-600f, 600f)
                            viewportPanY = (viewportPanY + pan.y).coerceIn(-800f, 800f)
                        }
                    }
                } else {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures {
                            activeGuideX = null
                            activeGuideY = null
                        }
                    }
                }
            )
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(ratio.coerceIn(0.4f, 2.2f))
                .graphicsLayer(
                    scaleX = viewportZoom,
                    scaleY = viewportZoom,
                    translationX = viewportPanX,
                    translationY = viewportPanY
                )
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = 1.2.dp,
                    color = if (showBeforeComparison) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(10.dp)
                )
        ) {
            val canvasWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
            val canvasHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

            // 1. Background
            when (document.background.type) {
                BackgroundType.TRANSPARENT -> CheckerboardBackground(Modifier.fillMaxSize())
                BackgroundType.SOLID -> Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(document.background.primaryColorHex))
                )
                BackgroundType.GRADIENT -> Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(document.background.primaryColorHex),
                                    Color(document.background.secondaryColorHex)
                                )
                            )
                        )
                )
                BackgroundType.TEXTURE -> {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(document.background.primaryColorHex),
                                        Color(document.background.secondaryColorHex)
                                    )
                                )
                            )
                    )
                    TextureOverlayCanvas(
                        preset = document.background.texturePreset,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                BackgroundType.IMAGE -> {
                    val path = document.background.imagePath
                    if (path != null) {
                        AsyncImage(
                            model = File(path),
                            contentDescription = "Canvas Background",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(Color(document.background.primaryColorHex)))
                    }
                }
            }

            // 2. Render Layers
            document.layers.forEach { layer ->
                if (!layer.isVisible) return@forEach
                val isSelected = layer.id == selectedLayerId || layer.id in selectedLayerIds

                when (layer) {
                    is DesignLayer.EffectLayer -> {
                        val baseColor = Color(layer.colorHex).copy(alpha = (layer.opacity * layer.intensity).coerceIn(0f, 1f))
                        val blend = ProBitmapFilters.toComposeBlendMode(layer.blendMode)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            when (layer.effectType) {
                                LightingEffectType.RADIAL_GLOW -> drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(baseColor, Color.Transparent),
                                        center = Offset(size.width * layer.xFraction, size.height * layer.yFraction),
                                        radius = max(size.width, size.height) * 0.55f * layer.scale
                                    ),
                                    blendMode = blend
                                )
                                LightingEffectType.TOP_SPOTLIGHT -> drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(baseColor, Color.Transparent),
                                        center = Offset(size.width * 0.5f, 0f),
                                        radius = size.height * 0.85f
                                    ),
                                    blendMode = blend
                                )
                                LightingEffectType.VIGNETTE -> drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color.Transparent, baseColor),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = max(size.width, size.height) * 0.78f
                                    )
                                )
                                LightingEffectType.DUO_RIM -> drawRect(
                                    brush = Brush.linearGradient(listOf(baseColor, Color.Transparent, baseColor)),
                                    blendMode = blend
                                )
                                LightingEffectType.FRAME_BORDER -> {
                                    val inset = minOf(size.width, size.height) * 0.045f
                                    drawRect(
                                        color = baseColor,
                                        topLeft = Offset(inset, inset),
                                        size = Size(size.width - inset * 2, size.height - inset * 2),
                                        style = Stroke(width = 4.dp.toPx())
                                    )
                                }
                            }
                        }
                    }

                    is DesignLayer.ImageLayer -> {
                        val boxWidthDp = maxWidth * layer.widthFraction
                        val effectiveLayer = if (showBeforeComparison) {
                            layer.copy(
                                filePath = layer.originalFilePath ?: layer.filePath,
                                adjustments = com.example.model.ColorAdjustments(),
                                styleEffects = com.example.model.LayerStyleEffects()
                            )
                        } else layer

                        val usePixelCache = effectiveLayer.adjustments.requiresPixelPipeline ||
                            effectiveLayer.styleEffects.hasRasterStyle ||
                            !effectiveLayer.cropRect.isFull

                        val renderedPreviewBitmap by produceState<Bitmap?>(
                            initialValue = null,
                            key1 = effectiveLayer.filePath,
                            key2 = effectiveLayer.adjustments,
                            key3 = Pair(effectiveLayer.styleEffects, effectiveLayer.cropRect)
                        ) {
                            value = if (usePixelCache) {
                                processingEngine.getOrRenderLayerPreviewBitmap(effectiveLayer, maxPreviewDim = 720)
                            } else null
                        }

                        val matrix = remember(effectiveLayer.adjustments) {
                            ColorMatrix(processingEngine.buildComposeColorMatrixValues(effectiveLayer.adjustments))
                        }

                        Box(
                            modifier = Modifier
                                .offset {
                                    val cx = (canvasWidthPx * layer.xFraction).roundToInt()
                                    val cy = (canvasHeightPx * layer.yFraction).roundToInt()
                                    val halfW = (boxWidthDp.toPx() / 2f).roundToInt()
                                    IntOffset(cx - halfW, cy - halfW)
                                }
                                .size(boxWidthDp)
                                .graphicsLayer(
                                    scaleX = layer.scale,
                                    scaleY = layer.scale,
                                    rotationZ = layer.rotationDeg,
                                    rotationX = if (showBeforeComparison) 0f else layer.styleEffects.perspectiveX,
                                    rotationY = if (showBeforeComparison) 0f else layer.styleEffects.perspectiveY,
                                    alpha = layer.opacity
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            1.8.dp,
                                            if (layer.id in selectedLayerIds && selectedLayerIds.size > 1) Color(0xFF22D3EE)
                                            else MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(6.dp)
                                        )
                                    } else Modifier
                                )
                                .then(
                                    if (!viewportPanMode) {
                                        Modifier.pointerInput(layer.id, layer.isLocked, snapGuidesEnabled, selectedLayerIds) {
                                            detectTransformGestures { _, pan, zoom, rotation ->
                                                onSelectLayer(layer.id)
                                                if (layer.isLocked) return@detectTransformGestures

                                                val dx = pan.x / max(1f, canvasWidthPx)
                                                val dy = pan.y / max(1f, canvasHeightPx)

                                                if (selectedLayerIds.size > 1 && layer.id in selectedLayerIds && zoom == 1f && rotation == 0f) {
                                                    onMoveSelectedLive(dx, dy)
                                                } else {
                                                    onUpdateLayerLive(layer.id) { curr ->
                                                        val img = curr as DesignLayer.ImageLayer
                                                        var nextX = (img.xFraction + dx).coerceIn(0f, 1f)
                                                        var nextY = (img.yFraction + dy).coerceIn(0f, 1f)
                                                        if (snapGuidesEnabled && zoom == 1f) {
                                                            val snappedX = findSnapCoord(nextX, document.layers, layer.id, isX = true)
                                                            val snappedY = findSnapCoord(nextY, document.layers, layer.id, isX = false)
                                                            activeGuideX = snappedX
                                                            activeGuideY = snappedY
                                                            if (snappedX != null) nextX = snappedX
                                                            if (snappedY != null) nextY = snappedY
                                                        } else {
                                                            activeGuideX = null
                                                            activeGuideY = null
                                                        }
                                                        img.copy(
                                                            xFraction = nextX,
                                                            yFraction = nextY,
                                                            scale = (img.scale * zoom).coerceIn(0.2f, 4f),
                                                            rotationDeg = img.rotationDeg + rotation
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else Modifier
                                )
                        ) {
                            val bmp = renderedPreviewBitmap
                            if (bmp != null && !bmp.isRecycled) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = layer.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                AsyncImage(
                                    model = File(effectiveLayer.filePath),
                                    contentDescription = layer.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit,
                                    colorFilter = if (showBeforeComparison) null else ColorFilter.colorMatrix(matrix)
                                )
                            }
                        }
                    }

                    is DesignLayer.TextLayer -> {
                        val fontOption = StudioFontOption.fromId(layer.fontId)
                        val scaleRef = canvasWidthPx / with(LocalDensity.current) { 400.dp.toPx() }
                        val computedSp = (layer.fontSizeSp * scaleRef).coerceIn(10f, 72f)
                        val baseStyle = TextStyle(
                            fontFamily = fontOption.family,
                            fontSize = computedSp.sp,
                            letterSpacing = layer.letterSpacing.sp,
                            textAlign = TextAlign.Center,
                            shadow = if (layer.shadowEnabled && !showBeforeComparison) {
                                Shadow(
                                    color = Color(layer.shadowColorHex),
                                    offset = Offset(0f, 4f),
                                    blurRadius = layer.shadowRadius
                                )
                            } else null
                        )

                        Box(
                            modifier = Modifier
                                .offset {
                                    val cx = (canvasWidthPx * layer.xFraction).roundToInt()
                                    val cy = (canvasHeightPx * layer.yFraction).roundToInt()
                                    IntOffset(cx - (canvasWidthPx * 0.4f).roundToInt(), cy - 40)
                                }
                                .width(maxWidth * 0.8f)
                                .graphicsLayer(
                                    scaleX = layer.scale,
                                    scaleY = layer.scale,
                                    rotationZ = layer.rotationDeg,
                                    alpha = layer.opacity
                                )
                                .then(
                                    if (isSelected) Modifier.border(1.4.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                                    else Modifier
                                )
                                .then(
                                    if (!viewportPanMode) {
                                        Modifier.pointerInput(layer.id, layer.isLocked, snapGuidesEnabled) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    onSelectLayer(layer.id)
                                                    onSnapshotUndo()
                                                },
                                                onDragEnd = {
                                                    activeGuideX = null
                                                    activeGuideY = null
                                                }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                if (layer.isLocked) return@detectDragGestures
                                                onUpdateLayerLive(layer.id) { curr ->
                                                    val txt = curr as DesignLayer.TextLayer
                                                    var nextX = (txt.xFraction + dragAmount.x / max(1f, canvasWidthPx)).coerceIn(0f, 1f)
                                                    var nextY = (txt.yFraction + dragAmount.y / max(1f, canvasHeightPx)).coerceIn(0f, 1f)
                                                    if (snapGuidesEnabled) {
                                                        val snappedX = findSnapCoord(nextX, document.layers, layer.id, isX = true)
                                                        val snappedY = findSnapCoord(nextY, document.layers, layer.id, isX = false)
                                                        activeGuideX = snappedX
                                                        activeGuideY = snappedY
                                                        if (snappedX != null) nextX = snappedX
                                                        if (snappedY != null) nextY = snappedY
                                                    }
                                                    txt.copy(xFraction = nextX, yFraction = nextY)
                                                }
                                            }
                                        }
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (layer.outlineEnabled && !showBeforeComparison) {
                                Text(
                                    text = layer.text,
                                    style = baseStyle.copy(
                                        color = Color(layer.outlineColorHex),
                                        drawStyle = Stroke(width = layer.outlineWidth * 2f)
                                    )
                                )
                            }
                            Text(
                                text = layer.text,
                                style = if (layer.useGradient && !showBeforeComparison) {
                                    baseStyle.copy(
                                        brush = Brush.horizontalGradient(
                                            listOf(Color(layer.colorHex), Color(layer.gradientEndColorHex))
                                        )
                                    )
                                } else {
                                    baseStyle.copy(color = Color(layer.colorHex))
                                }
                            )
                        }
                    }
                }
            }

            // 3. Real-Time Smart Guides Overlay
            if (snapGuidesEnabled && (activeGuideX != null || activeGuideY != null)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    activeGuideX?.let { gx ->
                        drawLine(
                            color = Color(0xFF22D3EE),
                            start = Offset(size.width * gx, 0f),
                            end = Offset(size.width * gx, size.height),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = dash
                        )
                    }
                    activeGuideY?.let { gy ->
                        drawLine(
                            color = Color(0xFFC084FC),
                            start = Offset(0f, size.height * gy),
                            end = Offset(size.width, size.height * gy),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = dash
                        )
                    }
                }
            }
        }

        // Top-left Before/After Indicator Pill
        if (showBeforeComparison) {
            Surface(
                color = Color(0xDDF59E0B),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
            ) {
                Text(
                    "BEFORE (ORIGINAL)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Bottom-right Zoom & View Controls Pill
        Surface(
            color = Color(0xCC13101C),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 6.dp)
            ) {
                TextButton(onClick = onToggleViewportPanMode) {
                    Text(
                        if (viewportPanMode) "Pan: ON (${(viewportZoom * 100).roundToInt()}%)"
                        else "View ${(viewportZoom * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (viewportPanMode) Color(0xFF22D3EE) else MaterialTheme.colorScheme.primary
                    )
                }
                if (viewportZoom != 1f || viewportPanX != 0f || viewportPanY != 0f) {
                    TextButton(onClick = {
                        viewportZoom = 1f
                        viewportPanX = 0f
                        viewportPanY = 0f
                    }) {
                        Text("Reset", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun TextureOverlayCanvas(preset: CanvasTexturePreset, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val color = Color(0x33C084FC)
        when (preset) {
            CanvasTexturePreset.NONE -> Unit
            CanvasTexturePreset.CYBER_GRID -> {
                val step = max(18.dp.toPx(), minOf(size.width, size.height) / 14f)
                var x = 0f
                while (x < size.width) {
                    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    y += step
                }
            }
            CanvasTexturePreset.HALFTONE_DOTS -> {
                val step = max(14.dp.toPx(), minOf(size.width, size.height) / 20f)
                val r = step * 0.14f
                var y = step / 2f
                while (y < size.height) {
                    var x = step / 2f
                    while (x < size.width) {
                        drawCircle(color, radius = r, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            CanvasTexturePreset.DIAGONAL_MESH -> {
                val step = max(16.dp.toPx(), minOf(size.width, size.height) / 18f)
                var i = -size.height
                while (i < size.width + size.height) {
                    drawLine(color, Offset(i, 0f), Offset(i + size.height, size.height), strokeWidth = 1.dp.toPx())
                    i += step
                }
            }
            CanvasTexturePreset.DARK_NOISE, CanvasTexturePreset.STARFIELD_DUST -> {
                val count = if (preset == CanvasTexturePreset.STARFIELD_DUST) 120 else 280
                var seed = 421337L
                for (n in 0 until count) {
                    seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
                    val px = (seed % 1000) / 1000f * size.width
                    seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
                    val py = (seed % 1000) / 1000f * size.height
                    drawCircle(
                        color = color.copy(alpha = if (preset == CanvasTexturePreset.STARFIELD_DUST) 0.45f else 0.18f),
                        radius = if (preset == CanvasTexturePreset.STARFIELD_DUST) 1.8.dp.toPx() else 0.9.dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

private fun findSnapCoord(
    candidate: Float,
    allLayers: List<DesignLayer>,
    selfId: String,
    isX: Boolean
): Float? {
    val threshold = 0.016f
    val targets = mutableListOf(0.5f, 0.333f, 0.667f)
    allLayers.forEach { layer ->
        if (layer.id != selfId && layer.isVisible && layer !is DesignLayer.EffectLayer) {
            targets += if (isX) layer.xFraction else layer.yFraction
        }
    }
    return targets.firstOrNull { abs(candidate - it) <= threshold }
}
