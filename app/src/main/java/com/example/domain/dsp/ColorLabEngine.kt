package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.model.BasicAdjustments
import com.example.domain.model.ChromaticAuthorityState
import com.example.domain.model.ChromaticMethod
import com.example.domain.model.ChromaticRule
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class HarmonyType(val label: String) {
  COMPLEMENTARY("Complementary"),
  ANALOGOUS("Analogous"),
  SPLIT_COMPLEMENTARY("Split-Comp"),
  TRIADIC("Triadic"),
  TETRADIC("Tetradic"),
  MONOCHROMATIC("Monochromatic"),
}

object ColorLabEngine {

  fun rgbToHsl(r: Int, g: Int, b: Int): FloatArray {
    val rf = r / 255f
    val gf = g / 255f
    val bf = b / 255f
    val maxC = max(rf, max(gf, bf))
    val minC = min(rf, min(gf, bf))
    val d = maxC - minC
    val l = (maxC + minC) * 0.5f
    val s = if (d <= 0.00001f) 0f else d / (1f - abs(2f * l - 1f)).coerceAtLeast(0.0001f)
    var h = 0f
    if (d > 0.00001f) {
      h =
        60f *
          when (maxC) {
            rf -> ((gf - bf) / d + 6f) % 6f
            gf -> (bf - rf) / d + 2f
            else -> (rf - gf) / d + 4f
          }
    }
    return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
  }

  fun hslToRgb(hIn: Float, sIn: Float, lIn: Float): IntArray {
    val h = ((hIn % 360f) + 360f) % 360f
    val s = sIn.coerceIn(0f, 1f)
    val l = lIn.coerceIn(0f, 1f)
    val a = s * min(l, 1f - l)
    fun channel(n: Float): Int {
      val k = (n + h / 30f) % 12f
      val v = l - a * max(-1f, min(min(k - 3f, 9f - k), 1f))
      return (v * 255f).roundToInt().coerceIn(0, 255)
    }
    return intArrayOf(channel(0f), channel(8f), channel(4f))
  }

  fun rgbToHsl(argb: Int): FloatArray =
    rgbToHsl(Color.red(argb), Color.green(argb), Color.blue(argb))

  fun hslToArgb(hIn: Float, sIn: Float, lIn: Float, alpha: Int = 255): Int {
    val rgb = hslToRgb(hIn, sIn, lIn)
    return Color.argb(alpha.coerceIn(0, 255), rgb[0], rgb[1], rgb[2])
  }

  fun rgbToHsv(r: Int, g: Int, b: Int): FloatArray {
    val rf = r.coerceIn(0, 255) / 255f
    val gf = g.coerceIn(0, 255) / 255f
    val bf = b.coerceIn(0, 255) / 255f
    val maxC = max(rf, max(gf, bf))
    val minC = min(rf, min(gf, bf))
    val d = maxC - minC
    val v = maxC
    val s = if (maxC <= 0.00001f) 0f else d / maxC
    var h = 0f
    if (d > 0.00001f) {
      h =
        60f *
          when (maxC) {
            rf -> ((gf - bf) / d + 6f) % 6f
            gf -> (bf - rf) / d + 2f
            else -> (rf - gf) / d + 4f
          }
    }
    return floatArrayOf(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
  }

  fun rgbToHsv(argb: Int): FloatArray =
    rgbToHsv(Color.red(argb), Color.green(argb), Color.blue(argb))

  fun hsvToRgb(hIn: Float, sIn: Float, vIn: Float): IntArray {
    val h = ((hIn % 360f) + 360f) % 360f
    val s = sIn.coerceIn(0f, 1f)
    val v = vIn.coerceIn(0f, 1f)
    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (rf, gf, bf) =
      when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
      }
    return intArrayOf(
      ((rf + m) * 255f).roundToInt().coerceIn(0, 255),
      ((gf + m) * 255f).roundToInt().coerceIn(0, 255),
      ((bf + m) * 255f).roundToInt().coerceIn(0, 255),
    )
  }

  fun hsvToArgb(hIn: Float, sIn: Float, vIn: Float, alpha: Int = 255): Int {
    val rgb = hsvToRgb(hIn, sIn, vIn)
    return Color.argb(alpha.coerceIn(0, 255), rgb[0], rgb[1], rgb[2])
  }

