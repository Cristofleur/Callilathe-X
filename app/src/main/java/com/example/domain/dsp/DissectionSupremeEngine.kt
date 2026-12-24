package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import com.example.domain.model.BackgroundProofMode
import com.example.domain.model.BulkDissectionItemState
import com.example.domain.model.BulkDissectionStatus
import com.example.domain.model.DissectionRefineOptions
import com.example.domain.model.DissectionSupremeParams
import com.example.domain.model.MaskOp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DissectionSupremeResult(
  val matte: MaskOp.AlphaMatte,
  val isolatedBitmap: Bitmap,
  val shadowLayerBitmap: Bitmap?,
  val uncertainPixelFraction: Float,
  val methodLabel: String,
)

/**
 * M3.4 Dissection Supreme — extends [AutomaticDissectionEngine] & [DissectionEngine]
 * with honest offline heuristic matting, uncertain-edge band visualization, editable
 * separated shadow layer, multiple background proofs, and retryable bulk queues.
 */
object DissectionSupremeEngine {

  const val HONEST_METHOD_DISCLOSURE =
    "Offline heuristic matting engine (guided filter + color-key / border-prior model). Not a neural semantic segmentation AI. Fine hair, lace, jewelry holes, glass, and low-contrast edges may require FG/BG scribbles, edge shift, decontamination, or manual brush refinement."

  suspend fun runSupremeDissection(
    source: Bitmap,
    params: DissectionSupremeParams,
    manualOps: List<MaskOp> = emptyList(),
  ): DissectionSupremeResult = withContext(Dispatchers.Default) {
    coroutineContext.ensureActive()
    val refineOpts = DissectionRefineOptions(
      scribbles = params.scribbles,
      guidedRadius = (params.smoothness * 6f).roundToInt().coerceIn(0, 8),
      guidedEps = (0.002f + (1f - params.smoothness) * 0.04f).coerceIn(0.0005f, 0.1f),
      erodeDilatePx = params.edgeShiftPx.coerceIn(-8, 8),
      featherPx = params.featherPx.coerceIn(0f, 12f),
      decontaminateStrength = params.decontaminateStrength.coerceIn(0f, 1f),
    )

    val rawMatte = AutomaticDissectionEngine.generateRefinedMatte(
      source = source,
      mode = params.mode,
      tolerance = params.colorKeyTolerance,
      options = refineOpts,
    )

    // Preserve source partial alpha for translucent glass/lace when requested
    val finalMatte = if (params.preservePartialAlpha) {
      combineWithSourceAlpha(source, rawMatte)
    } else rawMatte

    val combinedOps = listOf(finalMatte) + manualOps
    val isolatedRaw = DissectionEngine.applyDissectionAndMaterial(
      source = source,
      ops = combinedOps,
      treatment = com.example.domain.model.MaterialTreatmentState(),
    )
    val decontaminated = if (params.decontaminateStrength > 0.02f) {
      AutomaticDissectionEngine.applyColorFringeDecontamination(isolatedRaw, params.decontaminateStrength)
        .also { if (it !== isolatedRaw && !isolatedRaw.isRecycled) isolatedRaw.recycle() }
    } else isolatedRaw

    val uncertainFrac = computeUncertainFraction(finalMatte, params.uncertainBandLow, params.uncertainBandHigh)
    val shadowLayer = if (params.extractShadowLayer) {
      extractSeparateShadowLayer(source, finalMatte, params)
    } else null

    DissectionSupremeResult(
      matte = finalMatte,
      isolatedBitmap = decontaminated,
      shadowLayerBitmap = shadowLayer,
      uncertainPixelFraction = uncertainFrac,
      methodLabel = "${params.mode.label} · Heuristic (Offline)",
    )
  }

