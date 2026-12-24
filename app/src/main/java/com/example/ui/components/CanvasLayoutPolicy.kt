package com.example.ui.components

/** Window-local sizing in dp: preserve a usable canvas and independently scroll controls. */
internal object CanvasLayoutPolicy {
  fun usesSideInspector(widthDp: Float, heightDp: Float): Boolean =
    widthDp >= 600f && widthDp > heightDp * 1.1f

  fun inspectorWidth(widthDp: Float): Float =
    (widthDp * 0.40f).coerceIn(220f, 380f).coerceAtMost(widthDp.coerceAtLeast(0f) * 0.45f)

  fun dockHeight(heightDp: Float, preferredDp: Float): Float =
    minOf(preferredDp.coerceAtLeast(0f), heightDp.coerceAtLeast(0f) * 0.34f)

  fun previewHeight(heightDp: Float, maximumDp: Float): Float {
    val height = heightDp.coerceAtLeast(0f)
    val fraction = if (height < 480f) 0.30f else 0.40f
    return minOf(maximumDp.coerceAtLeast(0f), height * fraction)
  }
}
