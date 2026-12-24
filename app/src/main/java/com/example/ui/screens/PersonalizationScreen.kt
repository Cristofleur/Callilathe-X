package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AccentThemeChoice
import com.example.domain.model.DefaultExportFormat
import com.example.domain.model.PersonalizationPreferences
import com.example.domain.model.UiDensityMode
import com.example.ui.components.ContextualManualButton
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.VelvetAtmosphereBackdrop
import kotlin.math.roundToInt

@Composable
fun PersonalizationScreen(
  preferences: PersonalizationPreferences,
  onUpdatePreferences: ((PersonalizationPreferences) -> PersonalizationPreferences) -> Unit,
  onBack: () -> Unit,
  onOpenVestiary: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  val accentColor = Color(preferences.accent.primaryArgb)

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ArmedGlyphButton(
          glyph = ArmedGlyph.BACK,
          contentDescription = stringResource(R.string.a11y_back),
          onClick = onBack,
          testTag = "personalization_back_button",
        )
        Text(
          text = stringResource(R.string.personalization_title),
          fontFamily = BodoniModaFamily,
          fontSize = 22.sp,
          letterSpacing = 2.6.sp,
          color = ArmedElegancePalette.Ivory,
          textAlign = TextAlign.Center,
          modifier = Modifier.weight(1f),
        )
        ContextualManualButton("personalization")
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 20.dp))

      Column(
        modifier =
          Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Live Armed Elegance Style Preview Card
        Surface(
          shape = RoundedCornerShape(3.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.5.dp, accentColor),
          modifier = Modifier.fillMaxWidth().testTag("personalization_live_preview"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Box(modifier = Modifier.size(16.dp).background(accentColor, RoundedCornerShape(2.dp)))
              Text(
                text = "ARMED ELEGANCE LIVE PREVIEW",
                fontFamily = DmMonoFamily,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
                color = accentColor,
              )
            }
            Text(
              text = "Callilathe X · ${preferences.density.label} · Scale ${(preferences.uiTypeScale * 100f).roundToInt()}%",
              fontFamily = DmSansFamily,
              fontSize = 14.sp,
              color = ArmedElegancePalette.Ivory,
            )
            Text(
              text = "High Contrast: ${if (preferences.highContrast) "ON" else "OFF"} · Velvet Texture: ${(preferences.textureIntensity * 100f).roundToInt()}% · Export: ${preferences.preferredExportFormat.label}",
              fontFamily = DmMonoFamily,
              fontSize = 10.sp,
              color = ArmedElegancePalette.Platinum,
            )
          }
        }

        ArmedActionButton(
          label = "OPEN THE VESTIARY · WARDROBES & IDENTITY",
          accent = true,
          onClick = onOpenVestiary,
          modifier = Modifier.fillMaxWidth(),
          testTag = "open_vestiary_from_personalization",
        )

        // Accent Ink Choice
        SectionLabel("ACCENT INK SELECTION")
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          AccentThemeChoice.entries.forEach { choice ->
            ArmedActionButton(
              label = choice.label.uppercase(),
              selected = preferences.accent == choice,
              accent = preferences.accent == choice,
              onClick = { onUpdatePreferences { it.copy(accent = choice) } },
              testTag = "accent_${choice.name.lowercase()}",
            )
          }
        }

        // UI Density
        SectionLabel("WORKSTATION DENSITY")
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          UiDensityMode.entries.forEach { mode ->
            ArmedActionButton(
              label = mode.label.uppercase(),
              selected = preferences.density == mode,
              onClick = { onUpdatePreferences { it.copy(density = mode) } },
              testTag = "density_${mode.name.lowercase()}",
            )
          }
        }

        // Sliders
        ParameterSliderRow(
          label = "VELVET TEXTURE INTENSITY",
          value = preferences.textureIntensity * 100f,
          range = 0f..100f,
          valueText = "${(preferences.textureIntensity * 100f).roundToInt()}%",
          onValueChange = { pct ->
            onUpdatePreferences { it.copy(textureIntensity = (pct / 100f).coerceIn(0f, 1f)) }
          },
        )
        ParameterSliderRow(
          label = "UI TYPOGRAPHY SCALE",
          value = preferences.uiTypeScale * 100f,
          range = 85f..130f,
          valueText = "${(preferences.uiTypeScale * 100f).roundToInt()}%",
          onValueChange = { pct ->
            onUpdatePreferences { it.copy(uiTypeScale = (pct / 100f).coerceIn(0.85f, 1.3f)) }
          },
        )

        // Switches
        PreferenceToggleRow(
          title = "High-Contrast Structural Hairlines",
          subtitle = "Boosts 1.dp divider & frame contrast for daylight readability",
          checked = preferences.highContrast,
          onCheckedChange = { v -> onUpdatePreferences { it.copy(highContrast = v) } },
        )
        PreferenceToggleRow(
          title = "Reduced Motion",
          subtitle = "Minimizes viewport & transition animations",
          checked = preferences.reducedMotion,
          onCheckedChange = { v -> onUpdatePreferences { it.copy(reducedMotion = v) } },
        )
        PreferenceToggleRow(
          title = "Default Hand Mode on Workstation Open",
          subtitle = "Opens compositions ready for viewport pan & zoom",
          checked = preferences.defaultHandMode,
          onCheckedChange = { v -> onUpdatePreferences { it.copy(defaultHandMode = v) } },
        )
        PreferenceToggleRow(
          title = "Show Optional Rail Glyph Labels",
          subtitle = "Display concise captions beneath Workstation tool glyphs",
          checked = preferences.showOptionalGlyphLabels,
          onCheckedChange = { v -> onUpdatePreferences { it.copy(showOptionalGlyphLabels = v) } },
        )
        PreferenceToggleRow(
          title = "Transparent New Canvas Default",
          subtitle = "Genesis starts in Transparent Alpha mode unless toggled Solid",
          checked = preferences.transparentNewCanvasDefault,
          onCheckedChange = { v -> onUpdatePreferences { it.copy(transparentNewCanvasDefault = v) } },
        )

        // Default Export Format
        SectionLabel("PREFERRED EXPORT FORMAT")
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          DefaultExportFormat.entries.forEach { fmt ->
            ArmedActionButton(
              label = fmt.label,
              selected = preferences.preferredExportFormat == fmt,
              onClick = { onUpdatePreferences { it.copy(preferredExportFormat = fmt) } },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PreferenceToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
        .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory)
      Text(subtitle, fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(checkedThumbColor = ArmedElegancePalette.Ivory, checkedTrackColor = MaterialTheme.colorScheme.primary),
    )
  }
}
