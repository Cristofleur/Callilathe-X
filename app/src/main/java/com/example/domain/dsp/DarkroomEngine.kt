package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.model.CurvePoint
import com.example.domain.model.OpticalGradeState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class HistogramData(
  val rBins: IntArray,
  val gBins: IntArray,
  val bBins: IntArray,
  val lumaBins: IntArray,
  val shadowClipFraction: Float,
  val highlightClipFraction: Float,
)

data class OpticalPreset(
  val name: String,
  val grade: OpticalGradeState,
)

object DarkroomEngine {

  val BUILT_IN_PRESETS: List<OpticalPreset> =
    listOf(
      OpticalPreset(
        "Nocturnal Velvet",
        OpticalGradeState(
          masterCurve = listOf(CurvePoint(0f, 0f), CurvePoint(64f, 34f), CurvePoint(128f, 112f), CurvePoint(191f, 204f), CurvePoint(255f, 255f)),
          temperature = -18f,
          tint = 15f,
          vibrance = 18f,
        ),
      ),
      OpticalPreset(
        "Silver Gelatin",
        OpticalGradeState(
          masterCurve = listOf(CurvePoint(0f, 0f), CurvePoint(64f, 48f), CurvePoint(128f, 128f), CurvePoint(191f, 212f), CurvePoint(255f, 255f)),
          gradientMapMix = 100f,
          darkArgb = 0xFF090909.toInt(),
          midArgb = 0xFF777777.toInt(),
          lightArgb = 0xFFF4F1E9.toInt(),
        ),
      ),
      OpticalPreset(
        "Arterial Print",
        OpticalGradeState(
          gradientMapMix = 85f,
          darkArgb = 0xFF190817.toInt(),
          midArgb = 0xFFA3263F.toInt(),
          lightArgb = 0xFFEFC890.toInt(),
        ),
      ),
      OpticalPreset(
        "Acid Editorial",
        OpticalGradeState(
          gradientMapMix = 85f,
          darkArgb = 0xFF151528.toInt(),
          midArgb = 0xFF6A9A47.toInt(),
          lightArgb = 0xFFF7EC91.toInt(),
          vibrance = 25f,
        ),
      ),
      OpticalPreset(
        "Newsprint",
        OpticalGradeState(
          halftone = 85f,
          dotSize = 8f,
          threshold = 15f,
        ),
      ),
    )

  /**
   * Builds a smooth 256-entry tone curve LUT using Fritsch–Carlson monotonic cubic
   * Hermite interpolation so control points never introduce unwanted overshoot/ringing.
   */
  fun buildCurveLut(points: List<CurvePoint>): IntArray {
    val lut = IntArray(256)
    val raw =
      if (points.size < 2) OpticalGradeState.defaultCurve()
      else points.sortedBy { it.x }.map { CurvePoint(it.x.coerceIn(0f, 255f), it.y.coerceIn(0f, 255f)) }

    // Deduplicate identical x coordinates to avoid division by zero
    val sorted = ArrayList<CurvePoint>(raw.size)
    for (pt in raw) {
      if (sorted.isNotEmpty() && pt.x - sorted.last().x < 0.05f) {
        sorted[sorted.lastIndex] = pt
      } else {
        sorted.add(pt)
      }
    }
    if (sorted.size < 2) {
      val c = (sorted.firstOrNull()?.y ?: 128f).roundToInt().coerceIn(0, 255)
      lut.fill(c)
      return lut
    }

    val n = sorted.size
    val dx = FloatArray(n - 1)
    val m = FloatArray(n - 1)
    for (i in 0 until n - 1) {
      dx[i] = (sorted[i + 1].x - sorted[i].x).coerceAtLeast(0.05f)
      m[i] = (sorted[i + 1].y - sorted[i].y) / dx[i]
    }
    val tangents = FloatArray(n)
    tangents[0] = m[0]
    tangents[n - 1] = m[n - 2]
    for (i in 1 until n - 1) {
      tangents[i] = if (m[i - 1] * m[i] <= 0f) 0f else (m[i - 1] + m[i]) * 0.5f
    }
    for (i in 0 until n - 1) {
      if (abs(m[i]) < 1e-5f) {
        tangents[i] = 0f
        tangents[i + 1] = 0f
      } else {
        val a = tangents[i] / m[i]
        val b = tangents[i + 1] / m[i]
        val sq = a * a + b * b
        if (sq > 9f) {
          val tau = 3f / sqrt(sq)
          tangents[i] = tau * a * m[i]
          tangents[i + 1] = tau * b * m[i]
        }
      }
    }

    var seg = 0
    for (i in 0 until 256) {
      val v =
        when {
          i <= sorted.first().x -> sorted.first().y
          i >= sorted.last().x -> sorted.last().y
          else -> {
            while (seg < n - 2 && i > sorted[seg + 1].x) seg++
            val h = dx[seg]
            val t = ((i - sorted[seg].x) / h).coerceIn(0f, 1f)
            val t2 = t * t
            val t3 = t2 * t
            val h00 = 2f * t3 - 3f * t2 + 1f
            val h10 = t3 - 2f * t2 + t
            val h01 = -2f * t3 + 3f * t2
            val h11 = t3 - t2
            h00 * sorted[seg].y + h10 * h * tangents[seg] + h01 * sorted[seg + 1].y + h11 * h * tangents[seg + 1]
          }
        }
      lut[i] = v.roundToInt().coerceIn(0, 255)
    }
    return lut
  }

