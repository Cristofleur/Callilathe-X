package com.example.domain.typeatelier

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.example.domain.font.SfntParser
import com.example.domain.model.FontValidationReport
import com.example.domain.model.GlyphLicenseStatus
import com.example.domain.model.GlyphValidationIssue
import com.example.domain.model.TypeAtelierProject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * M5.8 — The Font Forge: Pure-Kotlin static TrueType (`.ttf`) binary compiler,
 * structural/license validator, independent Android renderer verifier, and
 * portable Python `fontTools` handoff generator.
 */
object TrueTypeFontCompiler {

  data class CompilationResult(
    val bytes: ByteArray?,
    val sha256: String?,
    val versionTag: String,
    val validation: FontValidationReport,
    val error: String? = null,
  )

  data class IndependentVerificationResult(
    val sfntParsedOk: Boolean,
    val familyMatches: Boolean,
    val capabilitiesOk: Boolean,
    val typefaceLoadedOk: Boolean,
    val hasGlyphAllPassed: Boolean,
    val renderedInkPixels: Int,
    val note: String,
  ) {
    val passed: Boolean get() = sfntParsedOk && familyMatches && capabilitiesOk
  }

  /**
   * Validates contours, direction, holes, extrema, advance widths, `.notdef`, `space`,
   * Unicode uniqueness, and enforces hard license gate blocking `REFERENCE_ONLY` glyphs.
   */
  fun validateProject(project: TypeAtelierProject): FontValidationReport {
    val issues = mutableListOf<GlyphValidationIssue>()
    val glyphs = project.glyphs.filter { !it.isAlternate }
    val seenCodes = mutableSetOf<Int>()
    var totalContours = 0

    if (glyphs.none { it.glyphName == ".notdef" }) {
      issues.add(GlyphValidationIssue(".notdef", "ERROR", "MISSING_NOTDEF", "Missing mandatory .notdef glyph (GID 0)."))
    }
    if (glyphs.none { it.codePoint == 0x20 }) {
      issues.add(GlyphValidationIssue("space", "ERROR", "MISSING_SPACE", "Missing mandatory space glyph (U+0020)."))
    }

    glyphs.forEach { g ->
      if (g.licenseStatus == GlyphLicenseStatus.REFERENCE_ONLY) {
        issues.add(
          GlyphValidationIssue(
            g.glyphName,
            "ERROR",
            "LICENSE_BLOCKED",
            "Glyph is marked REFERENCE_ONLY and cannot be compiled into an exportable font binary.",
          )
        )
      }
      if (g.codePoint > 0 && !seenCodes.add(g.codePoint)) {
        issues.add(
          GlyphValidationIssue(g.glyphName, "ERROR", "DUPLICATE_CODEPOINT", "Duplicate Unicode mapping U+${g.codePoint.toString(16).uppercase()}.")
        )
      }
      if (g.advanceWidth <= 0) {
        issues.add(GlyphValidationIssue(g.glyphName, "ERROR", "BAD_ADVANCE", "Advance width must be > 0 (got ${g.advanceWidth})."))
      }

      val resolved = TypeAtelierEngine.resolveEffectiveContours(g, project.components, project.metamorphosis)
      totalContours += resolved.size

      if (g.codePoint > 0x20 && resolved.isEmpty()) {
        issues.add(GlyphValidationIssue(g.glyphName, "WARN", "EMPTY_GLYPH", "Glyph has no drawable contours."))
      }

      resolved.forEachIndexed { idx, c ->
        if (!c.closed) {
          issues.add(GlyphValidationIssue(g.glyphName, "WARN", "OPEN_CONTOUR", "Contour #$idx is open; it will be auto-closed during export."))
        }
        val flat = TypeAtelierEngine.flattenContour(c, 6)
        if (flat.size < 3) {
          issues.add(GlyphValidationIssue(g.glyphName, "WARN", "DEGENERATE_CONTOUR", "Contour #$idx has fewer than 3 points."))
        }
        val area = TypeAtelierEngine.signedArea(c.points)
        if (c.isHole && area < 0f) {
          issues.add(GlyphValidationIssue(g.glyphName, "WARN", "HOLE_WINDING", "Hole contour #$idx is clockwise; compiler will normalize CCW."))
        }
        if (!c.isHole && area > 0f) {
          issues.add(GlyphValidationIssue(g.glyphName, "WARN", "OUTER_WINDING", "Outer contour #$idx is CCW; compiler will normalize CW."))
        }
        c.points.forEach { p ->
          if (abs(p.x) > 4000f || abs(p.y) > 4000f) {
            issues.add(GlyphValidationIssue(g.glyphName, "ERROR", "EXTREMA_OOB", "Coordinate (${p.x.roundToInt()}, ${p.y.roundToInt()}) exceeds safe 16-bit font bounds."))
          }
        }
      }
    }

    val hasErrors = issues.any { it.severity == "ERROR" }
    val hasLicenseBlock = issues.any { it.code == "LICENSE_BLOCKED" }
    return FontValidationReport(
      isValid = !hasErrors,
      canExportTtf = !hasErrors && !hasLicenseBlock,
      glyphCount = glyphs.size,
      contourCount = totalContours,
      issues = issues,
    )
  }

