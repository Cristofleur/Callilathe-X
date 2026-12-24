package com.example.domain.model

import java.util.UUID

// ─── E02: Material Imbuement ─────────────────────────────────────────────────

data class MaterialFillSpec(
  val enabled: Boolean = false,
  val assetSha256: String? = null,
  val scale: Float = 1f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val rotationDeg: Float = 0f,
  val repeatX: Boolean = true,
  val repeatY: Boolean = true,
  val mirrorX: Boolean = false,
  val mirrorY: Boolean = false,
  val tintArgb: Int = 0xFFFFFFFF.toInt(),
  val tintAmount: Float = 0f,
  val opacity: Float = 1f,
  val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
)

data class CustomPathPoint(
  val x: Float, // normalized -0.5..0.5 relative to layer box
  val y: Float,
  val cx1: Float? = null,
  val cy1: Float? = null,
  val cx2: Float? = null,
  val cy2: Float? = null,
)

// ─── E03: Surgical Dissection ────────────────────────────────────────────────

data class DissectionScribblePoint(
  val x: Float,
  val y: Float,
  val isForeground: Boolean,
  val radiusFraction: Float = 0.04f,
)

data class DissectionRefineOptions(
  val erodeDilatePx: Int = 0, // -8..8
  val decontaminateStrength: Float = 0.45f, // 0..1
  val featherPx: Float = 1.5f,
  val guidedRadius: Int = 4,
  val guidedEps: Float = 0.008f,
  val maskOnlyPreview: Boolean = false,
  val scribbles: List<DissectionScribblePoint> = emptyList(),
)

// ─── E04: Unbounded Canvas ───────────────────────────────────────────────────

enum class CanvasMode(val label: String) {
  FIXED("Fixed"),
  VERTICAL_EXPAND("Vertical Roll"),
  HORIZONTAL_EXPAND("Horizontal Strip"),
  FREEFORM("Freeform"),
}

data class ArtboardRegion(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Artboard",
  val left: Float = 0f,
  val top: Float = 0f,
  val width: Float = 1080f,
  val height: Float = 1080f,
)

data class GuideLine(
  val id: String = UUID.randomUUID().toString(),
  val isVertical: Boolean = true,
  val positionPx: Float = 0f,
)

data class CarouselSliceSpec(
  val enabled: Boolean = false,
  val sliceCount: Int = 3,
  val overlapPx: Int = 0,
)

data class CanvasBoundsConfig(
  val mode: CanvasMode = CanvasMode.FIXED,
  val autoExpandPaddingPx: Int = 240,
  val showRulers: Boolean = false,
  val showGuides: Boolean = true,
  val showSafeZone: Boolean = false,
  val bleedPx: Int = 0,
  val artboards: List<ArtboardRegion> = emptyList(),
  val guides: List<GuideLine> = emptyList(),
  val carousel: CarouselSliceSpec = CarouselSliceSpec(),
) {
  val isDefault: Boolean
    get() = mode == CanvasMode.FIXED && !showRulers && !showSafeZone && bleedPx == 0 &&
      artboards.isEmpty() && guides.isEmpty() && !carousel.enabled
}

// ─── E06: Typographic Faculties ──────────────────────────────────────────────

data class VariableFontAxes(
  val weight: Float = 400f,      // 100..900
  val width: Float = 100f,       // 50..200
  val slant: Float = 0f,         // -20..20
  val opticalSize: Float = 36f,  // 6..144
) {
  val isDefault: Boolean
    get() = weight == 400f && width == 100f && slant == 0f && opticalSize == 36f
}

data class TypographicStylePreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val fontSha256: String? = null,
  val fontDisplayName: String = "Bodoni Moda Italic",
  val fontSizePx: Float = 140f,
  val letterSpacingPx: Float = 0f,
  val lineHeightMultiplier: Float = 1.2f,
  val colorArgb: Int = 0xFFE7D7B5.toInt(),
  val letterCase: LetterCaseMode = LetterCaseMode.NORMAL,
  val outlineOnly: Boolean = false,
  val strokeWidthPx: Float = 0f,
  val strokeColorArgb: Int = 0xFFFFFFFF.toInt(),
  val sorcery: TypographicSorceryState = TypographicSorceryState(),
  val materialFill: MaterialFillSpec = MaterialFillSpec(),
  val variableAxes: VariableFontAxes = VariableFontAxes(),
  val updatedAt: Long = System.currentTimeMillis(),
)

// ─── E07: Experimental Artistic Faculties ────────────────────────────────────

