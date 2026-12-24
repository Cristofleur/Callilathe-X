package com.example.domain.model

import java.util.UUID

// ──────────────────────────────────────────────────────────────────────────────
// M3.1 — THE NEGATIVE (Ingestion, Contact Sheet, Metadata, History, RAW Notice)
// ──────────────────────────────────────────────────────────────────────────────

enum class PhotoRawDecodeStatus(val label: String, val note: String) {
  STANDARD_RASTER(
    label = "Standard Raster",
    note = "Decoded directly from local SDR image file (JPEG/PNG/WEBP/BMP).",
  ),
  RAW_EMBEDDED_PREVIEW_ONLY(
    label = "RAW — Embedded Preview Only",
    note = "Container is a camera RAW/DNG file; decoding uses an embedded JPEG/rendered preview, NOT true Bayer sensor RAW demosaicing.",
  ),
  RAW_UNSUPPORTED_RESEARCH(
    label = "RAW — Unsupported Research Format",
    note = "No verified offline Bayer demosaicing decoder is bundled for this camera RAW container.",
  ),
}

enum class NegativeFlag(val label: String) {
  NONE("None"),
  PICK("Pick"),
  REJECT("Reject"),
}

data class NegativeMetadata(
  val mimeType: String = "image/jpeg",
  val originalFileName: String = "negative.jpg",
  val byteSize: Long = 0L,
  val widthPx: Int = 0,
  val heightPx: Int = 0,
  val exifOrientation: Int = 1,
  val cameraMake: String? = null,
  val cameraModel: String? = null,
  val lensModel: String? = null,
  val focalLengthMm: String? = null,
  val aperture: String? = null,
  val shutterSpeed: String? = null,
  val isoSpeed: String? = null,
  val dateTaken: String? = null,
  val colorSpaceLabel: String? = null,
  val decodeStatus: PhotoRawDecodeStatus = PhotoRawDecodeStatus.STANDARD_RASTER,
  val decodeDetail: String = PhotoRawDecodeStatus.STANDARD_RASTER.note,
)

data class NegativeHistoryEntry(
  val id: String = UUID.randomUUID().toString(),
  val label: String,
  val timestampMs: Long = System.currentTimeMillis(),
  val recipe: DarkroomDevelopRecipe,
)

// ──────────────────────────────────────────────────────────────────────────────
// M3.2 — THE ANATOMY OF LIGHT (Parametric Tone, 3-Way Color Grading, Clipping)
// ──────────────────────────────────────────────────────────────────────────────

enum class ClippingDisplayMode(val label: String) {
  OFF("Off"),
  SHADOWS("Shadows"),
  HIGHLIGHTS("Highlights"),
  BOTH("Both"),
}

data class ColorWheelVector(
  val r: Float = 0f,     // -1..1
  val g: Float = 0f,     // -1..1
  val b: Float = 0f,     // -1..1
  val luma: Float = 0f,  // -1..1
) {
  val isIdentity: Boolean
    get() = kotlin.math.abs(r) < 0.001f &&
      kotlin.math.abs(g) < 0.001f &&
      kotlin.math.abs(b) < 0.001f &&
      kotlin.math.abs(luma) < 0.001f
}

data class ThreeWayColorGrade(
  val shadowsLift: ColorWheelVector = ColorWheelVector(),
  val midtonesGamma: ColorWheelVector = ColorWheelVector(),
  val highlightsGain: ColorWheelVector = ColorWheelVector(),
  val balance: Float = 0f,        // -100..100 shifts midtone pivot
  val blending: Float = 50f,      // 0..100 overlap smoothness
  val protectHighlights: Boolean = true,
) {
  val isIdentity: Boolean
    get() = shadowsLift.isIdentity && midtonesGamma.isIdentity && highlightsGain.isIdentity
}

