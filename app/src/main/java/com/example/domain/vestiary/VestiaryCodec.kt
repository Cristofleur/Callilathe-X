package com.example.domain.vestiary

import com.example.domain.model.ArtworkIdentityKit
import com.example.domain.model.AtmosphericsConfig
import com.example.domain.model.AuntieMameConfig
import com.example.domain.model.AuntieMameMode
import com.example.domain.model.AuntieMameRule
import com.example.domain.model.ChamberKey
import com.example.domain.model.ChamberOverride
import com.example.domain.model.CustomGlyphOverride
import com.example.domain.model.DefaultExportFormat
import com.example.domain.model.EmblemMode
import com.example.domain.model.EntranceConfig
import com.example.domain.model.GlyphCollection
import com.example.domain.model.IconFoundryConfig
import com.example.domain.model.IconStyleMode
import com.example.domain.model.InspectorPosition
import com.example.domain.model.LauncherIconAlias
import com.example.domain.model.NeutralLightState
import com.example.domain.model.OpeningDestination
import com.example.domain.model.SemanticColorTokens
import com.example.domain.model.SessionPreset
import com.example.domain.model.SurfaceGradientSpec
import com.example.domain.model.SurfaceTextureAssignment
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TextureTilingMode
import com.example.domain.model.TransitionStyle
import com.example.domain.model.TypographyRole
import com.example.domain.model.TypographyRoleSpec
import com.example.domain.model.UiDensityMode
import com.example.domain.model.VestiaryState
import com.example.domain.model.Wardrobe
import com.example.domain.model.WardrobeVersionSnapshot
import com.example.domain.model.WorkspaceHandedness
import com.example.domain.model.WorkspaceProfile
import org.json.JSONArray
import org.json.JSONObject

object VestiaryCodec {

  const val WARDROBE_FORMAT = "callilathe-vestiary-wardrobe"
  const val MANIFEST_VERSION = 1

  fun encodeState(state: VestiaryState): String {
    val root = JSONObject()
    root.put("schemaVersion", state.schemaVersion)
    root.put("activeWardrobeId", state.activeWardrobeId)
    root.put("activeWorkspaceId", state.activeWorkspaceId)
    root.put("activeIdentityKitId", state.activeIdentityKitId)
    root.put("safeModeActive", state.safeModeActive)
    root.put("safeModeReason", state.safeModeReason ?: JSONObject.NULL)
    root.put("wardrobes", JSONArray().apply { state.wardrobes.forEach { put(wardrobeToJson(it)) } })
    root.put("workspaces", JSONArray().apply { state.workspaces.forEach { put(workspaceToJson(it)) } })
    root.put("identityKits", JSONArray().apply { state.identityKits.forEach { put(identityKitToJson(it)) } })
    root.put("sessionPresets", JSONArray().apply { state.sessionPresets.forEach { put(presetToJson(it)) } })
    root.put("glyphCollections", JSONArray().apply { state.glyphCollections.forEach { put(glyphCollectionToJson(it)) } })
    root.put("versionHistory", JSONArray().apply { state.versionHistory.takeLast(80).forEach { put(snapshotToJson(it)) } })
    root.put("auntieMame", auntieMameToJson(state.auntieMame))
    root.put("neutralLight", JSONObject().put("locked", state.neutralLight.locked))
    root.put("activeEntranceOnlyWardrobeId", state.activeEntranceOnlyWardrobeId ?: JSONObject.NULL)
    return root.toString()
  }