  /** Trilinear interpolation across a flattened size^3 * 3 3D LUT in [0..1] RGB space. */
  fun sampleLutTrilinear(
    lutSize: Int,
    flatRgb: List<Float>,
    r01: Float,
    g01: Float,
    b01: Float,
    out: FloatArray,
  ) {
    val n = lutSize - 1
    val fr = (r01 * n).coerceIn(0f, n.toFloat())
    val fg = (g01 * n).coerceIn(0f, n.toFloat())
    val fb = (b01 * n).coerceIn(0f, n.toFloat())
    val r0 = fr.toInt().coerceIn(0, n)
    val g0 = fg.toInt().coerceIn(0, n)
    val b0 = fb.toInt().coerceIn(0, n)
    val r1 = min(r0 + 1, n)
    val g1 = min(g0 + 1, n)
    val b1 = min(b0 + 1, n)
    val dr = fr - r0
    val dg = fg - g0
    val db = fb - b0

    fun idx(ri: Int, gi: Int, bi: Int): Int = ((bi * lutSize + gi) * lutSize + ri) * 3
    val i000 = idx(r0, g0, b0); val i100 = idx(r1, g0, b0)
    val i010 = idx(r0, g1, b0); val i110 = idx(r1, g1, b0)
    val i001 = idx(r0, g0, b1); val i101 = idx(r1, g0, b1)
    val i011 = idx(r0, g1, b1); val i111 = idx(r1, g1, b1)

    for (c in 0 until 3) {
      val c00 = flatRgb[i000 + c] * (1f - dr) + flatRgb[i100 + c] * dr
      val c10 = flatRgb[i010 + c] * (1f - dr) + flatRgb[i110 + c] * dr
      val c01 = flatRgb[i001 + c] * (1f - dr) + flatRgb[i101 + c] * dr
      val c11 = flatRgb[i011 + c] * (1f - dr) + flatRgb[i111 + c] * dr
      val c0 = c00 * (1f - dg) + c10 * dg
      val c1 = c01 * (1f - dg) + c11 * dg
      out[c] = (c0 * (1f - db) + c1 * db).coerceIn(0f, 1f)
    }
  }

