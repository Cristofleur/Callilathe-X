package com.example.domain.model

import java.util.UUID

// ─── M2.1: The Constitution (Typography, Colors, Gradients, Chambers) ─────────

enum class TypographyRole(val label: String, val defaultFamily: String, val defaultSizeSp: Float, val defaultTrackingSp: Float) {
  WORDMARK("Wordmark", "bodoni_moda", 34f, 2.4f),
  CHAMBER_TITLE("Chamber Title", "bodoni_moda", 22f, 2.6f),
  HEADING("Heading", "dm_sans", 15f, 0.8f),
  NAVIGATION("Navigation", "dm_mono", 11f, 1.4f),
  BUTTON("Button", "dm_sans", 13f, 1.6f),
  BODY("Body", "dm_sans", 14f, 0.15f),
  NUMERICAL("Numerical Controls", "dm_mono", 11f, 0.8f),
  ANNOTATION("Annotations", "dm_mono", 10f, 0.6f),
  ENTRANCE_TEXT("Entrance Text", "dm_sans", 12f, 1.7f),
}

data class TypographyRoleSpec(
  val fontSha256: String? = null,
  val bundledFamily: String = "dm_sans",
  val fontSizeSp: Float = 14f,
  val lineHeightMultiplier: Float = 1.25f,
  val letterSpacingSp: Float = 0.2f,
  val weight: Float = 400f,
  val width: Float = 100f,
  val slant: Float = 0f,
  val opticalSize: Float = 14f,
  val uppercase: Boolean = false,
  val italic: Boolean = false,
)

data class SurfaceGradientSpec(
  val enabled: Boolean = false,
  val startArgb: Int = 0xFF100D14.toInt(),
  val endArgb: Int = 0xFF140A2D.toInt(),
  val angleDeg: Float = 180f,
)

data class SemanticColorTokens(
  val background: Int = 0xFF100D14.toInt(),
  val surround: Int = 0xFF140A2D.toInt(),
  val panel: Int = 0xFF29262B.toInt(),
  val panelElevated: Int = 0xFF322E35.toInt(),
  val stage: Int = 0xFF211F21.toInt(),
  val line: Int = 0xFF514A52.toInt(),
  val textPrimary: Int = 0xFFE7D7B5.toInt(),
  val textSecondary: Int = 0xFFC5C2C8.toInt(),
  val accentPrimary: Int = 0xFFF34DAD.toInt(),
  val accentSecondary: Int = 0xFF97845B.toInt(),
  val active: Int = 0xFFC00065.toInt(),
  val danger: Int = 0xFFE85D75.toInt(),
  val success: Int = 0xFF7FD1A6.toInt(),
  val warning: Int = 0xFFD8DC95.toInt(),
  val onAccent: Int = 0xFF100D14.toInt(),
  val aubergine: Int = 0xFF39234F.toInt(),
  val violet: Int = 0xFF4C23E6.toInt(),
  val lockedRoles: Set<String> = emptySet(),
) {
  fun getByRole(role: String): Int = when (role) {
    "background" -> background
    "surround" -> surround
    "panel" -> panel
    "panelElevated" -> panelElevated
    "stage" -> stage
    "line" -> line
    "textPrimary" -> textPrimary
    "textSecondary" -> textSecondary
    "accentPrimary" -> accentPrimary
    "accentSecondary" -> accentSecondary
    "active" -> active
    "danger" -> danger
    "success" -> success
    "warning" -> warning
    "onAccent" -> onAccent
    "aubergine" -> aubergine
    "violet" -> violet
    else -> accentPrimary
  }

  fun withRole(role: String, argb: Int): SemanticColorTokens =
    if (role in lockedRoles) this
    else when (role) {
      "background" -> copy(background = argb)
      "surround" -> copy(surround = argb)
      "panel" -> copy(panel = argb)
      "panelElevated" -> copy(panelElevated = argb)
      "stage" -> copy(stage = argb)
      "line" -> copy(line = argb)
      "textPrimary" -> copy(textPrimary = argb)
      "textSecondary" -> copy(textSecondary = argb)
      "accentPrimary" -> copy(accentPrimary = argb)
      "accentSecondary" -> copy(accentSecondary = argb)
      "active" -> copy(active = argb)
      "danger" -> copy(danger = argb)
      "success" -> copy(success = argb)
      "warning" -> copy(warning = argb)
      "onAccent" -> copy(onAccent = argb)
      "aubergine" -> copy(aubergine = argb)
      "violet" -> copy(violet = argb)
      else -> this
    }

  companion object {
    val EDITABLE_ROLES: List<Pair<String, String>> = listOf(
      "background" to "Background",
      "surround" to "Surround",
      "panel" to "Panel",
      "panelElevated" to "Panel Elevated",
      "stage" to "Stage Frame",
      "line" to "Hairline",
      "textPrimary" to "Text Primary",
      "textSecondary" to "Text Secondary",
      "accentPrimary" to "Accent Primary",
      "accentSecondary" to "Brass / Secondary",
      "active" to "Active Rim",
      "danger" to "Danger / Error",
      "success" to "Success",
      "warning" to "Warning / Poison",
      "onAccent" to "On Accent",
      "aubergine" to "Container Tint",
      "violet" to "Ambient Glow",
    )
  }
}

