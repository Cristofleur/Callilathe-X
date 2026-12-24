package com.example.ui.screens.darkroom

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.DarkroomDevelopRecipe
import com.example.domain.model.DarkroomSession
import com.example.domain.model.NegativeAsset
import com.example.domain.model.OpticalEffectKind
import com.example.domain.model.OpticalEffectNode
import com.example.domain.model.PhotoFinishPreset
import com.example.domain.model.SyncPropertyMask
import com.example.domain.model.TypographyRole
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ArmedCard
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import kotlin.math.roundToInt

@Composable
internal fun AnatomistTabContent(
  selected: NegativeAsset?,
  onUpdateRecipe: (String, (DarkroomDevelopRecipe) -> DarkroomDevelopRecipe) -> Unit,
  onCommitRevision: (String) -> Unit,
) {
  if (selected == null) {
    EmptyFrameHint()
    return
  }
  val d = selected.recipe.detail
  val g = selected.recipe.geometry
  val type = LocalVestiaryTypography.current
  val wc = LocalActiveWardrobe.current.colors

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      "Source-faithful retouching only: no automatic beauty smoothing or skin-tone alteration.",
      fontFamily = type.family(TypographyRole.ANNOTATION),
      fontSize = 10.sp,
      color = Color(wc.textSecondary),
    )

    var sharp by remember(selected.id, d.textureAwareSharpen) { mutableFloatStateOf(d.textureAwareSharpen) }
    var fine by remember(selected.id, d.fineDetail) { mutableFloatStateOf(d.fineDetail) }
    var broad by remember(selected.id, d.broadDetail) { mutableFloatStateOf(d.broadDetail) }
    var lumaNr by remember(selected.id, d.lumaNoiseReduction) { mutableFloatStateOf(d.lumaNoiseReduction) }
    var chromaNr by remember(selected.id, d.chromaNoiseReduction) { mutableFloatStateOf(d.chromaNoiseReduction) }
    var horz by remember(selected.id, g.horizonDeg) { mutableFloatStateOf(g.horizonDeg) }
    var px by remember(selected.id, g.perspectiveX) { mutableFloatStateOf(g.perspectiveX) }
    var py by remember(selected.id, g.perspectiveY) { mutableFloatStateOf(g.perspectiveY) }

    SectionLabel("DETAIL & NOISE SEPARATION")
    ParameterSliderRow("TEXTURE-AWARE SHARPEN", sharp, 0f..100f, "${sharp.roundToInt()}", { sharp = it }, { onUpdateRecipe("Sharpen") { it.copy(detail = it.detail.copy(textureAwareSharpen = sharp)) } })
    ParameterSliderRow("FINE DETAIL (TEXTURE)", fine, -100f..100f, "${fine.roundToInt()}", { fine = it }, { onUpdateRecipe("Fine detail") { it.copy(detail = it.detail.copy(fineDetail = fine)) } })
    ParameterSliderRow("BROAD DETAIL (CLARITY)", broad, -100f..100f, "${broad.roundToInt()}", { broad = it }, { onUpdateRecipe("Broad detail") { it.copy(detail = it.detail.copy(broadDetail = broad)) } })
    ParameterSliderRow("LUMINANCE NR", lumaNr, 0f..100f, "${lumaNr.roundToInt()}", { lumaNr = it }, { onUpdateRecipe("Luma NR") { it.copy(detail = it.detail.copy(lumaNoiseReduction = lumaNr)) } })
    ParameterSliderRow("CHROMA NR", chromaNr, 0f..100f, "${chromaNr.roundToInt()}", { chromaNr = it }, { onUpdateRecipe("Chroma NR") { it.copy(detail = it.detail.copy(chromaNoiseReduction = chromaNr)) } })

    SectionLabel("HORIZON & PERSPECTIVE")
    ParameterSliderRow("HORIZON LEVEL", horz, -30f..30f, "${"%.1f".format(horz)}°", { horz = it }, { onUpdateRecipe("Horizon") { it.copy(geometry = it.geometry.copy(horizonDeg = horz)) } })
    ParameterSliderRow("PERSPECTIVE X", px, -35f..35f, "${px.roundToInt()}", { px = it }, { onUpdateRecipe("Perspective X") { it.copy(geometry = it.geometry.copy(perspectiveX = px)) } })
    ParameterSliderRow("PERSPECTIVE Y", py, -35f..35f, "${py.roundToInt()}", { py = it }, { onUpdateRecipe("Perspective Y") { it.copy(geometry = it.geometry.copy(perspectiveY = py)) } })

    ArmedActionButton("SAVE REV", onClick = { onCommitRevision("The Anatomist") })
  }
}

