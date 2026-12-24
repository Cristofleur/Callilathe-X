package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lossless JSON codec for FP01 Geometry Foundry, FP02 Phantom Shadow Atelier,
 * and FP03 Universal Color Lab state. Stored inside existing `extraFieldsJson`
 * under keys `fp01_geometry` and `fp02_shadows` so Room schema v4 stays untouched.
 */
object FormPhantomCodec {

  const val KEY_GEOMETRY = "fp01_geometry"
  const val KEY_SHADOWS = "fp02_shadows"

  // ── Layer extraFields helpers ──────────────────────────────────────────────

  fun readGeometry(layer: LayerItem): FormGeometrySpec {
    val raw = layer.extraFieldsJson ?: return FormGeometrySpec()
    val o = runCatching { JSONObject(raw) }.getOrNull() ?: return FormGeometrySpec()
    return o.optJSONObject(KEY_GEOMETRY)?.let(::decodeGeometry) ?: FormGeometrySpec()
  }

  fun writeGeometry(layer: LayerItem, spec: FormGeometrySpec): LayerItem {
    val raw = layer.extraFieldsJson
    val o = if (raw.isNullOrBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
    if (spec.isDefault) o.remove(KEY_GEOMETRY) else o.put(KEY_GEOMETRY, encodeGeometry(spec))
    val json = o.toString()
    return when (layer) {
      is ImageLayer -> layer.copy(extraFieldsJson = json)
      is TextLayer -> layer.copy(extraFieldsJson = json)
      is ShapeLayer -> layer.copy(extraFieldsJson = json)
    }
  }

  fun readShadows(layer: LayerItem): List<PhantomShadowSpec> {
    val raw = layer.extraFieldsJson ?: return emptyList()
    val o = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
    val arr = o.optJSONArray(KEY_SHADOWS) ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
      arr.optJSONObject(i)?.let(::decodeShadow)
    }
  }

  fun writeShadows(layer: LayerItem, shadows: List<PhantomShadowSpec>): LayerItem {
    val raw = layer.extraFieldsJson
    val o = if (raw.isNullOrBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
    if (shadows.isEmpty()) {
      o.remove(KEY_SHADOWS)
    } else {
      o.put(KEY_SHADOWS, JSONArray().apply { shadows.forEach { put(encodeShadow(it)) } })
    }
    val json = o.toString()
    return when (layer) {
      is ImageLayer -> layer.copy(extraFieldsJson = json)
      is TextLayer -> layer.copy(extraFieldsJson = json)
      is ShapeLayer -> layer.copy(extraFieldsJson = json)
    }
  }

  // ── Geometry encoding ──────────────────────────────────────────────────────

  fun encodeGeometry(g: FormGeometrySpec): JSONObject =
    JSONObject().apply {
      put("presetId", g.presetId ?: JSONObject.NULL)
      put("originalPresetId", g.originalPresetId ?: JSONObject.NULL)
      put("isConvertedToVector", g.isConvertedToVector)
      put("polygonSides", g.polygonSides)
      put("starInnerRatio", g.starInnerRatio.toDouble())
      put("cornerRadius", g.cornerRadius.toDouble())
      put("chamferAmount", g.chamferAmount.toDouble())
      put("skewXDeg", g.skewXDeg.toDouble())
      put("skewYDeg", g.skewYDeg.toDouble())
      put("perspectiveX", g.perspectiveX.toDouble())
      put("perspectiveY", g.perspectiveY.toDouble())
      put("warpMode", g.warpMode.name)
      put("warpStrength", g.warpStrength.toDouble())
      put("contourOffsetPx", g.contourOffsetPx.toDouble())
      put("strokeDashPx", g.strokeDashPx.toDouble())
      put("strokeGapPx", g.strokeGapPx.toDouble())
      put("strokeCapRound", g.strokeCapRound)
      put("strokeJoinRound", g.strokeJoinRound)
      put("vectorContours", JSONArray().apply { g.vectorContours.forEach { put(encodeContour(it)) } })
    }

  fun decodeGeometry(o: JSONObject): FormGeometrySpec {
    val arr = o.optJSONArray("vectorContours")
    val contours =
      if (arr != null) {
        (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::decodeContour) }
      } else emptyList()
    return FormGeometrySpec(
      presetId = if (o.isNull("presetId")) null else o.optString("presetId").ifBlank { null },
      originalPresetId = if (o.isNull("originalPresetId")) null else o.optString("originalPresetId").ifBlank { null },
      isConvertedToVector = o.optBoolean("isConvertedToVector", false),
      polygonSides = o.optInt("polygonSides", 6).coerceIn(3, 32),
      starInnerRatio = o.optDouble("starInnerRatio", 0.45).toFloat().coerceIn(0.1f, 0.95f),
      cornerRadius = o.optDouble("cornerRadius", 0.0).toFloat().coerceIn(0f, 0.5f),
      chamferAmount = o.optDouble("chamferAmount", 0.0).toFloat().coerceIn(0f, 0.45f),
      skewXDeg = o.optDouble("skewXDeg", 0.0).toFloat().coerceIn(-60f, 60f),
      skewYDeg = o.optDouble("skewYDeg", 0.0).toFloat().coerceIn(-60f, 60f),
      perspectiveX = o.optDouble("perspectiveX", 0.0).toFloat().coerceIn(-0.45f, 0.45f),
      perspectiveY = o.optDouble("perspectiveY", 0.0).toFloat().coerceIn(-0.45f, 0.45f),
      warpMode = runCatching { FormWarpMode.valueOf(o.optString("warpMode", "NONE")) }.getOrDefault(FormWarpMode.NONE),
      warpStrength = o.optDouble("warpStrength", 0.0).toFloat().coerceIn(-1f, 1f),
      contourOffsetPx = o.optDouble("contourOffsetPx", 0.0).toFloat().coerceIn(-80f, 120f),
      strokeDashPx = o.optDouble("strokeDashPx", 0.0).toFloat().coerceIn(0f, 200f),
      strokeGapPx = o.optDouble("strokeGapPx", 0.0).toFloat().coerceIn(0f, 200f),
      strokeCapRound = o.optBoolean("strokeCapRound", false),
      strokeJoinRound = o.optBoolean("strokeJoinRound", false),
      vectorContours = contours,
    )
  }

