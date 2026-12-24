package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ExpansionCodec
import com.example.domain.model.LightArchitectMode
import com.example.domain.model.LightArchitectState
import com.example.domain.model.OrnamentKind
import com.example.domain.model.OrnamentSpec
import com.example.domain.model.SurfaceFinishKind
import com.example.domain.model.SurfaceSimulatorState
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

private enum class ExperimentalTab(val label: String) {
  LIGHT("LIGHTING"),
  ORNAMENT("ORNAMENT"),
  SURFACE("SURFACE"),
  REALITIES("REALITIES"),
}

@Composable
fun ExperimentalLabScreen(
  activeDocument: CompositionDocument?,
  onUpdateLight: (LightArchitectState) -> Unit,
  onUpdateOrnament: (OrnamentSpec) -> Unit,
  onUpdateSurface: (SurfaceSimulatorState) -> Unit,
  onCreateRealityBranch: (String) -> Unit,
  onSwitchRealityBranch: (String) -> Unit,
  onOpenSpecimenChamber: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }
  var tab by remember { mutableStateOf(ExperimentalTab.LIGHT) }
  var branchName by remember { mutableStateOf("") }

  val docMeta = remember(activeDocument) {
    activeDocument?.let(ExpansionCodec::readDocMeta)
  }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ArmedGlyphButton(glyph = ArmedGlyph.BACK, contentDescription = stringResource(R.string.a11y_back), onClick = onBack)
        Text(
          text = "EXPERIMENTAL LAB",
          fontFamily = BodoniModaFamily,
          fontSize = 19.sp,
          letterSpacing = 2.sp,
          color = ArmedElegancePalette.Ivory,
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
        )
        ArmedGlyphButton(
          glyph = ArmedGlyph.GRID,
          contentDescription = "Open Specimen Chamber",
          onClick = onOpenSpecimenChamber,
          testTag = "exp_open_specimen_button",
        )
        ContextualManualButton("experimental")
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ExperimentalTab.entries.forEach { t ->
          val active = t == tab
          Surface(
            color = if (active) ArmedElegancePalette.Active.copy(alpha = 0.22f) else ArmedElegancePalette.Panel,
            border = BorderStroke(1.dp, if (active) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
            shape = RoundedCornerShape(3.dp),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .clickable { tab = t }
              .testTag("exp_tab_${t.name.lowercase()}"),
          ) {
            Text(
              text = t.label,
              fontFamily = DmMonoFamily,
              fontSize = 11.sp,
              color = if (active) ArmedElegancePalette.Ivory else ArmedElegancePalette.Platinum,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            )
          }
        }
      }

      if (activeDocument == null || docMeta == null) {
        Column(
          modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = "Open a composition in Workstation to sculpt lighting, ornaments, surface finishes, or parallel realities.",
            fontFamily = DmSansFamily,
            fontSize = 14.sp,
            color = ArmedElegancePalette.Platinum,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.size(16.dp))
          ArmedActionButton(label = "OPEN SPECIMEN CHAMBER", onClick = onOpenSpecimenChamber, testTag = "exp_specimen_cta")
        }
      } else {
        Column(
          modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          when (tab) {
            ExperimentalTab.LIGHT -> {
              val st = docMeta.lightArchitect
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("LIGHT ARCHITECT", modifier = Modifier.weight(1f))
                Switch(checked = st.enabled, onCheckedChange = { onUpdateLight(st.copy(enabled = it)) })
              }
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                LightArchitectMode.entries.forEach { m ->
                  val sel = st.mode == m
                  Surface(
                    color = if (sel) ArmedElegancePalette.Active.copy(alpha = 0.25f) else ArmedElegancePalette.Panel,
                    border = BorderStroke(1.dp, if (sel) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { onUpdateLight(st.copy(enabled = true, mode = m)) },
                  ) {
                    Text(m.label, fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
                  }
                }
              }
              ParameterSliderRow("Intensity", st.intensity, 0f..1f, "${(st.intensity * 100).roundToInt()}%", { onUpdateLight(st.copy(enabled = true, intensity = it)) })
              ParameterSliderRow("Light X", st.lightX, 0f..1f, "${(st.lightX * 100).roundToInt()}%", { onUpdateLight(st.copy(enabled = true, lightX = it)) })
              ParameterSliderRow("Light Y", st.lightY, 0f..1f, "${(st.lightY * 100).roundToInt()}%", { onUpdateLight(st.copy(enabled = true, lightY = it)) })
              ParameterSliderRow("Angle", st.angleDeg, -180f..180f, "${st.angleDeg.roundToInt()}°", { onUpdateLight(st.copy(enabled = true, angleDeg = it)) })
              ParameterSliderRow("Radius", st.radius, 0.15f..1.8f, "${(st.radius * 100).roundToInt()}%", { onUpdateLight(st.copy(enabled = true, radius = it)) })
              ParameterSliderRow("Warmth", st.warmth, -1f..1f, "${(st.warmth * 100).roundToInt()}", { onUpdateLight(st.copy(enabled = true, warmth = it)) })
              ParameterSliderRow("Ambient", st.ambientStrength, 0f..1f, "${(st.ambientStrength * 100).roundToInt()}%", { onUpdateLight(st.copy(enabled = true, ambientStrength = it)) })
              ParameterSliderRow("Shadow Falloff", st.shadowOpacity, 0f..1f, "${(st.shadowOpacity * 100).roundToInt()}%", { onUpdateLight(st.copy(enabled = true, shadowOpacity = it)) })
            }

            ExperimentalTab.ORNAMENT -> {
              val st = docMeta.ornament
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("ORNAMENTATION ENGINE", modifier = Modifier.weight(1f))
                Switch(checked = st.enabled, onCheckedChange = { onUpdateOrnament(st.copy(enabled = it)) })
              }
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                OrnamentKind.entries.forEach { k ->
                  val sel = st.kind == k
                  Surface(
                    color = if (sel) ArmedElegancePalette.Active.copy(alpha = 0.25f) else ArmedElegancePalette.Panel,
                    border = BorderStroke(1.dp, if (sel) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { onUpdateOrnament(st.copy(enabled = true, kind = k)) },
                  ) {
                    Text(k.label, fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
                  }
                }
              }
              val swatches = listOf(0xFF97845B.toInt(), 0xFFE7D7B5.toInt(), 0xFFC00065.toInt(), 0xFF4C23E6.toInt(), 0xFFD8DC95.toInt(), 0xFFC5C2C8.toInt())
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                swatches.forEach { c ->
                  Surface(
                    color = Color(c),
                    border = BorderStroke(if (st.colorArgb == c) 2.dp else 1.dp, if (st.colorArgb == c) ArmedElegancePalette.Ivory else ArmedElegancePalette.Line),
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier.size(48.dp).clickable { onUpdateOrnament(st.copy(enabled = true, colorArgb = c)) },
                  ) {}
                }
              }
              ParameterSliderRow("Scale", st.scale, 0.35f..1.0f, "${(st.scale * 100).roundToInt()}%", { onUpdateOrnament(st.copy(enabled = true, scale = it)) })
              ParameterSliderRow("Stroke", st.strokeWidthPx, 1f..24f, "${st.strokeWidthPx.roundToInt()}px", { onUpdateOrnament(st.copy(enabled = true, strokeWidthPx = it)) })
              ParameterSliderRow("Density", st.density.toFloat(), 3f..20f, "${st.density}", { onUpdateOrnament(st.copy(enabled = true, density = it.roundToInt())) })
              ParameterSliderRow("Opacity", st.opacity, 0.1f..1f, "${(st.opacity * 100).roundToInt()}%", { onUpdateOrnament(st.copy(enabled = true, opacity = it)) })
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Symmetry", fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.weight(1f))
                Switch(checked = st.symmetry, onCheckedChange = { onUpdateOrnament(st.copy(enabled = true, symmetry = it)) })
              }
            }

            ExperimentalTab.SURFACE -> {
              val st = docMeta.surface
              Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("SURFACE SIMULATOR", modifier = Modifier.weight(1f))
                Switch(checked = st.enabled, onCheckedChange = { onUpdateSurface(st.copy(enabled = it)) })
              }
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SurfaceFinishKind.entries.forEach { f ->
                  val sel = st.finish == f
                  Surface(
                    color = if (sel) ArmedElegancePalette.Active.copy(alpha = 0.25f) else ArmedElegancePalette.Panel,
                    border = BorderStroke(1.dp, if (sel) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { onUpdateSurface(st.copy(enabled = f != SurfaceFinishKind.NONE, finish = f)) },
                  ) {
                    Text(f.label, fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
                  }
                }
              }
              ParameterSliderRow("Depth", st.depth, 0f..1f, "${(st.depth * 100).roundToInt()}%", { onUpdateSurface(st.copy(enabled = true, depth = it)) })
              ParameterSliderRow("Highlight", st.highlightStrength, 0f..1f, "${(st.highlightStrength * 100).roundToInt()}%", { onUpdateSurface(st.copy(enabled = true, highlightStrength = it)) })
              ParameterSliderRow("Angle", st.angleDeg, 0f..360f, "${st.angleDeg.roundToInt()}°", { onUpdateSurface(st.copy(enabled = true, angleDeg = it)) })
              ParameterSliderRow("Roughness", st.roughness, 0f..1f, "${(st.roughness * 100).roundToInt()}%", { onUpdateSurface(st.copy(enabled = true, roughness = it)) })
              ParameterSliderRow("Hue Shift", st.hueShiftDeg, -180f..180f, "${st.hueShiftDeg.roundToInt()}°", { onUpdateSurface(st.copy(enabled = true, hueShiftDeg = it)) })
            }

            ExperimentalTab.REALITIES -> {
              SectionLabel("PARALLEL REALITIES")
              Text(
                text = "Fork the live composition into named non-destructive realities and switch between alternate creative directions anytime.",
                fontFamily = DmSansFamily,
                fontSize = 12.sp,
                color = ArmedElegancePalette.Platinum,
              )
              OutlinedTextField(
                value = branchName,
                onValueChange = { branchName = it },
                label = { Text("Reality branch name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("exp_branch_name_input"),
              )
              ArmedActionButton(
                label = "FORK CURRENT REALITY",
                onClick = {
                  onCreateRealityBranch(branchName.trim().ifBlank { "Reality ${docMeta.realityBranches.size + 1}" })
                  branchName = ""
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "exp_fork_reality_button",
              )
              if (docMeta.realityBranches.isEmpty()) {
                Text("No alternate realities forked yet.", fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Platinum)
              } else {
                docMeta.realityBranches.forEach { br ->
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
                      .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
                      .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(br.name, fontFamily = DmSansFamily, fontSize = 14.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.weight(1f))
                    ArmedActionButton(label = "ACTIVATE", onClick = { onSwitchRealityBranch(br.id) })
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