@Composable
internal fun OpticsTabContent(
  session: DarkroomSession,
  selected: NegativeAsset?,
  onUpdateRecipe: (String, (DarkroomDevelopRecipe) -> DarkroomDevelopRecipe) -> Unit,
  onImportCube: () -> Unit,
  onSaveFinish: (String, String) -> Unit,
  onApplyFinish: (PhotoFinishPreset) -> Unit,
  onDuplicateFinish: (PhotoFinishPreset) -> Unit,
  onDeleteFinish: (String) -> Unit,
  onImportFinishJson: () -> Unit,
  onCommitRevision: (String) -> Unit,
) {
  if (selected == null) {
    EmptyFrameHint()
    return
  }
  val r = selected.recipe
  val type = LocalVestiaryTypography.current
  val wc = LocalActiveWardrobe.current.colors
  var finishName by remember { mutableStateOf("") }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("IMPORT .CUBE LUT", accent = true, onClick = onImportCube)
      if (r.activeLutName != null) {
        ArmedActionButton("CLEAR LUT (${r.activeLutName})", onClick = {
          onUpdateRecipe("Clear LUT") { it.copy(activeLutName = null, activeLutSize = 0, activeLutFlatRgb = emptyList()) }
        })
      }
      ArmedActionButton("SAVE REV", onClick = { onCommitRevision("Atmospheric Optics") })
    }

    SectionLabel("ADD EFFECT TO REORDERABLE STACK")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      OpticalEffectKind.entries.forEach { kind ->
        ArmedActionButton("+ ${kind.label.uppercase()}", onClick = {
          onUpdateRecipe("Add ${kind.label}") { it.copy(effectStack = it.effectStack + OpticalEffectNode(kind = kind, intensity = 45f)) }
        })
      }
    }

    SectionLabel("EFFECT STACK (${r.effectStack.size})")
    r.effectStack.forEachIndexed { idx, node ->
      ArmedCard(contentPadding = 10.dp, verticalSpacing = 4.dp) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("#${idx + 1} ${node.label}", fontFamily = type.family(TypographyRole.NUMERICAL), fontSize = 11.sp, color = Color(wc.textPrimary))
            ArmedActionButton(if (node.enabled) "ON" else "OFF", selected = node.enabled, onClick = {
              onUpdateRecipe("Toggle ${node.label}") { rec -> rec.copy(effectStack = rec.effectStack.mapIndexed { i, n -> if (i == idx) n.copy(enabled = !n.enabled) else n }) }
            })
            ArmedActionButton("↑", enabled = idx > 0, onClick = {
              onUpdateRecipe("Move effect up") { rec ->
                val list = rec.effectStack.toMutableList()
                val tmp = list[idx - 1]; list[idx - 1] = list[idx]; list[idx] = tmp
                rec.copy(effectStack = list)
              }
            })
            ArmedActionButton("↓", enabled = idx < r.effectStack.lastIndex, onClick = {
              onUpdateRecipe("Move effect down") { rec ->
                val list = rec.effectStack.toMutableList()
                val tmp = list[idx + 1]; list[idx + 1] = list[idx]; list[idx] = tmp
                rec.copy(effectStack = list)
              }
            })
            ArmedActionButton("DEL", onClick = {
              onUpdateRecipe("Remove effect") { rec -> rec.copy(effectStack = rec.effectStack.filterIndexed { i, _ -> i != idx }) }
            })
          }
          var mix by remember(node.id, node.intensity) { mutableFloatStateOf(node.intensity) }
          ParameterSliderRow("INTENSITY", mix, 0f..100f, "${mix.roundToInt()}%", { mix = it }, {
            onUpdateRecipe("Effect intensity") { rec -> rec.copy(effectStack = rec.effectStack.mapIndexed { i, n -> if (i == idx) n.copy(intensity = mix) else n }) }
          })
      }
    }

    SectionLabel("SAVED FINISHES (${session.finishes.size})")
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
      OutlinedTextField(
        value = finishName,
        onValueChange = { finishName = it },
        label = { Text("Finish name", fontSize = 10.sp) },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      ArmedActionButton("SAVE", accent = true, enabled = finishName.isNotBlank(), onClick = {
        onSaveFinish(finishName.trim(), "Saved from ${selected.displayName}")
        finishName = ""
      })
      ArmedActionButton("IMPORT JSON", onClick = onImportFinishJson)
    }
    session.finishes.forEach { fin ->
      ArmedCard(contentPadding = 8.dp) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(fin.name, fontFamily = type.family(TypographyRole.HEADING), fontSize = 12.sp, color = Color(wc.textPrimary))
          ArmedActionButton("APPLY", accent = true, onClick = { onApplyFinish(fin) })
          ArmedActionButton("DUP", onClick = { onDuplicateFinish(fin) })
          ArmedActionButton("DEL", onClick = { onDeleteFinish(fin.id) })
        }
      }
    }
  }
}

