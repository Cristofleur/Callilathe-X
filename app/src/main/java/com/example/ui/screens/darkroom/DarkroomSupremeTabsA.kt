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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.dsp.DissectionSupremeEngine
import com.example.domain.dsp.HistogramData
import com.example.domain.model.BackgroundProofMode
import com.example.domain.model.ColorRangeSelection
import com.example.domain.model.ComposableMaskKind
import com.example.domain.model.ComposableMaskNode
import com.example.domain.model.DarkroomDevelopRecipe
import com.example.domain.model.DarkroomSession
import com.example.domain.model.MaskCombineOp
import com.example.domain.model.NegativeAsset
import com.example.domain.model.NegativeFlag
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.PhotoRawDecodeStatus
import com.example.domain.model.ProtectedSamplePin
import com.example.domain.model.TypographyRole
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ArmedCard
import com.example.ui.components.ParameterSliderRow
import com.example.ui.components.RgbHistogramCanvas
import com.example.ui.components.SectionLabel
import com.example.ui.components.ToneCurveEditorCanvas
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import kotlin.math.roundToInt

@Composable
internal fun NegativeTabContent(
  session: DarkroomSession,
  selected: NegativeAsset?,
  compareTarget: NegativeAsset?,
  onIngest: () -> Unit,
  onSelect: (String) -> Unit,
  onSetCompare: (String?) -> Unit,
  onSetRatingAndFlag: (String, Int, NegativeFlag) -> Unit,
  onSetReference: (String) -> Unit,
  onRestoreRevision: (String) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("INGEST ORIGINALS", accent = true, onClick = onIngest, testTag = "negative_ingest_btn")
      if (selected != null) {
        ArmedActionButton(if (selected.isReference) "REFERENCE ★" else "SET REFERENCE", selected = selected.isReference, onClick = { onSetReference(selected.id) })
        ArmedActionButton(
          if (compareTarget?.id == selected.id) "CLEAR CMP" else "PIN COMPARE",
          selected = compareTarget != null,
          onClick = { onSetCompare(if (compareTarget?.id == selected.id) null else selected.id) },
        )
      }
    }

    SectionLabel("CONTACT SHEET (${session.negatives.size} FRAMES)")
    session.negatives.forEach { neg ->
      val isSel = neg.id == selected?.id
      ArmedCard(borderColor = if (isSel) Color(wc.accentPrimary) else Color(wc.line), contentPadding = 10.dp, verticalSpacing = 6.dp) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
              text = "${neg.displayName}${if (neg.isReference) " [REF]" else ""}",
              fontFamily = type.family(TypographyRole.HEADING),
              fontSize = 13.sp,
              color = Color(wc.textPrimary),
            )
            Text(
              text = "${"★".repeat(neg.rating)}${"☆".repeat(5 - neg.rating)} · ${neg.flag.label}",
              fontFamily = type.family(TypographyRole.NUMERICAL),
              fontSize = 10.sp,
              color = when (neg.flag) {
                NegativeFlag.PICK -> Color(0xFF66C875)
                NegativeFlag.REJECT -> Color(0xFFE85D75)
                NegativeFlag.NONE -> Color(wc.textSecondary)
              },
            )
          }
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ArmedActionButton(if (isSel) "ACTIVE" else "OPEN", selected = isSel, onClick = { onSelect(neg.id) })
            ArmedActionButton("PICK", selected = neg.flag == NegativeFlag.PICK, onClick = { onSetRatingAndFlag(neg.id, neg.rating.coerceAtLeast(1), NegativeFlag.PICK) })
            ArmedActionButton("REJECT", selected = neg.flag == NegativeFlag.REJECT, onClick = { onSetRatingAndFlag(neg.id, neg.rating, NegativeFlag.REJECT) })
            ArmedActionButton("★+", onClick = { onSetRatingAndFlag(neg.id, (neg.rating + 1) % 6, neg.flag) })
          }
      }
    }

    if (selected != null) {
      val m = selected.metadata
      SectionLabel("NEGATIVE METADATA & DECODE PATH")
      ArmedCard(contentPadding = 10.dp, verticalSpacing = 3.dp) {
          Text(
            text = m.decodeStatus.label.uppercase(),
            fontFamily = type.family(TypographyRole.NUMERICAL),
            fontSize = 11.sp,
            color = if (m.decodeStatus == PhotoRawDecodeStatus.STANDARD_RASTER) Color(0xFF66C875) else Color(wc.warning),
          )
          Text(m.decodeDetail, fontFamily = type.family(TypographyRole.ANNOTATION), fontSize = 10.sp, color = Color(wc.textSecondary))
          Text(
            "${m.widthPx}×${m.heightPx} · ${m.mimeType} · ${m.byteSize / 1024} KB · Orient ${m.exifOrientation}",
            fontFamily = type.family(TypographyRole.NUMERICAL),
            fontSize = 10.sp,
            color = Color(wc.textPrimary),
          )
          val exifLine = listOfNotNull(m.cameraMake, m.cameraModel, m.aperture?.let { "f/$it" }, m.shutterSpeed?.let { "${it}s" }, m.isoSpeed?.let { "ISO $it" }).joinToString(" · ")
          if (exifLine.isNotEmpty()) {
            Text(exifLine, fontFamily = type.family(TypographyRole.NUMERICAL), fontSize = 10.sp, color = Color(wc.textSecondary))
          }
      }

      if (selected.history.isNotEmpty()) {
        SectionLabel("NON-DESTRUCTIVE HISTORY (${selected.history.size})")
        selected.history.takeLast(8).reversed().forEach { h ->
          ArmedActionButton("RESTORE: ${h.label}", onClick = { onRestoreRevision(h.id) })
        }
      }
    }
  }
}

