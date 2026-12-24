package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.AdjustmentLayerKind
import com.example.domain.model.BooleanOpKind
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CustomBrushSpec
import com.example.domain.model.GestureActionType
import com.example.domain.model.GestureMappingPreferences
import com.example.domain.model.HistoryBranchNode
import com.example.domain.model.OpticalInspectionMode
import com.example.domain.model.PdfPrintOptions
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
fun WorkflowStudioScreen(
  activeDocument: CompositionDocument?,
  inspectionMode: OpticalInspectionMode,
  customBrushes: List<CustomBrushSpec>,
  historyBranches: List<HistoryBranchNode>,
  gesturePrefs: GestureMappingPreferences,
  onSetInspectionMode: (OpticalInspectionMode) -> Unit,
  onAddAdjustmentLayer: (AdjustmentLayerKind) -> Unit,
  onApplyBooleanOp: (BooleanOpKind) -> Unit,
  onVectorizeSelectedLayer: () -> Unit,
  onCopyEffects: () -> Unit,
  onPasteEffects: () -> Unit,
  onExportSvgUri: (Uri) -> Unit,
  onImportSvgUri: (Uri) -> Unit,
  onExportPdfUri: (Uri, PdfPrintOptions) -> Unit,
  onExtractAssetsZipUri: (Uri) -> Unit,
  onSaveBrush: (CustomBrushSpec) -> Unit,
  onDeleteBrush: (String) -> Unit,
  onSaveHistoryBranch: (String) -> Unit,
  onRestoreHistoryBranch: (HistoryBranchNode) -> Unit,
  onUpdateGesturePrefs: (GestureMappingPreferences) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  var pdfDpi by remember { mutableIntStateOf(300) }
  var pdfBleed by remember { mutableFloatStateOf(36f) }
  var cropMarks by remember { mutableStateOf(true) }
  var regMarks by remember { mutableStateOf(true) }
  var brushName by remember { mutableStateOf("") }
  var brushSize by remember { mutableFloatStateOf(14f) }
  var brushHardness by remember { mutableFloatStateOf(70f) }
  var branchLabel by remember { mutableStateOf("") }

  val svgExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { uri -> if (uri != null) onExportSvgUri(uri) }
  val svgImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImportSvgUri(uri) }
  val pdfExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
    if (uri != null) onExportPdfUri(uri, PdfPrintOptions(dpi = pdfDpi, bleedPx = pdfBleed.roundToInt(), drawCropMarks = cropMarks, drawRegistration = regMarks))
  }
  val extractZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) onExtractAssetsZipUri(uri) }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ArmedGlyphButton(glyph = ArmedGlyph.BACK, contentDescription = stringResource(R.string.a11y_back), onClick = onBack)
        Text(
          text = "WORKFLOW STUDIO",
          fontFamily = BodoniModaFamily,
          fontSize = 19.sp,
          letterSpacing = 2.sp,
          color = ArmedElegancePalette.Ivory,
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
        )
        ContextualManualButton("workflow")
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SectionLabel("OPTICAL INSPECTION MODE")
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OpticalInspectionMode.entries.forEach { m ->
            val sel = m == inspectionMode
            Surface(
              color = if (sel) ArmedElegancePalette.Active.copy(alpha = 0.25f) else ArmedElegancePalette.Panel,
              border = BorderStroke(1.dp, if (sel) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
              shape = RoundedCornerShape(3.dp),
              modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { onSetInspectionMode(m) },
            ) {
              Text(m.label, fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
            }
          }
        }

        ArmedStarDivider()
        SectionLabel("ADJUSTMENT LAYERS & EFFECT CLIPBOARD")
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          AdjustmentLayerKind.entries.forEach { k ->
            Surface(
              color = ArmedElegancePalette.Panel,
              border = BorderStroke(1.dp, ArmedElegancePalette.Line),
              shape = RoundedCornerShape(3.dp),
              modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable(enabled = activeDocument != null) { onAddAdjustmentLayer(k) },
            ) {
              Text("+ ${k.label}", fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
            }
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          ArmedActionButton(label = "COPY FX", enabled = activeDocument != null, onClick = onCopyEffects, modifier = Modifier.weight(1f))
          ArmedActionButton(label = "PASTE FX", enabled = activeDocument != null, onClick = onPasteEffects, modifier = Modifier.weight(1f))
        }

        ArmedStarDivider()
        SectionLabel("BOOLEAN GEOMETRY & VECTORIZER")
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          BooleanOpKind.entries.forEach { op ->
            ArmedActionButton(label = op.label.uppercase(), enabled = activeDocument != null, onClick = { onApplyBooleanOp(op) })
          }
        }
        ArmedActionButton(label = "VECTORIZE SELECTED IMAGE SILHOUETTE", enabled = activeDocument != null, onClick = onVectorizeSelectedLayer, modifier = Modifier.fillMaxWidth())

        ArmedStarDivider()
        SectionLabel("SVG, PRINT PDF & ASSET EXTRACTION")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          ArmedActionButton(label = "IMPORT SVG", onClick = { svgImportLauncher.launch(arrayOf("image/svg+xml", "text/xml", "*/*")) }, modifier = Modifier.weight(1f))
          ArmedActionButton(label = "EXPORT SVG", enabled = activeDocument != null, onClick = { svgExportLauncher.launch("callilathe_artwork.svg") }, modifier = Modifier.weight(1f), testTag = "wf_export_svg_button")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(150, 300, 600).forEach { dpi ->
            Surface(
              color = if (pdfDpi == dpi) ArmedElegancePalette.Active.copy(alpha = 0.25f) else ArmedElegancePalette.Panel,
              border = BorderStroke(1.dp, if (pdfDpi == dpi) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
              shape = RoundedCornerShape(3.dp),
              modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { pdfDpi = dpi },
            ) {
              Text("$dpi DPI", fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
            }
          }
        }
        ParameterSliderRow("Bleed", pdfBleed, 0f..120f, "${pdfBleed.roundToInt()}px", { pdfBleed = it })
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Text("Crop marks", fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.weight(1f))
          Switch(checked = cropMarks, onCheckedChange = { cropMarks = it })
          Spacer(modifier = Modifier.size(12.dp))
          Text("Reg marks", fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory)
          Switch(checked = regMarks, onCheckedChange = { regMarks = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          ArmedActionButton(label = "EXPORT PRINT PDF", enabled = activeDocument != null, onClick = { pdfExportLauncher.launch("callilathe_print_${pdfDpi}dpi.pdf") }, modifier = Modifier.weight(1f), testTag = "wf_export_pdf_button")
          ArmedActionButton(label = "EXTRACT LAYERS ZIP", enabled = activeDocument != null, onClick = { extractZipLauncher.launch("callilathe_layers.zip") }, modifier = Modifier.weight(1f))
        }

        ArmedStarDivider()
        SectionLabel("BRANCHING HISTORY")
        OutlinedTextField(value = branchLabel, onValueChange = { branchLabel = it }, label = { Text("Checkpoint branch label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        ArmedActionButton(
          label = "SNAPSHOT HISTORY BRANCH",
          enabled = activeDocument != null,
          onClick = { onSaveHistoryBranch(branchLabel.trim().ifBlank { "Branch ${historyBranches.size + 1}" }); branchLabel = "" },
          modifier = Modifier.fillMaxWidth(),
        )
        historyBranches.take(8).forEach { node ->
          Row(
            modifier = Modifier.fillMaxWidth().background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp)).border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(node.label, fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.weight(1f))
            ArmedActionButton(label = "RESTORE", onClick = { onRestoreHistoryBranch(node) })
          }
        }

        ArmedStarDivider()
        SectionLabel("CUSTOM BRUSHES")
        OutlinedTextField(value = brushName, onValueChange = { brushName = it }, label = { Text("Brush name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        ParameterSliderRow("Diameter", brushSize, 2f..40f, "${brushSize.roundToInt()}%", { brushSize = it })
        ParameterSliderRow("Hardness", brushHardness, 5f..100f, "${brushHardness.roundToInt()}%", { brushHardness = it })
        ArmedActionButton(
          label = "SAVE CUSTOM BRUSH",
          onClick = {
            onSaveBrush(CustomBrushSpec(name = brushName.trim().ifBlank { "Brush ${customBrushes.size + 1}" }, diameterPercent = brushSize, hardnessPercent = brushHardness))
            brushName = ""
          },
          modifier = Modifier.fillMaxWidth(),
        )
        customBrushes.forEach { b ->
          Row(
            modifier = Modifier.fillMaxWidth().background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp)).border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp)).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("${b.name} (${b.diameterPercent.roundToInt()}% / ${b.hardnessPercent.roundToInt()}%)", fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.weight(1f))
            ArmedGlyphButton(glyph = ArmedGlyph.DELETE, contentDescription = "Delete brush", onClick = { onDeleteBrush(b.id) })
          }
        }

        ArmedStarDivider()
        SectionLabel("CUSTOM GESTURE MAPPING")
        GestureRow("Double Tap", gesturePrefs.doubleTap) { onUpdateGesturePrefs(gesturePrefs.copy(doubleTap = it)) }
        GestureRow("Two-Finger Tap", gesturePrefs.twoFingerTap) { onUpdateGesturePrefs(gesturePrefs.copy(twoFingerTap = it)) }
        GestureRow("Three-Finger Tap", gesturePrefs.threeFingerTap) { onUpdateGesturePrefs(gesturePrefs.copy(threeFingerTap = it)) }
        GestureRow("Long-Press Stage", gesturePrefs.longPressStage) { onUpdateGesturePrefs(gesturePrefs.copy(longPressStage = it)) }
      }
    }
  }
}

@Composable
private fun GestureRow(label: String, current: GestureActionType, onSelect: (GestureActionType) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(label, fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Brass)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      GestureActionType.entries.forEach { a ->
        val sel = a == current
        Surface(
          color = if (sel) ArmedElegancePalette.Active.copy(alpha = 0.25f) else ArmedElegancePalette.Panel,
          border = BorderStroke(1.dp, if (sel) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
          shape = RoundedCornerShape(3.dp),
          modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { onSelect(a) },
        ) {
          Text(a.label, fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp))
        }
      }
    }
  }
}
