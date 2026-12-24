package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import com.example.domain.model.LayerBlendMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object Blend16Engine {

  fun applyToPaint(paint: Paint, mode: LayerBlendMode) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      paint.blendMode = toAndroidBlendMode(mode)
    } else {
      val pd =
        when (mode) {
          LayerBlendMode.NORMAL -> null
          LayerBlendMode.MULTIPLY -> PorterDuff.Mode.MULTIPLY
          LayerBlendMode.SCREEN -> PorterDuff.Mode.SCREEN
          LayerBlendMode.OVERLAY -> PorterDuff.Mode.OVERLAY
          LayerBlendMode.DARKEN -> PorterDuff.Mode.DARKEN
          LayerBlendMode.LIGHTEN -> PorterDuff.Mode.LIGHTEN
          else -> null
        }
      paint.xfermode = pd?.let { PorterDuffXfermode(it) }
    }
  }

  private fun toAndroidBlendMode(mode: LayerBlendMode): BlendMode =
    when (mode) {
      LayerBlendMode.NORMAL -> BlendMode.SRC_OVER
      LayerBlendMode.MULTIPLY -> BlendMode.MULTIPLY
      LayerBlendMode.SCREEN -> BlendMode.SCREEN
      LayerBlendMode.OVERLAY -> BlendMode.OVERLAY
      LayerBlendMode.DARKEN -> BlendMode.DARKEN
      LayerBlendMode.LIGHTEN -> BlendMode.LIGHTEN
      LayerBlendMode.COLOR_DODGE -> BlendMode.COLOR_DODGE
      LayerBlendMode.COLOR_BURN -> BlendMode.COLOR_BURN
      LayerBlendMode.HARD_LIGHT -> BlendMode.HARD_LIGHT
      LayerBlendMode.SOFT_LIGHT -> BlendMode.SOFT_LIGHT
      LayerBlendMode.DIFFERENCE -> BlendMode.DIFFERENCE
      LayerBlendMode.EXCLUSION -> BlendMode.EXCLUSION
      LayerBlendMode.HUE -> BlendMode.HUE
      LayerBlendMode.SATURATION -> BlendMode.SATURATION
      LayerBlendMode.COLOR -> BlendMode.COLOR
      LayerBlendMode.LUMINOSITY -> BlendMode.LUMINOSITY
    }

  /**
   * Exact W3C Compositing and Blending Level 1 software pixel composite.
   * Used both as a fallback for API 24-28 non-PorterDuff blend modes and for deterministic pixel testing.
   */
  fun compositeSoftware(
    backdrop: Bitmap,
    source: Bitmap,
    mode: LayerBlendMode,
    layerOpacity: Float = 1f,
  ) {
    val w = min(backdrop.width, source.width)
    val h = min(backdrop.height, source.height)
    if (w <= 0 || h <= 0) return

    val dstPx = IntArray(w * h)
    val srcPx = IntArray(w * h)
    backdrop.getPixels(dstPx, 0, w, 0, 0, w, h)
    source.getPixels(srcPx, 0, w, 0, 0, w, h)

    val op = layerOpacity.coerceIn(0f, 1f)
    for (i in 0 until w * h) {
      val s = srcPx[i]
      val sa = (((s ushr 24) and 0xFF) / 255f) * op
      if (sa <= 0.0001f) continue

      val d = dstPx[i]
      val da = ((d ushr 24) and 0xFF) / 255f

      val sr = ((s ushr 16) and 0xFF) / 255f
      val sg = ((s ushr 8) and 0xFF) / 255f
      val sb = (s and 0xFF) / 255f

      val dr = ((d ushr 16) and 0xFF) / 255f
      val dg = ((d ushr 8) and 0xFF) / 255f
      val db = (d and 0xFF) / 255f

      val blended = blendRgb(dr, dg, db, sr, sg, sb, mode)
      val cr = (1f - da) * sr + da * blended[0]
      val cg = (1f - da) * sg + da * blended[1]
      val cb = (1f - da) * sb + da * blended[2]

      val outA = sa + da * (1f - sa)
      val outR = if (outA > 0.0001f) ((1f - sa) * da * dr + sa * cr) / outA else 0f
      val outG = if (outA > 0.0001f) ((1f - sa) * da * dg + sa * cg) / outA else 0f
      val outB = if (outA > 0.0001f) ((1f - sa) * da * db + sa * cb) / outA else 0f

      dstPx[i] =
        ((outA * 255f).roundToInt().coerceIn(0, 255) shl 24) or
          ((outR * 255f).roundToInt().coerceIn(0, 255) shl 16) or
          ((outG * 255f).roundToInt().coerceIn(0, 255) shl 8) or
          (outB * 255f).roundToInt().coerceIn(0, 255)
    }

    backdrop.setPixels(dstPx, 0, w, 0, 0, w, h)
  }

  fun blendRgb(
    dr: Float,
    dg: Float,
    db: Float,
    sr: Float,
    sg: Float,
    sb: Float,
    mode: LayerBlendMode,
  ): FloatArray {
    fun sep(fn: (Float, Float) -> Float): FloatArray = floatArrayOf(fn(dr, sr), fn(dg, sg), fn(db, sb))
    return when (mode) {
      LayerBlendMode.NORMAL -> floatArrayOf(sr, sg, sb)
      LayerBlendMode.MULTIPLY -> sep { b, s -> b * s }
      LayerBlendMode.SCREEN -> sep { b, s -> b + s - b * s }
      LayerBlendMode.OVERLAY -> sep { b, s -> hardLight(s, b) }
      LayerBlendMode.DARKEN -> sep { b, s -> min(b, s) }
      LayerBlendMode.LIGHTEN -> sep { b, s -> max(b, s) }
      LayerBlendMode.COLOR_DODGE -> sep { b, s ->
        when {
          b <= 0f -> 0f
          s >= 1f -> 1f
          else -> min(1f, b / (1f - s))
        }
      }
      LayerBlendMode.COLOR_BURN -> sep { b, s ->
        when {
          b >= 1f -> 1f
          s <= 0f -> 0f
          else -> 1f - min(1f, (1f - b) / s)
        }
      }
      LayerBlendMode.HARD_LIGHT -> sep { b, s -> hardLight(b, s) }
      LayerBlendMode.SOFT_LIGHT -> sep { b, s -> softLight(b, s) }
      LayerBlendMode.DIFFERENCE -> sep { b, s -> abs(b - s) }
      LayerBlendMode.EXCLUSION -> sep { b, s -> b + s - 2f * b * s }
      LayerBlendMode.HUE -> setLum(setSat(floatArrayOf(sr, sg, sb), sat(dr, dg, db)), lum(dr, dg, db))
      LayerBlendMode.SATURATION -> setLum(setSat(floatArrayOf(dr, dg, db), sat(sr, sg, sb)), lum(dr, dg, db))
      LayerBlendMode.COLOR -> setLum(floatArrayOf(sr, sg, sb), lum(dr, dg, db))
      LayerBlendMode.LUMINOSITY -> setLum(floatArrayOf(dr, dg, db), lum(sr, sg, sb))
    }
  }

  private fun hardLight(b: Float, s: Float): Float =
    if (s <= 0.5f) b * (2f * s) else b + (2f * s - 1f) - b * (2f * s - 1f)

  private fun softLight(b: Float, s: Float): Float =
    if (s <= 0.5f) {
      b - (1f - 2f * s) * b * (1f - b)
    } else {
      val d = if (b <= 0.25f) ((16f * b - 12f) * b + 4f) * b else sqrt(b)
      b + (2f * s - 1f) * (d - b)
    }

  private fun lum(r: Float, g: Float, b: Float): Float = 0.3f * r + 0.59f * g + 0.11f * b

  private fun sat(r: Float, g: Float, b: Float): Float = max(r, max(g, b)) - min(r, min(g, b))

  private fun clipColor(c: FloatArray): FloatArray {
    val l = lum(c[0], c[1], c[2])
    val n = min(c[0], min(c[1], c[2]))
    val x = max(c[0], max(c[1], c[2]))
    var r = c[0]
    var g = c[1]
    var b = c[2]
    if (n < 0f && (l - n) > 0.0001f) {
      r = l + ((r - l) * l) / (l - n)
      g = l + ((g - l) * l) / (l - n)
      b = l + ((b - l) * l) / (l - n)
    }
    if (x > 1f && (x - l) > 0.0001f) {
      r = l + ((r - l) * (1f - l)) / (x - l)
      g = l + ((g - l) * (1f - l)) / (x - l)
      b = l + ((b - l) * (1f - l)) / (x - l)
    }
    return floatArrayOf(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
  }

  private fun setLum(c: FloatArray, l: Float): FloatArray {
    val d = l - lum(c[0], c[1], c[2])
    return clipColor(floatArrayOf(c[0] + d, c[1] + d, c[2] + d))
  }

  private fun setSat(c: FloatArray, s: Float): FloatArray {
    val arr = c.copyOf()
    val idx = intArrayOf(0, 1, 2).sortedBy { arr[it] }
    val minI = idx[0]
    val midI = idx[1]
    val maxI = idx[2]
    if (arr[maxI] > arr[minI]) {
      arr[midI] = ((arr[midI] - arr[minI]) * s) / (arr[maxI] - arr[minI])
      arr[maxI] = s
    } else {
      arr[midI] = 0f
      arr[maxI] = 0f
    }
    arr[minI] = 0f
    return arr
  }
}
