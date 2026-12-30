package com.example.ui.components

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.example.domain.typography.TextSizePolicy
import android.graphics.Typeface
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.CompositionDocument
import com.example.domain.model.GraphemeOverride
import com.example.domain.model.LetterCaseMode
import com.example.domain.model.NamedPalette
import com.example.domain.model.SavedSorceryPreset
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextDecorationMode
import com.example.domain.model.TextLayer
import com.example.domain.model.TextPathMode
import com.example.domain.typography.TypographicSorceryEngine
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import kotlin.math.roundToInt

private enum class TypeSubTab(val label: String) {
  TYPE("TYPE"),
  LAYOUT("LAYOUT"),
  PATH("SORCERY"),
  GLYPHS("GLYPHS"),
}

private val UNICODE_CABINET = listOf("✦", "✧", "❖", "❦", "†", "‡", "§", "¶", "★", "☆", "◈", "◇", "∞", "×", "—", "©", "®", "™")

@Composable
fun TypeControlBay(
  doc: CompositionDocument,
  palettes: List<NamedPalette>,
  sorceryPresets: List<SavedSorceryPreset>,
  resolveTypeface: (String?) -> Typeface?,
  defaultDisplayTypeface: Typeface?,
  onAddTextLayer: () -> Unit,
  onOpenFontFoundry: () -> Unit,
  onUpdateTextLayer: (label: String, (TextLayer) -> TextLayer) -> Unit,
  onSaveSorceryPreset: (String, com.example.domain.model.TypographicSorceryState) -> Unit,
) {
  val textLayer = doc.selectedLayer as? TextLayer
  var subTab by remember { mutableStateOf(TypeSubTab.TYPE) }
  var selectedGraphemeIdx by remember { mutableIntStateOf(0) }
  var showColorDialog by remember { mutableStateOf(false) }
  var showGraphemeColorDialog by remember { mutableStateOf(false) }
  var showSavePresetDialog by remember { mutableStateOf(false) }
  var presetDraft by remember { mutableStateOf("Royal Arch") }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (textLayer == null) {
      Text(
        text = stringResource(R.string.bay_type_select_hint),
        fontFamily = DmSansFamily,
        fontSize = 13.sp,
        color = ArmedElegancePalette.Platinum,
      )
      Surface(
        onClick = onAddTextLayer,
        shape = RoundedCornerShape(3.dp),
        color = ArmedElegancePalette.Noir,
        border = BorderStroke(1.5.dp, ArmedElegancePalette.Magenta),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("type_add_layer_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.action_add_text_layer),
            fontFamily = DmSansFamily,
            fontSize = 12.sp,
            letterSpacing = 1.6.sp,
            color = ArmedElegancePalette.Ivory,
          )
        }
      }
      return@Column
    }

    // Subtab switcher
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      TypeSubTab.entries.forEach { tab ->
        ArmedActionButton(label = tab.label, selected = subTab == tab, onClick = { subTab = tab })
      }
    }

    // Coverage inspection badge (N3 requirement)
    val resolvedTf = remember(textLayer.fontSha256) { resolveTypeface(textLayer.fontSha256) }
    val coverage = remember(textLayer.text, textLayer.fontSha256, textLayer.syntheticBold, textLayer.syntheticItalic) {
      TypographicSorceryEngine.inspectCoverage(
        text = textLayer.text,
        typeface = resolvedTf ?: defaultDisplayTypeface,
        syntheticBold = textLayer.syntheticBold,
        syntheticItalic = textLayer.syntheticItalic,
      )
    }

    var textDraft by remember(textLayer.id, textLayer.text) { mutableStateOf(textLayer.text) }

    when (subTab) {
      TypeSubTab.TYPE -> {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 48.dp)
              .background(ArmedElegancePalette.Noir, RoundedCornerShape(3.dp))
              .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
              .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          BasicTextField(
            value = textDraft,
            onValueChange = { next ->
              textDraft = next
              onUpdateTextLayer("Edit text") { l -> l.copy(text = next, name = next.take(24).ifBlank { "Type Layer" }) }
            },
            cursorBrush = SolidColor(ArmedElegancePalette.Active),
            textStyle = TextStyle(fontFamily = DmSansFamily, fontSize = 14.sp, color = ArmedElegancePalette.Ivory),
            modifier = Modifier.weight(1f).testTag("type_text_input"),
          )
        }

        Surface(
          onClick = onOpenFontFoundry,
          shape = RoundedCornerShape(3.dp),
          color = ArmedElegancePalette.PanelElevated,
          border = BorderStroke(1.dp, ArmedElegancePalette.Line),
          modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("type_choose_font_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("TYPEFACE", fontFamily = DmMonoFamily, fontSize = 9.sp, color = ArmedElegancePalette.Platinum)
              Text(
                text = textLayer.fontDisplayName,
                fontFamily = DmSansFamily,
                fontSize = 14.sp,
                color = ArmedElegancePalette.Ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text("FOUNDRY →", fontFamily = DmMonoFamily, fontSize = 11.sp, color = ArmedElegancePalette.Active)
          }
        }

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          InkSwatchButton("INK", textLayer.colorArgb, { showColorDialog = true })
          ArmedActionButton("B", selected = textLayer.syntheticBold, onClick = {
            onUpdateTextLayer("Toggle bold") { it.copy(syntheticBold = !it.syntheticBold) }
          })
          ArmedActionButton("I", selected = textLayer.syntheticItalic, onClick = {
            onUpdateTextLayer("Toggle italic") { it.copy(syntheticItalic = !it.syntheticItalic) }
          })
        }

        var sliderPosition by remember(textLayer.id, textLayer.fontSizePx) {
          mutableFloatStateOf(TextSizePolicy.toSlider(textLayer.fontSizePx))
        }
        var sizeInput by remember(textLayer.id, textLayer.fontSizePx) {
          mutableStateOf(textLayer.fontSizePx.toString())
        }
        val exactSize = TextSizePolicy.parseExact(sizeInput)
        ParameterSliderRow(
          "FONT SIZE", sliderPosition, 0f..1f,
          "${TextSizePolicy.fromSlider(sliderPosition).roundToInt()} px",
          { sliderPosition = it; sizeInput = TextSizePolicy.fromSlider(it).toString() },
          {
            onUpdateTextLayer("Resize type") { it.copy(fontSizePx = TextSizePolicy.fromSlider(sliderPosition)) }
          },
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = sizeInput, onValueChange = { sizeInput = it },
            label = { Text("Size in canvas px") }, singleLine = true,
            isError = exactSize == null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f).testTag("type_font_size_input"),
          )
          ArmedActionButton("APPLY", onClick = {
            exactSize?.let { px -> onUpdateTextLayer("Exact font size") { it.copy(fontSizePx = px) } }
          }, testTag = "type_font_size_apply")
        }
        if (exactSize == null) Text("Enter 0.5–32,768 px", color = ArmedElegancePalette.Platinum, fontSize = 12.sp)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton("½×", onClick = {
            onUpdateTextLayer("Half type size") { TextSizePolicy.scale(it, 0.5f) }
          })
          ArmedActionButton("2×", onClick = {
            onUpdateTextLayer("Double type size") { TextSizePolicy.scale(it, 2f) }
          })
          listOf(0.25f, 0.5f, 1f, 2f).forEach { fraction ->
            ArmedActionButton("${(fraction * 100).roundToInt()}% H", onClick = {
              onUpdateTextLayer("Canvas-relative type size") {
                it.copy(fontSizePx = TextSizePolicy.bounded(doc.heightPx * fraction))
              }
            })
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton("FREE WIDTH", selected = textLayer.autoWidth, onClick = {
            onUpdateTextLayer("Free text width") { it.copy(autoWidth = true) }
          }, testTag = "type_free_width")
          ArmedActionButton("WRAP", selected = !textLayer.autoWidth, onClick = {
            onUpdateTextLayer("Wrap text") { it.copy(autoWidth = false) }
          })
        }
        Text("Free width keeps your intentional line breaks and lets type extend beyond the canvas.", fontSize = 12.sp, color = ArmedElegancePalette.Platinum)
      }

      TypeSubTab.LAYOUT -> {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TextAlignMode.entries.forEach { al ->
            ArmedActionButton(al.name, selected = textLayer.align == al, onClick = {
              onUpdateTextLayer("Align ${al.name}") { it.copy(align = al) }
            })
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          LetterCaseMode.entries.forEach { lc ->
            ArmedActionButton(lc.label, selected = textLayer.letterCase == lc, onClick = {
              onUpdateTextLayer("Case ${lc.label}") { it.copy(letterCase = lc) }
            })
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TextDecorationMode.entries.forEach { dec ->
            ArmedActionButton(dec.label.uppercase(), selected = textLayer.decoration == dec, onClick = {
              onUpdateTextLayer("Decoration ${dec.label}") { it.copy(decoration = dec) }
            })
          }
        }
        var tracking by remember(textLayer.id, textLayer.letterSpacingPx) { mutableFloatStateOf(textLayer.letterSpacingPx) }
        ParameterSliderRow("TRACKING", tracking, -20f..80f, "${tracking.roundToInt()} px", { tracking = it }, {
          onUpdateTextLayer("Tracking") { it.copy(letterSpacingPx = tracking) }
        })
        var lineH by remember(textLayer.id, textLayer.lineHeightMultiplier) { mutableFloatStateOf(textLayer.lineHeightMultiplier) }
        ParameterSliderRow("LINE HEIGHT", lineH, 0.7f..2.6f, "${"%.2f".format(lineH)}×", { lineH = it }, {
          onUpdateTextLayer("Line height") { it.copy(lineHeightMultiplier = lineH) }
        })
        var paraSp by remember(textLayer.id, textLayer.paragraphSpacingPx) { mutableFloatStateOf(textLayer.paragraphSpacingPx) }
        ParameterSliderRow("PARAGRAPH GAP", paraSp, 0f..140f, "${paraSp.roundToInt()} px", { paraSp = it }, {
          onUpdateTextLayer("Paragraph spacing") { it.copy(paragraphSpacingPx = paraSp) }
        })
      }

      TypeSubTab.PATH -> {
        SectionLabel("SORCERY PRESETS")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          sorceryPresets.forEach { preset ->
            ArmedActionButton(
              label = preset.name.uppercase(),
              selected = textLayer.sorcery.pathMode == preset.state.pathMode && textLayer.sorcery.bendDeg == preset.state.bendDeg,
              onClick = {
                onUpdateTextLayer("Sorcery: ${preset.name}") {
                  it.copy(sorcery = preset.state.copy(perGrapheme = it.sorcery.perGrapheme))
                }
              },
            )
          }
          ArmedActionButton("+ SAVE PRESET", accent = true, onClick = { showSavePresetDialog = true })
        }

        SectionLabel("PATH MODE")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          TextPathMode.entries.forEach { pm ->
            ArmedActionButton(pm.label.uppercase(), selected = textLayer.sorcery.pathMode == pm, onClick = {
              onUpdateTextLayer("Path ${pm.label}") { it.copy(sorcery = it.sorcery.copy(pathMode = pm)) }
            })
          }
        }

        var bend by remember(textLayer.id, textLayer.sorcery.bendDeg) { mutableFloatStateOf(textLayer.sorcery.bendDeg) }
        ParameterSliderRow("BEND / AMPLITUDE", bend, -240f..240f, "${bend.roundToInt()}°", { bend = it }, {
          onUpdateTextLayer("Path bend") { it.copy(sorcery = it.sorcery.copy(bendDeg = bend)) }
        })
        var radius by remember(textLayer.id, textLayer.sorcery.radiusPx) { mutableFloatStateOf(textLayer.sorcery.radiusPx) }
        ParameterSliderRow("ARC / HALO RADIUS", radius, 60f..900f, "${radius.roundToInt()} px", { radius = it }, {
          onUpdateTextLayer("Path radius") { it.copy(sorcery = it.sorcery.copy(radiusPx = radius)) }
        })
        var tilt by remember(textLayer.id, textLayer.sorcery.letterTiltDeg) { mutableFloatStateOf(textLayer.sorcery.letterTiltDeg) }
        ParameterSliderRow("GLYPH TILT", tilt, -45f..45f, "${tilt.roundToInt()}°", { tilt = it }, {
          onUpdateTextLayer("Glyph tilt") { it.copy(sorcery = it.sorcery.copy(letterTiltDeg = tilt)) }
        })
        var stretch by remember(textLayer.id, textLayer.sorcery.stretchPercent) { mutableFloatStateOf(textLayer.sorcery.stretchPercent) }
        ParameterSliderRow("GLYPH STRETCH", stretch, 40f..200f, "${stretch.roundToInt()}%", { stretch = it }, {
          onUpdateTextLayer("Glyph stretch") { it.copy(sorcery = it.sorcery.copy(stretchPercent = stretch)) }
        })
      }

      TypeSubTab.GLYPHS -> {
        // Coverage & Missing-Glyph badge (N3)
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .background(ArmedElegancePalette.Noir, RoundedCornerShape(3.dp))
              .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
              .padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val badgeText =
            if (coverage.missingCount == 0) {
              "ALL ${coverage.totalGraphemes} GLYPHS PRESENT"
            } else {
              "MISSING ${coverage.missingCount}: ${coverage.missingSamples.joinToString(" ")}"
            }
          val synthFlagsLabel =
            buildList {
              if (coverage.syntheticBoldActive) add("SYNTH B")
              if (coverage.syntheticItalicActive) add("SYNTH I")
            }.joinToString(" · ").ifEmpty { "NATIVE" }
          Text(
            text = badgeText,
            fontFamily = DmMonoFamily,
            fontSize = 10.sp,
            color = if (coverage.missingCount == 0) ArmedElegancePalette.Poison else ArmedElegancePalette.Active,
          )
          Text(
            text = synthFlagsLabel,
            fontFamily = DmMonoFamily,
            fontSize = 9.sp,
            color = ArmedElegancePalette.Platinum,
          )
        }

        SectionLabel("UNICODE CABINET (TAP TO APPEND)")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          UNICODE_CABINET.forEach { sym ->
            ArmedActionButton(label = sym, onClick = {
              val next = textLayer.text + sym
              textDraft = next
              onUpdateTextLayer("Insert $sym") { it.copy(text = next) }
            })
          }
        }

        // Per-grapheme controls
        val graphemes = remember(textLayer.text, textLayer.letterCase) {
          TypographicSorceryEngine.splitGraphemes(TypographicSorceryEngine.transformCase(textLayer.text, textLayer.letterCase))
        }
        if (graphemes.isNotEmpty()) {
          val clampedIdx = selectedGraphemeIdx.coerceIn(0, graphemes.lastIndex)
          SectionLabel("PER-GRAPHEME SCULPT (#${clampedIdx + 1}: \"${graphemes[clampedIdx]}\")")
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            graphemes.take(28).forEachIndexed { idx, g ->
              ArmedActionButton(
                label = if (g.isBlank()) "␣" else g,
                selected = clampedIdx == idx,
                onClick = { selectedGraphemeIdx = idx },
              )
            }
          }
          val ov = textLayer.sorcery.perGrapheme[clampedIdx] ?: GraphemeOverride()
          ParameterSliderRow("OFFSET Y", ov.offsetY, -120f..120f, "${ov.offsetY.roundToInt()} px", { y ->
            onUpdateTextLayer("Sculpt glyph #$clampedIdx") { l ->
              val map = l.sorcery.perGrapheme.toMutableMap()
              map[clampedIdx] = ov.copy(offsetY = y)
              l.copy(sorcery = l.sorcery.copy(perGrapheme = map))
            }
          })
          ParameterSliderRow("ROTATE", ov.angleDeg, -90f..90f, "${ov.angleDeg.roundToInt()}°", { ang ->
            onUpdateTextLayer("Rotate glyph #$clampedIdx") { l ->
              val map = l.sorcery.perGrapheme.toMutableMap()
              map[clampedIdx] = ov.copy(angleDeg = ang)
              l.copy(sorcery = l.sorcery.copy(perGrapheme = map))
            }
          })
          ParameterSliderRow("SCALE", ov.scalePercent, 30f..220f, "${ov.scalePercent.roundToInt()}%", { sc ->
            onUpdateTextLayer("Scale glyph #$clampedIdx") { l ->
              val map = l.sorcery.perGrapheme.toMutableMap()
              map[clampedIdx] = ov.copy(scalePercent = sc)
              l.copy(sorcery = l.sorcery.copy(perGrapheme = map))
            }
          })
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InkSwatchButton("GLYPH INK", ov.colorArgb ?: textLayer.colorArgb, { showGraphemeColorDialog = true })
            ArmedActionButton("RESET GLYPH", onClick = {
              onUpdateTextLayer("Reset glyph") { l ->
                val map = l.sorcery.perGrapheme.toMutableMap()
                map.remove(clampedIdx)
                l.copy(sorcery = l.sorcery.copy(perGrapheme = map))
              }
            })
          }
        }
      }
    }
  }

  if (showColorDialog && textLayer != null) {
    ArmedColorPickerDialog(
      title = "TYPE INK",
      initialArgb = textLayer.colorArgb,
      palettes = palettes,
      onDismiss = { showColorDialog = false },
      onConfirm = { picked ->
        showColorDialog = false
        onUpdateTextLayer("Text color") { it.copy(colorArgb = picked) }
      },
    )
  }

  if (showGraphemeColorDialog && textLayer != null) {
    val curOv = textLayer.sorcery.perGrapheme[selectedGraphemeIdx] ?: GraphemeOverride()
    ArmedColorPickerDialog(
      title = "GRAPHEME INK",
      initialArgb = curOv.colorArgb ?: textLayer.colorArgb,
      palettes = palettes,
      onDismiss = { showGraphemeColorDialog = false },
      onConfirm = { picked ->
        showGraphemeColorDialog = false
        onUpdateTextLayer("Glyph tint") { l ->
          val map = l.sorcery.perGrapheme.toMutableMap()
          map[selectedGraphemeIdx] = curOv.copy(colorArgb = picked)
          l.copy(sorcery = l.sorcery.copy(perGrapheme = map))
        }
      },
    )
  }

  if (showSavePresetDialog && textLayer != null) {
    AlertDialog(
      onDismissRequest = { showSavePresetDialog = false },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("SAVE SORCERY PRESET", color = ArmedElegancePalette.Ivory) },
      text = { OutlinedTextField(value = presetDraft, onValueChange = { presetDraft = it }, singleLine = true) },
      confirmButton = {
        TextButton(onClick = {
          onSaveSorceryPreset(presetDraft, textLayer.sorcery)
          showSavePresetDialog = false
        }) { Text("SAVE", color = ArmedElegancePalette.Active) }
      },
      dismissButton = {
        TextButton(onClick = { showSavePresetDialog = false }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) }
      },
    )
  }
}
