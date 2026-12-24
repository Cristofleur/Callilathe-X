package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lossless JSON codec for all Phase E02-E10 expansion structures.
 * Stored inside existing extraFieldsJson bags on CompositionDocument and LayerItem so
 * legacy Edition 018 and N0-E01 JSON archives remain 100% forward- and backward-compatible.
 */
object ExpansionCodec {

  const val KEY_MATERIAL_FILL = "e02_materialFill"
  const val KEY_CUSTOM_PATH = "e02_customPath"
  const val KEY_CLIPPING_PARENT = "e02_clippingParentId"
  const val KEY_OUTLINE_ONLY = "e06_outlineOnly"
  const val KEY_VAR_AXES = "e06_varAxes"
  const val KEY_ORNAMENT = "e07_ornament"
  const val KEY_SURFACE = "e07_surface"
  const val KEY_LIGHT_ARCHITECT = "e07_light"
  const val KEY_VARIABLE_FIELD = "e08_varFieldKey"
  const val KEY_LINKED_OBJECT = "e08_linkedObjectId"
  const val KEY_ADJUSTMENT = "e10_adjustment"
  const val KEY_PERSPECTIVE = "e10_perspective"
  const val KEY_GRADIENT_MESH = "e10_gradientMesh"
  const val KEY_HEAL_STROKES = "e10_healStrokes"
  const val KEY_CANVAS_CONFIG = "e04_canvasConfig"
  const val KEY_REALITY_BRANCHES = "e07_realityBranches"
  const val KEY_MATERIAL_BINDING = "m4_materialBinding"
  const val KEY_SHARED_LIGHT = "m4_sharedLight"

  private fun parseExtras(json: String?): JSONObject =
    if (json.isNullOrBlank()) JSONObject() else runCatching { JSONObject(json) }.getOrElse { JSONObject() }

  fun readLayerMeta(layer: LayerItem): LayerExpansionMeta {
    val o = parseExtras(layer.extraFieldsJson)
    return LayerExpansionMeta(
      materialFill = o.optJSONObject(KEY_MATERIAL_FILL)?.let(::decodeMaterialFill) ?: MaterialFillSpec(),
      customPath = o.optJSONArray(KEY_CUSTOM_PATH)?.let(::decodeCustomPath) ?: emptyList(),
      clippingParentId = o.optString(KEY_CLIPPING_PARENT, "").ifBlank { null },
      outlineOnly = o.optBoolean(KEY_OUTLINE_ONLY, false),
      variableAxes = o.optJSONObject(KEY_VAR_AXES)?.let(::decodeVariableAxes) ?: VariableFontAxes(),
      ornament = o.optJSONObject(KEY_ORNAMENT)?.let(::decodeOrnament),
      surface = o.optJSONObject(KEY_SURFACE)?.let(::decodeSurface) ?: SurfaceSimulatorState(),
      variableFieldKey = o.optString(KEY_VARIABLE_FIELD, "").ifBlank { null },
      linkedObjectId = o.optString(KEY_LINKED_OBJECT, "").ifBlank { null },
      adjustment = o.optJSONObject(KEY_ADJUSTMENT)?.let(::decodeAdjustment),
      perspective = o.optJSONObject(KEY_PERSPECTIVE)?.let(::decodePerspective) ?: PerspectiveWarpState(),
      gradientMesh = o.optJSONObject(KEY_GRADIENT_MESH)?.let(::decodeGradientMesh) ?: GradientMeshSpec(),
      healStrokes = o.optJSONArray(KEY_HEAL_STROKES)?.let(::decodeHealStrokes) ?: emptyList(),
      materialBinding = o.optJSONObject(KEY_MATERIAL_BINDING)?.let(MaterialFoundryCodec::decodeFillBinding) ?: MaterialFillBinding(),
    )
  }