  fun decodeState(rawJson: String): Result<VestiaryState> = runCatching {
    val root = JSONObject(rawJson)
    require(root.has("wardrobes")) { "Missing wardrobes array." }
    val wardrobesArr = root.getJSONArray("wardrobes")
    val wardrobes = (0 until wardrobesArr.length()).map { wardrobeFromJson(wardrobesArr.getJSONObject(it)) }
    require(wardrobes.isNotEmpty()) { "Vestiary state contains no wardrobes." }

    // Always ensure Armed Elegance protected reset identity exists
    val ensuredWardrobes = if (wardrobes.any { it.id == VestiaryEngine.ARMED_ELEGANCE_ID }) {
      wardrobes.map { if (it.id == VestiaryEngine.ARMED_ELEGANCE_ID) it.copy(isProtectedBuiltIn = true) else it }
    } else {
      listOf(VestiaryEngine.armedElegance()) + wardrobes
    }

    val workspacesArr = root.optJSONArray("workspaces")
    val workspaces = if (workspacesArr != null && workspacesArr.length() > 0) {
      (0 until workspacesArr.length()).map { workspaceFromJson(workspacesArr.getJSONObject(it)) }
    } else VestiaryEngine.defaultWorkspaces()

    val kitsArr = root.optJSONArray("identityKits")
    val kits = if (kitsArr != null && kitsArr.length() > 0) {
      (0 until kitsArr.length()).map { identityKitFromJson(kitsArr.getJSONObject(it)) }
    } else VestiaryEngine.defaultIdentityKits()

    val presetsArr = root.optJSONArray("sessionPresets")
    val presets = if (presetsArr != null) {
      (0 until presetsArr.length()).map { presetFromJson(presetsArr.getJSONObject(it)) }
    } else VestiaryEngine.defaultSessionPresets()

    val colsArr = root.optJSONArray("glyphCollections")
    val cols = if (colsArr != null) {
      (0 until colsArr.length()).map { glyphCollectionFromJson(colsArr.getJSONObject(it)) }
    } else emptyList()

    val histArr = root.optJSONArray("versionHistory")
    val hist = if (histArr != null) {
      (0 until histArr.length()).map { snapshotFromJson(histArr.getJSONObject(it)) }
    } else emptyList()

    val nlObj = root.optJSONObject("neutralLight")
    val activeWId = root.optString("activeWardrobeId", VestiaryEngine.ARMED_ELEGANCE_ID)
    val safeActiveWId = if (ensuredWardrobes.any { it.id == activeWId }) activeWId else VestiaryEngine.ARMED_ELEGANCE_ID

    VestiaryState(
      schemaVersion = root.optInt("schemaVersion", 1),
      wardrobes = ensuredWardrobes,
      activeWardrobeId = safeActiveWId,
      workspaces = workspaces,
      activeWorkspaceId = root.optString("activeWorkspaceId", workspaces.first().id),
      identityKits = kits,
      activeIdentityKitId = root.optString("activeIdentityKitId", kits.first().id),
      sessionPresets = presets,
      glyphCollections = cols,
      versionHistory = hist,
      auntieMame = root.optJSONObject("auntieMame")?.let { auntieMameFromJson(it) } ?: AuntieMameConfig(),
      neutralLight = NeutralLightState(momentaryHeld = false, locked = nlObj?.optBoolean("locked", false) ?: false),
      safeModeActive = root.optBoolean("safeModeActive", false),
      safeModeReason = root.optString("safeModeReason").takeIf { it.isNotBlank() && it != "null" },
      activeEntranceOnlyWardrobeId = root.optString("activeEntranceOnlyWardrobeId").takeIf { it.isNotBlank() && it != "null" },
    )
  }

  fun encodePortableWardrobe(wardrobe: Wardrobe): String {
    val env = JSONObject()
    env.put("format", WARDROBE_FORMAT)
    env.put("manifestVersion", MANIFEST_VERSION)
    env.put("exportedAt", System.currentTimeMillis())
    env.put("dataOnly", true)
    env.put("wardrobe", wardrobeToJson(wardrobe))
    return env.toString(2)
  }

  fun decodePortableWardrobe(rawJson: String): Result<Pair<Int, Wardrobe>> = runCatching {
    require(rawJson.length <= 2 * 1024 * 1024) { "Theme manifest exceeds 2 MB limit." }
    val env = JSONObject(rawJson)
    val fmt = env.optString("format", "")
    require(fmt == WARDROBE_FORMAT) { "Unrecognized theme format: '$fmt'." }
    val ver = env.optInt("manifestVersion", 0)
    require(ver >= 1) { "Invalid manifestVersion: $ver." }
    val wObj = env.getJSONObject("wardrobe")
    val wardrobe = wardrobeFromJson(wObj)
    require(wardrobe.name.isNotBlank()) { "Wardrobe name cannot be blank." }
    ver to wardrobe.copy(isProtectedBuiltIn = false, isBuiltInInaugural = false)
  }

  fun encodeWardrobeOnly(wardrobe: Wardrobe): String = wardrobeToJson(wardrobe).toString()

  fun decodeWardrobeOnly(rawJson: String): Result<Wardrobe> = runCatching {
    wardrobeFromJson(JSONObject(rawJson))
  }

  private fun wardrobeToJson(w: Wardrobe): JSONObject {
    val o = JSONObject()
    o.put("id", w.id)
    o.put("name", w.name)
    o.put("description", w.description)
    o.put("isProtectedBuiltIn", w.isProtectedBuiltIn)
    o.put("isBuiltInInaugural", w.isBuiltInInaugural)
    o.put("version", w.version)
    o.put("updatedAt", w.updatedAt)
    o.put("colors", colorsToJson(w.colors))
    o.put("backdropGradient", gradientToJson(w.backdropGradient))
    o.put("panelGradient", gradientToJson(w.panelGradient))
    o.put("typography", JSONObject().apply {
      w.typography.forEach { (role, spec) -> put(role.name, typographySpecToJson(spec)) }
    })
    o.put("chamberOverrides", JSONObject().apply {
      w.chamberOverrides.forEach { (k, ov) -> put(k.name, chamberOverrideToJson(ov)) }
    })
    o.put("entrance", entranceToJson(w.entrance))
    o.put("textures", JSONObject().apply {
      w.textures.forEach { (slot, tex) -> put(slot.name, textureToJson(tex)) }
    })
    o.put("glyphOverrides", JSONObject().apply {
      w.glyphOverrides.forEach { (name, g) -> put(name, glyphToJson(g)) }
    })
    o.put("glyphCollectionId", w.glyphCollectionId ?: JSONObject.NULL)
    o.put("iconStyle", w.iconStyle.name)
    o.put("iconFoundry", iconFoundryToJson(w.iconFoundry))
    o.put("density", w.density.name)
    o.put("uiTypeScale", w.uiTypeScale.toDouble())
    o.put("highContrast", w.highContrast)
    o.put("atmospherics", atmosphericsToJson(w.atmospherics))
    o.put("collectionTags", JSONArray().apply { w.collectionTags.sorted().forEach { put(it) } })
    o.put("provenanceNote", w.provenanceNote)
    o.put("unknownFieldsJson", w.unknownFieldsJson)
    return o
  }

