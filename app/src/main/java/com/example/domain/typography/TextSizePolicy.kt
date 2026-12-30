package com.example.domain.typography

import com.example.domain.model.TextLayer
import kotlin.math.exp
import kotlin.math.ln

/** Document pixels, independent of viewport zoom or device font scale. */
object TextSizePolicy {
  const val MIN = 0.5f
  const val MAX = 32768f

  fun bounded(value: Float): Float = if (value.isNaN()) 140f else value.coerceIn(MIN, MAX)
  fun parseExact(input: String): Float? = input.trim().toFloatOrNull()
    ?.takeIf { it.isFinite() && it in MIN..MAX }

  private val span = ln(MAX.toDouble() / MIN)
  fun toSlider(px: Float): Float = (ln(bounded(px).toDouble() / MIN) / span).toFloat().coerceIn(0f, 1f)
  fun fromSlider(position: Float): Float = bounded((MIN * exp(position.coerceIn(0f, 1f).toDouble() * span)).toFloat())

  fun scale(layer: TextLayer, requestedFactor: Float): TextLayer {
    if (!requestedFactor.isFinite()) return layer
    val oldSize = bounded(layer.fontSizePx)
    val newSize = bounded(oldSize * requestedFactor)
    val factor = newSize / oldSize
    return layer.copy(
      fontSizePx = newSize,
      boxWidth = (layer.boxWidth * factor).coerceAtLeast(1f),
      estimatedHeight = (layer.estimatedHeight * factor).coerceAtLeast(1f),
      letterSpacingPx = layer.letterSpacingPx * factor,
      paragraphSpacingPx = layer.paragraphSpacingPx * factor,
    )
  }
}
