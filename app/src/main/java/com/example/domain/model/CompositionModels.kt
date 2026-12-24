package com.example.domain.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class DocumentStatus {
  DRAFT,
  FINISHED,
}

enum class CanvasPreset(
  val label: String,
  val ratioLabel: String,
  val widthPx: Int,
  val heightPx: Int,
) {
  SQUARE_1_1("SQUARE", "1:1", 1080, 1080),
  PORTRAIT_2_3("PORTRAIT", "2:3", 1080, 1620),
  STORY_9_16("STORY", "9:16", 1080, 1920),
  LANDSCAPE_16_9("LANDSCAPE", "16:9", 1920, 1080),
  ALBUM_3000("ALBUM COVER", "3000 × 3000", 3000, 3000),
  CUSTOM("CUSTOM", "--", 3000, 3000),
}

enum class LayerBlendMode(val displayName: String, val legacyKey: String) {
  NORMAL("Normal", "source-over"),
  MULTIPLY("Multiply", "multiply"),
  SCREEN("Screen", "screen"),
  OVERLAY("Overlay", "overlay"),
  DARKEN("Darken", "darken"),
  LIGHTEN("Lighten", "lighten"),
  COLOR_DODGE("Color Dodge", "color-dodge"),
  COLOR_BURN("Color Burn", "color-burn"),
  HARD_LIGHT("Hard Light", "hard-light"),
  SOFT_LIGHT("Soft Light", "soft-light"),
  DIFFERENCE("Difference", "difference"),
  EXCLUSION("Exclusion", "exclusion"),
  HUE("Hue", "hue"),
  SATURATION("Saturation", "saturation"),
  COLOR("Color", "color"),
  LUMINOSITY("Luminosity", "luminosity");

  companion object {
    fun fromLegacy(raw: String?): LayerBlendMode =
      entries.firstOrNull {
        it.name.equals(raw, ignoreCase = true) || it.legacyKey.equals(raw, ignoreCase = true)
      } ?: NORMAL
  }
}

enum class ShapeKind(val label: String) {
  RECTANGLE("Rectangle"),
  ELLIPSE("Ellipse"),
  DIAMOND("Diamond"),
  ROUNDED("Rounded"),
}

enum class LayerClipShape(val label: String, val legacyKey: String) {
  NONE("None", "none"),
  ELLIPSE("Ellipse", "ellipse"),
  DIAMOND("Diamond", "diamond"),
  ROUNDED("Rounded", "round");

  companion object {
    fun fromLegacy(raw: String?): LayerClipShape =
      entries.firstOrNull {
        it.name.equals(raw, ignoreCase = true) || it.legacyKey.equals(raw, ignoreCase = true)
      } ?: NONE
  }
}

enum class GradientDirection(val label: String, val legacyKey: String) {
  NONE("Solid", "none"),
  VERTICAL("Vertical", "vertical"),
  HORIZONTAL("Horizontal", "horizontal"),
  DIAGONAL("Diagonal", "diagonal");

  companion object {
    fun fromLegacy(raw: String?): GradientDirection =
      entries.firstOrNull {
        it.name.equals(raw, ignoreCase = true) || it.legacyKey.equals(raw, ignoreCase = true)
      } ?: NONE
  }
}

enum class TextAlignMode(val legacyKey: String) {
  LEFT("left"),
  CENTER("center"),
  RIGHT("right"),
  JUSTIFY("justify");

  companion object {
    fun fromLegacy(raw: String?): TextAlignMode =
      entries.firstOrNull { it.name.equals(raw, true) || it.legacyKey.equals(raw, true) } ?: CENTER
  }
}

enum class LetterCaseMode(val label: String, val legacyKey: String) {
  NORMAL("Original", "normal"),
  UPPER("UPPER", "upper"),
  LOWER("lower", "lower"),
  TITLE("Title", "title");

