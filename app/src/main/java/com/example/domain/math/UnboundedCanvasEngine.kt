package com.example.domain.math

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.example.domain.model.ArtboardRegion
import com.example.domain.model.CanvasBoundsConfig
import com.example.domain.model.CanvasMode
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.ImageLayer
import com.example.domain.model.LayerItem
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import com.example.domain.render.CompositionRenderer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class SnapResult(
  val snappedX: Float,
  val snappedY: Float,
  val hitVerticalGuide: Float? = null,
  val hitHorizontalGuide: Float? = null,
)

data class RulerTick(
  val positionPx: Float,
  val isMajor: Boolean,
  val label: String?,
)

/**
 * E04: The Unbounded Canvas engine.
 * Supports fixed, vertically expandable, horizontally expandable, and freeform canvases,
 * memory-safe allocation guards, artboards, snapping guides, rulers, and seamless carousel slicing.
 */
object UnboundedCanvasEngine {

  const val MAX_SAFE_EDGE_PX = 8192
  const val DEFAULT_MAX_RENDER_BYTES = 96L * 1024L * 1024L // 96 MB ARGB_8888 ceiling

  fun estimateLayerBounds(layer: LayerItem): RectF {
    val hw: Float
    val hh: Float
    when (layer) {
      is ImageLayer -> {
        hw = layer.baseWidth * 0.5f
        hh = layer.baseHeight * 0.5f
      }
      is TextLayer -> {
        hw = layer.boxWidth * 0.5f
        hh = layer.estimatedHeight * 0.5f
      }
      is ShapeLayer -> {
        hw = layer.width * 0.5f
        hh = layer.height * 0.5f
      }
    }
    return RectF(layer.centerX - hw, layer.centerY - hh, layer.centerX + hw, layer.centerY + hh)
  }

  /**
   * Computes a memory-safe scale factor <= requestedScale so width*height*4 stays within maxBytes
   * and neither dimension exceeds MAX_SAFE_EDGE_PX.
   */
  fun computeSafeRenderScale(
    widthPx: Int,
    heightPx: Int,
    requestedScale: Float = 1f,
    maxBytes: Long = DEFAULT_MAX_RENDER_BYTES,
  ): Float {
    val w = widthPx.coerceAtLeast(1).toFloat()
    val h = heightPx.coerceAtLeast(1).toFloat()
    var scale = requestedScale.coerceIn(0.05f, 4f)
    val edgeLimitScale = MAX_SAFE_EDGE_PX.toFloat() / max(w, h)
    if (scale > edgeLimitScale) scale = edgeLimitScale
    val estBytes = (w * scale) * (h * scale) * 4.0
    if (estBytes > maxBytes.toDouble()) {
      scale *= sqrt(maxBytes.toDouble() / estBytes).toFloat()
    }
    return scale.coerceIn(0.05f, 4f)
  }

  /**
   * Automatically expands canvas dimensions to wrap all visible layers according to CanvasMode.
   * Translates layers smoothly when freeform/negative bounds shift the origin.
   */
  fun expandBoundsToFitLayers(doc: CompositionDocument): CompositionDocument {
    val cfg = ExpansionCodec.readDocMeta(doc).canvasConfig
    if (cfg.mode == CanvasMode.FIXED || doc.layers.isEmpty()) return doc

    val pad = cfg.autoExpandPaddingPx.coerceIn(0, 1200).toFloat()
    var minX = 0f
    var minY = 0f
    var maxX = doc.widthPx.toFloat()
    var maxY = doc.heightPx.toFloat()

    for (layer in doc.layers) {
      if (!layer.visible) continue
      val b = estimateLayerBounds(layer)
      if (cfg.mode == CanvasMode.HORIZONTAL_EXPAND || cfg.mode == CanvasMode.FREEFORM) {
        minX = min(minX, b.left - pad)
        maxX = max(maxX, b.right + pad)
      }
      if (cfg.mode == CanvasMode.VERTICAL_EXPAND || cfg.mode == CanvasMode.FREEFORM) {
        minY = min(minY, b.top - pad)
        maxY = max(maxY, b.bottom + pad)
      }
    }

    val shiftX = if (minX < 0f && (cfg.mode == CanvasMode.HORIZONTAL_EXPAND || cfg.mode == CanvasMode.FREEFORM)) -minX else 0f
    val shiftY = if (minY < 0f && (cfg.mode == CanvasMode.VERTICAL_EXPAND || cfg.mode == CanvasMode.FREEFORM)) -minY else 0f

    val nextW = (maxX + shiftX).roundToInt().coerceIn(doc.widthPx.coerceAtLeast(256), MAX_SAFE_EDGE_PX)
    val nextH = (maxY + shiftY).roundToInt().coerceIn(doc.heightPx.coerceAtLeast(256), MAX_SAFE_EDGE_PX)

    if (nextW == doc.widthPx && nextH == doc.heightPx && shiftX == 0f && shiftY == 0f) {
      return doc
    }

    val shiftedLayers = if (shiftX != 0f || shiftY != 0f) {
      doc.layers.map { l ->
        when (l) {
          is ImageLayer -> l.copy(centerX = l.centerX + shiftX, centerY = l.centerY + shiftY)
          is TextLayer -> l.copy(centerX = l.centerX + shiftX, centerY = l.centerY + shiftY)
          is ShapeLayer -> l.copy(centerX = l.centerX + shiftX, centerY = l.centerY + shiftY)
        }
      }
    } else doc.layers

    return doc.copy(widthPx = nextW, heightPx = nextH, layers = shiftedLayers)
  }