enum class ChamberKey(val defaultTitle: String, val searchAlias: String) {
  THRESHOLD("THRESHOLD", "entrance home welcome"),
  ARCHIVE("ARCHIVE", "projects library saved files"),
  GENESIS("GENESIS", "new composition canvas create"),
  WORKSTATION("WORKSTATION", "editor stage layers canvas"),
  DARKROOM_SUPREME("DARKROOM SUPREME", "negative raw contact sheet curves color grading incision light"),
  FONT_FOUNDRY("FONT FOUNDRY", "fonts typeface glyphs"),
  TYPE_ATELIER("TYPE ATELIER", "typeface glyph bezier scriptorium ttf font forge kerning"),
  MATERIAL_VAULT("MATERIAL VAULT", "textures materials assets velvet"),
  MATERIAL_FOUNDRY("MATERIAL FOUNDRY", "seamless pattern repeat"),
  FORM_PHANTOM("FORM & PHANTOM", "geometry shape vector boolean shadow drop cast contact inner ambient"),
  EDITIONS_STUDIO("EDITIONS & REINCARNATION", "seventeenth proof 17 editions batch guides fitting evidence privacy"),
  PROSCENIUM("PROSCENIUM", "rehearsal grid carousel post"),
  VESTIARY("THE VESTIARY", "theme wardrobe personalization identity"),
  PRESERVATION("PRESERVATION", "backup restore checkpoint"),
  FIELD_MANUAL("FIELD MANUAL", "help guide tutorial instructions glossary practice demo manual"),
}

data class ChamberOverride(
  val displayTitle: String? = null,
  val accentOverrideArgb: Int? = null,
  val panelOverrideArgb: Int? = null,
  val backgroundOverrideArgb: Int? = null,
  val emblemAssetSha256: String? = null,
  val titleFontSha256: String? = null,
  val compactOverride: Boolean? = null,
)

// ─── M2.2: Heraldry & Materiality ────────────────────────────────────────────

enum class EmblemMode(val label: String) {
  FELINE_VECTOR("Feline Mark"),
  CUSTOM_IMAGE("Custom Image"),
  MONOCHROME_MARK("Monochrome"),
  HIDDEN("Hidden"),
}

enum class IconStyleMode(val label: String) {
  OUTLINED("Outlined"),
  SHARP("Sharp Miter"),
  FILLED("Filled"),
  EMPHASIZED("Emphasized"),
}

enum class SurfaceTextureSlot(val label: String) {
  BACKDROP("Backdrop"),
  PANEL("Panels"),
  HEADER("Headers"),
  BUTTON("Buttons"),
  CARD("Cards"),
  ENTRANCE("Entrance"),
}

