package com.example.domain.formphantom

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.model.PhantomShadowSpec
import com.example.domain.model.PhantomShadowType
import com.example.domain.model.SharedLightRig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Result of rendering a single alpha-aware Phantom Shadow.
 * [offsetLeftPx] and [offsetTopPx] position the expanded shadow bitmap relative to the source
 * object's top-left corner so shadows freely extend beyond layer bounds without clipping.
 */
data class PhantomShadowRenderOutput(
  val bitmap: Bitmap,
  val offsetLeftPx: Int,
  val offsetTopPx: Int,
) {
  fun recycle() {
    if (!bitmap.isRecycled) bitmap.recycle()
  }
}

/**
 * FP02 — Phantom Shadow Atelier: Pure-Kotlin, strictly alpha-aware multi-shadow rasterizer.
 * Derives EVERY shadow exclusively from the actual visible alpha channel (preserving fractional
 * edge transparency and interior holes) — NEVER from an invisible rectangular bounding box.
 */
object PhantomShadowEngine {

  /**
   * Renders a single [PhantomShadowSpec] derived from [sourceBitmap]'s exact visible alpha mask.
   * Works identically for transparent PNGs, masked photos, rasterized text, and hollow shapes.
   */
  fun renderShadow(
    sourceBitmap: Bitmap,
    spec: PhantomShadowSpec,
    sharedLight: SharedLightRig? = null,
    downscaleFactor: Float = 1f,
  ): PhantomShadowRenderOutput? {
    if (!spec.enabled || spec.opacity <= 0.002f || sourceBitmap.isRecycled) return null
    val srcW = sourceBitmap.width
    val srcH = sourceBitmap.height
    if (srcW <= 0 || srcH <= 0) return null

    // Extract actual alpha channel (0..255) — never assumes opaque rectangle
    val srcPx = IntArray(srcW * srcH)
    sourceBitmap.getPixels(srcPx, 0, srcW, 0, 0, srcW, srcH)
    val srcAlpha = FloatArray(srcW * srcH)
    var minX = srcW; var minY = srcH; var maxX = -1; var maxY = -1
    for (y in 0 until srcH) {
      val row = y * srcW
      for (x in 0 until srcW) {
        val a = Color.alpha(srcPx[row + x]) / 255f
        srcAlpha[row + x] = a
        if (a > 0.01f) {
          if (x < minX) minX = x
          if (x > maxX) maxX = x
          if (y < minY) minY = y
          if (y > maxY) maxY = y
        }
      }
    }
    if (maxX < minX) return null // fully transparent source casts no shadow

    val effDirDeg =
      if (spec.linkToSharedLight && sharedLight != null) {
        (sharedLight.azimuthDeg + 180f) % 360f
      } else {
        ((spec.directionDeg % 360f) + 360f) % 360f
      }
    val dirRad = effDirDeg * (PI / 180.0)
    val dxDir = cos(dirRad).toFloat()
    val dyDir = sin(dirRad).toFloat()

    val blurPx = (spec.blurRadiusPx * downscaleFactor).coerceIn(0f, 96f)
    val spreadPx = (spec.spreadPx * downscaleFactor).roundToInt().coerceIn(-24, 32)
    val projLen = (spec.projectionLength * downscaleFactor).coerceIn(0f, 450f)
    val offX = (spec.offsetX * downscaleFactor).roundToInt()
    val offY = (spec.offsetY * downscaleFactor).roundToInt()

    val pad = (blurPx * 2.2f).roundToInt() + abs(spreadPx) + (if (spec.type == PhantomShadowType.DIRECTIONAL_CAST || spec.type == PhantomShadowType.PROJECTED) projLen.roundToInt() else 0) + 12

    // INNER shadows stay strictly clipped inside the source alpha footprint
    if (spec.type == PhantomShadowType.INNER) {
      val inv = FloatArray(srcW * srcH) { i -> 1f - srcAlpha[i] }
      val shifted = shiftMask(inv, srcW, srcH, offX, offY)
      val blurred = gaussianBlur(shifted, srcW, srcH, blurPx)
      val outPx = IntArray(srcW * srcH)
      val sr = Color.red(spec.colorArgb)
      val sg = Color.green(spec.colorArgb)
      val sb = Color.blue(spec.colorArgb)
      for (i in 0 until srcW * srcH) {
        val clipped = blurred[i] * srcAlpha[i] * spec.opacity
        val oa = (clipped.coerceIn(0f, 1f) * 255f).roundToInt()
        outPx[i] = if (oa > 0) Color.argb(oa, sr, sg, sb) else Color.TRANSPARENT
      }
      return PhantomShadowRenderOutput(Bitmap.createBitmap(outPx, srcW, srcH, Bitmap.Config.ARGB_8888), 0, 0)
    }

    // CONTACT shadow anchors strictly under the object's lowest visible alpha pixels (never full rect!)
    if (spec.type == PhantomShadowType.CONTACT) {
      val contactW = max(12, ((maxX - minX + 1) * spec.scaleX).roundToInt())
      val contactH = max(8, (((maxY - minY + 1) * 0.16f) * spec.scaleY).roundToInt())
      val outW = contactW + pad * 2
      val outH = contactH + pad * 2
      val mask = FloatArray(outW * outH)
      val cx = outW * 0.5f
      val cy = outH * 0.5f
      val rx = contactW * 0.5f
      val ry = contactH * 0.5f
      for (y in 0 until outH) {
        for (x in 0 until outW) {
          val nx = (x - cx) / rx
          val ny = (y - cy) / ry
          val d = nx * nx + ny * ny
          if (d < 1f) mask[y * outW + x] = (1f - d)
        }
      }
      val blurred = gaussianBlur(mask, outW, outH, blurPx * 0.65f)
      val outBmp = tintMaskToBitmap(blurred, outW, outH, spec.colorArgb, spec.opacity)
      val anchorX = ((minX + maxX) * 0.5f - outW * 0.5f).roundToInt() + offX
      val anchorY = (maxY - outH * 0.5f + 2f).roundToInt() + offY
      return PhantomShadowRenderOutput(outBmp, anchorX, anchorY)
    }

    // Expanded canvas for DROP, AMBIENT, DIRECTIONAL_CAST, and PROJECTED shadows
    val outW = srcW + pad * 2
    val outH = srcH + pad * 2
    val baseMask = FloatArray(outW * outH)
    for (y in 0 until srcH) {
      val sRow = y * srcW
      val dRow = (y + pad) * outW + pad
      System.arraycopy(srcAlpha, sRow, baseMask, dRow, srcW)
    }

    val workingMask: FloatArray =
      when (spec.type) {
        PhantomShadowType.DIRECTIONAL_CAST -> {
          // Extrude the actual alpha silhouette along the 360° direction vector with smooth falloff
          val cast = FloatArray(outW * outH)
          val steps = projLen.roundToInt().coerceIn(4, 96)
          val stepLen = if (steps > 0) projLen / steps.toFloat() else 0f
          for (s in 0..steps) {
            val dist = s * stepLen
            val sxOff = (dxDir * dist).roundToInt()
            val syOff = (dyDir * dist).roundToInt()
            val weight = (1f - (s.toFloat() / (steps + 1).toFloat()) * 0.55f)
            for (y in minY..maxY) {
              val dy = y + pad + syOff
              if (dy !in 0 until outH) continue
              val sRow = y * srcW
              val dRow = dy * outW
              for (x in minX..maxX) {
                val a = srcAlpha[sRow + x] * weight
                if (a > 0.004f) {
                  val dx = x + pad + sxOff
                  if (dx in 0 until outW) {
                    val idx = dRow + dx
                    if (a > cast[idx]) cast[idx] = a
                  }
                }
              }
            }
          }
          cast
        }
        PhantomShadowType.PROJECTED -> {
          // Perspective/skewed projection of the exact visible alpha silhouette from its base
          transformMask(
            srcAlpha = srcAlpha,
            srcW = srcW,
            srcH = srcH,
            outW = outW,
            outH = outH,
            pad = pad,
            baseY = maxY.toFloat(),
            scaleX = spec.scaleX,
            scaleY = spec.scaleY,
            skewXDeg = spec.skewXDeg + dxDir * (projLen * 0.25f),
            perspective = spec.perspective,
          )
        }
        else -> {
          if (spec.scaleX != 1f || spec.scaleY != 1f || spec.skewXDeg != 0f || spec.perspective != 0f) {
            transformMask(
              srcAlpha = srcAlpha,
              srcW = srcW,
              srcH = srcH,
              outW = outW,
              outH = outH,
              pad = pad,
              baseY = (minY + maxY) * 0.5f,
              scaleX = spec.scaleX,
              scaleY = spec.scaleY,
              skewXDeg = spec.skewXDeg,
              perspective = spec.perspective,
            )
          } else {
            baseMask
          }
        }
      }

    val spreadMask = if (spreadPx != 0) applySpread(workingMask, outW, outH, spreadPx) else workingMask
    val effectiveBlur = if (spec.type == PhantomShadowType.AMBIENT) max(blurPx, 20f * downscaleFactor) else blurPx
    val blurred = if (effectiveBlur > 0.4f) gaussianBlur(spreadMask, outW, outH, effectiveBlur) else spreadMask
    val outBmp = tintMaskToBitmap(blurred, outW, outH, spec.colorArgb, spec.opacity)

    val shiftX = offX
    val shiftY = offY

    return PhantomShadowRenderOutput(outBmp, -pad + shiftX, -pad + shiftY)
  }

