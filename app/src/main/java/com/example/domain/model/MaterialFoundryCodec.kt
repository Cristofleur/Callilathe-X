package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lossless JSON codec for M4 Material Foundry libraries, recipes, revisions,
 * shared lighting rigs, and per-layer live fill bindings.
 */
object MaterialFoundryCodec {

  private const val CURRENT_SCHEMA_VERSION = 1

  fun encodeLibrary(state: MaterialLibraryState): String = JSONObject().apply {
    put("version", CURRENT_SCHEMA_VERSION)
    put("activeRecipeId", state.activeRecipeId ?: "")
    put("sharedLight", encodeLightRig(state.sharedLight))
    put("recipes", JSONArray().apply {
      state.recipes.forEach { put(encodeRecipeObject(it)) }
    })
  }.toString()

  fun decodeLibrary(raw: String): Result<MaterialLibraryState> = runCatching {
    val o = JSONObject(raw)
    val recipesArr = o.optJSONArray("recipes") ?: JSONArray()
    val recipes = buildList {
      for (i in 0 until recipesArr.length()) {
        val ro = recipesArr.optJSONObject(i) ?: continue
        add(decodeRecipeObject(ro))
      }
    }
    MaterialLibraryState(
      version = o.optInt("version", CURRENT_SCHEMA_VERSION),
      activeRecipeId = o.optString("activeRecipeId", "").ifBlank { null },
      sharedLight = o.optJSONObject("sharedLight")?.let(::decodeLightRig) ?: SharedLightRig(),
      recipes = recipes,
    )
  }

  fun encodeRecipe(recipe: MaterialRecipe): String = encodeRecipeObject(recipe).toString()

  fun decodeRecipe(raw: String): Result<MaterialRecipe> = runCatching {
    decodeRecipeObject(JSONObject(raw))
  }

  fun encodeRecipeObject(r: MaterialRecipe): JSONObject = JSONObject().apply {
    put("schemaVersion", CURRENT_SCHEMA_VERSION)
    put("id", r.id)
    put("name", r.name)
    put("category", r.category.name)
    put("tags", JSONArray().apply { r.tags.forEach { put(it) } })
    put("texture", encodeTexture(r.texture))
    put("finish", encodeFinish(r.finish))
    put("wearStrokes", JSONArray().apply { r.wearStrokes.forEach { put(encodeWearStroke(it)) } })
    put("tileScale", r.tileScale.toDouble())
    put("tileRotationDeg", r.tileRotationDeg.toDouble())
    put("edgeSoftness", r.edgeSoftness.toDouble())
    put("provenance", encodeProvenance(r.provenance))
    put("revisions", JSONArray().apply { r.revisions.forEach { put(encodeRevision(it)) } })
  }

  fun decodeRecipeObject(o: JSONObject): MaterialRecipe {
    val tagsArr = o.optJSONArray("tags") ?: JSONArray()
    val tags = buildList {
      for (i in 0 until tagsArr.length()) {
        tagsArr.optString(i, "").takeIf { it.isNotBlank() }?.let(::add)
      }
    }
    val wearArr = o.optJSONArray("wearStrokes") ?: JSONArray()
    val wears = buildList {
      for (i in 0 until wearArr.length()) {
        wearArr.optJSONObject(i)?.let { add(decodeWearStroke(it)) }
      }
    }
    val revArr = o.optJSONArray("revisions") ?: JSONArray()
    val revs = buildList {
      for (i in 0 until revArr.length()) {
        revArr.optJSONObject(i)?.let { add(decodeRevision(it)) }
      }
    }
    return MaterialRecipe(
      id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
      name = o.optString("name", "Untitled Material"),
      category = runCatching { MaterialRecipeCategory.valueOf(o.optString("category")) }.getOrDefault(MaterialRecipeCategory.VELVET),
      tags = tags,
      texture = o.optJSONObject("texture")?.let(::decodeTexture) ?: MaterialTextureSpec(),
      finish = o.optJSONObject("finish")?.let(::decodeFinish) ?: MaterialFinishSpec(),
      wearStrokes = wears,
      tileScale = o.optDouble("tileScale", 1.0).toFloat(),
      tileRotationDeg = o.optDouble("tileRotationDeg", 0.0).toFloat(),
      edgeSoftness = o.optDouble("edgeSoftness", 0.0).toFloat(),
      provenance = o.optJSONObject("provenance")?.let(::decodeProvenance) ?: MaterialProvenance(),
      revisions = revs,
    )
  }

