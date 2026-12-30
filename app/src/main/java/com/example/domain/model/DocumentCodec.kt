package com.example.domain.model

import com.example.domain.typography.TextSizePolicy
import org.json.JSONArray
import org.json.JSONObject

object DocumentCodec {
  private const val SCHEMA_VERSION = 2

  private val KNOWN_ROOT_KEYS =
    setOf(
      "schemaVersion", "id", "title", "widthPx", "heightPx", "backgroundColorArgb",
      "isTransparent", "status", "selectedLayerId", "multiSelectedIds",
      "backgroundColorSlot", "snapToCanvas", "createdAt", "updatedAt", "layers", "extraFields",
    )

  fun encode(doc: CompositionDocument): String = encodeToJsonObject(doc).toString()

  fun encodeToJsonObject(doc: CompositionDocument): JSONObject {
    val root = JSONObject()
    root.put("schemaVersion", SCHEMA_VERSION)
    root.put("id", doc.id)
    root.put("title", doc.title)
    root.put("widthPx", doc.widthPx)
    root.put("heightPx", doc.heightPx)
    root.put("backgroundColorArgb", doc.backgroundColorArgb)
    root.put("isTransparent", doc.isTransparent)
    root.put("status", doc.status.name)
    root.put("selectedLayerId", doc.selectedLayerId ?: JSONObject.NULL)
    root.put("multiSelectedIds", JSONArray(doc.multiSelectedIds.toList()))
    root.put("backgroundColorSlot", doc.backgroundColorSlot)
    root.put("snapToCanvas", doc.snapToCanvas)
    root.put("createdAt", doc.createdAt)
    root.put("updatedAt", doc.updatedAt)
    if (!doc.extraFieldsJson.isNullOrBlank()) {
      root.put("extraFields", JSONObject(doc.extraFieldsJson))
    }

    val layersArr = JSONArray()
    doc.layers.forEach { layer ->
      layersArr.put(encodeLayer(layer))
    }
    root.put("layers", layersArr)
    return root
  }

  fun decode(json: String): CompositionDocument = decodeFromJsonObject(JSONObject(json))

  fun decodeFromJsonObject(root: JSONObject): CompositionDocument {
    val layers = mutableListOf<LayerItem>()
    val layersArr = root.optJSONArray("layers") ?: JSONArray()
    for (i in 0 until layersArr.length()) {
      val obj = layersArr.getJSONObject(i)
      decodeLayer(obj, i)?.let(layers::add)
    }

    val status =
      runCatching { DocumentStatus.valueOf(root.optString("status", DocumentStatus.DRAFT.name)) }
        .getOrDefault(DocumentStatus.DRAFT)
    val selected =
      if (root.isNull("selectedLayerId")) null else root.optString("selectedLayerId").ifBlank { null }
    val multiArr = root.optJSONArray("multiSelectedIds")
    val multiIds = buildSet {
      if (multiArr != null) {
        for (i in 0 until multiArr.length()) {
          multiArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
        }
      }
    }

    val extras = collectUnknownFields(root, KNOWN_ROOT_KEYS)
    val storedExtra = root.optJSONObject("extraFields")?.toString()
    val mergedExtras = mergeExtras(storedExtra, extras)

    return CompositionDocument(
      id = root.getString("id"),
      title = root.optString("title", "Untitled Composition"),
      widthPx = root.optInt("widthPx", 3000).coerceIn(1, 8192),
      heightPx = root.optInt("heightPx", 3000).coerceIn(1, 8192),
      backgroundColorArgb = root.optInt("backgroundColorArgb", 0xFF100D14.toInt()),
      isTransparent = root.optBoolean("isTransparent", true),
      status = status,
      layers = layers,
      selectedLayerId = selected,
      multiSelectedIds = multiIds,
      backgroundColorSlot = root.optInt("backgroundColorSlot", 0),
      snapToCanvas = root.optBoolean("snapToCanvas", false),
      extraFieldsJson = mergedExtras,
      createdAt = root.optLong("createdAt", System.currentTimeMillis()),
      updatedAt = root.optLong("updatedAt", System.currentTimeMillis()),
    )
  }