  fun parseHexColor(raw: String, fallbackAlpha: Int = 255): Int? {
    val cleaned = raw.trim().removePrefix("#").uppercase()
    return when (cleaned.length) {
      3 -> {
        val r = cleaned[0].digitToIntOrNull(16) ?: return null
        val g = cleaned[1].digitToIntOrNull(16) ?: return null
        val b = cleaned[2].digitToIntOrNull(16) ?: return null
        Color.argb(fallbackAlpha.coerceIn(0, 255), r * 17, g * 17, b * 17)
      }
      6 -> {
        val rgb = cleaned.toLongOrNull(16) ?: return null
        ((fallbackAlpha.coerceIn(0, 255) shl 24) or rgb.toInt())
      }
      8 -> {
        val argb = cleaned.toLongOrNull(16) ?: return null
        argb.toInt()
      }
      else -> null
    }
  }

  fun formatHex(argb: Int, includeAlpha: Boolean = false): String =
    if (includeAlpha) "#%08X".format(argb) else "#%06X".format(argb and 0xFFFFFF)

  fun sampleSourceBitmapColor(source: Bitmap, normX: Float, normY: Float): Int? {
    if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
    val px = (normX.coerceIn(0f, 1f) * (source.width - 1)).roundToInt().coerceIn(0, source.width - 1)
    val py = (normY.coerceIn(0f, 1f) * (source.height - 1)).roundToInt().coerceIn(0, source.height - 1)
    return source.getPixel(px, py)
  }

  fun generateHarmony(anchorArgb: Int, type: HarmonyType, count: Int = 0): List<Int> {
    val alpha = Color.alpha(anchorArgb).coerceAtLeast(1)
    val hsl = rgbToHsl(Color.red(anchorArgb), Color.green(anchorArgb), Color.blue(anchorArgb))
    val base =
      when (type) {
        HarmonyType.COMPLEMENTARY -> listOf(0f, 180f)
        HarmonyType.ANALOGOUS -> listOf(-30f, 0f, 30f, 60f)
        HarmonyType.SPLIT_COMPLEMENTARY -> listOf(0f, 150f, 210f)
        HarmonyType.TRIADIC -> listOf(0f, 120f, 240f)
        HarmonyType.TETRADIC -> listOf(0f, 90f, 180f, 270f)
        HarmonyType.MONOCHROMATIC -> {
          val steps = if (count >= 2) count.coerceIn(2, 12) else 5
          return (0 until steps).map { i ->
            val t = i / (steps - 1).coerceAtLeast(1).toFloat()
            val lum = 0.14f + t * 0.72f
            val sat = (hsl[1] * (0.7f + 0.3f * (1f - abs(t - 0.5f) * 1.4f))).coerceIn(0f, 1f)
            hslToArgb(hsl[0], sat, lum, alpha)
          }
        }
      }
    val raw =
      base.map { off ->
        hslToArgb(hsl[0] + off, hsl[1].coerceAtLeast(0.28f), hsl[2].coerceIn(0.18f, 0.85f), alpha)
      }
    if (count <= 0 || count == raw.size) return raw
    val target = count.coerceIn(2, 12)
    return (0 until target).map { i ->
      val anchor = raw[i % raw.size]
      val cycle = i / raw.size
      if (cycle == 0) anchor
      else {
        val ah = rgbToHsl(anchor)
        val lShift = if (cycle % 2 == 1) 0.16f * ((cycle + 1) / 2) else -0.14f * (cycle / 2)
        hslToArgb(ah[0], ah[1], (ah[2] + lShift).coerceIn(0.10f, 0.90f), alpha)
      }
    }
  }