  private fun encodeContour(c: GlyphContour): JSONObject =
    JSONObject().apply {
      put("id", c.id)
      put("closed", c.closed)
      put("isHole", c.isHole)
      put("points", JSONArray().apply {
        c.points.forEach { p ->
          put(JSONObject().apply {
            put("id", p.id)
            put("x", p.x.toDouble())
            put("y", p.y.toDouble())
            p.cx1?.let { put("cx1", it.toDouble()) }
            p.cy1?.let { put("cy1", it.toDouble()) }
            p.cx2?.let { put("cx2", it.toDouble()) }
            p.cy2?.let { put("cy2", it.toDouble()) }
            put("isSmooth", p.isSmooth)
          })
        }
      })
    }

  private fun decodeContour(o: JSONObject): GlyphContour {
    val arr = o.optJSONArray("points")
    val pts =
      if (arr != null) {
        (0 until arr.length()).mapNotNull { i ->
          val p = arr.optJSONObject(i) ?: return@mapNotNull null
          GlyphPoint(
            id = p.optString("id", "pt_$i"),
            x = p.optDouble("x", 0.0).toFloat(),
            y = p.optDouble("y", 0.0).toFloat(),
            cx1 = if (p.has("cx1")) p.optDouble("cx1").toFloat() else null,
            cy1 = if (p.has("cy1")) p.optDouble("cy1").toFloat() else null,
            cx2 = if (p.has("cx2")) p.optDouble("cx2").toFloat() else null,
            cy2 = if (p.has("cy2")) p.optDouble("cy2").toFloat() else null,
            isSmooth = p.optBoolean("isSmooth", false),
          )
        }
      } else emptyList()
    return GlyphContour(
      id = o.optString("id", "ct"),
      points = pts,
      closed = o.optBoolean("closed", true),
      isHole = o.optBoolean("isHole", false),
    )
  }

  // ── Shadow encoding ────────────────────────────────────────────────────────

  fun encodeShadow(s: PhantomShadowSpec): JSONObject =
    JSONObject().apply {
      put("id", s.id)
      put("name", s.name)
      put("type", s.type.name)
      put("enabled", s.enabled)
      put("directionDeg", s.directionDeg.toDouble())
      put("offsetX", s.offsetX.toDouble())
      put("offsetY", s.offsetY.toDouble())
      put("projectionLength", s.projectionLength.toDouble())
      put("scaleX", s.scaleX.toDouble())
      put("scaleY", s.scaleY.toDouble())
      put("skewXDeg", s.skewXDeg.toDouble())
      put("skewYDeg", s.skewYDeg.toDouble())
      put("perspective", s.perspective.toDouble())
      put("blurRadiusPx", s.blurRadiusPx.toDouble())
      put("spreadPx", s.spreadPx.toDouble())
      put("colorArgb", s.colorArgb)
      put("opacity", s.opacity.toDouble())
      put("linkToSharedLight", s.linkToSharedLight)
      put("detachedAsLayerId", s.detachedAsLayerId ?: JSONObject.NULL)
    }