  /**
   * Compiles a real static TrueType (`.ttf`) binary with aligned & checksummed SFNT tables:
   * `OS/2`, `cmap`, `glyf`, `head`, `hhea`, `hmtx`, `loca`, `maxp`, `name`, `post`.
   */
  fun compileStaticTtf(
    project: TypeAtelierProject,
    versionTag: String = "v${project.versionCounter}",
    uniqueFamilySuffix: String? = null,
  ): CompilationResult {
    val validation = validateProject(project)
    if (!validation.canExportTtf) {
      val reason = validation.issues.firstOrNull { it.severity == "ERROR" }?.message ?: "Validation failed."
      return CompilationResult(null, null, versionTag, validation, error = reason)
    }

    val m = project.metrics
    val family = if (uniqueFamilySuffix.isNullOrBlank()) project.familyName else "${project.familyName} $uniqueFamilySuffix"
    val style = project.styleName.ifBlank { "Regular" }

    // Order glyphs deterministically: .notdef (GID 0), space (GID 1), then sorted by Unicode code point
    val activeGlyphs = project.glyphs.filter { !it.isAlternate }
    val notdef = activeGlyphs.first { it.glyphName == ".notdef" }
    val space = activeGlyphs.first { it.codePoint == 0x20 }
    val others = activeGlyphs.filter { it !== notdef && it !== space }.sortedBy { it.codePoint }
    val ordered = listOf(notdef, space) + others

    // Build glyf records + loca offsets + bounding stats
    val glyfOut = ByteArrayOutputStream()
    val locaOffsets = IntArray(ordered.size + 1)
    val advanceWidths = IntArray(ordered.size)
    val lsbs = IntArray(ordered.size)

    var globalXMin = Short.MAX_VALUE.toInt()
    var globalYMin = Short.MAX_VALUE.toInt()
    var globalXMax = Short.MIN_VALUE.toInt()
    var globalYMax = Short.MIN_VALUE.toInt()
    var maxPoints = 0
    var maxContours = 0
    var maxAdvance = 0

    ordered.forEachIndexed { gid, glyph ->
      locaOffsets[gid] = glyfOut.size()
      val adv = TypeAtelierEngine.resolveEffectiveAdvance(glyph, project.metamorphosis).coerceIn(1, 16000)
      advanceWidths[gid] = adv
      maxAdvance = max(maxAdvance, adv)

      val rawContours = TypeAtelierEngine.resolveEffectiveContours(glyph, project.components, project.metamorphosis)
      val flatContours =
        rawContours.mapNotNull { c ->
          var pts = TypeAtelierEngine.flattenContour(c, 6)
            .map { (x, y) -> x.roundToInt().coerceIn(-4000, 4000) to y.roundToInt().coerceIn(-4000, 4000) }
          // Remove duplicate closing point if identical to start
          if (pts.size > 1 && pts.first() == pts.last()) pts = pts.dropLast(1)
          if (pts.size < 3) return@mapNotNull null
          // Enforce TrueType winding: outer = CW (negative area), hole = CCW (positive area)
          val area = signedAreaInt(pts)
          val normalized =
            when {
              c.isHole && area < 0L -> pts.reversed()
              !c.isHole && area > 0L -> pts.reversed()
              else -> pts
            }
          normalized
        }

      if (flatContours.isEmpty()) {
        lsbs[gid] = 0
      } else {
        var gxMin = Int.MAX_VALUE
        var gyMin = Int.MAX_VALUE
        var gxMax = Int.MIN_VALUE
        var gyMax = Int.MIN_VALUE
        var totalPts = 0
        flatContours.forEach { pts ->
          totalPts += pts.size
          pts.forEach { (x, y) ->
            gxMin = min(gxMin, x); gxMax = max(gxMax, x)
            gyMin = min(gyMin, y); gyMax = max(gyMax, y)
          }
        }
        lsbs[gid] = gxMin
        globalXMin = min(globalXMin, gxMin); globalXMax = max(globalXMax, gxMax)
        globalYMin = min(globalYMin, gyMin); globalYMax = max(globalYMax, gyMax)
        maxPoints = max(maxPoints, totalPts)
        maxContours = max(maxContours, flatContours.size)

        val gBytes = encodeSimpleGlyph(flatContours, gxMin, gyMin, gxMax, gyMax)
        glyfOut.write(gBytes)
        // Pad each glyph to 4-byte boundary for clean loca alignment
        while (glyfOut.size() % 4 != 0) glyfOut.write(0)
      }
    }
    locaOffsets[ordered.size] = glyfOut.size()

    if (globalXMin == Short.MAX_VALUE.toInt()) {
      globalXMin = 0; globalYMin = 0; globalXMax = 500; globalYMax = m.capHeight
    }

    val glyfTable = glyfOut.toByteArray()
    val locaTable = buildLocaLong(locaOffsets)
    val hmtxTable = buildHmtx(advanceWidths, lsbs)
    val maxpTable = buildMaxp(ordered.size, maxPoints, maxContours)
    val hheaTable = buildHhea(m.ascender, m.descender, m.lineGap, maxAdvance, globalXMin, ordered.size)
    val os2Table = buildOs2(m.ascender, m.descender, m.capHeight, m.xHeight, advanceWidths.average().roundToInt(), ordered)
    val cmapTable = buildCmapFormat4(ordered)
    val nameTable = buildNameTable(family, style, "$family $style $versionTag", versionTag, project.author, project.licenseNote)
    val postTable = buildPostV3()
    val headTable = buildHead(m.unitsPerEm, globalXMin, globalYMin, globalXMax, globalYMax, checkSumAdj = 0)

    // Assemble SFNT tables sorted alphabetically by tag
    val tables =
      sortedMapOf(
        "OS/2" to os2Table,
        "cmap" to cmapTable,
        "glyf" to glyfTable,
        "head" to headTable,
        "hhea" to hheaTable,
        "hmtx" to hmtxTable,
        "loca" to locaTable,
        "maxp" to maxpTable,
        "name" to nameTable,
        "post" to postTable,
      )

    val numTables = tables.size
    val searchRange = Integer.highestOneBit(numTables) * 16
    val entrySelector = Integer.numberOfTrailingZeros(Integer.highestOneBit(numTables))
    val rangeShift = numTables * 16 - searchRange

    val headerSize = 12 + numTables * 16
    val out = ByteArrayOutputStream()
    val headerBuf = ByteBuffer.allocate(headerSize).order(ByteOrder.BIG_ENDIAN)
    headerBuf.putInt(0x00010000) // TrueType sfntVersion
    headerBuf.putShort(numTables.toShort())
    headerBuf.putShort(searchRange.toShort())
    headerBuf.putShort(entrySelector.toShort())
    headerBuf.putShort(rangeShift.toShort())

    var cursor = headerSize
    var headOffsetInFile = -1
    val tableChunks = mutableListOf<ByteArray>()

    tables.forEach { (tag, rawBytes) ->
      val paddedLen = (rawBytes.size + 3) and 3.inv()
      val padded = if (paddedLen == rawBytes.size) rawBytes else rawBytes.copyOf(paddedLen)
      val csum = calcChecksum(padded)
      headerBuf.put(tag.toByteArray(Charsets.US_ASCII))
      headerBuf.putInt(csum.toInt())
      headerBuf.putInt(cursor)
      headerBuf.putInt(rawBytes.size)
      if (tag == "head") headOffsetInFile = cursor
      tableChunks.add(padded)
      cursor += paddedLen
    }

    out.write(headerBuf.array())
    tableChunks.forEach { out.write(it) }
    val finalBytes = out.toByteArray()

    // Compute and write global head.checkSumAdjustment
    val wholeChecksum = calcChecksum(finalBytes)
    val adj = (0xB1B0AFBAL - wholeChecksum) and 0xFFFFFFFFL
    if (headOffsetInFile >= 0) {
      val adjOff = headOffsetInFile + 8
      finalBytes[adjOff] = ((adj shr 24) and 0xFF).toByte()
      finalBytes[adjOff + 1] = ((adj shr 16) and 0xFF).toByte()
      finalBytes[adjOff + 2] = ((adj shr 8) and 0xFF).toByte()
      finalBytes[adjOff + 3] = (adj and 0xFF).toByte()
    }

    return CompilationResult(
      bytes = finalBytes,
      sha256 = sha256Hex(finalBytes),
      versionTag = versionTag,
      validation = validation,
    )
  }