  fun extractPalette(source: Bitmap, maxColors: Int = 7): List<Int> {
    if (source.isRecycled || source.width <= 0 || source.height <= 0) return emptyList()
    val sampleSize = 80
    val scaled = Bitmap.createScaledBitmap(source, sampleSize, sampleSize, true)
    val pixels = IntArray(sampleSize * sampleSize)
    scaled.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
    if (scaled !== source) scaled.recycle()

    val bins = HashMap<Int, IntArray>() // key -> [count, rSum, gSum, bSum]
    for (p in pixels) {
      val a = (p ushr 24) and 0xFF
      if (a < 128) continue
      val r = (p ushr 16) and 0xFF
      val g = (p ushr 8) and 0xFF
      val b = p and 0xFF
      val key = ((r shr 5) shl 10) or ((g shr 5) shl 5) or (b shr 5)
      val acc = bins.getOrPut(key) { IntArray(4) }
      acc[0]++
      acc[1] += r
      acc[2] += g
      acc[3] += b
    }

    val sorted = bins.values.sortedByDescending { it[0] }
    val out = mutableListOf<Int>()
    for (acc in sorted) {
      val count = acc[0].coerceAtLeast(1)
      val r = (acc[1] / count.toFloat()).roundToInt().coerceIn(0, 255)
      val g = (acc[2] / count.toFloat()).roundToInt().coerceIn(0, 255)
      val b = (acc[3] / count.toFloat()).roundToInt().coerceIn(0, 255)
      val distinct =
        out.all { prev ->
          val pr = (prev ushr 16) and 0xFF
          val pg = (prev ushr 8) and 0xFF
          val pb = prev and 0xFF
          hypot((r - pr).toFloat(), hypot((g - pg).toFloat(), (b - pb).toFloat())) > 44f
        }
      if (distinct) {
        out.add(Color.argb(255, r, g, b))
        if (out.size >= maxColors) break
      }
    }
    return out
  }

  fun applyChromaticAndEdgeCut(
    source: Bitmap,
    rules: List<ChromaticRule>,
    edgeCutTolerance: Float?,
  ): Bitmap {
    if (rules.isEmpty() && edgeCutTolerance == null) return source
    val w = source.width
    val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    if (rules.isNotEmpty()) {
      val prepared =
        rules.map { r ->
          PreparedRule(
            sr = Color.red(r.sourceArgb),
            sg = Color.green(r.sourceArgb),
            sb = Color.blue(r.sourceArgb),
            sLum = 0.2126f * Color.red(r.sourceArgb) + 0.7152f * Color.green(r.sourceArgb) + 0.0722f * Color.blue(r.sourceArgb),
            tr = Color.red(r.targetArgb),
            tg = Color.green(r.targetArgb),
            tb = Color.blue(r.targetArgb),
            tol = r.tolerance,
            soft = r.softness,
            strength = r.strength / 100f,
            method = r.method,
            region = r.region?.clamped(),
          )
        }

      for (y in 0 until h) {
        val py = (y + 0.5f) / h
        val rowOff = y * w
        for (x in 0 until w) {
          val idx = rowOff + x
          val p = pixels[idx]
          var a = ((p ushr 24) and 0xFF).toFloat()
          if (a <= 0f) continue
          val px = (x + 0.5f) / w
          var r = ((p ushr 16) and 0xFF).toFloat()
          var g = ((p ushr 8) and 0xFF).toFloat()
          var b = (p and 0xFF).toFloat()
          val origR = r
          val origG = g
          val origB = b
          val origLum = 0.2126f * origR + 0.7152f * origG + 0.0722f * origB

          for (rule in prepared) {
            val reg = rule.region
            if (reg != null && (px < reg.left || px > reg.right || py < reg.top || py > reg.bottom)) {
              continue
            }
            val dr = origR - rule.sr
            val dg = origG - rule.sg
            val db = origB - rule.sb
            val dist = sqrt(dr * dr + dg * dg + db * db)
            val rawWeight =
              if (rule.soft > 0.001f) {
                ((rule.tol + rule.soft - dist) / rule.soft).coerceIn(0f, 1f)
              } else {
                if (dist <= rule.tol) 1f else 0f
              }
            val weight = rawWeight * rule.strength
            if (weight <= 0.0001f) continue

            if (rule.method == ChromaticMethod.ERASE) {
              a *= (1f - weight)
              continue
            }

            val qr: Float
            val qg: Float
            val qb: Float
            when (rule.method) {
              ChromaticMethod.FLAT -> {
                qr = rule.tr.toFloat()
                qg = rule.tg.toFloat()
                qb = rule.tb.toFloat()
              }
              ChromaticMethod.SHIFT -> {
                qr = rule.tr + origR - rule.sr
                qg = rule.tg + origG - rule.sg
                qb = rule.tb + origB - rule.sb
              }
              ChromaticMethod.TONE, ChromaticMethod.ERASE -> {
                val dl = origLum - rule.sLum
                qr = rule.tr + dl
                qg = rule.tg + dl
                qb = rule.tb + dl
              }
            }
            r += (qr.coerceIn(0f, 255f) - r) * weight
            g += (qg.coerceIn(0f, 255f) - g) * weight
            b += (qb.coerceIn(0f, 255f) - b) * weight
          }

          pixels[idx] =
            (a.roundToInt().coerceIn(0, 255) shl 24) or
              (r.roundToInt().coerceIn(0, 255) shl 16) or
              (g.roundToInt().coerceIn(0, 255) shl 8) or
              b.roundToInt().coerceIn(0, 255)
        }
      }
    }

    if (edgeCutTolerance != null && edgeCutTolerance > 0f) {
      applyEdgeFloodCut(pixels, w, h, edgeCutTolerance)
    }

    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
  }