  private fun encodeLayer(layer: LayerItem): JSONObject {
    val obj = JSONObject()
    obj.put("id", layer.id)
    obj.put("name", layer.name)
    obj.put("centerX", layer.centerX.toDouble())
    obj.put("centerY", layer.centerY.toDouble())
    obj.put("rotationDeg", layer.rotationDeg.toDouble())
    obj.put("opacity", layer.opacity.toDouble())
    obj.put("visible", layer.visible)
    obj.put("locked", layer.locked)
    obj.put("blendMode", layer.blendMode.name)
    obj.put("groupName", layer.groupName ?: JSONObject.NULL)
    obj.put("effects", encodeEffects(layer.effects))
    if (layer.colorSlots.isNotEmpty()) {
      obj.put("colorSlots", JSONObject(layer.colorSlots))
    }
    if (!layer.extraFieldsJson.isNullOrBlank()) {
      obj.put("extraFields", JSONObject(layer.extraFieldsJson))
    }

    when (layer) {
      is ImageLayer -> {
        obj.put("type", "image")
        obj.put("assetSha256", layer.assetSha256)
        obj.put("sourceWidth", layer.sourceWidth)
        obj.put("sourceHeight", layer.sourceHeight)
        obj.put("baseWidth", layer.baseWidth.toDouble())
        obj.put("baseHeight", layer.baseHeight.toDouble())
        obj.put(
          "crop",
          JSONObject()
            .put("left", layer.crop.left.toDouble())
            .put("top", layer.crop.top.toDouble())
            .put("right", layer.crop.right.toDouble())
            .put("bottom", layer.crop.bottom.toDouble()),
        )
        if (!layer.adjustments.isIdentity) {
          obj.put("adjustments", encodeBasicAdjustments(layer.adjustments))
        }
        if (layer.chromaticRules.isNotEmpty()) {
          obj.put("chromaticRules", encodeChromaticRules(layer.chromaticRules))
        }
        layer.edgeCutTolerance?.let { obj.put("edgeCutTolerance", it.toDouble()) }
        if (!layer.chromaticAuthority.isIdentity) {
          obj.put("chromaticAuthority", encodeChromaticAuthority(layer.chromaticAuthority))
        }
        if (layer.maskOps.isNotEmpty()) {
          obj.put("maskOps", encodeMaskOps(layer.maskOps))
        }
        if (!layer.materialTreatment.isIdentity) {
          obj.put("materialTreatment", encodeMaterialTreatment(layer.materialTreatment))
        }
        if (!layer.opticalGrade.isIdentity) {
          obj.put("opticalGrade", encodeOpticalGrade(layer.opticalGrade))
        }
        if (layer.tileSettings.isSeamlessTile || layer.tileSettings.scale != 1f ||
          layer.tileSettings.offsetX != 0f || layer.tileSettings.offsetY != 0f ||
          layer.tileSettings.rotationDeg != 0f
        ) {
          obj.put(
            "tileSettings",
            JSONObject()
              .put("isSeamlessTile", layer.tileSettings.isSeamlessTile)
              .put("scale", layer.tileSettings.scale.toDouble())
              .put("offsetX", layer.tileSettings.offsetX.toDouble())
              .put("offsetY", layer.tileSettings.offsetY.toDouble())
              .put("rotationDeg", layer.tileSettings.rotationDeg.toDouble()),
          )
        }
      }
      is TextLayer -> {
        obj.put("type", "text")
        obj.put("text", layer.text)
        obj.put("fontSha256", layer.fontSha256 ?: JSONObject.NULL)
        obj.put("fontDisplayName", layer.fontDisplayName)
        obj.put("fontSizePx", layer.fontSizePx.toDouble())
        obj.put("colorArgb", layer.colorArgb)
        obj.put("boxWidth", layer.boxWidth.toDouble())
        obj.put("estimatedHeight", layer.estimatedHeight.toDouble())
        obj.put("align", layer.align.name)
        obj.put("letterSpacingPx", layer.letterSpacingPx.toDouble())
        obj.put("lineHeightMultiplier", layer.lineHeightMultiplier.toDouble())
        obj.put("paragraphSpacingPx", layer.paragraphSpacingPx.toDouble())
        obj.put("letterCase", layer.letterCase.name)
        obj.put("syntheticBold", layer.syntheticBold)
        obj.put("syntheticItalic", layer.syntheticItalic)
        obj.put("decoration", layer.decoration.name)
        obj.put("autoWidth", layer.autoWidth)
        if (!layer.sorcery.isIdentity) {
          obj.put("sorcery", encodeSorcery(layer.sorcery))
        }
      }
      is ShapeLayer -> {
        obj.put("type", "shape")
        obj.put("kind", layer.kind.name)
        obj.put("fillArgb", layer.fillArgb)
        obj.put("width", layer.width.toDouble())
        obj.put("height", layer.height.toDouble())
        obj.put("cornerRadiusRatio", layer.cornerRadiusRatio.toDouble())
      }
    }
    return obj
  }

  private fun decodeLayer(obj: JSONObject, index: Int): LayerItem? {
    val id = obj.getString("id")
    val name = obj.optString("name", "Layer ${index + 1}")
    val centerX = obj.getDouble("centerX").toFloat()
    val centerY = obj.getDouble("centerY").toFloat()
    val rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat()
    val opacity = obj.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f)
    val visible = obj.optBoolean("visible", true)
    val locked = obj.optBoolean("locked", false)
    val blendMode = LayerBlendMode.fromLegacy(obj.optString("blendMode", LayerBlendMode.NORMAL.name))
    val groupName = if (obj.isNull("groupName")) null else obj.optString("groupName").ifBlank { null }
    val effects = obj.optJSONObject("effects")?.let(::decodeEffects) ?: LayerEffects()
    val colorSlots = decodeColorSlots(obj.optJSONObject("colorSlots"))
    val layerExtra = obj.optJSONObject("extraFields")?.toString()