  companion object {
    fun fromLegacy(raw: String?): LetterCaseMode =
      entries.firstOrNull { it.name.equals(raw, true) || it.legacyKey.equals(raw, true) } ?: NORMAL
  }
}

enum class TextDecorationMode(val label: String, val legacyKey: String) {
  NONE("None", "none"),
  UNDERLINE("Underline", "underline"),
  STRIKE("Strike", "strike"),
  OVERLINE("Overline", "overline");

  companion object {
    fun fromLegacy(raw: String?): TextDecorationMode =
      entries.firstOrNull { it.name.equals(raw, true) || it.legacyKey.equals(raw, true) } ?: NONE
  }
}

enum class TextPathMode(val label: String, val legacyKey: String) {
  STRAIGHT("Straight", "straight"),
  ARC("Arch", "arc"),
  CIRCLE("Circle", "circle"),
  WAVE("Wave", "wave"),
  VERTICAL("Vertical", "vertical");

  companion object {
    fun fromLegacy(raw: String?): TextPathMode =
      entries.firstOrNull { it.name.equals(raw, true) || it.legacyKey.equals(raw, true) } ?: STRAIGHT
  }
}

enum class ChromaticMethod(val label: String, val legacyKey: String) {
  TONE("Preserve Tone", "tone"),
  FLAT("Flat", "flat"),
  SHIFT("Relative Shift", "shift"),
  ERASE("Erase Alpha", "erase");

  companion object {
    fun fromLegacy(raw: String?): ChromaticMethod =
      entries.firstOrNull { it.name.equals(raw, true) || it.legacyKey.equals(raw, true) } ?: TONE
  }
}

enum class MaterialEffectType(val label: String, val legacyKey: String) {
  NONE("None", "none"),
  DUOTONE("Duotone", "duotone"),
  METAL("Metallic", "metal"),
  POSTER("Posterize", "poster"),
  INVERT("Negative", "invert"),
  THRESHOLD("Threshold", "threshold");

  companion object {
    fun fromLegacy(raw: String?): MaterialEffectType =
      entries.firstOrNull { it.name.equals(raw, true) || it.legacyKey.equals(raw, true) } ?: NONE
  }
}

enum class SegmentationMode(val label: String) {
  MANUAL("Manual"),
  COLOR_KEY("Color Key"),
  OFFLINE_SUBJECT("Subject (Heuristic)"),
}

data class NormalizedRect(
  val left: Float = 0f,
  val top: Float = 0f,
  val right: Float = 1f,
  val bottom: Float = 1f,
) {
  fun clamped(): NormalizedRect {
    val l = left.coerceIn(0f, 0.99f)
    val t = top.coerceIn(0f, 0.99f)
    val r = right.coerceIn(l + 0.01f, 1f)
    val b = bottom.coerceIn(t + 0.01f, 1f)
    return NormalizedRect(l, t, r, b)
  }
}

data class NormalizedPoint(
  val x: Float,
  val y: Float,
)

data class ChromaticRule(
  val id: String = UUID.randomUUID().toString(),
  val sourceArgb: Int,
  val targetArgb: Int,
  val tolerance: Float = 70f,
  val softness: Float = 35f,
  val strength: Float = 100f,
  val method: ChromaticMethod = ChromaticMethod.TONE,
  val region: NormalizedRect? = null,
)

data class HslBandAdjustment(
  val name: String,
  val centerDeg: Float,
  val widthDeg: Float = 35f,
  val hueShift: Float = 0f,
  val satShift: Float = 0f,
  val lumShift: Float = 0f,
)

data class TonalInk(
  val inkArgb: Int = 0xFF808080.toInt(),
  val amount: Float = 0f,
)

