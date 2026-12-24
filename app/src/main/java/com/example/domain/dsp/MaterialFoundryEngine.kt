package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.example.domain.model.MaterialDiagnosticMetrics
import com.example.domain.model.MaterialFinishSpec
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.MaterialRepeatMode
import com.example.domain.model.MaterialSourceKind
import com.example.domain.model.MaterialWearStroke
import com.example.domain.model.ProceduralMaterialKind
import com.example.domain.model.SeamlessRepeatSpec
import com.example.domain.model.SharedLightRig
import com.example.domain.model.SwatchCaptureSpec
import com.example.domain.model.WearBrushMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Result bundle containing every authored/estimated channel for a MaterialRecipe.
 * Single-photo maps are explicit 2D estimates, never photogrammetry.
 */
data class MaterialChannelBundle(
  val albedo: Bitmap,
  val reliefMap: Bitmap,
  val roughnessMap: Bitmap,
  val wearMask: Bitmap,
  val litTile: Bitmap,
  val metrics: MaterialDiagnosticMetrics,
) {
  fun recycleAll() {
    listOf(albedo, reliefMap, roughnessMap, wearMask, litTile).forEach {
      if (!it.isRecycled) it.recycle()
    }
  }
}

/**
 * M4 — Material Foundry deterministic pixel synthesis, swatch rectification,
 * uneven-lighting removal, seamless join healing, wear mask rasterization,
 * and 2D simulated lighting engine.
 * Strictly isolated from UI Vestiary wardrobe state.
 */
object MaterialFoundryEngine {

  const val HONEST_MAPS_DISCLOSURE =
    "Relief and roughness maps derived from a single image are 2D estimates, not photogrammetry."

