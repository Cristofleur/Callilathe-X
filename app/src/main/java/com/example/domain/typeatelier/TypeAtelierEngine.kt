package com.example.domain.typeatelier

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import com.example.domain.dsp.MaterialFoundryEngine
import com.example.domain.model.ComponentCategory
import com.example.domain.model.ComponentInstance
import com.example.domain.model.ContourBooleanOp
import com.example.domain.model.FontMetricsSpec
import com.example.domain.model.GlyphCollisionWarning
import com.example.domain.model.GlyphComponent
import com.example.domain.model.GlyphContour
import com.example.domain.model.GlyphLicenseStatus
import com.example.domain.model.GlyphPoint
import com.example.domain.model.GlyphRecord
import com.example.domain.model.IntentionalOverlapNote
import com.example.domain.model.KerningPair
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.MetamorphosisSpec
import com.example.domain.model.OpticalProofMode
import com.example.domain.model.SharedLightRig
import com.example.domain.model.TypeAtelierProject
import com.example.domain.model.TypeProjectMode
import com.example.domain.model.TypeProjectVersion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * M5.2–M5.5 & M5.7 — Pure native vector glyph geometry, linked component resolution,
 * optical kerning/collision engine, reversible metamorphosis transforms, illuminated
 * material lettering renderer, and Armed Elegance 7-capital starter study builder.
 */
object TypeAtelierEngine {

  data class GlyphPlacement(
    val glyph: GlyphRecord,
    val xUnits: Float,
    val advanceUnits: Float,
    val kernApplied: Int,
    val boundsUnits: RectF,
  )

  /**
   * Resolves a glyph's effective contours by combining its own contours with each placed
   * [ComponentInstance] (honoring `detachedFromLink` + `detachedContours`) and then applying
   * any non-identity reversible [MetamorphosisSpec].
   */
  fun resolveEffectiveContours(
    glyph: GlyphRecord,
    library: List<GlyphComponent>,
    metamorphosis: MetamorphosisSpec = MetamorphosisSpec(),
  ): List<GlyphContour> {
    val libMap = library.associateBy { it.id }
    val combined = mutableListOf<GlyphContour>()

    combined.addAll(glyph.contours)

    glyph.components.forEach { inst ->
      val sourceContours =
        if (inst.detachedFromLink) {
          inst.detachedContours
        } else {
          libMap[inst.componentId]?.contours.orEmpty()
        }
      sourceContours.forEach { contour ->
        combined.add(transformContour(contour, inst))
      }
    }

    if (metamorphosis.isIdentity) return combined
    return applyMetamorphosis(combined, metamorphosis, glyph.advanceWidth.toFloat())
  }

  fun resolveEffectiveAdvance(glyph: GlyphRecord, metamorphosis: MetamorphosisSpec): Int {
    if (metamorphosis.isIdentity) return glyph.advanceWidth
    val scaled = glyph.advanceWidth * metamorphosis.widthScale + metamorphosis.weightDelta * 1.4f
    return scaled.roundToInt().coerceAtLeast(80)
  }

  /**
   * Detaches a linked component instance inside [glyph], freezing its resolved parent geometry
   * into `detachedContours` so later edits to the parent component leave this exception intact.
   */
  fun detachComponentInstance(
    glyph: GlyphRecord,
    instanceId: String,
    library: List<GlyphComponent>,
  ): GlyphRecord {
    val libMap = library.associateBy { it.id }
    val updated =
      glyph.components.map { inst ->
        if (inst.instanceId == instanceId && !inst.detachedFromLink) {
          val frozen = libMap[inst.componentId]?.contours.orEmpty()
          inst.copy(detachedFromLink = true, detachedContours = frozen)
        } else {
          inst
        }
      }
    return glyph.copy(components = updated)
  }

