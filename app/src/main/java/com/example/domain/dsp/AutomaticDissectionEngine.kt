package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import com.example.domain.model.MaskOp
import com.example.domain.model.SegmentationMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class DissectionBatchInput(
  val id: String,
  val name: String,
  val bitmapLoader: suspend () -> Bitmap?,
)

data class DissectionBatchItemResult(
  val id: String,
  val name: String,
  val matte: MaskOp.AlphaMatte? = null,
  val isolatedAssetSha256: String? = null,
  val error: String? = null,
) {
  val isSuccess: Boolean get() = matte != null && error == null
}

/**
 * Pure offline heuristic subject isolation & color-key matte extractor.
 * Never makes network calls or requires Play Services downloads; labeled honestly as
 * SegmentationMode.OFFLINE_SUBJECT or SegmentationMode.COLOR_KEY.
 */
object AutomaticDissectionEngine {

  const val OFFLINE_MODEL_LIMITATION_NOTE =
    "Offline heuristic matting engine (no cloud/proprietary neural model). Excels on clean contrast subjects; fine hair, wispy fur, lace, and translucent glass may require Foreground/Background scribble hints, fringe decontamination, or manual brush refinement."

  suspend fun generateMatte(
    source: Bitmap,
    mode: SegmentationMode,
    tolerance: Float = 38f,
    feather: Float = 2f,
    refineEdges: Boolean = true,
  ): MaskOp.AlphaMatte =
    generateRefinedMatte(
      source = source,
      mode = mode,
      tolerance = tolerance,
      options = com.example.domain.model.DissectionRefineOptions(
        featherPx = feather,
        guidedRadius = if (refineEdges) 4 else 0,
      ),
    )

  suspend fun generateRefinedMatte(
    source: Bitmap,
    mode: SegmentationMode,
    tolerance: Float = 38f,
    options: com.example.domain.model.DissectionRefineOptions = com.example.domain.model.DissectionRefineOptions(),
  ): MaskOp.AlphaMatte =
    withContext(Dispatchers.Default) {
      coroutineContext.ensureActive()
      val targetMaxEdge = 384
      val scale = minOf(1f, targetMaxEdge.toFloat() / max(source.width, source.height).coerceAtLeast(1))
      val gw = max(16, (source.width * scale).roundToInt())
      val gh = max(16, (source.height * scale).roundToInt())
      val scaled = if (gw != source.width || gh != source.height) {
        Bitmap.createScaledBitmap(source, gw, gh, true)
      } else {
        source
      }

      try {
        val pixels = IntArray(gw * gh)
        scaled.getPixels(pixels, 0, gw, 0, 0, gw, gh)

        val alphaFloat =
          when (mode) {
            SegmentationMode.OFFLINE_SUBJECT -> computeHeuristicSubjectAlpha(pixels, gw, gh)
            SegmentationMode.COLOR_KEY -> computeColorKeyAlpha(pixels, gw, gh, tolerance)
            SegmentationMode.MANUAL -> FloatArray(gw * gh) { idx -> ((pixels[idx] ushr 24) and 0xFF) / 255f }
          }

        // Apply E03 foreground / background scribble guidance if provided
        if (options.scribbles.isNotEmpty()) {
          applyScribbleGuidance(pixels, alphaFloat, gw, gh, options.scribbles)
        }

        coroutineContext.ensureActive()
        val guided = if (options.guidedRadius > 0) {
          applyFastGuidedFilter(pixels, alphaFloat, gw, gh, options.guidedRadius.coerceIn(1, 8), options.guidedEps.coerceIn(0.0005f, 0.1f))
        } else {
          alphaFloat
        }

        val morphed = if (options.erodeDilatePx != 0) {
          applyErodeDilate(guided, gw, gh, options.erodeDilatePx.coerceIn(-8, 8))
        } else {
          guided
        }

        val refined = if (options.featherPx > 0.25f) {
          applyEdgeRefinement(pixels, morphed, gw, gh, feather = options.featherPx.coerceIn(0f, 8f))
        } else {
          morphed
        }

        val alphaBytes = ByteArray(gw * gh) { i ->
          (refined[i].coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255).toByte()
        }

        MaskOp.AlphaMatte(
          mode = mode,
          alphaBytesBase64 = Base64.encodeToString(alphaBytes, Base64.NO_WRAP),
          width = gw,
          height = gh,
        )
      } finally {
        if (scaled !== source && !scaled.isRecycled) {
          scaled.recycle()
        }
      }
    }