  fun writeLayerMeta(layer: LayerItem, transform: (LayerExpansionMeta) -> LayerExpansionMeta): String {
    val o = parseExtras(layer.extraFieldsJson)
    val next = transform(readLayerMeta(layer))
    if (next.materialFill.enabled || next.materialFill.assetSha256 != null) {
      o.put(KEY_MATERIAL_FILL, encodeMaterialFill(next.materialFill))
    } else o.remove(KEY_MATERIAL_FILL)
    if (next.customPath.isNotEmpty()) o.put(KEY_CUSTOM_PATH, encodeCustomPath(next.customPath)) else o.remove(KEY_CUSTOM_PATH)
    if (next.clippingParentId != null) o.put(KEY_CLIPPING_PARENT, next.clippingParentId) else o.remove(KEY_CLIPPING_PARENT)
    if (next.outlineOnly) o.put(KEY_OUTLINE_ONLY, true) else o.remove(KEY_OUTLINE_ONLY)
    if (!next.variableAxes.isDefault) o.put(KEY_VAR_AXES, encodeVariableAxes(next.variableAxes)) else o.remove(KEY_VAR_AXES)
    if (next.ornament != null && next.ornament.enabled) o.put(KEY_ORNAMENT, encodeOrnament(next.ornament)) else o.remove(KEY_ORNAMENT)
    if (next.surface.enabled && next.surface.finish != SurfaceFinishKind.NONE) o.put(KEY_SURFACE, encodeSurface(next.surface)) else o.remove(KEY_SURFACE)
    if (next.variableFieldKey != null) o.put(KEY_VARIABLE_FIELD, next.variableFieldKey) else o.remove(KEY_VARIABLE_FIELD)
    if (next.linkedObjectId != null) o.put(KEY_LINKED_OBJECT, next.linkedObjectId) else o.remove(KEY_LINKED_OBJECT)
    if (next.adjustment != null) o.put(KEY_ADJUSTMENT, encodeAdjustment(next.adjustment)) else o.remove(KEY_ADJUSTMENT)
    if (!next.perspective.isIdentity) o.put(KEY_PERSPECTIVE, encodePerspective(next.perspective)) else o.remove(KEY_PERSPECTIVE)
    if (next.gradientMesh.enabled) o.put(KEY_GRADIENT_MESH, encodeGradientMesh(next.gradientMesh)) else o.remove(KEY_GRADIENT_MESH)
    if (next.healStrokes.isNotEmpty()) o.put(KEY_HEAL_STROKES, encodeHealStrokes(next.healStrokes)) else o.remove(KEY_HEAL_STROKES)
    if (!next.materialBinding.isDefault) o.put(KEY_MATERIAL_BINDING, MaterialFoundryCodec.encodeFillBinding(next.materialBinding)) else o.remove(KEY_MATERIAL_BINDING)
    return o.toString()
  }

  fun withLayerMeta(layer: LayerItem, transform: (LayerExpansionMeta) -> LayerExpansionMeta): LayerItem {
    val json = writeLayerMeta(layer, transform)
    return when (layer) {
      is ImageLayer -> layer.copy(extraFieldsJson = json)
      is TextLayer -> layer.copy(extraFieldsJson = json)
      is ShapeLayer -> layer.copy(extraFieldsJson = json)
    }
  }

  fun readDocMeta(doc: CompositionDocument): DocumentExpansionMeta {
    val o = parseExtras(doc.extraFieldsJson)
    return DocumentExpansionMeta(
      canvasConfig = o.optJSONObject(KEY_CANVAS_CONFIG)?.let(::decodeCanvasConfig) ?: CanvasBoundsConfig(),
      lightArchitect = o.optJSONObject(KEY_LIGHT_ARCHITECT)?.let(::decodeLightArchitect) ?: LightArchitectState(),
      ornament = o.optJSONObject(KEY_ORNAMENT)?.let(::decodeOrnament) ?: OrnamentSpec(),
      surface = o.optJSONObject(KEY_SURFACE)?.let(::decodeSurface) ?: SurfaceSimulatorState(),
      realityBranches = o.optJSONArray(KEY_REALITY_BRANCHES)?.let(::decodeRealityBranches) ?: emptyList(),
      sharedLight = o.optJSONObject(KEY_SHARED_LIGHT)?.let(MaterialFoundryCodec::decodeLightRig),
    )
  }