  fun decodeShadow(o: JSONObject): PhantomShadowSpec =
    PhantomShadowSpec(
      id = o.optString("id", "sh"),
      name = o.optString("name", "Phantom Shadow"),
      type = runCatching { PhantomShadowType.valueOf(o.optString("type", "DROP")) }.getOrDefault(PhantomShadowType.DROP),
      enabled = o.optBoolean("enabled", true),
      directionDeg = o.optDouble("directionDeg", 135.0).toFloat(),
      offsetX = o.optDouble("offsetX", 18.0).toFloat(),
      offsetY = o.optDouble("offsetY", 24.0).toFloat(),
      projectionLength = o.optDouble("projectionLength", 96.0).toFloat().coerceIn(0f, 600f),
      scaleX = o.optDouble("scaleX", 1.0).toFloat().coerceIn(0.1f, 4f),
      scaleY = o.optDouble("scaleY", 1.0).toFloat().coerceIn(0.1f, 4f),
      skewXDeg = o.optDouble("skewXDeg", 0.0).toFloat().coerceIn(-75f, 75f),
      skewYDeg = o.optDouble("skewYDeg", 0.0).toFloat().coerceIn(-75f, 75f),
      perspective = o.optDouble("perspective", 0.0).toFloat().coerceIn(-0.6f, 0.6f),
      blurRadiusPx = o.optDouble("blurRadiusPx", 18.0).toFloat().coerceIn(0f, 200f),
      spreadPx = o.optDouble("spreadPx", 0.0).toFloat().coerceIn(-60f, 100f),
      colorArgb = o.optInt("colorArgb", 0xFF0A060E.toInt()),
      opacity = o.optDouble("opacity", 0.65).toFloat().coerceIn(0f, 1f),
      linkToSharedLight = o.optBoolean("linkToSharedLight", false),
      detachedAsLayerId = if (o.isNull("detachedAsLayerId")) null else o.optString("detachedAsLayerId").ifBlank { null },
    )

  // ── Form Vault & Universal Color State encoding ───────────────────────────

  fun encodeFormVault(items: List<FormVaultItem>): String =
    JSONArray().apply {
      items.forEach { it ->
        put(JSONObject().apply {
          put("id", it.id)
          put("name", it.name)
          put("category", it.category.name)
          put("tags", JSONArray(it.tags))
          put("geometry", encodeGeometry(it.geometry))
          put("fillArgb", it.fillArgb)
          put("strokeArgb", it.strokeArgb)
          put("strokeWidthPx", it.strokeWidthPx.toDouble())
          put("createdAtMs", it.createdAtMs)
        })
      }
    }.toString()

  fun decodeFormVault(raw: String): List<FormVaultItem> =
    runCatching {
      val arr = JSONArray(raw)
      (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val geo = o.optJSONObject("geometry")?.let(::decodeGeometry) ?: return@mapNotNull null
        val tagsArr = o.optJSONArray("tags")
        val tags = if (tagsArr != null) (0 until tagsArr.length()).mapNotNull { j -> tagsArr.optString(j).takeIf { it.isNotBlank() } } else emptyList()
        FormVaultItem(
          id = o.optString("id", "fv_$i"),
          name = o.optString("name", "Form"),
          category = runCatching { FormCategory.valueOf(o.optString("category", "ARMED_ELEGANCE")) }.getOrDefault(FormCategory.ARMED_ELEGANCE),
          tags = tags,
          geometry = geo,
          fillArgb = o.optInt("fillArgb", 0xFF6B3156.toInt()),
          strokeArgb = o.optInt("strokeArgb", 0xFFE7D7B5.toInt()),
          strokeWidthPx = o.optDouble("strokeWidthPx", 0.0).toFloat(),
          createdAtMs = o.optLong("createdAtMs", 0L),
        )
      }
    }.getOrDefault(emptyList())

  fun encodeColorState(state: UniversalColorState): String =
    JSONObject().apply {
      put("recentColorsArgb", JSONArray(state.recentColorsArgb))
      put("preferredSampleMode", state.preferredSampleMode.name)
      put("preferredSampleSource", state.preferredSampleSource.name)
    }.toString()

  fun decodeColorState(raw: String): UniversalColorState =
    runCatching {
      val o = JSONObject(raw)
      val arr = o.optJSONArray("recentColorsArgb")
      val recents = if (arr != null) (0 until arr.length()).map { arr.optInt(it) } else emptyList()
      UniversalColorState(
        recentColorsArgb = recents.ifEmpty { UniversalColorState().recentColorsArgb },
        preferredSampleMode = runCatching { ColorSampleMode.valueOf(o.optString("preferredSampleMode", "SINGLE_PIXEL")) }.getOrDefault(ColorSampleMode.SINGLE_PIXEL),
        preferredSampleSource = runCatching { ColorSampleSource.valueOf(o.optString("preferredSampleSource", "COMPOSITION")) }.getOrDefault(ColorSampleSource.COMPOSITION),
      )
    }.getOrDefault(UniversalColorState())
}
