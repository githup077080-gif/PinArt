package com.example.discovery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.data.db.AssetDao
import com.example.data.db.AssetEntity
import com.example.model.AssetCategory
import com.example.pie.AssetIntelligence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates genuine transparent PNG decals, geometric studio shapes, crests, and lighting stickers
 * locally on-device on first launch so PIE & Design Studio always have offline transparent PNG assets.
 */
class LocalAssetGenerator(
    private val context: Context,
    private val assetDao: AssetDao,
    private val assetIntelligence: AssetIntelligence
) {
    suspend fun ensureStarterAssetsSeeded() = withContext(Dispatchers.IO) {
        val existing = assetDao.getAllOnce()
        if (existing.isNotEmpty()) return@withContext

        val assetsDir = File(context.filesDir, "assets").apply { mkdirs() }
        val specs = listOf(
            StarterSpec("starter_prism_crest", "Neon Prism Crest", AssetCategory.FOOTBALL_CLUBS_BADGES, true),
            StarterSpec("starter_cyber_ring", "Cyber Halo Ring", AssetCategory.DECORATIVE_EFFECTS, true),
            StarterSpec("starter_minimal_arch", "Minimalist Violet Arch", AssetCategory.MINIMALIST_GRAPHICS, true),
            StarterSpec("starter_fantasy_sigil", "Arcane Crystal Sigil", AssetCategory.DARK_FANTASY, true),
            StarterSpec("starter_gaming_reticle", "Esports Cyber Reticle", AssetCategory.GAMING, true),
            StarterSpec("starter_cinematic_flare", "Anamorphic Purple Flare", AssetCategory.CINEMATIC_ELEMENTS, true)
        )

        specs.forEachIndexed { idx, spec ->
            val file = File(assetsDir, "${spec.id}.png")
            val bmp = renderProceduralSticker(idx)
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()
            val sha = assetIntelligence.computeSha256(file)
            assetDao.upsert(
                AssetEntity(
                    id = spec.id,
                    title = spec.title,
                    categoryId = spec.category.id,
                    format = "png",
                    isTransparent = true,
                    isSticker = spec.isSticker,
                    tagsCsv = "${spec.category.shortName.lowercase()},transparent,sticker,studio",
                    filePath = file.absolutePath,
                    sourceUrl = "local://studio/${spec.id}",
                    width = 720,
                    height = 720,
                    fileSizeBytes = file.length(),
                    sha256 = sha,
                    isFavorite = idx < 2,
                    isLocalGenerated = true
                )
            )
        }
    }

    private fun renderProceduralSticker(variant: Int): Bitmap {
        val size = 720
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (variant) {
            0 -> {
                // Shield / Club Crest
                val shield = Path().apply {
                    moveTo(cx, 80f)
                    lineTo(590f, 170f)
                    quadTo(575f, 470f, cx, 640f)
                    quadTo(145f, 470f, 130f, 170f)
                    close()
                }
                paint.shader = LinearGradient(
                    130f, 80f, 590f, 640f,
                    intArrayOf(0xFF2E1065.toInt(), 0xFF7C3AED.toInt(), 0xFF1E1B4B.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawPath(shield, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 14f
                paint.color = 0xFFC084FC.toInt()
                canvas.drawPath(shield, paint)

                paint.style = Paint.Style.FILL
                paint.color = Color.WHITE
                val star = createStarPath(cx, cy - 10f, 110f, 48f, 5)
                canvas.drawPath(star, paint)
            }
            1 -> {
                // Cyber Halo Ring
                paint.shader = RadialGradient(
                    cx, cy, 310f,
                    intArrayOf(0x008B5CF6, 0xCC8B5CF6.toInt(), 0xFF22D3EE.toInt(), 0x00000000),
                    floatArrayOf(0.45f, 0.72f, 0.85f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, 310f, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 10f
                paint.color = 0xFFE9D5FF.toInt()
                canvas.drawCircle(cx, cy, 240f, paint)
            }
            2 -> {
                // Minimalist Violet Arch
                paint.shader = LinearGradient(
                    160f, 100f, 560f, 620f,
                    0xFFA855F7.toInt(), 0xFF22D3EE.toInt(), Shader.TileMode.CLAMP
                )
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 34f
                canvas.drawArc(150f, 120f, 570f, 620f, 180f, 180f, false, paint)
                paint.strokeWidth = 14f
                canvas.drawLine(150f, 370f, 150f, 600f, paint)
                canvas.drawLine(570f, 370f, 570f, 600f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, 250f, 44f, paint)
            }
            3 -> {
                // Arcane Crystal Sigil
                val diamond = Path().apply {
                    moveTo(cx, 70f)
                    lineTo(540f, cy)
                    lineTo(cx, 650f)
                    lineTo(180f, cy)
                    close()
                }
                paint.shader = LinearGradient(
                    180f, 70f, 540f, 650f,
                    0xFF6D28D9.toInt(), 0xFFF472B6.toInt(), Shader.TileMode.CLAMP
                )
                canvas.drawPath(diamond, paint)
                paint.shader = null
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 8f
                paint.color = 0xFFF5F3FF.toInt()
                canvas.drawPath(diamond, paint)
                canvas.drawCircle(cx, cy, 175f, paint)
            }
            4 -> {
                // Esports Reticle
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 14f
                paint.color = 0xFF22D3EE.toInt()
                canvas.drawCircle(cx, cy, 220f, paint)
                paint.color = 0xFFA855F7.toInt()
                canvas.drawCircle(cx, cy, 140f, paint)
                canvas.drawLine(cx, 70f, cx, 210f, paint)
                canvas.drawLine(cx, 510f, cx, 650f, paint)
                canvas.drawLine(70f, cy, 210f, cy, paint)
                canvas.drawLine(510f, cy, 650f, cy, paint)
            }
            else -> {
                // Anamorphic Flare
                paint.shader = RadialGradient(
                    cx, cy, 300f,
                    intArrayOf(0xFFFFFFFF.toInt(), 0xCCA855F7.toInt(), 0x008B5CF6),
                    floatArrayOf(0.05f, 0.35f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, 290f, paint)
                paint.shader = LinearGradient(
                    40f, cy, 680f, cy,
                    intArrayOf(0x008B5CF6, 0xFFE9D5FF.toInt(), 0x008B5CF6),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawRect(40f, cy - 12f, 680f, cy + 12f, paint)
            }
        }
        return bmp
    }

    private fun createStarPath(cx: Float, cy: Float, outerR: Float, innerR: Float, points: Int): Path {
        val path = Path()
        val step = Math.PI / points
        var angle = -Math.PI / 2
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            angle += step
        }
        path.close()
        return path
    }

    private data class StarterSpec(
        val id: String,
        val title: String,
        val category: AssetCategory,
        val isSticker: Boolean
    )
}