@Composable
internal fun ContactChamberTabContent(
  session: DarkroomSession,
  onSyncFromReference: (SyncPropertyMask, List<String>) -> Unit,
  onExportZip: () -> Unit,
  onRestoreRevision: (String) -> Unit,
  onCommitRevision: (String) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  var syncMask by remember { mutableStateOf(SyncPropertyMask()) }
  val ref = session.negatives.firstOrNull { it.isReference } ?: session.negatives.firstOrNull { it.id == session.selectedNegativeId }
  val targets = session.negatives.filter { it.id != ref?.id && it.flag != com.example.domain.model.NegativeFlag.REJECT }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SectionLabel("SELECTIVE SYNC (FROM ${ref?.displayName ?: "NONE"})")
    Text(
      "By default, crop, local masks, retouching, and subject-specific corrections stay EXCLUDED.",
      fontFamily = type.family(TypographyRole.ANNOTATION),
      fontSize = 10.sp,
      color = Color(wc.warning),
    )

    SyncToggleRow("Exposure & White Balance", syncMask.exposureAndWhiteBalance) { syncMask = syncMask.copy(exposureAndWhiteBalance = it) }
    SyncToggleRow("Tone & Curves", syncMask.tonalAndCurves) { syncMask = syncMask.copy(tonalAndCurves = it) }
    SyncToggleRow("3-Way Color Grade", syncMask.threeWayColorGrade) { syncMask = syncMask.copy(threeWayColorGrade = it) }
    SyncToggleRow("Optical Effect Stack", syncMask.opticalEffectsStack) { syncMask = syncMask.copy(opticalEffectsStack = it) }
    SyncToggleRow("3D LUT", syncMask.lut) { syncMask = syncMask.copy(lut = it) }
    SyncToggleRow("Global HSL Ranges", syncMask.globalHslRanges) { syncMask = syncMask.copy(globalHslRanges = it) }
    SyncToggleRow("Detail & NR", syncMask.detailCorrections) { syncMask = syncMask.copy(detailCorrections = it) }
    SyncToggleRow("Crop (excluded by default)", syncMask.crop) { syncMask = syncMask.copy(crop = it) }
    SyncToggleRow("Local Masks (excluded by default)", syncMask.localMasks) { syncMask = syncMask.copy(localMasks = it) }
    SyncToggleRow("Retouching (excluded by default)", syncMask.retouching) { syncMask = syncMask.copy(retouching = it) }
    SyncToggleRow("Subject Corrections (excluded by default)", syncMask.subjectCorrections) { syncMask = syncMask.copy(subjectCorrections = it) }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton(
        "SYNC TO ${targets.size} FRAMES",
        accent = true,
        enabled = ref != null && targets.isNotEmpty(),
        onClick = { onSyncFromReference(syncMask, targets.map { it.id }) },
        testTag = "contact_sync_btn",
      )
      ArmedActionButton(
        "EXPORT BATCH ZIP + SHEET",
        enabled = session.negatives.isNotEmpty(),
        onClick = onExportZip,
        testTag = "contact_export_zip_btn",
      )
      ArmedActionButton("SAVE REV", onClick = { onCommitRevision("Contact Chamber Proof") })
    }

    val sel = session.negatives.firstOrNull { it.id == session.selectedNegativeId }
    if (sel != null && sel.history.isNotEmpty()) {
      SectionLabel("REVISION HISTORY — ${sel.displayName}")
      sel.history.takeLast(8).reversed().forEach { h ->
        ArmedActionButton("RESTORE: ${h.label}", onClick = { onRestoreRevision(h.id) })
      }
    }
  }
}

@Composable
private fun SyncToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Checkbox(checked = checked, onCheckedChange = onChange)
    Text(label, fontFamily = type.family(TypographyRole.BODY), fontSize = 12.sp, color = Color(wc.textPrimary))
  }
}
