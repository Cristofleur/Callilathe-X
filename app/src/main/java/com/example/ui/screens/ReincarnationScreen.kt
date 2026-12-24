package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.domain.model.CompositionDocument
import com.example.domain.model.ReincarnationBlueprint
import com.example.domain.model.ReincarnationSelection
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReincarnationScreen(
  activeDocument: CompositionDocument?,
  blueprints: List<ReincarnationBlueprint>,
  onCaptureBlueprint: (name: String, tagsCsv: String, notes: String) -> Unit,
  onApplyBlueprint: (ReincarnationBlueprint, ReincarnationSelection) -> Unit,
  onDeleteBlueprint: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }
  var bpName by remember { mutableStateOf("") }
  var bpTags by remember { mutableStateOf("") }
  var bpNotes by remember { mutableStateOf("") }
  var searchQuery by remember { mutableStateOf("") }
  var selection by remember { mutableStateOf(ReincarnationSelection()) }

  val filtered = remember(blueprints, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) blueprints
    else blueprints.filter { bp ->
      bp.name.lowercase().contains(q) || bp.tags.any { it.lowercase().contains(q) } || bp.notes.lowercase().contains(q)
    }
  }

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ArmedGlyphButton(glyph = ArmedGlyph.BACK, contentDescription = stringResource(R.string.a11y_back), onClick = onBack)
        Text(
          text = "REINCARNATION",
          fontFamily = BodoniModaFamily,
          fontSize = 19.sp,
          letterSpacing = 2.sp,
          color = ArmedElegancePalette.Ivory,
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.size(48.dp))
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SectionLabel("CAPTURE AESTHETIC BLUEPRINT")
        OutlinedTextField(value = bpName, onValueChange = { bpName = it }, label = { Text("Blueprint name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("reinc_name_input"))
        OutlinedTextField(value = bpTags, onValueChange = { bpTags = it }, label = { Text("Tags (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = bpNotes, onValueChange = { bpNotes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        ArmedActionButton(
          label = "CAPTURE CURRENT COMPOSITION",
          enabled = activeDocument != null,
          onClick = {
            onCaptureBlueprint(bpName.trim().ifBlank { "Blueprint ${blueprints.size + 1}" }, bpTags, bpNotes)
            bpName = ""; bpTags = ""; bpNotes = ""
          },
          modifier = Modifier.fillMaxWidth(),
          testTag = "reinc_capture_button",
        )

        ArmedStarDivider()
        SectionLabel("SELECTIVE INHERITANCE")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          FilterChip(selected = selection.typography, onClick = { selection = selection.copy(typography = !selection.typography) }, label = { Text("Typography") })
          FilterChip(selected = selection.layout, onClick = { selection = selection.copy(layout = !selection.layout) }, label = { Text("Layout") })
          FilterChip(selected = selection.materials, onClick = { selection = selection.copy(materials = !selection.materials) }, label = { Text("Materials") })
          FilterChip(selected = selection.masks, onClick = { selection = selection.copy(masks = !selection.masks) }, label = { Text("Masks") })
          FilterChip(selected = selection.colorMappings, onClick = { selection = selection.copy(colorMappings = !selection.colorMappings) }, label = { Text("Colors") })
          FilterChip(selected = selection.effects, onClick = { selection = selection.copy(effects = !selection.effects) }, label = { Text("Effects") })
          FilterChip(selected = selection.grading, onClick = { selection = selection.copy(grading = !selection.grading) }, label = { Text("Grading") })
          FilterChip(selected = selection.ornaments, onClick = { selection = selection.copy(ornaments = !selection.ornaments) }, label = { Text("Ornaments") })
          FilterChip(selected = selection.lighting, onClick = { selection = selection.copy(lighting = !selection.lighting) }, label = { Text("Lighting") })
          FilterChip(selected = selection.surface, onClick = { selection = selection.copy(surface = !selection.surface) }, label = { Text("Surface") })
          FilterChip(selected = selection.preserveReplaceableAssets, onClick = { selection = selection.copy(preserveReplaceableAssets = !selection.preserveReplaceableAssets) }, label = { Text("Keep My Assets") })
        }

        ArmedStarDivider()
        OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = { Text("Search blueprints or tags") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        if (filtered.isEmpty()) {
          Text("No blueprints saved yet.", fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Platinum)
        } else {
          filtered.forEach { bp ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
                .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
                .padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(bp.name, fontFamily = DmSansFamily, fontSize = 14.sp, color = ArmedElegancePalette.Ivory)
                if (bp.tags.isNotEmpty()) {
                  Text(bp.tags.joinToString(" • "), fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Brass)
                }
                if (bp.sourceProjectTitle.isNotBlank()) {
                  Text("From: ${bp.sourceProjectTitle}", fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum)
                }
              }
              ArmedActionButton(label = "APPLY", enabled = activeDocument != null, onClick = { onApplyBlueprint(bp, selection) })
              ArmedGlyphButton(glyph = ArmedGlyph.DELETE, contentDescription = "Delete blueprint", onClick = { onDeleteBlueprint(bp.id) })
            }
          }
        }
      }
    }
  }
}