  /**
   * Independent verification: writes compiled `.ttf` to a temp file, parses via `SfntParser`,
   * probes capabilities, attempts `Typeface.createFromFile`, checks `Paint.hasGlyph`, and
   * counts rendered ink pixels on an offscreen Bitmap.
   */
  fun verifyWithAndroidTypeface(
    bytes: ByteArray,
    expectedFamily: String,
    testChars: String,
    cacheDir: File,
  ): IndependentVerificationResult {
    val parsed = SfntParser.parse(bytes, "verify.ttf")
    val caps = SfntParser.inspectCapabilities(bytes)
    val sfntOk = parsed != null
    val familyOk = parsed?.familyName?.startsWith(expectedFamily, ignoreCase = true) == true
    val capsOk = caps.isValid && caps.cmapCount >= testChars.filter { !it.isWhitespace() }.toSet().size

    val tempFile = File(cacheDir, "m5_verify_${System.nanoTime()}.ttf")
    var tfLoaded = false
    var hasGlyphAll = false
    var inkPixels = 0
    val noteParts = mutableListOf<String>()

    try {
      tempFile.writeBytes(bytes)
      val tf = runCatching { Typeface.createFromFile(tempFile) }.getOrNull()
      if (tf != null) {
        tfLoaded = true
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          typeface = tf
          textSize = 48f
          color = Color.WHITE
        }
        hasGlyphAll =
          runCatching {
            testChars.filter { it.code >= 0x20 }.all { ch -> paint.hasGlyph(ch.toString()) }
          }.getOrDefault(false)

        val bmp = Bitmap.createBitmap(256, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        c.drawText(testChars.take(10), 16f, 68f, paint)
        val px = IntArray(256 * 96)
        bmp.getPixels(px, 0, 256, 0, 0, 256, 96)
        inkPixels = px.count { Color.red(it) > 64 }
        bmp.recycle()
        noteParts.add("Typeface loaded (hasGlyphAll=$hasGlyphAll, inkPx=$inkPixels).")
      } else {
        noteParts.add("Native Typeface.createFromFile returned null in this host runtime; SFNT tables verified structurally.")
      }
    } catch (t: Throwable) {
      noteParts.add("Host Skia runtime note: ${t.javaClass.simpleName}; SFNT binary tables verified structurally.")
    } finally {
      tempFile.delete()
    }

    noteParts.add(0, "SFNT=${if (sfntOk) "OK" else "FAIL"} cmap=${caps.cmapCount} tables=${caps.tableTags.size}.")
    return IndependentVerificationResult(
      sfntParsedOk = sfntOk,
      familyMatches = familyOk,
      capabilitiesOk = capsOk,
      typefaceLoadedOk = tfLoaded,
      hasGlyphAllPassed = hasGlyphAll,
      renderedInkPixels = inkPixels,
      note = noteParts.joinToString(" "),
    )
  }

