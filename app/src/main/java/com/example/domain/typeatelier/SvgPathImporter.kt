package com.example.domain.typeatelier

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.model.GlyphContour
import com.example.domain.model.GlyphPoint
import kotlin.math.abs
import kotlin.math.hypot

/**
 * M5.2 — Safe bounded SVG path parser and offline bitmap-to-outline tracer for Type Atelier.
 * Enforces strict command/node limits to protect against malformed or adversarial SVG inputs.
 */
object SvgPathImporter {
  private const val MAX_INPUT_CHARS = 250_000
  private const val MAX_COMMANDS = 8_000
  private const val MAX_POINTS_TOTAL = 12_000
  private const val MAX_TRACE_DIM = 256

  data class ImportResult(
    val contours: List<GlyphContour>,
    val warnings: List<String> = emptyList(),
    val error: String? = null,
  )

  /**
   * Parses an SVG path `d` attribute (or extracts the first `<path d="...">` inside a small SVG snippet).
   * Supports M/m, L/l, H/h, V/v, C/c, Q/q, Z/z commands with strict bounds.
   * Flips SVG Y-down coordinates into font design Y-up coordinates mapped inside [capHeight].
   */
  fun parseSvgPath(
    rawInput: String,
    capHeight: Float = 720f,
    flipY: Boolean = true,
    scale: Float = 1f,
  ): ImportResult {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) return ImportResult(emptyList(), error = "SVG path input is empty.")
    if (trimmed.length > MAX_INPUT_CHARS) {
      return ImportResult(emptyList(), error = "SVG input exceeds $MAX_INPUT_CHARS character safety limit.")
    }

    // Reject script/entity attacks if full SVG XML is pasted
    val lower = trimmed.lowercase()
    if (lower.contains("<!entity") || lower.contains("<script") || lower.contains("javascript:")) {
      return ImportResult(emptyList(), error = "Rejected unsafe XML/script construct in SVG input.")
    }

