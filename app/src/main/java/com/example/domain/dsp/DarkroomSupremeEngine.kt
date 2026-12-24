package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import com.example.domain.model.ClippingDisplayMode
import com.example.domain.model.ColorRangeSelection
import com.example.domain.model.ColorWheelVector
import com.example.domain.model.ComposableMaskKind
import com.example.domain.model.ComposableMaskNode
import com.example.domain.model.DarkroomDevelopRecipe
import com.example.domain.model.DarkroomPerfMetrics
import com.example.domain.model.DetailCorrectionParams
import com.example.domain.model.DodgeBurnStroke
import com.example.domain.model.GeometryCorrectionParams
import com.example.domain.model.DarkroomRetouchStroke
import com.example.domain.model.MaskCombineOp
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.OpticalEffectKind
import com.example.domain.model.OpticalEffectNode
import com.example.domain.model.OpticalGradeState
import com.example.domain.model.ParametricToneBands
import com.example.domain.model.PhotoFinishPreset
import com.example.domain.model.ProtectedSamplePin
import com.example.domain.model.RetouchToolMode
import com.example.domain.model.SkepticalInspectionState
import com.example.domain.model.SyncPropertyMask
import com.example.domain.model.ThreeWayColorGrade
import com.example.domain.model.TonalTargetRange
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ProtectedPinReport(
  val pin: ProtectedSamplePin,
  val baseRgbArgb: Int,
  val currentRgbArgb: Int,
  val deltaEApprox: Float,
  val exceededTolerance: Boolean,
)

data class DarkroomRenderOutput(
  val bitmap: Bitmap,
  val metrics: DarkroomPerfMetrics,
  val protectedPinReports: List<ProtectedPinReport> = emptyList(),
)

/**
 * Pure offline M3 Darkroom Supreme pipeline engine.
 * - Deterministic non-destructive order:
 *   Geometry -> Explicit-Source Heal/Clone -> Dodge & Burn -> Anatomy of Light
 *   (WB, exposure, parametric tone, highlights/shadows/whites/blacks, monotonic curves,
 *   3-way Lift/Gamma/Gain) -> Chromatic Sovereignty (sampled H/S/L ranges, falloff,
 *   protected regions, composable masks UNION/SUBTRACT/INTERSECT/INVERT) ->
 *   Detail (luma/chroma NR separation, broad/fine detail, texture-aware sharpening) ->
 *   Reorderable Atmospheric Optics stack (LUT, Split Tone, Grain, Halation, Diffusion,
 *   Vignette, Directed Light, Incision of Light, Chromatic Aberration, Light Leak) -> Crop.
 * - Vestiary independence: never reads theme/wardrobe state.
 * - Inspection isolation: Skeptical Mirror & clipping overlays live ONLY in
 *   [applyPreviewInspectionAids], NEVER in [renderForExport].
 */
object DarkroomSupremeEngine {

  const val TILE_THRESHOLD_PX = 1024
  const val DEFAULT_TILE_SIZE = 512
  const val DEFAULT_TILE_OVERLAP = 16

  fun renderForPreview(
    source: Bitmap,
    recipe: DarkroomDevelopRecipe,
    maxLongEdgePx: Int = 1280,
    inspection: SkepticalInspectionState = SkepticalInspectionState(),
  ): DarkroomRenderOutput {
    val scaled = downscaleBounded(source, maxLongEdgePx.coerceIn(64, 4096))
    val baseOut = try {
      renderPipeline(scaled, recipe, isExport = false, useTiling = false)
    } finally {
      if (scaled !== source && !scaled.isRecycled) scaled.recycle()
    }
    if (!inspection.hasAnyAidActive) return baseOut
    val inspected = applyPreviewInspectionAids(baseOut.bitmap, source, recipe, inspection)
    if (inspected !== baseOut.bitmap && !baseOut.bitmap.isRecycled) baseOut.bitmap.recycle()
    return baseOut.copy(bitmap = inspected)
  }

  /** Export rendering path. STRICTLY excludes all Skeptical Mirror & overlay aids. */
  fun renderForExport(
    source: Bitmap,
    recipe: DarkroomDevelopRecipe,
    maxLongEdgePx: Int = 4096,
    enableTilingForLarge: Boolean = true,
  ): DarkroomRenderOutput {
    val bounded = downscaleBounded(source, maxLongEdgePx.coerceIn(64, 4096))
    return try {
      val useTiling = enableTilingForLarge && max(bounded.width, bounded.height) > TILE_THRESHOLD_PX
      renderPipeline(bounded, recipe, isExport = true, useTiling = useTiling)
    } finally {
      if (bounded !== source && !bounded.isRecycled) bounded.recycle()
    }
  }

  private fun renderPipeline(
    source: Bitmap,
    recipe: DarkroomDevelopRecipe,
    isExport: Boolean,
    useTiling: Boolean,
  ): DarkroomRenderOutput {
    val startNs = System.nanoTime()
    val w0 = source.width.coerceAtLeast(1)
    val h0 = source.height.coerceAtLeast(1)
    var work = source.copy(Bitmap.Config.ARGB_8888, true)
    var tileCount = 1

    try {
      // 1. Geometry (horizon leveling + perspective keystone + optional auto-crop)
      if (!recipe.geometry.isIdentity) {
        val geom = applyGeometry(work, recipe.geometry)
        if (geom !== work) { work.recycle(); work = geom }
      }

      val w = work.width
      val h = work.height

      // 2. Retouching: explicit-source Clone/Heal + local Dodge/Burn
      if (recipe.healCloneStrokes.any { it.enabled && it.sourceNormX != null && it.sourceNormY != null && it.destPoints.isNotEmpty() }) {
        applyHealClone(work, recipe.healCloneStrokes)
      }
      if (recipe.dodgeBurnStrokes.any { it.enabled && it.points.isNotEmpty() }) {
        applyDodgeBurn(work, recipe.dodgeBurnStrokes)
      }

      // 3. Pixel stage (Anatomy of Light + Chromatic Sovereignty) — tiled if large export
      if (useTiling && max(w, h) > TILE_THRESHOLD_PX) {
        tileCount = applyLightAndColorTiled(work, recipe)
      } else {
        val px = IntArray(w * h)
        work.getPixels(px, 0, w, 0, 0, w, h)
        applyLightAndColorToBuffer(px, w, h, 0, 0, w, h, recipe)
        work.setPixels(px, 0, w, 0, 0, w, h)
      }

      // 4. Detail: luma NR vs chroma NR, broad/fine detail, texture-aware sharpening
      if (!recipe.detail.isIdentity) {
        applyDetail(work, recipe.detail)
      }

      // 5. Reorderable Atmospheric Optics stack
      for (node in recipe.effectStack) {
        if (!node.enabled || node.intensity <= 0.1f) continue
        applyOpticalEffectNode(work, node, recipe)
      }

      // 6. Crop (non-destructive insets)
      if (recipe.crop.isCropped) {
        val c = recipe.crop.clamped()
        val x0 = (c.left * work.width).roundToInt().coerceIn(0, work.width - 1)
        val y0 = (c.top * work.height).roundToInt().coerceIn(0, work.height - 1)
        val cw = (c.visibleWidthFraction * work.width).roundToInt().coerceIn(1, work.width - x0)
        val ch = (c.visibleHeightFraction * work.height).roundToInt().coerceIn(1, work.height - y0)
        val cropped = Bitmap.createBitmap(work, x0, y0, cw, ch)
        if (cropped !== work) { work.recycle(); work = cropped }
      }

      // Evaluate protected sample pins (drift report)
      val pinReports = evaluateProtectedPins(source, work, recipe.protectedPins)
      val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
      val estPeakBytes = (w0.toLong() * h0.toLong() * 4L * 3L) +
        (if (useTiling) DEFAULT_TILE_SIZE.toLong() * DEFAULT_TILE_SIZE.toLong() * 4L * 2L else w.toLong() * h.toLong() * 4L)
      return DarkroomRenderOutput(
        bitmap = work,
        metrics = DarkroomPerfMetrics(
          durationMs = elapsedMs,
          estimatedPeakBytes = estPeakBytes,
          widthPx = work.width,
          heightPx = work.height,
          tileCount = tileCount,
          modeLabel = if (isExport) (if (tileCount > 1) "Export (Tiled)" else "Export") else "Preview",
        ),
        protectedPinReports = pinReports,
      )
    } catch (t: Throwable) {
      if (!work.isRecycled) work.recycle()
      throw t
    }
  }

