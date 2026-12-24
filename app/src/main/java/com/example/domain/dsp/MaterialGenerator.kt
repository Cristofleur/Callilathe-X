package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.model.ProceduralMaterialKind
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

object MaterialGenerator {
  fun generate(
    kind: ProceduralMaterialKind,
    groundArgb: Int,
    surfaceArgb: Int,
    detailScale: Float = 12f,
    intensityPercent: Float = 65f,
    seedInput: Int = 17,
    sizePx: Int = 512,
  ): Bitmap {
    val size = sizePx.coerceIn(64, 1024)
    val s = detailScale.coerceIn(1f, 64f)
    val k = (intensityPercent / 100f).coerceIn(0f, 1f)
    val ar = Color.red(groundArgb).toFloat()
    val ag = Color.green(groundArgb).toFloat()
    val ab = Color.blue(groundArgb).toFloat()
    val br = Color.red(surfaceArgb).toFloat()
    val bg = Color.green(surfaceArgb).toFloat()
    val bb = Color.blue(surfaceArgb).toFloat()

    var seed = seedInput
    fun nextRand(): Float {
      seed = seed * 1664525 + 1013904223
      return ((seed.toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0).toFloat()
    }

    val pixels = IntArray(size * size)
    for (y in 0 until size) {
      val v = y / s
      val row = y * size
      for (x in 0 until size) {
        val u = x / s
        val n = nextRand()
        val raw =
          when (kind) {
            ProceduralMaterialKind.PAPER -> 0.35f * n + 0.25f * sin(u * 0.7f + sin(v)) + 0.25f
            ProceduralMaterialKind.GRAIN -> n
            ProceduralMaterialKind.VELVET -> 0.25f * n + 0.65f * (0.5f + 0.5f * sin(u * 0.3f + sin(v * 0.2f)))
            ProceduralMaterialKind.BRUSHED_METAL -> 0.18f * n + 0.72f * (0.5f + 0.5f * sin(v * 4f + sin(v * 0.7f)))
            ProceduralMaterialKind.WEAVE -> 0.5f + 0.35f * sin(u * 3f) * cos(v * 3f) + 0.1f * n
            ProceduralMaterialKind.HALFTONE -> {
              val dx = (x % s) / s - 0.5f
              val dy = (y % s) / s - 0.5f
              if (hypot(dx, dy) < 0.32f) 1f else 0f
            }
            ProceduralMaterialKind.MARBLE -> {
              (0.5f + 0.5f * sin(u * 0.35f + 2f * sin(v * 0.4f) + sin((u + v) * 0.2f))).coerceIn(0f, 1f).pow(5)
            }
          }
        val t = (raw * k).coerceIn(0f, 1f)
        val r = (ar + (br - ar) * t).roundToInt().coerceIn(0, 255)
        val g = (ag + (bg - ag) * t).roundToInt().coerceIn(0, 255)
        val b = (ab + (bb - ab) * t).roundToInt().coerceIn(0, 255)
        pixels[row + x] = Color.argb(255, r, g, b)
      }
    }

    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    out.setPixels(pixels, 0, size, 0, 0, size, size)
    return out
  }
}