enum class TextureTilingMode(val label: String) {
  REPEAT("Repeat"),
  MIRROR("Mirror"),
  CLAMP("Stretch Fit"),
}

data class SurfaceTextureAssignment(
  val slot: SurfaceTextureSlot,
  val assetSha256: String? = null,
  val sourceLabel: String = "Procedural Velvet",
  val tilingMode: TextureTilingMode = TextureTilingMode.REPEAT,
  val scale: Float = 1f,
  val rotationDeg: Float = 0f,
  val tintArgb: Int = 0xFFFFFFFF.toInt(),
  val tintAmount: Float = 0f,
  val opacity: Float = 0.22f,
  val blendModeName: String = "NORMAL",
)

data class CustomGlyphOverride(
  val glyphName: String,
  val assetSha256: String? = null,
  val svgPathData: String? = null,
  val tintArgb: Int? = null,
  val activeTintArgb: Int? = null,
  val sizeScale: Float = 1f,
  val disabledAlpha: Float = 0.42f,
)

data class GlyphCollection(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val overrides: Map<String, CustomGlyphOverride> = emptyMap(),
  val createdAt: Long = System.currentTimeMillis(),
)

data class EntranceConfig(
  val emblemMode: EmblemMode = EmblemMode.FELINE_VECTOR,
  val emblemAssetSha256: String? = null,
  val emblemScale: Float = 1f,
  val emblemOffsetYDp: Float = 0f,
  val showWordmark: Boolean = true,
  val wordmarkText: String = "CALLILATHE",
  val useCustomWordmarkText: Boolean = false,
  val wordmarkAssetSha256: String? = null,
  val editionTag: String = "X — ARMED ELEGANCE",
  val tagline: String = "THE LABORATORY OF APPLIED VANITY,\nTHE ORCHESTRATION OF FORM\n& THE TRANSMUTATION OF IMAGES.",
  val enterLabel: String = "ENTER THE LABORATORY",
  val resumeLabel: String = "RESUME LAST COMPOSITION",
  val showQuickResume: Boolean = true,
  val backdropAssetSha256: String? = null,
  val backdropOverlayAlpha: Float = 0.28f,
)

enum class LauncherIconAlias(val label: String, val aliasClass: String?, val previewBgArgb: Int, val previewRimArgb: Int) {
  DEFAULT_ARMED("Armed Elegance", null, 0xFF140A2D.toInt(), 0xFFF50075.toInt()),
  ARTERIAL_SALON("Arterial Salon", "com.example.LauncherArterial", 0xFF21070C.toInt(), 0xFFC0142C.toInt()),
  NECROTIC_PEARL("Necrotic Pearl", "com.example.LauncherPearl", 0xFF282A2E.toInt(), 0xFFD9DCE0.toInt()),
  POISON_CONSERVATORY("Poison Conservatory", "com.example.LauncherPoison", 0xFF0E1B11.toInt(), 0xFFB8D946.toInt()),
  MONOCHROME_FELINE("Monochrome", "com.example.LauncherMono", 0xFF111111.toInt(), 0xFFE7E7E7.toInt()),
}

data class IconFoundryConfig(
  val foregroundAssetSha256: String? = null,
  val foregroundScale: Float = 1f,
  val backgroundArgb: Int = 0xFF140A2D.toInt(),
  val backgroundGradientEndArgb: Int = 0xFF100D14.toInt(),
  val monochromePreview: Boolean = false,
  val selectedAlias: LauncherIconAlias = LauncherIconAlias.DEFAULT_ARMED,
  val shortcutLabel: String = "Callilathe X",
)

// ─── M2.3: The Architecture (Workspaces & Artwork Identity Kits) ─────────────

enum class WorkspaceHandedness(val label: String) {
  RIGHT("Right-Handed"),
  LEFT("Left-Handed"),
}

enum class InspectorPosition(val label: String) {
  BOTTOM("Bottom Bay"),
  SIDE_END("End Rail"),
  SIDE_START("Start Rail"),
}

