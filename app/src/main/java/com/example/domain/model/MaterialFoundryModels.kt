package com.example.domain.model

import java.util.UUID

/**
 * M4 — Material Foundry: Complete native material-authoring domain model.
 * Separates Texture (pattern/pixels), Finish (simulated 2D light response), and
 * MaterialRecipe (combined scale, direction, edges, wear, seed, and provenance).
 * UI Vestiary materials belong to an independent instance and never reference these recipes.
 */

enum class MaterialSourceKind(val label: String) {
  PROCEDURAL("Procedural"),
  CAPTURED_PHOTO("Captured Swatch"),
  STARTER_STUDY("Study Recipe"),
}

enum class MaterialRepeatMode(val label: String) {
  NONE("Clamp / Raw"),
  OFFSET_WRAP("Offset Wrap"),
  MIRROR_XY("Mirror 2×2"),
  HALF_DROP("Half-Drop"),
}

enum class MaterialProofSurface(val label: String) {
  FLAT_3X3("3×3 Flat"),
  CURVED("Curved Form"),
  GLYPH("Live Glyph"),
}

enum class WearBrushMode(val label: String) {
  POLISH("Polish"),
  TARNISH("Tarnish"),
  CHIP("Chip"),
  ERASE("Erase"),
}

enum class MaterialSpaceMode(val label: String) {
  FOLLOW_OBJECT("Follow Object"),
  WORLD_LOCKED("World Locked"),
}

enum class MaterialRecipeCategory(val label: String) {
  VELVET("Velvet & Cloth"),
  METAL("Metal & Foil"),
  PAPER("Paper & Stone"),
  ORGANIC("Organic & Pearl"),
  PHOTO("Captured Swatch"),
}

/**
 * M4.1: Swatch capture, 4-corner perspective rectification, physical ruler scale,
 * and uneven-illumination removal.
 */
data class SwatchCaptureSpec(
  val sourceSha256: String? = null,
  val originalFileName: String? = null,
  /** 4 corners in normalized 0..1 coordinates: TL, TR, BR, BL. */
  val quadTlX: Float = 0f,
  val quadTlY: Float = 0f,
  val quadTrX: Float = 1f,
  val quadTrY: Float = 0f,
  val quadBrX: Float = 1f,
  val quadBrY: Float = 1f,
  val quadBlX: Float = 0f,
  val quadBlY: Float = 1f,
  val cropRect: NormalizedRect = NormalizedRect(0f, 0f, 1f, 1f),
  /** Optional physical calibration: width of tile in millimeters (null if uncalibrated). */
  val rulerMmPerTile: Float? = null,
  /** Broad uneven-lighting flattening strength (0 = raw, 1 = full flat-field estimate). */
  val flattenLightingStrength: Float = 0f,
  /** Radius fraction of low-frequency illumination estimate. */
  val flattenRadiusFraction: Float = 0.18f,
) {
  val hasPerspectiveCorrection: Boolean
    get() =
      quadTlX != 0f || quadTlY != 0f ||
        quadTrX != 1f || quadTrY != 0f ||
        quadBrX != 1f || quadBrY != 1f ||
        quadBlX != 0f || quadBlY != 1f
}

/**
 * M4.2: Seamless repeat tiling and border join healing.
 */
data class SeamlessRepeatSpec(
  val mode: MaterialRepeatMode = MaterialRepeatMode.OFFSET_WRAP,
  val offsetX: Float = 0.5f,
  val offsetY: Float = 0.5f,
  /** Strength of cosine cross-fade across wrap seams (0 = none, 1 = strong). */
  val healStrength: Float = 0.65f,
  /** Border band width as fraction of tile dimension (0.04..0.35). */
  val seamWidthFraction: Float = 0.16f,
  /** Preview zoom scale multiplier for 3×3 dual-scale inspection. */
  val secondaryScaleMultiplier: Float = 0.45f,
)

/**
 * M4.3: Texture channel configuration (pattern/image pixels only, decoupled from light response).
 */
data class MaterialTextureSpec(
  val sourceKind: MaterialSourceKind = MaterialSourceKind.PROCEDURAL,
  val proceduralKind: ProceduralMaterialKind = ProceduralMaterialKind.VELVET,
  val groundArgb: Int = 0xFF1F101E.toInt(),
  val surfaceArgb: Int = 0xFF6B3156.toInt(),
  val accentArgb: Int = 0xFFC8A477.toInt(),
  val detailScale: Float = 14f,
  val intensityPercent: Float = 72f,
  val fiberDensity: Float = 0.55f,
  val pittingAmount: Float = 0.0f,
  val seed: Int = 17,
  val capture: SwatchCaptureSpec = SwatchCaptureSpec(),
  val repeat: SeamlessRepeatSpec = SeamlessRepeatSpec(),
)