  fun encodeLightRig(l: SharedLightRig): JSONObject = JSONObject().apply {
    put("enabled", l.enabled)
    put("azimuthDeg", l.azimuthDeg.toDouble())
    put("elevationDeg", l.elevationDeg.toDouble())
    put("intensity", l.intensity.toDouble())
    put("colorArgb", l.colorArgb)
    put("warmth", l.warmth.toDouble())
    put("ambient", l.ambient.toDouble())
    put("castShadowStrength", l.castShadowStrength.toDouble())
    put("linkFoil", l.linkFoil)
    put("linkFibers", l.linkFibers)
    put("linkEmboss", l.linkEmboss)
    put("linkCastShadow", l.linkCastShadow)
    put("lockedForExport", l.lockedForExport)
  }

  fun decodeLightRig(o: JSONObject): SharedLightRig = SharedLightRig(
    enabled = o.optBoolean("enabled", true),
    azimuthDeg = o.optDouble("azimuthDeg", 135.0).toFloat(),
    elevationDeg = o.optDouble("elevationDeg", 42.0).toFloat(),
    intensity = o.optDouble("intensity", 0.78).toFloat(),
    colorArgb = o.optInt("colorArgb", 0xFFFFE8C4.toInt()),
    warmth = o.optDouble("warmth", 0.12).toFloat(),
    ambient = o.optDouble("ambient", 0.28).toFloat(),
    castShadowStrength = o.optDouble("castShadowStrength", 0.35).toFloat(),
    linkFoil = o.optBoolean("linkFoil", true),
    linkFibers = o.optBoolean("linkFibers", true),
    linkEmboss = o.optBoolean("linkEmboss", true),
    linkCastShadow = o.optBoolean("linkCastShadow", true),
    lockedForExport = o.optBoolean("lockedForExport", false),
  )

  fun encodeFillBinding(b: MaterialFillBinding): JSONObject = JSONObject().apply {
    put("recipeId", b.recipeId ?: "")
    put("recipeName", b.recipeName ?: "")
    put("continuousAcrossWord", b.continuousAcrossWord)
    put("spaceMode", b.spaceMode.name)
    put("embossEdgeStrength", b.embossEdgeStrength.toDouble())
    put("overprintAmount", b.overprintAmount.toDouble())
    put("glyphSeed", b.glyphSeed)
  }

  fun decodeFillBinding(o: JSONObject): MaterialFillBinding = MaterialFillBinding(
    recipeId = o.optString("recipeId", "").ifBlank { null },
    recipeName = o.optString("recipeName", "").ifBlank { null },
    continuousAcrossWord = o.optBoolean("continuousAcrossWord", true),
    spaceMode = runCatching { MaterialSpaceMode.valueOf(o.optString("spaceMode")) }.getOrDefault(MaterialSpaceMode.FOLLOW_OBJECT),
    embossEdgeStrength = o.optDouble("embossEdgeStrength", 0.0).toFloat(),
    overprintAmount = o.optDouble("overprintAmount", 0.0).toFloat(),
    glyphSeed = o.optInt("glyphSeed", 17),
  )