data class ParametricToneBands(
  val blacksBand: Float = 0f,     // -100..100
  val shadowsBand: Float = 0f,    // -100..100
  val midtonesBand: Float = 0f,   // -100..100
  val highlightsBand: Float = 0f, // -100..100
  val whitesBand: Float = 0f,     // -100..100
  val shadowSplit: Float = 0.25f, // 0.1..0.45
  val midSplit: Float = 0.50f,    // 0.35..0.65
  val highlightSplit: Float = 0.75f, // 0.55..0.90
) {
  val isIdentity: Boolean
    get() = blacksBand == 0f && shadowsBand == 0f && midtonesBand == 0f &&
      highlightsBand == 0f && whitesBand == 0f
}

data class WhiteBalanceSample(
  val normX: Float,
  val normY: Float,
  val sampledTempShift: Float,
  val sampledTintShift: Float,
  val sourceNote: String = "Rendered RGB white-balance shift (non-RAW SDR)",
)

// ──────────────────────────────────────────────────────────────────────────────
// M3.3 — CHROMATIC SOVEREIGNTY (Sampled H/S/L Ranges, Protected Regions, Masks)
// ──────────────────────────────────────────────────────────────────────────────

enum class MaskCombineOp(val label: String) {
  UNION("Union (+)"),
  SUBTRACT("Subtract (−)"),
  INTERSECT("Intersect (∩)"),
}

enum class ComposableMaskKind(val label: String) {
  BRUSH("Brush"),
  POLYGON("Polygon"),
  GRADIENT("Gradient"),
  HUE_RANGE("Hue Range"),
  LUMINANCE_RANGE("Luminance"),
}

data class ComposableMaskNode(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Mask",
  val kind: ComposableMaskKind = ComposableMaskKind.POLYGON,
  val combineOp: MaskCombineOp = MaskCombineOp.UNION,
  val invert: Boolean = false,
  val enabled: Boolean = true,
  val feather: Float = 0.08f,           // 0..1
  val density: Float = 1f,              // 0..1
  val brushPoints: List<NormalizedPoint> = emptyList(),
  val brushRadius: Float = 0.06f,       // normalized fraction of min dimension
  val polygonPoints: List<NormalizedPoint> = emptyList(),
  val gradStartX: Float = 0.5f,
  val gradStartY: Float = 0.0f,
  val gradEndX: Float = 0.5f,
  val gradEndY: Float = 1.0f,
  val isRadial: Boolean = false,
  val radialRadius: Float = 0.35f,
  val hueCenterDeg: Float = 0f,
  val hueWidthDeg: Float = 28f,
  val satMin: Float = 0.2f,
  val lumMin: Float = 0.0f,
  val lumMax: Float = 1.0f,
  val falloff: Float = 0.15f,
)

data class ProtectedSamplePin(
  val id: String = UUID.randomUUID().toString(),
  val label: String = "Protected",
  val normX: Float = 0.5f,
  val normY: Float = 0.5f,
  val radiusFraction: Float = 0.06f,
  val baseRgbArgb: Int = 0xFF808080.toInt(),
  val toleranceDeltaE: Float = 8f,
)

data class ColorRangeSelection(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Color Range",
  val enabled: Boolean = true,
  val centerHueDeg: Float = 0f,         // 0..360
  val centerSat: Float = 0.8f,          // 0..1
  val centerLum: Float = 0.5f,          // 0..1
  val hueBandwidthDeg: Float = 26f,     // 4..120
  val satBandwidth: Float = 0.55f,      // 0.05..1
  val lumBandwidth: Float = 0.65f,      // 0.05..1
  val falloff: Float = 0.35f,           // 0.02..1
  val hueShiftDeg: Float = 0f,          // -180..180
  val satShift: Float = 0f,             // -100..100
  val lumShift: Float = 0f,             // -100..100
  val preserveSpeculars: Boolean = true,
  val regionMaskId: String? = null,     // optional link to a ComposableMaskNode list group or single node
  val regionMaskNodes: List<ComposableMaskNode> = emptyList(),
  val protectedRegions: List<ProtectedSamplePin> = emptyList(),
  val targetColorHex: String? = null,
)