  /**
   * Generates the full multi-channel bundle (albedo, relief, roughness, wear mask, lit tile)
   * and objective seam diagnostics for a [MaterialRecipe] under a [SharedLightRig].
   */
  fun renderBundle(
    recipe: MaterialRecipe,
    light: SharedLightRig,
    capturedSource: Bitmap? = null,
    sizePx: Int = 256,
  ): MaterialChannelBundle {
    val startMs = System.currentTimeMillis()
    val size = sizePx.coerceIn(64, 1024)
    val n = size * size
    val tex = recipe.texture
    val fin = recipe.finish

    val rawAlbedoPx =
      if (tex.sourceKind == MaterialSourceKind.CAPTURED_PHOTO && capturedSource != null && !capturedSource.isRecycled) {
        val rectified = rectifyAndFlattenSwatch(capturedSource, tex.capture, size)
        val arr = IntArray(n)
        rectified.getPixels(arr, 0, size, 0, 0, size, size)
        rectified.recycle()
        arr
      } else {
        synthesizeProceduralAlbedo(tex.proceduralKind, tex.groundArgb, tex.surfaceArgb, tex.accentArgb, tex.detailScale, tex.intensityPercent, tex.fiberDensity, tex.pittingAmount, tex.seed, size)
      }

    val rawSeam = computeSeamEnergy(rawAlbedoPx, size)
    val tiledAlbedoPx = makeSeamless(rawAlbedoPx, size, tex.repeat)
    val healedSeam = computeSeamEnergy(tiledAlbedoPx, size)
    val reductionPct = if (rawSeam > 0.001f) ((rawSeam - healedSeam) / rawSeam * 100f).coerceIn(0f, 100f) else 0f

    // Build grayscale relief (0..1) and roughness (0..1) maps from seamless albedo + pitting/fibers
    val reliefArr = FloatArray(n)
    val roughArr = FloatArray(n)
    val seedNoise = FloatArray(n)
    var st = tex.seed * 747796405 + 2891336453.toInt()
    for (i in 0 until n) {
      st = st * 1664525 + 1013904223
      seedNoise[i] = ((st.toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0).toFloat()
    }

    val pitAmt = tex.pittingAmount.coerceIn(0f, 1f)
    for (y in 0 until size) {
      val row = y * size
      val fy = y.toFloat() / size.toFloat()
      for (x in 0 until size) {
        val idx = row + x
        val c = tiledAlbedoPx[idx]
        val luma = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
        val fx = x.toFloat() / size.toFloat()
        // Periodic multi-scale pitting for Rotting Gold / aged metal
        val pitCoarse = sin(fx * 2f * PI.toFloat() * 5f + tex.seed * 0.13f) * cos(fy * 2f * PI.toFloat() * 5f)
        val pitFine = if (seedNoise[idx] < pitAmt * 0.08f) 0.48f else 0f
        val pitDip = if (pitAmt > 0.01f) {
          (max(0f, pitCoarse - 0.55f) * 1.3f * pitAmt + pitFine).coerceIn(0f, 0.85f)
        } else 0f
        val h = (luma * 0.85f + 0.15f - pitDip * 0.65f).coerceIn(0f, 1f)
        reliefArr[idx] = h
        roughArr[idx] = (fin.roughness + (1f - h) * 0.25f + pitDip * 0.35f).coerceIn(0.05f, 1f)
      }
    }

    // M4.4: Rasterize non-destructive wear strokes (-1 tarnish/chip, 0 neutral, +1 polish)
    val polishArr = FloatArray(n)
    val tarnishWearArr = FloatArray(n)
    val chipArr = FloatArray(n)
    rasterizeWearStrokes(recipe.wearStrokes, size, polishArr, tarnishWearArr, chipArr)

    // M4.5: Evaluate 2D lighting from SharedLightRig + Finish channels
    val litPx = IntArray(n)
    val reliefPx = IntArray(n)
    val roughPx = IntArray(n)
    val wearPx = IntArray(n)

    val azRad = light.azimuthDeg * (PI.toFloat() / 180f)
    val elRad = light.elevationDeg.coerceIn(5f, 88f) * (PI.toFloat() / 180f)
    val lx = cos(elRad) * cos(azRad)
    val ly = cos(elRad) * sin(azRad)
    val lz = sin(elRad)

    // Detached glint vector
    val glAzRad = (light.azimuthDeg + fin.glintOffsetDeg) * (PI.toFloat() / 180f)
    val gx = cos(elRad) * cos(glAzRad)
    val gy = cos(elRad) * sin(glAzRad)
    val gz = sin(elRad)

    // Anisotropic nap direction (0..360)
    val napRad = fin.napAngleDeg * (PI.toFloat() / 180f)
    val napX = cos(napRad)
    val napY = sin(napRad)

    val lightWarmR = ((Color.red(light.colorArgb) / 255f) + light.warmth * 0.14f).coerceIn(0f, 1.2f)
    val lightWarmG = ((Color.green(light.colorArgb) / 255f) + light.warmth * 0.04f).coerceIn(0f, 1.2f)
    val lightWarmB = ((Color.blue(light.colorArgb) / 255f) - light.warmth * 0.16f).coerceIn(0f, 1.2f)

    val rimR = Color.red(fin.rimColorArgb) / 255f
    val rimG = Color.green(fin.rimColorArgb) / 255f
    val rimB = Color.blue(fin.rimColorArgb) / 255f

    val tarR = Color.red(fin.tarnishColorArgb) / 255f
    val tarG = Color.green(fin.tarnishColorArgb) / 255f
    val tarB = Color.blue(fin.tarnishColorArgb) / 255f

    val polR = Color.red(fin.polishColorArgb) / 255f
    val polG = Color.green(fin.polishColorArgb) / 255f
    val polB = Color.blue(fin.polishColorArgb) / 255f

    val chpR = Color.red(fin.chipSubstrateArgb) / 255f
    val chpG = Color.green(fin.chipSubstrateArgb) / 255f
    val chpB = Color.blue(fin.chipSubstrateArgb) / 255f

    val reliefScale = if (light.enabled && light.linkEmboss) fin.reliefDepth * 7.5f else 0f
    val effectiveFoil = light.enabled && light.linkFoil
    val effectiveFibers = light.enabled && light.linkFibers
    val ambient = if (light.enabled) light.ambient.coerceIn(0.05f, 1f) else 1f
    val lInt = if (light.enabled) light.intensity.coerceIn(0f, 1.5f) else 0f

    val softEdge = recipe.edgeSoftness.coerceIn(0f, 0.4f)

    for (y in 0 until size) {
      val row = y * size
      val yPrev = ((y - 1) + size) % size
      val yNext = (y + 1) % size
      val fy = y.toFloat() / size.toFloat()
      for (x in 0 until size) {
        val xPrev = ((x - 1) + size) % size
        val xNext = (x + 1) % size
        val idx = row + x
        val fx = x.toFloat() / size.toFloat()

        val h = reliefArr[idx]
        val rgh = roughArr[idx]
        val pol = polishArr[idx]
        val tarW = tarnishWearArr[idx]
        val chp = chipArr[idx]

        // Channel debug bitmaps
        val hByte = (h * 255f).roundToInt().coerceIn(0, 255)
        reliefPx[idx] = Color.argb(255, hByte, hByte, hByte)
        val rByte = (rgh * 255f).roundToInt().coerceIn(0, 255)
        roughPx[idx] = Color.argb(255, rByte, rByte, rByte)
        val wByte = ((0.5f + pol * 0.5f - chp * 0.5f - tarW * 0.3f).coerceIn(0f, 1f) * 255f).roundToInt()
        wearPx[idx] = Color.argb(255, wByte, wByte, wByte)

        // Base albedo + tarnish pooling in recesses + localized wear/polish/chipping
        var br = Color.red(tiledAlbedoPx[idx]) / 255f
        var bg = Color.green(tiledAlbedoPx[idx]) / 255f
        var bb = Color.blue(tiledAlbedoPx[idx]) / 255f

        val recess = (1f - h).coerceIn(0f, 1f)
        val totalTarnish = (fin.tarnishAmount * recess.pow(1.4f) + tarW * 0.85f).coerceIn(0f, 0.95f) * (1f - pol * 0.85f)
        br = br * (1f - totalTarnish) + tarR * totalTarnish
        bg = bg * (1f - totalTarnish) + tarG * totalTarnish
        bb = bb * (1f - totalTarnish) + tarB * totalTarnish

        if (pol > 0.01f) {
          val pm = (pol * 0.82f).coerceIn(0f, 0.9f)
          br = br * (1f - pm) + polR * pm
          bg = bg * (1f - pm) + polG * pm
          bb = bb * (1f - pm) + polB * pm
        }
        if (chp > 0.01f) {
          val cm = (chp * 0.92f).coerceIn(0f, 0.96f)
          br = br * (1f - cm) + chpR * cm
          bg = bg * (1f - cm) + chpG * cm
          bb = bb * (1f - cm) + chpB * cm
        }

        // Periodic central difference normal from relief map
        val dhx = (reliefArr[row + xNext] - reliefArr[row + xPrev]) * reliefScale
        val dhy = (reliefArr[yNext * size + x] - reliefArr[yPrev * size + x]) * reliefScale
        val invLen = 1f / sqrt(dhx * dhx + dhy * dhy + 1f)
        val nx = -dhx * invLen
        val ny = -dhy * invLen
        val nz = invLen

        val ndl = (nx * lx + ny * ly + nz * lz).coerceIn(0f, 1f)
        val occ = 1f - fin.occlusionStrength * recess * 0.72f

        // Anisotropic silk/velvet nap sheen: turns dramatically as nap angle rotates against light
        var napBoost = 0f
        if (effectiveFibers && fin.anisotropy > 0.01f) {
          val dotNapLight = nx * napX + ny * napY + (napX * lx + napY * ly) * 0.85f
          val velvetBand = (1f - abs(dotNapLight).coerceIn(0f, 1f)).pow(1.6f)
          val crossAlign = abs(napX * lx + napY * ly).coerceIn(0f, 1f)
          napBoost = fin.anisotropy * (0.18f + 0.52f * velvetBand * (1f - crossAlign * 0.65f)) * lInt
        }

        // Half-vector specular glint (detached angle supported)
        val hx = gx
        val hy = gy
        val hz = gz + 1f
        val hLen = max(0.001f, sqrt(hx * hx + hy * hy + hz * hz))
        val ndh = ((nx * hx + ny * hy + nz * hz) / hLen).coerceIn(0f, 1f)
        val effRough = (rgh - pol * 0.25f).coerceIn(0.08f, 1f)
        val specExp = (4f + (1f - effRough).pow(2f) * 84f)
        val spec = if (effectiveFoil) ndh.pow(specExp) * fin.glintStrength * (1f + pol * 0.6f) * lInt else 0f

        // Grazing/contour rim highlight (Necrotic Pearl signature response)
        val slope = sqrt(nx * nx + ny * ny).coerceIn(0f, 1f)
        val rimLightAlign = ((nx * lx + ny * ly) * 0.5f + 0.5f).coerceIn(0f, 1f)
        val rim = if (effectiveFoil && fin.rimStrength > 0.01f) {
          slope.pow(0.8f) * rimLightAlign.pow(2f) * fin.rimStrength * lInt
        } else 0f

        val diff = ambient + ndl * (1f - ambient * 0.5f) * lInt
        var outR = br * diff * lightWarmR * occ + br * napBoost * 1.15f + spec * (fin.metallic * br + (1f - fin.metallic)) * lightWarmR + rim * rimR
        var outG = bg * diff * lightWarmG * occ + bg * napBoost * 1.05f + spec * (fin.metallic * bg + (1f - fin.metallic)) * lightWarmG + rim * rimG
        var outB = bb * diff * lightWarmB * occ + bb * napBoost * 1.25f + spec * (fin.metallic * bb + (1f - fin.metallic)) * lightWarmB + rim * rimB

        // Subtle edge feathering if requested
        var outA = 255
        if (softEdge > 0.005f) {
          val edgeDist = min(min(fx, 1f - fx), min(fy, 1f - fy))
          val ea = (edgeDist / softEdge).coerceIn(0f, 1f)
          outA = (ea * 255f).roundToInt()
        }

        litPx[idx] = Color.argb(
          outA,
          (outR * 255f).roundToInt().coerceIn(0, 255),
          (outG * 255f).roundToInt().coerceIn(0, 255),
          (outB * 255f).roundToInt().coerceIn(0, 255),
        )
      }
    }

    fun makeBmp(px: IntArray): Bitmap =
      Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
        setPixels(px, 0, size, 0, 0, size, size)
      }

    val dur = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
    return MaterialChannelBundle(
      albedo = makeBmp(tiledAlbedoPx),
      reliefMap = makeBmp(reliefPx),
      roughnessMap = makeBmp(roughPx),
      wearMask = makeBmp(wearPx),
      litTile = makeBmp(litPx),
      metrics = MaterialDiagnosticMetrics(
        rawSeamEnergy = rawSeam,
        healedSeamEnergy = healedSeam,
        reductionPercent = reductionPct,
        renderDurationMs = dur,
        sizePx = size,
      ),
    )
  }