  /** Renders the cutout against Ivory, Black, Poison Gold, Neutral Gray, Checker, Mask, or Uncertain Band. */
  fun renderBackgroundProof(
    isolated: Bitmap,
    matte: MaskOp.AlphaMatte?,
    mode: BackgroundProofMode,
    customBgArgb: Int = 0xFF282032.toInt(),
    uncertainLow: Float = 0.12f,
    uncertainHigh: Float = 0.88f,
    shadowLayer: Bitmap? = null,
  ): Bitmap {
    val w = isolated.width.coerceAtLeast(1)
    val h = isolated.height.coerceAtLeast(1)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val px = IntArray(w * h)
    val isoPx = IntArray(w * h)
    isolated.getPixels(isoPx, 0, w, 0, 0, w, h)

    if (mode == BackgroundProofMode.MASK_GRAYSCALE) {
      for (i in isoPx.indices) {
        val a = (isoPx[i] ushr 24) and 0xFF
        px[i] = (0xFF shl 24) or (a shl 16) or (a shl 8) or a
      }
      out.setPixels(px, 0, w, 0, 0, w, h)
      return out
    }

    if (mode == BackgroundProofMode.UNCERTAIN_BAND) {
      val low = (uncertainLow.coerceIn(0.01f, 0.49f) * 255f).roundToInt()
      val high = (uncertainHigh.coerceIn(0.51f, 0.99f) * 255f).roundToInt()
      for (i in isoPx.indices) {
        val a = (isoPx[i] ushr 24) and 0xFF
        px[i] = when {
          a in low..high -> 0xFFF34DAD.toInt() // uncertain edge band highlight
          a > high -> 0xFFFFFFFF.toInt()
          else -> 0xFF14101A.toInt()
        }
      }
      out.setPixels(px, 0, w, 0, 0, w, h)
      return out
    }

    val solidBg = when (mode) {
      BackgroundProofMode.IVORY -> 0xFFF3ECE0.toInt()
      BackgroundProofMode.BLACK -> 0xFF060508.toInt()
      BackgroundProofMode.POISON_GOLD -> 0xFFC5B159.toInt()
      BackgroundProofMode.NEUTRAL_GRAY -> 0xFF808080.toInt()
      BackgroundProofMode.CUSTOM -> customBgArgb
      else -> 0xFF18141E.toInt()
    }
    val shPx = if (shadowLayer != null && shadowLayer.width == w && shadowLayer.height == h) {
      IntArray(w * h).also { shadowLayer.getPixels(it, 0, w, 0, 0, w, h) }
    } else null

    val tile = max(8, min(w, h) / 16)
    for (y in 0 until h) {
      for (x in 0 until w) {
        val i = y * w + x
        var bg = if (mode == BackgroundProofMode.TRANSPARENT_CHECKER) {
          if (((x / tile) + (y / tile)) % 2 == 0) 0xFF2B2732.toInt() else 0xFF191620.toInt()
        } else solidBg

        // Composite separate shadow layer underneath subject
        if (shPx != null) {
          bg = alphaOver(shPx[i], bg)
        }
        px[i] = alphaOver(isoPx[i], bg)
      }
    }
    out.setPixels(px, 0, w, 0, 0, w, h)
    return out
  }

  /**
   * Safe bulk dissection queue supporting per-item masks, retries, cancellation,
   * and isolated item-level error reporting (never crashes the whole batch).
   */
  suspend fun runBulkQueueWithRetries(
    inputs: List<DissectionBatchInput>,
    params: DissectionSupremeParams,
    maxRetries: Int = 1,
    onStateUpdate: (List<BulkDissectionItemState>) -> Unit,
  ): List<BulkDissectionItemState> = withContext(Dispatchers.Default) {
    val states = inputs.map { BulkDissectionItemState(id = it.id, name = it.name) }.toMutableList()
    onStateUpdate(states.toList())

    for (idx in inputs.indices) {
      try {
        coroutineContext.ensureActive()
      } catch (ce: CancellationException) {
        for (j in idx until states.size) {
          if (states[j].status == BulkDissectionStatus.PENDING || states[j].status == BulkDissectionStatus.RUNNING) {
            states[j] = states[j].copy(status = BulkDissectionStatus.CANCELLED)
          }
        }
        onStateUpdate(states.toList())
        throw ce
      }

      val item = inputs[idx]
      var attempt = 0
      var succeeded = false
      var lastErr: String? = null
      while (attempt <= maxRetries && !succeeded) {
        states[idx] = states[idx].copy(status = BulkDissectionStatus.RUNNING, retryCount = attempt, error = null)
        onStateUpdate(states.toList())
        var bmp: Bitmap? = null
        try {
          bmp = item.bitmapLoader()
          if (bmp == null || bmp.isRecycled) {
            error("Source image could not be decoded.")
          }
          val res = runSupremeDissection(bmp, params)
          res.isolatedBitmap.recycle()
          res.shadowLayerBitmap?.recycle()
          states[idx] = states[idx].copy(
            status = BulkDissectionStatus.SUCCEEDED,
            retryCount = attempt,
            maskMatte = res.matte,
            error = null,
          )
          succeeded = true
        } catch (ce: CancellationException) {
          states[idx] = states[idx].copy(status = BulkDissectionStatus.CANCELLED)
          onStateUpdate(states.toList())
          throw ce
        } catch (t: Throwable) {
          lastErr = t.message ?: "Dissection error"
          attempt++
        } finally {
          if (bmp != null && !bmp.isRecycled) bmp.recycle()
        }
      }
      if (!succeeded) {
        states[idx] = states[idx].copy(
          status = BulkDissectionStatus.FAILED,
          retryCount = (attempt - 1).coerceAtLeast(0),
          error = lastErr ?: "Failed after retries",
        )
      }
      onStateUpdate(states.toList())
    }
    states.toList()
  }

