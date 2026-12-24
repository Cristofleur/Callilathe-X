package com.example.domain.dsp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.util.Xml
import com.example.domain.model.AdjustmentLayerKind
import com.example.domain.model.AdjustmentLayerSpec
import com.example.domain.model.BooleanOpKind
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CustomPathPoint
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.GradientMeshSpec
import com.example.domain.model.HealCloneStroke
import com.example.domain.model.OpticalInspectionMode
import com.example.domain.model.PdfPrintOptions
import com.example.domain.model.PerspectiveWarpState
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.UUID
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * E10: Professional Workflow Refinements engine.
 * Covers adjustment layers, boolean geometry, vectorization, perspective warp,
 * gradient meshes, healing/cloning strokes, optical inspection modes,
 * SVG import/export, and print-ready PDF export with DPI/bleed/crop/registration marks.
 */
object WorkflowRefinementsEngine {

  // ── Adjustment Layers ──

  fun applyAdjustmentLayer(source: Bitmap, spec: AdjustmentLayerSpec): Bitmap {
    val w = source.width
    val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)
    val amt = spec.amount.coerceIn(-100f, 100f) / 100f

    val loR = Color.red(spec.darkArgb).toFloat()
    val loG = Color.green(spec.darkArgb).toFloat()
    val loB = Color.blue(spec.darkArgb).toFloat()
    val hiR = Color.red(spec.lightArgb).toFloat()
    val hiG = Color.green(spec.lightArgb).toFloat()
    val hiB = Color.blue(spec.lightArgb).toFloat()
    val contrastFactor = (1f + amt).coerceIn(0.05f, 3f)
    val expFactor = 2f.pow(amt * 1.5f)
    val thresh = (0.5f + amt * 0.45f).coerceIn(0.05f, 0.95f)

