package com.example.domain.typeatelier

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.tan

/** Shared ink geometry for the live specimen and transparent workstation artwork. */
object LetterAlchemyRenderer {
  data class Ink(val index: Int, val path: Path)
  data class Layout(val ink: List<Ink>, val bounds: RectF)
  data class Fit(val scale: Float, val left: Float, val top: Float)

  fun layout(draft: AlchemyDraft, typeface: Typeface): Layout {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.typeface = typeface
      textSize = 100f
    }
    val paths = mutableListOf<Ink>()
    val bounds = RectF()
    var advance = 0f
    draft.letters.forEachIndexed { index, raw ->
      val letter = raw.normalized()
      val glyph = Path()
      paint.getTextPath(letter.text, 0, letter.text.length, 0f, 0f, glyph)
      val width = paint.measureText(letter.text).coerceAtLeast(0f)
      if (!glyph.isEmpty) {
        val rect = RectF()
        glyph.computeBounds(rect, true)
        val cx = rect.centerX()
        val cy = rect.centerY()
        val matrix = Matrix().apply {
          setTranslate(-cx, -cy)
          postScale(letter.width * if (letter.mirrored) -1f else 1f, letter.height)
          postSkew(tan(Math.toRadians(letter.skew.toDouble())).toFloat(), 0f)
          postRotate(letter.rotation)
          postTranslate(advance + cx * letter.width + letter.x, cy + letter.y)
        }
        glyph.transform(matrix)
        glyph.computeBounds(rect, true)
        if (!rect.isEmpty) {
          if (paths.isEmpty()) bounds.set(rect) else bounds.union(rect)
          paths.add(Ink(index, glyph))
        }
      }
      advance += width * letter.width
    }
    return Layout(paths, bounds)
  }

  fun fit(layout: Layout, width: Float, height: Float, inset: Float): Fit {
    val b = layout.bounds
    if (b.isEmpty || width <= 0f || height <= 0f) return Fit(1f, 0f, 0f)
    val scale = min(
      (width - inset * 2f).coerceAtLeast(1f) / b.width(),
      (height - inset * 2f).coerceAtLeast(1f) / b.height(),
    )
    return Fit(scale, width / 2f - b.centerX() * scale, height / 2f - b.centerY() * scale)
  }

  fun draw(canvas: Canvas, layout: Layout, fit: Fit, color: Int, selected: Int = -1, highlight: Int = color) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.save()
    canvas.translate(fit.left, fit.top)
    canvas.scale(fit.scale, fit.scale)
    layout.ink.forEach { ink ->
      paint.color = if (ink.index == selected) highlight else color
      canvas.drawPath(ink.path, paint)
    }
    canvas.restore()
  }

  /** Tight, aspect-preserving export with a small transparent border, never above 2048px. */
  fun bitmap(draft: AlchemyDraft, typeface: Typeface, color: Int): Bitmap {
    val layout = layout(draft, typeface)
    require(layout.ink.isNotEmpty()) { "This font produced no drawable outlines." }
    val b = layout.bounds
    val scale = 2000f / maxOf(b.width(), b.height())
    val width = (ceil(b.width() * scale).toInt() + 48).coerceIn(49, 2048)
    val height = (ceil(b.height() * scale).toInt() + 48).coerceIn(49, 2048)
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
      draw(Canvas(it), layout, fit(layout, width.toFloat(), height.toFloat(), 24f), color)
    }
  }
}
