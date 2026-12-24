package com.example.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

object ArmedElegancePalette {
  val Noir = Color(0xFF100D14)
  val NoirDeep = Color(0xFF140A2D)
  val Violet = Color(0xFF4C23E6)
  val Aubergine = Color(0xFF39234F)
  val Magenta = Color(0xFFC00065)
  val FelineRim = Color(0xFFF50075)
  val Poison = Color(0xFFD8DC95)
  val Platinum = Color(0xFFC5C2C8)
  val Brass = Color(0xFF97845B)
  val Ivory = Color(0xFFE7D7B5)
  val Stage = Color(0xFF211F21)
  val Panel = Color(0xFF29262B)
  val PanelElevated = Color(0xFF322E35)
  val Line = Color(0xFF514A52)
  val Active = Color(0xFFF34DAD)
  val CheckerLight = Color(0xFF2C292E)
  val CheckerDark = Color(0xFF1D1B1F)
  val Danger = Color(0xFFE85D75)
}

val ArmedEleganceColorScheme =
  darkColorScheme(
    primary = ArmedElegancePalette.Active,
    onPrimary = ArmedElegancePalette.Noir,
    primaryContainer = ArmedElegancePalette.Aubergine,
    onPrimaryContainer = ArmedElegancePalette.Ivory,
    secondary = ArmedElegancePalette.Brass,
    onSecondary = ArmedElegancePalette.Noir,
    secondaryContainer = ArmedElegancePalette.PanelElevated,
    onSecondaryContainer = ArmedElegancePalette.Platinum,
    tertiary = ArmedElegancePalette.Poison,
    onTertiary = ArmedElegancePalette.Noir,
    background = ArmedElegancePalette.Noir,
    onBackground = ArmedElegancePalette.Ivory,
    surface = ArmedElegancePalette.Panel,
    onSurface = ArmedElegancePalette.Ivory,
    surfaceVariant = ArmedElegancePalette.Stage,
    onSurfaceVariant = ArmedElegancePalette.Platinum,
    outline = ArmedElegancePalette.Line,
    outlineVariant = ArmedElegancePalette.Line,
    error = ArmedElegancePalette.Danger,
    onError = ArmedElegancePalette.Noir,
  )