data class ChromaticAuthorityState(
  val bands: List<HslBandAdjustment> = defaultBands(),
  val shadowInk: TonalInk = TonalInk(),
  val midtoneInk: TonalInk = TonalInk(),
  val highlightInk: TonalInk = TonalInk(),
) {
  val isIdentity: Boolean
    get() =
      bands.all { it.hueShift == 0f && it.satShift == 0f && it.lumShift == 0f } &&
        shadowInk.amount <= 0.01f &&
        midtoneInk.amount <= 0.01f &&
        highlightInk.amount <= 0.01f

  companion object {
    private val BAND_NAMES =
      listOf("Red", "Orange", "Yellow", "Green", "Aqua", "Blue", "Purple", "Magenta")
    private val BAND_CENTERS = listOf(0f, 30f, 60f, 120f, 180f, 240f, 275f, 315f)

    fun defaultBands(): List<HslBandAdjustment> =
      BAND_NAMES.indices.map { i ->
        HslBandAdjustment(name = BAND_NAMES[i], centerDeg = BAND_CENTERS[i])
      }
  }
}

sealed interface MaskOp {
  data class BrushStroke(
    val restore: Boolean,
    val diameterPercent: Float,
    val softnessPercent: Float,
    val opacityPercent: Float = 100f,
    val points: List<NormalizedPoint>,
  ) : MaskOp

  data class Polygon(
    val keepInside: Boolean,
    val points: List<NormalizedPoint>,
    val featherPercent: Float = 0f,
  ) : MaskOp

  data object Invert : MaskOp

  data class AlphaMatte(
    val mode: SegmentationMode,
    val alphaBytesBase64: String,
    val width: Int,
    val height: Int,
  ) : MaskOp
}

data class MaterialTreatmentState(
  val effect: MaterialEffectType = MaterialEffectType.NONE,
  val darkArgb: Int = 0xFF210E2C.toInt(),
  val lightArgb: Int = 0xFFE9C88B.toInt(),
  val strength: Float = 100f,
  val grain: Float = 0f,
  val vignette: Float = 0f,
  val posterLevels: Int = 5,
) {
  val isIdentity: Boolean
    get() = effect == MaterialEffectType.NONE && grain <= 0.01f && vignette <= 0.01f
}

data class CurvePoint(
  val x: Float,
  val y: Float,
)

data class LocalGradientMask(
  val id: String = UUID.randomUUID().toString(),
  val isRadial: Boolean = false,
  val startX: Float = 0.5f,
  val startY: Float = 0.2f,
  val endX: Float = 0.5f,
  val endY: Float = 0.8f,
  val radius: Float = 0.45f,
  val feather: Float = 0.4f,
  val exposure: Float = 0f,
  val contrast: Float = 0f,
  val saturation: Float = 0f,
  val invert: Boolean = false,
)

