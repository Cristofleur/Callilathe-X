package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

/**
 * Atomic JSON codec + safe bounded `.cube` LUT validation for M3 Darkroom Supreme.
 * Keeps full compatibility with OpticalGradeState and portable finish presets.
 */
object DarkroomSupremeCodec {

  const val MAX_CUBE_BYTES = 4 * 1024 * 1024 // 4 MB safety ceiling
  const val MAX_CUBE_GRID = 65               // standard max 3D LUT dimension

  fun validateAndParseCubeLut(rawText: String): Result<Triple<Int, List<Float>, String>> =
    runCatching {
      require(rawText.toByteArray(Charsets.UTF_8).size <= MAX_CUBE_BYTES) {
        "LUT exceeds ${MAX_CUBE_BYTES / (1024 * 1024)} MB safety limit."
      }
      var size = 0
      var title = "Imported LUT"
      var domainMin = floatArrayOf(0f, 0f, 0f)
      var domainMax = floatArrayOf(1f, 1f, 1f)
      val data = ArrayList<Float>()

      rawText.lineSequence().forEach { rawLine ->
        val line = rawLine.substringBefore('#').trim()
        if (line.isEmpty()) return@forEach
        when {
          line.startsWith("TITLE", ignoreCase = true) -> {
            title = line.substringAfter(' ').trim().trim('"').take(48).ifEmpty { title }
          }
          line.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
            size = line.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull()
              ?: error("Invalid LUT_3D_SIZE directive.")
            require(size in 2..MAX_CUBE_GRID) {
              "LUT_3D_SIZE ($size) must be between 2 and $MAX_CUBE_GRID."
            }
          }
          line.startsWith("LUT_1D_SIZE", ignoreCase = true) -> {
            error("1D .cube LUTs are not supported yet; supply a 3D .cube LUT.")
          }
          line.startsWith("DOMAIN_MIN", ignoreCase = true) -> {
            val parts = line.split(Regex("\\s+"))
            if (parts.size >= 4) {
              domainMin = floatArrayOf(
                parts[1].toFloatOrNull() ?: 0f,
                parts[2].toFloatOrNull() ?: 0f,
                parts[3].toFloatOrNull() ?: 0f,
              )
            }
          }
          line.startsWith("DOMAIN_MAX", ignoreCase = true) -> {
            val parts = line.split(Regex("\\s+"))
            if (parts.size >= 4) {
              domainMax = floatArrayOf(
                parts[1].toFloatOrNull() ?: 1f,
                parts[2].toFloatOrNull() ?: 1f,
                parts[3].toFloatOrNull() ?: 1f,
              )
            }
          }
          line.first().isDigit() || line.first() == '-' || line.first() == '.' -> {
            val parts = line.split(Regex("\\s+"))
            require(parts.size >= 3) { "Malformed RGB row in .cube LUT: $line" }
            val r = parts[0].toFloatOrNull() ?: error("Non-numeric LUT value: ${parts[0]}")
            val g = parts[1].toFloatOrNull() ?: error("Non-numeric LUT value: ${parts[1]}")
            val b = parts[2].toFloatOrNull() ?: error("Non-numeric LUT value: ${parts[2]}")
            require(r.isFinite() && g.isFinite() && b.isFinite()) { "Non-finite LUT value encountered." }
            val nr = ((r - domainMin[0]) / max(0.0001f, domainMax[0] - domainMin[0])).coerceIn(0f, 1f)
            val ng = ((g - domainMin[1]) / max(0.0001f, domainMax[1] - domainMin[1])).coerceIn(0f, 1f)
            val nb = ((b - domainMin[2]) / max(0.0001f, domainMax[2] - domainMin[2])).coerceIn(0f, 1f)
            data.add(nr)
            data.add(ng)
            data.add(nb)
          }
        }
      }
      require(size >= 2) { "Missing LUT_3D_SIZE header." }
      val expected = size * size * size * 3
      require(data.size == expected) {
        "Expected $expected float entries for size $size, found ${data.size}."
      }
      Triple(size, data, title)
    }

  fun encodeSession(session: DarkroomSession): String {
    val o = JSONObject()
    o.put("schema", 1)
    o.put("id", session.id)
    o.put("title", session.title)
    o.put("notes", session.notes)
    o.put("selectedNegativeId", session.selectedNegativeId ?: JSONObject.NULL)
    o.put("compareNegativeId", session.compareNegativeId ?: JSONObject.NULL)
    o.put("createdAtMs", session.createdAtMs)
    o.put("updatedAtMs", session.updatedAtMs)
    val negArr = JSONArray()
    session.negatives.forEach { negArr.put(encodeNegative(it)) }
    o.put("negatives", negArr)
    val finArr = JSONArray()
    session.finishes.forEach { finArr.put(encodeFinish(it)) }
    o.put("finishes", finArr)
    return o.toString()
  }

  fun decodeSession(json: String): Result<DarkroomSession> =
    runCatching {
      val o = JSONObject(json)
      val negArr = o.optJSONArray("negatives") ?: JSONArray()
      val finArr = o.optJSONArray("finishes") ?: JSONArray()
      DarkroomSession(
        id = o.optString("id"),
        title = o.optString("title", "Portrait Session"),
        notes = o.optString("notes", ""),
        negatives = (0 until negArr.length()).map { decodeNegative(negArr.getJSONObject(it)) },
        selectedNegativeId = o.optString("selectedNegativeId").takeIf { it.isNotEmpty() && it != "null" },
        compareNegativeId = o.optString("compareNegativeId").takeIf { it.isNotEmpty() && it != "null" },
        finishes = (0 until finArr.length()).map { decodeFinish(finArr.getJSONObject(it)) },
        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
      )
    }

  fun encodeFinish(finish: PhotoFinishPreset): JSONObject {
    val o = JSONObject()
    o.put("id", finish.id)
    o.put("name", finish.name)
    o.put("description", finish.description)
    o.put("createdAtMs", finish.createdAtMs)
    o.put("effects", JSONArray().apply { finish.effects.forEach { put(encodeEffectNode(it)) } })
    o.put("colorGrade", encodeThreeWay(finish.colorGrade))
    o.put("masterCurve", encodeCurve(finish.masterCurve))
    o.put("lutName", finish.lutName ?: JSONObject.NULL)
    o.put("lutSize", finish.lutSize)
    o.put("lutDataFlatRgb", JSONArray(finish.lutDataFlatRgb.map { it.toDouble() }))
    return o
  }

  fun decodeFinish(o: JSONObject): PhotoFinishPreset {
    val effArr = o.optJSONArray("effects") ?: JSONArray()
    val lutArr = o.optJSONArray("lutDataFlatRgb") ?: JSONArray()
    return PhotoFinishPreset(
      id = o.optString("id").ifEmpty { java.util.UUID.randomUUID().toString() },
      name = o.optString("name", "Untitled Finish"),
      description = o.optString("description", ""),
      effects = (0 until effArr.length()).map { decodeEffectNode(effArr.getJSONObject(it)) },
      colorGrade = o.optJSONObject("colorGrade")?.let(::decodeThreeWay) ?: ThreeWayColorGrade(),
      masterCurve = o.optJSONArray("masterCurve")?.let(::decodeCurve) ?: OpticalGradeState.defaultCurve(),
      lutName = o.optString("lutName").takeIf { it.isNotEmpty() && it != "null" },
      lutSize = o.optInt("lutSize", 0),
      lutDataFlatRgb = (0 until lutArr.length()).map { lutArr.optDouble(it, 0.0).toFloat() },
      createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
    )
  }

  fun encodeFinishPortableJson(finish: PhotoFinishPreset): String {
    val wrapper = JSONObject()
    wrapper.put("format", "callilathe-photo-finish-m3")
    wrapper.put("version", 1)
    wrapper.put("finish", encodeFinish(finish))
    return wrapper.toString(2)
  }

  fun decodeFinishPortableJson(raw: String): Result<PhotoFinishPreset> =
    runCatching {
      val o = JSONObject(raw)
      val payload = o.optJSONObject("finish") ?: o
      decodeFinish(payload)
    }

  private fun encodeNegative(n: NegativeAsset): JSONObject {
    val o = JSONObject()
    o.put("id", n.id)
    o.put("displayName", n.displayName)
    o.put("assetSha256", n.assetSha256)
    o.put("groupLabel", n.groupLabel)
    o.put("rating", n.rating)
    o.put("flag", n.flag.name)
    o.put("isReference", n.isReference)
    o.put("linkedEyeNormX", n.linkedEyeNormX.toDouble())
    o.put("linkedEyeNormY", n.linkedEyeNormY.toDouble())
    o.put("metadata", encodeMetadata(n.metadata))
    o.put("recipe", encodeRecipe(n.recipe))
    o.put("lastAcceptedRevisionId", n.lastAcceptedRevisionId ?: JSONObject.NULL)
    o.put("createdAtMs", n.createdAtMs)
    o.put("updatedAtMs", n.updatedAtMs)
    val histArr = JSONArray()
    n.history.forEach { h ->
      histArr.put(
        JSONObject()
          .put("id", h.id)
          .put("label", h.label)
          .put("timestampMs", h.timestampMs)
          .put("recipe", encodeRecipe(h.recipe)),
      )
    }
    o.put("history", histArr)
    return o
  }

  private fun decodeNegative(o: JSONObject): NegativeAsset {
    val histArr = o.optJSONArray("history") ?: JSONArray()
    return NegativeAsset(
      id = o.optString("id"),
      displayName = o.optString("displayName", "Frame"),
      assetSha256 = o.optString("assetSha256"),
      groupLabel = o.optString("groupLabel", "Sitting A"),
      rating = o.optInt("rating", 0).coerceIn(0, 5),
      flag = runCatching { NegativeFlag.valueOf(o.optString("flag")) }.getOrDefault(NegativeFlag.NONE),
      isReference = o.optBoolean("isReference", false),
      linkedEyeNormX = o.optDouble("linkedEyeNormX", 0.5).toFloat(),
      linkedEyeNormY = o.optDouble("linkedEyeNormY", 0.38).toFloat(),
      metadata = o.optJSONObject("metadata")?.let(::decodeMetadata) ?: NegativeMetadata(),
      recipe = o.optJSONObject("recipe")?.let(::decodeRecipe) ?: DarkroomDevelopRecipe(),
      history = (0 until histArr.length()).map { idx ->
        val ho = histArr.getJSONObject(idx)
        NegativeHistoryEntry(
          id = ho.optString("id"),
          label = ho.optString("label", "Revision"),
          timestampMs = ho.optLong("timestampMs", 0L),
          recipe = ho.optJSONObject("recipe")?.let(::decodeRecipe) ?: DarkroomDevelopRecipe(),
        )
      },
      lastAcceptedRevisionId = o.optString("lastAcceptedRevisionId").takeIf { it.isNotEmpty() && it != "null" },
      createdAtMs = o.optLong("createdAtMs", 0L),
      updatedAtMs = o.optLong("updatedAtMs", 0L),
    )
  }

  private fun encodeMetadata(m: NegativeMetadata): JSONObject =
    JSONObject()
      .put("mimeType", m.mimeType)
      .put("originalFileName", m.originalFileName)
      .put("byteSize", m.byteSize)
      .put("widthPx", m.widthPx)
      .put("heightPx", m.heightPx)
      .put("exifOrientation", m.exifOrientation)
      .put("cameraMake", m.cameraMake ?: JSONObject.NULL)
      .put("cameraModel", m.cameraModel ?: JSONObject.NULL)
      .put("lensModel", m.lensModel ?: JSONObject.NULL)
      .put("focalLengthMm", m.focalLengthMm ?: JSONObject.NULL)
      .put("aperture", m.aperture ?: JSONObject.NULL)
      .put("shutterSpeed", m.shutterSpeed ?: JSONObject.NULL)
      .put("isoSpeed", m.isoSpeed ?: JSONObject.NULL)
      .put("dateTaken", m.dateTaken ?: JSONObject.NULL)
      .put("colorSpaceLabel", m.colorSpaceLabel ?: JSONObject.NULL)
      .put("decodeStatus", m.decodeStatus.name)
      .put("decodeDetail", m.decodeDetail)

  private fun decodeMetadata(o: JSONObject): NegativeMetadata {
    fun s(key: String): String? = o.optString(key).takeIf { it.isNotEmpty() && it != "null" }
    val status = runCatching { PhotoRawDecodeStatus.valueOf(o.optString("decodeStatus")) }
      .getOrDefault(PhotoRawDecodeStatus.STANDARD_RASTER)
    return NegativeMetadata(
      mimeType = o.optString("mimeType", "image/jpeg"),
      originalFileName = o.optString("originalFileName", "negative.jpg"),
      byteSize = o.optLong("byteSize", 0L),
      widthPx = o.optInt("widthPx", 0),
      heightPx = o.optInt("heightPx", 0),
      exifOrientation = o.optInt("exifOrientation", 1),
      cameraMake = s("cameraMake"),
      cameraModel = s("cameraModel"),
      lensModel = s("lensModel"),
      focalLengthMm = s("focalLengthMm"),
      aperture = s("aperture"),
      shutterSpeed = s("shutterSpeed"),
      isoSpeed = s("isoSpeed"),
      dateTaken = s("dateTaken"),
      colorSpaceLabel = s("colorSpaceLabel"),
      decodeStatus = status,
      decodeDetail = o.optString("decodeDetail", status.note),
    )
  }

  fun encodeRecipe(r: DarkroomDevelopRecipe): JSONObject {
    val o = JSONObject()
    o.put("grade", encodeGrade(r.grade))
    o.put("parametricTone", encodeParametric(r.parametricTone))
    o.put("threeWayGrade", encodeThreeWay(r.threeWayGrade))
    o.put("colorRanges", JSONArray().apply { r.colorRanges.forEach { put(encodeColorRange(it)) } })
    o.put("composableMasks", JSONArray().apply { r.composableMasks.forEach { put(encodeMaskNode(it)) } })
    o.put("protectedPins", JSONArray().apply { r.protectedPins.forEach { put(encodePin(it)) } })
    o.put("dodgeBurnStrokes", JSONArray().apply { r.dodgeBurnStrokes.forEach { put(encodeDodgeBurn(it)) } })
    o.put("healCloneStrokes", JSONArray().apply { r.healCloneStrokes.forEach { put(encodeHealClone(it)) } })
    o.put("detail", encodeDetail(r.detail))
    o.put("geometry", encodeGeometry(r.geometry))
    o.put("effectStack", JSONArray().apply { r.effectStack.forEach { put(encodeEffectNode(it)) } })
    o.put(
      "crop",
      JSONObject()
        .put("l", r.crop.left.toDouble())
        .put("t", r.crop.top.toDouble())
        .put("r", r.crop.right.toDouble())
        .put("b", r.crop.bottom.toDouble()),
    )
    o.put("activeLutName", r.activeLutName ?: JSONObject.NULL)
    o.put("activeLutSize", r.activeLutSize)
    o.put("activeLutFlatRgb", JSONArray(r.activeLutFlatRgb.map { it.toDouble() }))
    return o
  }

  fun decodeRecipe(o: JSONObject): DarkroomDevelopRecipe {
    val ranges = o.optJSONArray("colorRanges") ?: JSONArray()
    val masks = o.optJSONArray("composableMasks") ?: JSONArray()
    val pins = o.optJSONArray("protectedPins") ?: JSONArray()
    val dbs = o.optJSONArray("dodgeBurnStrokes") ?: JSONArray()
    val hcs = o.optJSONArray("healCloneStrokes") ?: JSONArray()
    val effs = o.optJSONArray("effectStack") ?: JSONArray()
    val lutArr = o.optJSONArray("activeLutFlatRgb") ?: JSONArray()
    val cropObj = o.optJSONObject("crop")
    return DarkroomDevelopRecipe(
      grade = o.optJSONObject("grade")?.let(::decodeGrade) ?: OpticalGradeState(),
      parametricTone = o.optJSONObject("parametricTone")?.let(::decodeParametric) ?: ParametricToneBands(),
      threeWayGrade = o.optJSONObject("threeWayGrade")?.let(::decodeThreeWay) ?: ThreeWayColorGrade(),
      colorRanges = (0 until ranges.length()).map { decodeColorRange(ranges.getJSONObject(it)) },
      composableMasks = (0 until masks.length()).map { decodeMaskNode(masks.getJSONObject(it)) },
      protectedPins = (0 until pins.length()).map { decodePin(pins.getJSONObject(it)) },
      dodgeBurnStrokes = (0 until dbs.length()).map { decodeDodgeBurn(dbs.getJSONObject(it)) },
      healCloneStrokes = (0 until hcs.length()).map { decodeHealClone(hcs.getJSONObject(it)) },
      detail = o.optJSONObject("detail")?.let(::decodeDetail) ?: DetailCorrectionParams(),
      geometry = o.optJSONObject("geometry")?.let(::decodeGeometry) ?: GeometryCorrectionParams(),
      effectStack = (0 until effs.length()).map { decodeEffectNode(effs.getJSONObject(it)) },
      crop = if (cropObj != null) {
        CropInsets(
          left = cropObj.optDouble("l", 0.0).toFloat(),
          top = cropObj.optDouble("t", 0.0).toFloat(),
          right = cropObj.optDouble("r", 0.0).toFloat(),
          bottom = cropObj.optDouble("b", 0.0).toFloat(),
        ).clamped()
      } else CropInsets(),
      activeLutName = o.optString("activeLutName").takeIf { it.isNotEmpty() && it != "null" },
      activeLutSize = o.optInt("activeLutSize", 0),
      activeLutFlatRgb = (0 until lutArr.length()).map { lutArr.optDouble(it, 0.0).toFloat() },
    )
  }

  private fun encodeGrade(g: OpticalGradeState): JSONObject =
    JSONObject()
      .put("masterCurve", encodeCurve(g.masterCurve))
      .put("redCurve", encodeCurve(g.redCurve))
      .put("greenCurve", encodeCurve(g.greenCurve))
      .put("blueCurve", encodeCurve(g.blueCurve))
      .put("exposure", g.exposure.toDouble())
      .put("contrast", g.contrast.toDouble())
      .put("shadows", g.shadows.toDouble())
      .put("highlights", g.highlights.toDouble())
      .put("blacks", g.blacks.toDouble())
      .put("whites", g.whites.toDouble())
      .put("temperature", g.temperature.toDouble())
      .put("tint", g.tint.toDouble())
      .put("vibrance", g.vibrance.toDouble())
      .put("saturation", g.saturation.toDouble())
      .put("clarity", g.clarity.toDouble())
      .put("texture", g.texture.toDouble())
      .put("dehaze", g.dehaze.toDouble())
      .put("noiseReduction", g.noiseReduction.toDouble())
      .put("chromaticAberration", g.chromaticAberration.toDouble())
      .put("sharpness", g.sharpness.toDouble())
      .put("grainAmount", g.grainAmount.toDouble())
      .put("vignetteAmount", g.vignetteAmount.toDouble())
      .put("lutMix", g.lutMix.toDouble())

  private fun decodeGrade(o: JSONObject): OpticalGradeState =
    OpticalGradeState(
      masterCurve = o.optJSONArray("masterCurve")?.let(::decodeCurve) ?: OpticalGradeState.defaultCurve(),
      redCurve = o.optJSONArray("redCurve")?.let(::decodeCurve) ?: OpticalGradeState.defaultCurve(),
      greenCurve = o.optJSONArray("greenCurve")?.let(::decodeCurve) ?: OpticalGradeState.defaultCurve(),
      blueCurve = o.optJSONArray("blueCurve")?.let(::decodeCurve) ?: OpticalGradeState.defaultCurve(),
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
      grainAmount = o.optDouble("grainAmount", 0.0).toFloat(),
      vignetteAmount = o.optDouble("vignetteAmount", 0.0).toFloat(),
      lutMix = o.optDouble("lutMix", 100.0).toFloat(),
    )

  private fun encodeCurve(pts: List<CurvePoint>): JSONArray =
    JSONArray().apply {
      pts.forEach { put(JSONObject().put("x", it.x.toDouble()).put("y", it.y.toDouble())) }
    }

  private fun decodeCurve(arr: JSONArray): List<CurvePoint> =
    (0 until arr.length()).map {
      val po = arr.getJSONObject(it)
      CurvePoint(po.optDouble("x", 0.0).toFloat(), po.optDouble("y", 0.0).toFloat())
    }.ifEmpty { OpticalGradeState.defaultCurve() }

  private fun encodeParametric(p: ParametricToneBands): JSONObject =
    JSONObject()
      .put("blacks", p.blacksBand.toDouble())
      .put("shadows", p.shadowsBand.toDouble())
      .put("midtones", p.midtonesBand.toDouble())
      .put("highlights", p.highlightsBand.toDouble())
      .put("whites", p.whitesBand.toDouble())
      .put("shadowSplit", p.shadowSplit.toDouble())
      .put("midSplit", p.midSplit.toDouble())
      .put("highlightSplit", p.highlightSplit.toDouble())

  private fun decodeParametric(o: JSONObject): ParametricToneBands =
    ParametricToneBands(
      blacksBand = o.optDouble("blacks", 0.0).toFloat(),
      shadowsBand = o.optDouble("shadows", 0.0).toFloat(),
      midtonesBand = o.optDouble("midtones", 0.0).toFloat(),
      highlightsBand = o.optDouble("highlights", 0.0).toFloat(),
      whitesBand = o.optDouble("whites", 0.0).toFloat(),
      shadowSplit = o.optDouble("shadowSplit", 0.25).toFloat(),
      midSplit = o.optDouble("midSplit", 0.50).toFloat(),
      highlightSplit = o.optDouble("highlightSplit", 0.75).toFloat(),
    )

  private fun encodeWheel(v: ColorWheelVector): JSONObject =
    JSONObject().put("r", v.r.toDouble()).put("g", v.g.toDouble()).put("b", v.b.toDouble()).put("luma", v.luma.toDouble())

  private fun decodeWheel(o: JSONObject): ColorWheelVector =
    ColorWheelVector(
      r = o.optDouble("r", 0.0).toFloat(),
      g = o.optDouble("g", 0.0).toFloat(),
      b = o.optDouble("b", 0.0).toFloat(),
      luma = o.optDouble("luma", 0.0).toFloat(),
    )

  private fun encodeThreeWay(t: ThreeWayColorGrade): JSONObject =
    JSONObject()
      .put("lift", encodeWheel(t.shadowsLift))
      .put("gamma", encodeWheel(t.midtonesGamma))
      .put("gain", encodeWheel(t.highlightsGain))
      .put("balance", t.balance.toDouble())
      .put("blending", t.blending.toDouble())
      .put("protectHighlights", t.protectHighlights)

  private fun decodeThreeWay(o: JSONObject): ThreeWayColorGrade =
    ThreeWayColorGrade(
      shadowsLift = o.optJSONObject("lift")?.let(::decodeWheel) ?: ColorWheelVector(),
      midtonesGamma = o.optJSONObject("gamma")?.let(::decodeWheel) ?: ColorWheelVector(),
      highlightsGain = o.optJSONObject("gain")?.let(::decodeWheel) ?: ColorWheelVector(),
      balance = o.optDouble("balance", 0.0).toFloat(),
      blending = o.optDouble("blending", 50.0).toFloat(),
      protectHighlights = o.optBoolean("protectHighlights", true),
    )

  private fun encodeColorRange(c: ColorRangeSelection): JSONObject =
    JSONObject()
      .put("id", c.id)
      .put("name", c.name)
      .put("enabled", c.enabled)
      .put("centerHueDeg", c.centerHueDeg.toDouble())
      .put("centerSat", c.centerSat.toDouble())
      .put("centerLum", c.centerLum.toDouble())
      .put("hueBandwidthDeg", c.hueBandwidthDeg.toDouble())
      .put("satBandwidth", c.satBandwidth.toDouble())
      .put("lumBandwidth", c.lumBandwidth.toDouble())
      .put("falloff", c.falloff.toDouble())
      .put("hueShiftDeg", c.hueShiftDeg.toDouble())
      .put("satShift", c.satShift.toDouble())
      .put("lumShift", c.lumShift.toDouble())
      .put("preserveSpeculars", c.preserveSpeculars)
      .put("regionMaskNodes", JSONArray().apply { c.regionMaskNodes.forEach { put(encodeMaskNode(it)) } })
      .put("protectedRegions", JSONArray().apply { c.protectedRegions.forEach { put(encodePin(it)) } })

  private fun decodeColorRange(o: JSONObject): ColorRangeSelection {
    val mn = o.optJSONArray("regionMaskNodes") ?: JSONArray()
    val pr = o.optJSONArray("protectedRegions") ?: JSONArray()
    return ColorRangeSelection(
      id = o.optString("id"),
      name = o.optString("name", "Color Range"),
      enabled = o.optBoolean("enabled", true),
      centerHueDeg = o.optDouble("centerHueDeg", 0.0).toFloat(),
      centerSat = o.optDouble("centerSat", 0.8).toFloat(),
      centerLum = o.optDouble("centerLum", 0.5).toFloat(),
      hueBandwidthDeg = o.optDouble("hueBandwidthDeg", 26.0).toFloat(),
      satBandwidth = o.optDouble("satBandwidth", 0.55).toFloat(),
      lumBandwidth = o.optDouble("lumBandwidth", 0.65).toFloat(),
      falloff = o.optDouble("falloff", 0.35).toFloat(),
      hueShiftDeg = o.optDouble("hueShiftDeg", 0.0).toFloat(),
      satShift = o.optDouble("satShift", 0.0).toFloat(),
      lumShift = o.optDouble("lumShift", 0.0).toFloat(),
      preserveSpeculars = o.optBoolean("preserveSpeculars", true),
      regionMaskNodes = (0 until mn.length()).map { decodeMaskNode(mn.getJSONObject(it)) },
      protectedRegions = (0 until pr.length()).map { decodePin(pr.getJSONObject(it)) },
    )
  }

  private fun encodePts(pts: List<NormalizedPoint>): JSONArray =
    JSONArray().apply { pts.forEach { put(JSONObject().put("x", it.x.toDouble()).put("y", it.y.toDouble())) } }

  private fun decodePts(arr: JSONArray?): List<NormalizedPoint> =
    if (arr == null) emptyList() else (0 until arr.length()).map {
      val p = arr.getJSONObject(it)
      NormalizedPoint(p.optDouble("x", 0.0).toFloat(), p.optDouble("y", 0.0).toFloat())
    }

  private fun encodeMaskNode(m: ComposableMaskNode): JSONObject =
    JSONObject()
      .put("id", m.id)
      .put("name", m.name)
      .put("kind", m.kind.name)
      .put("combineOp", m.combineOp.name)
      .put("invert", m.invert)
      .put("enabled", m.enabled)
      .put("feather", m.feather.toDouble())
      .put("density", m.density.toDouble())
      .put("brushPoints", encodePts(m.brushPoints))
      .put("brushRadius", m.brushRadius.toDouble())
      .put("polygonPoints", encodePts(m.polygonPoints))
      .put("gradStartX", m.gradStartX.toDouble())
      .put("gradStartY", m.gradStartY.toDouble())
      .put("gradEndX", m.gradEndX.toDouble())
      .put("gradEndY", m.gradEndY.toDouble())
      .put("isRadial", m.isRadial)
      .put("radialRadius", m.radialRadius.toDouble())
      .put("hueCenterDeg", m.hueCenterDeg.toDouble())
      .put("hueWidthDeg", m.hueWidthDeg.toDouble())
      .put("satMin", m.satMin.toDouble())
      .put("lumMin", m.lumMin.toDouble())
      .put("lumMax", m.lumMax.toDouble())
      .put("falloff", m.falloff.toDouble())

  private fun decodeMaskNode(o: JSONObject): ComposableMaskNode =
    ComposableMaskNode(
      id = o.optString("id"),
      name = o.optString("name", "Mask"),
      kind = runCatching { ComposableMaskKind.valueOf(o.optString("kind")) }.getOrDefault(ComposableMaskKind.POLYGON),
      combineOp = runCatching { MaskCombineOp.valueOf(o.optString("combineOp")) }.getOrDefault(MaskCombineOp.UNION),
      invert = o.optBoolean("invert", false),
      enabled = o.optBoolean("enabled", true),
      feather = o.optDouble("feather", 0.08).toFloat(),
      density = o.optDouble("density", 1.0).toFloat(),
      brushPoints = decodePts(o.optJSONArray("brushPoints")),
      brushRadius = o.optDouble("brushRadius", 0.06).toFloat(),
      polygonPoints = decodePts(o.optJSONArray("polygonPoints")),
      gradStartX = o.optDouble("gradStartX", 0.5).toFloat(),
      gradStartY = o.optDouble("gradStartY", 0.0).toFloat(),
      gradEndX = o.optDouble("gradEndX", 0.5).toFloat(),
      gradEndY = o.optDouble("gradEndY", 1.0).toFloat(),
      isRadial = o.optBoolean("isRadial", false),
      radialRadius = o.optDouble("radialRadius", 0.35).toFloat(),
      hueCenterDeg = o.optDouble("hueCenterDeg", 0.0).toFloat(),
      hueWidthDeg = o.optDouble("hueWidthDeg", 28.0).toFloat(),
      satMin = o.optDouble("satMin", 0.2).toFloat(),
      lumMin = o.optDouble("lumMin", 0.0).toFloat(),
      lumMax = o.optDouble("lumMax", 1.0).toFloat(),
      falloff = o.optDouble("falloff", 0.15).toFloat(),
    )

  private fun encodePin(p: ProtectedSamplePin): JSONObject =
    JSONObject()
      .put("id", p.id)
      .put("label", p.label)
      .put("normX", p.normX.toDouble())
      .put("normY", p.normY.toDouble())
      .put("radiusFraction", p.radiusFraction.toDouble())
      .put("baseRgbArgb", p.baseRgbArgb)
      .put("toleranceDeltaE", p.toleranceDeltaE.toDouble())

  private fun decodePin(o: JSONObject): ProtectedSamplePin =
    ProtectedSamplePin(
      id = o.optString("id"),
      label = o.optString("label", "Protected"),
      normX = o.optDouble("normX", 0.5).toFloat(),
      normY = o.optDouble("normY", 0.5).toFloat(),
      radiusFraction = o.optDouble("radiusFraction", 0.06).toFloat(),
      baseRgbArgb = o.optInt("baseRgbArgb", 0xFF808080.toInt()),
      toleranceDeltaE = o.optDouble("toleranceDeltaE", 8.0).toFloat(),
    )

  private fun encodeDodgeBurn(d: DodgeBurnStroke): JSONObject =
    JSONObject()
      .put("id", d.id)
      .put("isDodge", d.isDodge)
      .put("exposureEV", d.exposureEV.toDouble())
      .put("targetRange", d.targetRange.name)
      .put("diameterFraction", d.diameterFraction.toDouble())
      .put("softness", d.softness.toDouble())
      .put("points", encodePts(d.points))
      .put("enabled", d.enabled)

  private fun decodeDodgeBurn(o: JSONObject): DodgeBurnStroke =
    DodgeBurnStroke(
      id = o.optString("id"),
      isDodge = o.optBoolean("isDodge", true),
      exposureEV = o.optDouble("exposureEV", 0.35).toFloat(),
      targetRange = runCatching { TonalTargetRange.valueOf(o.optString("targetRange")) }.getOrDefault(TonalTargetRange.MIDTONES),
      diameterFraction = o.optDouble("diameterFraction", 0.06).toFloat(),
      softness = o.optDouble("softness", 0.7).toFloat(),
      points = decodePts(o.optJSONArray("points")),
      enabled = o.optBoolean("enabled", true),
    )

  private fun encodeHealClone(h: DarkroomRetouchStroke): JSONObject =
    JSONObject()
      .put("id", h.id)
      .put("mode", h.mode.name)
      .put("sourceNormX", h.sourceNormX?.toDouble() ?: JSONObject.NULL)
      .put("sourceNormY", h.sourceNormY?.toDouble() ?: JSONObject.NULL)
      .put("destPoints", encodePts(h.destPoints))
      .put("diameterFraction", h.diameterFraction.toDouble())
      .put("softness", h.softness.toDouble())
      .put("opacity", h.opacity.toDouble())
      .put("enabled", h.enabled)

  private fun decodeHealClone(o: JSONObject): DarkroomRetouchStroke =
    DarkroomRetouchStroke(
      id = o.optString("id"),
      mode = runCatching { RetouchToolMode.valueOf(o.optString("mode")) }.getOrDefault(RetouchToolMode.HEAL),
      sourceNormX = if (o.isNull("sourceNormX")) null else o.optDouble("sourceNormX").toFloat(),
      sourceNormY = if (o.isNull("sourceNormY")) null else o.optDouble("sourceNormY").toFloat(),
      destPoints = decodePts(o.optJSONArray("destPoints")),
      diameterFraction = o.optDouble("diameterFraction", 0.045).toFloat(),
      softness = o.optDouble("softness", 0.65).toFloat(),
      opacity = o.optDouble("opacity", 1.0).toFloat(),
      enabled = o.optBoolean("enabled", true),
    )

  private fun encodeDetail(d: DetailCorrectionParams): JSONObject =
    JSONObject()
      .put("textureAwareSharpen", d.textureAwareSharpen.toDouble())
      .put("sharpenRadius", d.sharpenRadius.toDouble())
      .put("sharpenThreshold", d.sharpenThreshold.toDouble())
      .put("broadDetail", d.broadDetail.toDouble())
      .put("fineDetail", d.fineDetail.toDouble())
      .put("lumaNR", d.lumaNoiseReduction.toDouble())
      .put("chromaNR", d.chromaNoiseReduction.toDouble())

  private fun decodeDetail(o: JSONObject): DetailCorrectionParams =
    DetailCorrectionParams(
      textureAwareSharpen = o.optDouble("textureAwareSharpen", 0.0).toFloat(),
      sharpenRadius = o.optDouble("sharpenRadius", 1.2).toFloat(),
      sharpenThreshold = o.optDouble("sharpenThreshold", 4.0).toFloat(),
      broadDetail = o.optDouble("broadDetail", 0.0).toFloat(),
      fineDetail = o.optDouble("fineDetail", 0.0).toFloat(),
      lumaNoiseReduction = o.optDouble("lumaNR", 0.0).toFloat(),
      chromaNoiseReduction = o.optDouble("chromaNR", 0.0).toFloat(),
    )

  private fun encodeGeometry(g: GeometryCorrectionParams): JSONObject =
    JSONObject()
      .put("horizonDeg", g.horizonDeg.toDouble())
      .put("perspectiveX", g.perspectiveX.toDouble())
      .put("perspectiveY", g.perspectiveY.toDouble())
      .put("autoCrop", g.autoCrop)

  private fun decodeGeometry(o: JSONObject): GeometryCorrectionParams =
    GeometryCorrectionParams(
      horizonDeg = o.optDouble("horizonDeg", 0.0).toFloat(),
      perspectiveX = o.optDouble("perspectiveX", 0.0).toFloat(),
      perspectiveY = o.optDouble("perspectiveY", 0.0).toFloat(),
      autoCrop = o.optBoolean("autoCrop", true),
    )

  private fun encodeEffectNode(e: OpticalEffectNode): JSONObject {
    val pObj = JSONObject()
    e.params.forEach { (k, v) -> pObj.put(k, v.toDouble()) }
    return JSONObject()
      .put("id", e.id)
      .put("kind", e.kind.name)
      .put("label", e.label)
      .put("enabled", e.enabled)
      .put("intensity", e.intensity.toDouble())
      .put("params", pObj)
  }

  private fun decodeEffectNode(o: JSONObject): OpticalEffectNode {
    val params = mutableMapOf<String, Float>()
    val po = o.optJSONObject("params")
    if (po != null) {
      po.keys().forEach { k -> params[k] = po.optDouble(k, 0.0).toFloat() }
    }
    val kind = runCatching { OpticalEffectKind.valueOf(o.optString("kind")) }.getOrDefault(OpticalEffectKind.GRAIN)
    return OpticalEffectNode(
      id = o.optString("id").ifEmpty { java.util.UUID.randomUUID().toString() },
      kind = kind,
      label = o.optString("label", kind.label),
      enabled = o.optBoolean("enabled", true),
      intensity = o.optDouble("intensity", 50.0).toFloat(),
      params = params,
    )
  }
}
