package com.example.domain.model

import java.util.UUID

data class BookPage(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val document: CompositionDocument,
)

data class BookDocument(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val pages: List<BookPage>,
  val activePageIndex: Int = 0,
  val masterDocument: CompositionDocument? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

data class GradientStop(
  val position: Float, // 0f..1f
  val colorArgb: Int,
)

data class PaletteGradientSpec(
  val stops: List<GradientStop> = emptyList(),
  val angleDeg: Float = 0f,
)

enum class ChromaticVariationKind(val label: String) {
  TINT("Tint"),
  SHADE("Shade"),
  SATURATION("Saturation"),
  TONE("Tone"),
}

data class ContrastReport(
  val foregroundArgb: Int,
  val backgroundArgb: Int,
  val ratio: Float,
  val aaNormal: Boolean,
  val aaLarge: Boolean,
  val aaaNormal: Boolean,
  val aaaLarge: Boolean,
)

data class NamedPalette(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val colorsArgb: List<Int>,
  val isBuiltIn: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis(),
  val collectionName: String = "Atelier",
  val tags: List<String> = emptyList(),
  val sortOrder: Int = 0,
  val lockedIndices: Set<Int> = emptySet(),
  val gradient: PaletteGradientSpec = PaletteGradientSpec(),
)

data class SavedChromaticRecipe(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val authorityState: ChromaticAuthorityState,
  val updatedAt: Long = System.currentTimeMillis(),
)

data class SavedSorceryPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val state: TypographicSorceryState,
  val isBuiltIn: Boolean = false,
)

data class BrandKit(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val fontSha256: String? = null,
  val fontDisplayName: String = "Bodoni Moda Italic",
  val colorsArgb: List<Int>,
  val updatedAt: Long = System.currentTimeMillis(),
)

data class LayerEffectStack(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val blendMode: LayerBlendMode = LayerBlendMode.NORMAL,
  val opacity: Float = 1f,
  val effects: LayerEffects = LayerEffects(),
  val adjustments: BasicAdjustments = BasicAdjustments(),
  val materialTreatment: MaterialTreatmentState = MaterialTreatmentState(),
  val opticalGrade: OpticalGradeState? = null,
  val updatedAt: Long = System.currentTimeMillis(),
)

enum class VaultCategory(val label: String) {
  ALL("ALL"),
  PNG("Transparent PNGs"),
  TEXTURES("Textures"),
  PHOTOGRAPHS("Photographs"),
  ORNAMENTS("Ornaments"),
  LOGOS("Logos"),
  OTHER("Other");
}

enum class ProceduralMaterialKind(val label: String) {
  PAPER("Paper"),
  GRAIN("Grain"),
  VELVET("Velvet"),
  BRUSHED_METAL("Brushed metal"),
  WEAVE("Weave"),
  HALFTONE("Halftone"),
  MARBLE("Marble"),
}

enum class UiDensityMode(val label: String) {
  ADAPTIVE("Adaptive"),
  COMPACT("Compact"),
  SPACIOUS("Spacious"),
}

enum class AccentThemeChoice(val label: String, val primaryArgb: Int) {
  CRIMSON_MAGENTA("Magenta", 0xFFF34DAD.toInt()),
  ROYAL_AUBERGINE("Aubergine", 0xFF4C23E6.toInt()),
  TARNISHED_BRASS("Brass", 0xFF97845B.toInt()),
  ANTIQUE_IVORY("Ivory", 0xFFE7D7B5.toInt()),
}

enum class DefaultExportFormat(val label: String, val extension: String) {
  PNG("PNG", "png"),
  JPG("JPG", "jpg"),
  PROJECT("PROJECT JSON", "json"),
  ZIP("ZIP", "zip"),
}

data class PersonalizationPreferences(
  val density: UiDensityMode = UiDensityMode.ADAPTIVE,
  val accent: AccentThemeChoice = AccentThemeChoice.CRIMSON_MAGENTA,
  val textureIntensity: Float = 0.25f,
  val highContrast: Boolean = false,
  val reducedMotion: Boolean = false,
  val defaultHandMode: Boolean = false,
  val showOptionalGlyphLabels: Boolean = true,
  val uiTypeScale: Float = 1.0f,
  val transparentNewCanvasDefault: Boolean = true,
  val preferredExportFormat: DefaultExportFormat = DefaultExportFormat.PNG,
)

object SeedPalettes {
  val ALL: List<NamedPalette> =
    listOf(
      NamedPalette(
        id = "builtin_drowned_aristocrat",
        name = "The Drowned Aristocrat",
        colorsArgb = listOf(0xFF173132.toInt(), 0xFF5B6E72.toInt(), 0xFF643444.toInt()),
        isBuiltIn = true,
      ),
      NamedPalette(
        id = "builtin_botanical_narcotic",
        name = "The Botanical Narcotic",
        colorsArgb = listOf(0xFF7A5B85.toInt(), 0xFF6F9190.toInt(), 0xFF68C8A3.toInt(), 0xFF66C875.toInt()),
        isBuiltIn = true,
      ),
      NamedPalette(
        id = "builtin_beautiful_offense",
        name = "The Beautiful Offense",
        colorsArgb = listOf(0xFF020100.toInt(), 0xFF5A5B9E.toInt(), 0xFF909986.toInt(), 0xFFE83332.toInt()),
        isBuiltIn = true,
      ),
      NamedPalette(
        id = "builtin_poisoned_bloom",
        name = "The Poisoned Bloom",
        colorsArgb = listOf(0xFFA6B8A0.toInt(), 0xFF8D749E.toInt(), 0xFFE10A45.toInt(), 0xFFD94F70.toInt(), 0xFFB04AF8.toInt()),
        isBuiltIn = true,
      ),
      NamedPalette(
        id = "builtin_nocturnal_alchemist",
        name = "The Nocturnal Alchemist",
        colorsArgb = listOf(0xFF0A0816.toInt(), 0xFF7872BA.toInt(), 0xFF342336.toInt(), 0xFF3F314A.toInt(), 0xFFC8C693.toInt(), 0xFF34369B.toInt()),
        isBuiltIn = true,
      ),
      NamedPalette(
        id = "builtin_carnivorous_appetite",
        name = "The Carnivorous Appetite",
        colorsArgb = listOf(0xFFE99D25.toInt(), 0xFFD35F30.toInt(), 0xFFB20101.toInt(), 0xFF6A0112.toInt(), 0xFF331024.toInt(), 0xFFB2D99E.toInt()),
        isBuiltIn = true,
      ),
      NamedPalette(
        id = "builtin_arterial_garden",
        name = "The Arterial Garden",
        colorsArgb = listOf(0xFF66C875.toInt(), 0xFFE83332.toInt(), 0xFFBC0105.toInt(), 0xFF6A0112.toInt(), 0xFF040011.toInt()),
        isBuiltIn = true,
      ),
    )

  val SORCERY_BUILTINS: List<SavedSorceryPreset> =
    listOf(
      SavedSorceryPreset("sorcery_halo", "Halo", TypographicSorceryState(pathMode = TextPathMode.CIRCLE), true),
      SavedSorceryPreset("sorcery_procession", "Procession", TypographicSorceryState(pathMode = TextPathMode.VERTICAL), true),
      SavedSorceryPreset("sorcery_serpent", "Serpent", TypographicSorceryState(pathMode = TextPathMode.WAVE, bendDeg = 65f, waveCycles = 2), true),
      SavedSorceryPreset("sorcery_arch", "Arch", TypographicSorceryState(pathMode = TextPathMode.ARC, bendDeg = 120f), true),
    )
}
