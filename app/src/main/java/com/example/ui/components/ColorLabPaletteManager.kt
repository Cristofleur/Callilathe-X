package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.dsp.ChromaticCompositionTools
import com.example.domain.model.NamedPalette
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily

@Composable
fun PaletteLibraryPanel(
  palettes: List<NamedPalette>,
  onPickSwatch: (Int) -> Unit,
  onToggleSwatchLock: (NamedPalette, Int) -> Unit,
  onReorderPalette: (String, Int) -> Unit,
  onSavePaletteMeta: (NamedPalette, String, String, List<String>) -> Unit,
  onDuplicatePalette: (NamedPalette) -> Unit,
  onDeletePalette: (String) -> Unit,
  onApplyPaletteSelective: (NamedPalette, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
  onImportPayload: (String) -> Unit,
  onTriggerExportFile: () -> Unit,
  onTriggerImportFile: () -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedCollection by remember { mutableStateOf("ALL") }
  var selectedTag by remember { mutableStateOf("ALL") }
  var editingPalette by remember { mutableStateOf<NamedPalette?>(null) }
  var applyTargetPalette by remember { mutableStateOf<NamedPalette?>(null) }
  var exportDialogPalette by remember { mutableStateOf<NamedPalette?>(null) }
  var showImportTextDialog by remember { mutableStateOf(false) }
  var importTextDraft by remember { mutableStateOf("") }

  val collections = remember(palettes) { listOf("ALL") + palettes.map { it.collectionName }.distinct().sorted() }
  val allTags = remember(palettes) { listOf("ALL") + palettes.flatMap { it.tags }.distinct().sorted() }

  val filtered =
    remember(palettes, searchQuery, selectedCollection, selectedTag) {
      val q = searchQuery.trim().lowercase()
      palettes.filter { pal ->
        val matchesCol = selectedCollection == "ALL" || pal.collectionName == selectedCollection
        val matchesTag = selectedTag == "ALL" || pal.tags.contains(selectedTag)
        val matchesQ =
          q.isEmpty() ||
            pal.name.lowercase().contains(q) ||
            pal.collectionName.lowercase().contains(q) ||
            pal.tags.any { it.lowercase().contains(q) }
        matchesCol && matchesTag && matchesQ
      }
    }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("IMPORT FILE", onClick = onTriggerImportFile)
      ArmedActionButton("PASTE HEX/JSON", onClick = { importTextDraft = ""; showImportTextDialog = true })
      ArmedActionButton("EXPORT ALL JSON", accent = true, onClick = onTriggerExportFile)
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      singleLine = true,
      label = { Text("Search palettes, collections, tags") },
      modifier = Modifier.fillMaxWidth().testTag("palette_search_input"),
    )

    if (collections.size > 1) {
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        collections.forEach { col ->
          ArmedActionButton(col.uppercase(), selected = selectedCollection == col, onClick = { selectedCollection = col })
        }
      }
    }

    if (allTags.size > 1) {
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        allTags.forEach { tag ->
          ArmedActionButton(if (tag == "ALL") "#ALL" else "#$tag", selected = selectedTag == tag, onClick = { selectedTag = tag })
        }
      }
    }

    SectionLabel("PALETTE COLLECTIONS (${filtered.size} / ${palettes.size})")

    filtered.forEach { pal ->
      Surface(
        shape = RoundedCornerShape(3.dp),
        color = ArmedElegancePalette.PanelElevated,
        border = BorderStroke(1.dp, ArmedElegancePalette.Line),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
              Text(pal.name, fontFamily = DmSansFamily, fontSize = 12.sp, color = ArmedElegancePalette.Ivory)
              Text(
                text = buildString {
                  append(pal.collectionName.uppercase())
                  append(" · ${pal.colorsArgb.size} INKS")
                  if (pal.tags.isNotEmpty()) append(" · ${pal.tags.joinToString(" #", prefix = "#")}")
                },
                fontFamily = DmMonoFamily,
                fontSize = 9.sp,
                color = ArmedElegancePalette.Platinum,
              )
            }
            if (!pal.isBuiltIn) {
              Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ArmedActionButton("▲", onClick = { onReorderPalette(pal.id, -1) })
                ArmedActionButton("▼", onClick = { onReorderPalette(pal.id, 1) })
              }
            }
          }

          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            pal.colorsArgb.forEachIndexed { idx, argb ->
              val locked = idx in pal.lockedIndices
              Box(
                modifier =
                  Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable { onPickSwatch(argb) },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(32.dp)
                      .background(Color(argb), RoundedCornerShape(3.dp))
                      .border(
                        width = if (locked) 2.dp else 1.dp,
                        color = if (locked) ArmedElegancePalette.Poison else ArmedElegancePalette.Line,
                        shape = RoundedCornerShape(3.dp),
                      ),
                  contentAlignment = Alignment.BottomEnd,
                ) {
                  if (locked) {
                    Text("L", fontFamily = DmMonoFamily, fontSize = 8.sp, color = ArmedElegancePalette.Poison, modifier = Modifier.background(ArmedElegancePalette.Noir.copy(alpha = 0.8f)).padding(horizontal = 2.dp))
                  }
                }
              }
            }
          }

          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ArmedActionButton("APPLY", accent = true, onClick = { applyTargetPalette = pal })
            ArmedActionButton(
              label = "LOCK #1",
              selected = 0 in pal.lockedIndices,
              onClick = { onToggleSwatchLock(pal, 0) },
            )
            ArmedActionButton("EDIT", onClick = { editingPalette = pal })
            ArmedActionButton("CLONE", onClick = { onDuplicatePalette(pal) })
            ArmedActionButton("JSON", onClick = { exportDialogPalette = pal })
            if (!pal.isBuiltIn) {
              ArmedActionButton("DEL", onClick = { onDeletePalette(pal.id) })
            }
          }
        }
      }
    }
  }

  editingPalette?.let { target ->
    var nameDraft by remember(target.id) { mutableStateOf(target.name) }
    var colDraft by remember(target.id) { mutableStateOf(target.collectionName) }
    var tagsDraft by remember(target.id) { mutableStateOf(target.tags.joinToString(", ")) }
    AlertDialog(
      onDismissRequest = { editingPalette = null },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("EDIT PALETTE METADATA", color = ArmedElegancePalette.Ivory) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = nameDraft, onValueChange = { nameDraft = it }, singleLine = true, label = { Text("Palette Name") }, enabled = !target.isBuiltIn)
          OutlinedTextField(value = colDraft, onValueChange = { colDraft = it }, singleLine = true, label = { Text("Collection") })
          OutlinedTextField(value = tagsDraft, onValueChange = { tagsDraft = it }, singleLine = true, label = { Text("Tags (comma separated)") })
          SectionLabel("TAP SWATCH TO TOGGLE LOCK")
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            target.colorsArgb.forEachIndexed { idx, argb ->
              val locked = idx in target.lockedIndices
              Box(
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable {
                  onToggleSwatchLock(target, idx)
                  editingPalette = target.copy(lockedIndices = if (locked) target.lockedIndices - idx else target.lockedIndices + idx)
                },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(32.dp)
                      .background(Color(argb), RoundedCornerShape(3.dp))
                      .border(if (locked) 2.dp else 1.dp, if (locked) ArmedElegancePalette.Poison else ArmedElegancePalette.Line, RoundedCornerShape(3.dp)),
                  contentAlignment = Alignment.Center,
                ) {
                  if (locked) Text("LOCK", fontFamily = DmMonoFamily, fontSize = 7.sp, color = ArmedElegancePalette.Poison, modifier = Modifier.background(ArmedElegancePalette.Noir.copy(alpha = 0.7f)).padding(1.dp))
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = {
          val tags = tagsDraft.split(",").map { it.trim() }.filter { it.isNotEmpty() }
          onSavePaletteMeta(target, nameDraft, colDraft, tags)
          editingPalette = null
        }) { Text("SAVE", color = ArmedElegancePalette.Active) }
      },
      dismissButton = { TextButton(onClick = { editingPalette = null }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) } },
    )
  }

  applyTargetPalette?.let { pal ->
    var toBg by remember(pal.id) { mutableStateOf(true) }
    var toText by remember(pal.id) { mutableStateOf(true) }
    var toShapes by remember(pal.id) { mutableStateOf(true) }
    var toImages by remember(pal.id) { mutableStateOf(false) }
    var respectSlots by remember(pal.id) { mutableStateOf(false) }
    AlertDialog(
      onDismissRequest = { applyTargetPalette = null },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("APPLY \"${pal.name}\"", color = ArmedElegancePalette.Ivory) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Selective non-destructive application (undoable):", fontFamily = DmSansFamily, fontSize = 12.sp, color = ArmedElegancePalette.Platinum)
          ToggleCheckRow("Background ground ink", toBg) { toBg = it }
          ToggleCheckRow("Text layers", toText) { toText = it }
          ToggleCheckRow("Shape layers & secondary", toShapes) { toShapes = it }
          ToggleCheckRow("Image duotone dark/light", toImages) { toImages = it }
          ToggleCheckRow("Respect assigned Ink Slots only", respectSlots) { respectSlots = it }
        }
      },
      confirmButton = {
        TextButton(onClick = {
          onApplyPaletteSelective(pal, toBg, toText, toShapes, toImages, respectSlots)
          applyTargetPalette = null
        }) { Text("APPLY", color = ArmedElegancePalette.Active) }
      },
      dismissButton = { TextButton(onClick = { applyTargetPalette = null }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) } },
    )
  }

  exportDialogPalette?.let { pal ->
    val jsonText = remember(pal) { ChromaticCompositionTools.exportPaletteJson(pal) }
    AlertDialog(
      onDismissRequest = { exportDialogPalette = null },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("${pal.name} · JSON / HEX", color = ArmedElegancePalette.Ivory) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(ChromaticCompositionTools.exportPaletteHexList(pal), fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Poison)
          OutlinedTextField(value = jsonText, onValueChange = {}, readOnly = true, maxLines = 8, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        TextButton(onClick = { exportDialogPalette = null }) { Text("CLOSE", color = ArmedElegancePalette.Active) }
      },
    )
  }

  if (showImportTextDialog) {
    AlertDialog(
      onDismissRequest = { showImportTextDialog = false },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("IMPORT HEX OR JSON PALETTE", color = ArmedElegancePalette.Ivory) },
      text = {
        OutlinedTextField(
          value = importTextDraft,
          onValueChange = { importTextDraft = it },
          label = { Text("#100D14 #C00065 or E01 JSON") },
          maxLines = 6,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onImportPayload(importTextDraft)
          showImportTextDialog = false
        }) { Text("IMPORT", color = ArmedElegancePalette.Active) }
      },
      dismissButton = { TextButton(onClick = { showImportTextDialog = false }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) } },
    )
  }
}

@Composable
private fun ToggleCheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).clickable { onChange(!checked) },
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Checkbox(
      checked = checked,
      onCheckedChange = onChange,
      colors = CheckboxDefaults.colors(checkedColor = ArmedElegancePalette.Active, uncheckedColor = ArmedElegancePalette.Platinum),
    )
    Text(label, fontFamily = DmSansFamily, fontSize = 12.sp, color = ArmedElegancePalette.Ivory)
  }
}