/**
 * M4.3: Finish channel configuration (how the texture responds to the Shared Light Rig).
 * All maps inferred from a single photograph are explicitly 2D estimates, not photogrammetry.
 */
data class MaterialFinishSpec(
  /** Base roughness: 0 = mirror-sharp glint, 1 = matte diffuse. */
  val roughness: Float = 0.45f,
  /** Metallic sheen blend (0 = dielectric, 1 = tinted metallic reflection). */
  val metallic: Float = 0.15f,
  /** Anisotropic fiber/nap direction angle in degrees (0..360). */
  val napAngleDeg: Float = 35f,
  /** Strength of directional nap/silk response when angle diverges from light. */
  val anisotropy: Float = 0.0f,
  /** 2D grayscale relief/emboss depth multiplier (0..1). */
  val reliefDepth: Float = 0.45f,
  /** Independent narrow specular glint intensity (0..1). */
  val glintStrength: Float = 0.35f,
  /** Glint angle offset decoupled from main light direction (-180..180°). */
  val glintOffsetDeg: Float = 0f,
  /** Cool-to-warm reflected rim/edge highlight tint. */
  val rimColorArgb: Int = 0xFFDDE6FF.toInt(),
  /** Edge/contour rim highlight intensity (0..1). */
  val rimStrength: Float = 0.0f,
  /** Recess/occlusion darkening amount (0..1). */
  val occlusionStrength: Float = 0.3f,
  /** Tarnish/patina color pooled into low relief recesses. */
  val tarnishColorArgb: Int = 0xFF3E3122.toInt(),
  /** Tarnish coverage in recesses (0..1). */
  val tarnishAmount: Float = 0.0f,
  /** Color revealed when polished via wear brush. */
  val polishColorArgb: Int = 0xFFE9C878.toInt(),
  /** Color revealed when chipped down to substrate. */
  val chipSubstrateArgb: Int = 0xFF1A1618.toInt(),
  /** Overprint ink simulation opacity (0..1). */
  val overprintAmount: Float = 0.0f,
)

/**
 * M4.4: Non-destructive localized wear/polish/chipping brush stroke.
 */
data class MaterialWearStroke(
  val id: String = UUID.randomUUID().toString(),
  val mode: WearBrushMode = WearBrushMode.POLISH,
  val points: List<NormalizedPoint> = emptyList(),
  val radiusFraction: Float = 0.08f,
  val strength: Float = 0.85f,
  val hardness: Float = 0.55f,
)

/**
 * M4.5: One shared virtual lighting instrument placed once across artwork.
 * Explicitly selects which finishes/properties respond. Flat photographs cannot
 * reveal genuinely hidden 3D geometry.
 */
data class SharedLightRig(
  val enabled: Boolean = true,
  val azimuthDeg: Float = 135f,
  val elevationDeg: Float = 42f,
  val intensity: Float = 0.78f,
  val colorArgb: Int = 0xFFFFE8C4.toInt(),
  val warmth: Float = 0.12f,
  val ambient: Float = 0.28f,
  val castShadowStrength: Float = 0.35f,
  val linkFoil: Boolean = true,
  val linkFibers: Boolean = true,
  val linkEmboss: Boolean = true,
  val linkCastShadow: Boolean = true,
  val lockedForExport: Boolean = false,
) {
  companion object {
    const val HONEST_RELIEF_DISCLOSURE =
      "Simulated 2D lighting from relief estimates or explicit masks; flat photos cannot reveal hidden 3D geometry."
  }
}

/**
 * M4.7: Material genealogy and provenance record.
 */
