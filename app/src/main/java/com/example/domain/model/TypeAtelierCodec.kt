package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lossless atomic JSON codec for M5 Type Atelier projects, component libraries,
 * version history, kerning tables, and portable compiler handoff exports.
 */
object TypeAtelierCodec {

  private const val SCHEMA_VERSION = 1

  fun encodeLibrary(state: TypeAtelierLibraryState): String = JSONObject().apply {
    put("schemaVersion", SCHEMA_VERSION)
    put("activeProjectId", state.activeProjectId ?: "")
    put("projects", JSONArray().apply { state.projects.forEach { put(encodeProjectObject(it)) } })
  }.toString()

  fun decodeLibrary(raw: String): Result<TypeAtelierLibraryState> = runCatching {
    val o = JSONObject(raw)
    val arr = o.optJSONArray("projects") ?: JSONArray()
    val projects = buildList {
      for (i in 0 until arr.length()) {
        arr.optJSONObject(i)?.let { add(decodeProjectObject(it)) }
      }
    }
    TypeAtelierLibraryState(
      schemaVersion = o.optInt("schemaVersion", SCHEMA_VERSION),
      activeProjectId = o.optString("activeProjectId", "").ifBlank { null },
      projects = projects,
    )
  }

  fun encodeProject(p: TypeAtelierProject): String = encodeProjectObject(p).toString(2)

  fun decodeProject(raw: String): Result<TypeAtelierProject> = runCatching {
    decodeProjectObject(JSONObject(raw))
  }

  fun encodeProjectObject(p: TypeAtelierProject): JSONObject = JSONObject().apply {
    put("schemaVersion", SCHEMA_VERSION)
    put("id", p.id)
    put("familyName", p.familyName)
    put("styleName", p.styleName)
    put("mode", p.mode.name)
    put("targetWord", p.targetWord)
    put("versionCounter", p.versionCounter)
    put("author", p.author)
    put("licenseNote", p.licenseNote)
    put("metrics", encodeMetrics(p.metrics))
    put("glyphs", JSONArray().apply { p.glyphs.forEach { put(encodeGlyph(it)) } })
    put("components", JSONArray().apply { p.components.forEach { put(encodeComponent(it)) } })
    put("kerningPairs", JSONArray().apply { p.kerningPairs.forEach { put(encodeKerning(it)) } })
    put("intentionalOverlaps", JSONArray().apply {
      p.intentionalOverlaps.forEach { put(JSONObject().put("pairKey", it.pairKey).put("note", it.note)) }
    })
    put("metamorphosis", encodeMeta(p.metamorphosis))
    put("metamorphosisHistory", JSONArray().apply { p.metamorphosisHistory.forEach { put(encodeMeta(it)) } })
    put("proofStrings", JSONArray().apply { p.proofStrings.forEach { put(it) } })
    put("versions", JSONArray().apply { p.versions.forEach { put(encodeVersion(it)) } })
    put("exports", JSONArray().apply { p.exports.forEach { put(encodeExport(it)) } })
    put("createdAtMs", p.createdAtMs)
    put("updatedAtMs", p.updatedAtMs)
  }

  private fun decodeProjectObject(o: JSONObject): TypeAtelierProject {
    val gArr = o.optJSONArray("glyphs") ?: JSONArray()
    val glyphs = buildList { for (i in 0 until gArr.length()) gArr.optJSONObject(i)?.let { add(decodeGlyph(it)) } }
    val cArr = o.optJSONArray("components") ?: JSONArray()
    val comps = buildList { for (i in 0 until cArr.length()) cArr.optJSONObject(i)?.let { add(decodeComponent(it)) } }
    val kArr = o.optJSONArray("kerningPairs") ?: JSONArray()
    val kerns = buildList { for (i in 0 until kArr.length()) kArr.optJSONObject(i)?.let { add(decodeKerning(it)) } }
    val ioArr = o.optJSONArray("intentionalOverlaps") ?: JSONArray()
    val overlaps = buildList {
      for (i in 0 until ioArr.length()) {
        ioArr.optJSONObject(i)?.let { add(IntentionalOverlapNote(it.optString("pairKey"), it.optString("note"))) }
      }
    }
    val mhArr = o.optJSONArray("metamorphosisHistory") ?: JSONArray()
    val mHist = buildList { for (i in 0 until mhArr.length()) mhArr.optJSONObject(i)?.let { add(decodeMeta(it)) } }
    val psArr = o.optJSONArray("proofStrings") ?: JSONArray()
    val proofs = buildList { for (i in 0 until psArr.length()) psArr.optString(i, "").takeIf { it.isNotBlank() }?.let(::add) }
    val vArr = o.optJSONArray("versions") ?: JSONArray()
    val versions = buildList { for (i in 0 until vArr.length()) vArr.optJSONObject(i)?.let { add(decodeVersion(it)) } }
    val eArr = o.optJSONArray("exports") ?: JSONArray()
    val exports = buildList { for (i in 0 until eArr.length()) eArr.optJSONObject(i)?.let { add(decodeExport(it)) } }

    return TypeAtelierProject(
      id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
      familyName = o.optString("familyName", "Armed Elegance Study"),
      styleName = o.optString("styleName", "Regular"),
      mode = runCatching { TypeProjectMode.valueOf(o.optString("mode")) }.getOrDefault(TypeProjectMode.TITLE_CUT),
      targetWord = o.optString("targetWord", "CALLILATHE"),
      versionCounter = o.optInt("versionCounter", 1),
      author = o.optString("author", "Cristofleur"),
      licenseNote = o.optString("licenseNote", "Original artwork"),
      metrics = o.optJSONObject("metrics")?.let(::decodeMetrics) ?: FontMetricsSpec(),
      glyphs = glyphs,
      components = comps,
      kerningPairs = kerns,
      intentionalOverlaps = overlaps,
      metamorphosis = o.optJSONObject("metamorphosis")?.let(::decodeMeta) ?: MetamorphosisSpec(),
      metamorphosisHistory = mHist,
      proofStrings = if (proofs.isEmpty()) listOf("CALLILATHE", "LILAC", "THE CALL") else proofs,
      versions = versions,
      exports = exports,
      createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
      updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
    )
  }

