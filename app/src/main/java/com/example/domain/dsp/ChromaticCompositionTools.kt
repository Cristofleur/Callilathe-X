package com.example.domain.dsp

import android.graphics.Color
import com.example.domain.model.ChromaticVariationKind
import com.example.domain.model.ContrastReport
import com.example.domain.model.GradientStop
import com.example.domain.model.NamedPalette
import com.example.domain.model.PaletteGradientSpec
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure offline Phase E01 Chromatic Composition utilities:
 * - Tint / Shade / Saturation / Tone variations
 * - Multi-stop gradient interpolation
 * - WCAG 2.1 relative luminance & contrast auditing
 * - Non-destructive colorway generation respecting locked swatch indices
 * - JSON / plain-hex palette import & export
 */
object ChromaticCompositionTools {

  fun generateVariations(
    anchorArgb: Int,
    kind: ChromaticVariationKind,
    steps: Int = 7,
  ): List<Int> {
    val count = steps.coerceIn(3, 12)
    val a = Color.alpha(anchorArgb).coerceIn(0, 255)
    val r = Color.red(anchorArgb)
    val g = Color.green(anchorArgb)
    val b = Color.blue(anchorArgb)
    val hsl = ColorLabEngine.rgbToHsl(r, g, b)

    return (0 until count).map { i ->
      val t = i / (count - 1).toFloat()
      when (kind) {
        ChromaticVariationKind.TINT -> {
          val nr = (r + (255 - r) * t * 0.92f).roundToInt().coerceIn(0, 255)
          val ng = (g + (255 - g) * t * 0.92f).roundToInt().coerceIn(0, 255)
          val nb = (b + (255 - b) * t * 0.92f).roundToInt().coerceIn(0, 255)
          Color.argb(a, nr, ng, nb)
        }
        ChromaticVariationKind.SHADE -> {
          val factor = 1f - t * 0.88f
          Color.argb(
            a,
            (r * factor).roundToInt().coerceIn(0, 255),
            (g * factor).roundToInt().coerceIn(0, 255),
            (b * factor).roundToInt().coerceIn(0, 255),
          )
        }
        ChromaticVariationKind.SATURATION -> {
          val s = (0.05f + t * 0.95f).coerceIn(0f, 1f)
          ColorLabEngine.hslToArgb(hsl[0], s, hsl[2].coerceIn(0.18f, 0.85f), a)
        }
        ChromaticVariationKind.TONE -> {
          val gray = (0.2126f * r + 0.7152f * g + 0.0722f * b)
          val mix = t * 0.85f
          Color.argb(
            a,
            (r + (gray - r) * mix).roundToInt().coerceIn(0, 255),
            (g + (gray - g) * mix).roundToInt().coerceIn(0, 255),
            (b + (gray - b) * mix).roundToInt().coerceIn(0, 255),
          )
        }
      }
    }
  }

  fun interpolateArgb(c0: Int, c1: Int, tIn: Float): Int {
    val t = tIn.coerceIn(0f, 1f)
    val a = (Color.alpha(c0) + (Color.alpha(c1) - Color.alpha(c0)) * t).roundToInt().coerceIn(0, 255)
    val r = (Color.red(c0) + (Color.red(c1) - Color.red(c0)) * t).roundToInt().coerceIn(0, 255)
    val g = (Color.green(c0) + (Color.green(c1) - Color.green(c0)) * t).roundToInt().coerceIn(0, 255)
    val b = (Color.blue(c0) + (Color.blue(c1) - Color.blue(c0)) * t).roundToInt().coerceIn(0, 255)
    return Color.argb(a, r, g, b)
  }

  fun interpolateGradient(stops: List<GradientStop>, tIn: Float): Int {
    if (stops.isEmpty()) return 0xFF100D14.toInt()
    val sorted = stops.sortedBy { it.position }
    val t = tIn.coerceIn(0f, 1f)
    if (t <= sorted.first().position) return sorted.first().colorArgb
    if (t >= sorted.last().position) return sorted.last().colorArgb
    for (i in 0 until sorted.lastIndex) {
      val s0 = sorted[i]
      val s1 = sorted[i + 1]
      if (t in s0.position..s1.position) {
        val span = (s1.position - s0.position).coerceAtLeast(0.0001f)
        return interpolateArgb(s0.colorArgb, s1.colorArgb, (t - s0.position) / span)
      }
    }
    return sorted.last().colorArgb
  }

  fun buildGradientFromPalette(colors: List<Int>, angleDeg: Float = 0f): PaletteGradientSpec {
    if (colors.isEmpty()) return PaletteGradientSpec()
    if (colors.size == 1) {
      return PaletteGradientSpec(
        stops = listOf(GradientStop(0f, colors[0]), GradientStop(1f, colors[0])),
        angleDeg = angleDeg,
      )
    }
    val stops =
      colors.mapIndexed { idx, col ->
        GradientStop(position = idx / (colors.size - 1).toFloat(), colorArgb = col)
      }
    return PaletteGradientSpec(stops = stops, angleDeg = angleDeg)
  }