  private fun wardrobeFromJson(o: JSONObject): Wardrobe {
    val typoObj = o.optJSONObject("typography")
    val typo = Wardrobe.defaultTypographyMap().toMutableMap()
    if (typoObj != null) {
      TypographyRole.entries.forEach { role ->
        typoObj.optJSONObject(role.name)?.let { typo[role] = typographySpecFromJson(it, role) }
      }
    }

    val chObj = o.optJSONObject("chamberOverrides")
    val chMap = mutableMapOf<ChamberKey, ChamberOverride>()
    if (chObj != null) {
      ChamberKey.entries.forEach { key ->
        chObj.optJSONObject(key.name)?.let { chMap[key] = chamberOverrideFromJson(it) }
      }
    }

    val texObj = o.optJSONObject("textures")
    val texMap = mutableMapOf<SurfaceTextureSlot, SurfaceTextureAssignment>()
    if (texObj != null) {
      SurfaceTextureSlot.entries.forEach { slot ->
        texObj.optJSONObject(slot.name)?.let { texMap[slot] = textureFromJson(it, slot) }
      }
    }

    val gObj = o.optJSONObject("glyphOverrides")
    val gMap = mutableMapOf<String, CustomGlyphOverride>()
    if (gObj != null) {
      val keys = gObj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        gObj.optJSONObject(k)?.let { gMap[k] = glyphFromJson(it, k) }
      }
    }

    val knownKeys = setOf(
      "id", "name", "description", "isProtectedBuiltIn", "isBuiltInInaugural", "version", "updatedAt",
      "colors", "backdropGradient", "panelGradient", "typography", "chamberOverrides", "entrance",
      "textures", "glyphOverrides", "glyphCollectionId", "iconStyle", "iconFoundry", "density",
      "uiTypeScale", "highContrast", "atmospherics", "collectionTags", "provenanceNote", "unknownFieldsJson",
    )
    val unknown = JSONObject()
    val allKeys = o.keys()
    while (allKeys.hasNext()) {
      val k = allKeys.next()
      if (k !in knownKeys) unknown.put(k, o.get(k))
    }