  fun snapToGuidesAndCanvas(
    x: Float,
    y: Float,
    doc: CompositionDocument,
    config: CanvasBoundsConfig,
    thresholdPx: Float = 24f,
  ): SnapResult {
    val vTargets = mutableListOf(0f, doc.widthPx * 0.5f, doc.widthPx.toFloat())
    val hTargets = mutableListOf(0f, doc.heightPx * 0.5f, doc.heightPx.toFloat())
    config.guides.forEach { g ->
      if (g.isVertical) vTargets += g.positionPx else hTargets += g.positionPx
    }
    config.artboards.forEach { a ->
      vTargets += listOf(a.left, a.left + a.width * 0.5f, a.left + a.width)
      hTargets += listOf(a.top, a.top + a.height * 0.5f, a.top + a.height)
    }

    var sx = x
    var hitV: Float? = null
    var bestV = thresholdPx
    for (t in vTargets) {
      val d = abs(x - t)
      if (d <= bestV) {
        bestV = d
        sx = t
        hitV = t
      }
    }

    var sy = y
    var hitH: Float? = null
    var bestH = thresholdPx
    for (t in hTargets) {
      val d = abs(y - t)
      if (d <= bestH) {
        bestH = d
        sy = t
        hitH = t
      }
    }

    return SnapResult(sx, sy, hitV, hitH)
  }

  fun computeRulerTicks(lengthPx: Int, majorStepPx: Int = 500, minorDivisions: Int = 5): List<RulerTick> {
    val step = majorStepPx.coerceAtLeast(100)
    val minorStep = step / minorDivisions.coerceIn(2, 10)
    val ticks = mutableListOf<RulerTick>()
    var pos = 0
    while (pos <= lengthPx) {
      val isMajor = pos % step == 0
      ticks += RulerTick(pos.toFloat(), isMajor, if (isMajor) "$pos" else null)
      pos += minorStep
    }
    return ticks
  }

  fun sliceCarouselBitmaps(
    fullBitmap: Bitmap,
    sliceCount: Int,
    overlapPx: Int = 0,
  ): List<Bitmap> {
    val count = sliceCount.coerceIn(2, 10)
    val overlap = overlapPx.coerceIn(0, fullBitmap.width / (count * 2).coerceAtLeast(1))
    val baseW = fullBitmap.width.toFloat() / count
    val results = mutableListOf<Bitmap>()
    for (i in 0 until count) {
      val startX = floor((i * baseW - if (i > 0) overlap * 0.5f else 0f)).toInt().coerceIn(0, fullBitmap.width - 1)
      val endX = ceil(((i + 1) * baseW + if (i < count - 1) overlap * 0.5f else 0f)).toInt().coerceIn(startX + 1, fullBitmap.width)
      val sliceW = (endX - startX).coerceAtLeast(1)
      results += Bitmap.createBitmap(fullBitmap, startX, 0, sliceW, fullBitmap.height)
    }
    return results
  }

  fun exportArtboardBitmap(
    doc: CompositionDocument,
    artboard: ArtboardRegion,
    bitmapResolver: (String) -> Bitmap?,
    typefaceResolver: (String?) -> Typeface?,
    fallbackTypeface: Typeface?,
  ): Bitmap {
    val safeScale = computeSafeRenderScale(doc.widthPx, doc.heightPx, 1f)
    val full = CompositionRenderer.renderFullResBitmap(
      doc = doc,
      bitmapResolver = bitmapResolver,
      typefaceResolver = typefaceResolver,
      fallbackTextTypeface = fallbackTypeface,
      scale = safeScale,
    )
    return try {
      val l = (artboard.left * safeScale).roundToInt().coerceIn(0, full.width - 1)
      val t = (artboard.top * safeScale).roundToInt().coerceIn(0, full.height - 1)
      val w = (artboard.width * safeScale).roundToInt().coerceIn(1, full.width - l)
      val h = (artboard.height * safeScale).roundToInt().coerceIn(1, full.height - t)
      val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      Canvas(out).drawBitmap(full, Rect(l, t, l + w, t + h), Rect(0, 0, w, h), null)
      out
    } finally {
      if (!full.isRecycled) full.recycle()
    }
  }
}