  /** Computes the tight bounding box of non-transparent pixels inside [bitmap]. */
  fun computeAlphaBounds(bitmap: Bitmap): IntArray? {
    val w = bitmap.width; val h = bitmap.height
    val px = IntArray(w * h)
    bitmap.getPixels(px, 0, w, 0, 0, w, h)
    var minX = w; var minY = h; var maxX = -1; var maxY = -1
    for (y in 0 until h) {
      val row = y * w
      for (x in 0 until w) {
        if (Color.alpha(px[row + x]) > 2) {
          if (x < minX) minX = x; if (x > maxX) maxX = x
          if (y < minY) minY = y; if (y > maxY) maxY = y
        }
      }
    }
    return if (maxX >= minX) intArrayOf(minX, minY, maxX, maxY) else null
  }

  // ── Internal mask ops ──────────────────────────────────────────────────────

  private fun transformMask(
    srcAlpha: FloatArray,
    srcW: Int,
    srcH: Int,
    outW: Int,
    outH: Int,
    pad: Int,
    baseY: Float,
    scaleX: Float,
    scaleY: Float,
    skewXDeg: Float,
    perspective: Float,
  ): FloatArray {
    val out = FloatArray(outW * outH)
    val kx = tan(Math.toRadians(skewXDeg.coerceIn(-75f, 75f).toDouble())).toFloat()
    val cx = srcW * 0.5f
    val sxSafe = scaleX.coerceIn(0.1f, 4f)
    val sySafe = scaleY.coerceIn(0.1f, 4f)

    for (dy in 0 until outH) {
      val ly = (dy - pad) - baseY
      val srcY = baseY + ly / sySafe
      val syi = srcY.roundToInt()
      if (syi !in 0 until srcH) continue
      val perspScale = (1f + perspective * (ly / srcH.coerceAtLeast(1))).coerceAtLeast(0.25f)
      val sRow = syi * srcW
      val dRow = dy * outW
      for (dx in 0 until outW) {
        val lx = (dx - pad) - cx
        val unskew = (lx - ly * kx) / perspScale
        val srcX = cx + unskew / sxSafe
        val sxi = srcX.roundToInt()
        if (sxi in 0 until srcW) {
          out[dRow + dx] = srcAlpha[sRow + sxi]
        }
      }
    }
    return out
  }