enum class OpeningDestination(val label: String) {
  THRESHOLD("Threshold"),
  ARCHIVE("Archive"),
  RESUME_LAST("Resume Last"),
  PROSCENIUM("Proscenium"),
  VESTIARY("Vestiary"),
}

data class WorkspaceProfile(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val description: String = "",
  val pinnedTools: List<String> = listOf("TRANSFORM", "TYPE", "COLOR", "LAYERS", "EXPORT"),
  val toolbarOrder: List<String> = listOf(
    "TRANSFORM", "TYPE", "BLEND", "COLOR", "CHROMATIC", "DARKROOM", "DISSECTION", "LAYERS", "EXPORT",
  ),
  val handedness: WorkspaceHandedness = WorkspaceHandedness.RIGHT,
  val density: UiDensityMode = UiDensityMode.ADAPTIVE,
  val buttonSizeDp: Int = 48,
  val showGlyphLabels: Boolean = true,
  val defaultHandMode: Boolean = false,
  val defaultZoomFit: Boolean = true,
  val openingDestination: OpeningDestination = OpeningDestination.THRESHOLD,
  val inspectorPosition: InspectorPosition = InspectorPosition.BOTTOM,
  val strictTwoFingerPan: Boolean = true,
  val isBuiltIn: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * Artwork Identity Kit — belongs to ARTWORK, never mutates existing compositions
 * unless the owner explicitly applies it.
 */
data class ArtworkIdentityKit(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val paletteColorsArgb: List<Int> = listOf(
    0xFF100D14.toInt(), 0xFF4C23E6.toInt(), 0xFFC00065.toInt(), 0xFFD8DC95.toInt(), 0xFFE7D7B5.toInt(),
  ),
  val wordmarkText: String = "CALLILATHE",
  val wordmarkFontSha256: String? = null,
  val copyrightLine: String = "© Cristofleur",
  val recurringAssetSha256s: List<String> = emptyList(),
  val defaultExportFormat: DefaultExportFormat = DefaultExportFormat.PNG,
  val isBuiltIn: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis(),
)

data class SessionPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val wardrobeId: String,
  val workspaceId: String,
  val identityKitId: String,
  val applyWardrobe: Boolean = true,
  val applyWorkspace: Boolean = true,
  val applyIdentityKit: Boolean = false,
)

// ─── M2.4: Atmospherics & Reincarnation (Auntie Mame, Neutral Light) ─────────

enum class TransitionStyle(val label: String) {
  CRISP("Crisp"),
  SILK_FADE("Silk Fade"),
  INSTANT("Instant"),
}

data class AtmosphericsConfig(
  val entranceSoundEnabled: Boolean = false,
  val entranceSoundAssetSha256: String? = null,
  val entranceSoundVolume: Float = 0.7f,
  val confirmSoundEnabled: Boolean = false,
  val confirmSoundAssetSha256: String? = null,
  val confirmSoundVolume: Float = 0.6f,
  val hapticsEnabled: Boolean = true,
  val transitionStyle: TransitionStyle = TransitionStyle.CRISP,
  val reducedMotion: Boolean = false,
  val batteryConsciousRendering: Boolean = false,
  val ornamentIntensity: Float = 0.7f,
)

enum class AuntieMameMode(val label: String) {
  MANUAL("Manual"),
  NEXT_LAUNCH("Next Launch"),
  SCHEDULED("Scheduled Rule"),
  ENTRANCE_ONLY("Entrance Only"),
  SURPRISE_COLLECTION("Surprise in Collection"),
}

data class AuntieMameRule(
  val id: String = UUID.randomUUID().toString(),
  val label: String = "Friday Salon",
  val wardrobeId: String,
  val daysOfWeek: Set<Int> = setOf(java.util.Calendar.FRIDAY), // Calendar.SUNDAY=1 .. SATURDAY=7
  val hour12: Int = 3, // 1..12
  val minute: Int = 17, // 0..59
  val isPm: Boolean = true,
  val enabled: Boolean = true,
)