  fun sampleGradient(spec: PaletteGradientSpec, count: Int = 32): IntArray {
    val n = count.coerceAtLeast(2)
    return IntArray(n) { i -> interpolateGradient(spec.stops, i / (n - 1).toFloat()) }
  }

  fun relativeLuminance(argb: Int): Double {
    fun linearize(channel: Int): Double {
      val c = channel.coerceIn(0, 255) / 255.0
      return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    val r = linearize(Color.red(argb))
    val g = linearize(Color.green(argb))
    val b = linearize(Color.blue(argb))
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
  }

  fun contrastRatio(foregroundArgb: Int, backgroundArgb: Int): Float {
    // Composite translucent foreground over opaque background for accurate WCAG readout
    val fgA = Color.alpha(foregroundArgb) / 255.0
    val fg =
      if (fgA < 0.999) {
        val r = (Color.red(foregroundArgb) * fgA + Color.red(backgroundArgb) * (1.0 - fgA)).roundToInt()
        val g = (Color.green(foregroundArgb) * fgA + Color.green(backgroundArgb) * (1.0 - fgA)).roundToInt()
        val b = (Color.blue(foregroundArgb) * fgA + Color.blue(backgroundArgb) * (1.0 - fgA)).roundToInt()
        Color.argb(255, r, g, b)
      } else {
        foregroundArgb
      }
    val l1 = relativeLuminance(fg)
    val l2 = relativeLuminance(backgroundArgb)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return ((lighter + 0.05) / (darker + 0.05)).toFloat()
  }

  fun inspectContrast(foregroundArgb: Int, backgroundArgb: Int): ContrastReport {
    val ratio = contrastRatio(foregroundArgb, backgroundArgb)
    return ContrastReport(
      foregroundArgb = foregroundArgb,
      backgroundArgb = backgroundArgb,
      ratio = ratio,
      aaNormal = ratio >= 4.5f,
      aaLarge = ratio >= 3.0f,
      aaaNormal = ratio >= 7.0f,
      aaaLarge = ratio >= 4.5f,
    )
  }

  /**
   * Generates a non-destructive colorway variant where every swatch index in [lockedIndices]
   * stays completely fixed while unlocked swatches rotate or shift harmoniously.
   */
  fun generateColorwayVariant(
    colors: List<Int>,
    lockedIndices: Set<Int>,
    variantStep: Int = 1,
    hueShiftDeg: Float = 0f,
  ): List<Int> {
    if (colors.isEmpty()) return emptyList()
    val unlockedPositions = colors.indices.filter { it !in lockedIndices }
    if (unlockedPositions.isEmpty()) return colors
    val rotated =
      unlockedPositions.mapIndexed { posIdx, _ ->
        val srcIdx = unlockedPositions[(posIdx + variantStep.mod(unlockedPositions.size)) % unlockedPositions.size]
        val base = colors[srcIdx]
        if (kotlin.math.abs(hueShiftDeg) > 0.5f) {
          val hsl = ColorLabEngine.rgbToHsl(base)
          ColorLabEngine.hslToArgb(hsl[0] + hueShiftDeg, hsl[1], hsl[2], Color.alpha(base))
        } else {
          base
        }
      }
    val out = colors.toMutableList()
    unlockedPositions.forEachIndexed { idx, originalPos ->
      out[originalPos] = rotated[idx]
    }
    return out
  }

  fun encodePaletteToJsonObject(palette: NamedPalette): JSONObject {
    val o = JSONObject()
    o.put("id", palette.id)
    o.put("name", palette.name)
    o.put("collection", palette.collectionName)
    o.put("sortOrder", palette.sortOrder)
    o.put("tags", JSONArray(palette.tags))
    val colorsHex = JSONArray()
    palette.colorsArgb.forEach { c ->
      colorsHex.put(ColorLabEngine.formatHex(c, includeAlpha = Color.alpha(c) < 255))
    }
    o.put("colorsHex", colorsHex)
    o.put("colorsArgb", JSONArray(palette.colorsArgb))
    o.put("lockedIndices", JSONArray(palette.lockedIndices.toList()))
    if (palette.gradient.stops.isNotEmpty()) {
      val stopsArr = JSONArray()
      palette.gradient.stops.forEach { s ->
        stopsArr.put(
          JSONObject()
            .put("position", s.position.toDouble())
            .put("colorHex", ColorLabEngine.formatHex(s.colorArgb, includeAlpha = Color.alpha(s.colorArgb) < 255)),
        )
      }
      o.put("gradient", JSONObject().put("angleDeg", palette.gradient.angleDeg.toDouble()).put("stops", stopsArr))
    }
    return o
  }

  fun exportPaletteJson(palette: NamedPalette): String =
    encodePaletteToJsonObject(palette).toString(2)

  fun exportPalettesJson(palettes: List<NamedPalette>): String {
    val root = JSONObject()
    root.put("format", "callilathe-palettes-e01")
    root.put("version", 1)
    val arr = JSONArray()
    palettes.forEach { arr.put(encodePaletteToJsonObject(it)) }
    root.put("palettes", arr)
    return root.toString(2)
  }

  fun exportPaletteHexList(palette: NamedPalette): String =
    palette.colorsArgb.joinToString("\n") { c ->
      ColorLabEngine.formatHex(c, includeAlpha = Color.alpha(c) < 255)
    }

  /**
   * Imports palettes from:
   * 1) Callilathe E01 envelope `{ "palettes": [ ... ] }`
   * 2) Single palette JSON object `{ "name": ..., "colorsHex" | "colorsArgb" | "colors": [...] }`
   * 3) JSON array `[ { ... }, ... ]`
   * 4) Plain text list of hex codes (e.g. `#100D14, #C00065 #E7D7B5`)
   */
  fun importPalettesPayload(raw: String, fallbackName: String = "Imported Palette"): Result<List<NamedPalette>> =
    runCatching {
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) error("Palette payload is empty.")

      if (trimmed.startsWith("{")) {
        val obj = JSONObject(trimmed)
        val arr = obj.optJSONArray("palettes")
        if (arr != null) {
          val parsed = (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { decodePaletteJsonObject(it, fallbackName) }
          }
          if (parsed.isEmpty()) error("No valid palettes found in JSON envelope.")
          return@runCatching parsed
        }
        val single = decodePaletteJsonObject(obj, fallbackName) ?: error("No valid colors found in palette JSON.")
        return@runCatching listOf(single)
      }

      if (trimmed.startsWith("[")) {
        val arr = JSONArray(trimmed)
        val parsed = (0 until arr.length()).mapNotNull { i ->
          arr.optJSONObject(i)?.let { decodePaletteJsonObject(it, "$fallbackName ${i + 1}") }
        }
        if (parsed.isNotEmpty()) return@runCatching parsed
        // Also support flat JSON array of hex strings or ARGB ints
        val flatColors = decodeColorsArray(arr)
        if (flatColors.isNotEmpty()) {
          return@runCatching listOf(NamedPalette(id = UUID.randomUUID().toString(), name = fallbackName, colorsArgb = flatColors))
        }
        error("No valid palettes found in JSON array.")
      }

      // Fallback: plain-text hex list
      val regex = Regex("#?(?:[0-9A-Fa-f]{8}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{3})\\b")
      val colors = regex.findAll(trimmed).mapNotNull { ColorLabEngine.parseHexColor(it.value) }.toList()
      if (colors.isEmpty()) error("No valid hex color codes found.")
      listOf(NamedPalette(id = UUID.randomUUID().toString(), name = fallbackName, colorsArgb = colors.take(24)))
    }

