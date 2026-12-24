package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import com.example.domain.model.CustomPathPoint
import com.example.domain.model.MaterialFillSpec
import kotlin.math.roundToInt

/**
 * E02: Material Imbuement engine.
 * Builds BitmapShader transforms (scale, offset, rotation, repeat/clamp, mirror),
 * tint filters, opacity, blend modes, and editable custom cubic vector paths
 * reusable across text, glyphs, shapes, custom paths, and clipped groups.
 */
object MaterialImbuementEngine {

  fun applyToPaint(
    paint: Paint,
    spec: MaterialFillSpec,
    textureBitmap: Bitmap,
    targetRect: RectF,
  ): Boolean {
    if (!spec.enabled || textureBitmap.isRecycled) return false
    val tileX = when {
      spec.mirrorX -> Shader.TileMode.MIRROR
      spec.repeatX -> Shader.TileMode.REPEAT
      else -> Shader.TileMode.CLAMP
    }
    val tileY = when {
      spec.mirrorY -> Shader.TileMode.MIRROR
      spec.repeatY -> Shader.TileMode.REPEAT
      else -> Shader.TileMode.CLAMP
    }

    val shader = BitmapShader(textureBitmap, tileX, tileY)
    val matrix = Matrix()

    val bw = textureBitmap.width.coerceAtLeast(1).toFloat()
    val bh = textureBitmap.height.coerceAtLeast(1).toFloat()
    val tw = targetRect.width().coerceAtLeast(1f)
    val th = targetRect.height().coerceAtLeast(1f)
    val coverScale = maxOf(tw / bw, th / bh) * spec.scale.coerceIn(0.1f, 8f)

    // Center texture in target rect before applying user rotation and translation
    matrix.postTranslate(-bw * 0.5f, -bh * 0.5f)
    matrix.postScale(
      if (spec.mirrorX && !spec.repeatX) -coverScale else coverScale,
      if (spec.mirrorY && !spec.repeatY) -coverScale else coverScale,
    )
    if (spec.rotationDeg != 0f) {
      matrix.postRotate(spec.rotationDeg)
    }
    matrix.postTranslate(
      targetRect.centerX() + spec.offsetX * tw * 0.5f,
      targetRect.centerY() + spec.offsetY * th * 0.5f,
    )
    shader.setLocalMatrix(matrix)
    paint.shader = shader

    val tintMix = spec.tintAmount.coerceIn(0f, 1f)
    if (tintMix > 0.01f) {
      val alpha = (tintMix * 255f).roundToInt().coerceIn(0, 255)
      val tinted = Color.argb(
        alpha,
        Color.red(spec.tintArgb),
        Color.green(spec.tintArgb),
        Color.blue(spec.tintArgb),
      )
      paint.colorFilter = PorterDuffColorFilter(tinted, PorterDuff.Mode.SRC_ATOP)
    } else {
      paint.colorFilter = null
    }

    paint.alpha = (spec.opacity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    Blend16Engine.applyToPaint(paint, spec.blendMode)
    return true
  }

  /**
   * Builds an Android vector Path from normalized (-0.5..0.5) CustomPathPoint vertices
   * inside the supplied bounding rectangle. Supports straight segments and cubic Bezier handles.
   */
  fun buildCustomVectorPath(
    points: List<CustomPathPoint>,
    bounds: RectF,
    close: Boolean = true,
  ): Path {
    val path = Path()
    if (points.size < 2) return path
    val w = bounds.width()
    val h = bounds.height()
    val cx = bounds.centerX()
    val cy = bounds.centerY()

    fun px(nx: Float) = cx + nx * w
    fun py(ny: Float) = cy + ny * h

    val first = points.first()
    path.moveTo(px(first.x), py(first.y))
    for (i in 1 until points.size) {
      val pt = points[i]
      if (pt.cx1 != null && pt.cy1 != null && pt.cx2 != null && pt.cy2 != null) {
        path.cubicTo(px(pt.cx1), py(pt.cy1), px(pt.cx2), py(pt.cy2), px(pt.x), py(pt.y))
      } else {
        path.lineTo(px(pt.x), py(pt.y))
      }
    }
    if (close) {
      path.close()
    }
    return path
  }
}
