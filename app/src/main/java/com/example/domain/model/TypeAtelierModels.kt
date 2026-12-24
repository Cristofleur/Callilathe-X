package com.example.domain.model

import java.util.UUID

/**
 * M5 — TYPE ATELIER: The Manufacture of Language Made Visible.
 * Domain models covering Genesis (M5.1), Scriptorium (M5.2), Anatomy of Form (M5.3),
 * Optical Chamber (M5.4), Typographic Metamorphosis (M5.5), Title Tribunal (M5.6),
 * Illuminated Alphabet (M5.7), and Font Forge (M5.8).
 */

enum class TypeProjectMode(val label: String) {
  TITLE_CUT("Title Cut"),
  COMPLETE_ALPHABET("Complete Alphabet"),
}

enum class GlyphLicenseStatus(val label: String) {
  ORIGINAL_AUTHORED("Original / Authored"),
  LICENSED_DERIVATIVE("Licensed Derivative"),
  REFERENCE_ONLY("Reference Only (No Export)"),
}

enum class ScriptoriumTool(val label: String) {
  SELECT_NODE("Select"),
  PEN_LINE("Pen Line"),
  PEN_CURVE("Pen Curve"),
  FREEHAND("Freehand"),
  TRANSFORM("Transform"),
}

enum class ContourBooleanOp(val label: String) {
  UNION("Union"),
  SUBTRACT("Subtract"),
  INTERSECT("Intersect"),
}

enum class ComponentCategory(val label: String) {
  STEM("Stem"),
  SERIF("Serif"),
  TERMINAL("Terminal"),
  CROSSBAR("Crossbar"),
  BOWL("Bowl"),
  SPUR("Spur"),
  ORNAMENT("Ornament"),
}

enum class OpticalProofMode(val label: String) {
  SILHOUETTE("Silhouette"),
  OUTLINE("Outline"),
  PREVIOUS_VERSION("Prior Overlay"),
  SMALL_SIZE("Small Size"),
}

enum class FontSmartCollection(val label: String) {
  ALL("All Fonts"),
  FAVORITES("Favorites"),
  RECENT("Recent"),
  EXTENDED_LATIN("Has É Œ &"),
  DIGITS("Has 3 & 7"),
  VARIABLE_AXES("Variable (fvar)"),
  TYPE_ATELIER("Type Atelier"),
}

data class FontMetricsSpec(
  val unitsPerEm: Int = 1000,
  val ascender: Int = 800,
  val descender: Int = -200,
  val capHeight: Int = 720,
  val xHeight: Int = 500,
  val overshoot: Int = 18,
  val lineGap: Int = 120,
  val defaultAdvanceWidth: Int = 620,
  val defaultLsb: Int = 40,
  val defaultRsb: Int = 40,
)

/**
 * Vector node in font design coordinates (Y-up: baseline = 0, capHeight = 720, descender = -200).
 * Optional incoming cubic handles (cx1, cy1, cx2, cy2) describe the curve from the previous point.
 */
data class GlyphPoint(
  val id: String = UUID.randomUUID().toString(),
  val x: Float,
  val y: Float,
  val cx1: Float? = null,
  val cy1: Float? = null,
  val cx2: Float? = null,
  val cy2: Float? = null,
  val isSmooth: Boolean = false,
) {
  val hasCubicCurve: Boolean get() = cx1 != null && cy1 != null && cx2 != null && cy2 != null
}

data class GlyphContour(
  val id: String = UUID.randomUUID().toString(),
  val points: List<GlyphPoint> = emptyList(),
  val closed: Boolean = true,
  val isHole: Boolean = false,
)

/**
 * M5.3: Reusable structural component stored in the searchable project component library.
 */
data class GlyphComponent(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val category: ComponentCategory = ComponentCategory.STEM,
  val tags: List<String> = emptyList(),
  val contours: List<GlyphContour> = emptyList(),
)

/**
 * M5.3: Placement of a reusable component inside a glyph.
 * When [detachedFromLink] is true, [detachedContours] governs this glyph exclusively so
 * editing the parent component preserves deliberate glyph-specific exceptions.
 */
data class ComponentInstance(
  val instanceId: String = UUID.randomUUID().toString(),
  val componentId: String,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val rotationDeg: Float = 0f,
  val flipX: Boolean = false,
  val flipY: Boolean = false,
  val detachedFromLink: Boolean = false,
  val detachedContours: List<GlyphContour> = emptyList(),
)

/**
 * M5.5: Reversible, controlled static letterform variation parameters.
 * Does NOT claim true multi-master variable-font interpolation.
 */