// ──────────────────────────────────────────────────────────────────────────────
// M3.4 — DISSECTION SUPREME (Alpha Refinement, Proofs, Shadows, Bulk Queue)
// ──────────────────────────────────────────────────────────────────────────────

enum class BackgroundProofMode(val label: String) {
  TRANSPARENT_CHECKER("Checker"),
  IVORY("Ivory"),
  BLACK("Black"),
  POISON_GOLD("Poison Gold"),
  NEUTRAL_GRAY("Neutral 50%"),
  CUSTOM("Custom"),
  MASK_GRAYSCALE("Mask Matte"),
  UNCERTAIN_BAND("Uncertain Band"),
}

data class DissectionSupremeParams(
  val mode: SegmentationMode = SegmentationMode.OFFLINE_SUBJECT,
  val colorKeyTolerance: Float = 38f,
  val edgeShiftPx: Int = 0,               // -8..8 (negative erodes, positive dilates)
  val smoothness: Float = 0.35f,          // 0..1 guided filter smoothing strength
  val featherPx: Float = 1.5f,            // 0..12
  val decontaminateStrength: Float = 0.45f, // 0..1
  val uncertainBandLow: Float = 0.12f,    // alpha range counted as uncertain
  val uncertainBandHigh: Float = 0.88f,
  val preservePartialAlpha: Boolean = true,
  val extractShadowLayer: Boolean = false,
  val shadowThreshold: Float = 0.55f,     // 0.1..0.95 darker-than-bg factor
  val shadowOpacity: Float = 0.65f,       // 0..1
  val shadowBlurPx: Float = 4f,           // 0..16
  val shadowTintArgb: Int = 0xFF14101A.toInt(),
  val scribbles: List<DissectionScribblePoint> = emptyList(),
)

enum class BulkDissectionStatus {
  PENDING,
  RUNNING,
  SUCCEEDED,
  FAILED,
  CANCELLED,
}

data class BulkDissectionItemState(
  val id: String,
  val name: String,
  val status: BulkDissectionStatus = BulkDissectionStatus.PENDING,
  val retryCount: Int = 0,
  val error: String? = null,
  val isolatedAssetSha256: String? = null,
  val maskMatte: MaskOp.AlphaMatte? = null,
)

// ──────────────────────────────────────────────────────────────────────────────
// M3.5 — THE ANATOMIST (Dodge/Burn, Explicit-Source Heal/Clone, Detail, Geom)
// ──────────────────────────────────────────────────────────────────────────────

enum class TonalTargetRange(val label: String) {
  SHADOWS("Shadows"),
  MIDTONES("Midtones"),
  HIGHLIGHTS("Highlights"),
}

data class DodgeBurnStroke(
  val id: String = UUID.randomUUID().toString(),
  val isDodge: Boolean = true,            // true = lighten, false = burn/darken
  val exposureEV: Float = 0.35f,          // 0.05..2.0
  val targetRange: TonalTargetRange = TonalTargetRange.MIDTONES,
  val diameterFraction: Float = 0.06f,    // 0.005..0.35
  val softness: Float = 0.7f,             // 0..1
  val points: List<NormalizedPoint> = emptyList(),
  val enabled: Boolean = true,
)

enum class RetouchToolMode(val label: String) {
  CLONE("Clone"),
  HEAL("Heal"),
}

data class DarkroomRetouchStroke(
  val id: String = UUID.randomUUID().toString(),
  val mode: RetouchToolMode = RetouchToolMode.HEAL,
  val sourceNormX: Float? = null,         // MUST be explicitly supplied; null = no-op
  val sourceNormY: Float? = null,
  val destPoints: List<NormalizedPoint> = emptyList(),
  val diameterFraction: Float = 0.045f,
  val softness: Float = 0.65f,
  val opacity: Float = 1f,
  val enabled: Boolean = true,
)