  private fun encodeMetrics(m: FontMetricsSpec) = JSONObject()
    .put("unitsPerEm", m.unitsPerEm)
    .put("ascender", m.ascender)
    .put("descender", m.descender)
    .put("capHeight", m.capHeight)
    .put("xHeight", m.xHeight)
    .put("overshoot", m.overshoot)
    .put("lineGap", m.lineGap)
    .put("defaultAdvanceWidth", m.defaultAdvanceWidth)
    .put("defaultLsb", m.defaultLsb)
    .put("defaultRsb", m.defaultRsb)

  private fun decodeMetrics(o: JSONObject) = FontMetricsSpec(
    unitsPerEm = o.optInt("unitsPerEm", 1000).coerceIn(256, 4096),
    ascender = o.optInt("ascender", 800),
    descender = o.optInt("descender", -200),
    capHeight = o.optInt("capHeight", 720),
    xHeight = o.optInt("xHeight", 500),
    overshoot = o.optInt("overshoot", 18),
    lineGap = o.optInt("lineGap", 120),
    defaultAdvanceWidth = o.optInt("defaultAdvanceWidth", 620),
    defaultLsb = o.optInt("defaultLsb", 40),
    defaultRsb = o.optInt("defaultRsb", 40),
  )

  private fun encodePoint(pt: GlyphPoint) = JSONObject().apply {
    put("id", pt.id)
    put("x", pt.x.toDouble())
    put("y", pt.y.toDouble())
    if (pt.cx1 != null) put("cx1", pt.cx1.toDouble())
    if (pt.cy1 != null) put("cy1", pt.cy1.toDouble())
    if (pt.cx2 != null) put("cx2", pt.cx2.toDouble())
    if (pt.cy2 != null) put("cy2", pt.cy2.toDouble())
    put("isSmooth", pt.isSmooth)
  }

  private fun decodePoint(o: JSONObject) = GlyphPoint(
    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
    x = o.optDouble("x", 0.0).toFloat(),
    y = o.optDouble("y", 0.0).toFloat(),
    cx1 = if (o.has("cx1")) o.optDouble("cx1").toFloat() else null,
    cy1 = if (o.has("cy1")) o.optDouble("cy1").toFloat() else null,
    cx2 = if (o.has("cx2")) o.optDouble("cx2").toFloat() else null,
    cy2 = if (o.has("cy2")) o.optDouble("cy2").toFloat() else null,
    isSmooth = o.optBoolean("isSmooth", false),
  )

  private fun encodeContour(c: GlyphContour) = JSONObject().apply {
    put("id", c.id)
    put("closed", c.closed)
    put("isHole", c.isHole)
    put("points", JSONArray().apply { c.points.forEach { put(encodePoint(it)) } })
  }

  private fun decodeContour(o: JSONObject): GlyphContour {
    val pArr = o.optJSONArray("points") ?: JSONArray()
    val pts = buildList { for (i in 0 until pArr.length()) pArr.optJSONObject(i)?.let { add(decodePoint(it)) } }
    return GlyphContour(
      id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
      points = pts,
      closed = o.optBoolean("closed", true),
      isHole = o.optBoolean("isHole", false),
    )
  }