  fun transformContour(contour: GlyphContour, inst: ComponentInstance): GlyphContour {
    val rad = Math.toRadians(inst.rotationDeg.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val sx = if (inst.flipX) -inst.scaleX else inst.scaleX
    val sy = if (inst.flipY) -inst.scaleY else inst.scaleY

    fun xform(px: Float, py: Float): Pair<Float, Float> {
      val scaledX = px * sx
      val scaledY = py * sy
      val rx = scaledX * cosA - scaledY * sinA
      val ry = scaledX * sinA + scaledY * cosA
      return (rx + inst.offsetX) to (ry + inst.offsetY)
    }

    val transformed =
      contour.points.map { pt ->
        val (nx, ny) = xform(pt.x, pt.y)
        if (pt.hasCubicCurve) {
          val (nc1x, nc1y) = xform(pt.cx1!!, pt.cy1!!)
          val (nc2x, nc2y) = xform(pt.cx2!!, pt.cy2!!)
          pt.copy(x = nx, y = ny, cx1 = nc1x, cy1 = nc1y, cx2 = nc2x, cy2 = nc2y)
        } else {
          pt.copy(x = nx, y = ny)
        }
      }
    return contour.copy(points = transformed)
  }

  fun translateContour(contour: GlyphContour, dx: Float, dy: Float): GlyphContour =
    contour.copy(
      points =
        contour.points.map { pt ->
          pt.copy(
            x = pt.x + dx,
            y = pt.y + dy,
            cx1 = pt.cx1?.plus(dx),
            cy1 = pt.cy1?.plus(dy),
            cx2 = pt.cx2?.plus(dx),
            cy2 = pt.cy2?.plus(dy),
          )
        }
    )

  fun snapValue(value: Float, gridStep: Float): Float {
    if (gridStep <= 0f) return value
    return (value / gridStep).roundToInt() * gridStep
  }

  /**
   * M5.5: Controlled, reversible static outline transform.
   * Never modifies stored master contours unless user explicitly commits a copy.
   */
  fun applyMetamorphosis(
    contours: List<GlyphContour>,
    spec: MetamorphosisSpec,
    advanceWidth: Float,
  ): List<GlyphContour> {
    val slantK = tan(Math.toRadians(spec.slantDeg.toDouble())).toFloat()
    val cx = advanceWidth * 0.5f

    return contours.map { contour ->
      val b = computeContourBounds(contour)
      val midX = if (b.isEmpty) cx else b.centerX()
      val midY = if (b.isEmpty) 360f else b.centerY()
      val isOrnament = !b.isEmpty && max(b.width(), b.height()) < 140f

      fun morphPt(px: Float, py: Float): Pair<Float, Float> {
        var x = px
        var y = py
        // Ornament scaling affects small terminals/serfs around their local centroid
        if (isOrnament && spec.ornamentScale != 1f) {
          x = midX + (x - midX) * spec.ornamentScale
          y = midY + (y - midY) * spec.ornamentScale
        }
        // Weight delta expands/contracts horizontally around glyph center (and slightly vertically for contrast)
        val dxFromMid = x - midX
        val dyFromMid = y - midY
        if (spec.weightDelta != 0f) {
          val signX = if (dxFromMid >= 0f) 1f else -1f
          val signY = if (dyFromMid >= 0f) 1f else -1f
          x += signX * spec.weightDelta * 0.75f
          y += signY * spec.weightDelta * 0.25f / spec.contrastRatio.coerceIn(0.6f, 2.0f)
        }
        // Width scaling relative to origin
        x *= spec.widthScale
        // Slant shear from baseline (y = 0)
        x += y * slantK
        return x to y
      }

      contour.copy(
        points =
          contour.points.map { pt ->
            val (nx, ny) = morphPt(pt.x, pt.y)
            if (pt.hasCubicCurve) {
              val (nc1x, nc1y) = morphPt(pt.cx1!!, pt.cy1!!)
              val (nc2x, nc2y) = morphPt(pt.cx2!!, pt.cy2!!)
              pt.copy(x = nx, y = ny, cx1 = nc1x, cy1 = nc1y, cx2 = nc2x, cy2 = nc2y)
            } else {
              pt.copy(x = nx, y = ny)
            }
          }
      )
    }
  }

  /**
   * Executes a Boolean path operation (UNION, SUBTRACT, INTERSECT) via Android Path.Op
   * and converts the resulting flattened silhouette back into editable polygonal contours.
   */
  fun booleanOp(
    a: List<GlyphContour>,
    b: List<GlyphContour>,
    op: ContourBooleanOp,
  ): List<GlyphContour> {
    val pathA = contoursToFontPath(a)
    val pathB = contoursToFontPath(b)
    val pathOp =
      when (op) {
        ContourBooleanOp.UNION -> Path.Op.UNION
        ContourBooleanOp.SUBTRACT -> Path.Op.DIFFERENCE
        ContourBooleanOp.INTERSECT -> Path.Op.INTERSECT
      }
    val out = Path()
    val ok = runCatching { out.op(pathA, pathB, pathOp) }.getOrDefault(false)
    if (!ok || out.isEmpty) return a
    return extractContoursFromPath(out)
  }

  fun contoursToFontPath(contours: List<GlyphContour>): Path {
    val path = Path()
    path.fillType = Path.FillType.EVEN_ODD
    contours.forEach { contour ->
      val pts = contour.points
      if (pts.size < 2) return@forEach
      path.moveTo(pts[0].x, pts[0].y)
      for (i in 1 until pts.size) {
        val pt = pts[i]
        if (pt.hasCubicCurve) {
          path.cubicTo(pt.cx1!!, pt.cy1!!, pt.cx2!!, pt.cy2!!, pt.x, pt.y)
        } else {
          path.lineTo(pt.x, pt.y)
        }
      }
      if (contour.closed) path.close()
    }
    return path
  }

  fun contoursToScreenPath(
    contours: List<GlyphContour>,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
    scale: Float = 1f,
    baselineScreenY: Float = 0f,
  ): Path {
    val path = Path()
    path.fillType = Path.FillType.EVEN_ODD
    fun sx(fx: Float) = offsetX + fx * scale
    fun sy(fy: Float) = baselineScreenY - fy * scale + offsetY

    contours.forEach { contour ->
      val pts = contour.points
      if (pts.size < 2) return@forEach
      path.moveTo(sx(pts[0].x), sy(pts[0].y))
      for (i in 1 until pts.size) {
        val pt = pts[i]
        if (pt.hasCubicCurve) {
          path.cubicTo(sx(pt.cx1!!), sy(pt.cy1!!), sx(pt.cx2!!), sy(pt.cy2!!), sx(pt.x), sy(pt.y))
        } else {
          path.lineTo(sx(pt.x), sy(pt.y))
        }
      }
      if (contour.closed) path.close()
    }
    return path
  }

  private fun extractContoursFromPath(path: Path): List<GlyphContour> {
    val pm = android.graphics.PathMeasure(path, false)
    val result = mutableListOf<GlyphContour>()
    do {
      val len = pm.length
      if (len > 1f) {
        val step = (len / 24f).coerceIn(4f, 40f)
        val count = (len / step).toInt().coerceIn(3, 120)
        val pos = FloatArray(2)
        val pts = mutableListOf<GlyphPoint>()
        for (i in 0 until count) {
          pm.getPosTan(i * step, pos, null)
          pts.add(GlyphPoint(x = pos[0], y = pos[1]))
        }
        if (pts.size >= 3) result.add(GlyphContour(points = pts, closed = true))
      }
    } while (pm.nextContour())
    return result
  }

  fun computeContourBounds(contour: GlyphContour): RectF {
    if (contour.points.isEmpty()) return RectF()
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    contour.points.forEach { p ->
      minX = min(minX, p.x); maxX = max(maxX, p.x)
      minY = min(minY, p.y); maxY = max(maxY, p.y)
      if (p.hasCubicCurve) {
        minX = min(minX, min(p.cx1!!, p.cx2!!))
        maxX = max(maxX, max(p.cx1, p.cx2))
        minY = min(minY, min(p.cy1!!, p.cy2!!))
        maxY = max(maxY, max(p.cy1, p.cy2))
      }
    }
    return RectF(minX, minY, maxX, maxY)
  }

  fun computeGlyphBounds(contours: List<GlyphContour>): RectF {
    val out = RectF()
    var hasAny = false
    contours.forEach { c ->
      val b = computeContourBounds(c)
      if (!b.isEmpty) {
        if (!hasAny) { out.set(b); hasAny = true } else { out.union(b) }
      }
    }
    return out
  }

  fun signedArea(points: List<GlyphPoint>): Float {
    if (points.size < 3) return 0f
    var sum = 0f
    for (i in points.indices) {
      val a = points[i]
      val b = points[(i + 1) % points.size]
      sum += a.x * b.y - b.x * a.y
    }
    return sum * 0.5f
  }

  /**
   * Flattens cubic Bézier segments into lightweight polylines for quadratic TrueType export
   * and winding/extrema analysis.
   */
  fun flattenContour(contour: GlyphContour, segmentsPerCubic: Int = 8): List<Pair<Float, Float>> {
    val pts = contour.points
    if (pts.isEmpty()) return emptyList()
    val out = mutableListOf<Pair<Float, Float>>()
    out.add(pts[0].x to pts[0].y)
    for (i in 1 until pts.size) {
      val p0 = pts[i - 1]
      val p1 = pts[i]
      if (p1.hasCubicCurve) {
        val c1x = p1.cx1!!
        val c1y = p1.cy1!!
        val c2x = p1.cx2!!
        val c2y = p1.cy2!!
        for (s in 1..segmentsPerCubic) {
          val t = s.toFloat() / segmentsPerCubic
          val mt = 1f - t
          val x = mt * mt * mt * p0.x + 3 * mt * mt * t * c1x + 3 * mt * t * t * c2x + t * t * t * p1.x
          val y = mt * mt * mt * p0.y + 3 * mt * mt * t * c1y + 3 * mt * t * t * c2y + t * t * t * p1.y
          out.add(x to y)
        }
      } else {
        out.add(p1.x to p1.y)
      }
    }
    return out
  }

  // ── M5.4 Optical Chamber ────────────────────────────────────────────────────

  fun findKerning(leftKey: String, rightKey: String, pairs: List<KerningPair>): Int =
    pairs.firstOrNull { it.leftKey == leftKey && it.rightKey == rightKey }?.kernUnits ?: 0

  fun pairKey(leftKey: String, rightKey: String): String = "$leftKey|$rightKey"

  fun layoutWord(word: String, project: TypeAtelierProject): List<GlyphPlacement> {
    val glyphByCode =
      project.glyphs
        .filter { !it.isAlternate }
        .associateBy { it.codePoint }
    val notdef = project.glyphs.firstOrNull { it.glyphName == ".notdef" }
    val placements = mutableListOf<GlyphPlacement>()
    var penX = 0f
    var prevGlyph: GlyphRecord? = null

    word.forEach { ch ->
      val g = glyphByCode[ch.code] ?: glyphByCode[ch.uppercaseChar().code] ?: notdef ?: return@forEach
      val kern = if (prevGlyph != null) findKerning(prevGlyph.key, g.key, project.kerningPairs) else 0
      penX += kern.toFloat()
      val effective = resolveEffectiveContours(g, project.components, project.metamorphosis)
      val b = computeGlyphBounds(effective)
      val shifted = if (!b.isEmpty) RectF(b.left + penX, b.top, b.right + penX, b.bottom) else RectF(penX, 0f, penX, 0f)
      val adv = resolveEffectiveAdvance(g, project.metamorphosis).toFloat()
      placements.add(GlyphPlacement(g, penX, adv, kern, shifted))
      penX += adv
      prevGlyph = g
    }
    return placements
  }

  fun detectCollisionWarnings(word: String, project: TypeAtelierProject): List<GlyphCollisionWarning> {
    val placements = layoutWord(word, project)
    val notesMap = project.intentionalOverlaps.associateBy { it.pairKey }
    val warnings = mutableListOf<GlyphCollisionWarning>()
    for (i in 0 until placements.lastIndex) {
      val left = placements[i]
      val right = placements[i + 1]
      if (left.boundsUnits.isEmpty || right.boundsUnits.isEmpty) continue
      val verticalOverlap =
        min(left.boundsUnits.bottom, right.boundsUnits.bottom) > max(left.boundsUnits.top, right.boundsUnits.top)
      val horizOverlap = left.boundsUnits.right - right.boundsUnits.left
      if (verticalOverlap && horizOverlap > 6f) {
        val pk = pairKey(left.glyph.key, right.glyph.key)
        val note = notesMap[pk]
        warnings.add(
          GlyphCollisionWarning(
            pairKey = pk,
            leftGlyph = left.glyph.glyphName,
            rightGlyph = right.glyph.glyphName,
            overlapUnits = horizOverlap.roundToInt(),
            isIntentional = note != null,
            intentionalNote = note?.note,
          )
        )
      }
    }
    return warnings
  }

  fun renderProofBitmap(
    word: String,
    project: TypeAtelierProject,
    mode: OpticalProofMode,
    widthPx: Int = 960,
    heightPx: Int = 320,
    previousVersion: TypeProjectVersion? = null,
    inkColor: Int = Color.parseColor("#ECE4EA"),
    backgroundColor: Int = Color.parseColor("#110B10"),
  ): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx.coerceIn(128, 2048), heightPx.coerceIn(64, 1024), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(backgroundColor)

    val placements = layoutWord(word, project)
    if (placements.isEmpty()) return bmp

    val totalUnits = (placements.last().xUnits + placements.last().advanceUnits).coerceAtLeast(100f)
    val maxScale = (widthPx * 0.88f) / totalUnits
    val verticalScale = (heightPx * 0.56f) / project.metrics.unitsPerEm.toFloat().coerceAtLeast(500f)
    val baseScale = min(maxScale, verticalScale)
    val scale = if (mode == OpticalProofMode.SMALL_SIZE) baseScale * 0.34f else baseScale
    val startX = (widthPx - totalUnits * scale) * 0.5f
    val baselineY = heightPx * 0.68f

    // Subtle baseline + cap-height guides
    val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(65, 198, 174, 192)
      strokeWidth = 1f
    }
    canvas.drawLine(0f, baselineY, widthPx.toFloat(), baselineY, guidePaint)
    canvas.drawLine(0f, baselineY - project.metrics.capHeight * scale, widthPx.toFloat(), baselineY - project.metrics.capHeight * scale, guidePaint)