    return Wardrobe(
      id = o.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
      name = o.getString("name").trim(),
      description = o.optString("description", ""),
      isProtectedBuiltIn = o.optBoolean("isProtectedBuiltIn", false),
      isBuiltInInaugural = o.optBoolean("isBuiltInInaugural", false),
      version = o.optInt("version", 1).coerceAtLeast(1),
      updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
      colors = o.optJSONObject("colors")?.let { colorsFromJson(it) } ?: SemanticColorTokens(),
      backdropGradient = o.optJSONObject("backdropGradient")?.let { gradientFromJson(it) } ?: SurfaceGradientSpec(enabled = true),
      panelGradient = o.optJSONObject("panelGradient")?.let { gradientFromJson(it) } ?: SurfaceGradientSpec(enabled = false),
      typography = typo,
      chamberOverrides = chMap,
      entrance = o.optJSONObject("entrance")?.let { entranceFromJson(it) } ?: EntranceConfig(),
      textures = texMap,
      glyphOverrides = gMap,
      glyphCollectionId = o.optString("glyphCollectionId").takeIf { it.isNotBlank() && it != "null" },
      iconStyle = enumOrDefault(o.optString("iconStyle"), IconStyleMode.SHARP),
      iconFoundry = o.optJSONObject("iconFoundry")?.let { iconFoundryFromJson(it) } ?: IconFoundryConfig(),
      density = enumOrDefault(o.optString("density"), UiDensityMode.ADAPTIVE),
      uiTypeScale = o.optDouble("uiTypeScale", 1.0).toFloat().coerceIn(0.85f, 1.3f),
      highContrast = o.optBoolean("highContrast", false),
      atmospherics = o.optJSONObject("atmospherics")?.let { atmosphericsFromJson(it) } ?: AtmosphericsConfig(),
      collectionTags = o.optJSONArray("collectionTags")?.let { arr ->
        (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { t -> t.isNotBlank() } }.toSet()
      } ?: emptySet(),
      provenanceNote = o.optString("provenanceNote", "Imported wardrobe"),
      unknownFieldsJson = if (unknown.length() > 0) unknown.toString() else o.optString("unknownFieldsJson", "{}"),
    )
  }

  private fun colorsToJson(c: SemanticColorTokens): JSONObject = JSONObject().apply {
    SemanticColorTokens.EDITABLE_ROLES.forEach { (key, _) -> put(key, c.getByRole(key)) }
    put("lockedRoles", JSONArray().apply { c.lockedRoles.forEach { put(it) } })
  }

  private fun colorsFromJson(o: JSONObject): SemanticColorTokens {
    var c = SemanticColorTokens()
    SemanticColorTokens.EDITABLE_ROLES.forEach { (key, _) ->
      if (o.has(key)) c = c.withRole(key, o.getInt(key))
    }
    val locked = mutableSetOf<String>()
    val la = o.optJSONArray("lockedRoles")
    if (la != null) {
      for (i in 0 until la.length()) locked.add(la.getString(i))
    }
    return c.copy(lockedRoles = locked)
  }

  private fun gradientToJson(g: SurfaceGradientSpec): JSONObject = JSONObject().apply {
    put("enabled", g.enabled)
    put("startArgb", g.startArgb)
    put("endArgb", g.endArgb)
    put("angleDeg", g.angleDeg.toDouble())
  }

  private fun gradientFromJson(o: JSONObject): SurfaceGradientSpec = SurfaceGradientSpec(
    enabled = o.optBoolean("enabled", false),
    startArgb = o.optInt("startArgb", 0xFF100D14.toInt()),
    endArgb = o.optInt("endArgb", 0xFF140A2D.toInt()),
    angleDeg = o.optDouble("angleDeg", 180.0).toFloat(),
  )

  private fun typographySpecToJson(s: TypographyRoleSpec): JSONObject = JSONObject().apply {
    put("fontSha256", s.fontSha256 ?: JSONObject.NULL)
    put("bundledFamily", s.bundledFamily)
    put("fontSizeSp", s.fontSizeSp.toDouble())
    put("lineHeightMultiplier", s.lineHeightMultiplier.toDouble())
    put("letterSpacingSp", s.letterSpacingSp.toDouble())
    put("weight", s.weight.toDouble())
    put("width", s.width.toDouble())
    put("slant", s.slant.toDouble())
    put("opticalSize", s.opticalSize.toDouble())
    put("uppercase", s.uppercase)
    put("italic", s.italic)
  }

  private fun typographySpecFromJson(o: JSONObject, role: TypographyRole): TypographyRoleSpec = TypographyRoleSpec(
    fontSha256 = o.optString("fontSha256").takeIf { it.isNotBlank() && it != "null" },
    bundledFamily = o.optString("bundledFamily", role.defaultFamily),
    fontSizeSp = o.optDouble("fontSizeSp", role.defaultSizeSp.toDouble()).toFloat().coerceIn(8f, 64f),
    lineHeightMultiplier = o.optDouble("lineHeightMultiplier", 1.25).toFloat().coerceIn(0.9f, 2.2f),
    letterSpacingSp = o.optDouble("letterSpacingSp", role.defaultTrackingSp.toDouble()).toFloat().coerceIn(-1f, 8f),
    weight = o.optDouble("weight", 400.0).toFloat().coerceIn(100f, 900f),
    width = o.optDouble("width", 100.0).toFloat().coerceIn(50f, 200f),
    slant = o.optDouble("slant", 0.0).toFloat().coerceIn(-20f, 20f),
    opticalSize = o.optDouble("opticalSize", 14.0).toFloat().coerceIn(6f, 144f),
    uppercase = o.optBoolean("uppercase", false),
    italic = o.optBoolean("italic", false),
  )

  private fun chamberOverrideToJson(ov: ChamberOverride): JSONObject = JSONObject().apply {
    put("displayTitle", ov.displayTitle ?: JSONObject.NULL)
    put("accentOverrideArgb", ov.accentOverrideArgb ?: JSONObject.NULL)
    put("panelOverrideArgb", ov.panelOverrideArgb ?: JSONObject.NULL)
    put("backgroundOverrideArgb", ov.backgroundOverrideArgb ?: JSONObject.NULL)
    put("emblemAssetSha256", ov.emblemAssetSha256 ?: JSONObject.NULL)
    put("titleFontSha256", ov.titleFontSha256 ?: JSONObject.NULL)
    put("compactOverride", ov.compactOverride ?: JSONObject.NULL)
  }

  private fun chamberOverrideFromJson(o: JSONObject): ChamberOverride = ChamberOverride(
    displayTitle = o.optString("displayTitle").takeIf { it.isNotBlank() && it != "null" },
    accentOverrideArgb = if (o.has("accentOverrideArgb") && !o.isNull("accentOverrideArgb")) o.optInt("accentOverrideArgb") else null,
    panelOverrideArgb = if (o.has("panelOverrideArgb") && !o.isNull("panelOverrideArgb")) o.optInt("panelOverrideArgb") else null,
    backgroundOverrideArgb = if (o.has("backgroundOverrideArgb") && !o.isNull("backgroundOverrideArgb")) o.optInt("backgroundOverrideArgb") else null,
    emblemAssetSha256 = o.optString("emblemAssetSha256").takeIf { it.isNotBlank() && it != "null" },
    titleFontSha256 = o.optString("titleFontSha256").takeIf { it.isNotBlank() && it != "null" },
    compactOverride = if (o.has("compactOverride") && !o.isNull("compactOverride")) o.optBoolean("compactOverride") else null,
  )

  private fun entranceToJson(e: EntranceConfig): JSONObject = JSONObject().apply {
    put("emblemMode", e.emblemMode.name)
    put("emblemAssetSha256", e.emblemAssetSha256 ?: JSONObject.NULL)
    put("emblemScale", e.emblemScale.toDouble())
    put("emblemOffsetYDp", e.emblemOffsetYDp.toDouble())
    put("showWordmark", e.showWordmark)
    put("wordmarkText", e.wordmarkText)
    put("useCustomWordmarkText", e.useCustomWordmarkText)
    put("wordmarkAssetSha256", e.wordmarkAssetSha256 ?: JSONObject.NULL)
    put("editionTag", e.editionTag)
    put("tagline", e.tagline)
    put("enterLabel", e.enterLabel)
    put("resumeLabel", e.resumeLabel)
    put("showQuickResume", e.showQuickResume)
    put("backdropAssetSha256", e.backdropAssetSha256 ?: JSONObject.NULL)
    put("backdropOverlayAlpha", e.backdropOverlayAlpha.toDouble())
  }

  private fun entranceFromJson(o: JSONObject): EntranceConfig = EntranceConfig(
    emblemMode = enumOrDefault(o.optString("emblemMode"), EmblemMode.FELINE_VECTOR),
    emblemAssetSha256 = o.optString("emblemAssetSha256").takeIf { it.isNotBlank() && it != "null" },
    emblemScale = o.optDouble("emblemScale", 1.0).toFloat().coerceIn(0.4f, 1.8f),
    emblemOffsetYDp = o.optDouble("emblemOffsetYDp", 0.0).toFloat().coerceIn(-80f, 80f),
    showWordmark = o.optBoolean("showWordmark", true),
    wordmarkText = o.optString("wordmarkText", "CALLILATHE"),
    useCustomWordmarkText = o.optBoolean("useCustomWordmarkText", false),
    wordmarkAssetSha256 = o.optString("wordmarkAssetSha256").takeIf { it.isNotBlank() && it != "null" },
    editionTag = o.optString("editionTag", "X — ARMED ELEGANCE"),
    tagline = o.optString("tagline", ""),
    enterLabel = o.optString("enterLabel", "ENTER THE LABORATORY"),
    resumeLabel = o.optString("resumeLabel", "RESUME LAST COMPOSITION"),
    showQuickResume = o.optBoolean("showQuickResume", true),
    backdropAssetSha256 = o.optString("backdropAssetSha256").takeIf { it.isNotBlank() && it != "null" },
    backdropOverlayAlpha = o.optDouble("backdropOverlayAlpha", 0.28).toFloat().coerceIn(0f, 1f),
  )

  private fun textureToJson(t: SurfaceTextureAssignment): JSONObject = JSONObject().apply {
    put("assetSha256", t.assetSha256 ?: JSONObject.NULL)
    put("sourceLabel", t.sourceLabel)
    put("tilingMode", t.tilingMode.name)
    put("scale", t.scale.toDouble())
    put("rotationDeg", t.rotationDeg.toDouble())
    put("tintArgb", t.tintArgb)
    put("tintAmount", t.tintAmount.toDouble())
    put("opacity", t.opacity.toDouble())
    put("blendModeName", t.blendModeName)
  }

  private fun textureFromJson(o: JSONObject, slot: SurfaceTextureSlot): SurfaceTextureAssignment = SurfaceTextureAssignment(
    slot = slot,
    assetSha256 = o.optString("assetSha256").takeIf { it.isNotBlank() && it != "null" },
    sourceLabel = o.optString("sourceLabel", "Surface Texture"),
    tilingMode = enumOrDefault(o.optString("tilingMode"), TextureTilingMode.REPEAT),
    scale = o.optDouble("scale", 1.0).toFloat().coerceIn(0.2f, 4f),
    rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
    tintArgb = o.optInt("tintArgb", 0xFFFFFFFF.toInt()),
    tintAmount = o.optDouble("tintAmount", 0.0).toFloat().coerceIn(0f, 1f),
    opacity = o.optDouble("opacity", 0.22).toFloat().coerceIn(0f, 1f),
    blendModeName = o.optString("blendModeName", "NORMAL"),
  )

  private fun glyphToJson(g: CustomGlyphOverride): JSONObject = JSONObject().apply {
    put("glyphName", g.glyphName)
    put("assetSha256", g.assetSha256 ?: JSONObject.NULL)
    put("svgPathData", g.svgPathData ?: JSONObject.NULL)
    put("tintArgb", g.tintArgb ?: JSONObject.NULL)
    put("activeTintArgb", g.activeTintArgb ?: JSONObject.NULL)
    put("sizeScale", g.sizeScale.toDouble())
    put("disabledAlpha", g.disabledAlpha.toDouble())
  }

  private fun glyphFromJson(o: JSONObject, key: String): CustomGlyphOverride = CustomGlyphOverride(
    glyphName = o.optString("glyphName", key),
    assetSha256 = o.optString("assetSha256").takeIf { it.isNotBlank() && it != "null" },
    svgPathData = o.optString("svgPathData").takeIf { it.isNotBlank() && it != "null" },
    tintArgb = if (o.has("tintArgb") && !o.isNull("tintArgb")) o.optInt("tintArgb") else null,
    activeTintArgb = if (o.has("activeTintArgb") && !o.isNull("activeTintArgb")) o.optInt("activeTintArgb") else null,
    sizeScale = o.optDouble("sizeScale", 1.0).toFloat().coerceIn(0.6f, 1.5f),
    disabledAlpha = o.optDouble("disabledAlpha", 0.42).toFloat().coerceIn(0.15f, 0.9f),
  )

  private fun glyphCollectionToJson(gc: GlyphCollection): JSONObject = JSONObject().apply {
    put("id", gc.id)
    put("name", gc.name)
    put("createdAt", gc.createdAt)
    put("overrides", JSONObject().apply { gc.overrides.forEach { (k, v) -> put(k, glyphToJson(v)) } })
  }

  private fun glyphCollectionFromJson(o: JSONObject): GlyphCollection {
    val map = mutableMapOf<String, CustomGlyphOverride>()
    val ov = o.optJSONObject("overrides")
    if (ov != null) {
      val keys = ov.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        ov.optJSONObject(k)?.let { map[k] = glyphFromJson(it, k) }
      }
    }
    return GlyphCollection(
      id = o.optString("id"),
      name = o.optString("name", "Custom Glyphs"),
      overrides = map,
      createdAt = o.optLong("createdAt", System.currentTimeMillis()),
    )
  }

  private fun iconFoundryToJson(f: IconFoundryConfig): JSONObject = JSONObject().apply {
    put("foregroundAssetSha256", f.foregroundAssetSha256 ?: JSONObject.NULL)
    put("foregroundScale", f.foregroundScale.toDouble())
    put("backgroundArgb", f.backgroundArgb)
    put("backgroundGradientEndArgb", f.backgroundGradientEndArgb)
    put("monochromePreview", f.monochromePreview)
    put("selectedAlias", f.selectedAlias.name)
    put("shortcutLabel", f.shortcutLabel)
  }

  private fun iconFoundryFromJson(o: JSONObject): IconFoundryConfig = IconFoundryConfig(
    foregroundAssetSha256 = o.optString("foregroundAssetSha256").takeIf { it.isNotBlank() && it != "null" },
    foregroundScale = o.optDouble("foregroundScale", 1.0).toFloat().coerceIn(0.5f, 1.5f),
    backgroundArgb = o.optInt("backgroundArgb", 0xFF140A2D.toInt()),
    backgroundGradientEndArgb = o.optInt("backgroundGradientEndArgb", 0xFF100D14.toInt()),
    monochromePreview = o.optBoolean("monochromePreview", false),
    selectedAlias = enumOrDefault(o.optString("selectedAlias"), LauncherIconAlias.DEFAULT_ARMED),
    shortcutLabel = o.optString("shortcutLabel", "Callilathe X"),
  )

  private fun atmosphericsToJson(a: AtmosphericsConfig): JSONObject = JSONObject().apply {
    put("entranceSoundEnabled", a.entranceSoundEnabled)
    put("entranceSoundAssetSha256", a.entranceSoundAssetSha256 ?: JSONObject.NULL)
    put("entranceSoundVolume", a.entranceSoundVolume.toDouble())
    put("confirmSoundEnabled", a.confirmSoundEnabled)
    put("confirmSoundAssetSha256", a.confirmSoundAssetSha256 ?: JSONObject.NULL)
    put("confirmSoundVolume", a.confirmSoundVolume.toDouble())
    put("hapticsEnabled", a.hapticsEnabled)
    put("transitionStyle", a.transitionStyle.name)
    put("reducedMotion", a.reducedMotion)
    put("batteryConsciousRendering", a.batteryConsciousRendering)
    put("ornamentIntensity", a.ornamentIntensity.toDouble())
  }

  private fun atmosphericsFromJson(o: JSONObject): AtmosphericsConfig = AtmosphericsConfig(
    entranceSoundEnabled = o.optBoolean("entranceSoundEnabled", false),
    entranceSoundAssetSha256 = o.optString("entranceSoundAssetSha256").takeIf { it.isNotBlank() && it != "null" },
    entranceSoundVolume = o.optDouble("entranceSoundVolume", 0.7).toFloat().coerceIn(0f, 1f),
    confirmSoundEnabled = o.optBoolean("confirmSoundEnabled", false),
    confirmSoundAssetSha256 = o.optString("confirmSoundAssetSha256").takeIf { it.isNotBlank() && it != "null" },
    confirmSoundVolume = o.optDouble("confirmSoundVolume", 0.6).toFloat().coerceIn(0f, 1f),
    hapticsEnabled = o.optBoolean("hapticsEnabled", true),
    transitionStyle = enumOrDefault(o.optString("transitionStyle"), TransitionStyle.CRISP),
    reducedMotion = o.optBoolean("reducedMotion", false),
    batteryConsciousRendering = o.optBoolean("batteryConsciousRendering", false),
    ornamentIntensity = o.optDouble("ornamentIntensity", 0.7).toFloat().coerceIn(0f, 1f),
  )

  private fun workspaceToJson(ws: WorkspaceProfile): JSONObject = JSONObject().apply {
    put("id", ws.id)
    put("name", ws.name)
    put("description", ws.description)
    put("pinnedTools", JSONArray().apply { ws.pinnedTools.forEach { put(it) } })
    put("toolbarOrder", JSONArray().apply { ws.toolbarOrder.forEach { put(it) } })
    put("handedness", ws.handedness.name)
    put("density", ws.density.name)
    put("buttonSizeDp", ws.buttonSizeDp)
    put("showGlyphLabels", ws.showGlyphLabels)
    put("defaultHandMode", ws.defaultHandMode)
    put("defaultZoomFit", ws.defaultZoomFit)
    put("openingDestination", ws.openingDestination.name)
    put("inspectorPosition", ws.inspectorPosition.name)
    put("strictTwoFingerPan", ws.strictTwoFingerPan)
    put("isBuiltIn", ws.isBuiltIn)
    put("updatedAt", ws.updatedAt)
  }

  private fun workspaceFromJson(o: JSONObject): WorkspaceProfile {
    val pinned = mutableListOf<String>()
    o.optJSONArray("pinnedTools")?.let { a -> for (i in 0 until a.length()) pinned.add(a.getString(i)) }
    val order = mutableListOf<String>()
    o.optJSONArray("toolbarOrder")?.let { a -> for (i in 0 until a.length()) order.add(a.getString(i)) }
    return WorkspaceProfile(
      id = o.optString("id"),
      name = o.optString("name", "Workspace"),
      description = o.optString("description", ""),
      pinnedTools = pinned.ifEmpty { listOf("TRANSFORM", "TYPE", "COLOR", "LAYERS", "EXPORT") },
      toolbarOrder = order.ifEmpty { listOf("TRANSFORM", "TYPE", "BLEND", "COLOR", "CHROMATIC", "DARKROOM", "DISSECTION", "LAYERS", "EXPORT") },
      handedness = enumOrDefault(o.optString("handedness"), WorkspaceHandedness.RIGHT),
      density = enumOrDefault(o.optString("density"), UiDensityMode.ADAPTIVE),
      buttonSizeDp = o.optInt("buttonSizeDp", 48).coerceIn(48, 64),
      showGlyphLabels = o.optBoolean("showGlyphLabels", true),
      defaultHandMode = o.optBoolean("defaultHandMode", false),
      defaultZoomFit = o.optBoolean("defaultZoomFit", true),
      openingDestination = enumOrDefault(o.optString("openingDestination"), OpeningDestination.THRESHOLD),
      inspectorPosition = enumOrDefault(o.optString("inspectorPosition"), InspectorPosition.BOTTOM),
      strictTwoFingerPan = o.optBoolean("strictTwoFingerPan", true),
      isBuiltIn = o.optBoolean("isBuiltIn", false),
      updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
    )
  }

  private fun identityKitToJson(k: ArtworkIdentityKit): JSONObject = JSONObject().apply {
    put("id", k.id)
    put("name", k.name)
    put("paletteColorsArgb", JSONArray().apply { k.paletteColorsArgb.forEach { put(it) } })
    put("wordmarkText", k.wordmarkText)
    put("wordmarkFontSha256", k.wordmarkFontSha256 ?: JSONObject.NULL)
    put("copyrightLine", k.copyrightLine)
    put("recurringAssetSha256s", JSONArray().apply { k.recurringAssetSha256s.forEach { put(it) } })
    put("defaultExportFormat", k.defaultExportFormat.name)
    put("isBuiltIn", k.isBuiltIn)
    put("updatedAt", k.updatedAt)
  }

  private fun identityKitFromJson(o: JSONObject): ArtworkIdentityKit {
    val cols = mutableListOf<Int>()
    o.optJSONArray("paletteColorsArgb")?.let { a -> for (i in 0 until a.length()) cols.add(a.getInt(i)) }
    val assets = mutableListOf<String>()
    o.optJSONArray("recurringAssetSha256s")?.let { a -> for (i in 0 until a.length()) assets.add(a.getString(i)) }
    return ArtworkIdentityKit(
      id = o.optString("id"),
      name = o.optString("name", "Identity Kit"),
      paletteColorsArgb = cols.ifEmpty { listOf(0xFF100D14.toInt(), 0xFFE7D7B5.toInt()) },
      wordmarkText = o.optString("wordmarkText", "CALLILATHE"),
      wordmarkFontSha256 = o.optString("wordmarkFontSha256").takeIf { it.isNotBlank() && it != "null" },
      copyrightLine = o.optString("copyrightLine", "© Cristofleur"),
      recurringAssetSha256s = assets,
      defaultExportFormat = enumOrDefault(o.optString("defaultExportFormat"), DefaultExportFormat.PNG),
      isBuiltIn = o.optBoolean("isBuiltIn", false),
      updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
    )
  }

  private fun presetToJson(p: SessionPreset): JSONObject = JSONObject().apply {
    put("id", p.id)
    put("name", p.name)
    put("wardrobeId", p.wardrobeId)
    put("workspaceId", p.workspaceId)
    put("identityKitId", p.identityKitId)
    put("applyWardrobe", p.applyWardrobe)
    put("applyWorkspace", p.applyWorkspace)
    put("applyIdentityKit", p.applyIdentityKit)
  }

  private fun presetFromJson(o: JSONObject): SessionPreset = SessionPreset(
    id = o.optString("id"),
    name = o.optString("name", "Session Preset"),
    wardrobeId = o.optString("wardrobeId", VestiaryEngine.ARMED_ELEGANCE_ID),
    workspaceId = o.optString("workspaceId", VestiaryEngine.DEFAULT_WORKSPACE_ID),
    identityKitId = o.optString("identityKitId", VestiaryEngine.DEFAULT_IDENTITY_KIT_ID),
    applyWardrobe = o.optBoolean("applyWardrobe", true),
    applyWorkspace = o.optBoolean("applyWorkspace", true),
    applyIdentityKit = o.optBoolean("applyIdentityKit", false),
  )

  private fun snapshotToJson(s: WardrobeVersionSnapshot): JSONObject = JSONObject().apply {
    put("snapshotId", s.snapshotId)
    put("wardrobeId", s.wardrobeId)
    put("version", s.version)
    put("savedAt", s.savedAt)
    put("note", s.note)
    put("wardrobeJson", s.wardrobeJson)
  }

  private fun snapshotFromJson(o: JSONObject): WardrobeVersionSnapshot = WardrobeVersionSnapshot(
    snapshotId = o.optString("snapshotId"),
    wardrobeId = o.optString("wardrobeId"),
    version = o.optInt("version", 1),
    savedAt = o.optLong("savedAt", System.currentTimeMillis()),
    note = o.optString("note", ""),
    wardrobeJson = o.getString("wardrobeJson"),
  )

  private fun auntieMameToJson(a: AuntieMameConfig): JSONObject = JSONObject().apply {
    put("mode", a.mode.name)
    put("nextLaunchWardrobeId", a.nextLaunchWardrobeId ?: JSONObject.NULL)
    put("entranceOnlyWardrobeId", a.entranceOnlyWardrobeId ?: JSONObject.NULL)
    put("selectedCollectionIds", JSONArray().apply { a.selectedCollectionIds.forEach { put(it) } })
    put("rules", JSONArray().apply {
      a.rules.forEach { r ->
        put(JSONObject().apply {
          put("id", r.id)
          put("label", r.label)
          put("wardrobeId", r.wardrobeId)
          put("daysOfWeek", JSONArray().apply { r.daysOfWeek.forEach { put(it) } })
          put("hour12", r.hour12)
          put("minute", r.minute)
          put("isPm", r.isPm)
          put("enabled", r.enabled)
        })
      }
    })
    put("requirePreviewVeto", a.requirePreviewVeto)
    put("lastAppliedRuleId", a.lastAppliedRuleId ?: JSONObject.NULL)
    put("lastTriggeredDateKey", a.lastTriggeredDateKey ?: JSONObject.NULL)
  }

  private fun auntieMameFromJson(o: JSONObject): AuntieMameConfig {
    val col = mutableSetOf<String>()
    o.optJSONArray("selectedCollectionIds")?.let { a -> for (i in 0 until a.length()) col.add(a.getString(i)) }
    val rules = mutableListOf<AuntieMameRule>()
    o.optJSONArray("rules")?.let { a ->
      for (i in 0 until a.length()) {
        val ro = a.getJSONObject(i)
        val days = mutableSetOf<Int>()
        ro.optJSONArray("daysOfWeek")?.let { da -> for (j in 0 until da.length()) days.add(da.getInt(j)) }
        rules.add(AuntieMameRule(
          id = ro.optString("id"),
          label = ro.optString("label", "Rule"),
          wardrobeId = ro.optString("wardrobeId", VestiaryEngine.ARMED_ELEGANCE_ID),
          daysOfWeek = days,
          hour12 = ro.optInt("hour12", 3).coerceIn(1, 12),
          minute = ro.optInt("minute", 17).coerceIn(0, 59),
          isPm = ro.optBoolean("isPm", true),
          enabled = ro.optBoolean("enabled", true),
        ))
      }
    }
    return AuntieMameConfig(
      mode = enumOrDefault(o.optString("mode"), AuntieMameMode.MANUAL),
      nextLaunchWardrobeId = o.optString("nextLaunchWardrobeId").takeIf { it.isNotBlank() && it != "null" },
      entranceOnlyWardrobeId = o.optString("entranceOnlyWardrobeId").takeIf { it.isNotBlank() && it != "null" },
      selectedCollectionIds = col,
      rules = rules,
      requirePreviewVeto = o.optBoolean("requirePreviewVeto", true),
      lastAppliedRuleId = o.optString("lastAppliedRuleId").takeIf { it.isNotBlank() && it != "null" },
      lastTriggeredDateKey = o.optString("lastTriggeredDateKey").takeIf { it.isNotBlank() && it != "null" },
    )
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
    runCatching { enumValueOf<T>(name) }.getOrDefault(default)
}
