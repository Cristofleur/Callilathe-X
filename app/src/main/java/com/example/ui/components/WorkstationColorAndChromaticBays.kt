package com.example.ui.components

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.dsp.ChromaticCompositionTools
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.dsp.HarmonyType
import com.example.domain.model.BrandKit
import com.example.domain.model.ChromaticMethod
import com.example.domain.model.ChromaticRule
import com.example.domain.model.ChromaticVariationKind
import com.example.domain.model.CompositionDocument
import com.example.domain.model.GradientStop
import com.example.domain.model.ImageLayer
import com.example.domain.model.PaletteGradientSpec
import com.example.domain.model.LayerItem
import com.example.domain.model.NamedPalette
import com.example.domain.model.NormalizedRect
import com.example.domain.model.SavedChromaticRecipe
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextLayer
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import kotlin.math.roundToInt

private enum class ColorLabSubTab(val label: String) {
  PICKER("PICKER"),
  HARMONY("HARMONY & GRAD"),
  INK("PALETTES"),
  CONTRAST("CONTRAST"),
  AUTHORITY("8-BAND HSL"),
  TONAL("3-WAY"),
  BRAND_KITS("BRAND KITS"),
}

@Composable
fun ColorLabControlBay(
  doc: CompositionDocument,
  palettes: List<NamedPalette>,
  recipes: List<SavedChromaticRecipe>,
  brandKits: List<BrandKit>,
  sampledColorArgb: Int,
  eyedropperActive: Boolean,
  eyedropperSourceOnly: Boolean,
  resolvePreviewBitmap: (String) -> Bitmap?,
  onToggleEyedropper: () -> Unit,
  onToggleEyedropperSourceMode: () -> Unit,
  onSetSampledColor: (Int) -> Unit,
  onApplyInkToSelection: (Int) -> Unit,
  onApplyGradientToSelection: (PaletteGradientSpec) -> Unit,
  onSavePalette: (String, List<Int>) -> Unit,
  onSavePaletteFull: (String, List<Int>, String, List<String>, Set<Int>, PaletteGradientSpec) -> Unit,
  onTogglePaletteSwatchLock: (NamedPalette, Int) -> Unit,
  onReorderPalette: (String, Int) -> Unit,
  onUpdatePaletteMeta: (NamedPalette, String, String, List<String>) -> Unit,
  onDuplicatePalette: (NamedPalette) -> Unit,
  onDeletePalette: (String) -> Unit,
  onApplyPaletteSelective: (NamedPalette, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
  onImportPalettesPayload: (String) -> Unit,
  onTriggerExportPalettesFile: () -> Unit,
  onTriggerImportPalettesFile: () -> Unit,
  onSaveRecipe: (String, com.example.domain.model.ChromaticAuthorityState) -> Unit,
  onApplyBrandKit: (BrandKit) -> Unit,
  onSaveBrandKit: (String, String?, String, List<Int>) -> Unit,
  onUpdateImageLayer: (String, (ImageLayer) -> ImageLayer) -> Unit,
) {
  var tab by remember { mutableStateOf(ColorLabSubTab.PICKER) }
  var selectedBandIdx by remember { mutableIntStateOf(0) }
  var harmonyType by remember { mutableStateOf(HarmonyType.COMPLEMENTARY) }
  var harmonyCount by remember { mutableIntStateOf(5) }
  var variationKind by remember { mutableStateOf(ChromaticVariationKind.TINT) }
  var extractCount by remember { mutableIntStateOf(7) }
  var extractedColors by remember(doc.selectedLayerId) { mutableStateOf<List<Int>>(emptyList()) }

  // Manual editable palette builder with swatch locking
  var draftSwatches by remember { mutableStateOf(listOf(0xFF100D14.toInt(), 0xFFC00065.toInt(), 0xFFE7D7B5.toInt(), 0xFF4C23E6.toInt())) }
  var draftLocked by remember { mutableStateOf<Set<Int>>(emptySet()) }
  var colorwayStep by remember { mutableIntStateOf(0) }
  var draftGradient by remember {
    mutableStateOf(
      PaletteGradientSpec(
        stops = listOf(GradientStop(0f, 0xFF100D14.toInt()), GradientStop(0.5f, 0xFFC00065.toInt()), GradientStop(1f, 0xFFE7D7B5.toInt())),
        angleDeg = 0f,
      ),
    )
  }
  var selectedStopIdx by remember { mutableIntStateOf(0) }

  var showPickInkDialog by remember { mutableStateOf<String?>(null) }
  var showSavePaletteDialog by remember { mutableStateOf(false) }
  var paletteNameDraft by remember { mutableStateOf("Atelier Composition") }
  var paletteCollectionDraft by remember { mutableStateOf("Atelier") }
  var paletteTagsDraft by remember { mutableStateOf("editorial, e01") }
  var showSaveRecipeDialog by remember { mutableStateOf(false) }
  var recipeDraft by remember { mutableStateOf("Obsidian Grade") }
  var showSaveKitDialog by remember { mutableStateOf(false) }
  var kitDraft by remember { mutableStateOf("Armed Identity Kit") }

  val imgLayer = doc.selectedLayer as? ImageLayer
  val harmonySwatches = remember(sampledColorArgb, harmonyType, harmonyCount) {
    ColorLabEngine.generateHarmony(sampledColorArgb, harmonyType, harmonyCount)
  }
  val variationSwatches = remember(sampledColorArgb, variationKind) {
    ChromaticCompositionTools.generateVariations(sampledColorArgb, variationKind, 7)
  }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ColorLabSubTab.entries.forEach { st ->
        ArmedActionButton(label = st.label, selected = tab == st, onClick = { tab = st })
      }
    }

    // Top eyedropper (dual-source) + sampled swatch + apply bar
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ArmedActionButton(
        label = if (eyedropperActive) "TAP STAGE..." else "EYEDROPPER",
        selected = eyedropperActive,
        accent = eyedropperActive,
        onClick = onToggleEyedropper,
        testTag = "colorlab_eyedropper_button",
      )
      ArmedActionButton(
        label = if (eyedropperSourceOnly) "SRC: RAW IMG" else "SRC: COMP",
        selected = eyedropperSourceOnly,
        onClick = onToggleEyedropperSourceMode,
      )
      InkSwatchButton("ACTIVE INK", sampledColorArgb, { showPickInkDialog = "active" })
      ArmedActionButton("APPLY INK", onClick = { onApplyInkToSelection(sampledColorArgb) }, enabled = doc.selectedLayer != null)
    }

    when (tab) {
      ColorLabSubTab.PICKER -> {
        FullColorComposerPanel(
          colorArgb = sampledColorArgb,
          onColorChange = onSetSampledColor,
          backgroundReferenceArgb = doc.backgroundColorArgb,
          showWheelAndField = true,
          allowAlpha = true,
        )

        SectionLabel("VARIATIONS (${variationKind.label.uppercase()})")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ChromaticVariationKind.entries.forEach { k ->
            ArmedActionButton(k.label.uppercase(), selected = variationKind == k, onClick = { variationKind = k })
          }
          ArmedActionButton("+ TO BUILDER", onClick = {
            if (draftSwatches.size < 24) draftSwatches = draftSwatches + sampledColorArgb
          })
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          variationSwatches.forEach { argb ->
            Box(
              modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable { onSetSampledColor(argb) },
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier.size(32.dp).background(Color(argb), RoundedCornerShape(3.dp)).border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp)),
              )
            }
          }
        }
      }

      ColorLabSubTab.HARMONY -> {
        SectionLabel("HARMONY (${harmonyType.label.uppercase()} · $harmonyCount INKS)")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          HarmonyType.entries.forEach { ht ->
            ArmedActionButton(ht.label.uppercase(), selected = harmonyType == ht, onClick = { harmonyType = ht })
          }
        }
        ParameterSliderRow("SWATCH COUNT", harmonyCount.toFloat(), 2f..12f, "$harmonyCount", { harmonyCount = it.roundToInt() })

        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          harmonySwatches.forEach { argb ->
            Box(
              modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable { onSetSampledColor(argb) },
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier = Modifier.size(34.dp).background(Color(argb), RoundedCornerShape(3.dp)).border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp)),
              )
            }
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton("LOAD TO BUILDER", onClick = {
            draftSwatches = harmonySwatches
            draftLocked = emptySet()
            draftGradient = ChromaticCompositionTools.buildGradientFromPalette(harmonySwatches, draftGradient.angleDeg)
          })
          if (imgLayer != null) {
            ArmedActionButton("EXTRACT $extractCount", accent = true, onClick = {
              val bmp = resolvePreviewBitmap(imgLayer.assetSha256)
              if (bmp != null) {
                extractedColors = ColorLabEngine.extractPalette(bmp, extractCount)
                if (extractedColors.isNotEmpty()) {
                  draftSwatches = extractedColors
                  draftLocked = emptySet()
                }
              }
            })
          }
        }

        if (imgLayer != null) {
          ParameterSliderRow("EXTRACT COUNT", extractCount.toFloat(), 3f..12f, "$extractCount", { extractCount = it.roundToInt() })
        }

        if (extractedColors.isNotEmpty()) {
          SectionLabel("EXTRACTED IMAGE PALETTE")
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            extractedColors.forEach { argb ->
              Box(
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).clickable { onSetSampledColor(argb) },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier.size(32.dp).background(Color(argb), RoundedCornerShape(3.dp)).border(1.dp, ArmedElegancePalette.Poison, RoundedCornerShape(3.dp)),
                )
              }
            }
          }
        }

        SectionLabel("MANUAL BUILDER (${draftSwatches.size} SWATCHES · TAP LOCK)")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          draftSwatches.forEachIndexed { idx, argb ->
            val locked = idx in draftLocked
            Box(
              modifier =
                Modifier
                  .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                  .clickable {
                    onSetSampledColor(argb)
                    draftLocked = if (locked) draftLocked - idx else draftLocked + idx
                  },
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier =
                  Modifier
                    .size(34.dp)
                    .background(Color(argb), RoundedCornerShape(3.dp))
                    .border(if (locked) 2.dp else 1.dp, if (locked) ArmedElegancePalette.Poison else ArmedElegancePalette.Line, RoundedCornerShape(3.dp)),
                contentAlignment = Alignment.BottomEnd,
              ) {
                if (locked) {
                  Text("L", fontFamily = DmMonoFamily, fontSize = 8.sp, color = ArmedElegancePalette.Poison, modifier = Modifier.background(ArmedElegancePalette.Noir.copy(alpha = 0.8f)).padding(horizontal = 2.dp))
                }
              }
            }
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton("+ ADD INK", onClick = { if (draftSwatches.size < 24) draftSwatches = draftSwatches + sampledColorArgb })
          ArmedActionButton("- REMOVE", enabled = draftSwatches.size > 1, onClick = {
            val next = draftSwatches.dropLast(1)
            draftSwatches = next
            draftLocked = draftLocked.filter { it in next.indices }.toSet()
          })
          ArmedActionButton("COLORWAY SHIFT", onClick = {
            colorwayStep++
            draftSwatches = ChromaticCompositionTools.generateColorwayVariant(draftSwatches, draftLocked, variantStep = 1, hueShiftDeg = 18f)
          })
          ArmedActionButton("SAVE PALETTE", accent = true, onClick = { showSavePaletteDialog = true })
        }

        SectionLabel("GRADIENT CONSTRUCTOR (${draftGradient.stops.size} STOPS)")
        GradientBarCanvas(
          gradient = draftGradient,
          selectedStopIndex = selectedStopIdx,
          onSelectStop = { selectedStopIdx = it },
          onMoveStop = { idx, pos ->
            val updated = draftGradient.stops.mapIndexed { i, s -> if (i == idx) s.copy(position = pos) else s }
            draftGradient = draftGradient.copy(stops = updated)
          },
        )
        ParameterSliderRow("GRADIENT ANGLE", draftGradient.angleDeg, 0f..360f, "${draftGradient.angleDeg.roundToInt()}°", {
          draftGradient = draftGradient.copy(angleDeg = it)
        })
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton("+ STOP", enabled = draftGradient.stops.size < 8, onClick = {
            val stops = draftGradient.stops + GradientStop(0.5f, sampledColorArgb)
            draftGradient = draftGradient.copy(stops = stops)
            selectedStopIdx = stops.lastIndex
          })
          ArmedActionButton("STOP = ACTIVE", enabled = selectedStopIdx in draftGradient.stops.indices, onClick = {
            draftGradient = draftGradient.copy(stops = draftGradient.stops.mapIndexed { i, s -> if (i == selectedStopIdx) s.copy(colorArgb = sampledColorArgb) else s })
          })
          ArmedActionButton("- STOP", enabled = draftGradient.stops.size > 2, onClick = {
            val target = selectedStopIdx.coerceIn(0, draftGradient.stops.lastIndex)
            draftGradient = draftGradient.copy(stops = draftGradient.stops.filterIndexed { i, _ -> i != target })
            selectedStopIdx = (target - 1).coerceAtLeast(0)
          })
          ArmedActionButton("FROM BUILDER", onClick = {
            draftGradient = ChromaticCompositionTools.buildGradientFromPalette(draftSwatches.take(6), draftGradient.angleDeg)
            selectedStopIdx = 0
          })
          ArmedActionButton("APPLY GRAD", accent = true, enabled = doc.selectedLayer != null, onClick = {
            onApplyGradientToSelection(draftGradient)
          })
        }
      }

      ColorLabSubTab.INK -> {
        PaletteLibraryPanel(
          palettes = palettes,
          onPickSwatch = { argb -> onSetSampledColor(argb) },
          onToggleSwatchLock = onTogglePaletteSwatchLock,
          onReorderPalette = onReorderPalette,
          onSavePaletteMeta = onUpdatePaletteMeta,
          onDuplicatePalette = onDuplicatePalette,
          onDeletePalette = onDeletePalette,
          onApplyPaletteSelective = onApplyPaletteSelective,
          onImportPayload = onImportPalettesPayload,
          onTriggerExportFile = onTriggerExportPalettesFile,
          onTriggerImportFile = onTriggerImportPalettesFile,
        )
      }

      ColorLabSubTab.CONTRAST -> {
        ContrastInspectorPanel(
          sampledColorArgb = sampledColorArgb,
          documentBgArgb = doc.backgroundColorArgb,
          palettes = palettes,
          onPickInk = onSetSampledColor,
        )
      }

      ColorLabSubTab.AUTHORITY -> {
        if (imgLayer == null) {
          Text("Select an image layer for 8-band HSL Chromatic Authority.", color = ArmedElegancePalette.Platinum, fontFamily = DmSansFamily, fontSize = 13.sp)
        } else {
          val auth = imgLayer.chromaticAuthority
          val bands = auth.bands
          val band = bands[selectedBandIdx.coerceIn(0, bands.lastIndex)]
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            bands.forEachIndexed { i, b ->
              ArmedActionButton(b.name.uppercase(), selected = selectedBandIdx == i, onClick = { selectedBandIdx = i })
            }
          }
          var hShift by remember(imgLayer.id, selectedBandIdx, band.hueShift) { mutableFloatStateOf(band.hueShift) }
          var sShift by remember(imgLayer.id, selectedBandIdx, band.satShift) { mutableFloatStateOf(band.satShift) }
          var lShift by remember(imgLayer.id, selectedBandIdx, band.lumShift) { mutableFloatStateOf(band.lumShift) }
          ParameterSliderRow("${band.name.uppercase()} HUE", hShift, -60f..60f, "${hShift.roundToInt()}°", { hShift = it }, {
            onUpdateImageLayer("HSL ${band.name} Hue") { l ->
              val updated = l.chromaticAuthority.bands.mapIndexed { idx, b -> if (idx == selectedBandIdx) b.copy(hueShift = hShift) else b }
              l.copy(chromaticAuthority = l.chromaticAuthority.copy(bands = updated))
            }
          })
          ParameterSliderRow("${band.name.uppercase()} SATURATION", sShift, -100f..100f, "${sShift.roundToInt()}%", { sShift = it }, {
            onUpdateImageLayer("HSL ${band.name} Sat") { l ->
              val updated = l.chromaticAuthority.bands.mapIndexed { idx, b -> if (idx == selectedBandIdx) b.copy(satShift = sShift) else b }
              l.copy(chromaticAuthority = l.chromaticAuthority.copy(bands = updated))
            }
          })
          ParameterSliderRow("${band.name.uppercase()} LUMINANCE", lShift, -100f..100f, "${lShift.roundToInt()}%", { lShift = it }, {
            onUpdateImageLayer("HSL ${band.name} Lum") { l ->
              val updated = l.chromaticAuthority.bands.mapIndexed { idx, b -> if (idx == selectedBandIdx) b.copy(lumShift = lShift) else b }
              l.copy(chromaticAuthority = l.chromaticAuthority.copy(bands = updated))
            }
          })
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ArmedActionButton("SAVE RECIPE", accent = true, onClick = { showSaveRecipeDialog = true })
            recipes.forEach { r ->
              ArmedActionButton(r.name, onClick = {
                onUpdateImageLayer("Apply recipe: ${r.name}") { it.copy(chromaticAuthority = r.authorityState) }
              })
            }
          }
        }
      }

      ColorLabSubTab.TONAL -> {
        if (imgLayer == null) {
          Text("Select an image layer for 3-way Shadow / Midtone / Highlight grading.", color = ArmedElegancePalette.Platinum, fontFamily = DmSansFamily, fontSize = 13.sp)
        } else {
          val auth = imgLayer.chromaticAuthority
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InkSwatchButton("SHADOW INK", auth.shadowInk.inkArgb, { showPickInkDialog = "shadow" })
            InkSwatchButton("MIDTONE INK", auth.midtoneInk.inkArgb, { showPickInkDialog = "midtone" })
            InkSwatchButton("HIGHLIGHT INK", auth.highlightInk.inkArgb, { showPickInkDialog = "highlight" })
          }
          var shAmt by remember(imgLayer.id, auth.shadowInk.amount) { mutableFloatStateOf(auth.shadowInk.amount) }
          var mdAmt by remember(imgLayer.id, auth.midtoneInk.amount) { mutableFloatStateOf(auth.midtoneInk.amount) }
          var hiAmt by remember(imgLayer.id, auth.highlightInk.amount) { mutableFloatStateOf(auth.highlightInk.amount) }
          ParameterSliderRow("SHADOW MIX", shAmt, 0f..100f, "${shAmt.roundToInt()}%", { shAmt = it }, {
            onUpdateImageLayer("Shadow ink") { it.copy(chromaticAuthority = it.chromaticAuthority.copy(shadowInk = it.chromaticAuthority.shadowInk.copy(amount = shAmt))) }
          })
          ParameterSliderRow("MIDTONE MIX", mdAmt, 0f..100f, "${mdAmt.roundToInt()}%", { mdAmt = it }, {
            onUpdateImageLayer("Midtone ink") { it.copy(chromaticAuthority = it.chromaticAuthority.copy(midtoneInk = it.chromaticAuthority.midtoneInk.copy(amount = mdAmt))) }
          })
          ParameterSliderRow("HIGHLIGHT MIX", hiAmt, 0f..100f, "${hiAmt.roundToInt()}%", { hiAmt = it }, {
            onUpdateImageLayer("Highlight ink") { it.copy(chromaticAuthority = it.chromaticAuthority.copy(highlightInk = it.chromaticAuthority.highlightInk.copy(amount = hiAmt))) }
          })
        }
      }

      ColorLabSubTab.BRAND_KITS -> {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton("+ SAVE CURRENT AS KIT", accent = true, onClick = { showSaveKitDialog = true })
        }
        if (brandKits.isEmpty()) {
          Text("Save your active font + Harmony/Atelier colors as a reusable Brand Kit.", fontFamily = DmSansFamily, fontSize = 12.sp, color = ArmedElegancePalette.Platinum)
        } else {
          brandKits.forEach { kit ->
            Surface(
              onClick = { onApplyBrandKit(kit) },
              shape = RoundedCornerShape(3.dp),
              color = ArmedElegancePalette.PanelElevated,
              border = BorderStroke(1.dp, ArmedElegancePalette.Line),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(kit.name, fontFamily = DmSansFamily, fontSize = 13.sp, color = ArmedElegancePalette.Ivory)
                  Text(kit.fontDisplayName, fontFamily = DmMonoFamily, fontSize = 10.sp, color = ArmedElegancePalette.Platinum)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  kit.colorsArgb.take(5).forEach { c ->
                    Box(modifier = Modifier.size(18.dp).background(Color(c), RoundedCornerShape(2.dp)))
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  showPickInkDialog?.let { target ->
    val init =
      when (target) {
        "shadow" -> imgLayer?.chromaticAuthority?.shadowInk?.inkArgb ?: sampledColorArgb
        "midtone" -> imgLayer?.chromaticAuthority?.midtoneInk?.inkArgb ?: sampledColorArgb
        "highlight" -> imgLayer?.chromaticAuthority?.highlightInk?.inkArgb ?: sampledColorArgb
        else -> sampledColorArgb
      }
    ArmedColorPickerDialog(
      title = "PICK INK",
      initialArgb = init,
      palettes = palettes,
      onDismiss = { showPickInkDialog = null },
      onConfirm = { picked ->
        showPickInkDialog = null
        when (target) {
          "active" -> onSetSampledColor(picked)
          "shadow" -> onUpdateImageLayer("Shadow ink") { it.copy(chromaticAuthority = it.chromaticAuthority.copy(shadowInk = it.chromaticAuthority.shadowInk.copy(inkArgb = picked, amount = it.chromaticAuthority.shadowInk.amount.coerceAtLeast(35f)))) }
          "midtone" -> onUpdateImageLayer("Midtone ink") { it.copy(chromaticAuthority = it.chromaticAuthority.copy(midtoneInk = it.chromaticAuthority.midtoneInk.copy(inkArgb = picked, amount = it.chromaticAuthority.midtoneInk.amount.coerceAtLeast(35f)))) }
          "highlight" -> onUpdateImageLayer("Highlight ink") { it.copy(chromaticAuthority = it.chromaticAuthority.copy(highlightInk = it.chromaticAuthority.highlightInk.copy(inkArgb = picked, amount = it.chromaticAuthority.highlightInk.amount.coerceAtLeast(35f)))) }
        }
      },
    )
  }

  if (showSavePaletteDialog) {
    AlertDialog(
      onDismissRequest = { showSavePaletteDialog = false },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("SAVE PALETTE", color = ArmedElegancePalette.Ivory) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = paletteNameDraft, onValueChange = { paletteNameDraft = it }, singleLine = true, label = { Text("Palette Name") })
          OutlinedTextField(value = paletteCollectionDraft, onValueChange = { paletteCollectionDraft = it }, singleLine = true, label = { Text("Collection") })
          OutlinedTextField(value = paletteTagsDraft, onValueChange = { paletteTagsDraft = it }, singleLine = true, label = { Text("Tags (comma separated)") })
        }
      },
      confirmButton = {
        TextButton(onClick = {
          val tags = paletteTagsDraft.split(",").map { it.trim() }.filter { it.isNotEmpty() }
          onSavePaletteFull(paletteNameDraft, draftSwatches, paletteCollectionDraft, tags, draftLocked, draftGradient)
          showSavePaletteDialog = false
        }) { Text("SAVE", color = ArmedElegancePalette.Active) }
      },
      dismissButton = { TextButton(onClick = { showSavePaletteDialog = false }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) } },
    )
  }

  if (showSaveRecipeDialog && imgLayer != null) {
    AlertDialog(
      onDismissRequest = { showSaveRecipeDialog = false },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("SAVE CHROMATIC RECIPE", color = ArmedElegancePalette.Ivory) },
      text = { OutlinedTextField(value = recipeDraft, onValueChange = { recipeDraft = it }, singleLine = true) },
      confirmButton = {
        TextButton(onClick = {
          onSaveRecipe(recipeDraft, imgLayer.chromaticAuthority)
          showSaveRecipeDialog = false
        }) { Text("SAVE", color = ArmedElegancePalette.Active) }
      },
      dismissButton = { TextButton(onClick = { showSaveRecipeDialog = false }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) } },
    )
  }

  if (showSaveKitDialog) {
    val activeText = doc.selectedLayer as? TextLayer
    AlertDialog(
      onDismissRequest = { showSaveKitDialog = false },
      containerColor = ArmedElegancePalette.Panel,
      title = { Text("SAVE BRAND KIT", color = ArmedElegancePalette.Ivory) },
      text = { OutlinedTextField(value = kitDraft, onValueChange = { kitDraft = it }, singleLine = true) },
      confirmButton = {
        TextButton(onClick = {
          val cols = (listOf(sampledColorArgb) + draftSwatches).distinct().take(6)
          onSaveBrandKit(kitDraft, activeText?.fontSha256, activeText?.fontDisplayName ?: "Bodoni Moda Italic", cols)
          showSaveKitDialog = false
        }) { Text("SAVE", color = ArmedElegancePalette.Active) }
      },
      dismissButton = { TextButton(onClick = { showSaveKitDialog = false }) { Text("CANCEL", color = ArmedElegancePalette.Platinum) } },
    )
  }
}