  private fun encodeTexture(t: MaterialTextureSpec): JSONObject = JSONObject().apply {
    put("sourceKind", t.sourceKind.name)
    put("proceduralKind", t.proceduralKind.name)
    put("groundArgb", t.groundArgb)
    put("surfaceArgb", t.surfaceArgb)
    put("accentArgb", t.accentArgb)
    put("detailScale", t.detailScale.toDouble())
    put("intensityPercent", t.intensityPercent.toDouble())
    put("fiberDensity", t.fiberDensity.toDouble())
    put("pittingAmount", t.pittingAmount.toDouble())
    put("seed", t.seed)
    put("capture", JSONObject().apply {
      put("sourceSha256", t.capture.sourceSha256 ?: "")
      put("originalFileName", t.capture.originalFileName ?: "")
      put("quadTlX", t.capture.quadTlX.toDouble())
      put("quadTlY", t.capture.quadTlY.toDouble())
      put("quadTrX", t.capture.quadTrX.toDouble())
      put("quadTrY", t.capture.quadTrY.toDouble())
      put("quadBrX", t.capture.quadBrX.toDouble())
      put("quadBrY", t.capture.quadBrY.toDouble())
      put("quadBlX", t.capture.quadBlX.toDouble())
      put("quadBlY", t.capture.quadBlY.toDouble())
      put("cropLeft", t.capture.cropRect.left.toDouble())
      put("cropTop", t.capture.cropRect.top.toDouble())
      put("cropRight", t.capture.cropRect.right.toDouble())
      put("cropBottom", t.capture.cropRect.bottom.toDouble())
      if (t.capture.rulerMmPerTile != null) put("rulerMmPerTile", t.capture.rulerMmPerTile.toDouble())
      put("flattenLightingStrength", t.capture.flattenLightingStrength.toDouble())
      put("flattenRadiusFraction", t.capture.flattenRadiusFraction.toDouble())
    })
    put("repeat", JSONObject().apply {
      put("mode", t.repeat.mode.name)
      put("offsetX", t.repeat.offsetX.toDouble())
      put("offsetY", t.repeat.offsetY.toDouble())
      put("healStrength", t.repeat.healStrength.toDouble())
      put("seamWidthFraction", t.repeat.seamWidthFraction.toDouble())
      put("secondaryScaleMultiplier", t.repeat.secondaryScaleMultiplier.toDouble())
    })
  }

  private fun decodeTexture(o: JSONObject): MaterialTextureSpec {
    val cap = o.optJSONObject("capture")
    val rep = o.optJSONObject("repeat")
    return MaterialTextureSpec(
      sourceKind = runCatching { MaterialSourceKind.valueOf(o.optString("sourceKind")) }.getOrDefault(MaterialSourceKind.PROCEDURAL),
      proceduralKind = runCatching { ProceduralMaterialKind.valueOf(o.optString("proceduralKind")) }.getOrDefault(ProceduralMaterialKind.VELVET),
      groundArgb = o.optInt("groundArgb", 0xFF1F101E.toInt()),
      surfaceArgb = o.optInt("surfaceArgb", 0xFF6B3156.toInt()),
      accentArgb = o.optInt("accentArgb", 0xFFC8A477.toInt()),
      detailScale = o.optDouble("detailScale", 14.0).toFloat(),
      intensityPercent = o.optDouble("intensityPercent", 72.0).toFloat(),
      fiberDensity = o.optDouble("fiberDensity", 0.55).toFloat(),
      pittingAmount = o.optDouble("pittingAmount", 0.0).toFloat(),
      seed = o.optInt("seed", 17),
      capture = if (cap != null) {
        SwatchCaptureSpec(
          sourceSha256 = cap.optString("sourceSha256", "").ifBlank { null },
          originalFileName = cap.optString("originalFileName", "").ifBlank { null },
          quadTlX = cap.optDouble("quadTlX", 0.0).toFloat(),
          quadTlY = cap.optDouble("quadTlY", 0.0).toFloat(),
          quadTrX = cap.optDouble("quadTrX", 1.0).toFloat(),
          quadTrY = cap.optDouble("quadTrY", 0.0).toFloat(),
          quadBrX = cap.optDouble("quadBrX", 1.0).toFloat(),
          quadBrY = cap.optDouble("quadBrY", 1.0).toFloat(),
          quadBlX = cap.optDouble("quadBlX", 0.0).toFloat(),
          quadBlY = cap.optDouble("quadBlY", 1.0).toFloat(),
          cropRect = NormalizedRect(
            left = cap.optDouble("cropLeft", 0.0).toFloat(),
            top = cap.optDouble("cropTop", 0.0).toFloat(),
            right = cap.optDouble("cropRight", 1.0).toFloat(),
            bottom = cap.optDouble("cropBottom", 1.0).toFloat(),
          ).clamped(),
          rulerMmPerTile = if (cap.has("rulerMmPerTile")) cap.optDouble("rulerMmPerTile").toFloat() else null,
          flattenLightingStrength = cap.optDouble("flattenLightingStrength", 0.0).toFloat(),
          flattenRadiusFraction = cap.optDouble("flattenRadiusFraction", 0.18).toFloat(),
        )
      } else SwatchCaptureSpec(),
      repeat = if (rep != null) {
        SeamlessRepeatSpec(
          mode = runCatching { MaterialRepeatMode.valueOf(rep.optString("mode")) }.getOrDefault(MaterialRepeatMode.OFFSET_WRAP),
          offsetX = rep.optDouble("offsetX", 0.5).toFloat(),
          offsetY = rep.optDouble("offsetY", 0.5).toFloat(),
          healStrength = rep.optDouble("healStrength", 0.65).toFloat(),
          seamWidthFraction = rep.optDouble("seamWidthFraction", 0.16).toFloat(),
          secondaryScaleMultiplier = rep.optDouble("secondaryScaleMultiplier", 0.45).toFloat(),
        )
      } else SeamlessRepeatSpec(),
    )
  }