  private fun applyEdgeFloodCut(pixels: IntArray, w: Int, h: Int, tol: Float) {
    val n = w * h
    val cornerIndices = listOf(0, w - 1, (h - 1) * w, n - 1)
    val corners =
      cornerIndices.mapNotNull { idx ->
        val p = pixels[idx]
        if (((p ushr 24) and 0xFF) > 10) {
          intArrayOf((p ushr 16) and 0xFF, (p ushr 8) and 0xFF, p and 0xFF)
        } else null
      }.ifEmpty { listOf(intArrayOf(255, 255, 255)) }

    val seen = BooleanArray(n)
    val queue = IntArray(n)
    var head = 0
    var tail = 0

    fun matches(idx: Int): Boolean {
      val p = pixels[idx]
      val a = (p ushr 24) and 0xFF
      if (a < 10) return true
      val r = (p ushr 16) and 0xFF
      val g = (p ushr 8) and 0xFF
      val b = p and 0xFF
      return corners.any { c ->
        val dr = (r - c[0]).toFloat()
        val dg = (g - c[1]).toFloat()
        val db = (b - c[2]).toFloat()
        sqrt(dr * dr + dg * dg + db * db) <= tol
      }
    }

    fun visit(idx: Int) {
      if (!seen[idx] && matches(idx)) {
        seen[idx] = true
        queue[tail++] = idx
      }
    }

    for (x in 0 until w) {
      visit(x)
      visit((h - 1) * w + x)
    }
    for (y in 0 until h) {
      visit(y * w)
      visit(y * w + w - 1)
    }

    while (head < tail) {
      val i = queue[head++]
      val x = i % w
      val y = i / w
      if (x > 0) visit(i - 1)
      if (x < w - 1) visit(i + 1)
      if (y > 0) visit(i - w)
      if (y < h - 1) visit(i + w)
    }

    for (i in 0 until n) {
      if (seen[i]) {
        pixels[i] = pixels[i] and 0x00FFFFFF
      }
    }
  }