  fun withDocMeta(doc: CompositionDocument, transform: (DocumentExpansionMeta) -> DocumentExpansionMeta): CompositionDocument {
    val o = parseExtras(doc.extraFieldsJson)
    val next = transform(readDocMeta(doc))
    if (!next.canvasConfig.isDefault) o.put(KEY_CANVAS_CONFIG, encodeCanvasConfig(next.canvasConfig)) else o.remove(KEY_CANVAS_CONFIG)
    if (next.lightArchitect.enabled) o.put(KEY_LIGHT_ARCHITECT, encodeLightArchitect(next.lightArchitect)) else o.remove(KEY_LIGHT_ARCHITECT)
    if (next.ornament.enabled) o.put(KEY_ORNAMENT, encodeOrnament(next.ornament)) else o.remove(KEY_ORNAMENT)
    if (next.surface.enabled && next.surface.finish != SurfaceFinishKind.NONE) o.put(KEY_SURFACE, encodeSurface(next.surface)) else o.remove(KEY_SURFACE)
    if (next.realityBranches.isNotEmpty()) o.put(KEY_REALITY_BRANCHES, encodeRealityBranches(next.realityBranches)) else o.remove(KEY_REALITY_BRANCHES)
    if (next.sharedLight != null) o.put(KEY_SHARED_LIGHT, MaterialFoundryCodec.encodeLightRig(next.sharedLight)) else o.remove(KEY_SHARED_LIGHT)
    return doc.copy(extraFieldsJson = o.toString())
  }

  // ── Encoders / Decoders ──

  fun encodeMaterialFill(m: MaterialFillSpec): JSONObject =
    JSONObject()
      .put("enabled", m.enabled)
      .put("assetSha256", m.assetSha256 ?: JSONObject.NULL)
      .put("scale", m.scale.toDouble())
      .put("offsetX", m.offsetX.toDouble())
      .put("offsetY", m.offsetY.toDouble())
      .put("rotationDeg", m.rotationDeg.toDouble())
      .put("repeatX", m.repeatX)
      .put("repeatY", m.repeatY)
      .put("mirrorX", m.mirrorX)
      .put("mirrorY", m.mirrorY)
      .put("tintArgb", m.tintArgb)
      .put("tintAmount", m.tintAmount.toDouble())
      .put("opacity", m.opacity.toDouble())
      .put("blendMode", m.blendMode.name)

  fun decodeMaterialFill(o: JSONObject): MaterialFillSpec =
    MaterialFillSpec(
      enabled = o.optBoolean("enabled", false),
      assetSha256 = if (o.isNull("assetSha256")) null else o.optString("assetSha256").ifBlank { null },
      scale = o.optDouble("scale", 1.0).toFloat().coerceIn(0.1f, 8f),
      offsetX = o.optDouble("offsetX", 0.0).toFloat(),
      offsetY = o.optDouble("offsetY", 0.0).toFloat(),
      rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
      repeatX = o.optBoolean("repeatX", true),
      repeatY = o.optBoolean("repeatY", true),
      mirrorX = o.optBoolean("mirrorX", false),
      mirrorY = o.optBoolean("mirrorY", false),
      tintArgb = o.optInt("tintArgb", 0xFFFFFFFF.toInt()),
      tintAmount = o.optDouble("tintAmount", 0.0).toFloat().coerceIn(0f, 1f),
      opacity = o.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
      blendMode = LayerBlendMode.fromLegacy(o.optString("blendMode", "NORMAL")),
    )

  fun encodeCustomPath(pts: List<CustomPathPoint>): JSONArray =
    JSONArray().apply {
      pts.forEach { p ->
        val o = JSONObject().put("x", p.x.toDouble()).put("y", p.y.toDouble())
        p.cx1?.let { o.put("cx1", it.toDouble()) }
        p.cy1?.let { o.put("cy1", it.toDouble()) }
        p.cx2?.let { o.put("cx2", it.toDouble()) }
        p.cy2?.let { o.put("cy2", it.toDouble()) }
        put(o)
      }
    }

