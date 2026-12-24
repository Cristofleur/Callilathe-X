package com.example.domain.vestiary

import android.graphics.Color
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.model.ArtworkIdentityKit
import com.example.domain.model.AtmosphericsConfig
import com.example.domain.model.AuntieMameConfig
import com.example.domain.model.AuntieMameMode
import com.example.domain.model.AuntieMameRule
import com.example.domain.model.ChamberKey
import com.example.domain.model.ChamberOverride
import com.example.domain.model.ContrastAuditItem
import com.example.domain.model.CounterpointMode
import com.example.domain.model.EmblemMode
import com.example.domain.model.EntranceConfig
import com.example.domain.model.IconFoundryConfig
import com.example.domain.model.IconStyleMode
import com.example.domain.model.InspectorPosition
import com.example.domain.model.LauncherIconAlias
import com.example.domain.model.OpeningDestination
import com.example.domain.model.PendingWardrobeProposal
import com.example.domain.model.SemanticColorTokens
import com.example.domain.model.SessionPreset
import com.example.domain.model.SnapshotRestoreScope
import com.example.domain.model.SurfaceGradientSpec
import com.example.domain.model.SurfaceTextureAssignment
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TransitionStyle
import com.example.domain.model.TypographyRole
import com.example.domain.model.UiDensityMode
import com.example.domain.model.VestiaryDiagnostics
import com.example.domain.model.VestiaryState
import com.example.domain.model.Wardrobe
import com.example.domain.model.WorkspaceHandedness
import com.example.domain.model.WorkspaceProfile
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

object VestiaryEngine {

  const val ARMED_ELEGANCE_ID = "wardrobe_armed_elegance"
  const val ARTERIAL_SALON_ID = "wardrobe_arterial_salon"
  const val NECROTIC_PEARL_ID = "wardrobe_necrotic_pearl"
  const val POISON_CONSERVATORY_ID = "wardrobe_poison_conservatory"

  const val DEFAULT_WORKSPACE_ID = "workspace_studio_default"
  const val DEFAULT_IDENTITY_KIT_ID = "kit_fleurographia"

  private val FORBIDDEN_EXTENSIONS = setOf(".dex", ".jar", ".so", ".apk", ".sh", ".bat", ".exe", ".js", ".kt", ".java", ".class")

  fun armedElegance(): Wardrobe = Wardrobe(
    id = ARMED_ELEGANCE_ID,
    name = "Armed Elegance",
    description = "Permanent protected studio identity — violet moiré, ivory lettering, poison gold, arterial magenta, tarnished brass.",
    isProtectedBuiltIn = true,
    isBuiltInInaugural = true,
    colors = SemanticColorTokens(),
    backdropGradient = SurfaceGradientSpec(enabled = true, startArgb = 0xFF100D14.toInt(), endArgb = 0xFF140A2D.toInt(), angleDeg = 180f),
    entrance = EntranceConfig(editionTag = "X — ARMED ELEGANCE"),
    iconFoundry = IconFoundryConfig(selectedAlias = LauncherIconAlias.DEFAULT_ARMED),
    provenanceNote = "Protected original CALLILATHE X house identity",
  )

  fun arterialSalon(): Wardrobe = Wardrobe(
    id = ARTERIAL_SALON_ID,
    name = "Arterial Salon",
    description = "Dark oxblood lacquer, arterial red lining, restrained brass glints and a lavish Threshold.",
    isProtectedBuiltIn = false,
    isBuiltInInaugural = true,
    colors = SemanticColorTokens(
      background = 0xFF120609.toInt(),
      surround = 0xFF21070C.toInt(),
      panel = 0xFF261217.toInt(),
      panelElevated = 0xFF33181F.toInt(),
      stage = 0xFF1B0E11.toInt(),
      line = 0xFF63323C.toInt(),
      textPrimary = 0xFFF0E1CE.toInt(),
      textSecondary = 0xFFCBB4AE.toInt(),
      accentPrimary = 0xFFE32645.toInt(),
      accentSecondary = 0xFFB09158.toInt(),
      active = 0xFFC0142C.toInt(),
      danger = 0xFFFF6678.toInt(),
      success = 0xFF8CD1A6.toInt(),
      warning = 0xFFE4CC81.toInt(),
      onAccent = 0xFF120609.toInt(),
      aubergine = 0xFF47121E.toInt(),
      violet = 0xFF8F1228.toInt(),
    ),
    backdropGradient = SurfaceGradientSpec(enabled = true, startArgb = 0xFF120609.toInt(), endArgb = 0xFF2B0810.toInt(), angleDeg = 180f),
    entrance = EntranceConfig(
      emblemMode = EmblemMode.FELINE_VECTOR,
      editionTag = "X — ARTERIAL SALON",
      tagline = "LACQUER, VERMILION SILK\n& SMALL GLINTS OF BRASS.",
    ),
    iconStyle = IconStyleMode.SHARP,
    iconFoundry = IconFoundryConfig(
      backgroundArgb = 0xFF21070C.toInt(),
      backgroundGradientEndArgb = 0xFF120609.toInt(),
      selectedAlias = LauncherIconAlias.ARTERIAL_SALON,
    ),
    atmospherics = AtmosphericsConfig(ornamentIntensity = 0.92f),
    provenanceNote = "Inaugural trial wardrobe — editable copy supported",
  )