  fun applyChromaticAuthorityAndBasic(
    source: Bitmap,
    authority: ChromaticAuthorityState,
    basic: BasicAdjustments,
  ): Bitmap {
    if (authority.isIdentity && basic.isIdentity) return source
    val w = source.width
    val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    val tones =
      listOf(authority.shadowInk, authority.midtoneInk, authority.highlightInk).map { t ->
        val hsl = rgbToHsl(Color.red(t.inkArgb), Color.green(t.inkArgb), Color.blue(t.inkArgb))
        Triple(hsl[0], hsl[1], t.amount / 100f)
      }

    val brightFactor = basic.brightness / 100f
    val contrastFactor = basic.contrast / 100f
    val satFactor = basic.saturation / 100f
    val grayMix = (basic.grayscale / 100f).coerceIn(0f, 1f)
    val doBasic = !basic.isIdentity
    val doAuth = !authority.isIdentity

    for (i in pixels.indices) {
      val p = pixels[i]
      val a = (p ushr 24) and 0xFF
      if (a == 0) continue
      var r = (p ushr 16) and 0xFF
      var g = (p ushr 8) and 0xFF
      var b = p and 0xFF

      if (doAuth) {
        val hsl = rgbToHsl(r, g, b)
        var hue = hsl[0]
        var sat = hsl[1]
        var lum = hsl[2]
        var dh = 0f
        var ds = 0f
        var dl = 0f
        var total = 0f
        val satGate = min(1f, sat * 10f) // Neutral grays stay untouched!
        for (band in authority.bands) {
          val dist = abs(((hue - band.centerDeg + 540f) % 360f) - 180f)
          var weight = max(0f, 1f - dist / band.widthDeg.coerceAtLeast(1f)) * satGate
          weight = weight * weight * (3f - 2f * weight)
          dh += band.hueShift * weight
          ds += band.satShift * weight
          dl += band.lumShift * weight
          total += weight
        }
        val div = max(1f, total)
        hue += dh / div
        sat = (sat + ds / div / 100f).coerceIn(0f, 1f)
        lum = (lum + dl / div / 100f).coerceIn(0f, 1f)

        val graded = hslToRgb(hue, sat, lum)
        var gr = graded[0].toFloat()
        var gg = graded[1].toFloat()
        var gb = graded[2].toFloat()

        val weights = floatArrayOf(max(0f, 1f - 2f * lum), 1f - abs(2f * lum - 1f), max(0f, 2f * lum - 1f))
        for (j in 0 until 3) {
          val (th, ts, tAmount) = tones[j]
          val wTone = weights[j] * tAmount
          if (wTone > 0.0005f) {
            val ink = hslToRgb(th, ts, lum)
            gr += (ink[0] - gr) * wTone
            gg += (ink[1] - gg) * wTone
            gb += (ink[2] - gb) * wTone
          }
        }
        r = gr.roundToInt().coerceIn(0, 255)
        g = gg.roundToInt().coerceIn(0, 255)
        b = gb.roundToInt().coerceIn(0, 255)
      }

      if (doBasic) {
        var rf = (r * brightFactor - 128f) * contrastFactor + 128f
        var gf = (g * brightFactor - 128f) * contrastFactor + 128f
        var bf = (b * brightFactor - 128f) * contrastFactor + 128f
        rf = rf.coerceIn(0f, 255f)
        gf = gf.coerceIn(0f, 255f)
        bf = bf.coerceIn(0f, 255f)

        if (abs(basic.hueDeg) > 0.5f || abs(satFactor - 1f) > 0.005f) {
          val hsl = rgbToHsl(rf.roundToInt(), gf.roundToInt(), bf.roundToInt())
          val rgbOut = hslToRgb(hsl[0] + basic.hueDeg, hsl[1] * satFactor, hsl[2])
          rf = rgbOut[0].toFloat()
          gf = rgbOut[1].toFloat()
          bf = rgbOut[2].toFloat()
        }
        if (grayMix > 0.001f) {
          val lum = 0.2126f * rf + 0.7152f * gf + 0.0722f * bf
          rf += (lum - rf) * grayMix
          gf += (lum - gf) * grayMix
          bf += (lum - bf) * grayMix
        }
        r = rf.roundToInt().coerceIn(0, 255)
        g = gf.roundToInt().coerceIn(0, 255)
        b = bf.roundToInt().coerceIn(0, 255)
      }

      pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    if (doBasic && basic.blurPx > 0.5f) {
      boxBlurRgba(pixels, w, h, basic.blurPx.roundToInt().coerceIn(1, 24))
    }

    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
  }

  private fun boxBlurRgba(pixels: IntArray, w: Int, h: Int, radius: Int) {
    val tmp = IntArray(pixels.size)
    val diam = radius * 2 + 1
    // Horizontal pass
    for (y in 0 until h) {
      val row = y * w
      for (x in 0 until w) {
        var sa = 0
        var sr = 0
        var sg = 0
        var sb = 0
        for (dx in -radius..radius) {
          val sx = (x + dx).coerceIn(0, w - 1)
          val p = pixels[row + sx]
          sa += (p ushr 24) and 0xFF
          sr += (p ushr 16) and 0xFF
          sg += (p ushr 8) and 0xFF
          sb += p and 0xFF
        }
        tmp[row + x] = ((sa / diam) shl 24) or ((sr / diam) shl 16) or ((sg / diam) shl 8) or (sb / diam)
      }
    }
    // Vertical pass
    for (y in 0 until h) {
      val row = y * w
      for (x in 0 until w) {
        var sa = 0
        var sr = 0
        var sg = 0
        var sb = 0
        for (dy in -radius..radius) {
          val sy = (y + dy).coerceIn(0, h - 1)
          val p = tmp[sy * w + x]
          sa += (p ushr 24) and 0xFF
          sr += (p ushr 16) and 0xFF
          sg += (p ushr 8) and 0xFF
          sb += p and 0xFF
        }
        pixels[row + x] = ((sa / diam) shl 24) or ((sr / diam) shl 16) or ((sg / diam) shl 8) or (sb / diam)
      }
    }
  }

  private class PreparedRule(
    val sr: Int,
    val sg: Int,
    val sb: Int,
    val sLum: Float,
    val tr: Int,
    val tg: Int,
    val tb: Int,
    val tol: Float,
    val soft: Float,
    val strength: Float,
    val method: ChromaticMethod,
    val region: com.example.domain.model.NormalizedRect?,
  )
}