data class DetailCorrectionParams(
  val textureAwareSharpen: Float = 0f,    // 0..100
  val sharpenRadius: Float = 1.2f,        // 0.5..3.0
  val sharpenThreshold: Float = 4f,       // 0..32 (suppresses sharpening flat noise)
  val broadDetail: Float = 0f,            // -100..100 (mid-frequency clarity)
  val fineDetail: Float = 0f,             // -100..100 (high-frequency texture)
  val lumaNoiseReduction: Float = 0f,     // 0..100
  val chromaNoiseReduction: Float = 0f,   // 0..100
) {
  val isIdentity: Boolean
    get() = textureAwareSharpen == 0f && broadDetail == 0f && fineDetail == 0f &&
      lumaNoiseReduction == 0f && chromaNoiseReduction == 0f
}

data class GeometryCorrectionParams(
  val horizonDeg: Float = 0f,             // -45..45
  val perspectiveX: Float = 0f,           // -40..40 horizontal keystone
  val perspectiveY: Float = 0f,           // -40..40 vertical keystone
  val autoCrop: Boolean = true,
) {
  val isIdentity: Boolean
    get() = kotlin.math.abs(horizonDeg) < 0.05f &&
      kotlin.math.abs(perspectiveX) < 0.05f &&
      kotlin.math.abs(perspectiveY) < 0.05f
}

// ──────────────────────────────────────────────────────────────────────────────
// M3.6 — ATMOSPHERIC OPTICS (Reorderable Stack, Finishes, Skeptical Mirror)
// ──────────────────────────────────────────────────────────────────────────────

enum class OpticalEffectKind(val label: String) {
  LUT("3D LUT"),
  SPLIT_TONE("Split Tone"),
  GRAIN("Film Grain"),
  HALATION("Halation"),
  DIFFUSION("Diffusion"),
  VIGNETTE("Vignette"),
  DIRECTED_LIGHT("Directed Light"),
  INCISION_OF_LIGHT("Incision of Light"),
  CHROMATIC_ABERRATION("Chromatic Aberr."),
  LIGHT_LEAK("Light Leak"),
}

data class OpticalEffectNode(
  val id: String = UUID.randomUUID().toString(),
  val kind: OpticalEffectKind,
  val label: String = kind.label,
  val enabled: Boolean = true,
  val intensity: Float = 50f,             // 0..100
  val params: Map<String, Float> = emptyMap(),
)

data class PhotoFinishPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val description: String = "",
  val effects: List<OpticalEffectNode> = emptyList(),
  val colorGrade: ThreeWayColorGrade = ThreeWayColorGrade(),
  val masterCurve: List<CurvePoint> = OpticalGradeState.defaultCurve(),
  val lutName: String? = null,
  val lutSize: Int = 0,
  val lutDataFlatRgb: List<Float> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
)

/**
 * Preview-only inspection aids ("Skeptical Mirror").
 * STRICT CONTRACT: never applied inside export rendering paths.
 */
data class SkepticalInspectionState(
  val mirrored: Boolean = false,
  val grayscale: Boolean = false,
  val thumbnailView: Boolean = false,
  val actualPixelZoom: Boolean = false,
  val neutralBackground: Boolean = false,
  val sweepHardSideLight: Boolean = false,
  val hardLightAngleDeg: Float = 35f,
  val showClipping: ClippingDisplayMode = ClippingDisplayMode.OFF,
  val showAffectedRangeOverlay: Boolean = false,
  val activeRangeOverlayIndex: Int? = null,
) {
  val hasAnyAidActive: Boolean
    get() = mirrored || grayscale || thumbnailView || actualPixelZoom ||
      neutralBackground || sweepHardSideLight || showClipping != ClippingDisplayMode.OFF ||
      showAffectedRangeOverlay
}