  private fun shiftMask(src: FloatArray, w: Int, h: Int, dx: Int, dy: Int): FloatArray {
    val out = FloatArray(w * h)
    for (y in 0 until h) {
      val sy = y - dy
      if (sy !in 0 until h) continue
      val dRow = y * w; val sRow = sy * w
      for (x in 0 until w) {
        val sx = x - dx
        out[dRow + x] = if (sx in 0 until w) src[sRow + sx] else 1f
      }
    }
    return out
  }

  private fun applySpread(src: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
    val r = abs(radius).coerceAtMost(24)
    val dilate = radius > 0
    val tmp = FloatArray(w * h)
    val out = FloatArray(w * h)
    for (y in 0 until h) {
      val row = y * w
      for (x in 0 until w) {
        var acc = if (dilate) 0f else 1f
        val x0 = max(0, x - r); val x1 = min(w - 1, x + r)
        for (k in x0..x1) {
          val v = src[row + k]
          acc = if (dilate) max(acc, v) else min(acc, v)
        }
        tmp[row + x] = acc
      }
    }
    for (y in 0 until h) {
      val y0 = max(0, y - r); val y1 = min(h - 1, y + r)
      for (x in 0 until w) {
        var acc = if (dilate) 0f else 1f
        for (k in y0..y1) {
          val v = tmp[k * w + x]
          acc = if (dilate) max(acc, v) else min(acc, v)
        }
        out[y * w + x] = acc
      }
    }
    return out
  }