  private fun combineWithSourceAlpha(source: Bitmap, matte: MaskOp.AlphaMatte): MaskOp.AlphaMatte {
    val scaled = if (source.width == matte.width && source.height == matte.height) source
    else Bitmap.createScaledBitmap(source, matte.width, matte.height, true)
    val bytes = Base64.decode(matte.alphaBytesBase64, Base64.DEFAULT)
    val px = IntArray(matte.width * matte.height)
    scaled.getPixels(px, 0, matte.width, 0, 0, matte.width, matte.height)
    if (scaled !== source && !scaled.isRecycled) scaled.recycle()

    var hasPartialSourceAlpha = false
    for (p in px) {
      val a = (p ushr 24) and 0xFF
      if (a < 250) { hasPartialSourceAlpha = true; break }
    }
    if (!hasPartialSourceAlpha) return matte
    val outBytes = ByteArray(bytes.size) { i ->
      val ma = bytes[i].toInt() and 0xFF
      val sa = (px[i] ushr 24) and 0xFF
      ((ma * sa) / 255).coerceIn(0, 255).toByte()
    }
    return matte.copy(alphaBytesBase64 = Base64.encodeToString(outBytes, Base64.NO_WRAP))
  }

  private fun computeUncertainFraction(matte: MaskOp.AlphaMatte, low: Float, high: Float): Float {
    val bytes = runCatching { Base64.decode(matte.alphaBytesBase64, Base64.DEFAULT) }.getOrNull() ?: return 0f
    if (bytes.isEmpty()) return 0f
    val l = (low * 255f).roundToInt()
    val h = (high * 255f).roundToInt()
    var u = 0
    for (b in bytes) {
      val v = b.toInt() and 0xFF
      if (v in l..h) u++
    }
    return u.toFloat() / bytes.size
  }

  private fun extractSeparateShadowLayer(
    source: Bitmap,
    matte: MaskOp.AlphaMatte,
    params: DissectionSupremeParams,
  ): Bitmap {
    val w = source.width
    val h = source.height
    val srcPx = IntArray(w * h)
    source.getPixels(srcPx, 0, w, 0, 0, w, h)
    val maskBmp = DissectionEngine.buildMaskBitmap(w, h, listOf(matte))
    val maskPx = IntArray(w * h)
    maskBmp.getPixels(maskPx, 0, w, 0, 0, w, h)
    maskBmp.recycle()

    // Estimate ambient floor brightness from border
    var bgLuma = 0f; var bgCnt = 0
    for (y in 0 until h) {
      for (x in 0 until w) {
        if (y < 3 || y >= h - 3 || x < 3 || x >= w - 3) {
          val c = srcPx[y * w + x]
          bgLuma += (0.2126f * Color.red(c) + 0.7152f * Color.green(c) + 0.0722f * Color.blue(c))
          bgCnt++
        }
      }
    }
    bgLuma = if (bgCnt > 0) (bgLuma / bgCnt).coerceAtLeast(30f) else 180f

    val tr = Color.red(params.shadowTintArgb)
    val tg = Color.green(params.shadowTintArgb)
    val tb = Color.blue(params.shadowTintArgb)
    val shOut = IntArray(w * h)
    for (i in srcPx.indices) {
      val ma = (maskPx[i] ushr 24) and 0xFF
      if (ma > 180) continue // exclude solid subject pixels
      val c = srcPx[i]
      val lum = 0.2126f * Color.red(c) + 0.7152f * Color.green(c) + 0.0722f * Color.blue(c)
      val ratio = (lum / bgLuma).coerceIn(0f, 1.5f)
      if (ratio < params.shadowThreshold) {
        val density = ((params.shadowThreshold - ratio) / params.shadowThreshold.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        val a = (density * params.shadowOpacity * 255f).roundToInt().coerceIn(0, 255)
        shOut[i] = (a shl 24) or (tr shl 16) or (tg shl 8) or tb
      }
    }
    val shBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    shBmp.setPixels(shOut, 0, w, 0, 0, w, h)
    return shBmp
  }

  private fun alphaOver(src: Int, dst: Int): Int {
    val sa = ((src ushr 24) and 0xFF) / 255f
    if (sa <= 0.001f) return dst
    if (sa >= 0.999f) return src
    val sr = (src ushr 16) and 0xFF; val sg = (src ushr 8) and 0xFF; val sb = src and 0xFF
    val dr = (dst ushr 16) and 0xFF; val dg = (dst ushr 8) and 0xFF; val db = dst and 0xFF
    val or = (sr * sa + dr * (1f - sa)).roundToInt().coerceIn(0, 255)
    val og = (sg * sa + dg * (1f - sa)).roundToInt().coerceIn(0, 255)
    val ob = (sb * sa + db * (1f - sa)).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (or shl 16) or (og shl 8) or ob
  }
}