// ──────────────────────────────────────────────────────────────────────────────
// M3.7 — THE CONTACT CHAMBER (Selective Sync, Batch Export, Sessions)
// ──────────────────────────────────────────────────────────────────────────────

/**
 * Selective sync flags for copying approved development properties across a sitting.
 * STRICT DEFAULT: crop, localMasks, retouching, and subjectCorrections are FALSE.
 */
data class SyncPropertyMask(
  val exposureAndWhiteBalance: Boolean = true,
  val tonalAndCurves: Boolean = true,
  val threeWayColorGrade: Boolean = true,
  val globalHslRanges: Boolean = false,
  val opticalEffectsStack: Boolean = true,
  val lut: Boolean = true,
  val detailCorrections: Boolean = false,
  val geometry: Boolean = false,
  // Explicitly excluded by default per M3.7 / Magnum Opus §5:
  val crop: Boolean = false,
  val localMasks: Boolean = false,
  val retouching: Boolean = false,
  val subjectCorrections: Boolean = false,
)

enum class ExportFormatKind(val label: String, val extension: String) {
  PNG("PNG (Lossless SDR)", "png"),
  JPEG("JPEG (SDR)", "jpg"),
  WEBP("WEBP (SDR)", "webp"),
}

data class BatchExportItemConfig(
  val negativeId: String,
  val format: ExportFormatKind = ExportFormatKind.JPEG,
  val jpegQuality: Int = 92,
  val maxLongEdgePx: Int = 2048,
  val includeMetadataNote: Boolean = true,
  val fileNameStem: String = "",
)

data class DarkroomDevelopRecipe(
  val grade: OpticalGradeState = OpticalGradeState(),
  val parametricTone: ParametricToneBands = ParametricToneBands(),
  val threeWayGrade: ThreeWayColorGrade = ThreeWayColorGrade(),
  val colorRanges: List<ColorRangeSelection> = emptyList(),
  val composableMasks: List<ComposableMaskNode> = emptyList(),
  val protectedPins: List<ProtectedSamplePin> = emptyList(),
  val dodgeBurnStrokes: List<DodgeBurnStroke> = emptyList(),
  val healCloneStrokes: List<DarkroomRetouchStroke> = emptyList(),
  val detail: DetailCorrectionParams = DetailCorrectionParams(),
  val geometry: GeometryCorrectionParams = GeometryCorrectionParams(),
  val effectStack: List<OpticalEffectNode> = emptyList(),
  val crop: CropInsets = CropInsets(),
  val dissectionParams: DissectionSupremeParams? = null,
  val activeLutName: String? = null,
  val activeLutSize: Int = 0,
  val activeLutFlatRgb: List<Float> = emptyList(),
)

data class NegativeAsset(
  val id: String = UUID.randomUUID().toString(),
  val displayName: String,
  val assetSha256: String,
  val groupLabel: String = "Sitting A",
  val rating: Int = 0,                     // 0..5
  val flag: NegativeFlag = NegativeFlag.NONE,
  val isReference: Boolean = false,
  val linkedEyeNormX: Float = 0.5f,
  val linkedEyeNormY: Float = 0.38f,
  val metadata: NegativeMetadata = NegativeMetadata(),
  val recipe: DarkroomDevelopRecipe = DarkroomDevelopRecipe(),
  val history: List<NegativeHistoryEntry> = emptyList(),
  val lastAcceptedRevisionId: String? = null,
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class DarkroomSession(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val notes: String = "",
  val negatives: List<NegativeAsset> = emptyList(),
  val selectedNegativeId: String? = null,
  val compareNegativeId: String? = null,
  val finishes: List<PhotoFinishPreset> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class DarkroomPerfMetrics(
  val durationMs: Long,
  val estimatedPeakBytes: Long,
  val widthPx: Int,
  val heightPx: Int,
  val tileCount: Int,
  val modeLabel: String,
)
