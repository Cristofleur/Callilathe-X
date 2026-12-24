package com.example.ui.theme

import android.graphics.Bitmap
import android.graphics.Typeface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ChamberKey
import com.example.domain.model.ChamberOverride
import com.example.domain.model.PersonalizationPreferences
import com.example.domain.model.TypographyRole
import com.example.domain.model.TypographyRoleSpec
import com.example.domain.model.UiDensityMode
import com.example.domain.model.VestiaryState
import com.example.domain.model.Wardrobe
import com.example.domain.model.WorkspaceProfile
import com.example.domain.vestiary.VestiaryEngine

val ArmedEleganceShapes =
  Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(3.dp),
    medium = RoundedCornerShape(3.dp),
    large = RoundedCornerShape(3.dp),
    extraLarge = RoundedCornerShape(3.dp),
  )

data class VestiaryRoleStyles(
  val styles: Map<TypographyRole, TextStyle>,
  val uppercaseFlags: Map<TypographyRole, Boolean>,
) {
  fun style(role: TypographyRole): TextStyle = styles[role] ?: TextStyle.Default
  fun family(role: TypographyRole): FontFamily = styles[role]?.fontFamily ?: DmSansFamily
  fun format(role: TypographyRole, text: String): String =
    if (uppercaseFlags[role] == true) text.uppercase() else text
}

private fun defaultRoleStyles(): VestiaryRoleStyles = VestiaryRoleStyles(
  styles = TypographyRole.entries.associateWith { role ->
    TextStyle(
      fontFamily = when (role.defaultFamily) {
        "bodoni_moda" -> BodoniModaFamily
        "dm_mono" -> DmMonoFamily
        else -> DmSansFamily
      },
      fontSize = role.defaultSizeSp.sp,
      letterSpacing = role.defaultTrackingSp.sp,
    )
  },
  uppercaseFlags = emptyMap(),
)

val LocalPersonalization = staticCompositionLocalOf { PersonalizationPreferences() }
val LocalVestiaryState = staticCompositionLocalOf { VestiaryEngine.createDefaultState() }
val LocalActiveWardrobe = staticCompositionLocalOf { VestiaryEngine.armedElegance() }
val LocalActiveWorkspace = staticCompositionLocalOf { VestiaryEngine.defaultWorkspaces().first() }
val LocalNeutralLightActive = staticCompositionLocalOf { false }
val LocalVestiaryAssetBitmap = staticCompositionLocalOf<(String?) -> Bitmap?> { { null } }
val LocalVestiaryTypeface = staticCompositionLocalOf<(String?) -> Typeface?> { { null } }
val LocalVestiaryTypography = staticCompositionLocalOf { defaultRoleStyles() }
val LocalActiveChamberKey = staticCompositionLocalOf<ChamberKey?> { null }
val LocalActiveChamberOverride = staticCompositionLocalOf<ChamberOverride?> { null }
val LocalOpenFieldManual = staticCompositionLocalOf<(String?) -> Unit> { {} }

fun resolveVestiaryFontFamily(
  spec: TypographyRoleSpec?,
  defaultFamily: FontFamily,
  typefaceResolver: (String?) -> Typeface?,
): FontFamily {
  if (spec == null) return defaultFamily
  if (!spec.fontSha256.isNullOrBlank()) {
    val tf = typefaceResolver(spec.fontSha256)
    if (tf != null) return FontFamily(tf)
  }
  return when (spec.bundledFamily) {
    "bodoni_moda" -> BodoniModaFamily
    "dm_sans" -> DmSansFamily
    "dm_mono" -> DmMonoFamily
    "serif" -> FontFamily.Serif
    "sans" -> FontFamily.SansSerif
    "monospace" -> FontFamily.Monospace
    else -> defaultFamily
  }
}

private fun weightFromFloat(w: Float): FontWeight = when {
  w < 250f -> FontWeight.ExtraLight
  w < 350f -> FontWeight.Light
  w < 450f -> FontWeight.Normal
  w < 550f -> FontWeight.Medium
  w < 650f -> FontWeight.SemiBold
  w < 750f -> FontWeight.Bold
  else -> FontWeight.ExtraBold
}