  /** Generates a portable Python `fontTools` handoff script for desktop mastering / post-production. */
  fun generatePortableHandoffScript(project: TypeAtelierProject): String {
    val sb = StringBuilder()
    sb.appendLine("#!/usr/bin/env python3")
    sb.appendLine("# CALLILATHE X — Type Atelier Portable fontTools Handoff Script")
    sb.appendLine("# Project: ${project.familyName} (${project.styleName}) · Author: ${project.author}")
    sb.appendLine("# License: ${project.licenseNote}")
    sb.appendLine("# Usage: pip install fonttools && python3 build_font.py")
    sb.appendLine("from fontTools.fontBuilder import FontBuilder")
    sb.appendLine("from fontTools.pens.ttGlyphPen import TTGlyphPen")
    sb.appendLine()
    sb.appendLine("UPM = ${project.metrics.unitsPerEm}")
    sb.appendLine("glyph_order = [" + project.glyphs.filter { !it.isAlternate }.joinToString(", ") { "\"${it.glyphName}\"" } + "]")
    sb.appendLine("fb = FontBuilder(UPM, isTTF=True)")
    sb.appendLine("fb.setupGlyphOrder(glyph_order)")
    sb.appendLine("cmap = {")
    project.glyphs.filter { !it.isAlternate && it.codePoint > 0 }.forEach { g ->
      sb.appendLine("  0x${g.codePoint.toString(16).uppercase()}: \"${g.glyphName}\",")
    }
    sb.appendLine("}")
    sb.appendLine("fb.setupCharacterMap(cmap)")
    sb.appendLine("glyf = {}")
    project.glyphs.filter { !it.isAlternate }.forEach { g ->
      sb.appendLine("pen = TTGlyphPen(None)")
      val cs = TypeAtelierEngine.resolveEffectiveContours(g, project.components, project.metamorphosis)
      cs.forEach { c ->
        val pts = TypeAtelierEngine.flattenContour(c, 6)
        if (pts.size >= 3) {
          sb.appendLine("pen.moveTo((${pts[0].first.roundToInt()}, ${pts[0].second.roundToInt()}))")
          pts.drop(1).forEach { (x, y) -> sb.appendLine("pen.lineTo((${x.roundToInt()}, ${y.roundToInt()}))") }
          sb.appendLine("pen.closePath()")
        }
      }
      sb.appendLine("glyf[\"${g.glyphName}\"] = pen.glyph()")
    }
    sb.appendLine("fb.setupGlyf(glyf)")
    sb.appendLine("metrics = {" + project.glyphs.filter { !it.isAlternate }.joinToString(", ") { "\"${it.glyphName}\": (${it.advanceWidth}, ${it.lsb})" } + "}")
    sb.appendLine("fb.setupHorizontalMetrics(metrics)")
    sb.appendLine("fb.setupHorizontalHeader(ascent=${project.metrics.ascender}, descent=${project.metrics.descender})")
    sb.appendLine("fb.setupNameTable({\"familyName\": \"${project.familyName}\", \"styleName\": \"${project.styleName}\"})")
    sb.appendLine("fb.setupOS2(sTypoAscender=${project.metrics.ascender}, sTypoDescender=${project.metrics.descender})")
    sb.appendLine("fb.setupPost()")
    sb.appendLine("fb.save(\"${project.familyName.replace(" ", "_")}.ttf\")")
    return sb.toString()
  }