    for (i in pixels.indices) {
      val p = pixels[i]
      val a = (p ushr 24) and 0xFF
      if (a == 0) continue
      val r = ((p ushr 16) and 0xFF).toFloat()
      val g = ((p ushr 8) and 0xFF).toFloat()
      val b = (p and 0xFF).toFloat()
      val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
      var nr = r
      var ng = g
      var nb = b
      when (spec.kind) {
        AdjustmentLayerKind.EXPOSURE -> {
          nr = r * expFactor; ng = g * expFactor; nb = b * expFactor
        }
        AdjustmentLayerKind.CONTRAST -> {
          nr = (r - 128f) * contrastFactor + 128f
          ng = (g - 128f) * contrastFactor + 128f
          nb = (b - 128f) * contrastFactor + 128f
        }
        AdjustmentLayerKind.HSL -> {
          val sat = (1f + amt).coerceIn(0f, 2.5f)
          val gray = lum * 255f
          nr = gray + (r - gray) * sat
          ng = gray + (g - gray) * sat
          nb = gray + (b - gray) * sat
        }
        AdjustmentLayerKind.DUOTONE -> {
          val mix = amt.coerceIn(0f, 1f).let { if (it == 0f) 0.85f else it }
          nr = r + ((loR + (hiR - loR) * lum) - r) * mix
          ng = g + ((loG + (hiG - loG) * lum) - g) * mix
          nb = b + ((loB + (hiB - loB) * lum) - b) * mix
        }
        AdjustmentLayerKind.INVERT -> {
          nr = 255f - r; ng = 255f - g; nb = 255f - b
        }
        AdjustmentLayerKind.THRESHOLD -> {
          val v = if (lum >= thresh) 255f else 0f
          nr = v; ng = v; nb = v
        }
        AdjustmentLayerKind.WARMTH -> {
          nr = r + amt * 42f
          ng = g + amt * 10f
          nb = b - amt * 42f
        }
      }
      pixels[i] = (a shl 24) or
        (nr.roundToInt().coerceIn(0, 255) shl 16) or
        (ng.roundToInt().coerceIn(0, 255) shl 8) or
        nb.roundToInt().coerceIn(0, 255)
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(pixels, 0, w, 0, 0, w, h)
    }
  }

  // ── Boolean Geometry ──

  fun applyBooleanOp(a: ShapeLayer, b: ShapeLayer, op: BooleanOpKind): ShapeLayer {
    val pa = buildShapeWorldPath(a)
    val pb = buildShapeWorldPath(b)
    val pathOp = when (op) {
      BooleanOpKind.UNION -> Path.Op.UNION
      BooleanOpKind.DIFFERENCE -> Path.Op.DIFFERENCE
      BooleanOpKind.INTERSECT -> Path.Op.INTERSECT
      BooleanOpKind.XOR -> Path.Op.XOR
    }
    val outPath = Path()
    outPath.op(pa, pb, pathOp)
    val bounds = RectF()
    outPath.computeBounds(bounds, true)
    val w = bounds.width().coerceAtLeast(16f)
    val h = bounds.height().coerceAtLeast(16f)
    val cx = bounds.centerX()
    val cy = bounds.centerY()

    // Sample contour with PathMeasure to produce editable normalized CustomPathPoints
    val pts = mutableListOf<CustomPathPoint>()
    val pm = android.graphics.PathMeasure(outPath, false)
    val pos = FloatArray(2)
    do {
      val len = pm.length
      if (len > 1f) {
        val steps = (len / 28f).roundToInt().coerceIn(8, 64)
        for (i in 0..steps) {
          pm.getPosTan(len * (i.toFloat() / steps), pos, null)
          pts += CustomPathPoint(
            x = (pos[0] - cx) / w,
            y = (pos[1] - cy) / h,
          )
        }
      }
    } while (pm.nextContour())

    val base = ShapeLayer(
      id = UUID.randomUUID().toString(),
      name = "${a.name} ${op.label} ${b.name}",
      kind = ShapeKind.RECTANGLE,
      fillArgb = a.fillArgb,
      centerX = cx,
      centerY = cy,
      width = w,
      height = h,
      effects = a.effects,
    )
    return ExpansionCodec.withLayerMeta(base) { it.copy(customPath = pts) } as ShapeLayer
  }

  private fun buildShapeWorldPath(s: ShapeLayer): Path {
    val rect = RectF(
      s.centerX - s.width * 0.5f,
      s.centerY - s.height * 0.5f,
      s.centerX + s.width * 0.5f,
      s.centerY + s.height * 0.5f,
    )
    val meta = ExpansionCodec.readLayerMeta(s)
    val path = if (meta.customPath.size >= 3) {
      MaterialImbuementEngine.buildCustomVectorPath(meta.customPath, rect, close = true)
    } else {
      Path().apply {
        when (s.kind) {
          ShapeKind.RECTANGLE -> addRect(rect, Path.Direction.CW)
          ShapeKind.ELLIPSE -> addOval(rect, Path.Direction.CW)
          ShapeKind.DIAMOND -> {
            moveTo(rect.centerX(), rect.top); lineTo(rect.right, rect.centerY())
            lineTo(rect.centerX(), rect.bottom); lineTo(rect.left, rect.centerY()); close()
          }
          ShapeKind.ROUNDED -> {
            val r = min(rect.width(), rect.height()) * s.cornerRadiusRatio.coerceIn(0f, 0.5f)
            addRoundRect(rect, r, r, Path.Direction.CW)
          }
        }
      }
    }
    if (s.rotationDeg != 0f) {
      val m = Matrix().apply { postRotate(s.rotationDeg, s.centerX, s.centerY) }
      path.transform(m)
    }
    return path
  }

  // ── Vectorizer (Mask / Silhouette -> Editable Path Points) ──

  fun vectorizeMaskToPath(bitmap: Bitmap, threshold: Int = 128, maxPoints: Int = 64): List<CustomPathPoint> {
    val grid = 48
    val scaled = Bitmap.createScaledBitmap(bitmap, grid, grid, true)
    val px = IntArray(grid * grid)
    scaled.getPixels(px, 0, grid, 0, 0, grid, grid)
    if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()

    fun isSolid(x: Int, y: Int): Boolean {
      if (x !in 0 until grid || y !in 0 until grid) return false
      val c = px[y * grid + x]
      val a = (c ushr 24) and 0xFF
      if (a < threshold) return false
      return true
    }

    // Extract left/right hull envelope rows for a clean closed silhouette polygon
    val leftEdge = mutableListOf<CustomPathPoint>()
    val rightEdge = mutableListOf<CustomPathPoint>()
    for (y in 0 until grid) {
      var minX = -1
      var maxX = -1
      for (x in 0 until grid) {
        if (isSolid(x, y)) {
          if (minX == -1) minX = x
          maxX = x
        }
      }
      if (minX != -1) {
        val ny = (y.toFloat() / (grid - 1)) - 0.5f
        leftEdge += CustomPathPoint(x = (minX.toFloat() / (grid - 1)) - 0.5f, y = ny)
        rightEdge += CustomPathPoint(x = (maxX.toFloat() / (grid - 1)) - 0.5f, y = ny)
      }
    }
    if (leftEdge.isEmpty()) {
      return listOf(
        CustomPathPoint(-0.5f, -0.5f),
        CustomPathPoint(0.5f, -0.5f),
        CustomPathPoint(0.5f, 0.5f),
        CustomPathPoint(-0.5f, 0.5f),
      )
    }
    val combined = rightEdge + leftEdge.reversed()
    val stride = maxOf(1, combined.size / maxPoints.coerceIn(8, 256))
    return combined.filterIndexed { i, _ -> i % stride == 0 }
  }

  // ── Perspective Warp ──

  fun computePerspectiveMatrix(bounds: RectF, warp: PerspectiveWarpState): Matrix {
    val m = Matrix()
    if (warp.isIdentity) return m
    val src = floatArrayOf(
      bounds.left, bounds.top,
      bounds.right, bounds.top,
      bounds.right, bounds.bottom,
      bounds.left, bounds.bottom,
    )
    val w = bounds.width()
    val h = bounds.height()
    val dst = floatArrayOf(
      bounds.left + warp.tlX * w, bounds.top + warp.tlY * h,
      bounds.left + warp.trX * w, bounds.top + warp.trY * h,
      bounds.left + warp.brX * w, bounds.top + warp.brY * h,
      bounds.left + warp.blX * w, bounds.top + warp.blY * h,
    )
    m.setPolyToPoly(src, 0, dst, 0, 4)
    return m
  }

  // ── Gradient Mesh ──

  fun buildGradientMeshBitmap(spec: GradientMeshSpec, width: Int, height: Int): Bitmap {
    val mw = width.coerceIn(16, 512)
    val mh = height.coerceIn(16, 512)
    val cols = spec.cols.coerceIn(2, 4)
    val rows = spec.rows.coerceIn(2, 4)
    val grid = IntArray(cols * rows) { idx ->
      spec.colorsArgb.getOrElse(idx % spec.colorsArgb.size.coerceAtLeast(1)) { 0xFF100D14.toInt() }
    }
    val out = IntArray(mw * mh)
    for (y in 0 until mh) {
      val fy = (y.toFloat() / (mh - 1).coerceAtLeast(1)) * (rows - 1)
      val r0 = fy.toInt().coerceIn(0, rows - 1)
      val r1 = (r0 + 1).coerceIn(0, rows - 1)
      val ty = fy - r0
      for (x in 0 until mw) {
        val fx = (x.toFloat() / (mw - 1).coerceAtLeast(1)) * (cols - 1)
        val c0 = fx.toInt().coerceIn(0, cols - 1)
        val c1 = (c0 + 1).coerceIn(0, cols - 1)
        val tx = fx - c0
        val p00 = grid[r0 * cols + c0]
        val p10 = grid[r0 * cols + c1]
        val p01 = grid[r1 * cols + c0]
        val p11 = grid[r1 * cols + c1]
        val r = bilerp(Color.red(p00), Color.red(p10), Color.red(p01), Color.red(p11), tx, ty)
        val g = bilerp(Color.green(p00), Color.green(p10), Color.green(p01), Color.green(p11), tx, ty)
        val b = bilerp(Color.blue(p00), Color.blue(p10), Color.blue(p01), Color.blue(p11), tx, ty)
        out[y * mw + x] = Color.argb(255, r, g, b)
      }
    }
    return Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888).apply {
      setPixels(out, 0, mw, 0, 0, mw, mh)
    }
  }

  private fun bilerp(c00: Int, c10: Int, c01: Int, c11: Int, tx: Float, ty: Float): Int {
    val top = c00 + (c10 - c00) * tx
    val bot = c01 + (c11 - c01) * tx
    return (top + (bot - top) * ty).roundToInt().coerceIn(0, 255)
  }

  // ── Healing / Cloning Strokes ──

  fun applyHealCloneStrokes(source: Bitmap, strokes: List<HealCloneStroke>): Bitmap {
    if (strokes.isEmpty()) return source
    val out = source.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(out)
    val w = out.width.toFloat()
    val h = out.height.toFloat()
    val dabPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }

    for (stroke in strokes) {
      val rad = (stroke.radiusFraction.coerceIn(0.01f, 0.25f) * min(w, h)).coerceAtLeast(4f)
      val d = (rad * 2f).roundToInt().coerceAtLeast(4)
      val srcCx = (stroke.srcNormX.coerceIn(0f, 1f) * w).roundToInt()
      val srcCy = (stroke.srcNormY.coerceIn(0f, 1f) * h).roundToInt()
      val dab = Bitmap.createBitmap(d, d, Bitmap.Config.ARGB_8888)
      val dc = Canvas(dab)
      val srcRect = android.graphics.Rect(
        (srcCx - d / 2).coerceIn(0, out.width - 1),
        (srcCy - d / 2).coerceIn(0, out.height - 1),
        (srcCx + d / 2).coerceIn(1, out.width),
        (srcCy + d / 2).coerceIn(1, out.height),
      )
      dc.drawBitmap(source, srcRect, RectF(0f, 0f, d.toFloat(), d.toFloat()), null)
      val innerStop = (1f - stroke.feather.coerceIn(0.05f, 1f)).coerceIn(0f, 0.9f)
      maskPaint.shader = RadialGradient(
        d * 0.5f, d * 0.5f, d * 0.5f,
        intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
        floatArrayOf(0f, innerStop, 1f),
        Shader.TileMode.CLAMP,
      )
      dc.drawRect(0f, 0f, d.toFloat(), d.toFloat(), maskPaint)
      dabPaint.alpha = if (stroke.isClone) 255 else 195
      stroke.points.forEach { pt ->
        canvas.drawBitmap(dab, pt.x * w - d * 0.5f, pt.y * h - d * 0.5f, dabPaint)
      }
      dab.recycle()
    }
    return out
  }

  // ── Optical Inspection Color Matrix ──

  fun buildInspectionColorMatrix(mode: OpticalInspectionMode): ColorMatrix? =
    when (mode) {
      OpticalInspectionMode.NORMAL,
      OpticalInspectionMode.MIRROR_H,
      OpticalInspectionMode.MIRROR_V, -> null
      OpticalInspectionMode.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }
      OpticalInspectionMode.HIGH_CONTRAST -> ColorMatrix(
        floatArrayOf(
          2.1f, 0f, 0f, 0f, -140f,
          0f, 2.1f, 0f, 0f, -140f,
          0f, 0f, 2.1f, 0f, -140f,
          0f, 0f, 0f, 1f, 0f,
        ),
      )
      OpticalInspectionMode.ALPHA_ONLY -> ColorMatrix(
        floatArrayOf(
          0f, 0f, 0f, 1f, 0f,
          0f, 0f, 0f, 1f, 0f,
          0f, 0f, 0f, 1f, 0f,
          0f, 0f, 0f, 0f, 255f,
        ),
      )
    }

  // ── SVG Export & Import ──

  private fun colorHex(argb: Int): String = String.format("#%06X", argb and 0xFFFFFF)

  private fun xmlEscape(text: String): String =
    text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

  fun exportSvg(doc: CompositionDocument): String {
    val sb = StringBuilder()
    sb.appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
    sb.appendLine("""<svg xmlns="http://www.w3.org/2000/svg" width="${doc.widthPx}" height="${doc.heightPx}" viewBox="0 0 ${doc.widthPx} ${doc.heightPx}">""")
    if (!doc.isTransparent) {
      sb.appendLine("""  <rect width="${doc.widthPx}" height="${doc.heightPx}" fill="${colorHex(doc.backgroundColorArgb)}"/>""")
    }
    for (layer in doc.layers) {
      if (!layer.visible) continue
      val op = String.format("%.3f", layer.opacity.coerceIn(0f, 1f))
      when (layer) {
        is ShapeLayer -> {
          val meta = ExpansionCodec.readLayerMeta(layer)
          val fill = colorHex(layer.fillArgb)
          if (meta.customPath.size >= 3) {
            val d = buildString {
              meta.customPath.forEachIndexed { idx, p ->
                val x = layer.centerX + p.x * layer.width
                val y = layer.centerY + p.y * layer.height
                append(if (idx == 0) "M $x $y " else "L $x $y ")
              }
              append("Z")
            }
            sb.appendLine("""  <path d="$d" fill="$fill" opacity="$op" data-name="${xmlEscape(layer.name)}"/>""")
          } else {
            when (layer.kind) {
              ShapeKind.ELLIPSE -> sb.appendLine("""  <ellipse cx="${layer.centerX}" cy="${layer.centerY}" rx="${layer.width / 2f}" ry="${layer.height / 2f}" fill="$fill" opacity="$op" data-name="${xmlEscape(layer.name)}"/>""")
              ShapeKind.DIAMOND -> {
                val x0 = layer.centerX; val y0 = layer.centerY - layer.height / 2f
                val x1 = layer.centerX + layer.width / 2f; val y1 = layer.centerY
                val x2 = layer.centerX; val y2 = layer.centerY + layer.height / 2f
                val x3 = layer.centerX - layer.width / 2f; val y3 = layer.centerY
                sb.appendLine("""  <polygon points="$x0,$y0 $x1,$y1 $x2,$y2 $x3,$y3" fill="$fill" opacity="$op" data-name="${xmlEscape(layer.name)}"/>""")
              }
              else -> {
                val rx = if (layer.kind == ShapeKind.ROUNDED) min(layer.width, layer.height) * layer.cornerRadiusRatio else 0f
                sb.appendLine("""  <rect x="${layer.centerX - layer.width / 2f}" y="${layer.centerY - layer.height / 2f}" width="${layer.width}" height="${layer.height}" rx="$rx" fill="$fill" opacity="$op" data-name="${xmlEscape(layer.name)}"/>""")
              }
            }
          }
        }
        is TextLayer -> {
          val fill = colorHex(layer.colorArgb)
          sb.appendLine("""  <text x="${layer.centerX}" y="${layer.centerY}" font-size="${layer.fontSizePx}" fill="$fill" opacity="$op" text-anchor="middle">${xmlEscape(layer.text)}</text>""")
        }
        else -> Unit
      }
    }
    sb.appendLine("</svg>")
    return sb.toString()
  }

  fun importSvg(svgXml: String): CompositionDocument {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(StringReader(svgXml))

    var docW = 1080
    var docH = 1080
    val layers = mutableListOf<com.example.domain.model.LayerItem>()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG) {
        when (parser.name.lowercase()) {
          "svg" -> {
            val vb = parser.getAttributeValue(null, "viewBox")?.trim()?.split(Regex("[\\s,]+"))
            if (vb != null && vb.size == 4) {
              docW = vb[2].toFloatOrNull()?.roundToInt()?.coerceIn(64, 8192) ?: docW
              docH = vb[3].toFloatOrNull()?.roundToInt()?.coerceIn(64, 8192) ?: docH
            } else {
              docW = parser.getAttributeValue(null, "width")?.replace(Regex("[^0-9.]"), "")?.toFloatOrNull()?.roundToInt()?.coerceIn(64, 8192) ?: docW
              docH = parser.getAttributeValue(null, "height")?.replace(Regex("[^0-9.]"), "")?.toFloatOrNull()?.roundToInt()?.coerceIn(64, 8192) ?: docH
            }
          }
          "rect" -> {
            val x = parser.getAttributeValue(null, "x")?.toFloatOrNull() ?: 0f
            val y = parser.getAttributeValue(null, "y")?.toFloatOrNull() ?: 0f
            val w = parser.getAttributeValue(null, "width")?.toFloatOrNull() ?: docW.toFloat()
            val h = parser.getAttributeValue(null, "height")?.toFloatOrNull() ?: docH.toFloat()
            val fill = parseSvgColor(parser.getAttributeValue(null, "fill"))
            val rx = parser.getAttributeValue(null, "rx")?.toFloatOrNull() ?: 0f
            layers += ShapeLayer(
              name = parser.getAttributeValue(null, "data-name") ?: "SVG Rect",
              kind = if (rx > 0f) ShapeKind.ROUNDED else ShapeKind.RECTANGLE,
              fillArgb = fill,
              centerX = x + w * 0.5f,
              centerY = y + h * 0.5f,
              width = w.coerceAtLeast(16f),
              height = h.coerceAtLeast(16f),
              cornerRadiusRatio = if (rx > 0f) (rx / min(w, h).coerceAtLeast(1f)).coerceIn(0f, 0.5f) else 0.1f,
            )
          }
          "circle", "ellipse" -> {
            val cx = parser.getAttributeValue(null, "cx")?.toFloatOrNull() ?: (docW * 0.5f)
            val cy = parser.getAttributeValue(null, "cy")?.toFloatOrNull() ?: (docH * 0.5f)
            val r = parser.getAttributeValue(null, "r")?.toFloatOrNull()
            val rx = r ?: parser.getAttributeValue(null, "rx")?.toFloatOrNull() ?: 120f
            val ry = r ?: parser.getAttributeValue(null, "ry")?.toFloatOrNull() ?: 120f
            layers += ShapeLayer(
              name = parser.getAttributeValue(null, "data-name") ?: "SVG Ellipse",
              kind = ShapeKind.ELLIPSE,
              fillArgb = parseSvgColor(parser.getAttributeValue(null, "fill")),
              centerX = cx,
              centerY = cy,
              width = (rx * 2f).coerceAtLeast(16f),
              height = (ry * 2f).coerceAtLeast(16f),
            )
          }
          "polygon", "polyline" -> {
            val rawPts = parser.getAttributeValue(null, "points")?.trim()?.split(Regex("[\\s,]+")) ?: emptyList()
            val coords = mutableListOf<Pair<Float, Float>>()
            var idx = 0
            while (idx + 1 < rawPts.size) {
              val px = rawPts[idx].toFloatOrNull()
              val py = rawPts[idx + 1].toFloatOrNull()
              if (px != null && py != null) coords += px to py
              idx += 2
            }
            if (coords.size >= 3) {
              val minX = coords.minOf { it.first }; val maxX = coords.maxOf { it.first }
              val minY = coords.minOf { it.second }; val maxY = coords.maxOf { it.second }
              val w = (maxX - minX).coerceAtLeast(16f); val h = (maxY - minY).coerceAtLeast(16f)
              val cx = (minX + maxX) * 0.5f; val cy = (minY + maxY) * 0.5f
              val norm = coords.map { CustomPathPoint((it.first - cx) / w, (it.second - cy) / h) }
              val shape = ShapeLayer(
                name = parser.getAttributeValue(null, "data-name") ?: "SVG Polygon",
                kind = ShapeKind.RECTANGLE,
                fillArgb = parseSvgColor(parser.getAttributeValue(null, "fill")),
                centerX = cx, centerY = cy, width = w, height = h,
              )
              layers += ExpansionCodec.withLayerMeta(shape) { it.copy(customPath = norm) }
            }
          }
          "text" -> {
            val tx = parser.getAttributeValue(null, "x")?.toFloatOrNull() ?: (docW * 0.5f)
            val ty = parser.getAttributeValue(null, "y")?.toFloatOrNull() ?: (docH * 0.5f)
            val fs = parser.getAttributeValue(null, "font-size")?.toFloatOrNull() ?: 72f
            val fill = parseSvgColor(parser.getAttributeValue(null, "fill"))
            val body = runCatching { parser.nextText() }.getOrDefault("")
            if (body.isNotBlank()) {
              layers += TextLayer(
                name = body.take(24),
                text = body.trim(),
                fontSizePx = fs.coerceIn(16f, 600f),
                colorArgb = fill,
                centerX = tx,
                centerY = ty,
                boxWidth = docW * 0.85f,
              )
            }
          }
        }
      }
      event = parser.next()
    }
    return CompositionDocument(
      title = "Imported SVG",
      widthPx = docW,
      heightPx = docH,
      isTransparent = true,
      layers = layers,
    )
  }

  private fun parseSvgColor(raw: String?): Int {
    if (raw.isNullOrBlank()) return 0xFFE7D7B5.toInt()
    return runCatching { Color.parseColor(raw.trim()) }.getOrDefault(0xFFE7D7B5.toInt())
  }

  // ── Print-Ready PDF Export ──

  data class PdfLayoutMetrics(
    val dpi: Int,
    val trimWidthPt: Int,
    val trimHeightPt: Int,
    val bleedPt: Int,
    val slugPadPt: Int,
    val pageWidthPt: Int,
    val pageHeightPt: Int,
    val trimLeftPt: Float,
    val trimTopPt: Float,
  )

  fun computePdfLayoutMetrics(
    doc: CompositionDocument,
    options: PdfPrintOptions = PdfPrintOptions(),
  ): PdfLayoutMetrics {
    val dpi = options.dpi.coerceIn(72, 600)
    // Convert px -> PDF points (72 pt/in)
    val ptPerPx = 72f / dpi
    val trimW = (doc.widthPx * ptPerPx).roundToInt().coerceAtLeast(72)
    val trimH = (doc.heightPx * ptPerPx).roundToInt().coerceAtLeast(72)
    val bleedPt = (options.bleedPx.coerceIn(0, 200) * ptPerPx).roundToInt()
    val slugPad = if (options.drawCropMarks || options.includeTitleSlug) 36 else 0
    val pageW = trimW + (bleedPt + slugPad) * 2
    val pageH = trimH + (bleedPt + slugPad) * 2
    return PdfLayoutMetrics(
      dpi = dpi,
      trimWidthPt = trimW,
      trimHeightPt = trimH,
      bleedPt = bleedPt,
      slugPadPt = slugPad,
      pageWidthPt = pageW,
      pageHeightPt = pageH,
      trimLeftPt = (bleedPt + slugPad).toFloat(),
      trimTopPt = (bleedPt + slugPad).toFloat(),
    )
  }

  fun exportPdfBytes(
    doc: CompositionDocument,
    renderedBitmap: Bitmap,
    options: PdfPrintOptions = PdfPrintOptions(),
    title: String = "CALLILATHE X Artwork",
  ): ByteArray {
    val m = computePdfLayoutMetrics(doc, options)
    val dpi = m.dpi
    val trimW = m.trimWidthPt
    val trimH = m.trimHeightPt
    val bleedPt = m.bleedPt
    val slugPad = m.slugPadPt
    val pageW = m.pageWidthPt
    val pageH = m.pageHeightPt

    val pdf = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
    val page = pdf.startPage(pageInfo)
    val c = page.canvas
    c.drawColor(Color.WHITE)

    val trimLeft = (bleedPt + slugPad).toFloat()
    val trimTop = (bleedPt + slugPad).toFloat()
    val trimRight = trimLeft + trimW
    val trimBottom = trimTop + trimH
    val bleedRect = RectF(trimLeft - bleedPt, trimTop - bleedPt, trimRight + bleedPt, trimBottom + bleedPt)
    c.drawBitmap(renderedBitmap, null, bleedRect, Paint(Paint.FILTER_BITMAP_FLAG))

    val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.BLACK
      strokeWidth = 0.75f
      style = Paint.Style.STROKE
    }
    if (options.drawCropMarks) {
      val len = 18f
      val off = 6f
      // Top-left
      c.drawLine(trimLeft - len - off, trimTop, trimLeft - off, trimTop, markPaint)
      c.drawLine(trimLeft, trimTop - len - off, trimLeft, trimTop - off, markPaint)
      // Top-right
      c.drawLine(trimRight + off, trimTop, trimRight + len + off, trimTop, markPaint)
      c.drawLine(trimRight, trimTop - len - off, trimRight, trimTop - off, markPaint)
      // Bottom-left
      c.drawLine(trimLeft - len - off, trimBottom, trimLeft - off, trimBottom, markPaint)
      c.drawLine(trimLeft, trimBottom + off, trimLeft, trimBottom + len + off, markPaint)
      // Bottom-right
      c.drawLine(trimRight + off, trimBottom, trimRight + len + off, trimBottom, markPaint)
      c.drawLine(trimRight, trimBottom + off, trimRight, trimBottom + len + off, markPaint)
    }
    if (options.drawRegistration) {
      val r = 5f
      val points = listOf(
        pageW * 0.5f to slugPad * 0.45f,
        pageW * 0.5f to pageH - slugPad * 0.45f,
      )
      points.forEach { (rx, ry) ->
        c.drawCircle(rx, ry, r, markPaint)
        c.drawLine(rx - r * 1.5f, ry, rx + r * 1.5f, ry, markPaint)
        c.drawLine(rx, ry - r * 1.5f, rx, ry + r * 1.5f, markPaint)
      }
    }
    if (options.includeTitleSlug) {
      val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.DKGRAY
        textSize = 7f
      }
      c.drawText("$title  •  ${doc.widthPx}x${doc.heightPx}px  •  ${dpi} DPI  •  Bleed ${options.bleedPx}px", trimLeft, pageH - 10f, textPaint)
    }

    pdf.finishPage(page)
    val bos = ByteArrayOutputStream()
    pdf.writeTo(bos)
    pdf.close()
    return bos.toByteArray()
  }
}
