package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.BookDocument
import com.example.domain.model.CompositionDocument
import com.example.domain.model.NamedPalette
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import com.example.ui.components.ContextualManualButton
import com.example.ui.components.ArmedActionButton
import com.example.ui.components.ColorSlotSelectorRow
import com.example.ui.components.SectionLabel
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.ArmedStarDivider
import com.example.ui.theme.BodoniModaFamily
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily

private enum class MultiplicationTab(val label: String) {
  PAGES("PAGES"),
  MASTERS("MASTERS"),
  COLORWAYS("COLORWAYS"),
}

@Composable
fun MultiplicationScreen(
  activeBook: BookDocument?,
  activeDocument: CompositionDocument?,
  palettes: List<NamedPalette>,
  isBusy: Boolean,
  onCreateBookFromActiveDoc: () -> Unit,
  onAddPage: () -> Unit,
  onDuplicatePage: (Int) -> Unit,
  onDeletePage: (Int) -> Unit,
  onMovePage: (Int, Int) -> Unit,
  onSelectPageToEdit: (Int) -> Unit,
  onCaptureMaster: () -> Unit,
  onSyncMasterToPages: () -> Unit,
  onAssignBackgroundSlot: (Int) -> Unit,
  onAssignSelectedLayerFillSlot: (Int) -> Unit,
  onApplyPaletteToActivePage: (NamedPalette) -> Unit,
  onGenerateColorwayPages: (List<NamedPalette>) -> Unit,
  onExportPagesZipUri: (Uri) -> Unit,
  onExportContactSheetUri: (Uri) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }

  var tab by remember { mutableStateOf(MultiplicationTab.PAGES) }
  var selectedPalettes by remember { mutableStateOf(palettes.take(3).map { it.id }.toSet()) }

  val zipLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      if (uri != null) onExportPagesZipUri(uri)
    }

  val contactSheetLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
      if (uri != null) onExportContactSheetUri(uri)
    }

  VelvetAtmosphereBackdropOrPanel(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ArmedGlyphButton(glyph = ArmedGlyph.BACK, contentDescription = stringResource(R.string.a11y_back), onClick = onBack)
        Text(
          text = "MULTIPLICATION",
          fontFamily = BodoniModaFamily,
          fontSize = 21.sp,
          letterSpacing = 2.sp,
          color = ArmedElegancePalette.Ivory,
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
        )
        ContextualManualButton("multiplication")
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      if (isBusy) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ArmedElegancePalette.Active, trackColor = ArmedElegancePalette.Panel)
      }

      if (activeBook == null) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "Convert your active composition into a multipage Book for Masters, Colorways, and Batch ZIP / Contact Sheets.",
              fontFamily = DmSansFamily,
              fontSize = 14.sp,
              color = ArmedElegancePalette.Platinum,
              textAlign = TextAlign.Center,
            )
            ArmedActionButton(
              label = "INITIALIZE BOOK FROM COMPOSITION",
              accent = true,
              enabled = activeDocument != null,
              onClick = onCreateBookFromActiveDoc,
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MultiplicationTab.entries.forEach { t ->
            ArmedActionButton(t.label, selected = tab == t, onClick = { tab = t })
          }
          ArmedActionButton("EXPORT ZIP", accent = true, enabled = !isBusy, onClick = {
            zipLauncher.launch("${activeBook.title.replace(" ", "_")}_Pages.zip")
          })
          ArmedActionButton("CONTACT SHEET", enabled = !isBusy, onClick = {
            contactSheetLauncher.launch("${activeBook.title.replace(" ", "_")}_ContactSheet.png")
          })
        }

        Column(
          modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          when (tab) {
            MultiplicationTab.PAGES -> {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArmedActionButton("+ ADD PAGE", accent = true, onClick = onAddPage)
                Text(
                  text = "${activeBook.pages.size} PAGES · ACTIVE #${activeBook.activePageIndex + 1}",
                  fontFamily = DmMonoFamily,
                  fontSize = 11.sp,
                  color = ArmedElegancePalette.Ivory,
                  modifier = Modifier.align(Alignment.CenterVertically),
                )
              }

              activeBook.pages.forEachIndexed { idx, page ->
                val isCurrent = idx == activeBook.activePageIndex
                Surface(
                  onClick = { onSelectPageToEdit(idx) },
                  shape = RoundedCornerShape(3.dp),
                  color = if (isCurrent) ArmedElegancePalette.Aubergine.copy(alpha = 0.55f) else ArmedElegancePalette.Panel,
                  border = BorderStroke(1.dp, if (isCurrent) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(page.name, fontFamily = DmSansFamily, fontSize = 14.sp, color = ArmedElegancePalette.Ivory)
                      Text(
                        text = "${page.document.widthPx}×${page.document.heightPx} · ${page.document.layers.size} layers",
                        fontFamily = DmMonoFamily,
                        fontSize = 10.sp,
                        color = ArmedElegancePalette.Platinum,
                      )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      ArmedActionButton("EDIT", onClick = { onSelectPageToEdit(idx) })
                      ArmedActionButton("DUP", onClick = { onDuplicatePage(idx) })
                      ArmedActionButton("▲", enabled = idx > 0, onClick = { onMovePage(idx, idx - 1) })
                      ArmedActionButton("▼", enabled = idx < activeBook.pages.lastIndex, onClick = { onMovePage(idx, idx + 1) })
                      if (activeBook.pages.size > 1) {
                        ArmedActionButton("DEL", onClick = { onDeletePage(idx) })
                      }
                    }
                  }
                }
              }
            }

            MultiplicationTab.MASTERS -> {
              SectionLabel("MASTER TEMPLATE SYNC")
              Text(
                text = "Capture the active page layout as the book Master, then push updates cleanly to all pages.",
                fontFamily = DmSansFamily,
                fontSize = 13.sp,
                color = ArmedElegancePalette.Platinum,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArmedActionButton("CAPTURE ACTIVE AS MASTER", accent = true, onClick = onCaptureMaster)
                ArmedActionButton(
                  label = "SYNC MASTER TO PAGES",
                  enabled = activeBook.masterDocument != null,
                  onClick = onSyncMasterToPages,
                )
              }
              activeBook.masterDocument?.let { m ->
                Text(
                  text = "Master captured: ${m.widthPx}×${m.heightPx} · ${m.layers.size} layers",
                  fontFamily = DmMonoFamily,
                  fontSize = 11.sp,
                  color = ArmedElegancePalette.Poison,
                )
              }
            }

            MultiplicationTab.COLORWAYS -> {
              SectionLabel("ASSIGN INK SLOTS (1–6) ON ACTIVE PAGE")
              activeDocument?.let { doc ->
                Text("Canvas Ground Slot", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum)
                ColorSlotSelectorRow(slot = doc.backgroundColorSlot, onSelectSlot = onAssignBackgroundSlot)
                val sel = doc.selectedLayer
                if (sel is TextLayer || sel is ShapeLayer) {
                  Text("Selected Layer Fill Slot (${sel.name})", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum)
                  ColorSlotSelectorRow(slot = sel.colorSlots["fill"] ?: 0, onSelectSlot = onAssignSelectedLayerFillSlot)
                }
              }

              SectionLabel("MULTI-PALETTE COLORWAY GENERATOR")
              palettes.forEach { pal ->
                val checked = pal.id in selectedPalettes
                Surface(
                  onClick = {
                    selectedPalettes = if (checked) selectedPalettes - pal.id else selectedPalettes + pal.id
                  },
                  shape = RoundedCornerShape(3.dp),
                  color = if (checked) ArmedElegancePalette.Aubergine.copy(0.45f) else ArmedElegancePalette.Panel,
                  border = BorderStroke(1.dp, if (checked) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(pal.name, fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory)
                      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        pal.colorsArgb.take(6).forEach { c ->
                          Box(modifier = Modifier.size(16.dp).background(Color(c), RoundedCornerShape(2.dp)))
                        }
                      }
                    }
                    ArmedActionButton("APPLY NOW", onClick = { onApplyPaletteToActivePage(pal) })
                  }
                }
              }

              ArmedActionButton(
                label = "GENERATE ${selectedPalettes.size} COLORWAY PAGES",
                accent = true,
                enabled = selectedPalettes.isNotEmpty(),
                onClick = {
                  val list = palettes.filter { it.id in selectedPalettes }
                  onGenerateColorwayPages(list)
                },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun VelvetAtmosphereBackdropOrPanel(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  com.example.ui.theme.VelvetAtmosphereBackdrop(modifier = modifier, content = content)
}
