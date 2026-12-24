package com.example.domain.typography

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import com.example.domain.dsp.MaterialImbuementEngine
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.GradientDirection
import com.example.domain.model.LetterCaseMode
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextDecorationMode
import com.example.domain.model.TextLayer
import com.example.domain.model.TextPathMode
import com.example.domain.model.TypographicStylePreset
import java.text.BreakIterator
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

data class LaidOutLine(
  val text: String,
  val yTop: Float,
  val width: Float,
  val isLastInPara: Boolean,
)

data class PlacedGrapheme(
  val cluster: String,
  val index: Int,
  val x: Float,
  val y: Float,
  val angleDeg: Float,
  val scaleX: Float,
  val scaleY: Float,
  val width: Float,
  val opacityPercent: Float,
  val overrideColor: Int?,
)

data class SorceryLayoutResult(
  val lines: List<LaidOutLine>,
  val graphemes: List<PlacedGrapheme>,
  val contentWidth: Float,
  val contentHeight: Float,
  val minX: Float,
  val minY: Float,
)

data class FontCoverageReport(
  val totalGraphemes: Int,
  val missingCount: Int,
  val missingSamples: List<String>,
  val syntheticBoldActive: Boolean,
  val syntheticItalicActive: Boolean,
)

object TypographicSorceryEngine {

  fun splitGraphemes(text: String): List<String> {
    if (text.isEmpty()) return emptyList()
    val it = BreakIterator.getCharacterInstance(Locale.getDefault())
    it.setText(text)
    val out = ArrayList<String>()
    var start = it.first()
    var end = it.next()
    while (end != BreakIterator.DONE) {
      out.add(text.substring(start, end))
      start = end
      end = it.next()
    }
    return out
  }

  fun transformCase(text: String, mode: LetterCaseMode): String =
    when (mode) {
      LetterCaseMode.NORMAL -> text
      LetterCaseMode.UPPER -> text.uppercase(Locale.getDefault())
      LetterCaseMode.LOWER -> text.lowercase(Locale.getDefault())
      LetterCaseMode.TITLE ->
        text.lowercase(Locale.getDefault()).replace(Regex("\\b\\p{L}")) { m ->
          m.value.uppercase(Locale.getDefault())
        }
    }