data class AuntieMameConfig(
  val mode: AuntieMameMode = AuntieMameMode.MANUAL,
  val nextLaunchWardrobeId: String? = null,
  val entranceOnlyWardrobeId: String? = null,
  val selectedCollectionIds: Set<String> = emptySet(),
  val rules: List<AuntieMameRule> = emptyList(),
  val requirePreviewVeto: Boolean = true,
  val lastAppliedRuleId: String? = null,
  val lastTriggeredDateKey: String? = null,
)

data class PendingWardrobeProposal(
  val targetWardrobeId: String,
  val reason: String,
  val ruleId: String? = null,
  val dateKey: String? = null,
)

data class NeutralLightState(
  val momentaryHeld: Boolean = false,
  val locked: Boolean = false,
) {
  val isActive: Boolean get() = momentaryHeld || locked
}

// ─── M2 Wardrobe Root Model & Preservation ───────────────────────────────────

data class Wardrobe(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val description: String = "",
  val isProtectedBuiltIn: Boolean = false,
  val isBuiltInInaugural: Boolean = false,
  val version: Int = 1,
  val updatedAt: Long = System.currentTimeMillis(),
  val colors: SemanticColorTokens = SemanticColorTokens(),
  val backdropGradient: SurfaceGradientSpec = SurfaceGradientSpec(enabled = true),
  val panelGradient: SurfaceGradientSpec = SurfaceGradientSpec(enabled = false),
  val typography: Map<TypographyRole, TypographyRoleSpec> = defaultTypographyMap(),
  val chamberOverrides: Map<ChamberKey, ChamberOverride> = emptyMap(),
  val entrance: EntranceConfig = EntranceConfig(),
  val textures: Map<SurfaceTextureSlot, SurfaceTextureAssignment> = emptyMap(),
  val glyphOverrides: Map<String, CustomGlyphOverride> = emptyMap(),
  val glyphCollectionId: String? = null,
  val iconStyle: IconStyleMode = IconStyleMode.SHARP,
  val iconFoundry: IconFoundryConfig = IconFoundryConfig(),
  val density: UiDensityMode = UiDensityMode.ADAPTIVE,
  val uiTypeScale: Float = 1.0f,
  val highContrast: Boolean = false,
  val atmospherics: AtmosphericsConfig = AtmosphericsConfig(),
  val collectionTags: Set<String> = emptySet(),
  val provenanceNote: String = "Original studio identity",
  val unknownFieldsJson: String = "{}",
) {
  companion object {
    fun defaultTypographyMap(): Map<TypographyRole, TypographyRoleSpec> =
      TypographyRole.entries.associateWith { role ->
        TypographyRoleSpec(
          bundledFamily = role.defaultFamily,
          fontSizeSp = role.defaultSizeSp,
          letterSpacingSp = role.defaultTrackingSp,
          italic = role == TypographyRole.WORDMARK || role == TypographyRole.CHAMBER_TITLE,
          weight = if (role == TypographyRole.HEADING || role == TypographyRole.BUTTON) 500f else 400f,
        )
      }
  }
}

data class WardrobeVersionSnapshot(
  val snapshotId: String = UUID.randomUUID().toString(),
  val wardrobeId: String,
  val version: Int,
  val savedAt: Long = System.currentTimeMillis(),
  val note: String = "",
  val wardrobeJson: String,
)

data class ContrastAuditItem(
  val pairName: String,
  val foregroundArgb: Int,
  val backgroundArgb: Int,
  val effectiveBackgroundArgb: Int,
  val ratio: Float,
  val passesAA: Boolean,
  val passesAALarge: Boolean,
  val suggestedForegroundArgb: Int? = null,
)

data class VestiaryImportReport(
  val valid: Boolean,
  val wardrobeName: String = "",
  val manifestVersion: Int = 0,
  val includedAssets: Int = 0,
  val rejectedEntries: List<String> = emptyList(),
  val warnings: List<String> = emptyList(),
  val errors: List<String> = emptyList(),
  val pendingWardrobeJson: String? = null,
)