  /**
   * Computes rendered RGB temperature/tint neutralization offsets from a sampled neutral pixel.
   * Explicitly labeled as SDR RGB shift (distinct from sensor RAW white balance).
   */
  fun estimateWhiteBalanceShift(argb: Int): Pair<Float, Float> {
    val r = Color.red(argb).coerceAtLeast(1).toFloat()
    val g = Color.green(argb).coerceAtLeast(1).toFloat()
    val b = Color.blue(argb).coerceAtLeast(1).toFloat()
    val avg = (r + g + b) / 3f
    // If sampled region is blue-heavy (cool), push warm (+temp); if red-heavy, push cool (-temp)
    val tempShift = (((b - r) / avg) * 95f).coerceIn(-100f, 100f)
    // If green-heavy, push magenta (+tint); if magenta-heavy, push green (-tint)
    val tintShift = (((g - (r + b) * 0.5f) / avg) * 110f).coerceIn(-100f, 100f)
    return tempShift to tintShift
  }

  fun computeHistogram(source: Bitmap): HistogramData {
    val rBins = IntArray(64)
    val gBins = IntArray(64)
    val bBins = IntArray(64)
    val lBins = IntArray(64)
    if (source.isRecycled || source.width <= 0 || source.height <= 0) {
      return HistogramData(rBins, gBins, bBins, lBins, 0f, 0f)
    }
    val w = min(128, source.width)
    val h = min(128, source.height)
    val bmp = if (source.width == w && source.height == h) source else Bitmap.createScaledBitmap(source, w, h, true)
    val pixels = IntArray(w * h)
    bmp.getPixels(pixels, 0, w, 0, 0, w, h)
    if (bmp !== source) bmp.recycle()

    var totalOpaque = 0
    var shadowClip = 0
    var highlightClip = 0
    for (p in pixels) {
      val a = (p ushr 24) and 0xFF
      if (a < 16) continue
      totalOpaque++
      val r = (p ushr 16) and 0xFF
      val g = (p ushr 8) and 0xFF
      val b = p and 0xFF
      val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b).roundToInt().coerceIn(0, 255)
      if (lum <= 3) shadowClip++
      if (lum >= 252) highlightClip++
      rBins[r shr 2]++
      gBins[g shr 2]++
      bBins[b shr 2]++
      lBins[lum shr 2]++
    }
    val denom = totalOpaque.coerceAtLeast(1).toFloat()
    return HistogramData(
      rBins = rBins,
      gBins = gBins,
      bBins = bBins,
      lumaBins = lBins,
      shadowClipFraction = shadowClip / denom,
      highlightClipFraction = highlightClip / denom,
    )
  }

  /**
   * Parses standard `.cube` 3D LUT text files into flattened RGB triplet floats [0..1].
   */
  fun parseCubeLut(cubeText: String): Pair<Int, List<Float>>? {
    var size = 0
    val data = ArrayList<Float>()
    cubeText.lineSequence().forEach { rawLine ->
      val line = rawLine.substringBefore('#').trim()
      if (line.isEmpty()) return@forEach
      if (line.startsWith("LUT_3D_SIZE", ignoreCase = true)) {
        size = line.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull() ?: 0
      } else if (line.first().isDigit() || line.first() == '-' || line.first() == '.') {
        val parts = line.split(Regex("\\s+"))
        if (parts.size >= 3) {
          val r = parts[0].toFloatOrNull()
          val g = parts[1].toFloatOrNull()
          val b = parts[2].toFloatOrNull()
          if (r != null && g != null && b != null) {
            data.add(r.coerceIn(0f, 1f))
            data.add(g.coerceIn(0f, 1f))
            data.add(b.coerceIn(0f, 1f))
          }
        }
      }
    }
    if (size < 2 || data.size != size * size * size * 3) return null
    return size to data
  }

  fun applyOpticalGrade(
    source: Bitmap,
    grade: OpticalGradeState,
    dotScale: Float = 1f,
  ): Bitmap {
    if (grade.isIdentity) return source
    val w = source.width
    val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)

    // Chromatic aberration subtle lateral RGB shift (P1)
    if (abs(grade.chromaticAberration) > 0.5f) {
      val orig = pixels.copyOf()
      val shiftMax = (grade.chromaticAberration / 100f) * max(w, h) * 0.008f
      val cx = w * 0.5f
      val cy = h * 0.5f
      for (y in 0 until h) {
        for (x in 0 until w) {
          val idx = y * w + x
          val a = (orig[idx] ushr 24) and 0xFF
          if (a == 0) continue
          val nx = (x - cx) / max(cx, 1f)
          val ny = (y - cy) / max(cy, 1f)
          val sxR = (x + nx * shiftMax).roundToInt().coerceIn(0, w - 1)
          val syR = (y + ny * shiftMax).roundToInt().coerceIn(0, h - 1)
          val sxB = (x - nx * shiftMax).roundToInt().coerceIn(0, w - 1)
          val syB = (y - ny * shiftMax).roundToInt().coerceIn(0, h - 1)
          val r = (orig[syR * w + sxR] ushr 16) and 0xFF
          val g = (orig[idx] ushr 8) and 0xFF
          val b = orig[syB * w + sxB] and 0xFF
          pixels[idx] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
      }
    }

    val masterLut = buildCurveLut(grade.masterCurve)
    val rLut = buildCurveLut(grade.redCurve)
    val gLut = buildCurveLut(grade.greenCurve)
    val bLut = buildCurveLut(grade.blueCurve)

    val loR = Color.red(grade.darkArgb).toFloat()
    val loG = Color.green(grade.darkArgb).toFloat()
    val loB = Color.blue(grade.darkArgb).toFloat()
    val midR = Color.red(grade.midArgb).toFloat()
    val midG = Color.green(grade.midArgb).toFloat()
    val midB = Color.blue(grade.midArgb).toFloat()
    val hiR = Color.red(grade.lightArgb).toFloat()
    val hiG = Color.green(grade.lightArgb).toFloat()
    val hiB = Color.blue(grade.lightArgb).toFloat()

    val gain = 2f.pow(grade.exposure / 100f)
    val contrastFactor = 1f + grade.contrast / 100f
    val dehazeFactor = 1f + (grade.dehaze / 100f) * 0.45f
    val dehazeBlack = (grade.dehaze / 100f) * 18f
    val cell = max(2f, grade.dotSize * dotScale)
    val mapMix = (grade.gradientMapMix / 100f).coerceIn(0f, 1f)
    val threshMix = (grade.threshold / 100f).coerceIn(0f, 1f)
    val halfMix = (grade.halftone / 100f).coerceIn(0f, 1f)
    val satAdj = grade.saturation / 100f
    val warm = grade.temperature * 0.65f
    val tint = grade.tint * 0.45f
    val vig = grade.vignetteAmount / 100f
    val grain = grade.grainAmount
    val hasLut = grade.lutSize >= 2 && grade.lutDataFlatRgb.size == grade.lutSize * grade.lutSize * grade.lutSize * 3
    val lutMix = (grade.lutMix / 100f).coerceIn(0f, 1f)
    val hasMasks = grade.localMasks.isNotEmpty()

    for (y in 0 until h) {
      val py = (y + 0.5f) / h
      val row = y * w
      for (x in 0 until w) {
        val idx = row + x
        val p = pixels[idx]
        val a = (p ushr 24) and 0xFF
        if (a == 0) continue

        var r = ((p ushr 16) and 0xFF).toFloat()
        var g = ((p ushr 8) and 0xFF).toFloat()
        var b = (p and 0xFF).toFloat()

        // Local gradient masks (P1)
        var localGain = 1f
        var localContrast = 0f
        var localSat = 0f
        if (hasMasks) {
          val px = (x + 0.5f) / w
          for (m in grade.localMasks) {
            var wMask =
              if (m.isRadial) {
                val dist = hypot(px - m.startX, py - m.startY)
                val inner = m.radius * (1f - m.feather.coerceIn(0.05f, 1f))
                (1f - ((dist - inner) / (m.radius - inner).coerceAtLeast(0.001f))).coerceIn(0f, 1f)
              } else {
                val vx = m.endX - m.startX
                val vy = m.endY - m.startY
                val len2 = (vx * vx + vy * vy).coerceAtLeast(0.0001f)
                val proj = ((px - m.startX) * vx + (py - m.startY) * vy) / len2
                (1f - proj).coerceIn(0f, 1f)
              }
            if (m.invert) wMask = 1f - wMask
            localGain *= 2f.pow((m.exposure / 100f) * wMask)
            localContrast += (m.contrast / 100f) * wMask
            localSat += (m.saturation / 100f) * wMask
          }
        }

        val yNorm = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
        val lift =
          grade.shadows * (1f - yNorm) * (1f - yNorm) * 0.9f +
            grade.highlights * yNorm * yNorm * 0.9f +
            grade.blacks * (1f - yNorm).pow(5) +
            grade.whites * yNorm.pow(5)

        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val pixSat = (maxC - minC) / 255f

        val effGain = gain * localGain
        var rr = (r * effGain + lift + warm + tint - dehazeBlack)
        var gg = (g * effGain + lift - tint - dehazeBlack)
        var bb = (b * effGain + lift - warm + tint - dehazeBlack)

        val effContrast = contrastFactor * dehazeFactor + localContrast
        if (abs(effContrast - 1f) > 0.001f) {
          rr = (rr - 128f) * effContrast + 128f
          gg = (gg - 128f) * effContrast + 128f
          bb = (bb - 128f) * effContrast + 128f
        }

        rr = rLut[masterLut[rr.roundToInt().coerceIn(0, 255)]].toFloat()
        gg = gLut[masterLut[gg.roundToInt().coerceIn(0, 255)]].toFloat()
        bb = bLut[masterLut[bb.roundToInt().coerceIn(0, 255)]].toFloat()

        // 3D LUT lookup (P1)
        if (hasLut && lutMix > 0.001f) {
          val n = grade.lutSize - 1
          val lr = (rr / 255f * n).coerceIn(0f, n.toFloat())
          val lg = (gg / 255f * n).coerceIn(0f, n.toFloat())
          val lb = (bb / 255f * n).coerceIn(0f, n.toFloat())
          val ir = lr.roundToInt().coerceIn(0, n)
          val ig = lg.roundToInt().coerceIn(0, n)
          val ib = lb.roundToInt().coerceIn(0, n)
          val baseIdx = ((ib * grade.lutSize + ig) * grade.lutSize + ir) * 3
          if (baseIdx + 2 < grade.lutDataFlatRgb.size) {
            rr += (grade.lutDataFlatRgb[baseIdx] * 255f - rr) * lutMix
            gg += (grade.lutDataFlatRgb[baseIdx + 1] * 255f - gg) * lutMix
            bb += (grade.lutDataFlatRgb[baseIdx + 2] * 255f - bb) * lutMix
          }
        }

        val lum = 0.2126f * rr + 0.7152f * gg + 0.0722f * bb
        val vibScale =
          1f +
            (grade.vibrance / 100f) * (if (grade.vibrance > 0f) (1f - pixSat) else 1f) +
            satAdj +
            localSat
        val satFactor = max(0f, vibScale)
        rr = lum + (rr - lum) * satFactor
        gg = lum + (gg - lum) * satFactor
        bb = lum + (bb - lum) * satFactor

        val t = (lum / 255f).coerceIn(0f, 1f)
        if (mapMix > 0.001f) {
          val inkR = if (t < 0.5f) loR + (midR - loR) * t * 2f else midR + (hiR - midR) * (t - 0.5f) * 2f
          val inkG = if (t < 0.5f) loG + (midG - loG) * t * 2f else midG + (hiG - midG) * (t - 0.5f) * 2f
          val inkB = if (t < 0.5f) loB + (midB - loB) * t * 2f else midB + (hiB - midB) * (t - 0.5f) * 2f
          rr += (inkR - rr) * mapMix
          gg += (inkG - gg) * mapMix
          bb += (inkB - bb) * mapMix
        }

        if (threshMix > 0.001f) {
          val bw = if (lum >= grade.thresholdLevel) 255f else 0f
          rr += (bw - rr) * threshMix
          gg += (bw - gg) * threshMix
          bb += (bw - bb) * threshMix
        }

        if (halfMix > 0.001f) {
          val dist = hypot((x % cell) / cell - 0.5f, (y % cell) / cell - 0.5f)
          val dotVal = if (dist < sqrt(max(0f, 1f - t)) * 0.71f) 0f else 255f
          rr += (dotVal - rr) * halfMix
          gg += (dotVal - gg) * halfMix
          bb += (dotVal - bb) * halfMix
        }

        if (vig > 0.001f) {
          val px = (x + 0.5f) / w
          val pyN = (y + 0.5f) / h
          val edge = min(1f, hypot((px - 0.5f) * 2f, (pyN - 0.5f) * 2f))
          val v = 1f - vig * edge * edge
          rr *= v
          gg *= v
          bb *= v
        }

        if (grain > 0.1f) {
          var hash = (idx xor -0x61c88647) * -0x61c88647
          hash = hash xor (hash ushr 16)
          val noise = ((hash and 0xFFFF) / 65535f - 0.5f) * grain * 1.25f
          rr += noise
          gg += noise
          bb += noise
        }

        pixels[idx] =
          (a shl 24) or
            (rr.roundToInt().coerceIn(0, 255) shl 16) or
            (gg.roundToInt().coerceIn(0, 255) shl 8) or
            bb.roundToInt().coerceIn(0, 255)
      }
    }

    // Spatial microcontrast / sharpness / clarity / texture / noise reduction
    val totalSharpen = (grade.sharpness / 100f * 0.8f) + (grade.clarity / 100f * 0.55f) + (grade.texture / 100f * 0.4f)
    if (abs(totalSharpen) > 0.01f || grade.noiseReduction > 0.5f) {
      val original = pixels.copyOf()
      val nrMix = (grade.noiseReduction / 100f).coerceIn(0f, 0.85f)
      for (y in 1 until h - 1) {
        for (x in 1 until w - 1) {
          val idx = y * w + x
          val p = original[idx]
          val a = (p ushr 24) and 0xFF
          if (a == 0) continue

          val pL = original[idx - 1]
          val pR = original[idx + 1]
          val pU = original[idx - w]
          val pD = original[idx + w]
          var avgR = 0f
          var avgG = 0f
          var avgB = 0f
          var cnt = 0
          for (nb in intArrayOf(pL, pR, pU, pD)) {
            if (((nb ushr 24) and 0xFF) > 0) {
              avgR += (nb ushr 16) and 0xFF
              avgG += (nb ushr 8) and 0xFF
              avgB += nb and 0xFF
              cnt++
            }
          }
          if (cnt > 0) {
            avgR /= cnt
            avgG /= cnt
            avgB /= cnt
            var rr = ((p ushr 16) and 0xFF).toFloat()
            var gg = ((p ushr 8) and 0xFF).toFloat()
            var bb = (p and 0xFF).toFloat()
            if (nrMix > 0.001f) {
              rr += (avgR - rr) * nrMix
              gg += (avgG - gg) * nrMix
              bb += (avgB - bb) * nrMix
            }
            if (abs(totalSharpen) > 0.001f) {
              rr += totalSharpen * (rr - avgR)
              gg += totalSharpen * (gg - avgG)
              bb += totalSharpen * (bb - avgB)
            }
            pixels[idx] =
              (a shl 24) or
                (rr.roundToInt().coerceIn(0, 255) shl 16) or
                (gg.roundToInt().coerceIn(0, 255) shl 8) or
                bb.roundToInt().coerceIn(0, 255)
          }
        }
      }
    }

    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, w, 0, 0, w, h)
    return out
  }
}
