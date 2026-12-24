package com.example.domain.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import com.example.domain.model.CompositionDocument
import com.example.domain.model.DocumentCodec
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.LightArchitectMode
import com.example.domain.model.LightArchitectState
import com.example.domain.model.OrnamentKind
import com.example.domain.model.OrnamentSpec
import com.example.domain.model.RealityBranch
import com.example.domain.model.SurfaceFinishKind
import com.example.domain.model.SurfaceSimulatorState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * E07: Experimental Artistic Faculties engine.
 * Implements real non-destructive Canvas rendering for:
 *  - Light Architect (spot, directional, rim, volumetric, caustic + ambient)
 *  - Ornamentation Engine (frame, corner bloom, divider, diamond chain, arch, seal)
 *  - Surface Simulator (emboss, bevel, gold/crimson foil, liquid chrome, holographic, gloss)
 *  - Parallel Realities (non-destructive document branching & switching)
 */
object ExperimentalInstrumentsEngine {

  private fun blendWarmth(baseColor: Int, warmth: Float): Int {
    val w = warmth.coerceIn(-1f, 1f)
    val r = Color.red(baseColor)
    val g = Color.green(baseColor)
    val b = Color.blue(baseColor)
    val nr = (r + w * 42f).roundToInt().coerceIn(0, 255)
    val ng = (g + w * 10f).roundToInt().coerceIn(0, 255)
    val nb = (b - w * 46f).roundToInt().coerceIn(0, 255)
    return Color.rgb(nr, ng, nb)
  }