enum class LightArchitectMode(val label: String) {
  SPOT("Spotlight"),
  LINEAR("Directional"),
  RIM("Rim Halo"),
  VOLUMETRIC("Volumetric Shaft"),
  CAUSTIC("Caustic Glow"),
}

data class LightArchitectState(
  val enabled: Boolean = false,
  val mode: LightArchitectMode = LightArchitectMode.SPOT,
  val lightX: Float = 0.35f,
  val lightY: Float = 0.28f,
  val angleDeg: Float = 35f,
  val radius: Float = 0.65f,
  val intensity: Float = 0.55f,
  val warmth: Float = 0.15f, // -1 cool .. +1 warm
  val colorArgb: Int = 0xFFFFE6B8.toInt(),
  val ambientStrength: Float = 0.25f,
  val shadowOpacity: Float = 0.4f,
)

enum class OrnamentKind(val label: String) {
  FRAME("Double Frame"),
  CORNER_BLOOM("Corner Flourish"),
  DIVIDER("Star Divider"),
  DIAMOND_CHAIN("Diamond Chain"),
  ARCH("Gothic Arch"),
  SEAL("Crest Seal"),
}

data class OrnamentSpec(
  val enabled: Boolean = false,
  val kind: OrnamentKind = OrnamentKind.FRAME,
  val colorArgb: Int = 0xFF97845B.toInt(),
  val strokeWidthPx: Float = 4f,
  val density: Int = 7,
  val symmetry: Boolean = true,
  val scale: Float = 0.9f,
  val opacity: Float = 0.92f,
)

enum class SurfaceFinishKind(val label: String) {
  NONE("None"),
  EMBOSS("Emboss"),
  BEVEL("Bevel"),
  FOIL_GOLD("Gold Foil"),
  FOIL_CRIMSON("Crimson Foil"),
  CHROME("Liquid Chrome"),
  HOLOGRAPHIC("Holographic"),
  GLOSS("Lacquer Gloss"),
}

data class SurfaceSimulatorState(
  val enabled: Boolean = false,
  val finish: SurfaceFinishKind = SurfaceFinishKind.NONE,
  val depth: Float = 0.45f,
  val angleDeg: Float = 135f,
  val highlightStrength: Float = 0.6f,
  val roughness: Float = 0.3f,
  val hueShiftDeg: Float = 0f,
)

data class RealityBranch(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val documentJson: String,
  val createdAt: Long = System.currentTimeMillis(),
)

enum class SpecimenItemKind(val label: String) {
  IMAGE("Image"),
  PALETTE("Palette"),
  FONT("Font"),
  NOTE("Note"),
}

data class SpecimenBoardItem(
  val id: String = UUID.randomUUID().toString(),
  val kind: SpecimenItemKind = SpecimenItemKind.NOTE,
  val label: String,
  val content: String = "",
  val refId: String? = null,
  val colorArgb: Int = 0xFF39234F.toInt(),
  val createdAt: Long = System.currentTimeMillis(),
)

// ─── E08: Identity & Production Automation ───────────────────────────────────

data class IdentityKit(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val description: String = "",
  val primaryFontSha256: String? = null,
  val primaryFontName: String = "Bodoni Moda Italic",
  val secondaryFontSha256: String? = null,
  val secondaryFontName: String = "DM Sans",
  val logoAssetSha256: String? = null,
  val signatureText: String = "",
  val paletteColorsArgb: List<Int> = listOf(0xFF100D14.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt()),
  val materialAssetSha256s: List<String> = emptyList(),
  val defaultOrnament: OrnamentKind = OrnamentKind.FRAME,
  val templateDocumentJson: String? = null,
  val updatedAt: Long = System.currentTimeMillis(),
)

data class FormatTargetSpec(
  val id: String,
  val label: String,
  val widthPx: Int,
  val heightPx: Int,
) {
  companion object {
    val STANDARD_TARGETS: List<FormatTargetSpec> =
      listOf(
        FormatTargetSpec("sq", "Square 1:1", 1080, 1080),
        FormatTargetSpec("ig_port", "Portrait 4:5", 1080, 1350),
        FormatTargetSpec("story", "Story 9:16", 1080, 1920),
        FormatTargetSpec("wide", "Wide 16:9", 1920, 1080),
        FormatTargetSpec("album", "Album 3000", 3000, 3000),
        FormatTargetSpec("poster", "Print A4 300dpi", 2480, 3508),
      )
  }
}

// ─── E09: The Reincarnation Engine ───────────────────────────────────────────