  private fun encodeComponent(c: GlyphComponent) = JSONObject().apply {
    put("id", c.id)
    put("name", c.name)
    put("category", c.category.name)
    put("tags", JSONArray().apply { c.tags.forEach { put(it) } })
    put("contours", JSONArray().apply { c.contours.forEach { put(encodeContour(it)) } })
  }

  private fun decodeComponent(o: JSONObject): GlyphComponent {
    val tArr = o.optJSONArray("tags") ?: JSONArray()
    val tags = buildList { for (i in 0 until tArr.length()) tArr.optString(i, "").takeIf { it.isNotBlank() }?.let(::add) }
    val cArr = o.optJSONArray("contours") ?: JSONArray()
    val contours = buildList { for (i in 0 until cArr.length()) cArr.optJSONObject(i)?.let { add(decodeContour(it)) } }
    return GlyphComponent(
      id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
      name = o.optString("name", "Component"),
      category = runCatching { ComponentCategory.valueOf(o.optString("category")) }.getOrDefault(ComponentCategory.STEM),
      tags = tags,
      contours = contours,
    )
  }

  private fun encodeInstance(ci: ComponentInstance) = JSONObject().apply {
    put("instanceId", ci.instanceId)
    put("componentId", ci.componentId)
    put("offsetX", ci.offsetX.toDouble())
    put("offsetY", ci.offsetY.toDouble())
    put("scaleX", ci.scaleX.toDouble())
    put("scaleY", ci.scaleY.toDouble())
    put("rotationDeg", ci.rotationDeg.toDouble())
    put("flipX", ci.flipX)
    put("flipY", ci.flipY)
    put("detachedFromLink", ci.detachedFromLink)
    put("detachedContours", JSONArray().apply { ci.detachedContours.forEach { put(encodeContour(it)) } })
  }

  private fun decodeInstance(o: JSONObject): ComponentInstance {
    val dArr = o.optJSONArray("detachedContours") ?: JSONArray()
    val dContours = buildList { for (i in 0 until dArr.length()) dArr.optJSONObject(i)?.let { add(decodeContour(it)) } }
    return ComponentInstance(
      instanceId = o.optString("instanceId").ifBlank { java.util.UUID.randomUUID().toString() },
      componentId = o.optString("componentId"),
      offsetX = o.optDouble("offsetX", 0.0).toFloat(),
      offsetY = o.optDouble("offsetY", 0.0).toFloat(),
      scaleX = o.optDouble("scaleX", 1.0).toFloat(),
      scaleY = o.optDouble("scaleY", 1.0).toFloat(),
      rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
      flipX = o.optBoolean("flipX", false),
      flipY = o.optBoolean("flipY", false),
      detachedFromLink = o.optBoolean("detachedFromLink", false),
      detachedContours = dContours,
    )
  }

  private fun encodeGlyph(g: GlyphRecord) = JSONObject().apply {
    put("key", g.key)
    put("codePoint", g.codePoint)
    put("glyphName", g.glyphName)
    put("isAlternate", g.isAlternate)
    if (g.alternateTag != null) put("alternateTag", g.alternateTag)
    put("advanceWidth", g.advanceWidth)
    put("lsb", g.lsb)
    put("rsb", g.rsb)
    put("contours", JSONArray().apply { g.contours.forEach { put(encodeContour(it)) } })
    put("components", JSONArray().apply { g.components.forEach { put(encodeInstance(it)) } })
    put("licenseStatus", g.licenseStatus.name)
    put("referenceOnlyNote", g.referenceOnlyNote)
    put("notes", g.notes)
  }

  private fun decodeGlyph(o: JSONObject): GlyphRecord {
    val cArr = o.optJSONArray("contours") ?: JSONArray()
    val contours = buildList { for (i in 0 until cArr.length()) cArr.optJSONObject(i)?.let { add(decodeContour(it)) } }
    val iArr = o.optJSONArray("components") ?: JSONArray()
    val instances = buildList { for (i in 0 until iArr.length()) iArr.optJSONObject(i)?.let { add(decodeInstance(it)) } }
    return GlyphRecord(
      key = o.optString("key", "U+0020"),
      codePoint = o.optInt("codePoint", 32),
      glyphName = o.optString("glyphName", "space"),
      isAlternate = o.optBoolean("isAlternate", false),
      alternateTag = o.optString("alternateTag", "").ifBlank { null },
      advanceWidth = o.optInt("advanceWidth", 620),
      lsb = o.optInt("lsb", 40),
      rsb = o.optInt("rsb", 40),
      contours = contours,
      components = instances,
      licenseStatus = runCatching { GlyphLicenseStatus.valueOf(o.optString("licenseStatus")) }.getOrDefault(GlyphLicenseStatus.ORIGINAL_AUTHORED),
      referenceOnlyNote = o.optString("referenceOnlyNote", ""),
      notes = o.optString("notes", ""),
    )
  }