  fun drawLightArchitect(canvas: Canvas, width: Float, height: Float, state: LightArchitectState) {
    if (!state.enabled || state.intensity <= 0.01f) return
    val cx = state.lightX.coerceIn(0f, 1f) * width
    val cy = state.lightY.coerceIn(0f, 1f) * height
    val maxDim = maxOf(width, height).coerceAtLeast(1f)
    val rad = (state.radius.coerceIn(0.1f, 2f) * maxDim * 0.65f).coerceAtLeast(10f)
    val warmColor = blendWarmth(state.colorArgb, state.warmth)
    val alpha = (state.intensity.coerceIn(0f, 1f) * 200f).roundToInt().coerceIn(0, 255)
    val lit = Color.argb(alpha, Color.red(warmColor), Color.green(warmColor), Color.blue(warmColor))
    val shadowAlpha = (state.shadowOpacity.coerceIn(0f, 1f) * 145f).roundToInt().coerceIn(0, 255)
    val dark = Color.argb(shadowAlpha, 8, 5, 12)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Optional soft ambient wash
    if (state.ambientStrength > 0.02f) {
      val ambA = (state.ambientStrength.coerceIn(0f, 1f) * 65f).roundToInt().coerceIn(0, 255)
      paint.color = Color.argb(ambA, Color.red(warmColor), Color.green(warmColor), Color.blue(warmColor))
      paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
      canvas.drawRect(0f, 0f, width, height, paint)
      paint.xfermode = null
    }

    when (state.mode) {
      LightArchitectMode.SPOT -> {
        paint.shader = RadialGradient(cx, cy, rad, intArrayOf(lit, Color.TRANSPARENT, dark), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width, height, paint)
      }
      LightArchitectMode.LINEAR -> {
        val ang = state.angleDeg * (PI.toFloat() / 180f)
        val dx = cos(ang) * maxDim * 0.5f
        val dy = sin(ang) * maxDim * 0.5f
        paint.shader = LinearGradient(
          width * 0.5f - dx, height * 0.5f - dy,
          width * 0.5f + dx, height * 0.5f + dy,
          intArrayOf(lit, Color.TRANSPARENT, dark),
          floatArrayOf(0f, 0.5f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width, height, paint)
      }
      LightArchitectMode.RIM -> {
        val rimLit = Color.argb((alpha * 0.9f).roundToInt().coerceIn(0, 255), Color.red(warmColor), Color.green(warmColor), Color.blue(warmColor))
        paint.shader = RadialGradient(
          width * 0.5f, height * 0.5f, maxDim * 0.68f,
          intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, rimLit),
          floatArrayOf(0f, 0.58f, 1f),
          Shader.TileMode.CLAMP,
        )
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        canvas.drawRect(0f, 0f, width, height, paint)
      }
      LightArchitectMode.VOLUMETRIC -> {
        val ang = state.angleDeg * (PI.toFloat() / 180f)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(state.angleDeg)
        val shaftCount = 5
        for (i in 0 until shaftCount) {
          val offset = (i - shaftCount / 2f) * width * 0.14f
          val halfW = width * (0.045f + (i % 2) * 0.025f)
          val shaftA = (alpha * (0.35f + 0.25f * ((i + 1) % 2))).roundToInt().coerceIn(0, 255)
          val sc = Color.argb(shaftA, Color.red(warmColor), Color.green(warmColor), Color.blue(warmColor))
          paint.shader = LinearGradient(0f, -maxDim, 0f, maxDim, intArrayOf(sc, Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
          paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
          val path = Path().apply {
            moveTo(offset - halfW * 0.4f, -maxDim * 0.4f)
            lineTo(offset + halfW * 0.4f, -maxDim * 0.4f)
            lineTo(offset + halfW * 2.2f, maxDim)
            lineTo(offset - halfW * 2.2f, maxDim)
            close()
          }
          canvas.drawPath(path, paint)
        }
        canvas.restore()
        @Suppress("UNUSED_VARIABLE")
        val unused = ang
      }
      LightArchitectMode.CAUSTIC -> {
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        for (i in 0 until 6) {
          val px = width * (0.18f + 0.64f * ((i * 37 % 100) / 100f)) + sin(state.angleDeg * 0.05f + i) * width * 0.05f
          val py = height * (0.18f + 0.64f * ((i * 61 % 100) / 100f)) + cos(state.angleDeg * 0.05f + i) * height * 0.05f
          val r = rad * (0.28f + 0.08f * (i % 3))
          val ca = (alpha * 0.36f).roundToInt().coerceIn(0, 255)
          val cc = Color.argb(ca, Color.red(warmColor), Color.green(warmColor), Color.blue(warmColor))
          paint.shader = RadialGradient(px, py, r, intArrayOf(cc, Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
          canvas.drawCircle(px, py, r, paint)
        }
      }
    }
    paint.xfermode = null
    paint.shader = null
  }

  fun drawOrnament(canvas: Canvas, width: Float, height: Float, spec: OrnamentSpec) {
    if (!spec.enabled || spec.opacity <= 0.01f) return
    val marginX = width * ((1f - spec.scale.coerceIn(0.2f, 1.0f)) * 0.5f + 0.04f)
    val marginY = height * ((1f - spec.scale.coerceIn(0.2f, 1.0f)) * 0.5f + 0.04f)
    val rect = RectF(marginX, marginY, width - marginX, height - marginY)
    val strokeW = spec.strokeWidthPx.coerceIn(1f, 40f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = spec.colorArgb
      alpha = (spec.opacity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
      style = Paint.Style.STROKE
      strokeWidth = strokeW
    }
    val fillPaint = Paint(paint).apply { style = Paint.Style.FILL }

    when (spec.kind) {
      OrnamentKind.FRAME -> {
        canvas.drawRect(rect, paint)
        val inset = maxOf(strokeW * 3f, min(width, height) * 0.018f)
        val inner = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
        paint.strokeWidth = maxOf(1f, strokeW * 0.5f)
        canvas.drawRect(inner, paint)
        // Small corner diamonds
        val dr = inset * 0.55f
        listOf(
          rect.left to rect.top,
          rect.right to rect.top,
          rect.right to rect.bottom,
          rect.left to rect.bottom,
        ).forEach { (px, py) -> drawDiamond(canvas, px, py, dr, fillPaint) }
      }
      OrnamentKind.CORNER_BLOOM -> {
        val len = min(rect.width(), rect.height()) * 0.16f
        val corners = listOf(
          Triple(rect.left, rect.top, 0f),
          Triple(rect.right, rect.top, 90f),
          Triple(rect.right, rect.bottom, 180f),
          Triple(rect.left, rect.bottom, 270f),
        )
        corners.forEachIndexed { idx, (px, py, rot) ->
          if (!spec.symmetry && idx % 2 == 1) return@forEachIndexed
          canvas.save()
          canvas.translate(px, py)
          canvas.rotate(rot)
          val p = Path().apply {
            moveTo(0f, len)
            lineTo(0f, 0f)
            lineTo(len, 0f)
            moveTo(len * 0.25f, len * 0.25f)
            quadTo(len * 0.25f, len * 0.85f, len * 0.85f, len * 0.25f)
          }
          canvas.drawPath(p, paint)
          drawDiamond(canvas, len * 0.25f, len * 0.25f, strokeW * 1.4f, fillPaint)
          canvas.restore()
        }
      }
      OrnamentKind.DIVIDER -> {
        val cy = rect.centerY()
        val gap = min(rect.width() * 0.08f, strokeW * 10f)
        canvas.drawLine(rect.left, cy, rect.centerX() - gap, cy, paint)
        canvas.drawLine(rect.centerX() + gap, cy, rect.right, cy, paint)
        drawDiamond(canvas, rect.centerX(), cy, gap * 0.45f, paint)
        drawDiamond(canvas, rect.centerX(), cy, gap * 0.2f, fillPaint)
      }
      OrnamentKind.DIAMOND_CHAIN -> {
        val count = spec.density.coerceIn(3, 24)
        val step = rect.width() / (count - 1).coerceAtLeast(1)
        val r = min(step * 0.22f, strokeW * 3.2f)
        val yTop = rect.top
        val yBot = rect.bottom
        canvas.drawLine(rect.left, yTop, rect.right, yTop, Paint(paint).apply { strokeWidth = maxOf(1f, strokeW * 0.4f) })
        if (spec.symmetry) {
          canvas.drawLine(rect.left, yBot, rect.right, yBot, Paint(paint).apply { strokeWidth = maxOf(1f, strokeW * 0.4f) })
        }
        for (i in 0 until count) {
          val px = rect.left + i * step
          drawDiamond(canvas, px, yTop, r, if (i % 2 == 0) fillPaint else paint)
          if (spec.symmetry) {
            drawDiamond(canvas, px, yBot, r, if (i % 2 == 0) fillPaint else paint)
          }
        }
      }
      OrnamentKind.ARCH -> {
        val archH = min(rect.height() * 0.48f, rect.width() * 0.5f)
        val path = Path().apply {
          moveTo(rect.left, rect.bottom)
          lineTo(rect.left, rect.top + archH)
          quadTo(rect.left, rect.top, rect.centerX(), rect.top - strokeW * 2f)
          quadTo(rect.right, rect.top, rect.right, rect.top + archH)
          lineTo(rect.right, rect.bottom)
          close()
        }
        canvas.drawPath(path, paint)
      }
      OrnamentKind.SEAL -> {
        val cx = rect.centerX()
        val cy = rect.centerY()
        val rad = min(rect.width(), rect.height()) * 0.28f
        canvas.drawCircle(cx, cy, rad, paint)
        canvas.drawCircle(cx, cy, rad * 0.88f, Paint(paint).apply { strokeWidth = maxOf(1f, strokeW * 0.45f) })
        val rays = (spec.density * 2).coerceIn(8, 36)
        for (i in 0 until rays) {
          val a = (i.toFloat() / rays) * 2f * PI.toFloat()
          val r0 = rad * 0.90f
          val r1 = rad * (if (i % 2 == 0) 1.09f else 1.02f)
          canvas.drawLine(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * r1, cy + sin(a) * r1, paint)
        }
      }
    }
  }

  private fun drawDiamond(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
    val p = Path().apply {
      moveTo(cx, cy - r)
      lineTo(cx + r * 0.72f, cy)
      lineTo(cx, cy + r)
      lineTo(cx - r * 0.72f, cy)
      close()
    }
    canvas.drawPath(p, paint)
  }

  fun drawSurfaceFinish(canvas: Canvas, width: Float, height: Float, state: SurfaceSimulatorState) {
    if (!state.enabled || state.finish == SurfaceFinishKind.NONE) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val ang = state.angleDeg * (PI.toFloat() / 180f)
    val dx = cos(ang) * width * 0.55f
    val dy = sin(ang) * height * 0.55f
    val hiAlpha = (state.highlightStrength.coerceIn(0f, 1f) * 165f).roundToInt().coerceIn(0, 255)
    val depthAlpha = (state.depth.coerceIn(0f, 1f) * 140f).roundToInt().coerceIn(0, 255)

    when (state.finish) {
      SurfaceFinishKind.NONE -> Unit
      SurfaceFinishKind.EMBOSS, SurfaceFinishKind.BEVEL -> {
        val edgeW = maxOf(6f, min(width, height) * (0.015f + state.depth * 0.035f))
        val hi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = edgeW
          color = Color.argb(hiAlpha, 255, 250, 240)
        }
        val lo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = edgeW
          color = Color.argb(depthAlpha, 10, 6, 14)
        }
        val inv = if (state.finish == SurfaceFinishKind.BEVEL) 1f else -1f
        canvas.drawLine(0f, edgeW * 0.5f, width, edgeW * 0.5f, if (inv > 0) hi else lo)
        canvas.drawLine(edgeW * 0.5f, 0f, edgeW * 0.5f, height, if (inv > 0) hi else lo)
        canvas.drawLine(0f, height - edgeW * 0.5f, width, height - edgeW * 0.5f, if (inv > 0) lo else hi)
        canvas.drawLine(width - edgeW * 0.5f, 0f, width - edgeW * 0.5f, height, if (inv > 0) lo else hi)
      }
      SurfaceFinishKind.FOIL_GOLD -> {
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
        paint.shader = LinearGradient(
          width * 0.5f - dx, height * 0.5f - dy, width * 0.5f + dx, height * 0.5f + dy,
          intArrayOf(
            Color.argb(hiAlpha, 118, 88, 36),
            Color.argb(hiAlpha, 250, 224, 152),
            Color.argb(hiAlpha, 160, 128, 66),
            Color.argb(hiAlpha, 255, 244, 198),
          ),
          floatArrayOf(0f, 0.35f, 0.68f, 1f),
          Shader.TileMode.MIRROR,
        )
        canvas.drawRect(0f, 0f, width, height, paint)
      }
      SurfaceFinishKind.FOIL_CRIMSON -> {
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
        paint.shader = LinearGradient(
          width * 0.5f - dx, height * 0.5f - dy, width * 0.5f + dx, height * 0.5f + dy,
          intArrayOf(
            Color.argb(hiAlpha, 90, 6, 40),
            Color.argb(hiAlpha, 238, 32, 122),
            Color.argb(hiAlpha, 140, 12, 68),
            Color.argb(hiAlpha, 255, 168, 204),
          ),
          null,
          Shader.TileMode.MIRROR,
        )
        canvas.drawRect(0f, 0f, width, height, paint)
      }
      SurfaceFinishKind.CHROME -> {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
          paint.blendMode = android.graphics.BlendMode.HARD_LIGHT
        } else {
          paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
        }
        paint.shader = LinearGradient(
          width * 0.5f - dx, height * 0.5f - dy, width * 0.5f + dx, height * 0.5f + dy,
          intArrayOf(
            Color.argb(hiAlpha, 28, 28, 36),
            Color.argb(hiAlpha, 244, 246, 252),
            Color.argb(hiAlpha, 48, 44, 58),
            Color.argb(hiAlpha, 212, 218, 228),
            Color.argb(hiAlpha, 22, 20, 28),
          ),
          floatArrayOf(0f, 0.25f, 0.5f, 0.78f, 1f),
          Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width, height, paint)
      }
      SurfaceFinishKind.HOLOGRAPHIC -> {
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        val hsvColors = floatArrayOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map { baseH ->
          val h = ((baseH + state.hueShiftDeg) % 360f + 360f) % 360f
          val rgb = Color.HSVToColor(floatArrayOf(h, 0.75f, 1f))
          Color.argb((hiAlpha * 0.65f).roundToInt().coerceIn(0, 255), Color.red(rgb), Color.green(rgb), Color.blue(rgb))
        }.toIntArray()
        paint.shader = SweepGradient(width * 0.5f, height * 0.5f, hsvColors, null)
        canvas.drawRect(0f, 0f, width, height, paint)
      }
      SurfaceFinishKind.GLOSS -> {
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        val glossPath = Path().apply {
          moveTo(0f, 0f)
          lineTo(width, 0f)
          lineTo(width, height * (0.28f + state.roughness * 0.14f))
          quadTo(width * 0.5f, height * (0.48f + state.depth * 0.08f), 0f, height * 0.34f)
          close()
        }
        paint.shader = LinearGradient(
          0f, 0f, 0f, height * 0.45f,
          Color.argb((hiAlpha * 0.75f).roundToInt().coerceIn(0, 255), 255, 255, 255),
          Color.TRANSPARENT,
          Shader.TileMode.CLAMP,
        )
        canvas.drawPath(glossPath, paint)
      }
    }
    paint.xfermode = null
    paint.shader = null
  }

  // ── Parallel Realities ──

  fun createRealityBranch(doc: CompositionDocument, name: String): CompositionDocument {
    val cleanDoc = ExpansionCodec.withDocMeta(doc) { it.copy(realityBranches = emptyList()) }
    val branch = RealityBranch(
      name = name.ifBlank { "Reality ${ExpansionCodec.readDocMeta(doc).realityBranches.size + 1}" },
      documentJson = DocumentCodec.encode(cleanDoc),
    )
    return ExpansionCodec.withDocMeta(doc) { meta ->
      meta.copy(realityBranches = (listOf(branch) + meta.realityBranches).take(16))
    }
  }

  fun switchRealityBranch(doc: CompositionDocument, branchId: String): CompositionDocument? {
    val existingBranches = ExpansionCodec.readDocMeta(doc).realityBranches
    val target = existingBranches.firstOrNull { it.id == branchId } ?: return null
    val decoded = DocumentCodec.decode(target.documentJson) ?: return null
    // Preserve branch catalog across switches so no reality is ever lost
    return ExpansionCodec.withDocMeta(decoded) { meta ->
      meta.copy(realityBranches = existingBranches)
    }
  }
}