data class ReincarnationSelection(
  val typography: Boolean = true,
  val layout: Boolean = true,
  val materials: Boolean = true,
  val masks: Boolean = false,
  val colorMappings: Boolean = true,
  val effects: Boolean = true,
  val grading: Boolean = true,
  val ornaments: Boolean = true,
  val lighting: Boolean = true,
  val surface: Boolean = true,
  val preserveReplaceableAssets: Boolean = true,
)

data class ReincarnationBlueprint(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val sourceProjectTitle: String = "",
  val tags: List<String> = emptyList(),
  val notes: String = "",
  val snapshotDocumentJson: String,
  val createdAt: Long = System.currentTimeMillis(),
)

// ─── E10: Professional Workflow Refinements ──────────────────────────────────

enum class AdjustmentLayerKind(val label: String) {
  EXPOSURE("Exposure"),
  CONTRAST("Contrast"),
  HSL("Saturation"),
  DUOTONE("Duotone"),
  INVERT("Invert"),
  THRESHOLD("Threshold"),
  WARMTH("Warmth"),
}

data class AdjustmentLayerSpec(
  val kind: AdjustmentLayerKind = AdjustmentLayerKind.CONTRAST,
  val amount: Float = 0f, // -100..100
  val darkArgb: Int = 0xFF100D14.toInt(),
  val lightArgb: Int = 0xFFE7D7B5.toInt(),
)

enum class BooleanOpKind(val label: String) {
  UNION("Union"),
  DIFFERENCE("Subtract"),
  INTERSECT("Intersect"),
  XOR("Exclude"),
}

data class PerspectiveWarpState(
  val enabled: Boolean = false,
  val tlX: Float = 0f, val tlY: Float = 0f,
  val trX: Float = 1f, val trY: Float = 0f,
  val brX: Float = 1f, val brY: Float = 1f,
  val blX: Float = 0f, val blY: Float = 1f,
) {
  val isIdentity: Boolean
    get() = !enabled || (tlX == 0f && tlY == 0f && trX == 1f && trY == 0f && brX == 1f && brY == 1f && blX == 0f && blY == 1f)
}

data class GradientMeshSpec(
  val enabled: Boolean = false,
  val cols: Int = 2,
  val rows: Int = 2,
  val colorsArgb: List<Int> = listOf(0xFF100D14.toInt(), 0xFF4C23E6.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt()),
)

data class HealCloneStroke(
  val isClone: Boolean = true,
  val srcNormX: Float = 0.25f,
  val srcNormY: Float = 0.25f,
  val radiusFraction: Float = 0.06f,
  val feather: Float = 0.5f,
  val points: List<NormalizedPoint> = emptyList(),
)

enum class OpticalInspectionMode(val label: String) {
  NORMAL("Normal"),
  GRAYSCALE("Luminance"),
  MIRROR_H("Mirror H"),
  MIRROR_V("Mirror V"),
  HIGH_CONTRAST("High Contrast"),
  ALPHA_ONLY("Alpha Check"),
}

data class CustomBrushSpec(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val diameterPercent: Float = 12f,
  val hardnessPercent: Float = 65f,
  val flowPercent: Float = 100f,
  val spacingPercent: Float = 20f,
  val scatterPercent: Float = 0f,
  val tintArgb: Int = 0xFFFFFFFF.toInt(),
  val isEraser: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis(),
)

data class HistoryBranchNode(
  val id: String = UUID.randomUUID().toString(),
  val projectId: String,
  val parentId: String? = null,
  val label: String,
  val documentJson: String,
  val createdAt: Long = System.currentTimeMillis(),
)

enum class GestureActionType(val label: String) {
  NONE("None"),
  UNDO("Undo"),
  REDO("Redo"),
  RESET_FIT("Fit Canvas"),
  TOGGLE_HAND("Toggle Hand"),
  TOGGLE_FOCUS("Focus Mode"),
  INSPECT_GRAY("Luminance Check"),
}

data class GestureMappingPreferences(
  val doubleTap: GestureActionType = GestureActionType.RESET_FIT,
  val twoFingerTap: GestureActionType = GestureActionType.UNDO,
  val threeFingerTap: GestureActionType = GestureActionType.REDO,
  val longPressStage: GestureActionType = GestureActionType.TOGGLE_FOCUS,
)

data class PdfPrintOptions(
  val dpi: Int = 300,
  val bleedPx: Int = 36,
  val drawCropMarks: Boolean = true,
  val drawRegistration: Boolean = true,
  val includeTitleSlug: Boolean = true,
)