data class MetamorphosisSpec(
  val id: String = UUID.randomUUID().toString(),
  val label: String = "Neutral",
  val widthScale: Float = 1.0f,
  val slantDeg: Float = 0.0f,
  val weightDelta: Float = 0.0f,
  val contrastRatio: Float = 1.0f,
  val ornamentScale: Float = 1.0f,
  val accepted: Boolean = false,
) {
  val isIdentity: Boolean
    get() = widthScale == 1f && slantDeg == 0f && weightDelta == 0f && contrastRatio == 1f && ornamentScale == 1f

  companion object {
    const val HONEST_STATIC_DISCLOSURE =
      "Controlled static outline transforms only; true variable-font interpolation requires compatible master outlines and dedicated compiler verification."
  }
}

data class GlyphRecord(
  val key: String, // e.g. "U+0041" or "U+0041.alt1"
  val codePoint: Int,
  val glyphName: String,
  val isAlternate: Boolean = false,
  val alternateTag: String? = null,
  val advanceWidth: Int = 620,
  val lsb: Int = 40,
  val rsb: Int = 40,
  val contours: List<GlyphContour> = emptyList(),
  val components: List<ComponentInstance> = emptyList(),
  val licenseStatus: GlyphLicenseStatus = GlyphLicenseStatus.ORIGINAL_AUTHORED,
  val referenceOnlyNote: String = "",
  val notes: String = "",
)

data class KerningPair(
  val leftKey: String,
  val rightKey: String,
  val kernUnits: Int,
)

data class IntentionalOverlapNote(
  val pairKey: String,
  val note: String,
)

data class GlyphCollisionWarning(
  val pairKey: String,
  val leftGlyph: String,
  val rightGlyph: String,
  val overlapUnits: Int,
  val isIntentional: Boolean,
  val intentionalNote: String? = null,
)

data class TypeProjectVersion(
  val id: String = UUID.randomUUID().toString(),
  val versionNumber: Int,
  val label: String,
  val timestampMs: Long = System.currentTimeMillis(),
  val metrics: FontMetricsSpec,
  val glyphs: List<GlyphRecord>,
  val components: List<GlyphComponent>,
  val kerningPairs: List<KerningPair>,
  val metamorphosis: MetamorphosisSpec,
)

data class CompiledFontExportRecord(
  val id: String = UUID.randomUUID().toString(),
  val familyName: String,
  val styleName: String,
  val versionTag: String,
  val sha256: String,
  val byteSize: Int,
  val glyphCount: Int,
  val independentVerifyPassed: Boolean,
  val independentVerifyNote: String,
  val exportedAtMs: Long = System.currentTimeMillis(),
)

data class GlyphValidationIssue(
  val glyphName: String,
  val severity: String, // "ERROR" or "WARN"
  val code: String,
  val message: String,
)

data class FontValidationReport(
  val isValid: Boolean,
  val canExportTtf: Boolean,
  val glyphCount: Int,
  val contourCount: Int,
  val issues: List<GlyphValidationIssue> = emptyList(),
)

data class FontAuditionReport(
  val fontSha256: String?,
  val displayFamily: String,
  val displayStyle: String,
  val title: String,
  val missingGlyphs: List<String>,
  val estimatedWidthPx: Float,
  val clipsWidth: Boolean,
  val coverageRatio: Float,
)

/**
 * Root editable Type Atelier project model persisted atomically under `files/type_atelier/`.
 */
data class TypeAtelierProject(
  val id: String = UUID.randomUUID().toString(),
  val familyName: String = "Armed Elegance Study",
  val styleName: String = "Regular",
  val mode: TypeProjectMode = TypeProjectMode.TITLE_CUT,
  val targetWord: String = "CALLILATHE",
  val versionCounter: Int = 1,
  val author: String = "Cristofleur",
  val licenseNote: String = "Original artwork — private owner rights",
  val metrics: FontMetricsSpec = FontMetricsSpec(),
  val glyphs: List<GlyphRecord> = emptyList(),
  val components: List<GlyphComponent> = emptyList(),
  val kerningPairs: List<KerningPair> = emptyList(),
  val intentionalOverlaps: List<IntentionalOverlapNote> = emptyList(),
  val metamorphosis: MetamorphosisSpec = MetamorphosisSpec(),
  val metamorphosisHistory: List<MetamorphosisSpec> = emptyList(),
  val proofStrings: List<String> = listOf("CALLILATHE", "LILAC", "THE CALL"),
  val versions: List<TypeProjectVersion> = emptyList(),
  val exports: List<CompiledFontExportRecord> = emptyList(),
  val createdAtMs: Long = System.currentTimeMillis(),
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class TypeAtelierLibraryState(
  val schemaVersion: Int = 1,
  val activeProjectId: String? = null,
  val projects: List<TypeAtelierProject> = emptyList(),
)