  fun configurePaint(
    paint: TextPaint,
    layer: TextLayer,
    resolvedTypeface: Typeface?,
    fallbackTypeface: Typeface?,
  ) {
    val meta = ExpansionCodec.readLayerMeta(layer)
    paint.isAntiAlias = true
    paint.isSubpixelText = true
    paint.textSize = layer.fontSizePx
    paint.typeface = resolvedTypeface ?: fallbackTypeface
    paint.isFakeBoldText = layer.syntheticBold
    paint.textSkewX = if (layer.syntheticItalic) -0.22f else 0f
    paint.color = layer.colorArgb
    paint.alpha = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !meta.variableAxes.isDefault) {
      val v = meta.variableAxes
      paint.fontVariationSettings = "'wght' ${v.weight}, 'wdth' ${v.width}, 'slnt' ${v.slant}, 'opsz' ${v.opticalSize}"
    }
  }

  fun inspectCoverage(
    text: String,
    typeface: Typeface?,
    syntheticBold: Boolean,
    syntheticItalic: Boolean,
  ): FontCoverageReport {
    val paint = Paint().apply {
      this.typeface = typeface ?: Typeface.DEFAULT
    }
    val clusters = splitGraphemes(text).filter { it.isNotBlank() }
    val missing = mutableListOf<String>()
    for (c in clusters) {
      val has = runCatching { paint.hasGlyph(c) }.getOrDefault(true)
      if (!has) {
        missing.add(c)
      }
    }
    return FontCoverageReport(
      totalGraphemes = clusters.size,
      missingCount = missing.size,
      missingSamples = missing.distinct().take(6),
      syntheticBoldActive = syntheticBold,
      syntheticItalicActive = syntheticItalic,
    )
  }

  fun layout(
    layer: TextLayer,
    paint: TextPaint,
  ): SorceryLayoutResult {
    val formatted = transformCase(layer.text, layer.letterCase)
    val stepY = (layer.fontSizePx * layer.lineHeightMultiplier).coerceAtLeast(layer.fontSizePx * 0.6f)
    val targetWidth = if (layer.autoWidth) 0f else layer.boxWidth.coerceAtLeast(80f)
    val spacing = layer.letterSpacingPx

    fun measureClustered(str: String): Float {
      if (str.isEmpty()) return 0f
      val parts = splitGraphemes(str)
      val sumW = parts.sumOf { paint.measureText(it).toDouble() }.toFloat()
      return (sumW + max(0, parts.size - 1) * spacing).coerceAtLeast(0f)
    }

    val lines = mutableListOf<LaidOutLine>()
    var y = 0f
    for (para in formatted.split('\n')) {
      val wrapped = mutableListOf<String>()
      if (targetWidth <= 0f) {
        wrapped.add(para)
      } else {
        var line = ""
        for (word in para.split(Regex("\\s+"))) {
          if (word.isEmpty() && line.isEmpty()) continue
          val cand = if (line.isEmpty()) word else "$line $word"
          if (line.isNotEmpty() && measureClustered(cand) > targetWidth) {
            wrapped.add(line)
            line = ""
          }
          if (measureClustered(word) > targetWidth) {
            for (ch in splitGraphemes(word)) {
              if (line.isNotEmpty() && measureClustered(line + ch) > targetWidth) {
                wrapped.add(line)
                line = ""
              }
              line += ch
            }
          } else {
            line = if (line.isEmpty()) word else "$line $word"
          }
        }
        wrapped.add(line)
      }
      wrapped.forEachIndexed { idx, lineText ->
        lines.add(
          LaidOutLine(
            text = lineText,
            yTop = y,
            width = measureClustered(lineText),
            isLastInPara = idx == wrapped.lastIndex,
          ),
        )
        y += stepY
      }
      y += layer.paragraphSpacingPx
    }

    val boxW =
      if (targetWidth > 0f) targetWidth
      else max(40f, lines.maxOfOrNull { it.width } ?: 40f)
    val boxH = max(layer.fontSizePx, (lines.lastOrNull()?.yTop ?: 0f) + max(stepY, layer.fontSizePx))

    val s = layer.sorcery
    val placed = mutableListOf<PlacedGrapheme>()
    var gIdx = 0
    val bendRad = s.bendDeg * (PI.toFloat() / 180f)
    val radius = max(10f, s.radiusPx)

    for (line in lines) {
      val clusters = splitGraphemes(line.text)
      val widths = clusters.map { paint.measureText(it) }
      val totalW = (widths.sum() + max(0, clusters.size - 1) * spacing).coerceAtLeast(1f)
      val isJustify =
        layer.align == TextAlignMode.JUSTIFY &&
          !line.isLastInPara &&
          boxW > totalW &&
          clusters.count { it == " " } > 0
      val spaceCount = clusters.count { it == " " }.coerceAtLeast(1)
      val extraPerSpace = if (isJustify) (boxW - totalW) / spaceCount else 0f

      val lineOffsetX =
        when (layer.align) {
          TextAlignMode.LEFT, TextAlignMode.JUSTIFY -> 0f
          TextAlignMode.CENTER -> (boxW - totalW) * 0.5f
          TextAlignMode.RIGHT -> (boxW - totalW)
        }

      var pos = 0f
      for (i in clusters.indices) {
        val w = widths[i]
        val u = if (totalW > 0f) (pos + w * 0.5f) / totalW else 0.5f
        var cx = pos + w * 0.5f
        var cy = line.yTop + layer.fontSizePx * 0.5f
        var angDeg = 0f

        when (s.pathMode) {
          TextPathMode.STRAIGHT -> {
            cx += lineOffsetX
          }
          TextPathMode.ARC -> {
            val q = (u - 0.5f) * bendRad
            cx = boxW * 0.5f + radius * sin(q)
            cy = line.yTop + radius * (1f - cos(q))
            angDeg = q * (180f / PI.toFloat())
          }
          TextPathMode.CIRCLE -> {
            val q = (u - 0.5f) * (2f * PI.toFloat()) + bendRad
            cx = boxW * 0.5f + radius * sin(q)
            cy = boxH * 0.5f + line.yTop - radius * cos(q)
            angDeg = q * (180f / PI.toFloat())
          }
          TextPathMode.WAVE -> {
            val freq = u * (2f * PI.toFloat()) * s.waveCycles
            cx += lineOffsetX
            cy += s.bendDeg * sin(freq)
            angDeg =
              atan2(
                s.bendDeg * (2f * PI.toFloat()) * s.waveCycles * cos(freq),
                max(1f, totalW),
              ) * (180f / PI.toFloat())
          }
          TextPathMode.VERTICAL -> {
            cx = boxW * 0.5f + line.yTop
            cy = i * (layer.fontSizePx + spacing) + layer.fontSizePx * 0.5f
          }
        }

        val ov = s.perGrapheme[gIdx]
        val sc = (ov?.scalePercent ?: 100f) / 100f
        cx += ov?.offsetX ?: 0f
        cy += ov?.offsetY ?: 0f
        angDeg += s.letterTiltDeg + (ov?.angleDeg ?: 0f)

        placed.add(
          PlacedGrapheme(
            cluster = clusters[i],
            index = gIdx++,
            x = cx,
            y = cy,
            angleDeg = angDeg,
            scaleX = (s.stretchPercent / 100f) * sc,
            scaleY = sc,
            width = w,
            opacityPercent = ov?.opacityPercent ?: 100f,
            overrideColor = ov?.colorArgb,
          ),
        )
        pos += w + spacing + if (isJustify && clusters[i] == " ") extraPerSpace else 0f
      }
    }

    return SorceryLayoutResult(
      lines = lines,
      graphemes = placed,
      contentWidth = boxW,
      contentHeight = boxH,
      minX = 0f,
      minY = 0f,
    )
  }

  fun getTextOutlinePath(
    layer: TextLayer,
    resolvedTypeface: Typeface?,
    fallbackTypeface: Typeface?,
  ): Path {
    val paint = TextPaint()
    configurePaint(paint, layer, resolvedTypeface, fallbackTypeface)
    val layoutResult = layout(layer, paint)
    val combined = Path()
    val tmp = Path()
    val baselineOffset = -(paint.ascent() + paint.descent()) * 0.5f
    val topOffset = -layoutResult.contentHeight * 0.5f
    val leftOffset = -layoutResult.contentWidth * 0.5f
    paint.textAlign = Paint.Align.CENTER
    for (g in layoutResult.graphemes) {
      if (g.cluster.isBlank()) continue
      paint.getTextPath(g.cluster, 0, g.cluster.length, leftOffset + g.x, topOffset + g.y + baselineOffset, tmp)
      combined.addPath(tmp)
    }
    return combined
  }

  fun applyTypographicStyle(layer: TextLayer, style: TypographicStylePreset): TextLayer {
    val updated = layer.copy(
      fontSha256 = style.fontSha256 ?: layer.fontSha256,
      fontDisplayName = style.fontDisplayName,
      fontSizePx = style.fontSizePx,
      letterSpacingPx = style.letterSpacingPx,
      lineHeightMultiplier = style.lineHeightMultiplier,
      colorArgb = style.colorArgb,
      letterCase = style.letterCase,
      sorcery = style.sorcery,
      effects = layer.effects.copy(
        strokeWidthPx = style.strokeWidthPx,
        strokeColorArgb = style.strokeColorArgb,
      ),
    )
    return ExpansionCodec.withLayerMeta(updated) { meta ->
      meta.copy(
        outlineOnly = style.outlineOnly,
        variableAxes = style.variableAxes,
        materialFill = style.materialFill,
      )
    } as TextLayer
  }

  fun drawTextLayer(
    canvas: Canvas,
    layer: TextLayer,
    resolvedTypeface: Typeface?,
    fallbackTypeface: Typeface?,
    materialBitmap: Bitmap? = null,
    sharedLight: com.example.domain.model.SharedLightRig? = null,
    docWidthPx: Float = 0f,
    docHeightPx: Float = 0f,
  ) {
    if (layer.text.isEmpty()) return
    val meta = ExpansionCodec.readLayerMeta(layer)
    val binding = meta.materialBinding
    val paint = TextPaint()
    configurePaint(paint, layer, resolvedTypeface, fallbackTypeface)
    val layoutResult = layout(layer, paint)
    val bw = layer.boxWidth
    val bh = layer.estimatedHeight
    val fx = layer.effects

    val isWorldLocked = binding.spaceMode == com.example.domain.model.MaterialSpaceMode.WORLD_LOCKED &&
      docWidthPx > 1f && docHeightPx > 1f
    val worldRect = RectF(
      -layer.centerX,
      -layer.centerY,
      docWidthPx - layer.centerX,
      docHeightPx - layer.centerY,
    )
    val localRect = RectF(-bw / 2f, -bh / 2f, bw / 2f, bh / 2f)

    paint.textAlign = Paint.Align.CENTER
    val hasMaterialFill = meta.materialFill.enabled && materialBitmap != null && !materialBitmap.isRecycled
    if (hasMaterialFill && binding.continuousAcrossWord) {
      MaterialImbuementEngine.applyToPaint(
        paint = paint,
        spec = meta.materialFill,
        textureBitmap = materialBitmap!!,
        targetRect = if (isWorldLocked) worldRect else localRect,
      )
    } else if (!hasMaterialFill && fx.gradient != GradientDirection.NONE) {
      val gx = if (fx.gradient == GradientDirection.VERTICAL) 0f else bw
      val gy = if (fx.gradient == GradientDirection.HORIZONTAL) 0f else bh
      paint.shader =
        LinearGradient(
          -bw / 2f,
          -bh / 2f,
          -bw / 2f + gx,
          -bh / 2f + gy,
          layer.colorArgb,
          fx.secondaryColorArgb,
          Shader.TileMode.CLAMP,
        )
    }

    if (fx.shadowBlurPx > 0.1f || fx.shadowOffsetX != 0f || fx.shadowOffsetY != 0f) {
      paint.setShadowLayer(
        fx.shadowBlurPx.coerceAtLeast(0.5f),
        fx.shadowOffsetX,
        fx.shadowOffsetY,
        fx.shadowColorArgb,
      )
    } else if (sharedLight != null && sharedLight.enabled && sharedLight.linkCastShadow && sharedLight.castShadowStrength > 0.02f) {
      val az = sharedLight.azimuthDeg * (PI.toFloat() / 180f)
      val dist = 3f + sharedLight.castShadowStrength * 12f
      paint.setShadowLayer(
        4f + sharedLight.castShadowStrength * 10f,
        -cos(az) * dist,
        -sin(az) * dist,
        android.graphics.Color.argb((sharedLight.castShadowStrength * 180f).roundToInt().coerceIn(0, 220), 0, 0, 0),
      )
    }

    val slantTan = tan(layer.sorcery.slantDeg * (PI.toFloat() / 180f))
    val baselineOffset = -(paint.ascent() + paint.descent()) * 0.5f
    val strokePaint =
      if (fx.strokeWidthPx > 0.1f || meta.outlineOnly) {
        TextPaint(paint).apply {
          shader = null
          colorFilter = null
          clearShadowLayer()
          style = Paint.Style.STROKE
          strokeWidth = if (fx.strokeWidthPx > 0.1f) fx.strokeWidthPx else max(2f, layer.fontSizePx * 0.03f)
          color = if (fx.strokeWidthPx > 0.1f) fx.strokeColorArgb else layer.colorArgb
          alpha = (layer.opacity * 255f).roundToInt().coerceIn(0, 255)
        }
      } else null

    val embossPaint =
      if (binding.embossEdgeStrength > 0.02f && !meta.outlineOnly) {
        val az = (sharedLight?.azimuthDeg ?: 135f) * (PI.toFloat() / 180f)
        val highlight = android.graphics.Color.argb(
          (binding.embossEdgeStrength.coerceIn(0f, 1f) * 140f).roundToInt(),
          255, 245, 225,
        )
        TextPaint(paint).apply {
          shader = null
          colorFilter = null
          clearShadowLayer()
          style = Paint.Style.STROKE
          strokeWidth = max(1.2f, layer.fontSizePx * 0.018f)
          color = highlight
          setShadowLayer(1.5f, cos(az) * 1.6f, sin(az) * 1.6f, highlight)
        }
      } else null

    val topOffset = -layoutResult.contentHeight * 0.5f
    val leftOffset = -layoutResult.contentWidth * 0.5f

    for (g in layoutResult.graphemes) {
      canvas.save()
      canvas.translate(leftOffset + g.x, topOffset + g.y)
      if (g.angleDeg != 0f) canvas.rotate(g.angleDeg)
      if (slantTan != 0f) canvas.skew(slantTan, 0f)
      if (g.scaleX != 1f || g.scaleY != 1f) canvas.scale(g.scaleX, g.scaleY)

      val effAlpha = (layer.opacity * (g.opacityPercent / 100f)).coerceIn(0f, 1f)
      if (hasMaterialFill && !binding.continuousAcrossWord && g.overrideColor == null) {
        val hSeed = g.index * 37 + binding.glyphSeed * 13
        val perGlyphSpec = meta.materialFill.copy(
          offsetX = meta.materialFill.offsetX + (((hSeed % 100) / 100f) - 0.5f) * 1.35f,
          offsetY = meta.materialFill.offsetY + ((((hSeed * 7 + 19) % 100) / 100f) - 0.5f) * 1.35f,
          rotationDeg = meta.materialFill.rotationDeg + ((hSeed * 11) % 60) - 30f,
          opacity = meta.materialFill.opacity * effAlpha,
        )
        val gw = max(g.width, layer.fontSizePx * 0.5f)
        val gh = max(layer.fontSizePx, 24f)
        MaterialImbuementEngine.applyToPaint(
          paint = paint,
          spec = perGlyphSpec,
          textureBitmap = materialBitmap!!,
          targetRect = RectF(-gw * 0.5f, -gh * 0.5f, gw * 0.5f, gh * 0.5f),
        )
      }
      paint.alpha = (effAlpha * 255f).roundToInt().coerceIn(0, 255)
      if (g.overrideColor != null) {
        paint.shader = null
        paint.colorFilter = null
        paint.color = g.overrideColor
        paint.alpha = (effAlpha * 255f).roundToInt().coerceIn(0, 255)
      } else if (!hasMaterialFill && fx.gradient == GradientDirection.NONE) {
        paint.color = layer.colorArgb
        paint.alpha = (effAlpha * 255f).roundToInt().coerceIn(0, 255)
      }

      if (strokePaint != null) {
        strokePaint.alpha = (effAlpha * 255f).roundToInt().coerceIn(0, 255)
        canvas.drawText(g.cluster, 0f, baselineOffset, strokePaint)
      }
      if (!meta.outlineOnly) {
        canvas.drawText(g.cluster, 0f, baselineOffset, paint)
      }
      if (embossPaint != null) {
        canvas.drawText(g.cluster, 0f, baselineOffset, embossPaint)
      }

      if (layer.decoration != TextDecorationMode.NONE && g.cluster.isNotBlank()) {
        val barH = max(1.5f, layer.fontSizePx * 0.05f)
        val barY =
          when (layer.decoration) {
            TextDecorationMode.UNDERLINE -> layer.fontSizePx * 0.44f
            TextDecorationMode.OVERLINE -> -layer.fontSizePx * 0.45f
            TextDecorationMode.STRIKE -> 0f
            TextDecorationMode.NONE -> 0f
          }
        canvas.drawRect(-g.width * 0.5f, barY, g.width * 0.5f, barY + barH, paint)
      }
      canvas.restore()
    }
  }
}