data class OpticalGradeState(
  val masterCurve: List<CurvePoint> = defaultCurve(),
  val redCurve: List<CurvePoint> = defaultCurve(),
  val greenCurve: List<CurvePoint> = defaultCurve(),
  val blueCurve: List<CurvePoint> = defaultCurve(),
  val exposure: Float = 0f,      // -200..200
  val contrast: Float = 0f,      // -100..100
  val shadows: Float = 0f,       // -100..100
  val highlights: Float = 0f,    // -100..100
  val blacks: Float = 0f,        // -100..100
  val whites: Float = 0f,        // -100..100
  val temperature: Float = 0f,   // -100..100
  val tint: Float = 0f,          // -100..100
  val vibrance: Float = 0f,      // -100..100
  val saturation: Float = 0f,    // -100..100
  val clarity: Float = 0f,       // -100..100 (P1)
  val texture: Float = 0f,       // -100..100 (P1)
  val dehaze: Float = 0f,        // -100..100 (P1)
  val noiseReduction: Float = 0f,// 0..100 (P1)
  val chromaticAberration: Float = 0f, // -100..100 (P1)
  val sharpness: Float = 0f,     // 0..100
  val halftone: Float = 0f,      // 0..100
  val dotSize: Float = 8f,       // 3..40
  val threshold: Float = 0f,     // 0..100
  val thresholdLevel: Float = 128f, // 0..255
  val gradientMapMix: Float = 0f,// 0..100
  val darkArgb: Int = 0xFF180E29.toInt(),
  val midArgb: Int = 0xFF9B425E.toInt(),
  val lightArgb: Int = 0xFFF3D8A0.toInt(),
  val grainAmount: Float = 0f,   // 0..100
  val vignetteAmount: Float = 0f,// 0..100
  val lutName: String? = null,
  val lutSize: Int = 0,
  val lutDataFlatRgb: List<Float> = emptyList(),
  val lutMix: Float = 100f,
  val localMasks: List<LocalGradientMask> = emptyList(),
) {
  val isIdentity: Boolean
    get() =
      isIdentityCurve(masterCurve) &&
        isIdentityCurve(redCurve) &&
        isIdentityCurve(greenCurve) &&
        isIdentityCurve(blueCurve) &&
        exposure == 0f && contrast == 0f && shadows == 0f && highlights == 0f &&
        blacks == 0f && whites == 0f && temperature == 0f && tint == 0f &&
        vibrance == 0f && saturation == 0f && clarity == 0f && texture == 0f &&
        dehaze == 0f && noiseReduction == 0f && chromaticAberration == 0f &&
        sharpness == 0f && halftone == 0f && threshold == 0f &&
        gradientMapMix == 0f && grainAmount == 0f && vignetteAmount == 0f &&
        lutDataFlatRgb.isEmpty() && localMasks.isEmpty()

  companion object {
    fun defaultCurve(): List<CurvePoint> =
      listOf(
        CurvePoint(0f, 0f),
        CurvePoint(64f, 64f),
        CurvePoint(128f, 128f),
        CurvePoint(191f, 191f),
        CurvePoint(255f, 255f),
      )

    fun isIdentityCurve(pts: List<CurvePoint>): Boolean {
      if (pts.size < 2) return true
      return pts.all { kotlin.math.abs(it.x - it.y) < 0.75f }
    }
  }
}

data class BasicAdjustments(
  val brightness: Float = 100f, // 0..200
  val contrast: Float = 100f,   // 0..200
  val saturation: Float = 100f, // 0..250
  val hueDeg: Float = 0f,       // -180..180
  val grayscale: Float = 0f,    // 0..100
  val blurPx: Float = 0f,       // 0..40
) {
  val isIdentity: Boolean
    get() = brightness == 100f && contrast == 100f && saturation == 100f &&
      hueDeg == 0f && grayscale == 0f && blurPx == 0f
}

data class LayerEffects(
  val clipShape: LayerClipShape = LayerClipShape.NONE,
  val skewXDeg: Float = 0f,
  val flipX: Boolean = false,
  val flipY: Boolean = false,
  val shadowColorArgb: Int = 0xFF000000.toInt(),
  val shadowBlurPx: Float = 0f,
  val shadowOffsetX: Float = 0f,
  val shadowOffsetY: Float = 0f,
  val strokeColorArgb: Int = 0xFFFFFFFF.toInt(),
  val strokeWidthPx: Float = 0f,
  val gradient: GradientDirection = GradientDirection.NONE,
  val secondaryColorArgb: Int = 0xFF7953A0.toInt(),
)

data class MaterialTileSettings(
  val isSeamlessTile: Boolean = false,
  val scale: Float = 1f,
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val rotationDeg: Float = 0f,
)

data class GraphemeOverride(
  val offsetX: Float = 0f,
  val offsetY: Float = 0f,
  val angleDeg: Float = 0f,
  val scalePercent: Float = 100f,
  val opacityPercent: Float = 100f,
  val colorArgb: Int? = null,
)