@Composable
internal fun LightTabContent(
  selected: NegativeAsset?,
  histogram: HistogramData,
  wbPickingMode: Boolean,
  onToggleWbPicker: () -> Unit,
  onUpdateRecipe: (String, (DarkroomDevelopRecipe) -> DarkroomDevelopRecipe) -> Unit,
  onCommitRevision: (String) -> Unit,
) {
  if (selected == null) {
    EmptyFrameHint()
    return
  }
  val r = selected.recipe
  val g = r.grade
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    RgbHistogramCanvas(histogram = histogram)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton(if (wbPickingMode) "TAP NEUTRAL…" else "WB SAMPLE", selected = wbPickingMode, accent = wbPickingMode, onClick = onToggleWbPicker)
      ArmedActionButton("SAVE REV", onClick = { onCommitRevision("Anatomy of Light") })
    }
    Text(
      "Note: Temperature/Tint apply SDR rendered RGB shift (not camera RAW sensor WB).",
      fontFamily = type.family(TypographyRole.ANNOTATION),
      fontSize = 10.sp,
      color = Color(wc.textSecondary),
    )

    var exp by remember(selected.id, g.exposure) { mutableFloatStateOf(g.exposure) }
    var temp by remember(selected.id, g.temperature) { mutableFloatStateOf(g.temperature) }
    var tint by remember(selected.id, g.tint) { mutableFloatStateOf(g.tint) }
    var hi by remember(selected.id, g.highlights) { mutableFloatStateOf(g.highlights) }
    var sh by remember(selected.id, g.shadows) { mutableFloatStateOf(g.shadows) }
    var wh by remember(selected.id, g.whites) { mutableFloatStateOf(g.whites) }
    var bl by remember(selected.id, g.blacks) { mutableFloatStateOf(g.blacks) }
    var expText by remember(selected.id, g.exposure) { mutableStateOf("${g.exposure.roundToInt()}") }

    ParameterSliderRow("EXPOSURE", exp, -200f..200f, "${exp.roundToInt()}", { exp = it; expText = "${it.roundToInt()}" }, { onUpdateRecipe("Exposure") { it.copy(grade = it.grade.copy(exposure = exp)) } })
    OutlinedTextField(
      value = expText,
      onValueChange = { txt ->
        expText = txt
        txt.toFloatOrNull()?.coerceIn(-200f, 200f)?.let { v ->
          exp = v
          onUpdateRecipe("Exposure numeric") { it.copy(grade = it.grade.copy(exposure = v)) }
        }
      },
      label = { Text("Exact Exposure (-200..200)", fontSize = 10.sp) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    ParameterSliderRow("TEMPERATURE (RGB)", temp, -100f..100f, "${temp.roundToInt()}", { temp = it }, { onUpdateRecipe("Temp") { it.copy(grade = it.grade.copy(temperature = temp)) } })
    ParameterSliderRow("TINT (RGB)", tint, -100f..100f, "${tint.roundToInt()}", { tint = it }, { onUpdateRecipe("Tint") { it.copy(grade = it.grade.copy(tint = tint)) } })
    ParameterSliderRow("HIGHLIGHTS", hi, -100f..100f, "${hi.roundToInt()}", { hi = it }, { onUpdateRecipe("Highlights") { it.copy(grade = it.grade.copy(highlights = hi)) } })
    ParameterSliderRow("SHADOWS", sh, -100f..100f, "${sh.roundToInt()}", { sh = it }, { onUpdateRecipe("Shadows") { it.copy(grade = it.grade.copy(shadows = sh)) } })
    ParameterSliderRow("WHITES", wh, -100f..100f, "${wh.roundToInt()}", { wh = it }, { onUpdateRecipe("Whites") { it.copy(grade = it.grade.copy(whites = wh)) } })
    ParameterSliderRow("BLACKS", bl, -100f..100f, "${bl.roundToInt()}", { bl = it }, { onUpdateRecipe("Blacks") { it.copy(grade = it.grade.copy(blacks = bl)) } })

    SectionLabel("MONOTONIC MASTER CURVE")
    var curveDraft by remember(selected.id, g.masterCurve) { mutableStateOf(g.masterCurve) }
    ToneCurveEditorCanvas(
      points = curveDraft,
      curveColor = ArmedElegancePalette.Ivory,
      onPointsChanged = { curveDraft = it },
      onChangeFinished = { onUpdateRecipe("Master curve") { it.copy(grade = it.grade.copy(masterCurve = curveDraft)) } },
    )

    SectionLabel("3-WAY COLOR GRADING (LIFT / GAMMA / GAIN)")
    var liftR by remember(selected.id, r.threeWayGrade.shadowsLift.r) { mutableFloatStateOf(r.threeWayGrade.shadowsLift.r) }
    var midLuma by remember(selected.id, r.threeWayGrade.midtonesGamma.luma) { mutableFloatStateOf(r.threeWayGrade.midtonesGamma.luma) }
    var gainB by remember(selected.id, r.threeWayGrade.highlightsGain.b) { mutableFloatStateOf(r.threeWayGrade.highlightsGain.b) }
    ParameterSliderRow("SHADOW LIFT RED", liftR, -1f..1f, "${(liftR * 100).roundToInt()}", { liftR = it }, {
      onUpdateRecipe("Shadow lift") { it.copy(threeWayGrade = it.threeWayGrade.copy(shadowsLift = it.threeWayGrade.shadowsLift.copy(r = liftR))) }
    })
    ParameterSliderRow("MIDTONE GAMMA LUMA", midLuma, -1f..1f, "${(midLuma * 100).roundToInt()}", { midLuma = it }, {
      onUpdateRecipe("Midtone gamma") { it.copy(threeWayGrade = it.threeWayGrade.copy(midtonesGamma = it.threeWayGrade.midtonesGamma.copy(luma = midLuma))) }
    })
    ParameterSliderRow("HIGHLIGHT GAIN BLUE", gainB, -1f..1f, "${(gainB * 100).roundToInt()}", { gainB = it }, {
      onUpdateRecipe("Highlight gain") { it.copy(threeWayGrade = it.threeWayGrade.copy(highlightsGain = it.threeWayGrade.highlightsGain.copy(b = gainB))) }
    })
  }
}