  fun decodeCustomPath(arr: JSONArray): List<CustomPathPoint> =
    (0 until arr.length()).mapNotNull { i ->
      val o = arr.optJSONObject(i) ?: return@mapNotNull null
      CustomPathPoint(
        x = o.optDouble("x", 0.0).toFloat(),
        y = o.optDouble("y", 0.0).toFloat(),
        cx1 = if (o.has("cx1")) o.optDouble("cx1").toFloat() else null,
        cy1 = if (o.has("cy1")) o.optDouble("cy1").toFloat() else null,
        cx2 = if (o.has("cx2")) o.optDouble("cx2").toFloat() else null,
        cy2 = if (o.has("cy2")) o.optDouble("cy2").toFloat() else null,
      )
    }

  fun encodeVariableAxes(v: VariableFontAxes): JSONObject =
    JSONObject()
      .put("weight", v.weight.toDouble())
      .put("width", v.width.toDouble())
      .put("slant", v.slant.toDouble())
      .put("opticalSize", v.opticalSize.toDouble())

  fun decodeVariableAxes(o: JSONObject): VariableFontAxes =
    VariableFontAxes(
      weight = o.optDouble("weight", 400.0).toFloat().coerceIn(100f, 900f),
      width = o.optDouble("width", 100.0).toFloat().coerceIn(50f, 200f),
      slant = o.optDouble("slant", 0.0).toFloat().coerceIn(-20f, 20f),
      opticalSize = o.optDouble("opticalSize", 36.0).toFloat().coerceIn(6f, 144f),
    )

  fun encodeCanvasConfig(c: CanvasBoundsConfig): JSONObject {
    val abs = JSONArray()
    c.artboards.forEach { a ->
      abs.put(
        JSONObject()
          .put("id", a.id).put("name", a.name)
          .put("left", a.left.toDouble()).put("top", a.top.toDouble())
          .put("width", a.width.toDouble()).put("height", a.height.toDouble()),
      )
    }
    val gs = JSONArray()
    c.guides.forEach { g ->
      gs.put(JSONObject().put("id", g.id).put("isVertical", g.isVertical).put("positionPx", g.positionPx.toDouble()))
    }
    return JSONObject()
      .put("mode", c.mode.name)
      .put("autoExpandPaddingPx", c.autoExpandPaddingPx)
      .put("showRulers", c.showRulers)
      .put("showGuides", c.showGuides)
      .put("showSafeZone", c.showSafeZone)
      .put("bleedPx", c.bleedPx)
      .put("artboards", abs)
      .put("guides", gs)
      .put("carousel", JSONObject().put("enabled", c.carousel.enabled).put("sliceCount", c.carousel.sliceCount).put("overlapPx", c.carousel.overlapPx))
  }

  fun decodeCanvasConfig(o: JSONObject): CanvasBoundsConfig {
    val absArr = o.optJSONArray("artboards")
    val abs =
      if (absArr != null) {
        (0 until absArr.length()).mapNotNull { i ->
          val a = absArr.optJSONObject(i) ?: return@mapNotNull null
          ArtboardRegion(
            id = a.optString("id", "ab_$i"),
            name = a.optString("name", "Artboard ${i + 1}"),
            left = a.optDouble("left", 0.0).toFloat(),
            top = a.optDouble("top", 0.0).toFloat(),
            width = a.optDouble("width", 1080.0).toFloat().coerceAtLeast(64f),
            height = a.optDouble("height", 1080.0).toFloat().coerceAtLeast(64f),
          )
        }
      } else emptyList()
    val gsArr = o.optJSONArray("guides")
    val gs =
      if (gsArr != null) {
        (0 until gsArr.length()).mapNotNull { i ->
          val g = gsArr.optJSONObject(i) ?: return@mapNotNull null
          GuideLine(
            id = g.optString("id", "g_$i"),
            isVertical = g.optBoolean("isVertical", true),
            positionPx = g.optDouble("positionPx", 0.0).toFloat(),
          )
        }
      } else emptyList()
    val car = o.optJSONObject("carousel")
    return CanvasBoundsConfig(
      mode = runCatching { CanvasMode.valueOf(o.optString("mode", "FIXED")) }.getOrDefault(CanvasMode.FIXED),
      autoExpandPaddingPx = o.optInt("autoExpandPaddingPx", 240).coerceIn(0, 1200),
      showRulers = o.optBoolean("showRulers", false),
      showGuides = o.optBoolean("showGuides", true),
      showSafeZone = o.optBoolean("showSafeZone", false),
      bleedPx = o.optInt("bleedPx", 0).coerceIn(0, 400),
      artboards = abs,
      guides = gs,
      carousel =
        if (car != null) {
          CarouselSliceSpec(
            enabled = car.optBoolean("enabled", false),
            sliceCount = car.optInt("sliceCount", 3).coerceIn(2, 10),
            overlapPx = car.optInt("overlapPx", 0).coerceIn(0, 300),
          )
        } else CarouselSliceSpec(),
    )
  }