  /**
   * Decontaminates background color fringe on semi-transparent boundary pixels by
   * estimating border background hue and unmixing it from RGB according to alpha.
   */
  fun applyColorFringeDecontamination(bitmap: Bitmap, strength: Float): Bitmap {
    val s = strength.coerceIn(0f, 1f)
    if (s <= 0.01f) return bitmap
    val w = bitmap.width
    val h = bitmap.height
    val px = IntArray(w * h)
    bitmap.getPixels(px, 0, w, 0, 0, w, h)

    // Estimate bg color from transparent / edge-most pixels
    var bgR = 0f; var bgG = 0f; var bgB = 0f; var cnt = 0f
    for (y in 0 until h) {
      for (x in 0 until w) {
        val isBorder = y == 0 || y == h - 1 || x == 0 || x == w - 1
        val c = px[y * w + x]
        val a = (c ushr 24) and 0xFF
        if (isBorder || a < 24) {
          bgR += Color.red(c); bgG += Color.green(c); bgB += Color.blue(c); cnt += 1f
        }
      }
    }
    if (cnt > 0f) {
      bgR /= cnt; bgG /= cnt; bgB /= cnt
    }
    for (i in px.indices) {
      val c = px[i]
      val aInt = (c ushr 24) and 0xFF
      if (aInt in 8..240) {
        val a = (aInt / 255f).coerceAtLeast(0.18f)
        val r = Color.red(c).toFloat()
        val g = Color.green(c).toFloat()
        val b = Color.blue(c).toFloat()
        val ur = ((r - (1f - a) * bgR) / a).coerceIn(0f, 255f)
        val ug = ((g - (1f - a) * bgG) / a).coerceIn(0f, 255f)
        val ub = ((b - (1f - a) * bgB) / a).coerceIn(0f, 255f)
        val mix = s * (1f - a)
        val fr = (r + (ur - r) * mix).roundToInt().coerceIn(0, 255)
        val fg = (g + (ug - g) * mix).roundToInt().coerceIn(0, 255)
        val fb = (b + (ub - b) * mix).roundToInt().coerceIn(0, 255)
        px[i] = (aInt shl 24) or (fr shl 16) or (fg shl 8) or fb
      }
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(px, 0, w, 0, 0, w, h)
    }
  }

  /** Renders a high-contrast grayscale mask-only inspection bitmap for edge QC. */
  fun renderMaskPreviewBitmap(source: Bitmap, maskOps: List<MaskOp>): Bitmap {
    val mask = DissectionEngine.buildMaskBitmap(source.width, source.height, maskOps)
    val w = mask.width
    val h = mask.height
    val px = IntArray(w * h)
    mask.getPixels(px, 0, w, 0, 0, w, h)
    mask.recycle()
    for (i in px.indices) {
      val a = (px[i] ushr 24) and 0xFF
      px[i] = (255 shl 24) or (a shl 16) or (a shl 8) or a
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(px, 0, w, 0, 0, w, h)
    }
  }

  private fun applyScribbleGuidance(
    pixels: IntArray,
    alpha: FloatArray,
    w: Int,
    h: Int,
    scribbles: List<com.example.domain.model.DissectionScribblePoint>,
  ) {
    // Hard pin scribble seeds & pull similar local colors toward foreground/background
    val fgColors = mutableListOf<Int>()
    val bgColors = mutableListOf<Int>()
    for (sc in scribbles) {
      val cx = (sc.x.coerceIn(0f, 1f) * (w - 1)).roundToInt()
      val cy = (sc.y.coerceIn(0f, 1f) * (h - 1)).roundToInt()
      val r = max(2, (sc.radiusFraction.coerceIn(0.01f, 0.2f) * min(w, h)).roundToInt())
      val r2 = r * r
      val sample = pixels[cy * w + cx]
      if (sc.isForeground) fgColors += sample else bgColors += sample
      for (dy in -r..r) {
        val ny = cy + dy
        if (ny !in 0 until h) continue
        for (dx in -r..r) {
          val nx = cx + dx
          if (nx !in 0 until w || dx * dx + dy * dy > r2) continue
          alpha[ny * w + nx] = if (sc.isForeground) 1f else 0f
        }
      }
    }
    if (fgColors.isEmpty() && bgColors.isEmpty()) return
    for (i in pixels.indices) {
      val p = pixels[i]
      val r = Color.red(p); val g = Color.green(p); val b = Color.blue(p)
      val dFg = fgColors.minOfOrNull { c ->
        val dr = r - Color.red(c); val dg = g - Color.green(c); val db = b - Color.blue(c)
        sqrt((dr * dr + dg * dg + db * db).toFloat())
      } ?: 255f
      val dBg = bgColors.minOfOrNull { c ->
        val dr = r - Color.red(c); val dg = g - Color.green(c); val db = b - Color.blue(c)
        sqrt((dr * dr + dg * dg + db * db).toFloat())
      } ?: 255f
      val bias = ((dBg - dFg) / 90f).coerceIn(-0.45f, 0.45f)
      alpha[i] = (alpha[i] + bias).coerceIn(0f, 1f)
    }
  }