@Composable
internal fun ColorSovereigntyTabContent(
  selected: NegativeAsset?,
  showOverlay: Boolean,
  onToggleOverlay: () -> Unit,
  onUpdateRecipe: (String, (DarkroomDevelopRecipe) -> DarkroomDevelopRecipe) -> Unit,
  onCommitRevision: (String) -> Unit,
) {
  if (selected == null) {
    EmptyFrameHint()
    return
  }
  val r = selected.recipe
  val type = LocalVestiaryTypography.current
  val wc = LocalActiveWardrobe.current.colors

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("+ RED RANGE", accent = true, onClick = {
        onUpdateRecipe("Add red range") {
          it.copy(colorRanges = it.colorRanges + ColorRangeSelection(name = "Scarlet #${it.colorRanges.size + 1}", centerHueDeg = 0f, hueShiftDeg = -55f, satShift = -18f, lumShift = -18f))
        }
      })
      ArmedActionButton("+ PROTECT PIN", onClick = {
        onUpdateRecipe("Add protected pin") {
          it.copy(protectedPins = it.protectedPins + ProtectedSamplePin(label = "Pin #${it.protectedPins.size + 1}", normX = 0.5f, normY = 0.4f))
        }
      })
      ArmedActionButton(if (showOverlay) "HIDE AFFECTED" else "SHOW AFFECTED", selected = showOverlay, onClick = onToggleOverlay)
      ArmedActionButton("SAVE REV", onClick = { onCommitRevision("Chromatic Sovereignty") })
    }

    SectionLabel("SAMPLED COLOR RANGES (${r.colorRanges.size})")
    r.colorRanges.forEachIndexed { idx, range ->
      ArmedCard(contentPadding = 10.dp, verticalSpacing = 4.dp) {
          Text("${range.name} · H ${range.centerHueDeg.roundToInt()}° ±${range.hueBandwidthDeg.roundToInt()}°", fontFamily = type.family(TypographyRole.NUMERICAL), fontSize = 11.sp, color = Color(wc.textPrimary))
          var hs by remember(range.id, range.hueShiftDeg) { mutableFloatStateOf(range.hueShiftDeg) }
          var ss by remember(range.id, range.satShift) { mutableFloatStateOf(range.satShift) }
          var ls by remember(range.id, range.lumShift) { mutableFloatStateOf(range.lumShift) }
          var fl by remember(range.id, range.falloff) { mutableFloatStateOf(range.falloff) }
          ParameterSliderRow("HUE SHIFT", hs, -180f..180f, "${hs.roundToInt()}°", { hs = it }, {
            onUpdateRecipe("Range hue") { rec -> rec.copy(colorRanges = rec.colorRanges.mapIndexed { i, c -> if (i == idx) c.copy(hueShiftDeg = hs) else c }) }
          })
          ParameterSliderRow("SAT SHIFT", ss, -100f..100f, "${ss.roundToInt()}", { ss = it }, {
            onUpdateRecipe("Range sat") { rec -> rec.copy(colorRanges = rec.colorRanges.mapIndexed { i, c -> if (i == idx) c.copy(satShift = ss) else c }) }
          })
          ParameterSliderRow("LUM SHIFT", ls, -100f..100f, "${ls.roundToInt()}", { ls = it }, {
            onUpdateRecipe("Range lum") { rec -> rec.copy(colorRanges = rec.colorRanges.mapIndexed { i, c -> if (i == idx) c.copy(lumShift = ls) else c }) }
          })
          ParameterSliderRow("FALLOFF", fl, 0.05f..1f, "${(fl * 100).roundToInt()}%", { fl = it }, {
            onUpdateRecipe("Range falloff") { rec -> rec.copy(colorRanges = rec.colorRanges.mapIndexed { i, c -> if (i == idx) c.copy(falloff = fl) else c }) }
          })
          ArmedActionButton("REMOVE RANGE", onClick = {
            onUpdateRecipe("Remove range") { rec -> rec.copy(colorRanges = rec.colorRanges.filterIndexed { i, _ -> i != idx }) }
          })
      }
    }

    SectionLabel("COMPOSABLE MASKS (${r.composableMasks.size})")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("+ RADIAL", onClick = {
        onUpdateRecipe("Add radial mask") { it.copy(composableMasks = it.composableMasks + ComposableMaskNode(name = "Radial", kind = ComposableMaskKind.GRADIENT, isRadial = true, gradStartX = 0.5f, gradStartY = 0.5f, radialRadius = 0.3f)) }
      })
      ArmedActionButton("+ LUMINANCE", onClick = {
        onUpdateRecipe("Add lum mask") { it.copy(composableMasks = it.composableMasks + ComposableMaskNode(name = "Shadows", kind = ComposableMaskKind.LUMINANCE_RANGE, lumMin = 0f, lumMax = 0.4f)) }
      })
      ArmedActionButton("+ HUE", onClick = {
        onUpdateRecipe("Add hue mask") { it.copy(composableMasks = it.composableMasks + ComposableMaskNode(name = "Hue", kind = ComposableMaskKind.HUE_RANGE, hueCenterDeg = 0f, hueWidthDeg = 28f)) }
      })
      ArmedActionButton("+ SUBTRACT", onClick = {
        onUpdateRecipe("Add subtract mask") {
          it.copy(composableMasks = it.composableMasks + ComposableMaskNode(name = "Protect", kind = ComposableMaskKind.BRUSH, combineOp = MaskCombineOp.SUBTRACT, brushPoints = listOf(NormalizedPoint(0.5f, 0.25f)), brushRadius = 0.1f))
        }
      })
    }
    r.composableMasks.forEachIndexed { i, m ->
      Text("• ${m.name} [${m.kind.label}] ${m.combineOp.label}${if (m.invert) " INV" else ""}", fontFamily = type.family(TypographyRole.NUMERICAL), fontSize = 10.sp, color = Color(wc.textSecondary))
    }
  }
}