  fun encodeLightArchitect(l: LightArchitectState): JSONObject =
    JSONObject()
      .put("enabled", l.enabled)
      .put("mode", l.mode.name)
      .put("lightX", l.lightX.toDouble())
      .put("lightY", l.lightY.toDouble())
      .put("angleDeg", l.angleDeg.toDouble())
      .put("radius", l.radius.toDouble())
      .put("intensity", l.intensity.toDouble())
      .put("warmth", l.warmth.toDouble())
      .put("colorArgb", l.colorArgb)
      .put("ambientStrength", l.ambientStrength.toDouble())
      .put("shadowOpacity", l.shadowOpacity.toDouble())

  fun decodeLightArchitect(o: JSONObject): LightArchitectState =
    LightArchitectState(
      enabled = o.optBoolean("enabled", false),
      mode = runCatching { LightArchitectMode.valueOf(o.optString("mode", "SPOT")) }.getOrDefault(LightArchitectMode.SPOT),
      lightX = o.optDouble("lightX", 0.35).toFloat().coerceIn(0f, 1f),
      lightY = o.optDouble("lightY", 0.28).toFloat().coerceIn(0f, 1f),
      angleDeg = o.optDouble("angleDeg", 35.0).toFloat(),
      radius = o.optDouble("radius", 0.65).toFloat().coerceIn(0.1f, 2f),
      intensity = o.optDouble("intensity", 0.55).toFloat().coerceIn(0f, 1f),
      warmth = o.optDouble("warmth", 0.15).toFloat().coerceIn(-1f, 1f),
      colorArgb = o.optInt("colorArgb", 0xFFFFE6B8.toInt()),
      ambientStrength = o.optDouble("ambientStrength", 0.25).toFloat().coerceIn(0f, 1f),
      shadowOpacity = o.optDouble("shadowOpacity", 0.4).toFloat().coerceIn(0f, 1f),
    )

  fun encodeOrnament(n: OrnamentSpec): JSONObject =
    JSONObject()
      .put("enabled", n.enabled)
      .put("kind", n.kind.name)
      .put("colorArgb", n.colorArgb)
      .put("strokeWidthPx", n.strokeWidthPx.toDouble())
      .put("density", n.density)
      .put("symmetry", n.symmetry)
      .put("scale", n.scale.toDouble())
      .put("opacity", n.opacity.toDouble())

  fun decodeOrnament(o: JSONObject): OrnamentSpec =
    OrnamentSpec(
      enabled = o.optBoolean("enabled", false),
      kind = runCatching { OrnamentKind.valueOf(o.optString("kind", "FRAME")) }.getOrDefault(OrnamentKind.FRAME),
      colorArgb = o.optInt("colorArgb", 0xFF97845B.toInt()),
      strokeWidthPx = o.optDouble("strokeWidthPx", 4.0).toFloat().coerceIn(1f, 40f),
      density = o.optInt("density", 7).coerceIn(2, 24),
      symmetry = o.optBoolean("symmetry", true),
      scale = o.optDouble("scale", 0.9).toFloat().coerceIn(0.2f, 1.4f),
      opacity = o.optDouble("opacity", 0.92).toFloat().coerceIn(0f, 1f),
    )