  private fun applyLightAndColorTiled(bitmap: Bitmap, recipe: DarkroomDevelopRecipe): Int {
    val w = bitmap.width
    val h = bitmap.height
    val tile = DEFAULT_TILE_SIZE
    val ov = DEFAULT_TILE_OVERLAP
    var count = 0
    var ty = 0
    while (ty < h) {
      val th = min(tile, h - ty)
      var tx = 0
      while (tx < w) {
        val tw = min(tile, w - tx)
        val rx0 = max(0, tx - ov)
        val ry0 = max(0, ty - ov)
        val rx1 = min(w, tx + tw + ov)
        val ry1 = min(h, ty + th + ov)
        val rw = rx1 - rx0
        val rh = ry1 - ry0
        val buf = IntArray(rw * rh)
        bitmap.getPixels(buf, 0, rw, rx0, ry0, rw, rh)
        applyLightAndColorToBuffer(buf, rw, rh, rx0, ry0, w, h, recipe)
        val outRowStart = (ty - ry0) * rw + (tx - rx0)
        bitmap.setPixels(buf, outRowStart, rw, tx, ty, tw, th)
        count++
        tx += tile
      }
      ty += tile
    }
    return count
  }

  private fun applyLightAndColorToBuffer(
    px: IntArray,
    bufW: Int,
    bufH: Int,
    originX: Int,
    originY: Int,
    fullW: Int,
    fullH: Int,
    recipe: DarkroomDevelopRecipe,
  ) {
    val g = recipe.grade
    val pTone = recipe.parametricTone
    val tw = recipe.threeWayGrade
    val activeRanges = recipe.colorRanges.filter { it.enabled }
    val globalMaskActive = recipe.composableMasks.any { it.enabled }
    val globalMask = if (globalMaskActive) {
      evaluateComposableMasks(fullW, fullH, px, bufW, bufH, originX, originY, recipe.composableMasks)
    } else null

    // Precompute per-range spatial mask weights where node lists are supplied
    val rangeMasks = activeRanges.map { range ->
      if (range.regionMaskNodes.any { it.enabled }) {
        evaluateComposableMasks(fullW, fullH, px, bufW, bufH, originX, originY, range.regionMaskNodes)
      } else null
    }

    val masterLut = DarkroomEngine.buildCurveLut(g.masterCurve)
    val rLut = DarkroomEngine.buildCurveLut(g.redCurve)
    val gLut = DarkroomEngine.buildCurveLut(g.greenCurve)
    val bLut = DarkroomEngine.buildCurveLut(g.blueCurve)

    val gain = 2f.pow(g.exposure / 100f)
    val contrastFactor = 1f + g.contrast / 100f
    val dehazeFactor = 1f + (g.dehaze / 100f) * 0.45f
    val dehazeBlack = (g.dehaze / 100f) * 18f
    val warm = g.temperature * 0.65f
    val tint = g.tint * 0.45f
    val satAdj = g.saturation / 100f
    val vibAdj = g.vibrance / 100f
    val balShift = (tw.balance / 100f) * 0.25f

    val hsl = FloatArray(3)
    for (by in 0 until bufH) {
      val ny = (originY + by + 0.5f) / fullH
      val row = by * bufW
      for (bx in 0 until bufW) {
        val idx = row + bx
        val argb = px[idx]
        val a = (argb ushr 24) and 0xFF
        if (a == 0) continue
        val nx = (originX + bx + 0.5f) / fullW
        val mw = globalMask?.get(idx) ?: 1f

        var r = ((argb ushr 16) and 0xFF).toFloat()
        var gg = ((argb ushr 8) and 0xFF).toFloat()
        var b = (argb and 0xFF).toFloat()

        // Exposure, WB (RGB shift), shadows/highlights/blacks/whites, parametric bands
        val yNorm = (0.2126f * r + 0.7152f * gg + 0.0722f * b) / 255f
        val toneLift =
          g.shadows * (1f - yNorm) * (1f - yNorm) * 0.85f +
            g.highlights * yNorm * yNorm * 0.85f +
            g.blacks * (1f - yNorm).pow(5) +
            g.whites * yNorm.pow(5) +
            parametricOffset(yNorm, pTone)

        val effGain = 1f + (gain - 1f) * mw
        var rr = (r * effGain + (toneLift + warm + tint - dehazeBlack) * mw)
        var ggg = (gg * effGain + (toneLift - tint - dehazeBlack) * mw)
        var bb = (b * effGain + (toneLift - warm + tint - dehazeBlack) * mw)

        val effCon = 1f + (contrastFactor * dehazeFactor - 1f) * mw
        if (abs(effCon - 1f) > 0.001f) {
          rr = (rr - 128f) * effCon + 128f
          ggg = (ggg - 128f) * effCon + 128f
          bb = (bb - 128f) * effCon + 128f
        }

        // Curves (blend by mask weight)
        val cr = rLut[masterLut[rr.roundToInt().coerceIn(0, 255)]].toFloat()
        val cg = gLut[masterLut[ggg.roundToInt().coerceIn(0, 255)]].toFloat()
        val cb = bLut[masterLut[bb.roundToInt().coerceIn(0, 255)]].toFloat()
        rr += (cr - rr) * mw
        ggg += (cg - ggg) * mw
        bb += (cb - bb) * mw

        // 3-Way Color Grading (Lift / Gamma / Gain)
        if (!tw.isIdentity) {
          val lumN = ((0.2126f * rr + 0.7152f * ggg + 0.0722f * bb) / 255f + balShift).coerceIn(0f, 1f)
          val spread = 0.25f + (tw.blending / 100f) * 0.45f
          val wS = (1f - lumN).pow(1.4f + (1f - spread)).coerceIn(0f, 1f)
          val wH = lumN.pow(1.4f + (1f - spread)).coerceIn(0f, 1f)
          val wM = max(0f, 1f - wS - wH)
          val liftScale = 48f * mw
          val gammaScale = 64f * mw
          val gainScale = 58f * mw
          val hiGuard = if (tw.protectHighlights) (1f - max(0f, lumN - 0.85f) / 0.15f).coerceIn(0.15f, 1f) else 1f
          rr += (tw.shadowsLift.r + tw.shadowsLift.luma) * wS * liftScale +
            (tw.midtonesGamma.r + tw.midtonesGamma.luma) * wM * gammaScale +
            (tw.highlightsGain.r + tw.highlightsGain.luma) * wH * gainScale * hiGuard
          ggg += (tw.shadowsLift.g + tw.shadowsLift.luma) * wS * liftScale +
            (tw.midtonesGamma.g + tw.midtonesGamma.luma) * wM * gammaScale +
            (tw.highlightsGain.g + tw.highlightsGain.luma) * wH * gainScale * hiGuard
          bb += (tw.shadowsLift.b + tw.shadowsLift.luma) * wS * liftScale +
            (tw.midtonesGamma.b + tw.midtonesGamma.luma) * wM * gammaScale +
            (tw.highlightsGain.b + tw.highlightsGain.luma) * wH * gainScale * hiGuard
        }

        // Global vibrance / saturation
        if (abs(satAdj) > 0.001f || abs(vibAdj) > 0.001f) {
          val maxC = max(rr, max(ggg, bb))
          val minC = min(rr, min(ggg, bb))
          val pixSat = ((maxC - minC) / 255f).coerceIn(0f, 1f)
          val lum = 0.2126f * rr + 0.7152f * ggg + 0.0722f * bb
          val sf = max(0f, 1f + (satAdj + vibAdj * (if (vibAdj > 0f) 1f - pixSat else 1f)) * mw)
          rr = lum + (rr - lum) * sf
          ggg = lum + (ggg - lum) * sf
          bb = lum + (bb - lum) * sf
        }

        // M3.3 — Chromatic Sovereignty: sampled color ranges with falloff + protected pins
        if (activeRanges.isNotEmpty()) {
          for (rIdx in activeRanges.indices) {
            val range = activeRanges[rIdx]
            val spatial = rangeMasks[rIdx]?.get(idx) ?: 1f
            if (spatial <= 0.002f) continue
            val protect = protectionFactor(nx, ny, range.protectedRegions, recipe.protectedPins)
            if (protect <= 0.002f) continue

            val wCol = colorRangeWeight(rr, ggg, bb, range, hsl) * spatial * protect
            if (wCol <= 0.002f) continue
            rgbToHsl(rr, ggg, bb, hsl)
            val specGuard = if (range.preserveSpeculars) (1f - max(0f, hsl[2] - 0.86f) / 0.14f).coerceIn(0.1f, 1f) else 1f
            val effW = wCol * specGuard
            val newH = ((hsl[0] + range.hueShiftDeg * effW) % 360f + 360f) % 360f
            val newS = (hsl[1] * (1f + (range.satShift / 100f) * effW)).coerceIn(0f, 1f)
            val newL = (hsl[2] + (range.lumShift / 200f) * effW).coerceIn(0f, 1f)
            val outArgb = ColorLabEngine.hslToArgb(newH, newS, newL, a)
            rr = ((outArgb ushr 16) and 0xFF).toFloat()
            ggg = ((outArgb ushr 8) and 0xFF).toFloat()
            bb = (outArgb and 0xFF).toFloat()
          }
        }

        px[idx] =
          (a shl 24) or
            (rr.roundToInt().coerceIn(0, 255) shl 16) or
            (ggg.roundToInt().coerceIn(0, 255) shl 8) or
            bb.roundToInt().coerceIn(0, 255)
      }
    }
  }

