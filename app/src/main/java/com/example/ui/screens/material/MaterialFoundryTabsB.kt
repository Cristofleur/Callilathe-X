package com.example.ui.screens.material

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.LayerBlendMode
import com.example.domain.model.MaterialRecipe
import com.example.domain.model.MaterialSpaceMode
import com.example.domain.model.SharedLightRig
import com.example.domain.model.TypographyRole
import com.example.domain.model.WearBrushMode
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import kotlin.math.roundToInt

@Composable
fun MaterialWearTabContent(
  recipe: MaterialRecipe,
  brushMode: WearBrushMode,
  brushRadius: Float,
  brushStrength: Float,
  onSelectBrushMode: (WearBrushMode) -> Unit,
  onBrushRadiusChange: (Float) -> Unit,
  onBrushStrengthChange: (Float) -> Unit,
  onUndoWearStroke: () -> Unit,
  onClearWearStrokes: () -> Unit,
  onExportWearMaskUri: (Uri) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val wearExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
    if (uri != null) onExportWearMaskUri(uri)
  }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionLabel("LOCALIZED WEAR, POLISH & CHIPPING")
    Text(
      "Drag directly across the swatch preview above to ${brushMode.label.lowercase()} a localized path (${recipe.wearStrokes.size} strokes).",
      style = type.style(TypographyRole.BODY),
      color = Color(wc.textSecondary),
      fontSize = 11.sp,
    )
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      WearBrushMode.entries.forEach { m ->
        ArmedActionButton(m.label.uppercase(), selected = brushMode == m, onClick = { onSelectBrushMode(m) })
      }
    }
    ParameterSliderRow("BRUSH SIZE", brushRadius * 100f, 3f..25f, "${(brushRadius * 100f).roundToInt()}%", { onBrushRadiusChange(it / 100f) })
    ParameterSliderRow("STRENGTH", brushStrength * 100f, 15f..100f, "${(brushStrength * 100f).roundToInt()}%", { onBrushStrengthChange(it / 100f) })
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("UNDO STROKE", enabled = recipe.wearStrokes.isNotEmpty(), onClick = onUndoWearStroke)
      ArmedActionButton("CLEAR WEAR", enabled = recipe.wearStrokes.isNotEmpty(), onClick = onClearWearStrokes)
      ArmedActionButton("EXPORT WEAR MASK", accent = true, onClick = {
        val safe = recipe.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "material" }
        wearExportLauncher.launch("${safe}_wear_mask.png")
      }, modifier = Modifier.testTag("mat_export_wear_mask_button"))
    }
  }
}

@Composable
fun MaterialLightTabContent(
  light: SharedLightRig,
  onUpdateLight: ((SharedLightRig) -> SharedLightRig) -> Unit,
  onApplyLightToActiveDoc: () -> Unit,
  hasActiveDocument: Boolean,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionLabel("ONE SHARED LIGHTING INSTRUMENT")
    Surface(
      shape = RoundedCornerShape(3.dp),
      color = Color(wc.panel),
      border = BorderStroke(1.dp, Color(wc.line)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        SharedLightRig.HONEST_RELIEF_DISCLOSURE,
        style = type.style(TypographyRole.ANNOTATION),
        color = Color(wc.textSecondary),
        fontSize = 10.sp,
        modifier = Modifier.padding(8.dp),
      )
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton(if (light.enabled) "LIGHT: ON" else "LIGHT: OFF", selected = light.enabled, onClick = {
        onUpdateLight { it.copy(enabled = !it.enabled) }
      })
      ArmedActionButton(if (light.lockedForExport) "ANGLE LOCKED" else "LOCK ANGLE", selected = light.lockedForExport, accent = light.lockedForExport, onClick = {
        onUpdateLight { it.copy(lockedForExport = !it.lockedForExport) }
      })
      ArmedActionButton("SYNC TO DOC", enabled = hasActiveDocument, accent = true, onClick = onApplyLightToActiveDoc)
    }

    ParameterSliderRow("AZIMUTH (SWEEP)", light.azimuthDeg, 0f..360f, "${light.azimuthDeg.roundToInt()}°", { v ->
      if (!light.lockedForExport) onUpdateLight { it.copy(azimuthDeg = v) }
    })
    ParameterSliderRow("ELEVATION", light.elevationDeg, 8f..85f, "${light.elevationDeg.roundToInt()}°", { v ->
      if (!light.lockedForExport) onUpdateLight { it.copy(elevationDeg = v) }
    })
    ParameterSliderRow("INTENSITY", light.intensity * 100f, 0f..140f, "${(light.intensity * 100f).roundToInt()}%", { v ->
      onUpdateLight { it.copy(intensity = v / 100f) }
    })
    ParameterSliderRow("WARMTH", light.warmth * 100f, -100f..100f, "${(light.warmth * 100f).roundToInt()}", { v ->
      onUpdateLight { it.copy(warmth = v / 100f) }
    })
    ParameterSliderRow("AMBIENT", light.ambient * 100f, 5f..100f, "${(light.ambient * 100f).roundToInt()}%", { v ->
      onUpdateLight { it.copy(ambient = v / 100f) }
    })
    ParameterSliderRow("CAST SHADOW", light.castShadowStrength * 100f, 0f..100f, "${(light.castShadowStrength * 100f).roundToInt()}%", { v ->
      onUpdateLight { it.copy(castShadowStrength = v / 100f) }
    })

    SectionLabel("LINKED CHANNELS")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("FOIL", selected = light.linkFoil, onClick = { onUpdateLight { it.copy(linkFoil = !it.linkFoil) } })
      ArmedActionButton("FIBERS / NAP", selected = light.linkFibers, onClick = { onUpdateLight { it.copy(linkFibers = !it.linkFibers) } })
      ArmedActionButton("EMBOSS", selected = light.linkEmboss, onClick = { onUpdateLight { it.copy(linkEmboss = !it.linkEmboss) } })
      ArmedActionButton("SHADOW", selected = light.linkCastShadow, onClick = { onUpdateLight { it.copy(linkCastShadow = !it.linkCastShadow) } })
    }
  }
}