@Composable
internal fun DissectSupremeTabContent(
  proofMode: BackgroundProofMode,
  onSelectProofMode: (BackgroundProofMode) -> Unit,
  onOpenAutoDissection: () -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ArmedCard(contentPadding = 10.dp, verticalSpacing = 4.dp) {
        Text("HONEST METHOD DISCLOSURE", fontFamily = type.family(TypographyRole.NUMERICAL), fontSize = 10.sp, color = Color(wc.warning))
        Text(DissectionSupremeEngine.HONEST_METHOD_DISCLOSURE, fontFamily = type.family(TypographyRole.BODY), fontSize = 11.sp, color = Color(wc.textSecondary))
    }
    SectionLabel("BACKGROUND PROOF")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      BackgroundProofMode.entries.forEach { m ->
        ArmedActionButton(m.label.uppercase(), selected = proofMode == m, onClick = { onSelectProofMode(m) })
      }
    }
    ArmedActionButton("OPEN BULK & SCRIBBLE DISSECTION STUDIO", accent = true, onClick = onOpenAutoDissection, testTag = "open_auto_dissection_from_m3")
  }
}

@Composable
internal fun EmptyFrameHint() {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
    Text("Ingest a photograph in NEGATIVE first.", fontFamily = type.family(TypographyRole.BODY), fontSize = 12.sp, color = Color(wc.textSecondary))
  }
}