data class MaterialProvenance(
  val parentRecipeId: String? = null,
  val parentRecipeName: String? = null,
  val forkedAt: Long? = null,
  val authorNote: String = "",
  val rightsNote: String = "Original / owner-supplied input",
  val studyOrigin: String? = null,
  val isEstimatedMaps: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Immutable historical revision snapshot inside a recipe.
 */
data class MaterialRevisionEntry(
  val id: String = UUID.randomUUID().toString(),
  val label: String,
  val timestamp: Long = System.currentTimeMillis(),
  val texture: MaterialTextureSpec,
  val finish: MaterialFinishSpec,
  val wearStrokes: List<MaterialWearStroke>,
  val lightSnapshot: SharedLightRig,
)

/**
 * Complete editable M4 Material Recipe combining Texture, Finish, Scale, Direction,
 * Edge treatment, Wear strokes, and Genealogy/Provenance.
 */
data class MaterialRecipe(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val category: MaterialRecipeCategory = MaterialRecipeCategory.VELVET,
  val tags: List<String> = emptyList(),
  val texture: MaterialTextureSpec = MaterialTextureSpec(),
  val finish: MaterialFinishSpec = MaterialFinishSpec(),
  val wearStrokes: List<MaterialWearStroke> = emptyList(),
  val tileScale: Float = 1f,
  val tileRotationDeg: Float = 0f,
  val edgeSoftness: Float = 0.0f,
  val provenance: MaterialProvenance = MaterialProvenance(),
  val revisions: List<MaterialRevisionEntry> = emptyList(),
)

/**
 * M4.6: Extra binding metadata attached to Text/Shape/Group layers alongside E02 MaterialFillSpec.
 * Stored backward-compatibly in `extraFieldsJson` under `m4_materialBinding`.
 */
data class MaterialFillBinding(
  val recipeId: String? = null,
  val recipeName: String? = null,
  /** True = single continuous material across whole word; false = independent grain per glyph. */
  val continuousAcrossWord: Boolean = true,
  /** FOLLOW_OBJECT moves with layer transform; WORLD_LOCKED stays fixed in canvas coordinates. */
  val spaceMode: MaterialSpaceMode = MaterialSpaceMode.FOLLOW_OBJECT,
  /** Optional simulated emboss edge highlight drawn on glyph/shape contours. */
  val embossEdgeStrength: Float = 0.0f,
  /** Overprint blend weighting against underlying canvas color. */
  val overprintAmount: Float = 0.0f,
  /** Deterministic seed used for per-glyph offset diversification. */
  val glyphSeed: Int = 17,
) {
  val isDefault: Boolean
    get() = recipeId == null && continuousAcrossWord && spaceMode == MaterialSpaceMode.FOLLOW_OBJECT &&
      embossEdgeStrength <= 0.001f && overprintAmount <= 0.001f
}

/**
 * Objective diagnostics measuring seam energy before/after border healing and render timing.
 */
data class MaterialDiagnosticMetrics(
  val rawSeamEnergy: Float = 0f,
  val healedSeamEnergy: Float = 0f,
  val reductionPercent: Float = 0f,
  val renderDurationMs: Long = 0L,
  val sizePx: Int = 0,
)

/**
 * Root persisted state stored atomically under `files/materials/foundry_library.json`.
 */
data class MaterialLibraryState(
  val version: Int = 1,
  val activeRecipeId: String? = null,
  val sharedLight: SharedLightRig = SharedLightRig(),
  val recipes: List<MaterialRecipe> = emptyList(),
)

/**
 * The three Magnum Opus Section 8 starter study recipes.
 * Editable and duplicable — never hardcoded lock-ins.
 */
object MaterialStarterStudies {
  const val STUDY_ID_VELVET = "study_noir_plum_velvet"
  const val STUDY_ID_GOLD = "study_rotting_gold"
  const val STUDY_ID_PEARL = "study_necrotic_pearl"

  fun createAll(): List<MaterialRecipe> = listOf(
    noirPlumVelvet(),
    rottingGold(),
    necroticPearl(),
  )

  fun noirPlumVelvet(): MaterialRecipe = MaterialRecipe(
    id = STUDY_ID_VELVET,
    name = "Noir Plum Silk Velvet",
    category = MaterialRecipeCategory.VELVET,
    tags = listOf("study", "velvet", "plum", "anisotropic", "fleurographia"),
    texture = MaterialTextureSpec(
      sourceKind = MaterialSourceKind.STARTER_STUDY,
      proceduralKind = ProceduralMaterialKind.VELVET,
      groundArgb = 0xFF1D0D1B.toInt(),
      surfaceArgb = 0xFF6B2651.toInt(),
      accentArgb = 0xFFAE5A8C.toInt(),
      detailScale = 18f,
      intensityPercent = 78f,
      fiberDensity = 0.78f,
      seed = 104,
      repeat = SeamlessRepeatSpec(mode = MaterialRepeatMode.OFFSET_WRAP, healStrength = 0.72f, seamWidthFraction = 0.18f),
    ),
    finish = MaterialFinishSpec(
      roughness = 0.58f,
      metallic = 0.22f,
      napAngleDeg = 42f,
      anisotropy = 0.88f,
      reliefDepth = 0.55f,
      glintStrength = 0.42f,
      rimColorArgb = 0xFFD995C0.toInt(),
      rimStrength = 0.35f,
      occlusionStrength = 0.48f,
      polishColorArgb = 0xFFC86DA3.toInt(),
    ),
    provenance = MaterialProvenance(
      authorNote = "Sampled plum ground, directional fibers, soft folds, dark occlusion. Turn nap angle against light to shift character without color swap.",
      studyOrigin = "Magnum Opus §8 — Noir Plum Silk Velvet",
    ),
  )

  fun rottingGold(): MaterialRecipe = MaterialRecipe(
    id = STUDY_ID_GOLD,
    name = "Rotting Gold",
    category = MaterialRecipeCategory.METAL,
    tags = listOf("study", "gold", "tarnish", "pitting", "wear"),
    texture = MaterialTextureSpec(
      sourceKind = MaterialSourceKind.STARTER_STUDY,
      proceduralKind = ProceduralMaterialKind.BRUSHED_METAL,
      groundArgb = 0xFF4F3B1F.toInt(),
      surfaceArgb = 0xFFD2A453.toInt(),
      accentArgb = 0xFFF7E0A3.toInt(),
      detailScale = 15f,
      intensityPercent = 82f,
      fiberDensity = 0.48f,
      pittingAmount = 0.68f,
      seed = 217,
      repeat = SeamlessRepeatSpec(mode = MaterialRepeatMode.OFFSET_WRAP, healStrength = 0.68f, seamWidthFraction = 0.16f),
    ),
    finish = MaterialFinishSpec(
      roughness = 0.32f,
      metallic = 0.92f,
      napAngleDeg = 18f,
      anisotropy = 0.45f,
      reliefDepth = 0.72f,
      glintStrength = 0.82f,
      rimColorArgb = 0xFFFFEAB0.toInt(),
      rimStrength = 0.52f,
      occlusionStrength = 0.45f,
      tarnishColorArgb = 0xFF2B241A.toInt(),
      tarnishAmount = 0.58f,
      polishColorArgb = 0xFFFFE394.toInt(),
      chipSubstrateArgb = 0xFF1F1610.toInt(),
    ),
    wearStrokes = listOf(
      MaterialWearStroke(
        id = "rotting_gold_initial_polish",
        mode = WearBrushMode.POLISH,
        points = listOf(
          NormalizedPoint(0.28f, 0.72f),
          NormalizedPoint(0.45f, 0.50f),
          NormalizedPoint(0.66f, 0.30f),
        ),
        radiusFraction = 0.11f,
        strength = 0.9f,
        hardness = 0.5f,
      ),
    ),
    provenance = MaterialProvenance(
      authorNote = "Warm metal, tarnish pooled in recesses, two scales of pitting, cleaner raised edges. Drag across a worn initial to polish a glint path.",
      studyOrigin = "Magnum Opus §8 — Rotting Gold",
    ),
  )

  fun necroticPearl(): MaterialRecipe = MaterialRecipe(
    id = STUDY_ID_PEARL,
    name = "The Necrotic Pearl",
    category = MaterialRecipeCategory.ORGANIC,
    tags = listOf("study", "pearl", "obsidian", "rim", "undulation"),
    texture = MaterialTextureSpec(
      sourceKind = MaterialSourceKind.STARTER_STUDY,
      proceduralKind = ProceduralMaterialKind.MARBLE,
      groundArgb = 0xFF0A090D.toInt(),
      surfaceArgb = 0xFF23202A.toInt(),
      accentArgb = 0xFF4A4558.toInt(),
      detailScale = 22f,
      intensityPercent = 76f,
      fiberDensity = 0.35f,
      pittingAmount = 0.18f,
      seed = 309,
      repeat = SeamlessRepeatSpec(mode = MaterialRepeatMode.MIRROR_XY, healStrength = 0.6f, seamWidthFraction = 0.16f),
    ),
    finish = MaterialFinishSpec(
      roughness = 0.20f,
      metallic = 0.52f,
      napAngleDeg = 128f,
      anisotropy = 0.35f,
      reliefDepth = 0.62f,
      glintStrength = 0.88f,
      glintOffsetDeg = 14f,
      rimColorArgb = 0xFFB6D2EE.toInt(),
      rimStrength = 0.82f,
      occlusionStrength = 0.55f,
      polishColorArgb = 0xFFEEE4D4.toInt(),
    ),
    provenance = MaterialProvenance(
      authorNote = "Irregular black field, cool reflected edge, narrow warm highlight, subtle undulation. Sweep the light until a contour sliver vanishes.",
      studyOrigin = "Magnum Opus §8 — The Necrotic Pearl",
    ),
  )
}