  private fun decodePaletteJsonObject(obj: JSONObject, fallbackName: String): NamedPalette? {
    val colors =
      obj.optJSONArray("colorsHex")?.let(::decodeColorsArray)?.takeIf { it.isNotEmpty() }
        ?: obj.optJSONArray("colorsArgb")?.let(::decodeColorsArray)?.takeIf { it.isNotEmpty() }
        ?: obj.optJSONArray("colors")?.let(::decodeColorsArray)?.takeIf { it.isNotEmpty() }
        ?: return null
    val tags =
      obj.optJSONArray("tags")?.let { ta ->
        (0 until ta.length()).mapNotNull { ta.optString(it).trim().takeIf(String::isNotEmpty) }
      } ?: emptyList()
    val locked =
      obj.optJSONArray("lockedIndices")?.let { la ->
        (0 until la.length()).map { la.optInt(it) }.filter { it in colors.indices }.toSet()
      } ?: emptySet()
    val gradientObj = obj.optJSONObject("gradient")
    val gradient =
      if (gradientObj != null) {
        val stopsArr = gradientObj.optJSONArray("stops")
        val stops =
          if (stopsArr != null) {
            (0 until stopsArr.length()).mapNotNull { i ->
              val so = stopsArr.optJSONObject(i) ?: return@mapNotNull null
              val col = so.optString("colorHex", "").takeIf(String::isNotEmpty)?.let { ColorLabEngine.parseHexColor(it) }
                ?: if (so.has("colorArgb")) so.optInt("colorArgb") else null
              if (col != null) GradientStop(so.optDouble("position", 0.0).toFloat().coerceIn(0f, 1f), col) else null
            }
          } else emptyList()
        PaletteGradientSpec(stops = stops, angleDeg = gradientObj.optDouble("angleDeg", 0.0).toFloat())
      } else PaletteGradientSpec()

    return NamedPalette(
      id = UUID.randomUUID().toString(),
      name = obj.optString("name", fallbackName).trim().ifEmpty { fallbackName },
      colorsArgb = colors.take(24),
      isBuiltIn = false,
      updatedAt = System.currentTimeMillis(),
      collectionName = obj.optString("collection", "Imported").trim().ifEmpty { "Imported" },
      tags = tags,
      sortOrder = obj.optInt("sortOrder", 0),
      lockedIndices = locked,
      gradient = gradient,
    )
  }

  private fun decodeColorsArray(arr: JSONArray): List<Int> {
    val out = mutableListOf<Int>()
    for (i in 0 until arr.length()) {
      val v = arr.opt(i)
      when (v) {
        is Number -> out.add(v.toInt())
        is String -> ColorLabEngine.parseHexColor(v)?.let(out::add)
      }
    }
    return out
  }
}