  private fun applyFastGuidedFilter(
    pixels: IntArray,
    alpha: FloatArray,
    w: Int,
    h: Int,
    radius: Int,
    eps: Float,
  ): FloatArray {
    val n = w * h
    val guide = FloatArray(n) { i ->
      val p = pixels[i]
      (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)) / 255f
    }
    val meanI = boxBlurFloat(guide, w, h, radius)
    val meanP = boxBlurFloat(alpha, w, h, radius)
    val ii = FloatArray(n) { guide[it] * guide[it] }
    val ip = FloatArray(n) { guide[it] * alpha[it] }
    val corrI = boxBlurFloat(ii, w, h, radius)
    val corrIp = boxBlurFloat(ip, w, h, radius)
    val aCoef = FloatArray(n)
    val bCoef = FloatArray(n)
    for (i in 0 until n) {
      val varI = (corrI[i] - meanI[i] * meanI[i]).coerceAtLeast(0f)
      val covIp = corrIp[i] - meanI[i] * meanP[i]
      aCoef[i] = covIp / (varI + eps)
      bCoef[i] = meanP[i] - aCoef[i] * meanI[i]
    }
    val meanA = boxBlurFloat(aCoef, w, h, radius)
    val meanB = boxBlurFloat(bCoef, w, h, radius)
    return FloatArray(n) { i -> (meanA[i] * guide[i] + meanB[i]).coerceIn(0f, 1f) }
  }

  private fun applyErodeDilate(alpha: FloatArray, w: Int, h: Int, steps: Int): FloatArray {
    val isDilate = steps > 0
    val rad = kotlin.math.abs(steps).coerceIn(1, 8)
    val out = FloatArray(alpha.size)
    for (y in 0 until h) {
      for (x in 0 until w) {
        var extreme = alpha[y * w + x]
        for (ky in -rad..rad) {
          val ny = (y + ky).coerceIn(0, h - 1)
          for (kx in -rad..rad) {
            val nx = (x + kx).coerceIn(0, w - 1)
            val v = alpha[ny * w + nx]
            extreme = if (isDilate) max(extreme, v) else min(extreme, v)
          }
        }
        out[y * w + x] = extreme
      }
    }
    return out
  }

  suspend fun runBatchQueue(
    items: List<DissectionBatchInput>,
    mode: SegmentationMode,
    tolerance: Float = 38f,
    feather: Float = 2f,
    refineEdges: Boolean = true,
    onProgress: (done: Int, total: Int, currentName: String) -> Unit,
    onSaveIsolatedAsset: (suspend (name: String, isolatedBitmap: Bitmap) -> String)? = null,
  ): List<DissectionBatchItemResult> =
    withContext(Dispatchers.Default) {
      val results = mutableListOf<DissectionBatchItemResult>()
      items.forEachIndexed { idx, item ->
        coroutineContext.ensureActive()
        onProgress(idx + 1, items.size, item.name)
        var loadedBmp: Bitmap? = null
        try {
          loadedBmp = item.bitmapLoader()
          if (loadedBmp == null || loadedBmp.isRecycled) {
            results += DissectionBatchItemResult(item.id, item.name, error = "Could not load source image.")
          } else {
            val matte = generateMatte(loadedBmp, mode, tolerance, feather, refineEdges)
            val assetSha =
              if (onSaveIsolatedAsset != null) {
                val isolated = renderIsolatedBitmap(loadedBmp, listOf(matte))
                try {
                  onSaveIsolatedAsset(item.name, isolated)
                } finally {
                  if (!isolated.isRecycled) isolated.recycle()
                }
              } else null
            results += DissectionBatchItemResult(
              id = item.id,
              name = item.name,
              matte = matte,
              isolatedAssetSha256 = assetSha,
            )
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          results += DissectionBatchItemResult(item.id, item.name, error = t.message ?: "Processing error")
        } finally {
          if (loadedBmp != null && !loadedBmp.isRecycled) {
            loadedBmp.recycle()
          }
        }
      }
      results
    }

  fun renderIsolatedBitmap(source: Bitmap, maskOps: List<MaskOp>): Bitmap {
    return DissectionEngine.applyDissectionAndMaterial(
      source = source,
      ops = maskOps,
      treatment = com.example.domain.model.MaterialTreatmentState(),
    )
  }

  private fun computeHeuristicSubjectAlpha(pixels: IntArray, w: Int, h: Int): FloatArray {
    // Convert pixels to lightweight perceptual Lab-like coords [L*, a*, b*]
    val n = w * h
    val lArr = FloatArray(n)
    val aArr = FloatArray(n)
    val bArr = FloatArray(n)
    for (i in 0 until n) {
      val p = pixels[i]
      val r = ((p ushr 16) and 0xFF) / 255f
      val g = ((p ushr 8) and 0xFF) / 255f
      val b = (p and 0xFF) / 255f
      val luma = 0.299f * r + 0.587f * g + 0.114f * b
      lArr[i] = luma * 100f
      aArr[i] = (r - g) * 100f
      bArr[i] = ((r + g) * 0.5f - b) * 100f
    }

    // Estimate 4 edge-strip clusters (top, bottom, left, right border priors)
    val borderSamplesL = FloatArray(4)
    val borderSamplesA = FloatArray(4)
    val borderSamplesB = FloatArray(4)
    val borderCounts = IntArray(4)

    fun accumBorder(slot: Int, idx: Int) {
      borderSamplesL[slot] += lArr[idx]
      borderSamplesA[slot] += aArr[idx]
      borderSamplesB[slot] += bArr[idx]
      borderCounts[slot]++
    }

    val ring = max(2, min(w, h) / 18)
    for (y in 0 until h) {
      for (x in 0 until w) {
        val idx = y * w + x
        when {
          y < ring -> accumBorder(0, idx)
          y >= h - ring -> accumBorder(1, idx)
          x < ring -> accumBorder(2, idx)
          x >= w - ring -> accumBorder(3, idx)
        }
      }
    }
    for (s in 0 until 4) {
      val c = borderCounts[s].coerceAtLeast(1)
      borderSamplesL[s] /= c
      borderSamplesA[s] /= c
      borderSamplesB[s] /= c
    }

    // Compute foreground/center color centroid weighted by center Gaussian
    var fgL = 0f
    var fgA = 0f
    var fgB = 0f
    var fgW = 0f
    val cx = (w - 1) * 0.5f
    val cy = (h - 1) * 0.5f
    val rx = max(1f, w * 0.34f)
    val ry = max(1f, h * 0.34f)

    for (y in 0 until h) {
      val dy = (y - cy) / ry
      for (x in 0 until w) {
        val dx = (x - cx) / rx
        val idx = y * w + x
        val centerPrior = exp(-0.5f * (dx * dx + dy * dy))
        var minBgDist = Float.MAX_VALUE
        for (s in 0 until 4) {
          val dl = lArr[idx] - borderSamplesL[s]
          val da = aArr[idx] - borderSamplesA[s]
          val db = bArr[idx] - borderSamplesB[s]
          val d = sqrt(dl * dl * 0.7f + da * da + db * db)
          if (d < minBgDist) minBgDist = d
        }
        val weight = centerPrior * (minBgDist / 45f).coerceIn(0f, 1.5f)
        fgL += lArr[idx] * weight
        fgA += aArr[idx] * weight
        fgB += bArr[idx] * weight
        fgW += weight
      }
    }
    if (fgW > 0.001f) {
      fgL /= fgW
      fgA /= fgW
      fgB /= fgW
    }

    // Initial probability field
    var prob = FloatArray(n)
    for (y in 0 until h) {
      val dy = (y - cy) / max(1f, h * 0.48f)
      for (x in 0 until w) {
        val dx = (x - cx) / max(1f, w * 0.48f)
        val idx = y * w + x
        val srcAlpha = ((pixels[idx] ushr 24) and 0xFF) / 255f
        if (srcAlpha < 0.05f) {
          prob[idx] = 0f
          continue
        }
        var bgDist = Float.MAX_VALUE
        for (s in 0 until 4) {
          val dl = lArr[idx] - borderSamplesL[s]
          val da = aArr[idx] - borderSamplesA[s]
          val db = bArr[idx] - borderSamplesB[s]
          val d = sqrt(dl * dl * 0.65f + da * da + db * db)
          if (d < bgDist) bgDist = d
        }
        val fgDl = lArr[idx] - fgL
        val fgDa = aArr[idx] - fgA
        val fgDb = bArr[idx] - fgB
        val fgDist = sqrt(fgDl * fgDl * 0.65f + fgDa * fgDa + fgDb * fgDb)

        val spatialBoost = exp(-0.45f * (dx * dx + dy * dy)) * 18f
        val score = (bgDist + spatialBoost) - fgDist * 0.85f
        val p = 1f / (1f + exp(-score / 12f))
        prob[idx] = (p * srcAlpha).coerceIn(0f, 1f)
      }
    }

    // Iterative bilateral spatial-color smoothing (3 passes) to close subject holes cleanly
    val tmp = FloatArray(n)
    repeat(3) {
      for (y in 0 until h) {
        for (x in 0 until w) {
          val idx = y * w + x
          val l0 = lArr[idx]
          val a0 = aArr[idx]
          val b0 = bArr[idx]
          var sum = 0f
          var wSum = 0f
          for (ky in -1..1) {
            val ny = (y + ky).coerceIn(0, h - 1)
            for (kx in -1..1) {
              val nx = (x + kx).coerceIn(0, w - 1)
              val nIdx = ny * w + nx
              val dl = lArr[nIdx] - l0
              val da = aArr[nIdx] - a0
              val db = bArr[nIdx] - b0
              val colorSim = exp(-(dl * dl + da * da + db * db) / 420f)
              val wt = if (kx == 0 && ky == 0) 2f else colorSim
              sum += prob[nIdx] * wt
              wSum += wt
            }
          }
          val smoothed = sum / wSum.coerceAtLeast(1e-4f)
          // Mild contrast pull toward 0 or 1
          tmp[idx] = smoothstep(0.28f, 0.72f, smoothed)
        }
      }
      System.arraycopy(tmp, 0, prob, 0, n)
    }

    return prob
  }

  private fun computeColorKeyAlpha(
    pixels: IntArray,
    w: Int,
    h: Int,
    tolerance: Float,
  ): FloatArray {
    // Average the 4 corner pixels as key background color
    val corners = intArrayOf(
      pixels[0],
      pixels[w - 1],
      pixels[(h - 1) * w],
      pixels[h * w - 1],
    )
    var cr = 0f
    var cg = 0f
    var cb = 0f
    corners.forEach { c ->
      cr += Color.red(c)
      cg += Color.green(c)
      cb += Color.blue(c)
    }
    cr /= 4f
    cg /= 4f
    cb /= 4f

    val tol = tolerance.coerceIn(4f, 180f)
    val soft = max(6f, tol * 0.35f)
    val out = FloatArray(w * h)
    for (i in pixels.indices) {
      val p = pixels[i]
      val srcA = ((p ushr 24) and 0xFF) / 255f
      val dr = Color.red(p) - cr
      val dg = Color.green(p) - cg
      val db = Color.blue(p) - cb
      val dist = sqrt(dr * dr + dg * dg + db * db)
      val alpha = smoothstep(tol - soft * 0.5f, tol + soft, dist)
      out[i] = (alpha * srcA).coerceIn(0f, 1f)
    }
    return out
  }

  private fun applyEdgeRefinement(
    pixels: IntArray,
    alpha: FloatArray,
    w: Int,
    h: Int,
    feather: Float,
  ): FloatArray {
    val rad = feather.roundToInt().coerceIn(0, 6)
    val blurred = if (rad > 0) boxBlurFloat(alpha, w, h, rad) else alpha
    val out = FloatArray(w * h)
    for (i in pixels.indices) {
      val a = alpha[i]
      val b = blurred[i]
      // Preserve crisp interiors while softening boundary band
      val isEdge = a in 0.05f..0.95f || abs(a - b) > 0.08f
      out[i] = if (isEdge) b else a
    }
    return out
  }

  private fun boxBlurFloat(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
    if (radius <= 0) return src
    val out = FloatArray(src.size)
    for (y in 0 until h) {
      for (x in 0 until w) {
        var sum = 0f
        var count = 0
        for (ky in -radius..radius) {
          val ny = (y + ky).coerceIn(0, h - 1)
          for (kx in -radius..radius) {
            val nx = (x + kx).coerceIn(0, w - 1)
            sum += src[ny * w + nx]
            count++
          }
        }
        out[y * w + x] = sum / count.coerceAtLeast(1)
      }
    }
    return out
  }

  private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val denom = (edge1 - edge0).coerceAtLeast(1e-5f)
    val t = ((x - edge0) / denom).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
  }
}