  private fun parametricOffset(yNorm: Float, p: ParametricToneBands): Float {
    if (p.isIdentity) return 0f
    val s = p.shadowSplit.coerceIn(0.1f, 0.45f)
    val m = p.midSplit.coerceIn(s + 0.05f, 0.7f)
    val h = p.highlightSplit.coerceIn(m + 0.05f, 0.92f)
    val wBl = exp(-((yNorm / max(0.08f, s * 0.65f)).pow(2)))
    val wSh = exp(-(((yNorm - s) / 0.18f).pow(2)))
    val wMi = exp(-(((yNorm - m) / 0.22f).pow(2)))
    val wHi = exp(-(((yNorm - h) / 0.18f).pow(2)))
    val wWh = exp(-(((1f - yNorm) / max(0.08f, (1f - h) * 0.65f)).pow(2)))
    return (p.blacksBand * wBl + p.shadowsBand * wSh + p.midtonesBand * wMi +
      p.highlightsBand * wHi + p.whitesBand * wWh) * 0.72f
  }

  fun colorRangeWeight(r: Float, g: Float, b: Float, range: ColorRangeSelection, scratchHsl: FloatArray = FloatArray(3)): Float {
    rgbToHsl(r, g, b, scratchHsl)
    val hueDiff = abs(shortestHueDelta(scratchHsl[0], range.centerHueDeg))
    val satDiff = abs(scratchHsl[1] - range.centerSat)
    val lumDiff = abs(scratchHsl[2] - range.centerLum)
    val fall = range.falloff.coerceIn(0.02f, 1f)
    val hw = softWindow(hueDiff, range.hueBandwidthDeg, range.hueBandwidthDeg * fall)
    val sw = softWindow(satDiff, range.satBandwidth, max(0.05f, range.satBandwidth * fall))
    val lw = softWindow(lumDiff, range.lumBandwidth, max(0.05f, range.lumBandwidth * fall))
    return (hw * sw * lw).coerceIn(0f, 1f)
  }

  private fun softWindow(dist: Float, radius: Float, feather: Float): Float {
    val inner = max(0f, radius - feather)
    if (dist <= inner) return 1f
    val outer = radius + feather
    if (dist >= outer) return 0f
    val t = ((dist - inner) / max(0.0001f, outer - inner)).coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
  }

  private fun shortestHueDelta(a: Float, b: Float): Float {
    var d = (a - b) % 360f
    if (d > 180f) d -= 360f
    if (d < -180f) d += 360f
    return d
  }

  private fun protectionFactor(
    nx: Float,
    ny: Float,
    rangePins: List<ProtectedSamplePin>,
    globalPins: List<ProtectedSamplePin>,
  ): Float {
    var keep = 1f
    fun applyList(pins: List<ProtectedSamplePin>) {
      for (pin in pins) {
        val d = hypot(nx - pin.normX, ny - pin.normY)
        val r = pin.radiusFraction.coerceIn(0.01f, 0.4f)
        if (d < r) {
          keep = 0f
          return
        } else if (d < r * 1.4f) {
          val t = ((d - r) / (r * 0.4f)).coerceIn(0f, 1f)
          keep = min(keep, t * t * (3f - 2f * t))
        }
      }
    }
    applyList(rangePins)
    if (keep > 0.002f) applyList(globalPins)
    return keep
  }

  /**
   * Evaluates a composable mask stack with UNION (+), SUBTRACT (−), INTERSECT (∩), and INVERT.
   */
  fun evaluateComposableMasks(
    fullW: Int,
    fullH: Int,
    px: IntArray,
    bufW: Int,
    bufH: Int,
    originX: Int,
    originY: Int,
    nodes: List<ComposableMaskNode>,
  ): FloatArray {
    val active = nodes.filter { it.enabled }
    val out = FloatArray(bufW * bufH) { if (active.firstOrNull()?.combineOp == MaskCombineOp.INTERSECT) 1f else 0f }
    if (active.isEmpty()) return FloatArray(bufW * bufH) { 1f }
    val hsl = FloatArray(3)
    var initialized = false

    for (node in active) {
      val op = if (!initialized && node.combineOp == MaskCombineOp.UNION) MaskCombineOp.UNION else node.combineOp
      for (by in 0 until bufH) {
        val ny = (originY + by + 0.5f) / fullH
        val row = by * bufW
        for (bx in 0 until bufW) {
          val idx = row + bx
          val nx = (originX + bx + 0.5f) / fullW
          var v = evalSingleMaskNode(node, nx, ny, px[idx], hsl)
          if (node.invert) v = 1f - v
          v = (v * node.density.coerceIn(0f, 1f)).coerceIn(0f, 1f)
          out[idx] = if (!initialized && op == MaskCombineOp.UNION) {
            v
          } else {
            when (op) {
              MaskCombineOp.UNION -> max(out[idx], v)
              MaskCombineOp.SUBTRACT -> (out[idx] * (1f - v)).coerceIn(0f, 1f)
              MaskCombineOp.INTERSECT -> min(out[idx], v)
            }
          }
        }
      }
      initialized = true
    }
    return out
  }