@Composable
fun MaterialApplyTabContent(
  hasActiveDocument: Boolean,
  hasSelectedTextLayer: Boolean,
  hasSelectedShapeLayer: Boolean,
  proofWord: String,
  onProofWordChange: (String) -> Unit,
  onSaveToVault: () -> Unit,
  onInsertLayer: (blend: LayerBlendMode, opacity: Float, seamlessTile: Boolean) -> Unit,
  onApplyToSelectedLayer: (
    blend: LayerBlendMode,
    opacity: Float,
    scale: Float,
    continuousAcrossWord: Boolean,
    spaceMode: MaterialSpaceMode,
    embossEdge: Float,
  ) -> Unit,
) {
  var blendMode by remember { mutableStateOf(LayerBlendMode.NORMAL) }
  var opacity by remember { mutableFloatStateOf(1f) }
  var fillScale by remember { mutableFloatStateOf(1f) }
  var continuousWord by remember { mutableStateOf(true) }
  var spaceMode by remember { mutableStateOf(MaterialSpaceMode.FOLLOW_OBJECT) }
  var embossEdge by remember { mutableFloatStateOf(0.25f) }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionLabel("LIVE PROOF & TYPE FILL")
    OutlinedTextField(
      value = proofWord,
      onValueChange = onProofWordChange,
      label = { Text("Proof / Reflow word") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth().testTag("mat_proof_word_input"),
    )

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("CONTINUOUS WORD", selected = continuousWord, onClick = { continuousWord = true })
      ArmedActionButton("PER-GLYPH GRAIN", selected = !continuousWord, onClick = { continuousWord = false })
    }
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("FOLLOW OBJECT", selected = spaceMode == MaterialSpaceMode.FOLLOW_OBJECT, onClick = { spaceMode = MaterialSpaceMode.FOLLOW_OBJECT })
      ArmedActionButton("WORLD LOCKED", selected = spaceMode == MaterialSpaceMode.WORLD_LOCKED, onClick = { spaceMode = MaterialSpaceMode.WORLD_LOCKED })
    }

    ParameterSliderRow("FILL SCALE", fillScale, 0.25f..4f, "${"%.2f".format(fillScale)}×", { fillScale = it })
    ParameterSliderRow("EMBOSS EDGE", embossEdge * 100f, 0f..100f, "${(embossEdge * 100f).roundToInt()}%", { embossEdge = it / 100f })

    SectionLabel("BLEND & OPACITY")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      listOf(LayerBlendMode.NORMAL, LayerBlendMode.OVERLAY, LayerBlendMode.MULTIPLY, LayerBlendMode.SCREEN, LayerBlendMode.SOFT_LIGHT).forEach { m ->
        ArmedActionButton(m.displayName.uppercase(), selected = blendMode == m, onClick = { blendMode = m })
      }
    }
    ParameterSliderRow("OPACITY", opacity * 100f, 10f..100f, "${(opacity * 100f).roundToInt()}%", { opacity = it / 100f })

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton(
        label = if (hasSelectedTextLayer) "FILL LIVE TEXT" else if (hasSelectedShapeLayer) "FILL SHAPE" else "APPLY FILL",
        accent = true,
        enabled = hasSelectedTextLayer || hasSelectedShapeLayer,
        onClick = { onApplyToSelectedLayer(blendMode, opacity, fillScale, continuousWord, spaceMode, embossEdge) },
        modifier = Modifier.weight(1f).testTag("mat_apply_live_fill_button"),
      )
      ArmedActionButton(
        label = "SAVE VAULT",
        onClick = onSaveToVault,
        modifier = Modifier.weight(1f),
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("INSERT OVERLAY", enabled = hasActiveDocument, onClick = { onInsertLayer(blendMode, opacity, false) }, modifier = Modifier.weight(1f))
      ArmedActionButton("SEAMLESS LAYER", enabled = hasActiveDocument, onClick = { onInsertLayer(blendMode, opacity, true) }, modifier = Modifier.weight(1f))
    }
  }
}