@Composable
fun CallilatheXTheme(
  darkTheme: Boolean = true,
  personalization: PersonalizationPreferences = PersonalizationPreferences(),
  vestiaryState: VestiaryState = VestiaryEngine.createDefaultState(),
  assetBitmapResolver: (String?) -> Bitmap? = { null },
  typefaceResolver: (String?) -> Typeface? = { null },
  content: @Composable () -> Unit,
) {
  val neutralActive = vestiaryState.neutralLight.isActive
  val rawWardrobe: Wardrobe = vestiaryState.displayedWardrobe
  val effectiveWardrobe: Wardrobe = if (neutralActive) VestiaryEngine.neutralLightWardrobe(rawWardrobe) else rawWardrobe
  val c = effectiveWardrobe.colors

  val highContrast = effectiveWardrobe.highContrast || personalization.highContrast
  val borderColor = if (highContrast) Color(c.textSecondary) else Color(c.line)
  val panelColor = Color(c.panel)

  val customScheme =
    darkColorScheme(
      primary = Color(c.accentPrimary),
      onPrimary = Color(c.onAccent),
      primaryContainer = Color(c.aubergine),
      onPrimaryContainer = Color(c.textPrimary),
      secondary = Color(c.accentSecondary),
      onSecondary = Color(c.onAccent),
      secondaryContainer = Color(c.panelElevated),
      onSecondaryContainer = Color(c.textSecondary),
      tertiary = Color(c.warning),
      onTertiary = Color(c.onAccent),
      background = Color(c.background),
      onBackground = Color(c.textPrimary),
      surface = panelColor,
      onSurface = Color(c.textPrimary),
      surfaceVariant = Color(c.stage),
      onSurfaceVariant = Color(c.textSecondary),
      outline = borderColor,
      outlineVariant = borderColor,
      error = Color(c.danger),
      onError = Color(c.onAccent),
    )

  fun styleFor(role: TypographyRole, defaultFam: FontFamily): TextStyle {
    val spec = effectiveWardrobe.typography[role]
    val fam = resolveVestiaryFontFamily(spec, defaultFam, typefaceResolver)
    val sz = (spec?.fontSizeSp ?: role.defaultSizeSp).coerceIn(8f, 64f)
    val lh = sz * (spec?.lineHeightMultiplier ?: 1.25f).coerceIn(0.9f, 2.2f)
    val ls = (spec?.letterSpacingSp ?: role.defaultTrackingSp).coerceIn(-1f, 8f)
    val fw = weightFromFloat(spec?.weight ?: 400f)
    val fs = if (spec?.italic == true) FontStyle.Italic else FontStyle.Normal
    return TextStyle(
      fontFamily = fam,
      fontWeight = fw,
      fontStyle = fs,
      fontSize = sz.sp,
      lineHeight = lh.sp,
      letterSpacing = ls.sp,
    )
  }

  val customTypography =
    Typography(
      displayLarge = styleFor(TypographyRole.WORDMARK, BodoniModaFamily),
      headlineMedium = styleFor(TypographyRole.CHAMBER_TITLE, BodoniModaFamily),
      titleMedium = styleFor(TypographyRole.HEADING, DmSansFamily),
      bodyMedium = styleFor(TypographyRole.BODY, DmSansFamily),
      bodySmall = styleFor(TypographyRole.ANNOTATION, DmMonoFamily),
      labelLarge = styleFor(TypographyRole.BUTTON, DmSansFamily),
      labelMedium = styleFor(TypographyRole.NAVIGATION, DmMonoFamily),
      labelSmall = styleFor(TypographyRole.NUMERICAL, DmMonoFamily),
    )

  val roleStyles = VestiaryRoleStyles(
    styles = TypographyRole.entries.associateWith { role ->
      val fallback = when (role.defaultFamily) {
        "bodoni_moda" -> BodoniModaFamily
        "dm_mono" -> DmMonoFamily
        else -> DmSansFamily
      }
      styleFor(role, fallback)
    },
    uppercaseFlags = TypographyRole.entries.associateWith { role ->
      effectiveWardrobe.typography[role]?.uppercase == true
    },
  )

  val combinedTypeScale = (personalization.uiTypeScale * effectiveWardrobe.uiTypeScale).coerceIn(0.85f, 1.35f)
  val baseDensity = LocalDensity.current
  val scaledDensity =
    Density(
      density = baseDensity.density,
      fontScale = baseDensity.fontScale * combinedTypeScale,
    )

  val mergedPrefs = personalization.copy(
    density = vestiaryState.activeWorkspace.density,
    reducedMotion = effectiveWardrobe.atmospherics.reducedMotion || personalization.reducedMotion,
    showOptionalGlyphLabels = vestiaryState.activeWorkspace.showGlyphLabels,
    defaultHandMode = vestiaryState.activeWorkspace.defaultHandMode,
    highContrast = highContrast,
  )

  CompositionLocalProvider(
    LocalPersonalization provides mergedPrefs,
    LocalVestiaryState provides vestiaryState,
    LocalActiveWardrobe provides effectiveWardrobe,
    LocalActiveWorkspace provides vestiaryState.activeWorkspace,
    LocalNeutralLightActive provides neutralActive,
    LocalVestiaryAssetBitmap provides assetBitmapResolver,
    LocalVestiaryTypeface provides typefaceResolver,
    LocalVestiaryTypography provides roleStyles,
    LocalDensity provides scaledDensity,
  ) {
    MaterialTheme(
      colorScheme = customScheme,
      typography = customTypography,
      shapes = ArmedEleganceShapes,
      content = content,
    )
  }
}

