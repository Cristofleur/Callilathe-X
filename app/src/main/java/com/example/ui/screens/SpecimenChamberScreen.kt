package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.model.SpecimenBoardItem
import com.example.domain.model.SpecimenItemKind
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
fun SpecimenChamberScreen(
  items: List<SpecimenBoardItem>,
  onAddItem: (SpecimenBoardItem) -> Unit,
  onDeleteItem: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler { onBack() }
  var kind by remember { mutableStateOf(SpecimenItemKind.NOTE) }
  var label by remember { mutableStateOf("") }
  var content by remember { mutableStateOf("") }
  var swatchArgb by remember { mutableIntStateOf(0xFFC00065.toInt()) }

  val swatches = listOf(0xFFC00065.toInt(), 0xFF4C23E6.toInt(), 0xFF97845B.toInt(), 0xFFE7D7B5.toInt(), 0xFFD8DC95.toInt(), 0xFF39234F.toInt())

  VelvetAtmosphereBackdrop(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ArmedGlyphButton(glyph = ArmedGlyph.BACK, contentDescription = stringResource(R.string.a11y_back), onClick = onBack)
        Text(
          text = "SPECIMEN CHAMBER",
          fontFamily = BodoniModaFamily,
          fontSize = 19.sp,
          letterSpacing = 2.sp,
          color = ArmedElegancePalette.Ivory,
          modifier = Modifier.weight(1f),
          textAlign = TextAlign.Center,
        )
        ContextualManualButton("specimen")
      }

      ArmedStarDivider(modifier = Modifier.padding(horizontal = 16.dp))

      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("PIN A SPECIMEN")
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          SpecimenItemKind.entries.forEach { k ->
            val sel = k == kind
            Surface(
              color = if (sel) ArmedElegancePalette.Active.copy(alpha = 0.25f) else ArmedElegancePalette.Panel,
              border = BorderStroke(1.dp, if (sel) ArmedElegancePalette.Active else ArmedElegancePalette.Line),
              shape = RoundedCornerShape(3.dp),
              modifier = Modifier.defaultMinSize(minHeight = 48.dp).clickable { kind = k },
            ) {
              Text(k.label, fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Ivory, modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp))
            }
          }
        }
        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Title / Specimen label") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("specimen_label_input"))
        OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Notes, hex, font name, or reference") }, modifier = Modifier.fillMaxWidth().testTag("specimen_content_input"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          swatches.forEach { c ->
            Box(
              modifier = Modifier
                .size(40.dp)
                .background(Color(c), RoundedCornerShape(3.dp))
                .border(if (c == swatchArgb) 2.dp else 1.dp, if (c == swatchArgb) ArmedElegancePalette.Ivory else ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
                .clickable { swatchArgb = c },
            )
          }
        }
        ArmedActionButton(
          label = "PIN SPECIMEN",
          onClick = {
            if (label.isNotBlank() || content.isNotBlank()) {
              onAddItem(SpecimenBoardItem(kind = kind, label = label.trim().ifBlank { kind.label }, content = content.trim(), colorArgb = swatchArgb))
              label = ""
              content = ""
            }
          },
          modifier = Modifier.fillMaxWidth(),
          testTag = "specimen_add_button",
        )
      }

      LazyColumn(
        modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(items, key = { it.id }) { item ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(ArmedElegancePalette.Panel, RoundedCornerShape(3.dp))
              .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
              .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(modifier = Modifier.size(36.dp).background(Color(item.colorArgb), RoundedCornerShape(3.dp)).border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp)))
            Column(modifier = Modifier.weight(1f)) {
              Text("${item.kind.label.uppercase()} • ${item.label}", fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Brass)
              if (item.content.isNotBlank()) {
                Text(item.content, fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory)
              }
            }
            ArmedGlyphButton(glyph = ArmedGlyph.DELETE, contentDescription = "Delete specimen", onClick = { onDeleteItem(item.id) })
          }
        }
      }
    }
  }
}