  fun necroticPearl(): Wardrobe = Wardrobe(
    id = NECROTIC_PEARL_ID,
    name = "Necrotic Pearl",
    description = "Irregular mineral surfaces, pallid cool light and silver hairlines for retouching and exposure checks.",
    isProtectedBuiltIn = false,
    isBuiltInInaugural = true,
    colors = SemanticColorTokens(
      background = 0xFF181A1E.toInt(),
      surround = 0xFF22252A.toInt(),
      panel = 0xFF2B2E34.toInt(),
      panelElevated = 0xFF363A42.toInt(),
      stage = 0xFF202226.toInt(),
      line = 0xFF5A606A.toInt(),
      textPrimary = 0xFFE8EAEE.toInt(),
      textSecondary = 0xFFB8BEC7.toInt(),
      accentPrimary = 0xFFD9DCE0.toInt(),
      accentSecondary = 0xFF9EA6B3.toInt(),
      active = 0xFFAAB4C4.toInt(),
      danger = 0xFFE57A84.toInt(),
      success = 0xFF8BC6A8.toInt(),
      warning = 0xFFD8D0A8.toInt(),
      onAccent = 0xFF14161A.toInt(),
      aubergine = 0xFF343A44.toInt(),
      violet = 0xFF5A6578.toInt(),
    ),
    backdropGradient = SurfaceGradientSpec(enabled = true, startArgb = 0xFF181A1E.toInt(), endArgb = 0xFF252930.toInt(), angleDeg = 160f),
    entrance = EntranceConfig(
      emblemMode = EmblemMode.MONOCHROME_MARK,
      editionTag = "X — NECROTIC PEARL",
      tagline = "MINERAL LIGHT, COOL SILVER\n& SEVERE EXPOSURE PROOFING.",
    ),
    iconStyle = IconStyleMode.OUTLINED,
    iconFoundry = IconFoundryConfig(
      backgroundArgb = 0xFF282A2E.toInt(),
      backgroundGradientEndArgb = 0xFF181A1E.toInt(),
      selectedAlias = LauncherIconAlias.NECROTIC_PEARL,
    ),
    atmospherics = AtmosphericsConfig(ornamentIntensity = 0.25f, batteryConsciousRendering = true),
    provenanceNote = "Inaugural trial wardrobe — neutral mineral light",
  )

  fun poisonConservatory(): Wardrobe = Wardrobe(
    id = POISON_CONSERVATORY_ID,
    name = "Poison Conservatory",
    description = "Acid yellow-green against near-black foliage with a warm amber interruption for prints and textile repeats.",
    isProtectedBuiltIn = false,
    isBuiltInInaugural = true,
    colors = SemanticColorTokens(
      background = 0xFF0A120C.toInt(),
      surround = 0xFF111F15.toInt(),
      panel = 0xFF1A281E.toInt(),
      panelElevated = 0xFF233528.toInt(),
      stage = 0xFF131D16.toInt(),
      line = 0xFF425947.toInt(),
      textPrimary = 0xFFE9EDCF.toInt(),
      textSecondary = 0xFFB8C4AD.toInt(),
      accentPrimary = 0xFFC5DE5B.toInt(),
      accentSecondary = 0xFFD2934A.toInt(),
      active = 0xFF9EC23E.toInt(),
      danger = 0xFFE56B6B.toInt(),
      success = 0xFF7FD995.toInt(),
      warning = 0xFFE0B45A.toInt(),
      onAccent = 0xFF0A120C.toInt(),
      aubergine = 0xFF283A22.toInt(),
      violet = 0xFF567332.toInt(),
    ),
    backdropGradient = SurfaceGradientSpec(enabled = true, startArgb = 0xFF0A120C.toInt(), endArgb = 0xFF142619.toInt(), angleDeg = 180f),
    entrance = EntranceConfig(
      emblemMode = EmblemMode.FELINE_VECTOR,
      editionTag = "X — POISON CONSERVATORY",
      tagline = "NOCTURNAL FOLIAGE, ACID GOLD\n& TEXTILE REPEATS.",
    ),
    iconStyle = IconStyleMode.EMPHASIZED,
    iconFoundry = IconFoundryConfig(
      backgroundArgb = 0xFF0E1B11.toInt(),
      backgroundGradientEndArgb = 0xFF0A120C.toInt(),
      selectedAlias = LauncherIconAlias.POISON_CONSERVATORY,
    ),
    atmospherics = AtmosphericsConfig(ornamentIntensity = 0.8f),
    provenanceNote = "Inaugural trial wardrobe — botanical print room",
  )

  fun inauguralWardrobes(): List<Wardrobe> = listOf(
    armedElegance(),
    arterialSalon(),
    necroticPearl(),
    poisonConservatory(),
  )