/**
 * Applies live per-chamber overrides (title, accent, panel, background, title font,
 * emblem crest, and compact/spacious density) inside the actual chamber screen.
 * Respects Neutral Light proofing and never touches artwork pixels.
 */
@Composable
fun ChamberIdentityProvider(
  chamberKey: ChamberKey,
  content: @Composable () -> Unit,
) {
  val neutral = LocalNeutralLightActive.current
  val baseWardrobe = LocalActiveWardrobe.current
  val basePrefs = LocalPersonalization.current
  val baseRoleStyles = LocalVestiaryTypography.current
  val typefaceResolver = LocalVestiaryTypeface.current
  val override = baseWardrobe.chamberOverrides[chamberKey]

  if (override == null || neutral) {
    CompositionLocalProvider(
      LocalActiveChamberKey provides chamberKey,
      LocalActiveChamberOverride provides override,
      content = content,
    )
    return
  }

  val overriddenColors = baseWardrobe.colors.copy(
    accentPrimary = override.accentOverrideArgb ?: baseWardrobe.colors.accentPrimary,
    active = override.accentOverrideArgb ?: baseWardrobe.colors.active,
    panel = override.panelOverrideArgb ?: baseWardrobe.colors.panel,
    panelElevated = override.panelOverrideArgb ?: baseWardrobe.colors.panelElevated,
    background = override.backgroundOverrideArgb ?: baseWardrobe.colors.background,
  )

  val overriddenTitleSpec = if (!override.titleFontSha256.isNullOrBlank()) {
    val cur = baseWardrobe.typography[TypographyRole.CHAMBER_TITLE]
      ?: TypographyRoleSpec(bundledFamily = TypographyRole.CHAMBER_TITLE.defaultFamily, fontSizeSp = TypographyRole.CHAMBER_TITLE.defaultSizeSp)
    cur.copy(fontSha256 = override.titleFontSha256)
  } else {
    baseWardrobe.typography[TypographyRole.CHAMBER_TITLE]
  }

  val overriddenTypographyMap = if (overriddenTitleSpec != null) {
    baseWardrobe.typography + (TypographyRole.CHAMBER_TITLE to overriddenTitleSpec)
  } else {
    baseWardrobe.typography
  }

  val overriddenWardrobe = baseWardrobe.copy(
    colors = overriddenColors,
    typography = overriddenTypographyMap,
  )

  val overriddenRoleStyles = if (!override.titleFontSha256.isNullOrBlank()) {
    val fam = resolveVestiaryFontFamily(overriddenTitleSpec, BodoniModaFamily, typefaceResolver)
    val prev = baseRoleStyles.style(TypographyRole.CHAMBER_TITLE)
    baseRoleStyles.copy(styles = baseRoleStyles.styles + (TypographyRole.CHAMBER_TITLE to prev.copy(fontFamily = fam)))
  } else {
    baseRoleStyles
  }

  val overriddenPrefs = when (override.compactOverride) {
    true -> basePrefs.copy(density = UiDensityMode.COMPACT)
    false -> basePrefs.copy(density = UiDensityMode.SPACIOUS)
    null -> basePrefs
  }

  val scheme = MaterialTheme.colorScheme.copy(
    primary = Color(overriddenColors.accentPrimary),
    background = Color(overriddenColors.background),
    surface = Color(overriddenColors.panel),
  )

  CompositionLocalProvider(
    LocalActiveChamberKey provides chamberKey,
    LocalActiveChamberOverride provides override,
    LocalActiveWardrobe provides overriddenWardrobe,
    LocalVestiaryTypography provides overriddenRoleStyles,
    LocalPersonalization provides overriddenPrefs,
  ) {
    MaterialTheme(
      colorScheme = scheme,
      typography = MaterialTheme.typography.copy(headlineMedium = overriddenRoleStyles.style(TypographyRole.CHAMBER_TITLE)),
      shapes = MaterialTheme.shapes,
      content = content,
    )
  }
}