data class VestiaryState(
  val schemaVersion: Int = 1,
  val wardrobes: List<Wardrobe> = emptyList(),
  val activeWardrobeId: String = "wardrobe_armed_elegance",
  val fittingRoomWardrobeId: String? = null,
  val workspaces: List<WorkspaceProfile> = emptyList(),
  val activeWorkspaceId: String = "workspace_studio_default",
  val identityKits: List<ArtworkIdentityKit> = emptyList(),
  val activeIdentityKitId: String = "kit_fleurographia",
  val sessionPresets: List<SessionPreset> = emptyList(),
  val glyphCollections: List<GlyphCollection> = emptyList(),
  val versionHistory: List<WardrobeVersionSnapshot> = emptyList(),
  val auntieMame: AuntieMameConfig = AuntieMameConfig(),
  val neutralLight: NeutralLightState = NeutralLightState(),
  val safeModeActive: Boolean = false,
  val safeModeReason: String? = null,
  val pendingMameProposal: PendingWardrobeProposal? = null,
  val activeEntranceOnlyWardrobeId: String? = null,
  val lastVariationCandidates: List<Wardrobe> = emptyList(),
) {
  val activeWardrobe: Wardrobe
    get() = wardrobes.firstOrNull { it.id == activeWardrobeId }
      ?: wardrobes.firstOrNull { it.id == "wardrobe_armed_elegance" }
      ?: Wardrobe(id = "wardrobe_armed_elegance", name = "Armed Elegance", isProtectedBuiltIn = true, isBuiltInInaugural = true)

  val displayedWardrobe: Wardrobe
    get() = fittingRoomWardrobeId?.let { id -> wardrobes.firstOrNull { it.id == id } } ?: activeWardrobe

  val activeWorkspace: WorkspaceProfile
    get() = workspaces.firstOrNull { it.id == activeWorkspaceId }
      ?: workspaces.firstOrNull()
      ?: WorkspaceProfile(id = "workspace_studio_default", name = "Studio Default", isBuiltIn = true)

  val activeIdentityKit: ArtworkIdentityKit
    get() = identityKits.firstOrNull { it.id == activeIdentityKitId }
      ?: identityKits.firstOrNull()
      ?: ArtworkIdentityKit(id = "kit_fleurographia", name = "FLEUROGRAPHIA", isBuiltIn = true)

  val entranceWardrobe: Wardrobe
    get() = when {
      fittingRoomWardrobeId != null -> displayedWardrobe
      activeEntranceOnlyWardrobeId != null -> wardrobes.firstOrNull { it.id == activeEntranceOnlyWardrobeId } ?: activeWardrobe
      else -> activeWardrobe
    }
}

enum class CounterpointMode(val label: String, val description: String) {
  INVERTED_POLARITY("Daylight / Inverted", "Flips dark↔light polarity with WCAG-audited readable text."),
  COMPLEMENTARY("Complementary", "Shifts chromatic accents 180° opposite while preserving surfaces."),
  SPLIT_COMPLEMENTARY("Split-Comp", "Shifts accent pair ±150° for dramatic editorial tension."),
  MONOCHROME_PROOF("Monochrome", "Desaturates chrome to sculptural mineral grayscale."),
}

enum class SnapshotRestoreScope(val label: String) {
  FULL("Full"),
  COLORS("Colors Only"),
  TYPOGRAPHY("Type Only"),
  TEXTURES("Textures Only"),
  ENTRANCE("Entrance Only"),
  ATMOSPHERICS("Atmospherics"),
}

data class VestiaryDiagnostics(
  val schemaVersion: Int,
  val wardrobeCount: Int,
  val customWardrobeCount: Int,
  val workspaceCount: Int,
  val identityKitCount: Int,
  val glyphCollectionCount: Int,
  val snapshotCount: Int,
  val storedAssetCount: Int,
  val missingFontRoleCount: Int,
  val failingContrastCount: Int,
  val safeModeActive: Boolean,
  val activeWardrobeName: String,
  val activeWorkspaceName: String,
)