  private fun encodeKerning(k: KerningPair) = JSONObject()
    .put("leftKey", k.leftKey)
    .put("rightKey", k.rightKey)
    .put("kernUnits", k.kernUnits)

  private fun decodeKerning(o: JSONObject) = KerningPair(
    leftKey = o.optString("leftKey"),
    rightKey = o.optString("rightKey"),
    kernUnits = o.optInt("kernUnits", 0),
  )

  private fun encodeMeta(m: MetamorphosisSpec) = JSONObject()
    .put("id", m.id)
    .put("label", m.label)
    .put("widthScale", m.widthScale.toDouble())
    .put("slantDeg", m.slantDeg.toDouble())
    .put("weightDelta", m.weightDelta.toDouble())
    .put("contrastRatio", m.contrastRatio.toDouble())
    .put("ornamentScale", m.ornamentScale.toDouble())
    .put("accepted", m.accepted)

  private fun decodeMeta(o: JSONObject) = MetamorphosisSpec(
    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
    label = o.optString("label", "Neutral"),
    widthScale = o.optDouble("widthScale", 1.0).toFloat(),
    slantDeg = o.optDouble("slantDeg", 0.0).toFloat(),
    weightDelta = o.optDouble("weightDelta", 0.0).toFloat(),
    contrastRatio = o.optDouble("contrastRatio", 1.0).toFloat(),
    ornamentScale = o.optDouble("ornamentScale", 1.0).toFloat(),
    accepted = o.optBoolean("accepted", false),
  )

  private fun encodeVersion(v: TypeProjectVersion) = JSONObject().apply {
    put("id", v.id)
    put("versionNumber", v.versionNumber)
    put("label", v.label)
    put("timestampMs", v.timestampMs)
    put("metrics", encodeMetrics(v.metrics))
    put("glyphs", JSONArray().apply { v.glyphs.forEach { put(encodeGlyph(it)) } })
    put("components", JSONArray().apply { v.components.forEach { put(encodeComponent(it)) } })
    put("kerningPairs", JSONArray().apply { v.kerningPairs.forEach { put(encodeKerning(it)) } })
    put("metamorphosis", encodeMeta(v.metamorphosis))
  }

  private fun decodeVersion(o: JSONObject): TypeProjectVersion {
    val gArr = o.optJSONArray("glyphs") ?: JSONArray()
    val glyphs = buildList { for (i in 0 until gArr.length()) gArr.optJSONObject(i)?.let { add(decodeGlyph(it)) } }
    val cArr = o.optJSONArray("components") ?: JSONArray()
    val comps = buildList { for (i in 0 until cArr.length()) cArr.optJSONObject(i)?.let { add(decodeComponent(it)) } }
    val kArr = o.optJSONArray("kerningPairs") ?: JSONArray()
    val kerns = buildList { for (i in 0 until kArr.length()) kArr.optJSONObject(i)?.let { add(decodeKerning(it)) } }
    return TypeProjectVersion(
      id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
      versionNumber = o.optInt("versionNumber", 1),
      label = o.optString("label", "Snapshot"),
      timestampMs = o.optLong("timestampMs", System.currentTimeMillis()),
      metrics = o.optJSONObject("metrics")?.let(::decodeMetrics) ?: FontMetricsSpec(),
      glyphs = glyphs,
      components = comps,
      kerningPairs = kerns,
      metamorphosis = o.optJSONObject("metamorphosis")?.let(::decodeMeta) ?: MetamorphosisSpec(),
    )
  }

  private fun encodeExport(e: CompiledFontExportRecord) = JSONObject()
    .put("id", e.id)
    .put("familyName", e.familyName)
    .put("styleName", e.styleName)
    .put("versionTag", e.versionTag)
    .put("sha256", e.sha256)
    .put("byteSize", e.byteSize)
    .put("glyphCount", e.glyphCount)
    .put("independentVerifyPassed", e.independentVerifyPassed)
    .put("independentVerifyNote", e.independentVerifyNote)
    .put("exportedAtMs", e.exportedAtMs)

  private fun decodeExport(o: JSONObject) = CompiledFontExportRecord(
    id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
    familyName = o.optString("familyName", ""),
    styleName = o.optString("styleName", "Regular"),
    versionTag = o.optString("versionTag", "1.0"),
    sha256 = o.optString("sha256", ""),
    byteSize = o.optInt("byteSize", 0),
    glyphCount = o.optInt("glyphCount", 0),
    independentVerifyPassed = o.optBoolean("independentVerifyPassed", false),
    independentVerifyNote = o.optString("independentVerifyNote", ""),
    exportedAtMs = o.optLong("exportedAtMs", System.currentTimeMillis()),
  )
}