  private fun encodeFinish(f: MaterialFinishSpec): JSONObject = JSONObject().apply {
    put("roughness", f.roughness.toDouble())
    put("metallic", f.metallic.toDouble())
    put("napAngleDeg", f.napAngleDeg.toDouble())
    put("anisotropy", f.anisotropy.toDouble())
    put("reliefDepth", f.reliefDepth.toDouble())
    put("glintStrength", f.glintStrength.toDouble())
    put("glintOffsetDeg", f.glintOffsetDeg.toDouble())
    put("rimColorArgb", f.rimColorArgb)
    put("rimStrength", f.rimStrength.toDouble())
    put("occlusionStrength", f.occlusionStrength.toDouble())
    put("tarnishColorArgb", f.tarnishColorArgb)
    put("tarnishAmount", f.tarnishAmount.toDouble())
    put("polishColorArgb", f.polishColorArgb)
    put("chipSubstrateArgb", f.chipSubstrateArgb)
    put("overprintAmount", f.overprintAmount.toDouble())
  }

  private fun decodeFinish(o: JSONObject): MaterialFinishSpec = MaterialFinishSpec(
    roughness = o.optDouble("roughness", 0.45).toFloat(),
    metallic = o.optDouble("metallic", 0.15).toFloat(),
    napAngleDeg = o.optDouble("napAngleDeg", 35.0).toFloat(),
    anisotropy = o.optDouble("anisotropy", 0.0).toFloat(),
    reliefDepth = o.optDouble("reliefDepth", 0.45).toFloat(),
    glintStrength = o.optDouble("glintStrength", 0.35).toFloat(),
    glintOffsetDeg = o.optDouble("glintOffsetDeg", 0.0).toFloat(),
    rimColorArgb = o.optInt("rimColorArgb", 0xFFDDE6FF.toInt()),
    rimStrength = o.optDouble("rimStrength", 0.0).toFloat(),
    occlusionStrength = o.optDouble("occlusionStrength", 0.3).toFloat(),
    tarnishColorArgb = o.optInt("tarnishColorArgb", 0xFF3E3122.toInt()),
    tarnishAmount = o.optDouble("tarnishAmount", 0.0).toFloat(),
    polishColorArgb = o.optInt("polishColorArgb", 0xFFE9C878.toInt()),
    chipSubstrateArgb = o.optInt("chipSubstrateArgb", 0xFF1A1618.toInt()),
    overprintAmount = o.optDouble("overprintAmount", 0.0).toFloat(),
  )