  /**
   * M4.1: Applies 4-corner perspective homography unwarping (bilinear inverse map),
   * crop rect, and adjustable broad uneven-illumination flattening.
   */
  fun rectifyAndFlattenSwatch(
    source: Bitmap,
    capture: SwatchCaptureSpec,
    outSize: Int,
  ): Bitmap {
    val size = outSize.coerceIn(32, 1024)
    val sw = source.width.coerceAtLeast(1)
    val sh = source.height.coerceAtLeast(1)
    val srcPx = IntArray(sw * sh)
    source.getPixels(srcPx, 0, sw, 0, 0, sw, sh)

    val crop = capture.cropRect.clamped()
    val outPx = IntArray(size * size)
    for (y in 0 until size) {
      val vNorm = y.toFloat() / max(1, size - 1)
      val v = crop.top + vNorm * (crop.bottom - crop.top)
      val row = y * size
      for (x in 0 until size) {
        val uNorm = x.toFloat() / max(1, size - 1)
        val u = crop.left + uNorm * (crop.right - crop.left)

        // Bilinear quad mapping from destination (u,v) into source quad (TL, TR, BR, BL)
        val topX = capture.quadTlX + (capture.quadTrX - capture.quadTlX) * u
        val topY = capture.quadTlY + (capture.quadTrY - capture.quadTlY) * u
        val botX = capture.quadBlX + (capture.quadBrX - capture.quadBlX) * u
        val botY = capture.quadBlY + (capture.quadBrY - capture.quadBlY) * u
        val sx = ((topX + (botX - topX) * v) * (sw - 1)).coerceIn(0f, (sw - 1).toFloat())
        val sy = ((topY + (botY - topY) * v) * (sh - 1)).coerceIn(0f, (sh - 1).toFloat())
        outPx[row + x] = sampleBilinear(srcPx, sw, sh, sx, sy)
      }
    }

    val flatStrength = capture.flattenLightingStrength.coerceIn(0f, 1f)
    if (flatStrength > 0.01f) {
      flattenUnevenLightingInPlace(outPx, size, capture.flattenRadiusFraction, flatStrength)
    }

    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
      setPixels(outPx, 0, size, 0, 0, size, size)
    }
  }

  /**
   * Separable low-frequency box-blur illumination estimation and division/normalization.
   * Removes uneven lamp falloff or camera vignetting across photographed swatches.
   */
  private fun flattenUnevenLightingInPlace(
    pixels: IntArray,
    size: Int,
    radiusFraction: Float,
    strength: Float,
  ) {
    val n = size * size
    val luma = FloatArray(n)
    var globalSum = 0.0
    for (i in 0 until n) {
      val c = pixels[i]
      val l = 0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)
      luma[i] = l
      globalSum += l
    }
    val globalMean = (globalSum / n).toFloat().coerceAtLeast(16f)
    val rad = (size * radiusFraction.coerceIn(0.06f, 0.35f)).roundToInt().coerceIn(2, size / 3)

    // Horizontal pass
    val tmp = FloatArray(n)
    for (y in 0 until size) {
      val row = y * size
      var acc = 0f
      var cnt = 0
      for (x in 0 until min(rad, size)) {
        acc += luma[row + x]
        cnt++
      }
      for (x in 0 until size) {
        val addX = x + rad
        if (addX < size) {
          acc += luma[row + addX]
          cnt++
        }
        val remX = x - rad - 1
        if (remX >= 0) {
          acc -= luma[row + remX]
          cnt--
        }
        tmp[row + x] = acc / max(1, cnt)
      }
    }

    // Vertical pass + divide
    for (x in 0 until size) {
      var acc = 0f
      var cnt = 0
      for (y in 0 until min(rad, size)) {
        acc += tmp[y * size + x]
        cnt++
      }
      for (y in 0 until size) {
        val addY = y + rad
        if (addY < size) {
          acc += tmp[addY * size + x]
          cnt++
        }
        val remY = y - rad - 1
        if (remY >= 0) {
          acc -= tmp[remY * size + x]
          cnt--
        }
        val idx = y * size + x
        val localEst = (acc / max(1, cnt)).coerceAtLeast(12f)
        val gain = (globalMean / localEst).coerceIn(0.35f, 3.0f)
        val blendedGain = 1f + (gain - 1f) * strength
        val c = pixels[idx]
        pixels[idx] = Color.argb(
          255,
          (Color.red(c) * blendedGain).roundToInt().coerceIn(0, 255),
          (Color.green(c) * blendedGain).roundToInt().coerceIn(0, 255),
          (Color.blue(c) * blendedGain).roundToInt().coerceIn(0, 255),
        )
      }
    }
  }

  /**
   * M4.2: Converts a raw pixel grid into a seamless repeat tile using offset wrap,
   * mirror 2x2, or half-drop symmetry plus cosine cross-blend join healing.
   */
  fun makeSeamless(rawPx: IntArray, size: Int, spec: SeamlessRepeatSpec): IntArray {
    if (spec.mode == MaterialRepeatMode.NONE) return rawPx.copyOf()
    val out = IntArray(size * size)
    val ox = ((spec.offsetX.coerceIn(0f, 1f) * size).roundToInt()) % size
    val oy = ((spec.offsetY.coerceIn(0f, 1f) * size).roundToInt()) % size
    val half = size / 2

    if (spec.mode == MaterialRepeatMode.MIRROR_XY) {
      for (y in 0 until size) {
        val my = if (y < half) y * 2 else (size - 1 - y) * 2
        val sy = my.coerceIn(0, size - 1)
        val row = y * size
        for (x in 0 until size) {
          val mx = if (x < half) x * 2 else (size - 1 - x) * 2
          val sx = mx.coerceIn(0, size - 1)
          out[row + x] = rawPx[sy * size + sx]
        }
      }
      return out
    }

    // Offset wrap or Half-drop base shift
    for (y in 0 until size) {
      val row = y * size
      val extraX = if (spec.mode == MaterialRepeatMode.HALF_DROP && y >= half) half else 0
      val sy = (y + oy) % size
      for (x in 0 until size) {
        val sx = (x + ox + extraX) % size
        out[row + x] = rawPx[sy * size + sx]
      }
    }

    val heal = spec.healStrength.coerceIn(0f, 1f)
    if (heal > 0.01f) {
      val band = (size * spec.seamWidthFraction.coerceIn(0.04f, 0.40f)).roundToInt().coerceIn(2, half - 1)
      // Heal wrap boundaries symmetrically using raised-cosine cross-fade between shifted and original
      val blendMask = IntArray(size * size)
      for (y in 0 until size) {
        val dyEdge = min(y, size - 1 - y)
        val wy = if (dyEdge < band) {
          0.5f * (1f - cos(PI.toFloat() * dyEdge / band))
        } else 1f
        val row = y * size
        for (x in 0 until size) {
          val dxEdge = min(x, size - 1 - x)
          val wx = if (dxEdge < band) {
            0.5f * (1f - cos(PI.toFloat() * dxEdge / band))
          } else 1f
          val w = 1f - (1f - wx * wy) * heal
          val a = out[row + x]
          val b = rawPx[row + x]
          // Blend edges toward seamless center interior of original swatch
          blendMask[row + x] = lerpArgb(b, a, w)
        }
      }
      // Second pass guarantees exact wrap equality across opposite borders
      val borderBand = max(2, band / 2)
      for (y in 0 until size) {
        val row = y * size
        for (x in 0 until borderBand) {
          val t = 0.5f * (1f - cos(PI.toFloat() * x / borderBand))
          val left = blendMask[row + x]
          val right = blendMask[row + (size - 1 - x)]
          val avg = lerpArgb(left, right, 0.5f)
          val m = (1f - t) * heal
          blendMask[row + x] = lerpArgb(left, avg, m)
          blendMask[row + (size - 1 - x)] = lerpArgb(right, avg, m)
        }
      }
      for (x in 0 until size) {
        for (y in 0 until borderBand) {
          val t = 0.5f * (1f - cos(PI.toFloat() * y / borderBand))
          val top = blendMask[y * size + x]
          val bot = blendMask[(size - 1 - y) * size + x]
          val avg = lerpArgb(top, bot, 0.5f)
          val m = (1f - t) * heal
          blendMask[y * size + x] = lerpArgb(top, avg, m)
          blendMask[(size - 1 - y) * size + x] = lerpArgb(bot, avg, m)
        }
      }
      return blendMask
    }
    return out
  }

  /**
   * Computes average L1 RGB discontinuity across the horizontal and vertical wrap seams.
   * Lower values indicate cleaner seamless tiling.
   */
  fun computeSeamEnergy(pixels: IntArray, size: Int): Float {
    if (size < 2) return 0f
    var diffSum = 0.0
    for (y in 0 until size) {
      val l = pixels[y * size]
      val r = pixels[y * size + (size - 1)]
      diffSum += abs(Color.red(l) - Color.red(r)) + abs(Color.green(l) - Color.green(r)) + abs(Color.blue(l) - Color.blue(r))
    }
    for (x in 0 until size) {
      val t = pixels[x]
      val b = pixels[(size - 1) * size + x]
      diffSum += abs(Color.red(t) - Color.red(b)) + abs(Color.green(t) - Color.green(b)) + abs(Color.blue(t) - Color.blue(b))
    }
    return (diffSum / (size * 2.0 * 3.0)).toFloat()
  }

  /**
   * Synthesizes a 3-ink seamless periodic procedural albedo map matching the Magnum Opus studies.
   */
  fun synthesizeProceduralAlbedo(
    kind: ProceduralMaterialKind,
    groundArgb: Int,
    surfaceArgb: Int,
    accentArgb: Int,
    detailScale: Float,
    intensityPercent: Float,
    fiberDensity: Float,
    pittingAmount: Float,
    seedInput: Int,
    size: Int,
  ): IntArray {
    val ar = Color.red(groundArgb).toFloat()
    val ag = Color.green(groundArgb).toFloat()
    val ab = Color.blue(groundArgb).toFloat()
    val br = Color.red(surfaceArgb).toFloat()
    val bg = Color.green(surfaceArgb).toFloat()
    val bb = Color.blue(surfaceArgb).toFloat()
    val cr = Color.red(accentArgb).toFloat()
    val cg = Color.green(accentArgb).toFloat()
    val cb = Color.blue(accentArgb).toFloat()

    val k = (intensityPercent / 100f).coerceIn(0f, 1f)
    val freq = (size / detailScale.coerceIn(4f, 64f)).roundToInt().coerceIn(2, 24)
    val twoPi = (2.0 * PI).toFloat()
    var seed = seedInput
    fun nextRand(): Float {
      seed = seed * 1664525 + 1013904223
      return ((seed.toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0).toFloat()
    }

    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      val v = y.toFloat() / size.toFloat()
      val row = y * size
      for (x in 0 until size) {
        val u = x.toFloat() / size.toFloat()
        val n = nextRand()
        val raw = when (kind) {
          ProceduralMaterialKind.PAPER -> {
            0.32f * n + 0.34f * (0.5f + 0.5f * sin(u * twoPi * freq + sin(v * twoPi * 3f))) + 0.18f * cos(v * twoPi * freq)
          }
          ProceduralMaterialKind.GRAIN -> 0.25f + 0.75f * n
          ProceduralMaterialKind.VELVET -> {
            val fold = 0.5f + 0.5f * sin(u * twoPi * 2f + sin(v * twoPi * 2f) * 0.9f)
            val fiber = 0.5f + 0.5f * sin((u * 3f + v * freq * 2.5f) * twoPi)
            (0.55f * fold + 0.30f * fiber * fiberDensity + 0.15f * n).coerceIn(0f, 1f)
          }
          ProceduralMaterialKind.BRUSHED_METAL -> {
            val streak = 0.5f + 0.5f * sin(v * twoPi * freq * 2f + sin(v * twoPi * 3f))
            val pit = if (n < pittingAmount * 0.06f) -0.45f else 0f
            (0.68f * streak + 0.20f * n + 0.12f * cos(u * twoPi * 2f) + pit).coerceIn(0f, 1f)
          }
          ProceduralMaterialKind.WEAVE -> {
            val warp = 0.5f + 0.5f * sin(u * twoPi * freq * 2f)
            val weft = 0.5f + 0.5f * cos(v * twoPi * freq * 2f)
            (0.45f * warp + 0.45f * weft + 0.1f * n).coerceIn(0f, 1f)
          }
          ProceduralMaterialKind.HALFTONE -> {
            val gx = (u * freq) % 1f - 0.5f
            val gy = (v * freq) % 1f - 0.5f
            if (hypot(gx, gy) < 0.32f) 1f else 0.08f
          }
          ProceduralMaterialKind.MARBLE -> {
            val vein = (0.5f + 0.5f * sin(u * twoPi * 2f + 1.8f * sin(v * twoPi * 2f) + sin((u + v) * twoPi))).pow(3.2f)
            (0.18f * n * 0.35f + vein * 0.92f).coerceIn(0f, 1f)
          }
        }
        val t = (raw * k).coerceIn(0f, 1f)
        val r: Float
        val g: Float
        val b: Float
        if (t < 0.65f) {
          val m = t / 0.65f
          r = ar + (br - ar) * m
          g = ag + (bg - ag) * m
          b = ab + (bb - ab) * m
        } else {
          val m = (t - 0.65f) / 0.35f
          r = br + (cr - br) * m
          g = bg + (cg - bg) * m
          b = bb + (cb - bb) * m
        }
        pixels[row + x] = Color.argb(
          255,
          r.roundToInt().coerceIn(0, 255),
          g.roundToInt().coerceIn(0, 255),
          b.roundToInt().coerceIn(0, 255),
        )
      }
    }
    return pixels
  }

  private fun rasterizeWearStrokes(
    strokes: List<MaterialWearStroke>,
    size: Int,
    polishOut: FloatArray,
    tarnishOut: FloatArray,
    chipOut: FloatArray,
  ) {
    for (stroke in strokes) {
      if (stroke.points.isEmpty()) continue
      val radPx = (stroke.radiusFraction.coerceIn(0.01f, 0.35f) * size).coerceAtLeast(2f)
      val rCeil = radPx.roundToInt() + 1
      val strength = stroke.strength.coerceIn(0f, 1f)
      val hard = stroke.hardness.coerceIn(0.05f, 1f)

      val samples = buildList {
        add(stroke.points.first())
        for (i in 1 until stroke.points.size) {
          val a = stroke.points[i - 1]
          val b = stroke.points[i]
          val steps = max(1, (hypot((b.x - a.x) * size, (b.y - a.y) * size) / (radPx * 0.45f)).roundToInt())
          for (s in 1..steps) {
            val f = s.toFloat() / steps.toFloat()
            add(com.example.domain.model.NormalizedPoint(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f))
          }
        }
      }

      for (pt in samples) {
        val cx = (pt.x.coerceIn(0f, 1f) * (size - 1)).roundToInt()
        val cy = (pt.y.coerceIn(0f, 1f) * (size - 1)).roundToInt()
        val y0 = max(0, cy - rCeil)
        val y1 = min(size - 1, cy + rCeil)
        val x0 = max(0, cx - rCeil)
        val x1 = min(size - 1, cx + rCeil)
        for (y in y0..y1) {
          val dy = y - cy
          val row = y * size
          for (x in x0..x1) {
            val dx = x - cx
            val d = hypot(dx.toFloat(), dy.toFloat())
            if (d >= radPx) continue
            val normD = d / radPx
            val falloff = if (stroke.mode == WearBrushMode.ERASE) {
              ((1f - normD) * 2.2f).coerceIn(0f, 1f)
            } else {
              (1f - normD).pow(1f / hard.coerceAtLeast(0.15f))
            }
            val w = (falloff * strength).coerceIn(0f, 1f)
            val idx = row + x
            when (stroke.mode) {
              WearBrushMode.POLISH -> {
                polishOut[idx] = max(polishOut[idx], w)
                tarnishOut[idx] = (tarnishOut[idx] * (1f - w)).coerceAtLeast(0f)
                chipOut[idx] = (chipOut[idx] * (1f - w)).coerceAtLeast(0f)
              }
              WearBrushMode.TARNISH -> {
                tarnishOut[idx] = max(tarnishOut[idx], w)
                polishOut[idx] = (polishOut[idx] * (1f - w * 0.7f)).coerceAtLeast(0f)
              }
              WearBrushMode.CHIP -> {
                chipOut[idx] = max(chipOut[idx], w)
                polishOut[idx] = (polishOut[idx] * (1f - w)).coerceAtLeast(0f)
              }
              WearBrushMode.ERASE -> {
                polishOut[idx] = (polishOut[idx] * (1f - w)).coerceAtLeast(0f)
                tarnishOut[idx] = (tarnishOut[idx] * (1f - w)).coerceAtLeast(0f)
                chipOut[idx] = (chipOut[idx] * (1f - w)).coerceAtLeast(0f)
              }
            }
          }
        }
      }
    }
  }

  /**
   * M4.2 Proof Surface 1: 3×3 repeat inspection sheet at primary or secondary scale.
   */
  fun render3x3RepeatProof(tile: Bitmap, outSize: Int = 360, scaleMultiplier: Float = 1f): Bitmap {
    val size = outSize.coerceIn(96, 1024)
    val tw = tile.width.coerceAtLeast(1)
    val th = tile.height.coerceAtLeast(1)
    val tilePx = IntArray(tw * th)
    tile.getPixels(tilePx, 0, tw, 0, 0, tw, th)

    val outPx = IntArray(size * size)
    val repeats = (3f / scaleMultiplier.coerceIn(0.25f, 3f)).coerceIn(1f, 12f)
    for (y in 0 until size) {
      val v = (y.toFloat() / size * repeats) % 1f
      val sy = (v * th).toInt().coerceIn(0, th - 1)
      val row = y * size
      for (x in 0 until size) {
        val u = (x.toFloat() / size * repeats) % 1f
        val sx = (u * tw).toInt().coerceIn(0, tw - 1)
        outPx[row + x] = tilePx[sy * tw + sx]
      }
    }
    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
      setPixels(outPx, 0, size, 0, 0, size, size)
    }
  }

  /**
   * M4.2 Proof Surface 2: Curved sphere form shading with wrapped material & shared light.
   */
  fun renderCurvedSphereProof(tile: Bitmap, light: SharedLightRig, outSize: Int = 320): Bitmap {
    val size = outSize.coerceIn(96, 768)
    val tw = tile.width.coerceAtLeast(1)
    val th = tile.height.coerceAtLeast(1)
    val tilePx = IntArray(tw * th)
    tile.getPixels(tilePx, 0, tw, 0, 0, tw, th)

    val outPx = IntArray(size * size)
    val az = light.azimuthDeg * (PI.toFloat() / 180f)
    val el = light.elevationDeg.coerceIn(5f, 88f) * (PI.toFloat() / 180f)
    val lx = cos(el) * cos(az)
    val ly = cos(el) * sin(az)
    val lz = sin(el)

    val half = size * 0.5f
    val rSphere = size * 0.43f
    for (y in 0 until size) {
      val ny = (y - half) / rSphere
      val row = y * size
      for (x in 0 until size) {
        val nx = (x - half) / rSphere
        val d2 = nx * nx + ny * ny
        if (d2 > 1f) {
          // Subtle stage ground + cast shadow along opposite light vector
          val shDx = (x - (half - lx * rSphere * 0.35f)) / (rSphere * 0.92f)
          val shDy = (y - (half - ly * rSphere * 0.35f)) / (rSphere * 0.92f)
          val inShadow = light.enabled && light.linkCastShadow && (shDx * shDx + shDy * shDy < 1f)
          val bg = if (inShadow) {
            val s = (1f - light.castShadowStrength * 0.55f).coerceIn(0.2f, 1f)
            Color.argb(255, (20 * s).roundToInt(), (16 * s).roundToInt(), (24 * s).roundToInt())
          } else {
            Color.argb(255, 18, 14, 22)
          }
          outPx[row + x] = bg
          continue
        }
        val nz = sqrt((1f - d2).coerceAtLeast(0f))
        val u = ((nx * 0.5f + 0.5f) * 1.4f) % 1f
        val v = ((ny * 0.5f + 0.5f) * 1.4f) % 1f
        val sx = (u * tw).toInt().coerceIn(0, tw - 1)
        val sy = (v * th).toInt().coerceIn(0, th - 1)
        val c = tilePx[sy * tw + sx]
        val ndl = (nx * lx + ny * ly + nz * lz).coerceIn(0f, 1f)
        val shade = if (light.enabled) (light.ambient * 0.7f + ndl * light.intensity).coerceIn(0.08f, 1.45f) else 1f
        outPx[row + x] = Color.argb(
          255,
          (Color.red(c) * shade).roundToInt().coerceIn(0, 255),
          (Color.green(c) * shade).roundToInt().coerceIn(0, 255),
          (Color.blue(c) * shade).roundToInt().coerceIn(0, 255),
        )
      }
    }
    return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
      setPixels(outPx, 0, size, 0, 0, size, size)
    }
  }

  /**
   * M4.2 Proof Surface 3: Live glyph / word proof showing material fill across real lettering.
   */
  fun renderGlyphProof(
    tile: Bitmap,
    word: String,
    light: SharedLightRig,
    continuousAcrossWord: Boolean = true,
    outWidth: Int = 512,
    outHeight: Int = 220,
    typeface: Typeface? = null,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(outWidth.coerceAtLeast(64), outHeight.coerceAtLeast(64), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.rgb(16, 13, 20))

    val cleanWord = word.ifBlank { "A" }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.typeface = typeface ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
      textSize = outHeight * (if (cleanWord.length <= 2) 0.72f else (0.58f / (cleanWord.length / 5f).coerceAtLeast(1f)).coerceAtLeast(0.28f))
      textAlign = Paint.Align.CENTER
    }
    val cx = outWidth * 0.5f
    val cy = outHeight * 0.5f - (paint.ascent() + paint.descent()) * 0.5f

    if (light.enabled && light.linkCastShadow && light.castShadowStrength > 0.02f) {
      val az = light.azimuthDeg * (PI.toFloat() / 180f)
      paint.setShadowLayer(
        6f + light.castShadowStrength * 10f,
        -cos(az) * (4f + light.castShadowStrength * 8f),
        -sin(az) * (4f + light.castShadowStrength * 8f),
        Color.argb((light.castShadowStrength * 190f).roundToInt().coerceIn(0, 220), 0, 0, 0),
      )
    }

    val spec = com.example.domain.model.MaterialFillSpec(
      enabled = true,
      scale = 1f,
      repeatX = true,
      repeatY = true,
    )
    if (continuousAcrossWord) {
      MaterialImbuementEngine.applyToPaint(
        paint = paint,
        spec = spec,
        textureBitmap = tile,
        targetRect = android.graphics.RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat()),
      )
      canvas.drawText(cleanWord, cx, cy, paint)
    } else {
      val totalW = paint.measureText(cleanWord)
      var cursorX = cx - totalW * 0.5f
      cleanWord.forEachIndexed { idx, ch ->
        val s = ch.toString()
        val gw = paint.measureText(s)
        val perGlyphSpec = spec.copy(
          offsetX = ((idx * 37 % 100) / 100f - 0.5f) * 1.4f,
          offsetY = ((idx * 61 % 100) / 100f - 0.5f) * 1.4f,
          rotationDeg = ((idx * 23 % 40) - 20).toFloat(),
        )
        MaterialImbuementEngine.applyToPaint(
          paint = paint,
          spec = perGlyphSpec,
          textureBitmap = tile,
          targetRect = android.graphics.RectF(cursorX, 0f, cursorX + gw.coerceAtLeast(16f), outHeight.toFloat()),
        )
        canvas.drawText(s, cursorX + gw * 0.5f, cy, paint)
        cursorX += gw
      }
    }
    return bmp
  }

  private fun sampleBilinear(px: IntArray, w: Int, h: Int, x: Float, y: Float): Int {
    val x0 = x.toInt().coerceIn(0, w - 1)
    val y0 = y.toInt().coerceIn(0, h - 1)
    val x1 = min(w - 1, x0 + 1)
    val y1 = min(h - 1, y0 + 1)
    val fx = x - x0
    val fy = y - y0
    val top = lerpArgb(px[y0 * w + x0], px[y0 * w + x1], fx)
    val bot = lerpArgb(px[y1 * w + x0], px[y1 * w + x1], fx)
    return lerpArgb(top, bot, fy)
  }

  private fun lerpArgb(a: Int, b: Int, t: Float): Int {
    val k = t.coerceIn(0f, 1f)
    val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * k).roundToInt().coerceIn(0, 255)
    val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * k).roundToInt().coerceIn(0, 255)
    val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k).roundToInt().coerceIn(0, 255)
    val al = (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * k).roundToInt().coerceIn(0, 255)
    return Color.argb(al, r, g, bl)
  }
}