data class TypographicSorceryState(
  val pathMode: TextPathMode = TextPathMode.STRAIGHT,
  val bendDeg: Float = 100f,
  val radiusPx: Float = 250f,
  val waveCycles: Int = 1,
  val letterTiltDeg: Float = 0f,
  val stretchPercent: Float = 100f,
  val slantDeg: Float = 0f,
  val perGrapheme: Map<Int, GraphemeOverride> = emptyMap(),
) {
  val isIdentity: Boolean
    get() = pathMode == TextPathMode.STRAIGHT &&
      letterTiltDeg == 0f && stretchPercent == 100f && slantDeg == 0f && perGrapheme.isEmpty()
}

data class CropInsets(
  val left: Float = 0f,
  val top: Float = 0f,
  val right: Float = 0f,
  val bottom: Float = 0f,
) {
  val visibleWidthFraction: Float
    get() = (1f - left - right).coerceAtLeast(0.05f)

  val visibleHeightFraction: Float
    get() = (1f - top - bottom).coerceAtLeast(0.05f)

  val isCropped: Boolean
    get() = left > 0.0005f || top > 0.0005f || right > 0.0005f || bottom > 0.0005f

  fun clamped(): CropInsets {
    val l = left.coerceIn(0f, 0.95f)
    val r = right.coerceIn(0f, (0.95f - l).coerceAtLeast(0f))
    val t = top.coerceIn(0f, 0.95f)
    val b = bottom.coerceIn(0f, (0.95f - t).coerceAtLeast(0f))
    return CropInsets(left = l, top = t, right = r, bottom = b)
  }
}

sealed interface LayerItem {
  val id: String
  val name: String
  val centerX: Float
  val centerY: Float
  val rotationDeg: Float
  val opacity: Float
  val visible: Boolean
  val locked: Boolean
  val blendMode: LayerBlendMode
  val groupName: String?
  val effects: LayerEffects
  val colorSlots: Map<String, Int> // Multiplication targets -> ink slot 1..6
  val extraFieldsJson: String?
  val visibleWidth: Float
  val visibleHeight: Float
}

data class ImageLayer(
  override val id: String = UUID.randomUUID().toString(),
  override val name: String,
  val assetSha256: String,
  val sourceWidth: Int,
  val sourceHeight: Int,
  override val centerX: Float,
  override val centerY: Float,
  val baseWidth: Float,
  val baseHeight: Float,
  override val rotationDeg: Float = 0f,
  override val opacity: Float = 1f,
  override val visible: Boolean = true,
  override val locked: Boolean = false,
  override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
  override val groupName: String? = null,
  override val effects: LayerEffects = LayerEffects(),
  override val colorSlots: Map<String, Int> = emptyMap(),
  override val extraFieldsJson: String? = null,
  val crop: CropInsets = CropInsets(),
  val adjustments: BasicAdjustments = BasicAdjustments(),
  val chromaticRules: List<ChromaticRule> = emptyList(),
  val edgeCutTolerance: Float? = null,
  val chromaticAuthority: ChromaticAuthorityState = ChromaticAuthorityState(),
  val maskOps: List<MaskOp> = emptyList(),
  val materialTreatment: MaterialTreatmentState = MaterialTreatmentState(),
  val opticalGrade: OpticalGradeState = OpticalGradeState(),
  val tileSettings: MaterialTileSettings = MaterialTileSettings(),
) : LayerItem {
  override val visibleWidth: Float
    get() = baseWidth * crop.visibleWidthFraction

  override val visibleHeight: Float
    get() = baseHeight * crop.visibleHeightFraction

  val localLeft: Float
    get() = -baseWidth / 2f + crop.left * baseWidth

  val localRight: Float
    get() = baseWidth / 2f - crop.right * baseWidth

  val localTop: Float
    get() = -baseHeight / 2f + crop.top * baseHeight

  val localBottom: Float
    get() = baseHeight / 2f - crop.bottom * baseHeight

  val localVisibleCenterX: Float
    get() = (localLeft + localRight) / 2f

  val localVisibleCenterY: Float
    get() = (localTop + localBottom) / 2f
}