  private fun evalSingleMaskNode(node: ComposableMaskNode, nx: Float, ny: Float, argb: Int, hsl: FloatArray): Float {
    val feath = node.feather.coerceIn(0.005f, 0.5f)
    return when (node.kind) {
      ComposableMaskKind.BRUSH -> {
        if (node.brushPoints.isEmpty()) return 0f
        var best = 0f
        val r = node.brushRadius.coerceIn(0.01f, 0.45f)
        for (pt in node.brushPoints) {
          val d = hypot(nx - pt.x, ny - pt.y)
          val w = softWindow(d, r, r * feath.coerceAtLeast(0.15f))
          if (w > best) best = w
        }
        best
      }
      ComposableMaskKind.POLYGON -> {
        if (node.polygonPoints.size < 3) return 0f
        val inside = pointInPolygon(nx, ny, node.polygonPoints)
        val edgeDist = minDistanceToPolygonEdge(nx, ny, node.polygonPoints)
        val band = feath * 0.25f
        if (inside) {
          if (edgeDist >= band) 1f else (0.5f + 0.5f * (edgeDist / max(0.0001f, band))).coerceIn(0.5f, 1f)
        } else {
          if (edgeDist >= band) 0f else (0.5f * (1f - edgeDist / max(0.0001f, band))).coerceIn(0f, 0.5f)
        }
      }
      ComposableMaskKind.GRADIENT -> {
        if (node.isRadial) {
          val d = hypot(nx - node.gradStartX, ny - node.gradStartY)
          softWindow(d, node.radialRadius, max(0.02f, node.radialRadius * feath))
        } else {
          val vx = node.gradEndX - node.gradStartX
          val vy = node.gradEndY - node.gradStartY
          val len2 = (vx * vx + vy * vy).coerceAtLeast(0.0001f)
          val proj = ((nx - node.gradStartX) * vx + (ny - node.gradStartY) * vy) / len2
          (1f - proj).coerceIn(0f, 1f)
        }
      }
      ComposableMaskKind.HUE_RANGE -> {
        val r = ((argb ushr 16) and 0xFF).toFloat()
        val g = ((argb ushr 8) and 0xFF).toFloat()
        val b = (argb and 0xFF).toFloat()
        rgbToHsl(r, g, b, hsl)
        val dh = abs(shortestHueDelta(hsl[0], node.hueCenterDeg))
        val hw = softWindow(dh, node.hueWidthDeg, max(2f, node.hueWidthDeg * node.falloff))
        val sw = if (hsl[1] >= node.satMin) 1f else (hsl[1] / max(0.01f, node.satMin)).coerceIn(0f, 1f)
        hw * sw
      }
      ComposableMaskKind.LUMINANCE_RANGE -> {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val lum = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val fall = node.falloff.coerceIn(0.01f, 0.5f)
        val low = ((lum - (node.lumMin - fall)) / fall).coerceIn(0f, 1f)
        val high = (((node.lumMax + fall) - lum) / fall).coerceIn(0f, 1f)
        min(low, high)
      }
    }
  }

