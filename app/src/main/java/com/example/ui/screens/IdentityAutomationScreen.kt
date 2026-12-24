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
import androidx.compose.foundation.layout.Box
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
import com.example.domain.automation.ProductionAutomationEngine
import com.example.domain.model.CompositionDocument
import com.example.domain.model.FormatTargetSpec
import com.example.domain.model.IdentityKit
import com.example.domain.model.OrnamentKind
import com.example.ui.components.ContextualManualButton
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.SectionLabel
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import com.example.ui.theme.VelvetAtmosphereBackdrop

@Composable
fun IdentityAutomationScreen(
  activeDocument: CompositionDocument?,
  identityKits: List<IdentityKit>,
  onSaveKitFromActive: (name: String, signature: String, ornament: OrnamentKind) -> Unit,
  onApplyKit: (IdentityKit) -> Unit,
  onDeleteKit: (String) -> Unit,
  onAdaptFormat: (FormatTargetSpec) -> Unit,
  onExportCsvBatchZip: (csvText: String, targetUri: Uri) -> Unit,
  onImportCsvUri: (Uri, (String) -> Unit) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }
  var kitName by remember { mutableStateOf("") }
  var signature by remember { mutableStateOf("") }
  var ornament by remember { mutableStateOf(OrnamentKind.FRAME) }
  var csvText by remember { mutableStateOf("title,subtitle\nEdition I,Velvet Noir\nEdition II,Crimson Brass") }

  val parsedRows = remember(csvText) { ProductionAutomationEngine.parseCsvRows(csvText) }

  val csvOpenLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportCsvUri(uri) { loaded -> csvText = loaded }
    }
  val zipSaveLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      if (uri != null) onExportCsvBatchZip(csvText, uri)
    }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ArmedGlyphButton(glyph = ArmedGlyph.BACK, contentDescription = stringResource(R.string.a11y_back), onClick = onBack)
        Text(
          text = "IDENTITY & BATCH",
          fontFamily = BodoniModaFamily,
          fontSize = 19.sp,
          letterSpacing = 2.sp,
          color = ArmedElegancePalette.Ivory,
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
        )
        ContextualManualButton("identity")
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SectionLabel("PERMANENT IDENTITY KITS")
        OutlinedTextField(value = kitName, onValueChange = { kitName = it }, label = { Text("Kit name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("identity_kit_name_input"))
        OutlinedTextField(value = signature, onValueChange = { signature = it }, label = { Text("Signature line (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OrnamentKind.entries.forEach { k ->
            val sel = k == ornament
            Surface(
              color = if (sel) ArmedElegancePalette.Active.copy(alpha = 0.25f) else ArmedElegancePalette.Panel,
              border = BorderStroke(1.dp, if (sel) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
              shape = RoundedCornerShape(3.dp),
              modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { ornament = k },
            ) {
              Text(k.label, fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
            }
          }
        }
        ArmedActionButton(
          label = "SAVE KIT FROM ACTIVE",
          enabled = activeDocument != null,
          onClick = {
            onSaveKitFromActive(kitName.trim().ifBlank { "Identity ${identityKits.size + 1}" }, signature.trim(), ornament)
            kitName = ""
            signature = ""
          },
          modifier = Modifier.fillMaxWidth(),
          testTag = "identity_save_kit_button",
        )

        identityKits.forEach { kit ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
              .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
              .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(kit.name, fontFamily = DmSansFamily, fontSize = 14.sp, color = ArmedElegancePalette.Ivory)
              Text("${kit.primaryFontName} • ${kit.defaultOrnament.label}", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Brass)
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                kit.paletteColorsArgb.take(5).forEach { c ->
                  Box(modifier = Modifier.size(16.dp).background(Color(c), RoundedCornerShape(2.dp)).border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(2.dp)))
                }
              }
            }
            ArmedActionButton(label = "APPLY", enabled = activeDocument != null, onClick = { onApplyKit(kit) })
            ArmedGlyphButton(glyph = ArmedGlyph.DELETE, contentDescription = "Delete kit", onClick = { onDeleteKit(kit.id) })
          }
        }

        ArmedStarDivider()
        SectionLabel("AUTOMATIC FORMAT ADAPTATION")
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FormatTargetSpec.STANDARD_TARGETS.forEach { spec ->
            Surface(
              color = ArmedElegancePalette.Panel,
              border = BorderStroke(1.dp, ArmedElegancePalette.Line),
              shape = RoundedCornerShape(3.dp),
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clickable(enabled = activeDocument != null) { onAdaptFormat(spec) }
                .testTag("adapt_${spec.id}"),
            ) {
              Text("${spec.label}\n${spec.widthPx}×${spec.heightPx}", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp))
            }
          }
        }

        ArmedStarDivider()
        SectionLabel("CSV DATA MERGE & BATCH ZIP")
        Text(
          text = "Use {{column}} tokens inside text layers. Detected rows: ${parsedRows.size}.",
          fontFamily = DmMonoFamily,
          fontSize = 11.sp,
          color = ArmedElegancePalette.Platinum,
        )
        OutlinedTextField(
          value = csvText,
          onValueChange = { csvText = it },
          label = { Text("CSV rows") },
          minLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("csv_merge_input"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(
            label = "LOAD CSV",
            onClick = { csvOpenLauncher.launch(arrayOf("text/*", "application/csv")) },
            modifier = Modifier.weight(1f),
          )
          ArmedActionButton(
            label = "EXPORT BATCH ZIP",
            enabled = activeDocument != null && parsedRows.isNotEmpty(),
            onClick = { zipSaveLauncher.launch("callilathe_batch_${parsedRows.size}.zip") },
            modifier = Modifier.weight(1f),
            testTag = "csv_export_zip_button",
          )
        }
      }
    }
  }
}