@Composable
fun ChromaticIsolationControlBay(
  doc: CompositionDocument,
  palettes: List<NamedPalette>,
  eyedropperActive: Boolean,
  sampledColorArgb: Int,
  onToggleEyedropper: () -> Unit,
  onUpdateImageLayer: (String, (ImageLayer) -> ImageLayer) -> Unit,
) {
  val imgLayer = doc.selectedLayer as? ImageLayer
  var selectedRuleIndex by remember { mutableIntStateOf(0) }
  var colorDialogTarget by remember { mutableStateOf<String?>(null) }

  if (imgLayer == null) {
    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
      Text("Select an image layer to apply Chromatic Isolation & Edge-Cut.", color = ArmedElegancePalette.Platinum, fontFamily = DmSansFamily)
    }
    return
  }

  val rules = imgLayer.chromaticRules
  val activeRule = rules.getOrNull(selectedRuleIndex.coerceIn(0, (rules.size - 1).coerceAtLeast(0)))

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("+ ADD RULE", accent = true, onClick = {
        val newRule = ChromaticRule(sourceArgb = sampledColorArgb, targetArgb = 0xFFC00065.toInt())
        onUpdateImageLayer("Add chromatic rule") { l -> l.copy(chromaticRules = l.chromaticRules + newRule) }
        selectedRuleIndex = rules.size
      }, testTag = "chromatic_add_rule")
      ArmedActionButton(
        label = if (eyedropperActive) "TAP STAGE..." else "SAMPLE SOURCE",
        selected = eyedropperActive,
        onClick = onToggleEyedropper,
      )
      ArmedActionButton(
        label = if (imgLayer.edgeCutTolerance != null) "EDGE-CUT: ${imgLayer.edgeCutTolerance!!.roundToInt()}" else "EDGE-CUT OFF",
        selected = imgLayer.edgeCutTolerance != null,
        onClick = {
          onUpdateImageLayer("Toggle edge-cut") { l ->
            l.copy(edgeCutTolerance = if (l.edgeCutTolerance == null) 38f else null)
          }
        },
      )
    }

    if (imgLayer.edgeCutTolerance != null) {
      var edgeTol by remember(imgLayer.id, imgLayer.edgeCutTolerance) { mutableFloatStateOf(imgLayer.edgeCutTolerance ?: 38f) }
      ParameterSliderRow("EDGE-CUT TOLERANCE", edgeTol, 4f..140f, "${edgeTol.roundToInt()}", { edgeTol = it }, {
        onUpdateImageLayer("Edge-cut tolerance") { it.copy(edgeCutTolerance = edgeTol) }
      })
    }

    if (rules.isNotEmpty()) {
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        rules.forEachIndexed { idx, r ->
          ArmedActionButton("RULE ${idx + 1}", selected = idx == selectedRuleIndex, onClick = { selectedRuleIndex = idx })
        }
      }
    }

    if (activeRule != null) {
      val idx = selectedRuleIndex.coerceIn(0, rules.lastIndex)
      fun replaceRule(updated: ChromaticRule, label: String) {
        onUpdateImageLayer(label) { l ->
          l.copy(chromaticRules = l.chromaticRules.mapIndexed { i, r -> if (i == idx) updated else r })
        }
      }

      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InkSwatchButton("SOURCE", activeRule.sourceArgb, { colorDialogTarget = "source" })
        InkSwatchButton("TARGET", activeRule.targetArgb, { colorDialogTarget = "target" })
        ArmedActionButton("SET SAMPLE", onClick = { replaceRule(activeRule.copy(sourceArgb = sampledColorArgb), "Update rule source") })
        ArmedActionButton("DELETE", onClick = {
          onUpdateImageLayer("Delete rule") { l -> l.copy(chromaticRules = l.chromaticRules.filterIndexed { i, _ -> i != idx }) }
          selectedRuleIndex = (idx - 1).coerceAtLeast(0)
        })
      }

      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ChromaticMethod.entries.forEach { m ->
          ArmedActionButton(m.label.uppercase(), selected = activeRule.method == m, onClick = {
            replaceRule(activeRule.copy(method = m), "Rule method")
          })
        }
      }

      var tol by remember(activeRule.id, activeRule.tolerance) { mutableFloatStateOf(activeRule.tolerance) }
      var soft by remember(activeRule.id, activeRule.softness) { mutableFloatStateOf(activeRule.softness) }
      var str by remember(activeRule.id, activeRule.strength) { mutableFloatStateOf(activeRule.strength) }
      ParameterSliderRow("TOLERANCE", tol, 5f..180f, "${tol.roundToInt()}", { tol = it }, { replaceRule(activeRule.copy(tolerance = tol), "Rule tolerance") })
      ParameterSliderRow("SOFTNESS", soft, 0f..120f, "${soft.roundToInt()}", { soft = it }, { replaceRule(activeRule.copy(softness = soft), "Rule softness") })
      ParameterSliderRow("STRENGTH", str, 0f..100f, "${str.roundToInt()}%", { str = it }, { replaceRule(activeRule.copy(strength = str), "Rule strength") })

      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ArmedActionButton(
          label = if (activeRule.region == null) "REGION: FULL" else "REGION: BOX ON",
          selected = activeRule.region != null,
          onClick = {
            replaceRule(
              activeRule.copy(region = if (activeRule.region == null) NormalizedRect(0.15f, 0.15f, 0.85f, 0.85f) else null),
              "Toggle region box",
            )
          },
        )
      }
      activeRule.region?.let { reg ->
        var l by remember(activeRule.id, reg.left) { mutableFloatStateOf(reg.left * 100f) }
        var r by remember(activeRule.id, reg.right) { mutableFloatStateOf(reg.right * 100f) }
        var t by remember(activeRule.id, reg.top) { mutableFloatStateOf(reg.top * 100f) }
        var b by remember(activeRule.id, reg.bottom) { mutableFloatStateOf(reg.bottom * 100f) }
        ParameterSliderRow("REGION LEFT", l, 0f..90f, "${l.roundToInt()}%", { l = it }, { replaceRule(activeRule.copy(region = reg.copy(left = l / 100f).clamped()), "Region box") })
        ParameterSliderRow("REGION RIGHT", r, 10f..100f, "${r.roundToInt()}%", { r = it }, { replaceRule(activeRule.copy(region = reg.copy(right = r / 100f).clamped()), "Region box") })
        ParameterSliderRow("REGION TOP", t, 0f..90f, "${t.roundToInt()}%", { t = it }, { replaceRule(activeRule.copy(region = reg.copy(top = t / 100f).clamped()), "Region box") })
        ParameterSliderRow("REGION BOTTOM", b, 10f..100f, "${b.roundToInt()}%", { b = it }, { replaceRule(activeRule.copy(region = reg.copy(bottom = b / 100f).clamped()), "Region box") })
      }
    }
  }

  colorDialogTarget?.let { target ->
    if (activeRule != null) {
      val idx = selectedRuleIndex.coerceIn(0, rules.lastIndex)
      ArmedColorPickerDialog(
        title = if (target == "source") "SOURCE CHROMATIC KEY" else "TARGET INK",
        initialArgb = if (target == "source") activeRule.sourceArgb else activeRule.targetArgb,
        palettes = palettes,
        onDismiss = { colorDialogTarget = null },
        onConfirm = { picked ->
          colorDialogTarget = null
          val nextRule = if (target == "source") activeRule.copy(sourceArgb = picked) else activeRule.copy(targetArgb = picked)
          onUpdateImageLayer("Rule color") { l ->
            l.copy(chromaticRules = l.chromaticRules.mapIndexed { i, r -> if (i == idx) nextRule else r })
          }
        },
      )
    }
  }
}