  fun encodeSurface(s: SurfaceSimulatorState): JSONObject =
    JSONObject()
      .put("enabled", s.enabled)
      .put("finish", s.finish.name)
      .put("depth", s.depth.toDouble())
      .put("angleDeg", s.angleDeg.toDouble())
      .put("highlightStrength", s.highlightStrength.toDouble())
      .put("roughness", s.roughness.toDouble())
      .put("hueShiftDeg", s.hueShiftDeg.toDouble())

  fun decodeSurface(o: JSONObject): SurfaceSimulatorState =
    SurfaceSimulatorState(
      enabled = o.optBoolean("enabled", false),
      finish = runCatching { SurfaceFinishKind.valueOf(o.optString("finish", "NONE")) }.getOrDefault(SurfaceFinishKind.NONE),
      depth = o.optDouble("depth", 0.45).toFloat().coerceIn(0f, 1f),
      angleDeg = o.optDouble("angleDeg", 135.0).toFloat(),
      highlightStrength = o.optDouble("highlightStrength", 0.6).toFloat().coerceIn(0f, 1f),
      roughness = o.optDouble("roughness", 0.3).toFloat().coerceIn(0f, 1f),
      hueShiftDeg = o.optDouble("hueShiftDeg", 0.0).toFloat(),
    )

  fun encodeRealityBranches(list: List<RealityBranch>): JSONArray =
    JSONArray().apply {
      list.forEach { b ->
        put(JSONObject().put("id", b.id).put("name", b.name).put("documentJson", b.documentJson).put("createdAt", b.createdAt))
      }
    }

  fun decodeRealityBranches(arr: JSONArray): List<RealityBranch> =
    (0 until arr.length()).mapNotNull { i ->
      val o = arr.optJSONObject(i) ?: return@mapNotNull null
      RealityBranch(
        id = o.optString("id", "br_$i"),
        name = o.optString("name", "Reality ${i + 1}"),
        documentJson = o.optString("documentJson", ""),
        createdAt = o.optLong("createdAt", 0L),
      ).takeIf { it.documentJson.isNotBlank() }
    }

  fun encodeAdjustment(a: AdjustmentLayerSpec): JSONObject =
    JSONObject()
      .put("kind", a.kind.name)
      .put("amount", a.amount.toDouble())
      .put("darkArgb", a.darkArgb)
      .put("lightArgb", a.lightArgb)

  fun decodeAdjustment(o: JSONObject): AdjustmentLayerSpec =
    AdjustmentLayerSpec(
      kind = runCatching { AdjustmentLayerKind.valueOf(o.optString("kind", "CONTRAST")) }.getOrDefault(AdjustmentLayerKind.CONTRAST),
      amount = o.optDouble("amount", 0.0).toFloat().coerceIn(-100f, 100f),
      darkArgb = o.optInt("darkArgb", 0xFF100D14.toInt()),
      lightArgb = o.optInt("lightArgb", 0xFFE7D7B5.toInt()),
    )

  fun encodePerspective(p: PerspectiveWarpState): JSONObject =
    JSONObject()
      .put("enabled", p.enabled)
      .put("tlX", p.tlX.toDouble()).put("tlY", p.tlY.toDouble())
      .put("trX", p.trX.toDouble()).put("trY", p.trY.toDouble())
      .put("brX", p.brX.toDouble()).put("brY", p.brY.toDouble())
      .put("blX", p.blX.toDouble()).put("blY", p.blY.toDouble())

  fun decodePerspective(o: JSONObject): PerspectiveWarpState =
    PerspectiveWarpState(
      enabled = o.optBoolean("enabled", false),
      tlX = o.optDouble("tlX", 0.0).toFloat(), tlY = o.optDouble("tlY", 0.0).toFloat(),
      trX = o.optDouble("trX", 1.0).toFloat(), trY = o.optDouble("trY", 0.0).toFloat(),
      brX = o.optDouble("brX", 1.0).toFloat(), brY = o.optDouble("brY", 1.0).toFloat(),
      blX = o.optDouble("blX", 0.0).toFloat(), blY = o.optDouble("blY", 1.0).toFloat(),
    )