  fun defaultWorkspaces(): List<WorkspaceProfile> = listOf(
    WorkspaceProfile(
      id = DEFAULT_WORKSPACE_ID,
      name = "Studio Default",
      description = "Balanced Armed Elegance layout with all nine Workstation tools.",
      isBuiltIn = true,
    ),
    WorkspaceProfile(
      id = "workspace_portrait_retouch",
      name = "Portrait Retouch",
      description = "Prioritizes Darkroom, Dissection, Chromatic Isolation and Color Lab.",
      pinnedTools = listOf("DARKROOM", "DISSECTION", "CHROMATIC", "COLOR", "LAYERS"),
      toolbarOrder = listOf("DARKROOM", "DISSECTION", "CHROMATIC", "COLOR", "BLEND", "TRANSFORM", "TYPE", "LAYERS", "EXPORT"),
      density = UiDensityMode.COMPACT,
      defaultHandMode = true,
      isBuiltIn = true,
    ),
    WorkspaceProfile(
      id = "workspace_type_print",
      name = "Type & Print",
      description = "Places Type, Transform, Layers and Export forward for lettering & sleeves.",
      pinnedTools = listOf("TYPE", "TRANSFORM", "COLOR", "LAYERS", "EXPORT"),
      toolbarOrder = listOf("TYPE", "TRANSFORM", "COLOR", "LAYERS", "EXPORT", "BLEND", "CHROMATIC", "DARKROOM", "DISSECTION"),
      density = UiDensityMode.SPACIOUS,
      showGlyphLabels = true,
      isBuiltIn = true,
    ),
    WorkspaceProfile(
      id = "workspace_left_handed",
      name = "Left-Handed Compact",
      description = "Moves inspector to the start rail on wide displays with compact controls.",
      handedness = WorkspaceHandedness.LEFT,
      inspectorPosition = InspectorPosition.SIDE_START,
      density = UiDensityMode.COMPACT,
      buttonSizeDp = 48,
      isBuiltIn = true,
    ),
  )

  fun defaultIdentityKits(): List<ArtworkIdentityKit> = listOf(
    ArtworkIdentityKit(
      id = DEFAULT_IDENTITY_KIT_ID,
      name = "FLEUROGRAPHIA",
      paletteColorsArgb = listOf(
        0xFF100D14.toInt(), 0xFF4C23E6.toInt(), 0xFFC00065.toInt(), 0xFFD8DC95.toInt(), 0xFFE7D7B5.toInt(),
      ),
      wordmarkText = "CALLILATHE",
      copyrightLine = "© Cristofleur",
      isBuiltIn = true,
    ),
  )

  fun defaultSessionPresets(): List<SessionPreset> = listOf(
    SessionPreset(
      id = "preset_salon_night",
      name = "Friday Salon",
      wardrobeId = ARTERIAL_SALON_ID,
      workspaceId = DEFAULT_WORKSPACE_ID,
      identityKitId = DEFAULT_IDENTITY_KIT_ID,
      applyWardrobe = true,
      applyWorkspace = true,
      applyIdentityKit = false,
    ),
    SessionPreset(
      id = "preset_pearl_proofing",
      name = "Pearl Retouch Room",
      wardrobeId = NECROTIC_PEARL_ID,
      workspaceId = "workspace_portrait_retouch",
      identityKitId = DEFAULT_IDENTITY_KIT_ID,
      applyWardrobe = true,
      applyWorkspace = true,
      applyIdentityKit = false,
    ),
  )

  fun createDefaultState(): VestiaryState = VestiaryState(
    wardrobes = inauguralWardrobes(),
    activeWardrobeId = ARMED_ELEGANCE_ID,
    workspaces = defaultWorkspaces(),
    activeWorkspaceId = DEFAULT_WORKSPACE_ID,
    identityKits = defaultIdentityKits(),
    activeIdentityKitId = DEFAULT_IDENTITY_KIT_ID,
    sessionPresets = defaultSessionPresets(),
    auntieMame = AuntieMameConfig(
      mode = AuntieMameMode.MANUAL,
      selectedCollectionIds = setOf(ARMED_ELEGANCE_ID, ARTERIAL_SALON_ID, NECROTIC_PEARL_ID, POISON_CONSERVATORY_ID),
      rules = listOf(
        AuntieMameRule(
          id = "rule_friday_317",
          label = "Friday 3:17 PM Salon",
          wardrobeId = ARTERIAL_SALON_ID,
          daysOfWeek = setOf(Calendar.FRIDAY),
          hour12 = 3,
          minute = 17,
          isPm = true,
          enabled = false,
        ),
      ),
    ),
  )

  /**
   * Neutral Light Proofing Wardrobe:
   * Strips ALL decorative color and texture from UI chrome ONLY.
   * Never touches documents, history, rendering pipeline, or exported pixels.
   */
  fun neutralLightWardrobe(base: Wardrobe): Wardrobe = base.copy(
    id = "wardrobe_neutral_light_active",
    name = "Neutral Light (Proofing)",
    colors = SemanticColorTokens(
      background = 0xFF1E1E1E.toInt(),
      surround = 0xFF222222.toInt(),
      panel = 0xFF2A2A2A.toInt(),
      panelElevated = 0xFF343434.toInt(),
      stage = 0xFF262626.toInt(),
      line = 0xFF565656.toInt(),
      textPrimary = 0xFFE2E2E2.toInt(),
      textSecondary = 0xFFB5B5B5.toInt(),
      accentPrimary = 0xFFD0D0D0.toInt(),
      accentSecondary = 0xFF9A9A9A.toInt(),
      active = 0xFFFFFFFF.toInt(),
      danger = 0xFFD98888.toInt(),
      success = 0xFF9CC2A8.toInt(),
      warning = 0xFFD4CCA0.toInt(),
      onAccent = 0xFF1A1A1A.toInt(),
      aubergine = 0xFF3A3A3A.toInt(),
      violet = 0xFF444444.toInt(),
    ),
    backdropGradient = SurfaceGradientSpec(enabled = false),
    panelGradient = SurfaceGradientSpec(enabled = false),
    textures = emptyMap(),
    chamberOverrides = emptyMap(),
    entrance = base.entrance.copy(
      emblemMode = EmblemMode.MONOCHROME_MARK,
      backdropAssetSha256 = null,
      backdropOverlayAlpha = 0f,
    ),
    atmospherics = base.atmospherics.copy(
      ornamentIntensity = 0f,
      reducedMotion = true,
      transitionStyle = TransitionStyle.INSTANT,
    ),
  )