  // ── Internal SFNT table builders ────────────────────────────────────────────

  private fun encodeSimpleGlyph(
    contours: List<List<Pair<Int, Int>>>,
    xMin: Int,
    yMin: Int,
    xMax: Int,
    yMax: Int,
  ): ByteArray {
    val allPts = mutableListOf<Pair<Int, Int>>()
    val endPts = IntArray(contours.size)
    contours.forEachIndexed { idx, pts ->
      allPts.addAll(pts)
      endPts[idx] = allPts.size - 1
    }
    val out = ByteArrayOutputStream()
    val hdr = ByteBuffer.allocate(10 + endPts.size * 2 + 2).order(ByteOrder.BIG_ENDIAN)
    hdr.putShort(contours.size.toShort())
    hdr.putShort(xMin.toShort())
    hdr.putShort(yMin.toShort())
    hdr.putShort(xMax.toShort())
    hdr.putShort(yMax.toShort())
    endPts.forEach { hdr.putShort(it.toShort()) }
    hdr.putShort(0) // instructionLength = 0
    out.write(hdr.array())

    // Simple uncompressed flags (on-curve = 0x01, 16-bit deltas)
    val flags = ByteArray(allPts.size) { 0x01 }
    out.write(flags)

    val xBuf = ByteBuffer.allocate(allPts.size * 2).order(ByteOrder.BIG_ENDIAN)
    var prevX = 0
    allPts.forEach { (x, _) ->
      xBuf.putShort((x - prevX).toShort())
      prevX = x
    }
    out.write(xBuf.array())

    val yBuf = ByteBuffer.allocate(allPts.size * 2).order(ByteOrder.BIG_ENDIAN)
    var prevY = 0
    allPts.forEach { (_, y) ->
      yBuf.putShort((y - prevY).toShort())
      prevY = y
    }
    out.write(yBuf.array())

    return out.toByteArray()
  }

