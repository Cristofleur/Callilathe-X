package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.Base64
import com.example.domain.model.MaskOp
import com.example.domain.model.MaterialEffectType
import com.example.domain.model.MaterialTreatmentState
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object DissectionEngine {

  fun buildMaskBitmap(width: Int, height: Int, ops: List<MaskOp>): Bitmap {
    val w = width.coerceAtLeast(1)
    val h = height.coerceAtLeast(1)
    val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(mask)
    canvas.drawColor(Color.WHITE)

    val erasePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
      }
    val restorePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
      }
    val dstInPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
      }

    for (op in ops) {
      when (op) {
        is MaskOp.Invert -> {
          val pixels = IntArray(w * h)
          mask.getPixels(pixels, 0, w, 0, 0, w, h)
          for (i in pixels.indices) {
            val a = 255 - ((pixels[i] ushr 24) and 0xFF)
            pixels[i] = (a shl 24) or 0x00FFFFFF
          }
          mask.setPixels(pixels, 0, w, 0, 0, w, h)
        }
        is MaskOp.Polygon -> {
          if (op.points.size < 3) continue
          val polyPath =
            Path().apply {
              op.points.forEachIndexed { idx, pt ->
                val px = pt.x * w
                val py = pt.y * h
                if (idx == 0) moveTo(px, py) else lineTo(px, py)
              }
              close()
            }
          val temp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
          val tc = Canvas(temp)
          val pPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
              color = Color.WHITE
              style = Paint.Style.FILL
              if (op.featherPercent > 0.2f) {
                maskFilter = android.graphics.BlurMaskFilter((op.featherPercent / 100f) * min(w, h) * 0.08f, android.graphics.BlurMaskFilter.Blur.NORMAL)
              }
            }
          tc.drawPath(polyPath, pPaint)
          canvas.drawBitmap(temp, 0f, 0f, if (op.keepInside) dstInPaint else erasePaint)
          temp.recycle()
        }
        is MaskOp.BrushStroke -> {
          val paint = if (op.restore) restorePaint else erasePaint
          val r = (op.diameterPercent / 200f) * min(w, h)
          if (r <= 0.1f) continue
          val soft = (op.softnessPercent / 100f).coerceIn(0f, 1f)
          val innerRatio = (1f - soft).coerceIn(0f, 0.999f)
          val alphaMax = ((op.opacityPercent / 100f).coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
          val edgeTransparent = Color.argb(0, 255, 255, 255)
          val solidColor = Color.argb(alphaMax, 255, 255, 255)

          for (pt in op.points) {
            val cx = pt.x * w
            val cy = pt.y * h
            paint.shader =
              RadialGradient(
                cx,
                cy,
                r,
                intArrayOf(solidColor, solidColor, edgeTransparent),
                floatArrayOf(0f, innerRatio, 1f),
                Shader.TileMode.CLAMP,
              )
            canvas.drawCircle(cx, cy, r, paint)
          }
          paint.shader = null
        }
        is MaskOp.AlphaMatte -> {
          val rawBytes = runCatching { Base64.decode(op.alphaBytesBase64, Base64.DEFAULT) }.getOrNull() ?: continue
          if (rawBytes.size != op.width * op.height) continue
          val mattePixels = IntArray(rawBytes.size)
          for (i in rawBytes.indices) {
            val a = rawBytes[i].toInt() and 0xFF
            mattePixels[i] = (a shl 24) or 0x00FFFFFF
          }
          val matteSmall = Bitmap.createBitmap(op.width, op.height, Bitmap.Config.ARGB_8888)
          matteSmall.setPixels(mattePixels, 0, op.width, 0, 0, op.width, op.height)
          val scaledMatte =
            if (op.width == w && op.height == h) matteSmall
            else Bitmap.createScaledBitmap(matteSmall, w, h, true).also { matteSmall.recycle() }
          val maskPx = IntArray(w * h)
          val matPx = IntArray(w * h)
          mask.getPixels(maskPx, 0, w, 0, 0, w, h)
          scaledMatte.getPixels(matPx, 0, w, 0, 0, w, h)
          scaledMatte.recycle()
          for (i in maskPx.indices) {
            val da = (maskPx[i] ushr 24) and 0xFF
            val ma = (matPx[i] ushr 24) and 0xFF
            val outA = (da * ma) / 255
            maskPx[i] = (outA shl 24) or 0x00FFFFFF
          }
          mask.setPixels(maskPx, 0, w, 0, 0, w, h)
        }
      }
    }
    return mask
  }

  fun applyDissectionAndMaterial(
    source: Bitmap,
    ops: List<MaskOp>,
    treatment: MaterialTreatmentState,
  ): Bitmap {
    if (ops.isEmpty() && treatment.isIdentity) return source
    val w = source.width
    val h = source.height
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawBitmap(source, 0f, 0f, null)

    if (!treatment.isIdentity) {
      val pixels = IntArray(w * h)
      out.getPixels(pixels, 0, w, 0, 0, w, h)
      val loR = Color.red(treatment.darkArgb).toFloat()
      val loG = Color.green(treatment.darkArgb).toFloat()
      val loB = Color.blue(treatment.darkArgb).toFloat()
      val hiR = Color.red(treatment.lightArgb).toFloat()
      val hiG = Color.green(treatment.lightArgb).toFloat()
      val hiB = Color.blue(treatment.lightArgb).toFloat()
      val mix = (treatment.strength / 100f).coerceIn(0f, 1f)
      val vig = treatment.vignette / 100f
      val grain = treatment.grain
      val levels = treatment.posterLevels.coerceIn(2, 16)

      for (y in 0 until h) {
        val py = (y + 0.5f) / h
        val dy = (py - 0.5f) * 2f
        val row = y * w
        for (x in 0 until w) {
          val idx = row + x
          val p = pixels[idx]
          val a = (p ushr 24) and 0xFF
          if (a == 0) continue
          val px = (x + 0.5f) / w
          val edge = min(1f, hypot((px - 0.5f) * 2f, dy))
          val v = 1f - vig * edge * edge

          var hash = (idx xor -0x61c88647) * -0x61c88647
          hash = hash xor (hash ushr 16)
          val noise = ((hash and 0xFFFF) / 65535f - 0.5f) * grain * 1.3f

          val oldR = ((p ushr 16) and 0xFF).toFloat()
          val oldG = ((p ushr 8) and 0xFF).toFloat()
          val oldB = (p and 0xFF).toFloat()
          val lum = (0.2126f * oldR + 0.7152f * oldG + 0.0722f * oldB) / 255f

          var nr = oldR
          var ng = oldG
          var nb = oldB
          when (treatment.effect) {
            MaterialEffectType.NONE -> Unit
            MaterialEffectType.DUOTONE -> {
              nr = loR + (hiR - loR) * lum
              ng = loG + (hiG - loG) * lum
              nb = loB + (hiB - loB) * lum
            }
            MaterialEffectType.METAL -> {
              val t = (lum + 0.20f * sin(lum * 12.56f)).coerceIn(0f, 1f)
              nr = loR + (hiR - loR) * t
              ng = loG + (hiG - loG) * t
              nb = loB + (hiB - loB) * t
            }
            MaterialEffectType.POSTER -> {
              nr = ((oldR / 255f * (levels - 1)).roundToInt() * 255f / (levels - 1))
              ng = ((oldG / 255f * (levels - 1)).roundToInt() * 255f / (levels - 1))
              nb = ((oldB / 255f * (levels - 1)).roundToInt() * 255f / (levels - 1))
            }
            MaterialEffectType.INVERT -> {
              nr = 255f - oldR
              ng = 255f - oldG
              nb = 255f - oldB
            }
            MaterialEffectType.THRESHOLD -> {
              val bw = if (lum >= 0.5f) 255f else 0f
              nr = bw
              ng = bw
              nb = bw
            }
          }

          val finalR = ((oldR + (nr - oldR) * mix) * v + noise).roundToInt().coerceIn(0, 255)
          val finalG = ((oldG + (ng - oldG) * mix) * v + noise).roundToInt().coerceIn(0, 255)
          val finalB = ((oldB + (nb - oldB) * mix) * v + noise).roundToInt().coerceIn(0, 255)
          pixels[idx] = (a shl 24) or (finalR shl 16) or (finalG shl 8) or finalB
        }
      }
      out.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    if (ops.isNotEmpty()) {
      val mask = buildMaskBitmap(w, h, ops)
      val outPx = IntArray(w * h)
      val maskPx = IntArray(w * h)
      out.getPixels(outPx, 0, w, 0, 0, w, h)
      mask.getPixels(maskPx, 0, w, 0, 0, w, h)
      mask.recycle()
      for (i in outPx.indices) {
        val oa = (outPx[i] ushr 24) and 0xFF
        val ma = (maskPx[i] ushr 24) and 0xFF
        val na = (oa * ma) / 255
        outPx[i] = (na shl 24) or (outPx[i] and 0x00FFFFFF)
      }
      out.setPixels(outPx, 0, w, 0, 0, w, h)
    }

    return out
  }
}