  // ── Contrast Auditing (including textured surface luminance simulation) ──

  fun relativeLuminance(argb: Int): Double {
    fun chan(c: Int): Double {
      val v = c / 255.0
      return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    val r = Color.red(argb)
    val g = Color.green(argb)
    val b = Color.blue(argb)
    return 0.2126 * chan(r) + 0.7152 * chan(g) + 0.0722 * chan(b)
  }

  fun computeContrastRatio(fgArgb: Int, bgArgb: Int): Float {
    val l1 = relativeLuminance(fgArgb)
    val l2 = relativeLuminance(bgArgb)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return ((lighter + 0.05) / (darker + 0.05)).toFloat()
  }

  fun blendColors(baseArgb: Int, overlayArgb: Int, alpha: Float): Int {
    val a = alpha.coerceIn(0f, 1f)
    val r = (Color.red(baseArgb) * (1f - a) + Color.red(overlayArgb) * a).roundToInt().coerceIn(0, 255)
    val g = (Color.green(baseArgb) * (1f - a) + Color.green(overlayArgb) * a).roundToInt().coerceIn(0, 255)
    val b = (Color.blue(baseArgb) * (1f - a) + Color.blue(overlayArgb) * a).roundToInt().coerceIn(0, 255)
    return Color.argb(255, r, g, b)
  }

  fun suggestReadableSubstitute(fgArgb: Int, bgArgb: Int, targetRatio: Float = 4.5f): Int {
    if (computeContrastRatio(fgArgb, bgArgb) >= targetRatio) return fgArgb
    val hsl = ColorLabEngine.rgbToHsl(fgArgb)
    val bgLum = relativeLuminance(bgArgb)
    val preferredLightFirst = bgLum < 0.179

    fun search(goLight: Boolean): Int? {
      for (step in 1..22) {
        val lum = if (goLight) (hsl[2] + step * 0.045f).coerceAtMost(1f) else (hsl[2] - step * 0.045f).coerceAtLeast(0f)
        val candidate = ColorLabEngine.hslToArgb(hsl[0], (hsl[1] * 0.85f).coerceIn(0f, 1f), lum)
        if (computeContrastRatio(candidate, bgArgb) >= targetRatio) return candidate
      }
      return null
    }

    search(preferredLightFirst)?.let { return it }
    search(!preferredLightFirst)?.let { return it }

    val lightExtreme = 0xFFFFFFFF.toInt()
    val darkExtreme = 0xFF100D14.toInt()
    return if (computeContrastRatio(lightExtreme, bgArgb) >= computeContrastRatio(darkExtreme, bgArgb)) {
      lightExtreme
    } else {
      darkExtreme
    }
  }

  fun auditWardrobeContrast(wardrobe: Wardrobe): List<ContrastAuditItem> {
    val c = wardrobe.colors
    val panelTex = wardrobe.textures[SurfaceTextureSlot.PANEL]
    val effectivePanel = if (panelTex != null && panelTex.opacity > 0.01f) {
      blendColors(c.panel, panelTex.tintArgb, panelTex.opacity)
    } else c.panel

    val cardTex = wardrobe.textures[SurfaceTextureSlot.CARD]
    val effectiveCard = if (cardTex != null && cardTex.opacity > 0.01f) {
      blendColors(c.panelElevated, cardTex.tintArgb, cardTex.opacity)
    } else c.panelElevated

    val pairs = listOf(
      Triple("Primary Text / Panel", c.textPrimary, effectivePanel),
      Triple("Secondary Text / Panel", c.textSecondary, effectivePanel),
      Triple("Primary Text / Elevated", c.textPrimary, effectiveCard),
      Triple("Text / Background", c.textPrimary, c.background),
      Triple("On Accent / Primary", c.onAccent, c.accentPrimary),
      Triple("Accent / Panel", c.accentPrimary, effectivePanel),
      Triple("Danger / Panel", c.danger, effectivePanel),
    )

    return pairs.map { (name, fg, bg) ->
      val ratio = computeContrastRatio(fg, bg)
      val aa = ratio >= 4.5f
      val aaLarge = ratio >= 3.0f
      ContrastAuditItem(
        pairName = name,
        foregroundArgb = fg,
        backgroundArgb = c.panel,
        effectiveBackgroundArgb = bg,
        ratio = ratio,
        passesAA = aa,
        passesAALarge = aaLarge,
        suggestedForegroundArgb = if (!aa) suggestReadableSubstitute(fg, bg) else null,
      )
    }
  }

  // ── Auntie Mame Protocol (Safe Boundaries & Scheduling) ──────────────────

  fun isSafeBoundary(
    isStrokeActive: Boolean,
    isColorSamplingActive: Boolean,
    isProofingActive: Boolean,
    isExporting: Boolean,
  ): Boolean = !isStrokeActive && !isColorSamplingActive && !isProofingActive && !isExporting

  fun ruleMatchesTime(rule: AuntieMameRule, calendar: Calendar): Boolean {
    if (!rule.enabled) return false
    val day = calendar.get(Calendar.DAY_OF_WEEK)
    if (rule.daysOfWeek.isNotEmpty() && day !in rule.daysOfWeek) return false
    val expectedHour24 = when {
      rule.isPm && rule.hour12 == 12 -> 12
      rule.isPm -> (rule.hour12 % 12) + 12
      !rule.isPm && rule.hour12 == 12 -> 0
      else -> rule.hour12 % 12
    }
    return calendar.get(Calendar.HOUR_OF_DAY) == expectedHour24 &&
      calendar.get(Calendar.MINUTE) == rule.minute
  }

  fun dateKeyFor(calendar: Calendar): String =
    "%04d-%02d-%02d_%02d:%02d".format(
      Locale.US,
      calendar.get(Calendar.YEAR),
      calendar.get(Calendar.MONTH) + 1,
      calendar.get(Calendar.DAY_OF_MONTH),
      calendar.get(Calendar.HOUR_OF_DAY),
      calendar.get(Calendar.MINUTE),
    )

  fun evaluateAuntieMameOnLaunch(
    state: VestiaryState,
    calendar: Calendar = Calendar.getInstance(),
    isSafeBoundaryNow: Boolean = true,
    random: Random = Random.Default,
  ): PendingWardrobeProposal? {
    if (!isSafeBoundaryNow) return null
    val cfg = state.auntieMame
    val availableIds = state.wardrobes.map { it.id }.toSet()
    val dateKey = dateKeyFor(calendar)

    return when (cfg.mode) {
      AuntieMameMode.MANUAL -> null
      AuntieMameMode.NEXT_LAUNCH -> {
        val target = cfg.nextLaunchWardrobeId?.takeIf { it in availableIds } ?: return null
        PendingWardrobeProposal(targetWardrobeId = target, reason = "Next-launch wardrobe dressing", dateKey = dateKey)
      }
      AuntieMameMode.ENTRANCE_ONLY -> {
        val target = cfg.entranceOnlyWardrobeId?.takeIf { it in availableIds } ?: return null
        PendingWardrobeProposal(targetWardrobeId = target, reason = "Entrance-only dressing", dateKey = dateKey)
      }
      AuntieMameMode.SURPRISE_COLLECTION -> {
        val pool = cfg.selectedCollectionIds.filter { it in availableIds && it != state.activeWardrobeId }
          .ifEmpty { cfg.selectedCollectionIds.filter { it in availableIds } }
          .ifEmpty { availableIds.toList() }
        if (pool.isEmpty()) return null
        val chosen = pool[random.nextInt(pool.size)]
        PendingWardrobeProposal(targetWardrobeId = chosen, reason = "Surprise from selected collection", dateKey = dateKey)
      }
      AuntieMameMode.SCHEDULED -> {
        val matched = cfg.rules.firstOrNull { rule ->
          rule.wardrobeId in availableIds &&
            ruleMatchesTime(rule, calendar) &&
            !(cfg.lastAppliedRuleId == rule.id && cfg.lastTriggeredDateKey == dateKey)
        } ?: return null
        val amPm = if (matched.isPm) "PM" else "AM"
        val minStr = "%02d".format(Locale.US, matched.minute)
        PendingWardrobeProposal(
          targetWardrobeId = matched.wardrobeId,
          reason = "Scheduled: ${matched.label} (${matched.hour12}:$minStr $amPm)",
          ruleId = matched.id,
          dateKey = dateKey,
        )
      }
    }
  }

  // ── M2.4: Variation Generator, Seamstress & Chameleon ────────────────────

  fun generateSeededVariation(
    base: Wardrobe,
    seed: Long,
    strength: Float = 0.45f,
    lockTypography: Boolean = true,
    lockTextures: Boolean = true,
    lockColorRoles: Set<String> = emptySet(),
  ): Wardrobe {
    val rng = Random(seed)
    val s = strength.coerceIn(0f, 1f)
    val hueShift = (rng.nextFloat() * 2f - 1f) * 95f * s
    val satScale = 1f + (rng.nextFloat() * 2f - 1f) * 0.35f * s
    val lumShift = (rng.nextFloat() * 2f - 1f) * 0.08f * s

    fun shiftColor(argb: Int, isNeutral: Boolean = false): Int {
      val hsl = ColorLabEngine.rgbToHsl(argb)
      val h = if (isNeutral) hsl[0] + hueShift * 0.2f else hsl[0] + hueShift
      val sat = if (isNeutral) (hsl[1] * (0.85f + 0.3f * rng.nextFloat())).coerceIn(0f, 0.28f) else (hsl[1] * satScale).coerceIn(0.22f, 0.96f)
      val lum = (hsl[2] + lumShift).coerceIn(0.05f, 0.95f)
      return ColorLabEngine.hslToArgb(h, sat, lum)
    }

    val effectiveLocked = base.colors.lockedRoles + lockColorRoles
    var colors = base.colors.copy(lockedRoles = effectiveLocked)
    val neutralKeys = setOf("background", "surround", "panel", "panelElevated", "stage", "line", "textPrimary", "textSecondary", "onAccent")
    SemanticColorTokens.EDITABLE_ROLES.forEach { (key, _) ->
      if (key !in effectiveLocked) {
        colors = colors.withRole(key, shiftColor(base.colors.getByRole(key), key in neutralKeys))
      }
    }

    // Enforce legible primary text on panel if unlocked
    if ("textPrimary" !in effectiveLocked) {
      colors = colors.copy(textPrimary = suggestReadableSubstitute(colors.textPrimary, colors.panel, 5.5f))
    }
    if ("onAccent" !in effectiveLocked) {
      colors = colors.copy(onAccent = suggestReadableSubstitute(colors.onAccent, colors.accentPrimary, 4.5f))
    }

    return base.copy(
      id = UUID.randomUUID().toString(),
      name = "${base.name} · Seed ${seed.toString().takeLast(4)}",
      isProtectedBuiltIn = false,
      isBuiltInInaugural = false,
      version = 1,
      updatedAt = System.currentTimeMillis(),
      colors = colors,
      typography = if (lockTypography) base.typography else Wardrobe.defaultTypographyMap(),
      textures = if (lockTextures) base.textures else emptyMap(),
      backdropGradient = base.backdropGradient.copy(startArgb = colors.background, endArgb = colors.surround),
      provenanceNote = "Seeded variation from ${base.name} (seed=$seed, strength=${(s * 100).roundToInt()}%)",
    )
  }

  fun seamstressInherit(
    target: Wardrobe,
    source: Wardrobe,
    inheritColors: Boolean,
    inheritTypography: Boolean,
    inheritTextures: Boolean,
    inheritEntrance: Boolean,
    inheritAtmospherics: Boolean,
    inheritChambers: Boolean,
  ): Wardrobe {
    require(!target.isProtectedBuiltIn) { "Armed Elegance is protected. Duplicate it before altering." }
    return target.copy(
      colors = if (inheritColors) source.colors else target.colors,
      backdropGradient = if (inheritColors) source.backdropGradient else target.backdropGradient,
      panelGradient = if (inheritColors) source.panelGradient else target.panelGradient,
      typography = if (inheritTypography) source.typography else target.typography,
      textures = if (inheritTextures) source.textures else target.textures,
      entrance = if (inheritEntrance) source.entrance else target.entrance,
      atmospherics = if (inheritAtmospherics) source.atmospherics else target.atmospherics,
      chamberOverrides = if (inheritChambers) source.chamberOverrides else target.chamberOverrides,
      version = target.version + 1,
      updatedAt = System.currentTimeMillis(),
      provenanceNote = "Seamstress inherited from ${source.name}",
    )
  }

  fun chameleonFromPalette(
    base: Wardrobe,
    paletteColorsArgb: List<Int>,
    name: String,
    textureSha256: String? = null,
    textureSourceLabel: String = "Derived Photo Surface",
  ): Wardrobe {
    require(paletteColorsArgb.isNotEmpty()) { "Supply at least one color for Chameleon." }
    val sortedByLum = paletteColorsArgb.sortedBy { relativeLuminance(it) }
    val darkest = sortedByLum.first()
    val mid = sortedByLum[sortedByLum.size / 2]
    val brightest = sortedByLum.last()
    val vibrant = paletteColorsArgb.maxByOrNull { ColorLabEngine.rgbToHsl(it)[1] } ?: brightest

    val bg = blendColors(darkest, 0xFF0A080C.toInt(), 0.45f)
    val surround = blendColors(darkest, mid, 0.25f)
    val panel = blendColors(darkest, mid, 0.32f)
    val elevated = blendColors(panel, brightest, 0.14f)
    val line = blendColors(panel, brightest, 0.32f)
    val textPrimary = suggestReadableSubstitute(brightest, panel, 6.0f)
    val textSecondary = suggestReadableSubstitute(blendColors(textPrimary, panel, 0.28f), panel, 4.5f)
    val accent = vibrant
    val onAccent = suggestReadableSubstitute(bg, accent, 4.5f)

    val textures = if (!textureSha256.isNullOrBlank()) {
      base.textures + (SurfaceTextureSlot.BACKDROP to SurfaceTextureAssignment(
        slot = SurfaceTextureSlot.BACKDROP,
        assetSha256 = textureSha256,
        sourceLabel = textureSourceLabel,
        opacity = 0.24f,
        tintArgb = bg,
        tintAmount = 0.35f,
      ))
    } else base.textures

    return base.copy(
      id = UUID.randomUUID().toString(),
      name = name.trim().ifBlank { "Chameleon Interior" },
      isProtectedBuiltIn = false,
      isBuiltInInaugural = false,
      version = 1,
      updatedAt = System.currentTimeMillis(),
      colors = base.colors.copy(
        background = bg,
        surround = surround,
        panel = panel,
        panelElevated = elevated,
        stage = bg,
        line = line,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        accentPrimary = accent,
        accentSecondary = mid,
        active = accent,
        onAccent = onAccent,
      ),
      backdropGradient = SurfaceGradientSpec(enabled = true, startArgb = bg, endArgb = surround, angleDeg = 180f),
      textures = textures,
      provenanceNote = "Chameleon interior derived from ${paletteColorsArgb.size} sampled colors",
    )
  }

  // ── Safety Validators (SVG, Filenames, Paths, Hex) ───────────────────────

  fun isSafeEntryPath(entryName: String): Boolean {
    if (entryName.isBlank() || entryName.length > 240) return false
    if (entryName.startsWith("/") || entryName.startsWith("\\")) return false
    if (entryName.contains("..") || entryName.contains('\u0000')) return false
    val lower = entryName.lowercase(Locale.US)
    if (FORBIDDEN_EXTENSIONS.any { lower.endsWith(it) }) return false
    return true
  }

  fun validateSvgSafety(svgContent: String, maxBytes: Int = 512 * 1024): Result<String> {
    if (svgContent.isBlank()) return Result.failure(IllegalArgumentException("SVG is empty."))
    if (svgContent.toByteArray(Charsets.UTF_8).size > maxBytes) {
      return Result.failure(IllegalArgumentException("SVG exceeds ${maxBytes / 1024} KB limit."))
    }
    val lower = svgContent.lowercase(Locale.US)
    val forbidden = listOf("<script", "<foreignobject", "javascript:", "onclick=", "onload=", "onerror=", "http://", "https://", "<!entity")
    forbidden.forEach { token ->
      if (lower.contains(token) && !(token == "http://" && lower.contains("xmlns=\"http://www.w3.org/2000/svg\""))) {
        return Result.failure(IllegalArgumentException("SVG contains disallowed construct: $token"))
      }
    }
    if (!lower.contains("<svg") || !lower.contains("</svg>")) {
      return Result.failure(IllegalArgumentException("Content is not a complete SVG document."))
    }
    return Result.success(svgContent)
  }

  fun chamberDisplayTitle(wardrobe: Wardrobe, key: ChamberKey): String =
    wardrobe.chamberOverrides[key]?.displayTitle?.takeIf { it.isNotBlank() } ?: key.defaultTitle

  fun chamberMatchesSearch(wardrobe: Wardrobe, key: ChamberKey, query: String): Boolean {
    val q = query.trim().lowercase(Locale.US)
    if (q.isEmpty()) return true
    return chamberDisplayTitle(wardrobe, key).lowercase(Locale.US).contains(q) ||
      key.defaultTitle.lowercase(Locale.US).contains(q) ||
      key.searchAlias.lowercase(Locale.US).contains(q)
  }

  fun safeFontFallbackFamily(role: TypographyRole, specFontSha: String?, fontExists: (String) -> Boolean): String {
    if (!specFontSha.isNullOrBlank() && fontExists(specFontSha)) return "imported:$specFontSha"
    return role.defaultFamily
  }

  fun parseColorInput(raw: String): Int? = ColorLabEngine.parseHexColor(raw)

  fun formatColorHex(argb: Int): String = ColorLabEngine.formatHex(argb, includeAlpha = false)

  fun duplicateAsCustom(source: Wardrobe, newName: String): Wardrobe = source.copy(
    id = UUID.randomUUID().toString(),
    name = newName.trim().ifBlank { "${source.name} Copy" },
    isProtectedBuiltIn = false,
    isBuiltInInaugural = false,
    version = 1,
    updatedAt = System.currentTimeMillis(),
    provenanceNote = "Duplicated from ${source.name} (v${source.version})",
  )

  /**
   * Counterpoint: derives an intentional harmonic or polarity-inverted counterpart
   * from a base wardrobe while honoring locked color roles and verifying WCAG contrast.
   */
  fun generateCounterpointWardrobe(base: Wardrobe, mode: CounterpointMode): Wardrobe {
    val locked = base.colors.lockedRoles
    var c = base.colors

    fun shiftHue(argb: Int, deg: Float, satScale: Float = 1f): Int {
      val hsl = ColorLabEngine.rgbToHsl(argb)
      return ColorLabEngine.hslToArgb(hsl[0] + deg, (hsl[1] * satScale).coerceIn(0f, 1f), hsl[2])
    }

    when (mode) {
      CounterpointMode.INVERTED_POLARITY -> {
        val baseDark = relativeLuminance(c.background) < 0.35
        val targetBg = if (baseDark) 0xFFF2ECE2.toInt() else 0xFF100D14.toInt()
        val targetSurround = if (baseDark) 0xFFE6DED1.toInt() else 0xFF17131E.toInt()
        val targetPanel = if (baseDark) 0xFFECE5DA.toInt() else 0xFF231F29.toInt()
        val targetElevated = if (baseDark) 0xFFF8F4EE.toInt() else 0xFF2E2936.toInt()
        val targetStage = if (baseDark) 0xFFE0D7CA.toInt() else 0xFF1B1820.toInt()
        val targetLine = if (baseDark) 0xFFB4A99A.toInt() else 0xFF514A52.toInt()
        val targetText = suggestReadableSubstitute(if (baseDark) 0xFF18141A.toInt() else 0xFFE7D7B5.toInt(), targetPanel, 7.0f)
        val targetText2 = suggestReadableSubstitute(if (baseDark) 0xFF473F42.toInt() else 0xFFC5C2C8.toInt(), targetPanel, 4.8f)
        c = c.withRole("background", targetBg)
          .withRole("surround", targetSurround)
          .withRole("panel", targetPanel)
          .withRole("panelElevated", targetElevated)
          .withRole("stage", targetStage)
          .withRole("line", targetLine)
          .withRole("textPrimary", targetText)
          .withRole("textSecondary", targetText2)
          .withRole("onAccent", suggestReadableSubstitute(c.onAccent, c.accentPrimary, 4.5f))
      }
      CounterpointMode.COMPLEMENTARY -> {
        c = c.withRole("accentPrimary", shiftHue(c.accentPrimary, 180f))
          .withRole("active", shiftHue(c.active, 180f))
          .withRole("accentSecondary", shiftHue(c.accentSecondary, 180f))
          .withRole("aubergine", shiftHue(c.aubergine, 180f, 0.85f))
          .withRole("violet", shiftHue(c.violet, 180f, 0.85f))
        c = c.withRole("onAccent", suggestReadableSubstitute(c.onAccent, c.accentPrimary, 4.5f))
      }
      CounterpointMode.SPLIT_COMPLEMENTARY -> {
        c = c.withRole("accentPrimary", shiftHue(c.accentPrimary, 150f))
          .withRole("active", shiftHue(c.active, 150f))
          .withRole("accentSecondary", shiftHue(c.accentSecondary, -150f))
          .withRole("warning", shiftHue(c.warning, 150f, 0.9f))
        c = c.withRole("onAccent", suggestReadableSubstitute(c.onAccent, c.accentPrimary, 4.5f))
      }
      CounterpointMode.MONOCHROME_PROOF -> {
        fun gray(argb: Int): Int {
          val lum = (Color.red(argb) * 0.2126f + Color.green(argb) * 0.7152f + Color.blue(argb) * 0.0722f)
            .roundToInt().coerceIn(0, 255)
          return Color.argb(255, lum, lum, lum)
        }
        SemanticColorTokens.EDITABLE_ROLES.forEach { (role, _) ->
          if (role !in locked) c = c.withRole(role, gray(c.getByRole(role)))
        }
        c = c.withRole("textPrimary", suggestReadableSubstitute(c.textPrimary, c.panel, 6.0f))
        c = c.withRole("onAccent", suggestReadableSubstitute(c.onAccent, c.accentPrimary, 4.5f))
      }
    }

    return base.copy(
      id = UUID.randomUUID().toString(),
      name = "${base.name} · ${mode.label}",
      isProtectedBuiltIn = false,
      isBuiltInInaugural = false,
      version = 1,
      updatedAt = System.currentTimeMillis(),
      colors = c,
      backdropGradient = base.backdropGradient.copy(startArgb = c.background, endArgb = c.surround),
      panelGradient = base.panelGradient.copy(startArgb = c.panel, endArgb = c.panelElevated),
      collectionTags = base.collectionTags + "Counterpoint",
      provenanceNote = "Counterpoint (${mode.label}) from ${base.name}",
    )
  }

  /**
   * Selective snapshot restore: rolls back only the chosen wardrobe subsystem
   * while protecting Armed Elegance from in-place mutation.
   */
  fun restoreSnapshotSelective(
    target: Wardrobe,
    snapshot: Wardrobe,
    scope: SnapshotRestoreScope,
  ): Wardrobe {
    require(!target.isProtectedBuiltIn) { "Armed Elegance is protected. Duplicate it first." }
    return when (scope) {
      SnapshotRestoreScope.FULL -> snapshot.copy(
        id = target.id,
        name = target.name,
        isProtectedBuiltIn = false,
        version = target.version + 1,
        updatedAt = System.currentTimeMillis(),
      )
      SnapshotRestoreScope.COLORS -> target.copy(
        colors = snapshot.colors,
        backdropGradient = snapshot.backdropGradient,
        panelGradient = snapshot.panelGradient,
        version = target.version + 1,
        updatedAt = System.currentTimeMillis(),
        provenanceNote = "Restored colors from v${snapshot.version}",
      )
      SnapshotRestoreScope.TYPOGRAPHY -> target.copy(
        typography = snapshot.typography,
        uiTypeScale = snapshot.uiTypeScale,
        version = target.version + 1,
        updatedAt = System.currentTimeMillis(),
        provenanceNote = "Restored typography from v${snapshot.version}",
      )
      SnapshotRestoreScope.TEXTURES -> target.copy(
        textures = snapshot.textures,
        version = target.version + 1,
        updatedAt = System.currentTimeMillis(),
        provenanceNote = "Restored textures from v${snapshot.version}",
      )
      SnapshotRestoreScope.ENTRANCE -> target.copy(
        entrance = snapshot.entrance,
        version = target.version + 1,
        updatedAt = System.currentTimeMillis(),
        provenanceNote = "Restored entrance from v${snapshot.version}",
      )
      SnapshotRestoreScope.ATMOSPHERICS -> target.copy(
        atmospherics = snapshot.atmospherics,
        version = target.version + 1,
        updatedAt = System.currentTimeMillis(),
        provenanceNote = "Restored atmospherics from v${snapshot.version}",
      )
    }
  }

  /**
   * Computes live Technicians' Entrance diagnostic summary without modifying user data.
   */
  fun computeDiagnostics(
    state: VestiaryState,
    storedAssetCount: Int,
    fontExists: (String) -> Boolean,
  ): VestiaryDiagnostics {
    val active = state.displayedWardrobe
    val missingFonts = active.typography.values.count { spec ->
      !spec.fontSha256.isNullOrBlank() && !fontExists(spec.fontSha256)
    }
    val failingContrast = auditWardrobeContrast(active).count { !it.passesAA }
    return VestiaryDiagnostics(
      schemaVersion = state.schemaVersion,
      wardrobeCount = state.wardrobes.size,
      customWardrobeCount = state.wardrobes.count { !it.isBuiltInInaugural && !it.isProtectedBuiltIn },
      workspaceCount = state.workspaces.size,
      identityKitCount = state.identityKits.size,
      glyphCollectionCount = state.glyphCollections.size,
      snapshotCount = state.versionHistory.size,
      storedAssetCount = storedAssetCount,
      missingFontRoleCount = missingFonts,
      failingContrastCount = failingContrast,
      safeModeActive = state.safeModeActive,
      activeWardrobeName = active.name,
      activeWorkspaceName = state.activeWorkspace.name,
    )
  }
}