    return when (obj.getString("type")) {
      "image" -> {
        val cropObj = obj.optJSONObject("crop")
        val crop =
          if (cropObj != null) {
            CropInsets(
              left = cropObj.optDouble("left", 0.0).toFloat(),
              top = cropObj.optDouble("top", 0.0).toFloat(),
              right = cropObj.optDouble("right", 0.0).toFloat(),
              bottom = cropObj.optDouble("bottom", 0.0).toFloat(),
            ).clamped()
          } else {
            CropInsets()
          }
        val tileObj = obj.optJSONObject("tileSettings")
        ImageLayer(
          id = id,
          name = name,
          assetSha256 = obj.getString("assetSha256"),
          sourceWidth = obj.getInt("sourceWidth").coerceAtLeast(1),
          sourceHeight = obj.getInt("sourceHeight").coerceAtLeast(1),
          centerX = centerX,
          centerY = centerY,
          baseWidth = obj.getDouble("baseWidth").toFloat().coerceAtLeast(1f),
          baseHeight = obj.getDouble("baseHeight").toFloat().coerceAtLeast(1f),
          rotationDeg = rotationDeg,
          opacity = opacity,
          visible = visible,
          locked = locked,
          blendMode = blendMode,
          groupName = groupName,
          effects = effects,
          colorSlots = colorSlots,
          extraFieldsJson = layerExtra,
          crop = crop,
          adjustments = obj.optJSONObject("adjustments")?.let(::decodeBasicAdjustments) ?: BasicAdjustments(),
          chromaticRules = obj.optJSONArray("chromaticRules")?.let(::decodeChromaticRules) ?: emptyList(),
          edgeCutTolerance = if (obj.has("edgeCutTolerance") && !obj.isNull("edgeCutTolerance")) obj.optDouble("edgeCutTolerance").toFloat() else null,
          chromaticAuthority = obj.optJSONObject("chromaticAuthority")?.let(::decodeChromaticAuthority) ?: ChromaticAuthorityState(),
          maskOps = obj.optJSONArray("maskOps")?.let(::decodeMaskOps) ?: emptyList(),
          materialTreatment = obj.optJSONObject("materialTreatment")?.let(::decodeMaterialTreatment) ?: MaterialTreatmentState(),
          opticalGrade = obj.optJSONObject("opticalGrade")?.let(::decodeOpticalGrade) ?: OpticalGradeState(),
          tileSettings =
            if (tileObj != null) {
              MaterialTileSettings(
                isSeamlessTile = tileObj.optBoolean("isSeamlessTile", false),
                scale = tileObj.optDouble("scale", 1.0).toFloat().coerceIn(0.1f, 8f),
                offsetX = tileObj.optDouble("offsetX", 0.0).toFloat(),
                offsetY = tileObj.optDouble("offsetY", 0.0).toFloat(),
                rotationDeg = tileObj.optDouble("rotationDeg", 0.0).toFloat(),
              )
            } else {
              MaterialTileSettings()
            },
        )
      }
      "text" -> {
        val fontSha =
          if (obj.isNull("fontSha256")) null else obj.optString("fontSha256").ifBlank { null }
        TextLayer(
          id = id,
          name = name,
          text = obj.optString("text", ""),
          fontSha256 = fontSha,
          fontDisplayName = obj.optString("fontDisplayName", "Bodoni Moda Italic"),
          fontSizePx = TextSizePolicy.bounded(obj.optDouble("fontSizePx", 140.0).toFloat()),
          colorArgb = obj.optInt("colorArgb", 0xFFE7D7B5.toInt()),
          centerX = centerX,
          centerY = centerY,
          boxWidth = obj.optDouble("boxWidth", 1800.0).toFloat().coerceAtLeast(1f),
          estimatedHeight = obj.optDouble("estimatedHeight", 240.0).toFloat().coerceAtLeast(1f),
          rotationDeg = rotationDeg,
          opacity = opacity,
          visible = visible,
          locked = locked,
          blendMode = blendMode,
          groupName = groupName,
          effects = effects,
          colorSlots = colorSlots,
          extraFieldsJson = layerExtra,
          align = TextAlignMode.fromLegacy(obj.optString("align", "CENTER")),
          letterSpacingPx = obj.optDouble("letterSpacingPx", 0.0).toFloat(),
          lineHeightMultiplier = obj.optDouble("lineHeightMultiplier", 1.2).toFloat().coerceIn(0.5f, 4f),
          paragraphSpacingPx = obj.optDouble("paragraphSpacingPx", 0.0).toFloat().coerceAtLeast(0f),
          letterCase = LetterCaseMode.fromLegacy(obj.optString("letterCase", "NORMAL")),
          syntheticBold = obj.optBoolean("syntheticBold", false),
          syntheticItalic = obj.optBoolean("syntheticItalic", false),
          decoration = TextDecorationMode.fromLegacy(obj.optString("decoration", "NONE")),
          autoWidth = obj.optBoolean("autoWidth", false),
          sorcery = obj.optJSONObject("sorcery")?.let(::decodeSorcery) ?: TypographicSorceryState(),
        )
      }
      "shape" -> {
        ShapeLayer(
          id = id,
          name = name,
          kind = runCatching { ShapeKind.valueOf(obj.optString("kind", "RECTANGLE")) }.getOrDefault(ShapeKind.RECTANGLE),
          fillArgb = obj.optInt("fillArgb", 0xFF39234F.toInt()),
          centerX = centerX,
          centerY = centerY,
          width = obj.optDouble("width", 600.0).toFloat().coerceAtLeast(8f),
          height = obj.optDouble("height", 400.0).toFloat().coerceAtLeast(8f),
          cornerRadiusRatio = obj.optDouble("cornerRadiusRatio", 0.12).toFloat().coerceIn(0f, 0.5f),
          rotationDeg = rotationDeg,
          opacity = opacity,
          visible = visible,
          locked = locked,
          blendMode = blendMode,
          groupName = groupName,
          effects = effects,
          colorSlots = colorSlots,
          extraFieldsJson = layerExtra,
        )
      }
      else -> null
    }
  }

  fun encodeEffects(fx: LayerEffects): JSONObject =
    JSONObject()
      .put("clipShape", fx.clipShape.name)
      .put("skewXDeg", fx.skewXDeg.toDouble())
      .put("flipX", fx.flipX)
      .put("flipY", fx.flipY)
      .put("shadowColorArgb", fx.shadowColorArgb)
      .put("shadowBlurPx", fx.shadowBlurPx.toDouble())
      .put("shadowOffsetX", fx.shadowOffsetX.toDouble())
      .put("shadowOffsetY", fx.shadowOffsetY.toDouble())
      .put("strokeColorArgb", fx.strokeColorArgb)
      .put("strokeWidthPx", fx.strokeWidthPx.toDouble())
      .put("gradient", fx.gradient.name)
      .put("secondaryColorArgb", fx.secondaryColorArgb)

  fun decodeEffects(obj: JSONObject): LayerEffects =
    LayerEffects(
      clipShape = LayerClipShape.fromLegacy(obj.optString("clipShape", "NONE")),
      skewXDeg = obj.optDouble("skewXDeg", 0.0).toFloat().coerceIn(-70f, 70f),
      flipX = obj.optBoolean("flipX", false),
      flipY = obj.optBoolean("flipY", false),
      shadowColorArgb = obj.optInt("shadowColorArgb", 0xFF000000.toInt()),
      shadowBlurPx = obj.optDouble("shadowBlurPx", 0.0).toFloat().coerceIn(0f, 120f),
      shadowOffsetX = obj.optDouble("shadowOffsetX", 0.0).toFloat(),
      shadowOffsetY = obj.optDouble("shadowOffsetY", 0.0).toFloat(),
      strokeColorArgb = obj.optInt("strokeColorArgb", 0xFFFFFFFF.toInt()),
      strokeWidthPx = obj.optDouble("strokeWidthPx", 0.0).toFloat().coerceIn(0f, 60f),
      gradient = GradientDirection.fromLegacy(obj.optString("gradient", "NONE")),
      secondaryColorArgb = obj.optInt("secondaryColorArgb", 0xFF7953A0.toInt()),
    )

  fun encodeBasicAdjustments(adj: BasicAdjustments): JSONObject =
    JSONObject()
      .put("brightness", adj.brightness.toDouble())
      .put("contrast", adj.contrast.toDouble())
      .put("saturation", adj.saturation.toDouble())
      .put("hueDeg", adj.hueDeg.toDouble())
      .put("grayscale", adj.grayscale.toDouble())
      .put("blurPx", adj.blurPx.toDouble())

  fun decodeBasicAdjustments(obj: JSONObject): BasicAdjustments =
    BasicAdjustments(
      brightness = obj.optDouble("brightness", 100.0).toFloat(),
      contrast = obj.optDouble("contrast", 100.0).toFloat(),
      saturation = obj.optDouble("saturation", 100.0).toFloat(),
      hueDeg = obj.optDouble("hueDeg", 0.0).toFloat(),
      grayscale = obj.optDouble("grayscale", 0.0).toFloat(),
      blurPx = obj.optDouble("blurPx", 0.0).toFloat(),
    )

  private fun encodeChromaticRules(rules: List<ChromaticRule>): JSONArray {
    val arr = JSONArray()
    rules.forEach { r ->
      val o =
        JSONObject()
          .put("id", r.id)
          .put("sourceArgb", r.sourceArgb)
          .put("targetArgb", r.targetArgb)
          .put("tolerance", r.tolerance.toDouble())
          .put("softness", r.softness.toDouble())
          .put("strength", r.strength.toDouble())
          .put("method", r.method.name)
      r.region?.let { reg ->
        o.put(
          "region",
          JSONObject()
            .put("left", reg.left.toDouble())
            .put("top", reg.top.toDouble())
            .put("right", reg.right.toDouble())
            .put("bottom", reg.bottom.toDouble()),
        )
      }
      arr.put(o)
    }
    return arr
  }

  private fun decodeChromaticRules(arr: JSONArray): List<ChromaticRule> =
    buildList {
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        val regObj = o.optJSONObject("region")
        add(
          ChromaticRule(
            id = o.optString("id", "rule_$i"),
            sourceArgb = o.getInt("sourceArgb"),
            targetArgb = o.getInt("targetArgb"),
            tolerance = o.optDouble("tolerance", 70.0).toFloat(),
            softness = o.optDouble("softness", 35.0).toFloat(),
            strength = o.optDouble("strength", 100.0).toFloat(),
            method = ChromaticMethod.fromLegacy(o.optString("method", "TONE")),
            region =
              regObj?.let {
                NormalizedRect(
                  left = it.optDouble("left", 0.0).toFloat(),
                  top = it.optDouble("top", 0.0).toFloat(),
                  right = it.optDouble("right", 1.0).toFloat(),
                  bottom = it.optDouble("bottom", 1.0).toFloat(),
                ).clamped()
              },
          ),
        )
      }
    }

  fun encodeChromaticAuthority(state: ChromaticAuthorityState): JSONObject {
    val bandsArr = JSONArray()
    state.bands.forEach { b ->
      bandsArr.put(
        JSONObject()
          .put("name", b.name)
          .put("centerDeg", b.centerDeg.toDouble())
          .put("widthDeg", b.widthDeg.toDouble())
          .put("hueShift", b.hueShift.toDouble())
          .put("satShift", b.satShift.toDouble())
          .put("lumShift", b.lumShift.toDouble()),
      )
    }
    return JSONObject()
      .put("bands", bandsArr)
      .put("shadowInk", JSONObject().put("inkArgb", state.shadowInk.inkArgb).put("amount", state.shadowInk.amount.toDouble()))
      .put("midtoneInk", JSONObject().put("inkArgb", state.midtoneInk.inkArgb).put("amount", state.midtoneInk.amount.toDouble()))
      .put("highlightInk", JSONObject().put("inkArgb", state.highlightInk.inkArgb).put("amount", state.highlightInk.amount.toDouble()))
  }

  fun decodeChromaticAuthority(obj: JSONObject): ChromaticAuthorityState {
    val defaults = ChromaticAuthorityState.defaultBands()
    val bandsArr = obj.optJSONArray("bands")
    val bands =
      if (bandsArr != null && bandsArr.length() == defaults.size) {
        (0 until bandsArr.length()).map { i ->
          val b = bandsArr.getJSONObject(i)
          HslBandAdjustment(
            name = b.optString("name", defaults[i].name),
            centerDeg = b.optDouble("centerDeg", defaults[i].centerDeg.toDouble()).toFloat(),
            widthDeg = b.optDouble("widthDeg", 35.0).toFloat(),
            hueShift = b.optDouble("hueShift", 0.0).toFloat(),
            satShift = b.optDouble("satShift", 0.0).toFloat(),
            lumShift = b.optDouble("lumShift", 0.0).toFloat(),
          )
        }
      } else {
        defaults
      }
    fun readInk(key: String): TonalInk {
      val o = obj.optJSONObject(key) ?: return TonalInk()
      return TonalInk(inkArgb = o.optInt("inkArgb", 0xFF808080.toInt()), amount = o.optDouble("amount", 0.0).toFloat())
    }
    return ChromaticAuthorityState(
      bands = bands,
      shadowInk = readInk("shadowInk"),
      midtoneInk = readInk("midtoneInk"),
      highlightInk = readInk("highlightInk"),
    )
  }

  private fun encodeMaskOps(ops: List<MaskOp>): JSONArray {
    val arr = JSONArray()
    ops.forEach { op ->
      when (op) {
        is MaskOp.BrushStroke -> {
          val pts = JSONArray()
          op.points.forEach { p -> pts.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble())) }
          arr.put(
            JSONObject()
              .put("kind", "brush")
              .put("restore", op.restore)
              .put("diameterPercent", op.diameterPercent.toDouble())
              .put("softnessPercent", op.softnessPercent.toDouble())
              .put("opacityPercent", op.opacityPercent.toDouble())
              .put("points", pts),
          )
        }
        is MaskOp.Polygon -> {
          val pts = JSONArray()
          op.points.forEach { p -> pts.put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble())) }
          arr.put(
            JSONObject()
              .put("kind", "polygon")
              .put("keepInside", op.keepInside)
              .put("featherPercent", op.featherPercent.toDouble())
              .put("points", pts),
          )
        }
        is MaskOp.Invert -> arr.put(JSONObject().put("kind", "invert"))
        is MaskOp.AlphaMatte -> {
          arr.put(
            JSONObject()
              .put("kind", "matte")
              .put("mode", op.mode.name)
              .put("alphaBytesBase64", op.alphaBytesBase64)
              .put("width", op.width)
              .put("height", op.height),
          )
        }
      }
    }
    return arr
  }

  private fun decodeMaskOps(arr: JSONArray): List<MaskOp> =
    buildList {
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        when (o.optString("kind")) {
          "brush" -> {
            val ptsArr = o.optJSONArray("points") ?: JSONArray()
            val pts =
              (0 until ptsArr.length()).map { j ->
                val pair = ptsArr.getJSONArray(j)
                NormalizedPoint(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat())
              }
            add(
              MaskOp.BrushStroke(
                restore = o.optBoolean("restore", false),
                diameterPercent = o.optDouble("diameterPercent", 12.0).toFloat(),
                softnessPercent = o.optDouble("softnessPercent", 35.0).toFloat(),
                opacityPercent = o.optDouble("opacityPercent", 100.0).toFloat(),
                points = pts,
              ),
            )
          }
          "polygon" -> {
            val ptsArr = o.optJSONArray("points") ?: JSONArray()
            val pts =
              (0 until ptsArr.length()).map { j ->
                val pair = ptsArr.getJSONArray(j)
                NormalizedPoint(pair.getDouble(0).toFloat(), pair.getDouble(1).toFloat())
              }
            add(
              MaskOp.Polygon(
                keepInside = o.optBoolean("keepInside", true),
                points = pts,
                featherPercent = o.optDouble("featherPercent", 0.0).toFloat(),
              ),
            )
          }
          "invert" -> add(MaskOp.Invert)
          "matte" -> {
            add(
              MaskOp.AlphaMatte(
                mode = runCatching { SegmentationMode.valueOf(o.optString("mode")) }.getOrDefault(SegmentationMode.OFFLINE_SUBJECT),
                alphaBytesBase64 = o.getString("alphaBytesBase64"),
                width = o.getInt("width"),
                height = o.getInt("height"),
              ),
            )
          }
        }
      }
    }

  fun encodeMaterialTreatment(mt: MaterialTreatmentState): JSONObject =
    JSONObject()
      .put("effect", mt.effect.name)
      .put("darkArgb", mt.darkArgb)
      .put("lightArgb", mt.lightArgb)
      .put("strength", mt.strength.toDouble())
      .put("grain", mt.grain.toDouble())
      .put("vignette", mt.vignette.toDouble())
      .put("posterLevels", mt.posterLevels)

  fun decodeMaterialTreatment(o: JSONObject): MaterialTreatmentState =
    MaterialTreatmentState(
      effect = MaterialEffectType.fromLegacy(o.optString("effect", "NONE")),
      darkArgb = o.optInt("darkArgb", 0xFF210E2C.toInt()),
      lightArgb = o.optInt("lightArgb", 0xFFE9C88B.toInt()),
      strength = o.optDouble("strength", 100.0).toFloat(),
      grain = o.optDouble("grain", 0.0).toFloat(),
      vignette = o.optDouble("vignette", 0.0).toFloat(),
      posterLevels = o.optInt("posterLevels", 5).coerceIn(2, 16),
    )

  fun encodeOpticalGrade(opt: OpticalGradeState): JSONObject {
    fun curveArr(pts: List<CurvePoint>): JSONArray =
      JSONArray().apply {
        pts.forEach { p -> put(JSONArray().put(p.x.toDouble()).put(p.y.toDouble())) }
      }
    val masksArr = JSONArray().apply {
      opt.localMasks.forEach { m ->
        put(
          JSONObject()
            .put("id", m.id)
            .put("isRadial", m.isRadial)
            .put("startX", m.startX.toDouble())
            .put("startY", m.startY.toDouble())
            .put("endX", m.endX.toDouble())
            .put("endY", m.endY.toDouble())
            .put("radius", m.radius.toDouble())
            .put("feather", m.feather.toDouble())
            .put("exposure", m.exposure.toDouble())
            .put("contrast", m.contrast.toDouble())
            .put("saturation", m.saturation.toDouble())
            .put("invert", m.invert),
        )
      }
    }
    return JSONObject()
      .put("masterCurve", curveArr(opt.masterCurve))
      .put("redCurve", curveArr(opt.redCurve))
      .put("greenCurve", curveArr(opt.greenCurve))
      .put("blueCurve", curveArr(opt.blueCurve))
      .put("exposure", opt.exposure.toDouble())
      .put("contrast", opt.contrast.toDouble())
      .put("shadows", opt.shadows.toDouble())
      .put("highlights", opt.highlights.toDouble())
      .put("blacks", opt.blacks.toDouble())
      .put("whites", opt.whites.toDouble())
      .put("temperature", opt.temperature.toDouble())
      .put("tint", opt.tint.toDouble())
      .put("vibrance", opt.vibrance.toDouble())
      .put("saturation", opt.saturation.toDouble())
      .put("clarity", opt.clarity.toDouble())
      .put("texture", opt.texture.toDouble())
      .put("dehaze", opt.dehaze.toDouble())
      .put("noiseReduction", opt.noiseReduction.toDouble())
      .put("chromaticAberration", opt.chromaticAberration.toDouble())
      .put("sharpness", opt.sharpness.toDouble())
      .put("halftone", opt.halftone.toDouble())
      .put("dotSize", opt.dotSize.toDouble())
      .put("threshold", opt.threshold.toDouble())
      .put("thresholdLevel", opt.thresholdLevel.toDouble())
      .put("gradientMapMix", opt.gradientMapMix.toDouble())
      .put("darkArgb", opt.darkArgb)
      .put("midArgb", opt.midArgb)
      .put("lightArgb", opt.lightArgb)
      .put("grainAmount", opt.grainAmount.toDouble())
      .put("vignetteAmount", opt.vignetteAmount.toDouble())
      .put("lutName", opt.lutName ?: JSONObject.NULL)
      .put("lutSize", opt.lutSize)
      .put("lutDataFlatRgb", JSONArray(opt.lutDataFlatRgb.map { it.toDouble() }))
      .put("lutMix", opt.lutMix.toDouble())
      .put("localMasks", masksArr)
  }

  fun decodeOpticalGrade(o: JSONObject): OpticalGradeState {
    fun readCurve(key: String): List<CurvePoint> {
      val arr = o.optJSONArray(key) ?: return OpticalGradeState.defaultCurve()
      val pts =
        (0 until arr.length()).mapNotNull { i ->
          val item = arr.optJSONArray(i)
          if (item != null && item.length() >= 2) {
            CurvePoint(item.getDouble(0).toFloat(), item.getDouble(1).toFloat())
          } else null
        }
      return if (pts.size >= 2) pts else OpticalGradeState.defaultCurve()
    }
    val lutArr = o.optJSONArray("lutDataFlatRgb")
    val lutData =
      if (lutArr != null) List(lutArr.length()) { i -> lutArr.getDouble(i).toFloat() } else emptyList()
    val masksArr = o.optJSONArray("localMasks")
    val localMasks =
      if (masksArr != null) {
        (0 until masksArr.length()).map { i ->
          val m = masksArr.getJSONObject(i)
          LocalGradientMask(
            id = m.optString("id", "mask_$i"),
            isRadial = m.optBoolean("isRadial", false),
            startX = m.optDouble("startX", 0.5).toFloat(),
            startY = m.optDouble("startY", 0.2).toFloat(),
            endX = m.optDouble("endX", 0.5).toFloat(),
            endY = m.optDouble("endY", 0.8).toFloat(),
            radius = m.optDouble("radius", 0.45).toFloat(),
            feather = m.optDouble("feather", 0.4).toFloat(),
            exposure = m.optDouble("exposure", 0.0).toFloat(),
            contrast = m.optDouble("contrast", 0.0).toFloat(),
            saturation = m.optDouble("saturation", 0.0).toFloat(),
            invert = m.optBoolean("invert", false),
          )
        }
      } else emptyList()

    return OpticalGradeState(
      masterCurve = readCurve("masterCurve"),
      redCurve = readCurve("redCurve"),
      greenCurve = readCurve("greenCurve"),
      blueCurve = readCurve("blueCurve"),
      exposure = o.optDouble("exposure", 0.0).toFloat(),
      contrast = o.optDouble("contrast", 0.0).toFloat(),
      shadows = o.optDouble("shadows", 0.0).toFloat(),
      highlights = o.optDouble("highlights", 0.0).toFloat(),
      blacks = o.optDouble("blacks", 0.0).toFloat(),
      whites = o.optDouble("whites", 0.0).toFloat(),
      temperature = o.optDouble("temperature", 0.0).toFloat(),
      tint = o.optDouble("tint", 0.0).toFloat(),
      vibrance = o.optDouble("vibrance", 0.0).toFloat(),
      saturation = o.optDouble("saturation", 0.0).toFloat(),
      clarity = o.optDouble("clarity", 0.0).toFloat(),
      texture = o.optDouble("texture", 0.0).toFloat(),
      dehaze = o.optDouble("dehaze", 0.0).toFloat(),
      noiseReduction = o.optDouble("noiseReduction", 0.0).toFloat(),
      chromaticAberration = o.optDouble("chromaticAberration", 0.0).toFloat(),
      sharpness = o.optDouble("sharpness", 0.0).toFloat(),
      halftone = o.optDouble("halftone", 0.0).toFloat(),
      dotSize = o.optDouble("dotSize", 8.0).toFloat(),
      threshold = o.optDouble("threshold", 0.0).toFloat(),
      thresholdLevel = o.optDouble("thresholdLevel", 128.0).toFloat(),
      gradientMapMix = o.optDouble("gradientMapMix", 0.0).toFloat(),
      darkArgb = o.optInt("darkArgb", 0xFF180E29.toInt()),
      midArgb = o.optInt("midArgb", 0xFF9B425E.toInt()),
      lightArgb = o.optInt("lightArgb", 0xFFF3D8A0.toInt()),
      grainAmount = o.optDouble("grainAmount", 0.0).toFloat(),
      vignetteAmount = o.optDouble("vignetteAmount", 0.0).toFloat(),
      lutName = if (o.isNull("lutName")) null else o.optString("lutName").ifBlank { null },
      lutSize = o.optInt("lutSize", 0),
      lutDataFlatRgb = lutData,
      lutMix = o.optDouble("lutMix", 100.0).toFloat(),
      localMasks = localMasks,
    )
  }

  fun encodeSorcery(s: TypographicSorceryState): JSONObject {
    val lettersObj = JSONObject()
    s.perGrapheme.forEach { (idx, ov) ->
      lettersObj.put(
        idx.toString(),
        JSONObject()
          .put("offsetX", ov.offsetX.toDouble())
          .put("offsetY", ov.offsetY.toDouble())
          .put("angleDeg", ov.angleDeg.toDouble())
          .put("scalePercent", ov.scalePercent.toDouble())
          .put("opacityPercent", ov.opacityPercent.toDouble())
          .put("colorArgb", ov.colorArgb ?: JSONObject.NULL),
      )
    }
    return JSONObject()
      .put("pathMode", s.pathMode.name)
      .put("bendDeg", s.bendDeg.toDouble())
      .put("radiusPx", s.radiusPx.toDouble())
      .put("waveCycles", s.waveCycles)
      .put("letterTiltDeg", s.letterTiltDeg.toDouble())
      .put("stretchPercent", s.stretchPercent.toDouble())
      .put("slantDeg", s.slantDeg.toDouble())
      .put("perGrapheme", lettersObj)
  }

  fun decodeSorcery(o: JSONObject): TypographicSorceryState {
    val lettersObj = o.optJSONObject("perGrapheme")
    val map = buildMap {
      if (lettersObj != null) {
        val keys = lettersObj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val idx = k.toIntOrNull() ?: continue
          val ov = lettersObj.getJSONObject(k)
          put(
            idx,
            GraphemeOverride(
              offsetX = ov.optDouble("offsetX", 0.0).toFloat(),
              offsetY = ov.optDouble("offsetY", 0.0).toFloat(),
              angleDeg = ov.optDouble("angleDeg", 0.0).toFloat(),
              scalePercent = ov.optDouble("scalePercent", 100.0).toFloat(),
              opacityPercent = ov.optDouble("opacityPercent", 100.0).toFloat(),
              colorArgb = if (ov.isNull("colorArgb")) null else ov.optInt("colorArgb"),
            ),
          )
        }
      }
    }
    return TypographicSorceryState(
      pathMode = TextPathMode.fromLegacy(o.optString("pathMode", "STRAIGHT")),
      bendDeg = o.optDouble("bendDeg", 100.0).toFloat(),
      radiusPx = o.optDouble("radiusPx", 250.0).toFloat().coerceAtLeast(10f),
      waveCycles = o.optInt("waveCycles", 1).coerceIn(1, 12),
      letterTiltDeg = o.optDouble("letterTiltDeg", 0.0).toFloat(),
      stretchPercent = o.optDouble("stretchPercent", 100.0).toFloat().coerceIn(20f, 300f),
      slantDeg = o.optDouble("slantDeg", 0.0).toFloat().coerceIn(-60f, 60f),
      perGrapheme = map,
    )
  }

  private fun decodeColorSlots(obj: JSONObject?): Map<String, Int> {
    if (obj == null) return emptyMap()
    return buildMap {
      val keys = obj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        put(k, obj.optInt(k, 0))
      }
    }
  }

  private fun collectUnknownFields(root: JSONObject, known: Set<String>): JSONObject? {
    val extras = JSONObject()
    val keys = root.keys()
    while (keys.hasNext()) {
      val key = keys.next()
      if (!known.contains(key)) {
        extras.put(key, root.get(key))
      }
    }
    return if (extras.length() > 0) extras else null
  }

  private fun mergeExtras(existing: String?, detected: JSONObject?): String? {
    if (existing.isNullOrBlank() && detected == null) return null
    val merged = if (!existing.isNullOrBlank()) JSONObject(existing) else JSONObject()
    if (detected != null) {
      val keys = detected.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        merged.put(k, detected.get(k))
      }
    }
    return if (merged.length() > 0) merged.toString() else null
  }

  fun sanitizeFileName(raw: String, ext: String = "png"): String {
    val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_')
    val base = cleaned.ifEmpty { "Callilathe_Composition" }
    val suffix = ".$ext"
    return if (base.endsWith(suffix, ignoreCase = true)) base else "$base$suffix"
  }
}