    // Previous version ghost overlay
    if (mode == OpticalProofMode.PREVIOUS_VERSION && previousVersion != null) {
      val prevProject =
        project.copy(
          metrics = previousVersion.metrics,
          glyphs = previousVersion.glyphs,
          components = previousVersion.components,
          kerningPairs = previousVersion.kerningPairs,
          metamorphosis = previousVersion.metamorphosis,
        )
      val prevPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 174, 48, 114) // Armed Elegance rose ghost
        style = Paint.Style.FILL
      }
      layoutWord(word, prevProject).forEach { pl ->
        val cs = resolveEffectiveContours(pl.glyph, prevProject.components, prevProject.metamorphosis)
        canvas.drawPath(contoursToScreenPath(cs, startX + pl.xUnits * scale, 0f, scale, baselineY), prevPaint)
      }
    }

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = if (mode == OpticalProofMode.SILHOUETTE) Color.parseColor("#ECE4EA") else inkColor
      style = if (mode == OpticalProofMode.OUTLINE) Paint.Style.STROKE else Paint.Style.FILL
      strokeWidth = if (mode == OpticalProofMode.OUTLINE) 2.2f else 0f
    }

    placements.forEach { pl ->
      val cs = resolveEffectiveContours(pl.glyph, project.components, project.metamorphosis)
      canvas.drawPath(contoursToScreenPath(cs, startX + pl.xUnits * scale, 0f, scale, baselineY), paint)
    }

    // Highlight collision zones in outline mode
    if (mode == OpticalProofMode.OUTLINE) {
      val warnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(160, 214, 96, 130)
        style = Paint.Style.STROKE
        strokeWidth = 2f
      }
      val warnings = detectCollisionWarnings(word, project)
      warnings.forEach { w ->
        val right = placements.firstOrNull { it.glyph.glyphName == w.rightGlyph } ?: return@forEach
        val x = startX + right.boundsUnits.left * scale
        val top = baselineY - right.boundsUnits.bottom * scale
        val bot = baselineY - right.boundsUnits.top * scale
        canvas.drawRect(x - 2f, top, x + w.overlapUnits * scale + 2f, bot, warnPaint)
      }
    }

    return bmp
  }

  // ── M5.7 The Illuminated Alphabet ───────────────────────────────────────────

  /**
   * Renders live M4 material recipe fills onto editable Type Atelier glyphs (or continuous word)
   * and outputs a high-resolution **transparent PNG** lettering artwork Bitmap independently of `.ttf` binaries.
   */
  fun renderIlluminatedArtwork(
    word: String,
    project: TypeAtelierProject,
    recipe: MaterialRecipe,
    light: SharedLightRig = SharedLightRig(),
    continuousAcrossWord: Boolean = true,
    worldLocked: Boolean = false,
    widthPx: Int = 1280,
    heightPx: Int = 480,
    capturedSource: Bitmap? = null,
  ): Bitmap {
    val w = widthPx.coerceIn(256, 2400)
    val h = heightPx.coerceIn(128, 1200)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

    val placements = layoutWord(word, project)
    if (placements.isEmpty()) return out

    val bundle = MaterialFoundryEngine.renderBundle(recipe, light, capturedSource, sizePx = 256)
    try {
      val totalUnits = (placements.last().xUnits + placements.last().advanceUnits).coerceAtLeast(100f)
      val scale = min((w * 0.88f) / totalUnits, (h * 0.62f) / project.metrics.unitsPerEm.toFloat().coerceAtLeast(500f))
      val startX = (w - totalUnits * scale) * 0.5f
      val baselineY = h * 0.72f

      val fullMask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      val maskCanvas = Canvas(fullMask)
      val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }

      val shader = BitmapShader(bundle.litTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
      val tileMatrix = Matrix()
      val baseMatScale = recipe.tileScale.coerceIn(0.25f, 4f)
      tileMatrix.setScale(baseMatScale, baseMatScale)
      shader.setLocalMatrix(tileMatrix)

      val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.shader = shader
        style = Paint.Style.FILL
      }

      if (continuousAcrossWord) {
        val maskPx = IntArray(w * h)
        placements.forEach { pl ->
          val cs = resolveEffectiveContours(pl.glyph, project.components, project.metamorphosis)
          rasterizeGlyphIntoMask(cs, startX + pl.xUnits * scale, scale, baselineY, w, h, maskPx)
        }
        val tw = bundle.litTile.width
        val th = bundle.litTile.height
        val tilePx = IntArray(tw * th)
        bundle.litTile.getPixels(tilePx, 0, tw, 0, 0, tw, th)
        val invScale = 1f / baseMatScale.coerceAtLeast(0.25f)
        val filledPx = IntArray(w * h)
        val lx = cos(Math.toRadians(light.azimuthDeg.toDouble())).toFloat()
        val ly = sin(Math.toRadians(light.azimuthDeg.toDouble())).toFloat()
        val shDx = (-lx * 5f).roundToInt()
        val shDy = (-ly * 5f).roundToInt()
        val shAlpha = (light.castShadowStrength.coerceIn(0.1f, 1f) * 140).toInt()
        for (y in 0 until h) {
          val row = y * w
          val ty = (((y * invScale).toInt() % th) + th) % th
          val tRow = ty * tw
          for (x in 0 until w) {
            val idx = row + x
            val mA = maskPx[idx]
            if (mA > 0) {
              val tx = (((x * invScale).toInt() % tw) + tw) % tw
              val src = tilePx[tRow + tx]
              filledPx[idx] = Color.argb(mA, Color.red(src), Color.green(src), Color.blue(src))
            } else {
              val sx = x - shDx
              val sy = y - shDy
              if (sx in 0 until w && sy in 0 until h && maskPx[sy * w + sx] > 0) {
                filledPx[idx] = Color.argb(shAlpha, 8, 4, 10)
              } else {
                filledPx[idx] = Color.TRANSPARENT
              }
            }
          }
        }
        val maskedBmp = Bitmap.createBitmap(filledPx, w, h, Bitmap.Config.ARGB_8888)
        canvas.drawBitmap(maskedBmp, 0f, 0f, null)
        maskedBmp.recycle()
      } else {
        // Per-glyph material origin so each letter carries its own distinct sheen/grain alignment
        val tw = bundle.litTile.width
        val th = bundle.litTile.height
        val tilePx = IntArray(tw * th)
        bundle.litTile.getPixels(tilePx, 0, tw, 0, 0, tw, th)
        val invScale = 1f / baseMatScale.coerceAtLeast(0.25f)
        val filledPx = IntArray(w * h)
        placements.forEachIndexed { idx, pl ->
          val glyphMask = IntArray(w * h)
          val cs = resolveEffectiveContours(pl.glyph, project.components, project.metamorphosis)
          rasterizeGlyphIntoMask(cs, startX + pl.xUnits * scale, scale, baselineY, w, h, glyphMask)
          val offX = if (worldLocked) 0 else (pl.xUnits * scale + idx * 37f).roundToInt()
          val offY = if (worldLocked) 0 else (idx * 23)
          for (y in 0 until h) {
            val row = y * w
            val ty = ((((y + offY) * invScale).toInt() % th) + th) % th
            val tRow = ty * tw
            for (x in 0 until w) {
              val i = row + x
              val mA = glyphMask[i]
              if (mA > 0) {
                val tx = ((((x + offX) * invScale).toInt() % tw) + tw) % tw
                val src = tilePx[tRow + tx]
                filledPx[i] = Color.argb(mA, Color.red(src), Color.green(src), Color.blue(src))
              }
            }
          }
        }
        val maskedBmp = Bitmap.createBitmap(filledPx, w, h, Bitmap.Config.ARGB_8888)
        canvas.drawBitmap(maskedBmp, 0f, 0f, null)
        maskedBmp.recycle()
      }

      // Crisp specular rim highlight on top-left lit edge
      val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 240, 224, 192)
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
      }
      placements.forEach { pl ->
        val cs = resolveEffectiveContours(pl.glyph, project.components, project.metamorphosis)
        canvas.drawPath(contoursToScreenPath(cs, startX + pl.xUnits * scale, 0f, scale, baselineY), rimPaint)
      }

      fullMask.recycle()
    } finally {
      bundle.recycleAll()
    }
    return out
  }

  /**
   * Pure-Kotlin even-odd scanline polygon rasterizer writing 0/255 alpha values into [mask].
   * Guarantees crisp, identical mask generation on real Android devices and headless JVM tests.
   */
  private fun rasterizeGlyphIntoMask(
    contours: List<GlyphContour>,
    offsetX: Float,
    scale: Float,
    baselineY: Float,
    width: Int,
    height: Int,
    mask: IntArray,
  ) {
    val polys =
      contours.mapNotNull { c ->
        val flat = flattenContour(c, 6)
        if (flat.size < 3) return@mapNotNull null
        flat.map { (fx, fy) -> (offsetX + fx * scale) to (baselineY - fy * scale) }
      }
    if (polys.isEmpty()) return

    var minY = height
    var maxY = 0
    polys.forEach { pts ->
      pts.forEach { (_, y) ->
        val yi = y.toInt()
        if (yi < minY) minY = yi
        if (yi > maxY) maxY = yi
      }
    }
    val y0 = minY.coerceIn(0, height - 1)
    val y1 = (maxY + 1).coerceIn(0, height - 1)
    val intersections = mutableListOf<Float>()

    for (y in y0..y1) {
      val scanY = y + 0.5f
      intersections.clear()
      polys.forEach { pts ->
        var j = pts.lastIndex
        for (i in pts.indices) {
          val a = pts[j]
          val b = pts[i]
          if ((a.second <= scanY && b.second > scanY) || (b.second <= scanY && a.second > scanY)) {
            val t = (scanY - a.second) / (b.second - a.second)
            intersections.add(a.first + t * (b.first - a.first))
          }
          j = i
        }
      }
      if (intersections.size >= 2) {
        intersections.sort()
        val row = y * width
        var k = 0
        while (k + 1 < intersections.size) {
          val xStart = intersections[k].toInt().coerceIn(0, width - 1)
          val xEnd = intersections[k + 1].toInt().coerceIn(0, width - 1)
          for (x in xStart..xEnd) {
            mask[row + x] = 255
          }
          k += 2
        }
      }
    }
  }

  // ── M5.1–M5.8 Authorized Acceptance Study: "The Language of Armed Elegance" ─

  private fun rectContour(x0: Float, y0: Float, x1: Float, y1: Float, isHole: Boolean = false): GlyphContour {
    // Outer contour clockwise in Y-up coords: (x0,y0)->(x0,y1)->(x1,y1)->(x1,y0)
    // Hole contour counter-clockwise in Y-up coords
    val pts =
      if (!isHole) {
        listOf(GlyphPoint(x = x0, y = y0), GlyphPoint(x = x0, y = y1), GlyphPoint(x = x1, y = y1), GlyphPoint(x = x1, y = y0))
      } else {
        listOf(GlyphPoint(x = x0, y = y0), GlyphPoint(x = x1, y = y0), GlyphPoint(x = x1, y = y1), GlyphPoint(x = x0, y = y1))
      }
    return GlyphContour(points = pts, closed = true, isHole = isHole)
  }

  private fun polyContour(coords: List<Pair<Float, Float>>, isHole: Boolean = false): GlyphContour =
    GlyphContour(points = coords.map { (x, y) -> GlyphPoint(x = x, y = y) }, closed = true, isHole = isHole)

  /**
   * Builds the original authorized 7-capital **Armed Elegance Study** (`C, A, L, I, T, H, E`
   * + `space` + `.notdef` + alternate `A.alt`) using shared linked components so modifying
   * `stem_dagger` or `serif_blade` propagates across linked glyphs while detached exceptions stay intact.
   */
  fun createArmedEleganceStudy(): TypeAtelierProject {
    val metrics = FontMetricsSpec(unitsPerEm = 1000, ascender = 800, descender = -200, capHeight = 720, xHeight = 500, overshoot = 18)

    val stemDagger =
      GlyphComponent(
        id = "comp_stem_dagger",
        name = "Dagger Stem",
        category = ComponentCategory.STEM,
        tags = listOf("vertical", "armed", "primary"),
        contours = listOf(rectContour(0f, 0f, 84f, 720f)),
      )
    val serifBlade =
      GlyphComponent(
        id = "comp_serif_blade",
        name = "Blade Serif",
        category = ComponentCategory.SERIF,
        tags = listOf("serif", "foot", "head"),
        contours = listOf(polyContour(listOf(-44f, 0f, 128f, 0f, 108f, 36f, -24f, 36f).chunked(2).map { it[0] to it[1] })),
      )
    val barThorn =
      GlyphComponent(
        id = "comp_bar_thorn",
        name = "Thorn Crossbar",
        category = ComponentCategory.CROSSBAR,
        tags = listOf("horizontal", "bar", "razor"),
        contours = listOf(rectContour(0f, 0f, 320f, 44f)),
      )
    val terminalDiamond =
      GlyphComponent(
        id = "comp_terminal_diamond",
        name = "Diamond Terminal",
        category = ComponentCategory.TERMINAL,
        tags = listOf("ornament", "spur"),
        contours = listOf(polyContour(listOf(0f to 28f, 28f to 56f, 56f to 28f, 28f to 0f))),
      )

    val components = listOf(stemDagger, serifBlade, barThorn, terminalDiamond)

    val notdef =
      GlyphRecord(
        key = ".notdef",
        codePoint = 0,
        glyphName = ".notdef",
        advanceWidth = 500,
        lsb = 50,
        rsb = 50,
        contours = listOf(rectContour(50f, 0f, 450f, 700f), rectContour(110f, 60f, 390f, 640f, isHole = true)),
        licenseStatus = GlyphLicenseStatus.ORIGINAL_AUTHORED,
      )

    val space =
      GlyphRecord(
        key = "U+0020",
        codePoint = 0x0020,
        glyphName = "space",
        advanceWidth = 280,
        lsb = 0,
        rsb = 0,
        contours = emptyList(),
        licenseStatus = GlyphLicenseStatus.ORIGINAL_AUTHORED,
      )

    val glyphC =
      GlyphRecord(
        key = "U+0043",
        codePoint = 'C'.code,
        glyphName = "C",
        advanceWidth = 560,
        lsb = 48,
        rsb = 42,
        contours =
          listOf(
            // High-contrast angular Venetian-gothic arch
            polyContour(
              listOf(
                140f to 738f, 450f to 738f, 510f to 620f, 455f to 608f,
                408f to 688f, 196f to 688f, 140f to 560f, 140f to 160f,
                196f to 36f, 420f to 36f, 470f to 120f, 518f to 96f,
                454f to -18f, 140f to -18f, 52f to 160f, 52f to 560f,
              )
            )
          ),
        components =
          listOf(
            ComponentInstance(instanceId = "c_term_top", componentId = terminalDiamond.id, offsetX = 468f, offsetY = 588f),
          ),
      )

    val glyphA =
      GlyphRecord(
        key = "U+0041",
        codePoint = 'A'.code,
        glyphName = "A",
        advanceWidth = 620,
        lsb = 26,
        rsb = 26,
        contours =
          listOf(
            // Left hairline leg & right thick dagger leg meeting at apex
            polyContour(listOf(34f to 0f, 108f to 0f, 316f to 640f, 272f to 738f)),
            polyContour(listOf(272f to 738f, 344f to 738f, 586f to 0f, 488f to 0f, 294f to 600f)),
          ),
        components =
          listOf(
            ComponentInstance(instanceId = "a_bar", componentId = barThorn.id, offsetX = 160f, offsetY = 230f, scaleX = 0.92f, scaleY = 0.95f),
            ComponentInstance(instanceId = "a_foot_l", componentId = serifBlade.id, offsetX = 52f, offsetY = 0f, scaleX = 0.85f),
            ComponentInstance(instanceId = "a_foot_r", componentId = serifBlade.id, offsetX = 492f, offsetY = 0f, scaleX = 0.85f),
          ),
      )

    // Alternate A.alt: detached crossbar exception + diamond crest
    val glyphAAlt =
      GlyphRecord(
        key = "U+0041.alt1",
        codePoint = 'A'.code,
        glyphName = "A.alt",
        isAlternate = true,
        alternateTag = "alt1",
        advanceWidth = 640,
        lsb = 24,
        rsb = 24,
        contours =
          listOf(
            polyContour(listOf(32f to 0f, 104f to 0f, 320f to 660f, 272f to 756f)),
            polyContour(listOf(272f to 756f, 356f to 756f, 608f to 0f, 502f to 0f, 296f to 608f)),
            // Detached bespoke high chevron crossbar that stays untouched when bar_thorn changes
            polyContour(listOf(148f to 280f, 320f to 360f, 492f to 280f, 476f to 240f, 320f to 312f, 164f to 240f)),
          ),
        components =
          listOf(
            ComponentInstance(
              instanceId = "aalt_bar_detached",
              componentId = barThorn.id,
              offsetX = 164f,
              offsetY = 250f,
              detachedFromLink = true,
              detachedContours = listOf(rectContour(0f, 0f, 280f, 32f)),
            ),
            ComponentInstance(instanceId = "aalt_crest", componentId = terminalDiamond.id, offsetX = 286f, offsetY = 740f),
          ),
        notes = "Detached exception: crossbar remains immutable when shared Thorn Crossbar is edited.",
      )

    val glyphL =
      GlyphRecord(
        key = "U+004C",
        codePoint = 'L'.code,
        glyphName = "L",
        advanceWidth = 510,
        lsb = 54,
        rsb = 30,
        components =
          listOf(
            ComponentInstance(instanceId = "l_stem", componentId = stemDagger.id, offsetX = 78f, offsetY = 0f),
            ComponentInstance(instanceId = "l_serif_t", componentId = serifBlade.id, offsetX = 78f, offsetY = 684f),
            ComponentInstance(instanceId = "l_serif_b", componentId = serifBlade.id, offsetX = 78f, offsetY = 0f),
            ComponentInstance(instanceId = "l_base", componentId = barThorn.id, offsetX = 78f, offsetY = 0f, scaleX = 1.22f, scaleY = 1.15f),
            ComponentInstance(instanceId = "l_spur", componentId = terminalDiamond.id, offsetX = 434f, offsetY = 16f),
          ),
      )

    val glyphI =
      GlyphRecord(
        key = "U+0049",
        codePoint = 'I'.code,
        glyphName = "I",
        advanceWidth = 280,
        lsb = 54,
        rsb = 54,
        components =
          listOf(
            ComponentInstance(instanceId = "i_stem", componentId = stemDagger.id, offsetX = 98f, offsetY = 0f),
            ComponentInstance(instanceId = "i_serif_t", componentId = serifBlade.id, offsetX = 98f, offsetY = 684f),
            ComponentInstance(instanceId = "i_serif_b", componentId = serifBlade.id, offsetX = 98f, offsetY = 0f),
          ),
      )

    val glyphT =
      GlyphRecord(
        key = "U+0054",
        codePoint = 'T'.code,
        glyphName = "T",
        advanceWidth = 560,
        lsb = 24,
        rsb = 24,
        components =
          listOf(
            ComponentInstance(instanceId = "t_stem", componentId = stemDagger.id, offsetX = 238f, offsetY = 0f),
            ComponentInstance(instanceId = "t_bar", componentId = barThorn.id, offsetX = 36f, offsetY = 674f, scaleX = 1.52f, scaleY = 1.1f),
            ComponentInstance(instanceId = "t_serif_b", componentId = serifBlade.id, offsetX = 238f, offsetY = 0f),
            ComponentInstance(instanceId = "t_term_l", componentId = terminalDiamond.id, offsetX = 18f, offsetY = 656f),
            ComponentInstance(instanceId = "t_term_r", componentId = terminalDiamond.id, offsetX = 486f, offsetY = 656f),
          ),
      )

    val glyphH =
      GlyphRecord(
        key = "U+0048",
        codePoint = 'H'.code,
        glyphName = "H",
        advanceWidth = 640,
        lsb = 54,
        rsb = 54,
        components =
          listOf(
            ComponentInstance(instanceId = "h_stem_l", componentId = stemDagger.id, offsetX = 80f, offsetY = 0f),
            ComponentInstance(instanceId = "h_stem_r", componentId = stemDagger.id, offsetX = 476f, offsetY = 0f),
            ComponentInstance(instanceId = "h_bar", componentId = barThorn.id, offsetX = 148f, offsetY = 360f, scaleX = 1.12f, scaleY = 0.95f),
            ComponentInstance(instanceId = "h_st_l", componentId = serifBlade.id, offsetX = 80f, offsetY = 684f),
            ComponentInstance(instanceId = "h_sb_l", componentId = serifBlade.id, offsetX = 80f, offsetY = 0f),
            ComponentInstance(instanceId = "h_st_r", componentId = serifBlade.id, offsetX = 476f, offsetY = 684f),
            ComponentInstance(instanceId = "h_sb_r", componentId = serifBlade.id, offsetX = 476f, offsetY = 0f),
          ),
      )

    val glyphE =
      GlyphRecord(
        key = "U+0045",
        codePoint = 'E'.code,
        glyphName = "E",
        advanceWidth = 540,
        lsb = 54,
        rsb = 34,
        components =
          listOf(
            ComponentInstance(instanceId = "e_stem", componentId = stemDagger.id, offsetX = 80f, offsetY = 0f),
            ComponentInstance(instanceId = "e_top", componentId = barThorn.id, offsetX = 80f, offsetY = 674f, scaleX = 1.24f, scaleY = 1.05f),
            ComponentInstance(instanceId = "e_mid", componentId = barThorn.id, offsetX = 80f, offsetY = 356f, scaleX = 0.92f, scaleY = 0.9f),
            ComponentInstance(instanceId = "e_bot", componentId = barThorn.id, offsetX = 80f, offsetY = 0f, scaleX = 1.28f, scaleY = 1.12f),
            ComponentInstance(instanceId = "e_serif_t", componentId = serifBlade.id, offsetX = 80f, offsetY = 684f),
            ComponentInstance(instanceId = "e_serif_b", componentId = serifBlade.id, offsetX = 80f, offsetY = 0f),
          ),
      )

    val glyphs = listOf(notdef, space, glyphC, glyphA, glyphAAlt, glyphL, glyphI, glyphT, glyphH, glyphE)
    val kerning =
      listOf(
        KerningPair("U+004C", "U+0041", -28),
        KerningPair("U+0054", "U+0041", -44),
        KerningPair("U+0041", "U+0054", -38),
        KerningPair("U+0043", "U+0041", -18),
        KerningPair("U+004C", "U+0049", 8),
        KerningPair("U+0048", "U+0045", -6),
      )

    val initialSnapshot =
      TypeProjectVersion(
        versionNumber = 1,
        label = "v1 — Inaugural Armed Elegance 7-Cap Study",
        metrics = metrics,
        glyphs = glyphs,
        components = components,
        kerningPairs = kerning,
        metamorphosis = MetamorphosisSpec(),
      )

    return TypeAtelierProject(
      id = "proj_armed_elegance_study",
      familyName = "Armed Elegance Study",
      styleName = "Regular",
      mode = TypeProjectMode.TITLE_CUT,
      targetWord = "CALLILATHE",
      versionCounter = 1,
      metrics = metrics,
      glyphs = glyphs,
      components = components,
      kerningPairs = kerning,
      proofStrings = listOf("CALLILATHE", "LILAC", "THE CALL"),
      versions = listOf(initialSnapshot),
    )
  }

  /** Creates a blank Genesis title-cut or complete alphabet project with `.notdef`, `space`, and required capitals. */
  fun createNewProject(
    familyName: String,
    styleName: String,
    mode: TypeProjectMode,
    targetWord: String,
  ): TypeAtelierProject {
    val seed = createArmedEleganceStudy()
    val requiredChars =
      when (mode) {
        TypeProjectMode.TITLE_CUT -> targetWord.uppercase().filter { it.isLetterOrDigit() }.toSet()
        TypeProjectMode.COMPLETE_ALPHABET -> ('A'..'Z').toSet()
      }
    val existingByCode = seed.glyphs.filter { !it.isAlternate }.associateBy { it.codePoint }
    val glyphs = mutableListOf<GlyphRecord>()
    glyphs.add(existingByCode[0]!!)
    glyphs.add(existingByCode[0x20]!!)
    requiredChars.sorted().forEach { ch ->
      val g = existingByCode[ch.code]
      if (g != null) {
        glyphs.add(g)
      } else {
        val hex = ch.code.toString(16).uppercase().padStart(4, '0')
        glyphs.add(
          GlyphRecord(
            key = "U+$hex",
            codePoint = ch.code,
            glyphName = ch.toString(),
            advanceWidth = 560,
            lsb = 40,
            rsb = 40,
            contours = emptyList(),
            licenseStatus = GlyphLicenseStatus.ORIGINAL_AUTHORED,
          )
        )
      }
    }
    return TypeAtelierProject(
      familyName = familyName.trim().ifBlank { "Untitled Study" },
      styleName = styleName.trim().ifBlank { "Regular" },
      mode = mode,
      targetWord = targetWord.uppercase().ifBlank { "CALLILATHE" },
      metrics = FontMetricsSpec(),
      glyphs = glyphs,
      components = seed.components,
      kerningPairs = emptyList(),
      proofStrings = listOf(targetWord.uppercase().ifBlank { "CALLILATHE" }),
    )
  }
}