    val dData =
      if (trimmed.startsWith("<")) {
        val regex = Regex("""\bd\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        val matches = regex.findAll(trimmed).map { it.groupValues[1] }.toList()
        if (matches.isEmpty()) return ImportResult(emptyList(), error = "No <path d=\"...\"> found in SVG.")
        matches.joinToString(" ")
      } else {
        trimmed
      }

    val tokens = tokenize(dData)
    if (tokens.isEmpty()) return ImportResult(emptyList(), error = "No valid SVG path tokens found.")

    val contours = mutableListOf<GlyphContour>()
    val currentPoints = mutableListOf<GlyphPoint>()
    val warnings = mutableListOf<String>()

    var idx = 0
    var cmd = ' '
    var curX = 0f
    var curY = 0f
    var startX = 0f
    var startY = 0f
    var commandsSeen = 0
    var totalPoints = 0

    fun toFontX(x: Float): Float = x * scale
    fun toFontY(y: Float): Float = (if (flipY) capHeight - y else y) * scale

    fun flushContour(closed: Boolean) {
      if (currentPoints.size >= 2) {
        contours.add(
          GlyphContour(
            points = currentPoints.toList(),
            closed = closed,
            isHole = false,
          )
        )
      }
      currentPoints.clear()
    }

    fun readFloat(): Float? {
      if (idx >= tokens.size) return null
      val v = tokens[idx].toFloatOrNull() ?: return null
      if (!v.isFinite() || abs(v) > 100_000f) return null
      idx++
      return v
    }

    while (idx < tokens.size) {
      if (++commandsSeen > MAX_COMMANDS) {
        return ImportResult(emptyList(), error = "SVG exceeded maximum command cap ($MAX_COMMANDS).")
      }
      val tok = tokens[idx]
      if (tok.length == 1 && tok[0].isLetter()) {
        cmd = tok[0]
        idx++
      } else if (cmd == ' ') {
        return ImportResult(emptyList(), error = "SVG path must begin with a move/draw command.")
      }

      when (cmd) {
        'M', 'm' -> {
          val x = readFloat() ?: return ImportResult(emptyList(), error = "Invalid coordinate after '$cmd'.")
          val y = readFloat() ?: return ImportResult(emptyList(), error = "Invalid Y coordinate after '$cmd'.")
          if (currentPoints.isNotEmpty()) flushContour(closed = false)
          curX = if (cmd == 'm') curX + x else x
          curY = if (cmd == 'm') curY + y else y
          startX = curX
          startY = curY
          currentPoints.add(GlyphPoint(x = toFontX(curX), y = toFontY(curY)))
          totalPoints++
          // Subsequent coordinate pairs default to implicit lineto
          cmd = if (cmd == 'm') 'l' else 'L'
        }
        'L', 'l' -> {
          val x = readFloat() ?: return ImportResult(emptyList(), error = "Invalid coordinate after '$cmd'.")
          val y = readFloat() ?: return ImportResult(emptyList(), error = "Invalid Y coordinate after '$cmd'.")
          curX = if (cmd == 'l') curX + x else x
          curY = if (cmd == 'l') curY + y else y
          currentPoints.add(GlyphPoint(x = toFontX(curX), y = toFontY(curY)))
          totalPoints++
        }
        'H', 'h' -> {
          val x = readFloat() ?: return ImportResult(emptyList(), error = "Invalid coordinate after '$cmd'.")
          curX = if (cmd == 'h') curX + x else x
          currentPoints.add(GlyphPoint(x = toFontX(curX), y = toFontY(curY)))
          totalPoints++
        }
        'V', 'v' -> {
          val y = readFloat() ?: return ImportResult(emptyList(), error = "Invalid coordinate after '$cmd'.")
          curY = if (cmd == 'v') curY + y else y
          currentPoints.add(GlyphPoint(x = toFontX(curX), y = toFontY(curY)))
          totalPoints++
        }
        'C', 'c' -> {
          val x1 = readFloat() ?: return ImportResult(emptyList(), error = "Invalid cubic x1.")
          val y1 = readFloat() ?: return ImportResult(emptyList(), error = "Invalid cubic y1.")
          val x2 = readFloat() ?: return ImportResult(emptyList(), error = "Invalid cubic x2.")
          val y2 = readFloat() ?: return ImportResult(emptyList(), error = "Invalid cubic y2.")
          val x = readFloat() ?: return ImportResult(emptyList(), error = "Invalid cubic end x.")
          val y = readFloat() ?: return ImportResult(emptyList(), error = "Invalid cubic end y.")
          val bx = if (cmd == 'c') curX else 0f
          val by = if (cmd == 'c') curY else 0f
          curX = bx + x
          curY = by + y
          currentPoints.add(
            GlyphPoint(
              x = toFontX(curX),
              y = toFontY(curY),
              cx1 = toFontX(bx + x1),
              cy1 = toFontY(by + y1),
              cx2 = toFontX(bx + x2),
              cy2 = toFontY(by + y2),
              isSmooth = true,
            )
          )
          totalPoints++
        }
        'Q', 'q' -> {
          // Promote quadratic control point (qx, qy) to exact equivalent cubic handles
          val qx = readFloat() ?: return ImportResult(emptyList(), error = "Invalid quadratic x.")
          val qy = readFloat() ?: return ImportResult(emptyList(), error = "Invalid quadratic y.")
          val x = readFloat() ?: return ImportResult(emptyList(), error = "Invalid quadratic end x.")
          val y = readFloat() ?: return ImportResult(emptyList(), error = "Invalid quadratic end y.")
          val p0x = curX
          val p0y = curY
          val bx = if (cmd == 'q') curX else 0f
          val by = if (cmd == 'q') curY else 0f
          val cqx = bx + qx
          val cqy = by + qy
          curX = bx + x
          curY = by + y
          val c1x = p0x + (2f / 3f) * (cqx - p0x)
          val c1y = p0y + (2f / 3f) * (cqy - p0y)
          val c2x = curX + (2f / 3f) * (cqx - curX)
          val c2y = curY + (2f / 3f) * (cqy - curY)
          currentPoints.add(
            GlyphPoint(
              x = toFontX(curX),
              y = toFontY(curY),
              cx1 = toFontX(c1x),
              cy1 = toFontY(c1y),
              cx2 = toFontX(c2x),
              cy2 = toFontY(c2y),
              isSmooth = true,
            )
          )
          totalPoints++
        }
        'Z', 'z' -> {
          curX = startX
          curY = startY
          flushContour(closed = true)
          cmd = ' '
        }
        else -> {
          warnings.add("Skipped unsupported SVG command '$cmd'; convert arcs/smooth shorthand to C/Q/L first.")
          cmd = ' '
        }
      }

      if (totalPoints > MAX_POINTS_TOTAL) {
        return ImportResult(emptyList(), error = "SVG exceeded maximum point limit ($MAX_POINTS_TOTAL).")
      }
    }

    if (currentPoints.isNotEmpty()) flushContour(closed = false)
    if (contours.isEmpty()) return ImportResult(emptyList(), warnings, error = "No contours could be constructed.")

    // Auto-mark enclosed contours as holes using signed containment
    val normalized = markNestedHoles(contours)
    return ImportResult(normalized, warnings)
  }

  /**
   * Offline raster-to-outline tracer for original drawn/imported glyph silhouettes.
   * Extracts outer bounding polygonal contours using Moore-neighbor boundary tracing on a thresholded mask.
   */
  fun traceBitmapToContours(
    bitmap: Bitmap,
    threshold: Int = 128,
    invertDarkInk: Boolean = true,
    targetCapHeight: Float = 720f,
    maxErrorPx: Float = 1.8f,
  ): ImportResult {
    if (bitmap.width <= 0 || bitmap.height <= 0) {
      return ImportResult(emptyList(), error = "Source image is empty.")
    }
    val scaleFactor = minOf(1f, MAX_TRACE_DIM.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat())
    val w = maxOf(8, (bitmap.width * scaleFactor).toInt())
    val h = maxOf(8, (bitmap.height * scaleFactor).toInt())
    val scaled =
      if (w != bitmap.width || h != bitmap.height) Bitmap.createScaledBitmap(bitmap, w, h, true) else bitmap

    val mask = BooleanArray(w * h)
    var minY = h
    var maxY = -1
    for (y in 0 until h) {
      for (x in 0 until w) {
        val c = scaled.getPixel(x, y)
        val alpha = Color.alpha(c)
        val lum = (Color.red(c) * 0.299f + Color.green(c) * 0.587f + Color.blue(c) * 0.114f).toInt()
        val isInk =
          if (alpha < 48) {
            false
          } else if (invertDarkInk) {
            lum <= threshold
          } else {
            lum >= threshold
          }
        mask[y * w + x] = isInk
        if (isInk) {
          if (y < minY) minY = y
          if (y > maxY) maxY = y
        }
      }
    }
    if (scaled !== bitmap) scaled.recycle()

    if (maxY < minY) {
      return ImportResult(emptyList(), error = "No ink pixels detected at threshold $threshold.")
    }

    val spanY = maxOf(1, maxY - minY + 1)
    val fontScale = targetCapHeight / spanY.toFloat()
    val visited = BooleanArray(w * h)
    val contours = mutableListOf<GlyphContour>()

    // 8-connected Moore neighbor offsets (clockwise)
    val dx = intArrayOf(1, 1, 0, -1, -1, -1, 0, 1)
    val dy = intArrayOf(0, 1, 1, 1, 0, -1, -1, -1)

    for (y in 0 until h) {
      for (x in 0 until w) {
        val idx = y * w + x
        val leftEmpty = x == 0 || !mask[idx - 1]
        if (mask[idx] && leftEmpty && !visited[idx] && contours.size < 32) {
          val rawPts = mutableListOf<Pair<Float, Float>>()
          var cx = x
          var cy = y
          var backtrackDir = 4 // came from left
          var steps = 0
          val maxSteps = w * h * 2
          do {
            visited[cy * w + cx] = true
            rawPts.add(cx.toFloat() to cy.toFloat())
            var found = false
            val startDir = (backtrackDir + 1) % 8
            for (k in 0 until 8) {
              val d = (startDir + k) % 8
              val nx = cx + dx[d]
              val ny = cy + dy[d]
              if (nx in 0 until w && ny in 0 until h && mask[ny * w + nx]) {
                cx = nx
                cy = ny
                backtrackDir = (d + 4) % 8
                found = true
                break
              }
            }
            if (!found) break
            steps++
          } while ((cx != x || cy != y) && steps < maxSteps)

          val simplified = simplifyPolygon(rawPts, maxErrorPx)
          if (simplified.size >= 3) {
            val fontPts =
              simplified.map { (px, py) ->
                GlyphPoint(
                  x = (px * fontScale).coerceIn(-500f, 3000f),
                  y = ((maxY - py) * fontScale).coerceIn(-500f, 2000f),
                )
              }
            contours.add(GlyphContour(points = fontPts, closed = true))
          }
        }
      }
    }

    if (contours.isEmpty()) {
      return ImportResult(emptyList(), error = "Could not trace closed contours from image.")
    }
    return ImportResult(
      contours = markNestedHoles(contours),
      warnings = listOf("Traced ${contours.size} editable contour(s). Refine curves in Scriptorium."),
    )
  }

  private fun simplifyPolygon(pts: List<Pair<Float, Float>>, epsilon: Float): List<Pair<Float, Float>> {
    if (pts.size <= 4) return pts
    val keep = BooleanArray(pts.size)
    keep[0] = true
    keep[pts.lastIndex] = true

    fun rdp(start: Int, end: Int) {
      if (end - start <= 1) return
      var maxDist = -1f
      var index = start
      val a = pts[start]
      val b = pts[end]
      val dx = b.first - a.first
      val dy = b.second - a.second
      val len = hypot(dx, dy).coerceAtLeast(1e-4f)
      for (i in start + 1 until end) {
        val p = pts[i]
        val dist = abs(dy * p.first - dx * p.second + b.first * a.second - b.second * a.first) / len
        if (dist > maxDist) {
          maxDist = dist
          index = i
        }
      }
      if (maxDist > epsilon) {
        keep[index] = true
        rdp(start, index)
        rdp(index, end)
      }
    }

    rdp(0, pts.lastIndex)
    return pts.filterIndexed { i, _ -> keep[i] }
  }

  private fun markNestedHoles(contours: List<GlyphContour>): List<GlyphContour> {
    if (contours.size <= 1) return contours
    return contours.mapIndexed { i, c ->
      val sample = c.points.firstOrNull() ?: return@mapIndexed c
      var insideCount = 0
      contours.forEachIndexed { j, other ->
        if (i != j && other.closed && pointInPolygon(sample.x, sample.y, other.points)) {
          insideCount++
        }
      }
      c.copy(isHole = (insideCount % 2) == 1)
    }
  }

  private fun pointInPolygon(x: Float, y: Float, pts: List<GlyphPoint>): Boolean {
    var inside = false
    var j = pts.lastIndex
    for (i in pts.indices) {
      val xi = pts[i].x
      val yi = pts[i].y
      val xj = pts[j].x
      val yj = pts[j].y
      val intersects = ((yi > y) != (yj > y)) && (x < (xj - xi) * (y - yi) / ((yj - yi).takeIf { abs(it) > 1e-5f } ?: 1e-5f) + xi)
      if (intersects) inside = !inside
      j = i
    }
    return inside
  }

  private fun tokenize(d: String): List<String> {
    val result = mutableListOf<String>()
    val regex = Regex("""[a-zA-Z]|[-+]?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?""")
    for (match in regex.findAll(d)) {
      result.add(match.value)
      if (result.size > MAX_COMMANDS * 7) break
    }
    return result
  }
}