data class TextLayer(
  override val id: String = UUID.randomUUID().toString(),
  override val name: String,
  val text: String,
  val fontSha256: String? = null,
  val fontDisplayName: String = "Bodoni Moda Italic",
  val fontSizePx: Float = 140f,
  val colorArgb: Int = 0xFFE7D7B5.toInt(),
  override val centerX: Float,
  override val centerY: Float,
  val boxWidth: Float = 1800f,
  val estimatedHeight: Float = 240f,
  override val rotationDeg: Float = 0f,
  override val opacity: Float = 1f,
  override val visible: Boolean = true,
  override val locked: Boolean = false,
  override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
  override val groupName: String? = null,
  override val effects: LayerEffects = LayerEffects(),
  override val colorSlots: Map<String, Int> = emptyMap(),
  override val extraFieldsJson: String? = null,
  val align: TextAlignMode = TextAlignMode.CENTER,
  val letterSpacingPx: Float = 0f,
  val lineHeightMultiplier: Float = 1.2f,
  val paragraphSpacingPx: Float = 0f,
  val letterCase: LetterCaseMode = LetterCaseMode.NORMAL,
  val syntheticBold: Boolean = false,
  val syntheticItalic: Boolean = false,
  val decoration: TextDecorationMode = TextDecorationMode.NONE,
  val autoWidth: Boolean = false,
  val sorcery: TypographicSorceryState = TypographicSorceryState(),
) : LayerItem {
  override val visibleWidth: Float
    get() = boxWidth

  override val visibleHeight: Float
    get() = estimatedHeight
}

data class ShapeLayer(
  override val id: String = UUID.randomUUID().toString(),
  override val name: String = "Shape",
  val kind: ShapeKind = ShapeKind.RECTANGLE,
  val fillArgb: Int = 0xFF39234F.toInt(),
  override val centerX: Float,
  override val centerY: Float,
  val width: Float = 600f,
  val height: Float = 400f,
  val cornerRadiusRatio: Float = 0.12f,
  override val rotationDeg: Float = 0f,
  override val opacity: Float = 1f,
  override val visible: Boolean = true,
  override val locked: Boolean = false,
  override val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
  override val groupName: String? = null,
  override val effects: LayerEffects = LayerEffects(),
  override val colorSlots: Map<String, Int> = emptyMap(),
  override val extraFieldsJson: String? = null,
) : LayerItem {
  override val visibleWidth: Float
    get() = width

  override val visibleHeight: Float
    get() = height
}

data class CompositionDocument(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val widthPx: Int,
  val heightPx: Int,
  val backgroundColorArgb: Int = 0xFF100D14.toInt(),
  val isTransparent: Boolean = true,
  val status: DocumentStatus = DocumentStatus.DRAFT,
  val layers: List<LayerItem> = emptyList(),
  val selectedLayerId: String? = null,
  val multiSelectedIds: Set<String> = emptySet(),
  val backgroundColorSlot: Int = 0,
  val snapToCanvas: Boolean = false,
  val extraFieldsJson: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
) {
  val selectedLayer: LayerItem?
    get() = layers.firstOrNull { it.id == selectedLayerId }

  fun effectiveSelectedIds(): Set<String> =
    when {
      multiSelectedIds.isNotEmpty() -> multiSelectedIds.filter { id -> layers.any { it.id == id } }.toSet()
      selectedLayerId != null -> setOf(selectedLayerId)
      else -> emptySet()
    }

  fun structurallyEqualsForHistory(other: CompositionDocument): Boolean =
    title == other.title &&
      widthPx == other.widthPx &&
      heightPx == other.heightPx &&
      backgroundColorArgb == other.backgroundColorArgb &&
      isTransparent == other.isTransparent &&
      status == other.status &&
      backgroundColorSlot == other.backgroundColorSlot &&
      extraFieldsJson == other.extraFieldsJson &&
      layers == other.layers
}