  private fun encodeWearStroke(s: MaterialWearStroke): JSONObject = JSONObject().apply {
    put("id", s.id)
    put("mode", s.mode.name)
    put("radiusFraction", s.radiusFraction.toDouble())
    put("strength", s.strength.toDouble())
    put("hardness", s.hardness.toDouble())
    put("points", JSONArray().apply {
      s.points.forEach { p ->
        put(JSONObject().apply {
          put("x", p.x.toDouble())
          put("y", p.y.toDouble())
        })
      }
    })
  }

  private fun decodeWearStroke(o: JSONObject): MaterialWearStroke {
    val ptsArr = o.optJSONArray("points") ?: JSONArray()
    val pts = buildList {
      for (i in 0 until ptsArr.length()) {
        val po = ptsArr.optJSONObject(i) ?: continue
        add(NormalizedPoint(po.optDouble("x", 0.5).toFloat(), po.optDouble("y", 0.5).toFloat()))
      }
    }
    return MaterialWearStroke(
      id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
      mode = runCatching { WearBrushMode.valueOf(o.optString("mode")) }.getOrDefault(WearBrushMode.POLISH),
      points = pts,
      radiusFraction = o.optDouble("radiusFraction", 0.08).toFloat(),
      strength = o.optDouble("strength", 0.85).toFloat(),
      hardness = o.optDouble("hardness", 0.55).toFloat(),
    )
  }

  private fun encodeProvenance(p: MaterialProvenance): JSONObject = JSONObject().apply {
    if (p.parentRecipeId != null) put("parentRecipeId", p.parentRecipeId)
    if (p.parentRecipeName != null) put("parentRecipeName", p.parentRecipeName)
    if (p.forkedAt != null) put("forkedAt", p.forkedAt)
    put("authorNote", p.authorNote)
    put("rightsNote", p.rightsNote)
    if (p.studyOrigin != null) put("studyOrigin", p.studyOrigin)
    put("isEstimatedMaps", p.isEstimatedMaps)
    put("createdAt", p.createdAt)
    put("updatedAt", p.updatedAt)
  }

  private fun decodeProvenance(o: JSONObject): MaterialProvenance = MaterialProvenance(
    parentRecipeId = o.optString("parentRecipeId", "").ifBlank { null },
    parentRecipeName = o.optString("parentRecipeName", "").ifBlank { null },
    forkedAt = if (o.has("forkedAt")) o.optLong("forkedAt") else null,
    authorNote = o.optString("authorNote", ""),
    rightsNote = o.optString("rightsNote", "Original / owner-supplied input"),
    studyOrigin = o.optString("studyOrigin", "").ifBlank { null },
    isEstimatedMaps = o.optBoolean("isEstimatedMaps", true),
    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
  )

  private fun encodeRevision(r: MaterialRevisionEntry): JSONObject = JSONObject().apply {
    put("id", r.id)
    put("label", r.label)
    put("timestamp", r.timestamp)
    put("texture", encodeTexture(r.texture))
    put("finish", encodeFinish(r.finish))
    put("wearStrokes", JSONArray().apply { r.wearStrokes.forEach { put(encodeWearStroke(it)) } })
    put("lightSnapshot", encodeLightRig(r.lightSnapshot))
  }

  private fun decodeRevision(o: JSONObject): MaterialRevisionEntry {
    val wearArr = o.optJSONArray("wearStrokes") ?: JSONArray()
    val wears = buildList {
      for (i in 0 until wearArr.length()) {
        wearArr.optJSONObject(i)?.let { add(decodeWearStroke(it)) }
      }
    }
    return MaterialRevisionEntry(
      id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
      label = o.optString("label", "Revision"),
      timestamp = o.optLong("timestamp", System.currentTimeMillis()),
      texture = o.optJSONObject("texture")?.let(::decodeTexture) ?: MaterialTextureSpec(),
      finish = o.optJSONObject("finish")?.let(::decodeFinish) ?: MaterialFinishSpec(),
      wearStrokes = wears,
      lightSnapshot = o.optJSONObject("lightSnapshot")?.let(::decodeLightRig) ?: SharedLightRig(),
    )
  }
}