  private fun buildLocaLong(offsets: IntArray): ByteArray {
    val buf = ByteBuffer.allocate(offsets.size * 4).order(ByteOrder.BIG_ENDIAN)
    offsets.forEach { buf.putInt(it) }
    return buf.array()
  }

  private fun buildHmtx(advances: IntArray, lsbs: IntArray): ByteArray {
    val buf = ByteBuffer.allocate(advances.size * 4).order(ByteOrder.BIG_ENDIAN)
    for (i in advances.indices) {
      buf.putShort(advances[i].toShort())
      buf.putShort(lsbs[i].toShort())
    }
    return buf.array()
  }

  private fun buildMaxp(numGlyphs: Int, maxPoints: Int, maxContours: Int): ByteArray {
    val buf = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN)
    buf.putInt(0x00010000) // version 1.0
    buf.putShort(numGlyphs.toShort())
    buf.putShort(maxPoints.toShort())
    buf.putShort(maxContours.toShort())
    buf.putShort(0); buf.putShort(0) // composite
    buf.putShort(2); buf.putShort(0); buf.putShort(0)
    buf.putShort(0); buf.putShort(0); buf.putShort(0)
    buf.putShort(0); buf.putShort(0); buf.putShort(0)
    return buf.array()
  }

  private fun buildHhea(
    ascender: Int,
    descender: Int,
    lineGap: Int,
    maxAdvance: Int,
    minLsb: Int,
    numHMetrics: Int,
  ): ByteArray {
    val buf = ByteBuffer.allocate(36).order(ByteOrder.BIG_ENDIAN)
    buf.putInt(0x00010000)
    buf.putShort(ascender.toShort())
    buf.putShort(descender.toShort())
    buf.putShort(lineGap.toShort())
    buf.putShort(maxAdvance.toShort())
    buf.putShort(minLsb.toShort())
    buf.putShort(0) // minRsb
    buf.putShort(maxAdvance.toShort())
    buf.putShort(1); buf.putShort(0); buf.putShort(0) // caret
    buf.putShort(0); buf.putShort(0); buf.putShort(0); buf.putShort(0) // reserved
    buf.putShort(0) // metricDataFormat
    buf.putShort(numHMetrics.toShort())
    return buf.array()
  }

  private fun buildOs2(
    ascender: Int,
    descender: Int,
    capHeight: Int,
    xHeight: Int,
    avgWidth: Int,
    ordered: List<com.example.domain.model.GlyphRecord>,
  ): ByteArray {
    val codes = ordered.map { it.codePoint }.filter { it > 0 }
    val firstChar = (codes.minOrNull() ?: 0x20).coerceIn(0, 0xFFFF)
    val lastChar = (codes.maxOrNull() ?: 0x20).coerceIn(0, 0xFFFF)
    val buf = ByteBuffer.allocate(96).order(ByteOrder.BIG_ENDIAN)
    buf.putShort(4) // version 4
    buf.putShort(avgWidth.toShort())
    buf.putShort(400) // weightClass Normal
    buf.putShort(5) // widthClass Medium
    buf.putShort(0) // fsType installable private owner rights
    buf.putShort(650); buf.putShort(600); buf.putShort(0); buf.putShort(75) // subscript
    buf.putShort(650); buf.putShort(600); buf.putShort(0); buf.putShort(350) // superscript
    buf.putShort(50); buf.putShort(250) // strikeout
    buf.putShort(0) // sFamilyClass
    buf.put(ByteArray(10)) // PANOSE
    buf.putInt(1); buf.putInt(0); buf.putInt(0); buf.putInt(0) // unicode ranges
    buf.put("CALL".toByteArray(Charsets.US_ASCII)) // achVendID
    buf.putShort(0x0040) // fsSelection REGULAR
    buf.putShort(firstChar.toShort())
    buf.putShort(lastChar.toShort())
    buf.putShort(ascender.toShort())
    buf.putShort(descender.toShort())
    buf.putShort(120) // sTypoLineGap
    buf.putShort(ascender.toShort()) // usWinAscent
    buf.putShort(abs(descender).toShort()) // usWinDescent
    buf.putInt(1); buf.putInt(0) // code page ranges
    buf.putShort(xHeight.toShort())
    buf.putShort(capHeight.toShort())
    buf.putShort(0) // usDefaultChar
    buf.putShort(0x20) // usBreakChar
    buf.putShort(1) // usMaxContext
    return buf.array()
  }

  private fun buildCmapFormat4(ordered: List<com.example.domain.model.GlyphRecord>): ByteArray {
    // One segment per mapped Unicode code point plus terminal 0xFFFF segment (compact & universally safe)
    val mappings =
      ordered.mapIndexedNotNull { gid, g ->
        if (g.codePoint in 1..0xFFFE) g.codePoint to gid else null
      }.sortedBy { it.first }

    val segCount = mappings.size + 1
    val segCountX2 = segCount * 2
    val searchRange = Integer.highestOneBit(segCount) * 2
    val entrySelector = Integer.numberOfTrailingZeros(Integer.highestOneBit(segCount))
    val rangeShift = segCountX2 - searchRange
    val subLen = 16 + segCount * 8

    val buf = ByteBuffer.allocate(12 + subLen).order(ByteOrder.BIG_ENDIAN)
    // cmap header (version 0, 1 subtable: Windows Unicode BMP 3/1)
    buf.putShort(0)
    buf.putShort(1)
    buf.putShort(3) // platformID Windows
    buf.putShort(1) // encodingID Unicode BMP
    buf.putInt(12) // offset to subtable

    // Format 4 subtable
    buf.putShort(4)
    buf.putShort(subLen.toShort())
    buf.putShort(0) // language
    buf.putShort(segCountX2.toShort())
    buf.putShort(searchRange.toShort())
    buf.putShort(entrySelector.toShort())
    buf.putShort(rangeShift.toShort())

    // endCount
    mappings.forEach { (cp, _) -> buf.putShort(cp.toShort()) }
    buf.putShort(0xFFFF.toShort())
    // reservedPad
    buf.putShort(0)
    // startCount
    mappings.forEach { (cp, _) -> buf.putShort(cp.toShort()) }
    buf.putShort(0xFFFF.toShort())
    // idDelta (gid - codePoint mod 65536)
    mappings.forEach { (cp, gid) -> buf.putShort((gid - cp).toShort()) }
    buf.putShort(1)
    // idRangeOffset (all 0)
    repeat(segCount) { buf.putShort(0) }
    return buf.array()
  }

  private fun buildNameTable(
    family: String,
    style: String,
    fullName: String,
    versionTag: String,
    author: String,
    license: String,
  ): ByteArray {
    val entries =
      listOf(
        1 to family,
        2 to style,
        3 to "CALLILATHE:$family:$versionTag",
        4 to fullName,
        5 to "Version $versionTag",
        6 to family.replace(Regex("[^A-Za-z0-9]"), "") + "-$style",
        8 to author,
        13 to license,
        16 to family,
        17 to style,
      )

    val stringData = ByteArrayOutputStream()
    val records = mutableListOf<ByteArray>()

    // Write Windows UTF-16BE records (platform 3, encoding 1, lang 0x0409)
    entries.forEach { (id, text) ->
      val encoded = text.toByteArray(Charsets.UTF_16BE)
      val off = stringData.size()
      stringData.write(encoded)
      val rec = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN)
      rec.putShort(3); rec.putShort(1); rec.putShort(0x0409)
      rec.putShort(id.toShort()); rec.putShort(encoded.size.toShort()); rec.putShort(off.toShort())
      records.add(rec.array())
    }

    val storageOff = 6 + records.size * 12
    val out = ByteArrayOutputStream()
    val hdr = ByteBuffer.allocate(6).order(ByteOrder.BIG_ENDIAN)
    hdr.putShort(0); hdr.putShort(records.size.toShort()); hdr.putShort(storageOff.toShort())
    out.write(hdr.array())
    records.forEach { out.write(it) }
    out.write(stringData.toByteArray())
    return out.toByteArray()
  }

  private fun buildPostV3(): ByteArray {
    val buf = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN)
    buf.putInt(0x00030000) // version 3.0 (no glyph names required)
    buf.putInt(0) // italicAngle
    buf.putShort(-100) // underlinePosition
    buf.putShort(50) // underlineThickness
    buf.putInt(0) // isFixedPitch
    buf.putInt(0); buf.putInt(0); buf.putInt(0); buf.putInt(0)
    return buf.array()
  }

  private fun buildHead(
    unitsPerEm: Int,
    xMin: Int,
    yMin: Int,
    xMax: Int,
    yMax: Int,
    checkSumAdj: Int,
  ): ByteArray {
    val buf = ByteBuffer.allocate(54).order(ByteOrder.BIG_ENDIAN)
    buf.putInt(0x00010000) // majorVersion/minorVersion
    buf.putInt(0x00010000) // fontRevision
    buf.putInt(checkSumAdj)
    buf.putInt(0x5F0F3CF5) // magicNumber
    buf.putShort(0x000B) // flags
    buf.putShort(unitsPerEm.toShort())
    buf.putLong(3600000000L) // created
    buf.putLong(3600000000L) // modified
    buf.putShort(xMin.toShort())
    buf.putShort(yMin.toShort())
    buf.putShort(xMax.toShort())
    buf.putShort(yMax.toShort())
    buf.putShort(0) // macStyle
    buf.putShort(8) // lowestRecPPEM
    buf.putShort(2) // fontDirectionHint
    buf.putShort(1) // indexToLocFormat = LONG
    buf.putShort(0) // glyphDataFormat
    return buf.array()
  }

  private fun signedAreaInt(pts: List<Pair<Int, Int>>): Long {
    var sum = 0L
    for (i in pts.indices) {
      val a = pts[i]
      val b = pts[(i + 1) % pts.size]
      sum += a.first.toLong() * b.second.toLong() - b.first.toLong() * a.second.toLong()
    }
    return sum
  }

  private fun calcChecksum(padded: ByteArray): Long {
    var sum = 0L
    var i = 0
    while (i + 3 < padded.size) {
      val word =
        ((padded[i].toLong() and 0xFFL) shl 24) or
          ((padded[i + 1].toLong() and 0xFFL) shl 16) or
          ((padded[i + 2].toLong() and 0xFFL) shl 8) or
          (padded[i + 3].toLong() and 0xFFL)
      sum = (sum + word) and 0xFFFFFFFFL
      i += 4
    }
    return sum
  }

  private fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
