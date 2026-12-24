package com.example.domain.model

import java.util.UUID

/**
 * FORM & PHANTOM — The Sovereignty of Geometry, Shadow and Color.
 * FP01: Geometry Foundry (100+ presets, editable Bezier vectors, warps, offsets, Form Vault)
 * FP02: Phantom Shadow Atelier (multi-shadow alpha-aware engine, 6 types, detachment)
 * FP03: Universal Color Lab (shared picker, deep magnification eyedropper, region averaging)
 */

// ─── FP01: Geometry Foundry ──────────────────────────────────────────────────

enum class FormCategory(val label: String) {
  GEOMETRIC("Geometric"),
  ARCHITECTURAL("Architectural"),
  ORNAMENTAL("Ornamental"),
  SYMBOLIC("Symbolic"),
  BOTANICAL("Botanical"),
  CELESTIAL("Celestial"),
  ABSTRACT("Abstract"),
  ARMED_ELEGANCE("Armed Elegance"),
}

enum class FormWarpMode(val label: String) {
  NONE("None"),
  ARC("Arc"),
  WAVE("Wave"),
  BULGE("Bulge"),
  PINCH("Pinch"),
  FLAG("Flag"),
}

data class FormPreset(
  val id: String,
  val name: String,
  val category: FormCategory,
  val tags: List<String> = emptyList(),
  val defaultSides: Int = 6,
  val defaultInnerRatio: Float = 0.45f,
  val defaultCornerRatio: Float = 0.0f,
  val hasHollowInner: Boolean = false,
)

data class FormGeometrySpec(
  val presetId: String? = null,
  val originalPresetId: String? = null,
  val isConvertedToVector: Boolean = false,
  val polygonSides: Int = 6,
  val starInnerRatio: Float = 0.45f,
  val cornerRadius: Float = 0.0f,
  val chamferAmount: Float = 0.0f,
  val skewXDeg: Float = 0.0f,
  val skewYDeg: Float = 0.0f,
  val perspectiveX: Float = 0.0f,
  val perspectiveY: Float = 0.0f,
  val warpMode: FormWarpMode = FormWarpMode.NONE,
  val warpStrength: Float = 0.0f,
  val contourOffsetPx: Float = 0.0f,
  val strokeDashPx: Float = 0.0f,
  val strokeGapPx: Float = 0.0f,
  val strokeCapRound: Boolean = false,
  val strokeJoinRound: Boolean = false,
  /** Editable Bezier contours in normalized -0.5..+0.5 layer coordinates (supports holes). */
  val vectorContours: List<GlyphContour> = emptyList(),
) {
  val isDefault: Boolean
    get() = presetId == null && !isConvertedToVector && vectorContours.isEmpty() &&
      warpMode == FormWarpMode.NONE && contourOffsetPx == 0f &&
      skewXDeg == 0f && skewYDeg == 0f && perspectiveX == 0f && perspectiveY == 0f &&
      strokeDashPx == 0f && chamferAmount == 0f
}

data class FormVaultItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val category: FormCategory = FormCategory.ARMED_ELEGANCE,
  val tags: List<String> = emptyList(),
  val geometry: FormGeometrySpec,
  val fillArgb: Int = 0xFF6B3156.toInt(),
  val strokeArgb: Int = 0xFFE7D7B5.toInt(),
  val strokeWidthPx: Float = 0f,
  val createdAtMs: Long = System.currentTimeMillis(),
)

// ─── FP02: Phantom Shadow Atelier ────────────────────────────────────────────

enum class PhantomShadowType(val label: String) {
  DROP("Drop"),
  DIRECTIONAL_CAST("Cast"),
  CONTACT("Contact"),
  INNER("Inner"),
  AMBIENT("Ambient"),
  PROJECTED("Projected"),
}

data class PhantomShadowSpec(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Phantom Shadow",
  val type: PhantomShadowType = PhantomShadowType.DROP,
  val enabled: Boolean = true,
  /** Unrestricted 360-degree shadow direction in degrees (0 = right, 90 = down, 135 = down-left). */
  val directionDeg: Float = 135f,
  val offsetX: Float = 18f,
  val offsetY: Float = 24f,
  /** Elongation/projection distance for DIRECTIONAL_CAST and PROJECTED shadows (0..450px). */
  val projectionLength: Float = 96f,
  val scaleX: Float = 1.0f,
  val scaleY: Float = 1.0f,
  val skewXDeg: Float = 0.0f,
  val skewYDeg: Float = 0.0f,
  val perspective: Float = 0.0f,
  val blurRadiusPx: Float = 18f,
  val spreadPx: Float = 0f,
  val colorArgb: Int = 0xFF0A060E.toInt(),
  val opacity: Float = 0.65f,
  /** When true, direction derives from the document's M4 SharedLightRig azimuth. */
  val linkToSharedLight: Boolean = false,
  /** Set if this shadow was detached into an independent editable ImageLayer. */
  val detachedAsLayerId: String? = null,
)

// ─── FP03: Universal Color Lab ───────────────────────────────────────────────

enum class ColorSampleMode(val label: String, val kernelRadius: Int) {
  SINGLE_PIXEL("1×1", 0),
  REGION_3X3("3×3", 1),
  REGION_5X5("5×5", 2),
  REGION_9X9("9×9", 4),
}

enum class ColorSampleSource(val label: String) {
  COMPOSITION("Composition"),
  SELECTED_LAYER("Layer"),
  REFERENCE_IMAGE("Reference"),
  VESTIARY_REFERENCE("Vestiary"),
}

data class UniversalColorState(
  val recentColorsArgb: List<Int> = listOf(
    0xFF100D14.toInt(),
    0xFF6B3156.toInt(),
    0xFFC00065.toInt(),
    0xFFC8A477.toInt(),
    0xFFE7D7B5.toInt(),
    0xFF39234F.toInt(),
  ),
  val preferredSampleMode: ColorSampleMode = ColorSampleMode.SINGLE_PIXEL,
  val preferredSampleSource: ColorSampleSource = ColorSampleSource.COMPOSITION,
)
