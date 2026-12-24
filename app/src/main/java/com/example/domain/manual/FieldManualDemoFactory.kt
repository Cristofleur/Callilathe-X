package com.example.domain.manual

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.domain.model.CompositionDocument
import com.example.domain.model.FormGeometrySpec
import com.example.domain.model.FormPhantomCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import java.io.ByteArrayOutputStream

/**
 * Generates strictly synthetic, disposable practice demo projects with zero personal artwork.
 * Each demo uses deterministic procedural bitmaps/shapes so owners can safely practice
 * album covers, transparent silhouette shadows, material fills, and 17th Proof editions.
 */
object FieldManualDemoFactory {
  const val DEMO_ID_PREFIX = "field_manual_demo_"

  fun isDemoProject(projectId: String): Boolean = projectId.startsWith(DEMO_ID_PREFIX)

  fun buildDemoStagePngBytes(width: Int = 512, height: Int = 512): ByteArray {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = RadialGradient(
        width * 0.5f,
        height * 0.36f,
        width * 0.65f,
        intArrayOf(0xFF4C2356.toInt(), 0xFF1F1627.toInt(), 0xFF100D14.toInt()),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP,
      )
    }
    c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 3f
      color = 0x88D8DC95.toInt()
    }
    c.drawCircle(width * 0.5f, height * 0.5f, width * 0.32f, ring)
    return toPng(bmp)
  }

  /**
   * Synthetic transparent emblem with fractional-alpha soft rim and a real interior circular hole
   * so Phantom shadows immediately prove alpha silhouette accuracy (never a fake rectangle).
   */
  fun buildTransparentEmblemPngBytes(size: Int = 512): ByteArray {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        0f, 0f, 0f, size.toFloat(),
        0xFFE7D7B5.toInt(),
        0xFF97845B.toInt(),
        Shader.TileMode.CLAMP,
      )
    }
    val arch = Path().apply {
      fillType = Path.FillType.EVEN_ODD
      // Outer pointed gothic arch
      moveTo(size * 0.5f, size * 0.08f)
      cubicTo(size * 0.80f, size * 0.24f, size * 0.82f, size * 0.62f, size * 0.78f, size * 0.88f)
      lineTo(size * 0.22f, size * 0.88f)
      cubicTo(size * 0.18f, size * 0.62f, size * 0.20f, size * 0.24f, size * 0.5f, size * 0.08f)
      close()
      // Interior circular hole (must stay transparent in both image and Phantom shadow!)
      addCircle(size * 0.5f, size * 0.44f, size * 0.13f, Path.Direction.CCW)
    }
    c.drawPath(arch, fill)
    // Soft translucent halo ears to prove fractional alpha handling
    val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = 6f
      color = 0x77F34DAD.toInt()
    }
    c.drawCircle(size * 0.5f, size * 0.44f, size * 0.17f, rim)
    return toPng(bmp)
  }

  /**
   * Synthetic woven velvet swatch for Demo 03 (no personal photographs).
   */
  fun buildSyntheticSwatchPngBytes(size: Int = 256): ByteArray {
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(0xFF2B122E.toInt())
    val threadA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0x66C00065.toInt()
      strokeWidth = 3f
    }
    val threadB = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = 0x55D8DC95.toInt()
      strokeWidth = 2f
    }
    var i = 0
    while (i < size) {
      c.drawLine(0f, i.toFloat(), size.toFloat(), i.toFloat(), threadA)
      c.drawLine(i.toFloat(), 0f, i.toFloat(), size.toFloat(), threadB)
      i += 12
    }
    return toPng(bmp)
  }

  fun createDemoDocument(
    demoId: String,
    stageSha256: String,
    emblemSha256: String,
    swatchSha256: String,
  ): CompositionDocument {
    return when (demoId) {
      "demo_album_cover" -> {
        val bg = ImageLayer(
          id = "${demoId}_stage",
          name = "Synthetic Stage",
          assetSha256 = stageSha256,
          sourceWidth = 512,
          sourceHeight = 512,
          centerX = 1500f,
          centerY = 1500f,
          baseWidth = 3000f,
          baseHeight = 3000f,
        )
        val arch = FormPhantomCodec.writeGeometry(
          ShapeLayer(
            id = "${demoId}_arch",
            name = "Demo Arch Frame",
            kind = ShapeKind.RECTANGLE,
            fillArgb = 0x00000000,
            centerX = 1500f,
            centerY = 1500f,
            width = 2100f,
            height = 2100f,
          ),
          FormGeometrySpec(presetId = "arch_gothic", cornerRadius = 0.14f),
        )
        val title = TextLayer(
          id = "${demoId}_title",
          name = "Main Title",
          text = "VELVET NOCTURNE",
          fontDisplayName = "Bodoni Moda",
          fontSizePx = 148f,
          colorArgb = 0xFFE7D7B5.toInt(),
          centerX = 1500f,
          centerY = 580f,
          boxWidth = 2400f,
        )
        CompositionDocument(
          id = "$DEMO_ID_PREFIX$demoId",
          title = "[DEMO 01] Album Cover",
          widthPx = 3000,
          heightPx = 3000,
          backgroundColorArgb = 0xFF100D14.toInt(),
          layers = listOf(bg, arch, title),
          selectedLayerId = title.id,
        )
      }
      "demo_cutout_shadow" -> {
        val emblem = ImageLayer(
          id = "${demoId}_cutout",
          name = "Synthetic Cutout Emblem",
          assetSha256 = emblemSha256,
          sourceWidth = 512,
          sourceHeight = 512,
          centerX = 1000f,
          centerY = 980f,
          baseWidth = 1120f,
          baseHeight = 1120f,
        )
        CompositionDocument(
          id = "$DEMO_ID_PREFIX$demoId",
          title = "[DEMO 02] Cutout Shadow",
          widthPx = 2000,
          heightPx = 2000,
          backgroundColorArgb = 0xFF3E3648.toInt(),
          layers = listOf(emblem),
          selectedLayerId = emblem.id,
        )
      }
      "demo_material_text" -> {
        val swatch = ImageLayer(
          id = "${demoId}_swatch",
          name = "Synthetic Woven Swatch",
          assetSha256 = swatchSha256,
          sourceWidth = 256,
          sourceHeight = 256,
          centerX = 1500f,
          centerY = 1700f,
          baseWidth = 1600f,
          baseHeight = 1000f,
        )
        val word = TextLayer(
          id = "${demoId}_word",
          name = "Material Word",
          text = "CALLILATHE",
          fontDisplayName = "Bodoni Moda",
          fontSizePx = 210f,
          colorArgb = 0xFFD8DC95.toInt(),
          centerX = 1500f,
          centerY = 760f,
          boxWidth = 2600f,
        )
        CompositionDocument(
          id = "$DEMO_ID_PREFIX$demoId",
          title = "[DEMO 03] Material Text",
          widthPx = 3000,
          heightPx = 2400,
          backgroundColorArgb = 0xFF141119.toInt(),
          layers = listOf(swatch, word),
          selectedLayerId = word.id,
        )
      }
      else -> {
        val bg = ImageLayer(
          id = "${demoId}_portrait",
          name = "Primary Portrait",
          assetSha256 = stageSha256,
          sourceWidth = 512,
          sourceHeight = 512,
          centerX = 1500f,
          centerY = 1500f,
          baseWidth = 2800f,
          baseHeight = 2800f,
        )
        val emblem = ImageLayer(
          id = "${demoId}_emblem",
          name = "Protected Emblem",
          assetSha256 = emblemSha256,
          sourceWidth = 512,
          sourceHeight = 512,
          centerX = 1500f,
          centerY = 1520f,
          baseWidth = 1200f,
          baseHeight = 1200f,
        )
        val title = TextLayer(
          id = "${demoId}_title",
          name = "Main Title",
          text = "STUDY IN SEVENTEEN",
          fontDisplayName = "Bodoni Moda",
          fontSizePx = 148f,
          colorArgb = 0xFFE7D7B5.toInt(),
          centerX = 1500f,
          centerY = 500f,
          boxWidth = 2500f,
        )
        val sig = TextLayer(
          id = "${demoId}_signature",
          name = "Artist Signature",
          text = "DEMO EDITION",
          fontDisplayName = "DM Sans",
          fontSizePx = 48f,
          colorArgb = 0xFFC8A477.toInt(),
          centerX = 1500f,
          centerY = 2760f,
          boxWidth = 1200f,
        )
        CompositionDocument(
          id = "$DEMO_ID_PREFIX$demoId",
          title = "[DEMO 04] Release Collection",
          widthPx = 3000,
          heightPx = 3000,
          backgroundColorArgb = 0xFF100D14.toInt(),
          layers = listOf(bg, emblem, title, sig),
          selectedLayerId = title.id,
        )
      }
    }
  }

  private fun toPng(bmp: Bitmap): ByteArray {
    return try {
      ByteArrayOutputStream().use { out ->
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.toByteArray()
      }
    } finally {
      if (!bmp.isRecycled) bmp.recycle()
    }
  }
}