  /** Fast separable box-3 approximation of Gaussian blur matching smooth optical penumbra. */
  private fun gaussianBlur(src: FloatArray, w: Int, h: Int, sigmaPx: Float): FloatArray {
    val r = max(1, (sigmaPx * 0.65f).roundToInt().coerceAtMost(36))
    var cur = src
    val tmp = FloatArray(w * h)
    repeat(2) {
      // Horizontal
      for (y in 0 until h) {
        val row = y * w
        var sum = 0f
        var count = 0
        for (k in 0..min(r, w - 1)) { sum += cur[row + k]; count++ }
        for (x in 0 until w) {
          tmp[row + x] = sum / count.coerceAtLeast(1)
          val add = x + r + 1
          if (add < w) { sum += cur[row + add]; count++ }
          val rem = x - r
          if (rem >= 0) { sum -= cur[row + rem]; count-- }
        }
      }
      // Vertical
      val next = FloatArray(w * h)
      for (x in 0 until w) {
        var sum = 0f
        var count = 0
        for (k in 0..min(r, h - 1)) { sum += tmp[k * w + x]; count++ }
        for (y in 0 until h) {
          next[y * w + x] = sum / count.coerceAtLeast(1)
          val add = y + r + 1
          if (add < h) { sum += tmp[add * w + x]; count++ }
          val rem = y - r
          if (rem >= 0) { sum -= tmp[rem * w + x]; count-- }
        }
      }
      cur = next
    }
    return cur
  }

  private fun tintMaskToBitmap(mask: FloatArray, w: Int, h: Int, colorArgb: Int, opacity: Float): Bitmap {
    val r = Color.red(colorArgb)
    val g = Color.green(colorArgb)
    val b = Color.blue(colorArgb)
    val cAlpha = Color.alpha(colorArgb) / 255f
    val mult = opacity.coerceIn(0f, 1f) * cAlpha
    val px = IntArray(w * h)
    for (i in 0 until w * h) {
      val a = (mask[i] * mult * 255f).roundToInt().coerceIn(0, 255)
      px[i] = if (a > 0) Color.argb(a, r, g, b) else Color.TRANSPARENT
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
  }
}