  fun encodeGradientMesh(g: GradientMeshSpec): JSONObject =
    JSONObject()
      .put("enabled", g.enabled)
      .put("cols", g.cols)
      .put("rows", g.rows)
      .put("colorsArgb", JSONArray(g.colorsArgb))

  fun decodeGradientMesh(o: JSONObject): GradientMeshSpec {
    val arr = o.optJSONArray("colorsArgb")
    val cols = if (arr != null) List(arr.length()) { i -> arr.optInt(i, 0xFF100D14.toInt()) } else emptyList()
    return GradientMeshSpec(
      enabled = o.optBoolean("enabled", false),
      cols = o.optInt("cols", 2).coerceIn(2, 4),
      rows = o.optInt("rows", 2).coerceIn(2, 4),
      colorsArgb = if (cols.size >= 4) cols else GradientMeshSpec().colorsArgb,
    )
  }

  fun encodeHealStrokes(strokes: List<HealCloneStroke>): JSONArray =
    JSONArray().apply {
      strokes.forEach { s ->
        val pts = JSONArray()
        s.points.forEach { p -> pts.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble())) }
        put(
          JSONObject()
            .put("isClone", s.isClone)
            .put("srcX", s.srcNormX.toDouble())
            .put("srcY", s.srcNormY.toDouble())
            .put("rad", s.radiusFraction.toDouble())
            .put("feather", s.feather.toDouble())
            .put("points", pts),
        )
      }
    }

  fun decodeHealStrokes(arr: JSONArray): List<HealCloneStroke> =
    (0 until arr.length()).mapNotNull { i ->
      val o = arr.optJSONObject(i) ?: return@mapNotNull null
      val pa = o.optJSONArray("points") ?: return@mapNotNull null
      val pts = (0 until pa.length()).mapNotNull { j ->
        val pair = pa.optJSONArray(j) ?: return@mapNotNull null
        NormalizedPoint(pair.optDouble(0, 0.0).toFloat(), pair.optDouble(1, 0.0).toFloat())
      }
      HealCloneStroke(
        isClone = o.optBoolean("isClone", true),
        srcNormX = o.optDouble("srcX", 0.25).toFloat(),
        srcNormY = o.optDouble("srcY", 0.25).toFloat(),
        radiusFraction = o.optDouble("rad", 0.06).toFloat().coerceIn(0.01f, 0.25f),
        feather = o.optDouble("feather", 0.5).toFloat().coerceIn(0f, 1f),
        points = pts,
      )
    }
}

data class LayerExpansionMeta(
  val materialFill: MaterialFillSpec = MaterialFillSpec(),
  val customPath: List<CustomPathPoint> = emptyList(),
  val clippingParentId: String? = null,
  val outlineOnly: Boolean = false,
  val variableAxes: VariableFontAxes = VariableFontAxes(),
  val ornament: OrnamentSpec? = null,
  val surface: SurfaceSimulatorState = SurfaceSimulatorState(),
  val variableFieldKey: String? = null,
  val linkedObjectId: String? = null,
  val adjustment: AdjustmentLayerSpec? = null,
  val perspective: PerspectiveWarpState = PerspectiveWarpState(),
  val gradientMesh: GradientMeshSpec = GradientMeshSpec(),
  val healStrokes: List<HealCloneStroke> = emptyList(),
  val materialBinding: MaterialFillBinding = MaterialFillBinding(),
)

data class DocumentExpansionMeta(
  val canvasConfig: CanvasBoundsConfig = CanvasBoundsConfig(),
  val lightArchitect: LightArchitectState = LightArchitectState(),
  val ornament: OrnamentSpec = OrnamentSpec(),
  val surface: SurfaceSimulatorState = SurfaceSimulatorState(),
  val realityBranches: List<RealityBranch> = emptyList(),
  val sharedLight: SharedLightRig? = null,
)