  private fun pointInPolygon(x: Float, y: Float, pts: List<NormalizedPoint>): Boolean {
    var inside = false
    var j = pts.lastIndex
    for (i in pts.indices) {
      val xi = pts[i].x; val yi = pts[i].y
      val xj = pts[j].x; val yj = pts[j].y
      val intersect = ((yi > y) != (yj > y)) && (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { abs(it) > 1e-6f } ?: 1e-6f) + xi)
      if (intersect) inside = !inside
      j = i
    }
    return inside
  }

  private fun minDistanceToPolygonEdge(px: Float, py: Float, pts: List<NormalizedPoint>): Float {
    var minD = Float.MAX_VALUE
    var j = pts.lastIndex
    for (i in pts.indices) {
      val ax = pts[j].x; val ay = pts[j].y
      val bx = pts[i].x; val by = pts[i].y
      val abx = bx - ax; val aby = by - ay
      val len2 = (abx * abx + aby * aby).coerceAtLeast(1e-7f)
      val t = (((px - ax) * abx + (py - ay) * aby) / len2).coerceIn(0f, 1f)
      val d = hypot(px - (ax + t * abx), py - (ay + t * aby))
      if (d < minD) minD = d
      j = i
    }
    return minD
  }

  private fun applyGeometry(source: Bitmap, geom: GeometryCorrectionParams): Bitmap {
    val w = source.width
    val h = source.height
    val matrix = Matrix()
    if (abs(geom.horizonDeg) >= 0.05f) {
      matrix.postRotate(geom.horizonDeg, w * 0.5f, h * 0.5f)
    }
    if (abs(geom.perspectiveX) >= 0.05f || abs(geom.perspectiveY) >= 0.05f) {
      val pxFrac = (geom.perspectiveX / 100f) * 0.35f
      val pyFrac = (geom.perspectiveY / 100f) * 0.35f
      val srcPts = floatArrayOf(0f, 0f, w.toFloat(), 0f, w.toFloat(), h.toFloat(), 0f, h.toFloat())
      val dstPts = floatArrayOf(
        w * max(0f, pyFrac), h * max(0f, pxFrac),
        w * (1f - max(0f, pyFrac)), h * max(0f, -pxFrac),
        w * (1f - max(0f, -pyFrac)), h * (1f - max(0f, -pxFrac)),
        w * max(0f, -pyFrac), h * (1f - max(0f, pxFrac)),
      )
      val persp = Matrix()
      if (persp.setPolyToPoly(srcPts, 0, dstPts, 0, 4)) {
        matrix.postConcat(persp)
      }
    }
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.TRANSPARENT)
    canvas.drawBitmap(source, matrix, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    return if (geom.autoCrop && abs(geom.horizonDeg) >= 0.25f) {
      val rad = abs(geom.horizonDeg) * PI / 180.0
      val scaleCrop = (cos(rad) / (1.0 + sin(rad) * 0.35)).toFloat().coerceIn(0.65f, 1f)
      val cw = max(16, (w * scaleCrop).roundToInt())
      val ch = max(16, (h * scaleCrop).roundToInt())
      val x0 = ((w - cw) / 2).coerceIn(0, w - 1)
      val y0 = ((h - ch) / 2).coerceIn(0, h - 1)
      Bitmap.createBitmap(out, x0, y0, cw, ch).also { if (it !== out) out.recycle() }
    } else out
  }

  private fun applyHealClone(bitmap: Bitmap, strokes: List<DarkroomRetouchStroke>) {
    val w = bitmap.width
    val h = bitmap.height
    val px = IntArray(w * h)
    bitmap.getPixels(px, 0, w, 0, 0, w, h)
    val snap = px.copyOf()

    for (s in strokes) {
      if (!s.enabled || s.sourceNormX == null || s.sourceNormY == null || s.destPoints.isEmpty()) continue
      val sx0 = (s.sourceNormX.coerceIn(0f, 1f) * (w - 1)).roundToInt()
      val sy0 = (s.sourceNormY.coerceIn(0f, 1f) * (h - 1)).roundToInt()
      val dAnchor = s.destPoints.first()
      val ax = (dAnchor.x.coerceIn(0f, 1f) * (w - 1)).roundToInt()
      val ay = (dAnchor.y.coerceIn(0f, 1f) * (h - 1)).roundToInt()
      val r = max(2, (s.diameterFraction * min(w, h) * 0.5f).roundToInt())
      val r2 = r * r

      for (pt in s.destPoints) {
        val dxC = (pt.x.coerceIn(0f, 1f) * (w - 1)).roundToInt()
        val dyC = (pt.y.coerceIn(0f, 1f) * (h - 1)).roundToInt()
        val shiftX = sx0 - ax
        val shiftY = sy0 - ay
        // Luminance match for HEAL mode
        var dstAvg = 0f; var srcAvg = 0f; var cnt = 0
        if (s.mode == RetouchToolMode.HEAL) {
          for (oy in -r..r step 2) {
            val ty = (dyC + oy).coerceIn(0, h - 1)
            val sy = (dyC + oy + shiftY).coerceIn(0, h - 1)
            for (ox in -r..r step 2) {
              if (ox * ox + oy * oy > r2) continue
              val tx = (dxC + ox).coerceIn(0, w - 1)
              val sx = (dxC + ox + shiftX).coerceIn(0, w - 1)
              val dc = snap[ty * w + tx]; val sc = snap[sy * w + sx]
              dstAvg += (Color.red(dc) + Color.green(dc) + Color.blue(dc)) / 3f
              srcAvg += (Color.red(sc) + Color.green(sc) + Color.blue(sc)) / 3f
              cnt++
            }
          }
        }
        val lumRatio = if (s.mode == RetouchToolMode.HEAL && cnt > 0 && srcAvg > 1f) (dstAvg / srcAvg).coerceIn(0.6f, 1.6f) else 1f
        for (oy in -r..r) {
          val ty = dyC + oy
          if (ty !in 0 until h) continue
          val sy = (ty + shiftY).coerceIn(0, h - 1)
          for (ox in -r..r) {
            val tx = dxC + ox
            if (tx !in 0 until w) continue
            val d = sqrt((ox * ox + oy * oy).toFloat())
            if (d > r) continue
            val sx = (tx + shiftX).coerceIn(0, w - 1)
            val softStart = r * (1f - s.softness.coerceIn(0f, 1f))
            val falloff = if (d <= softStart) 1f else (1f - (d - softStart) / max(1f, r - softStart)).coerceIn(0f, 1f)
            val mix = (falloff * s.opacity.coerceIn(0f, 1f)).coerceIn(0f, 1f)
            val dc = px[ty * w + tx]
            val sc = snap[sy * w + sx]
            val sr = (Color.red(sc) * lumRatio).coerceIn(0f, 255f)
            val sg = (Color.green(sc) * lumRatio).coerceIn(0f, 255f)
            val sb = (Color.blue(sc) * lumRatio).coerceIn(0f, 255f)
            val nr = (Color.red(dc) + (sr - Color.red(dc)) * mix).roundToInt().coerceIn(0, 255)
            val ng = (Color.green(dc) + (sg - Color.green(dc)) * mix).roundToInt().coerceIn(0, 255)
            val nb = (Color.blue(dc) + (sb - Color.blue(dc)) * mix).roundToInt().coerceIn(0, 255)
            px[ty * w + tx] = (Color.alpha(dc) shl 24) or (nr shl 16) or (ng shl 8) or nb
          }
        }
      }
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
  }

  private fun applyDodgeBurn(bitmap: Bitmap, strokes: List<DodgeBurnStroke>) {
    val w = bitmap.width
    val h = bitmap.height
    val px = IntArray(w * h)
    bitmap.getPixels(px, 0, w, 0, 0, w, h)

    for (s in strokes) {
      if (!s.enabled || s.points.isEmpty()) continue
      val r = max(2, (s.diameterFraction * min(w, h) * 0.5f).roundToInt())
      val gainEv = if (s.isDodge) 2f.pow(s.exposureEV) else 2f.pow(-s.exposureEV)
      val weightBuf = FloatArray(w * h)
      for (pt in s.points) {
        val cx = (pt.x.coerceIn(0f, 1f) * (w - 1)).roundToInt()
        val cy = (pt.y.coerceIn(0f, 1f) * (h - 1)).roundToInt()
        for (oy in -r..r) {
          val ty = cy + oy
          if (ty !in 0 until h) continue
          for (ox in -r..r) {
            val tx = cx + ox
            if (tx !in 0 until w) continue
            val d = sqrt((ox * ox + oy * oy).toFloat())
            if (d > r) continue
            val softStart = r * (1f - s.softness.coerceIn(0f, 1f))
            val fall = if (d <= softStart) 1f else (1f - (d - softStart) / max(1f, r - softStart)).coerceIn(0f, 1f)
            val idx = ty * w + tx
            if (fall > weightBuf[idx]) weightBuf[idx] = fall
          }
        }
      }
      for (i in px.indices) {
        val sw = weightBuf[i]
        if (sw <= 0.002f) continue
        val c = px[i]
        val a = (c ushr 24) and 0xFF
        val rr = ((c ushr 16) and 0xFF).toFloat()
        val gg = ((c ushr 8) and 0xFF).toFloat()
        val bb = (c and 0xFF).toFloat()
        val lum = (0.2126f * rr + 0.7152f * gg + 0.0722f * bb) / 255f
        val rangeW = when (s.targetRange) {
          TonalTargetRange.SHADOWS -> (1f - lum).pow(1.6f)
          TonalTargetRange.MIDTONES -> max(0f, 1f - abs(lum - 0.5f) * 2f)
          TonalTargetRange.HIGHLIGHTS -> lum.pow(1.6f)
        }
        val mult = 1f + (gainEv - 1f) * sw * rangeW
        px[i] = (a shl 24) or
          ((rr * mult).roundToInt().coerceIn(0, 255) shl 16) or
          ((gg * mult).roundToInt().coerceIn(0, 255) shl 8) or
          (bb * mult).roundToInt().coerceIn(0, 255)
      }
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
  }

  private fun applyDetail(bitmap: Bitmap, detail: DetailCorrectionParams) {
    val w = bitmap.width
    val h = bitmap.height
    val px = IntArray(w * h)
    bitmap.getPixels(px, 0, w, 0, 0, w, h)
    val orig = px.copyOf()

    val lumaNr = (detail.lumaNoiseReduction / 100f).coerceIn(0f, 0.9f)
    val chromaNr = (detail.chromaNoiseReduction / 100f).coerceIn(0f, 0.95f)
    val fineAmt = (detail.fineDetail / 100f) * 0.7f
    val broadAmt = (detail.broadDetail / 100f) * 0.55f
    val sharpAmt = (detail.textureAwareSharpen / 100f) * 1.15f
    val thresh = detail.sharpenThreshold.coerceIn(0f, 40f)
    val broadRad = 2

    for (y in 0 until h) {
      for (x in 0 until w) {
        val idx = y * w + x
        val c = orig[idx]
        val a = (c ushr 24) and 0xFF
        if (a == 0) continue

        // 3x3 fine average
        var fR = 0f; var fG = 0f; var fB = 0f; var fCnt = 0
        for (ky in -1..1) {
          val ny = (y + ky).coerceIn(0, h - 1)
          for (kx in -1..1) {
            val nx = (x + kx).coerceIn(0, w - 1)
            val nb = orig[ny * w + nx]
            fR += (nb ushr 16) and 0xFF; fG += (nb ushr 8) and 0xFF; fB += nb and 0xFF; fCnt++
          }
        }
        fR /= fCnt; fG /= fCnt; fB /= fCnt

        // Broad 5x5 average (computed only when broadDetail != 0)
        var bR = fR; var bG = fG; var bB = fB
        if (abs(broadAmt) > 0.005f) {
          var sR = 0f; var sG = 0f; var sB = 0f; var sCnt = 0
          for (ky in -broadRad..broadRad step 2) {
            val ny = (y + ky).coerceIn(0, h - 1)
            for (kx in -broadRad..broadRad step 2) {
              val nx = (x + kx).coerceIn(0, w - 1)
              val nb = orig[ny * w + nx]
              sR += (nb ushr 16) and 0xFF; sG += (nb ushr 8) and 0xFF; sB += nb and 0xFF; sCnt++
            }
          }
          bR = sR / sCnt; bG = sG / sCnt; bB = sB / sCnt
        }

        val r0 = ((c ushr 16) and 0xFF).toFloat()
        val g0 = ((c ushr 8) and 0xFF).toFloat()
        val b0 = (c and 0xFF).toFloat()

        // Independent luminance vs chromatic noise reduction
        val y0 = 0.299f * r0 + 0.587f * g0 + 0.114f * b0
        val u0 = r0 - y0; val v0 = b0 - y0
        val yf = 0.299f * fR + 0.587f * fG + 0.114f * fB
        val uf = fR - yf; val vf = fB - yf

        val yOut = y0 + (yf - y0) * lumaNr
        val uOut = u0 + (uf - u0) * chromaNr
        val vOut = v0 + (vf - v0) * chromaNr

        var rr = yOut + uOut
        var bb = yOut + vOut
        var gg = (yOut - 0.299f * rr - 0.114f * bb) / 0.587f

        // Broad + fine microcontrast
        rr += (r0 - bR) * broadAmt + (r0 - fR) * fineAmt
        gg += (g0 - bG) * broadAmt + (g0 - fG) * fineAmt
        bb += (b0 - bB) * broadAmt + (b0 - fB) * fineAmt

        // Texture-aware thresholded sharpening (edge mask suppresses flat noise)
        if (sharpAmt > 0.005f) {
          val diff = abs(y0 - yf)
          if (diff > thresh) {
            val edgeMask = ((diff - thresh) / 24f).coerceIn(0f, 1f)
            val s = sharpAmt * edgeMask
            rr += (r0 - fR) * s
            gg += (g0 - fG) * s
            bb += (b0 - fB) * s
          }
        }
        px[idx] = (a shl 24) or
          (rr.roundToInt().coerceIn(0, 255) shl 16) or
          (gg.roundToInt().coerceIn(0, 255) shl 8) or
          bb.roundToInt().coerceIn(0, 255)
      }
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
  }

  private fun applyOpticalEffectNode(bitmap: Bitmap, node: OpticalEffectNode, recipe: DarkroomDevelopRecipe) {
    val w = bitmap.width
    val h = bitmap.height
    val mix = (node.intensity / 100f).coerceIn(0f, 1f)
    val px = IntArray(w * h)
    bitmap.getPixels(px, 0, w, 0, 0, w, h)

    when (node.kind) {
      OpticalEffectKind.LUT -> {
        val sz = recipe.activeLutSize
        val flat = recipe.activeLutFlatRgb
        if (sz < 2 || flat.size != sz * sz * sz * 3) return
        val out = FloatArray(3)
        for (i in px.indices) {
          val c = px[i]; val a = (c ushr 24) and 0xFF
          if (a == 0) continue
          val r = ((c ushr 16) and 0xFF) / 255f
          val g = ((c ushr 8) and 0xFF) / 255f
          val b = (c and 0xFF) / 255f
          DarkroomEngine.sampleLutTrilinear(sz, flat, r, g, b, out)
          val nr = ((r + (out[0] - r) * mix) * 255f).roundToInt().coerceIn(0, 255)
          val ng = ((g + (out[1] - g) * mix) * 255f).roundToInt().coerceIn(0, 255)
          val nb = ((b + (out[2] - b) * mix) * 255f).roundToInt().coerceIn(0, 255)
          px[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
      }
      OpticalEffectKind.SPLIT_TONE -> {
        val sHue = node.params["shadowHue"] ?: 220f
        val hHue = node.params["highlightHue"] ?: 38f
        val bal = (node.params["balance"] ?: 0f).coerceIn(-0.4f, 0.4f)
        val sc = ColorLabEngine.hslToArgb(sHue, 0.55f, 0.45f, 255)
        val hc = ColorLabEngine.hslToArgb(hHue, 0.55f, 0.65f, 255)
        for (i in px.indices) {
          val c = px[i]; val a = (c ushr 24) and 0xFF
          if (a == 0) continue
          val r = (c ushr 16) and 0xFF; val g = (c ushr 8) and 0xFF; val b = c and 0xFF
          val lum = ((0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f + bal).coerceIn(0f, 1f)
          val tr = Color.red(sc) * (1f - lum) + Color.red(hc) * lum
          val tg = Color.green(sc) * (1f - lum) + Color.green(hc) * lum
          val tb = Color.blue(sc) * (1f - lum) + Color.blue(hc) * lum
          val amt = mix * 0.42f
          px[i] = (a shl 24) or
            ((r + (tr - r) * amt).roundToInt().coerceIn(0, 255) shl 16) or
            ((g + (tg - g) * amt).roundToInt().coerceIn(0, 255) shl 8) or
            (b + (tb - b) * amt).roundToInt().coerceIn(0, 255)
        }
      }
      OpticalEffectKind.GRAIN -> {
        val sizeFactor = (node.params["size"] ?: 1f).coerceIn(1f, 3f).roundToInt()
        val amp = mix * 38f
        for (y in 0 until h) {
          val gy = y / sizeFactor
          for (x in 0 until w) {
            val gx = x / sizeFactor
            val idx = y * w + x
            val c = px[idx]; val a = (c ushr 24) and 0xFF
            if (a == 0) continue
            var hash = ((gy * 73856093) xor (gx * 19349663) xor -0x61c88647) * -0x61c88647
            hash = hash xor (hash ushr 16)
            val n = ((hash and 0xFFFF) / 65535f - 0.5f) * amp
            px[idx] = (a shl 24) or
              ((((c ushr 16) and 0xFF) + n).roundToInt().coerceIn(0, 255) shl 16) or
              ((((c ushr 8) and 0xFF) + n).roundToInt().coerceIn(0, 255) shl 8) or
              (((c and 0xFF) + n).roundToInt().coerceIn(0, 255))
          }
        }
      }
      OpticalEffectKind.HALATION -> {
        val thresh = (node.params["threshold"] ?: 0.72f).coerceIn(0.4f, 0.96f)
        val glow = FloatArray(w * h)
        for (i in px.indices) {
          val c = px[i]
          val l = (0.2126f * ((c ushr 16) and 0xFF) + 0.7152f * ((c ushr 8) and 0xFF) + 0.0722f * (c and 0xFF)) / 255f
          if (l > thresh) glow[i] = (l - thresh) / (1f - thresh)
        }
        val blur = boxBlurSmall(glow, w, h, 3)
        for (i in px.indices) {
          val c = px[i]; val a = (c ushr 24) and 0xFF
          val g = blur[i] * mix
          if (g <= 0.002f) continue
          val nr = (((c ushr 16) and 0xFF) + g * 120f).roundToInt().coerceIn(0, 255)
          val ng = (((c ushr 8) and 0xFF) + g * 38f).roundToInt().coerceIn(0, 255)
          val nb = ((c and 0xFF) + g * 20f).roundToInt().coerceIn(0, 255)
          px[i] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
      }
      OpticalEffectKind.DIFFUSION -> {
        val snap = px.copyOf()
        val amt = mix * 0.45f
        for (y in 0 until h) {
          for (x in 0 until w) {
            var sr = 0f; var sg = 0f; var sb = 0f; var cnt = 0
            for (ky in -2..2 step 2) {
              val ny = (y + ky).coerceIn(0, h - 1)
              for (kx in -2..2 step 2) {
                val nx = (x + kx).coerceIn(0, w - 1)
                val nb = snap[ny * w + nx]
                sr += (nb ushr 16) and 0xFF; sg += (nb ushr 8) and 0xFF; sb += nb and 0xFF; cnt++
              }
            }
            val idx = y * w + x; val c = snap[idx]; val a = (c ushr 24) and 0xFF
            val r = (c ushr 16) and 0xFF; val g = (c ushr 8) and 0xFF; val b = c and 0xFF
            px[idx] = (a shl 24) or
              ((r + ((sr / cnt) - r) * amt).roundToInt().coerceIn(0, 255) shl 16) or
              ((g + ((sg / cnt) - g) * amt).roundToInt().coerceIn(0, 255) shl 8) or
              (b + ((sb / cnt) - b) * amt).roundToInt().coerceIn(0, 255)
          }
        }
      }
      OpticalEffectKind.VIGNETTE -> {
        val round = (node.params["softness"] ?: 0.65f).coerceIn(0.2f, 1f)
        for (y in 0 until h) {
          val dy = ((y + 0.5f) / h - 0.5f) * 2f
          for (x in 0 until w) {
            val dx = ((x + 0.5f) / w - 0.5f) * 2f
            val e = min(1.4f, hypot(dx, dy))
            val v = (1f - mix * (e * e) * round).coerceIn(0.15f, 1f)
            val idx = y * w + x; val c = px[idx]; val a = (c ushr 24) and 0xFF
            px[idx] = (a shl 24) or
              ((((c ushr 16) and 0xFF) * v).roundToInt().coerceIn(0, 255) shl 16) or
              ((((c ushr 8) and 0xFF) * v).roundToInt().coerceIn(0, 255) shl 8) or
              (((c and 0xFF) * v).roundToInt().coerceIn(0, 255))
          }
        }
      }
      OpticalEffectKind.DIRECTED_LIGHT -> {
        val angleRad = Math.toRadians((node.params["angleDeg"] ?: 35f).toDouble())
        val dx = cos(angleRad).toFloat(); val dy = sin(angleRad).toFloat()
        for (y in 0 until h) {
          val ny = (y + 0.5f) / h - 0.5f
          for (x in 0 until w) {
            val nx = (x + 0.5f) / w - 0.5f
            val proj = (nx * dx + ny * dy + 0.55f).coerceIn(0f, 1f)
            val gain = 1f + mix * (proj - 0.45f) * 0.9f
            val idx = y * w + x; val c = px[idx]; val a = (c ushr 24) and 0xFF
            px[idx] = (a shl 24) or
              ((((c ushr 16) and 0xFF) * gain).roundToInt().coerceIn(0, 255) shl 16) or
              ((((c ushr 8) and 0xFF) * gain).roundToInt().coerceIn(0, 255) shl 8) or
              (((c and 0xFF) * gain).roundToInt().coerceIn(0, 255))
          }
        }
      }
      OpticalEffectKind.INCISION_OF_LIGHT -> {
        // Signature directional razor slit of warm-ivory simulated light across frame
        val angleRad = Math.toRadians((node.params["angleDeg"] ?: 28f).toDouble())
        val center = (node.params["position"] ?: 0.5f).coerceIn(0.05f, 0.95f)
        val width = (node.params["width"] ?: 0.14f).coerceIn(0.02f, 0.45f)
        val nxDir = -sin(angleRad).toFloat()
        val nyDir = cos(angleRad).toFloat()
        val cOff = (center - 0.5f) * 1.1f
        for (y in 0 until h) {
          val py = (y + 0.5f) / h - 0.5f
          for (x in 0 until w) {
            val pxN = (x + 0.5f) / w - 0.5f
            val dist = abs(pxN * nxDir + py * nyDir - cOff)
            val slit = exp(-((dist / width).pow(2)))
            val boost = slit * mix
            if (boost <= 0.004f) continue
            val idx = y * w + x; val c = px[idx]; val a = (c ushr 24) and 0xFF
            val nr = (((c ushr 16) and 0xFF) + boost * 110f).roundToInt().coerceIn(0, 255)
            val ng = (((c ushr 8) and 0xFF) + boost * 96f).roundToInt().coerceIn(0, 255)
            val nb = ((c and 0xFF) + boost * 72f).roundToInt().coerceIn(0, 255)
            px[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
          }
        }
      }
      OpticalEffectKind.CHROMATIC_ABERRATION -> {
        val snap = px.copyOf()
        val shift = mix * max(w, h) * 0.009f
        val cx = w * 0.5f; val cy = h * 0.5f
        for (y in 0 until h) {
          for (x in 0 until w) {
            val idx = y * w + x; val a = (snap[idx] ushr 24) and 0xFF
            val nx = (x - cx) / max(cx, 1f); val ny = (y - cy) / max(cy, 1f)
            val rx = (x + nx * shift).roundToInt().coerceIn(0, w - 1)
            val ry = (y + ny * shift).roundToInt().coerceIn(0, h - 1)
            val bx = (x - nx * shift).roundToInt().coerceIn(0, w - 1)
            val by = (y - ny * shift).roundToInt().coerceIn(0, h - 1)
            px[idx] = (a shl 24) or
              (((snap[ry * w + rx] ushr 16) and 0xFF) shl 16) or
              (((snap[idx] ushr 8) and 0xFF) shl 8) or
              (snap[by * w + bx] and 0xFF)
          }
        }
      }
      OpticalEffectKind.LIGHT_LEAK -> {
        val sideX = (node.params["originX"] ?: 0.08f).coerceIn(0f, 1f)
        val sideY = (node.params["originY"] ?: 0.2f).coerceIn(0f, 1f)
        val hue = node.params["hue"] ?: 18f
        val tintCol = ColorLabEngine.hslToArgb(hue, 0.85f, 0.55f, 255)
        for (y in 0 until h) {
          val ny = (y + 0.5f) / h
          for (x in 0 until w) {
            val nx = (x + 0.5f) / w
            val d = hypot(nx - sideX, ny - sideY)
            val leak = exp(-(d * d) / 0.22f) * mix * 0.65f
            if (leak <= 0.004f) continue
            val idx = y * w + x; val c = px[idx]; val a = (c ushr 24) and 0xFF
            val nr = (((c ushr 16) and 0xFF) + Color.red(tintCol) * leak).roundToInt().coerceIn(0, 255)
            val ng = (((c ushr 8) and 0xFF) + Color.green(tintCol) * leak).roundToInt().coerceIn(0, 255)
            val nb = ((c and 0xFF) + Color.blue(tintCol) * leak).roundToInt().coerceIn(0, 255)
            px[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
          }
        }
      }
    }
    bitmap.setPixels(px, 0, w, 0, 0, w, h)
  }

  /**
   * Preview-only Skeptical Mirror inspection transforms & overlays.
   * STRICT CONTRACT: never called from [renderForExport].
   */
  fun applyPreviewInspectionAids(
    gradedPreview: Bitmap,
    sourceForOverlay: Bitmap,
    recipe: DarkroomDevelopRecipe,
    inspection: SkepticalInspectionState,
  ): Bitmap {
    var cur = gradedPreview.copy(Bitmap.Config.ARGB_8888, true)
    val w = cur.width
    val h = cur.height
    val px = IntArray(w * h)
    cur.getPixels(px, 0, w, 0, 0, w, h)

    if (inspection.neutralBackground) {
      for (i in px.indices) {
        val a = ((px[i] ushr 24) and 0xFF) / 255f
        if (a < 0.99f) {
          val nr = (((px[i] ushr 16) and 0xFF) * a + 128f * (1f - a)).roundToInt().coerceIn(0, 255)
          val ng = (((px[i] ushr 8) and 0xFF) * a + 128f * (1f - a)).roundToInt().coerceIn(0, 255)
          val nb = ((px[i] and 0xFF) * a + 128f * (1f - a)).roundToInt().coerceIn(0, 255)
          px[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
      }
    }

    if (inspection.grayscale) {
      for (i in px.indices) {
        val c = px[i]; val a = (c ushr 24) and 0xFF
        val l = (0.2126f * ((c ushr 16) and 0xFF) + 0.7152f * ((c ushr 8) and 0xFF) + 0.0722f * (c and 0xFF)).roundToInt().coerceIn(0, 255)
        px[i] = (a shl 24) or (l shl 16) or (l shl 8) or l
      }
    }

    if (inspection.sweepHardSideLight) {
      val rad = Math.toRadians(inspection.hardLightAngleDeg.toDouble())
      val dx = cos(rad).toFloat(); val dy = sin(rad).toFloat()
      for (y in 0 until h) {
        val ny = (y + 0.5f) / h - 0.5f
        for (x in 0 until w) {
          val nx = (x + 0.5f) / w - 0.5f
          val edge = (nx * dx + ny * dy + 0.5f).coerceIn(0f, 1f)
          val g = 0.55f + edge * 0.9f
          val idx = y * w + x; val c = px[idx]; val a = (c ushr 24) and 0xFF
          px[idx] = (a shl 24) or
            ((((c ushr 16) and 0xFF) * g).roundToInt().coerceIn(0, 255) shl 16) or
            ((((c ushr 8) and 0xFF) * g).roundToInt().coerceIn(0, 255) shl 8) or
            (((c and 0xFF) * g).roundToInt().coerceIn(0, 255))
        }
      }
    }

    if (inspection.showClipping != ClippingDisplayMode.OFF) {
      for (i in px.indices) {
        val c = px[i]; val a = (c ushr 24) and 0xFF
        if (a < 16) continue
        val r = (c ushr 16) and 0xFF; val g = (c ushr 8) and 0xFF; val b = c and 0xFF
        val shad = (r <= 3 && g <= 3 && b <= 3)
        val high = (r >= 252 && g >= 252 && b >= 252)
        if ((inspection.showClipping == ClippingDisplayMode.SHADOWS || inspection.showClipping == ClippingDisplayMode.BOTH) && shad) {
          px[i] = (0xFF shl 24) or (0x29 shl 16) or (0x79 shl 8) or 0xFF // electric blue shadow clip
        } else if ((inspection.showClipping == ClippingDisplayMode.HIGHLIGHTS || inspection.showClipping == ClippingDisplayMode.BOTH) && high) {
          px[i] = (0xFF shl 24) or (0xFF shl 16) or (0x2A shl 8) or 0x2A // crimson highlight clip
        }
      }
    }

    if (inspection.showAffectedRangeOverlay && recipe.colorRanges.isNotEmpty()) {
      val idxRange = (inspection.activeRangeOverlayIndex ?: 0).coerceIn(0, recipe.colorRanges.lastIndex)
      val range = recipe.colorRanges[idxRange]
      val srcScaled = downscaleExact(sourceForOverlay, w, h)
      val spx = IntArray(w * h)
      srcScaled.getPixels(spx, 0, w, 0, 0, w, h)
      if (srcScaled !== sourceForOverlay && !srcScaled.isRecycled) srcScaled.recycle()
      val rMask = if (range.regionMaskNodes.any { it.enabled }) {
        evaluateComposableMasks(w, h, spx, w, h, 0, 0, range.regionMaskNodes)
      } else null
      val hsl = FloatArray(3)
      for (y in 0 until h) {
        val ny = (y + 0.5f) / h
        for (x in 0 until w) {
          val i = y * w + x
          val nx = (x + 0.5f) / w
          val sp = spx[i]
          val prot = protectionFactor(nx, ny, range.protectedRegions, recipe.protectedPins)
          val rw = colorRangeWeight(((sp ushr 16) and 0xFF).toFloat(), ((sp ushr 8) and 0xFF).toFloat(), (sp and 0xFF).toFloat(), range, hsl) *
            (rMask?.get(i) ?: 1f) * prot
          if (rw > 0.08f) {
            val c = px[i]
            val nr = (((c ushr 16) and 0xFF) * (1f - rw * 0.55f) + 243f * (rw * 0.55f)).roundToInt().coerceIn(0, 255)
            val ng = (((c ushr 8) and 0xFF) * (1f - rw * 0.55f) + 77f * (rw * 0.55f)).roundToInt().coerceIn(0, 255)
            val nb = ((c and 0xFF) * (1f - rw * 0.55f) + 173f * (rw * 0.55f)).roundToInt().coerceIn(0, 255)
            px[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
          }
        }
      }
    }

    cur.setPixels(px, 0, w, 0, 0, w, h)

    if (inspection.mirrored) {
      val m = Matrix().apply { postScale(-1f, 1f, w * 0.5f, h * 0.5f) }
      val flipped = Bitmap.createBitmap(cur, 0, 0, w, h, m, true)
      if (flipped !== cur) { cur.recycle(); cur = flipped }
    }
    if (inspection.thumbnailView) {
      val tw = min(144, cur.width)
      val th = max(16, (cur.height * (tw.toFloat() / cur.width)).roundToInt())
      val small = Bitmap.createScaledBitmap(cur, tw, th, true)
      if (small !== cur) { cur.recycle(); cur = small }
    }
    return cur
  }

  /**
   * M3.7 selective sync: copies ONLY properties explicitly checked in [mask].
   * Crop, local masks, retouching, and subject-specific corrections stay FALSE by default.
   */
  fun applySyncMask(
    source: DarkroomDevelopRecipe,
    target: DarkroomDevelopRecipe,
    mask: SyncPropertyMask = SyncPropertyMask(),
  ): DarkroomDevelopRecipe {
    var g = target.grade
    if (mask.exposureAndWhiteBalance) {
      g = g.copy(exposure = source.grade.exposure, temperature = source.grade.temperature, tint = source.grade.tint)
    }
    if (mask.tonalAndCurves) {
      g = g.copy(
        contrast = source.grade.contrast,
        highlights = source.grade.highlights,
        shadows = source.grade.shadows,
        whites = source.grade.whites,
        blacks = source.grade.blacks,
        dehaze = source.grade.dehaze,
        masterCurve = source.grade.masterCurve,
        redCurve = source.grade.redCurve,
        greenCurve = source.grade.greenCurve,
        blueCurve = source.grade.blueCurve,
      )
    }
    return target.copy(
      grade = g,
      parametricTone = if (mask.tonalAndCurves) source.parametricTone else target.parametricTone,
      threeWayGrade = if (mask.threeWayColorGrade) source.threeWayGrade else target.threeWayGrade,
      colorRanges = if (mask.globalHslRanges) source.colorRanges.map { it.copy(regionMaskNodes = emptyList(), protectedRegions = emptyList()) } else target.colorRanges,
      effectStack = if (mask.opticalEffectsStack) source.effectStack else target.effectStack,
      activeLutName = if (mask.lut) source.activeLutName else target.activeLutName,
      activeLutSize = if (mask.lut) source.activeLutSize else target.activeLutSize,
      activeLutFlatRgb = if (mask.lut) source.activeLutFlatRgb else target.activeLutFlatRgb,
      detail = if (mask.detailCorrections) source.detail else target.detail,
      geometry = if (mask.geometry) source.geometry else target.geometry,
      crop = if (mask.crop) source.crop else target.crop,
      composableMasks = if (mask.localMasks) source.composableMasks else target.composableMasks,
      dodgeBurnStrokes = if (mask.retouching) source.dodgeBurnStrokes else target.dodgeBurnStrokes,
      healCloneStrokes = if (mask.retouching) source.healCloneStrokes else target.healCloneStrokes,
      protectedPins = if (mask.subjectCorrections) source.protectedPins else target.protectedPins,
      dissectionParams = if (mask.subjectCorrections) source.dissectionParams else target.dissectionParams,
    )
  }

  fun applyFinishPreset(recipe: DarkroomDevelopRecipe, finish: PhotoFinishPreset): DarkroomDevelopRecipe =
    recipe.copy(
      effectStack = finish.effects,
      threeWayGrade = finish.colorGrade,
      grade = recipe.grade.copy(masterCurve = finish.masterCurve),
      activeLutName = finish.lutName,
      activeLutSize = finish.lutSize,
      activeLutFlatRgb = finish.lutDataFlatRgb,
    )

  private fun evaluateProtectedPins(source: Bitmap, graded: Bitmap, pins: List<ProtectedSamplePin>): List<ProtectedPinReport> {
    if (pins.isEmpty() || source.isRecycled || graded.isRecycled) return emptyList()
    return pins.map { pin ->
      val sx = (pin.normX.coerceIn(0f, 1f) * (source.width - 1)).roundToInt()
      val sy = (pin.normY.coerceIn(0f, 1f) * (source.height - 1)).roundToInt()
      val gx = (pin.normX.coerceIn(0f, 1f) * (graded.width - 1)).roundToInt()
      val gy = (pin.normY.coerceIn(0f, 1f) * (graded.height - 1)).roundToInt()
      val base = source.getPixel(sx, sy)
      val cur = graded.getPixel(gx, gy)
      val dr = Color.red(cur) - Color.red(base)
      val dg = Color.green(cur) - Color.green(base)
      val db = Color.blue(cur) - Color.blue(base)
      // Scaled Euclidean RGB approximation for fast drift alert
      val de = sqrt((dr * dr * 0.30f + dg * dg * 0.59f + db * db * 0.11f)) * 0.5f
      ProtectedPinReport(pin, base, cur, de, de > pin.toleranceDeltaE)
    }
  }

  private fun boxBlurSmall(src: FloatArray, w: Int, h: Int, rad: Int): FloatArray {
    val out = FloatArray(src.size)
    for (y in 0 until h) {
      for (x in 0 until w) {
        var sum = 0f; var cnt = 0
        for (ky in -rad..rad) {
          val ny = (y + ky).coerceIn(0, h - 1)
          for (kx in -rad..rad) {
            sum += src[ny * w + (x + kx).coerceIn(0, w - 1)]
            cnt++
          }
        }
        out[y * w + x] = sum / max(1, cnt)
      }
    }
    return out
  }

  private fun downscaleBounded(source: Bitmap, maxEdge: Int): Bitmap {
    val longest = max(source.width, source.height)
    if (longest <= maxEdge) return source
    val s = maxEdge.toFloat() / longest
    return Bitmap.createScaledBitmap(source, max(1, (source.width * s).roundToInt()), max(1, (source.height * s).roundToInt()), true)
  }

  private fun downscaleExact(source: Bitmap, w: Int, h: Int): Bitmap =
    if (source.width == w && source.height == h) source else Bitmap.createScaledBitmap(source, w, h, true)

  private fun rgbToHsl(r255: Float, g255: Float, b255: Float, out: FloatArray) {
    val r = (r255 / 255f).coerceIn(0f, 1f)
    val g = (g255 / 255f).coerceIn(0f, 1f)
    val b = (b255 / 255f).coerceIn(0f, 1f)
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val d = maxC - minC
    val l = (maxC + minC) * 0.5f
    val s = if (d < 1e-5f) 0f else if (l > 0.5f) d / (2f - maxC - minC).coerceAtLeast(1e-5f) else d / (maxC + minC).coerceAtLeast(1e-5f)
    val h = if (d < 1e-5f) 0f else when (maxC) {
      r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
      g -> ((b - r) / d + 2f) * 60f
      else -> ((r - g) / d + 4f) * 60f
    }
    out[0] = (h + 360f) % 360f
    out[1] = s.coerceIn(0f, 1f)
    out[2] = l.coerceIn(0f, 1f)
  }
}
