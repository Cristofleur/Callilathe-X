package com.example.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.dsp.DarkroomEngine
import com.example.domain.dsp.HistogramData
import com.example.domain.model.CompositionDocument
import com.example.domain.model.CurvePoint
import com.example.domain.model.ImageLayer
import com.example.domain.model.LocalGradientMask
import com.example.domain.model.MaskOp
import com.example.domain.model.MaterialEffectType
import com.example.domain.model.NamedPalette
import com.example.domain.model.NormalizedPoint
import com.example.domain.model.OpticalGradeState
import com.example.domain.render.CompositionRenderer
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class DarkroomSubTab(val label: String) {
  PRESETS("PRESETS"),
  LIGHT("LIGHT"),
  COLOR("COLOR"),
  CURVES("CURVES"),
  DETAIL("DETAIL"),
  LUT_MASK("LUT & MASK"),
}

private enum class CurveChannel(val label: String, val color: Color) {
  MASTER("MASTER", ArmedElegancePalette.Ivory),
  RED("RED", Color(0xFFE85D75)),
  GREEN("GREEN", Color(0xFF66C875)),
  BLUE("BLUE", Color(0xFF5A8DEE)),
}

@Composable
fun DarkroomControlBay(
  doc: CompositionDocument,
  palettes: List<NamedPalette>,
  beforeAfterRaw: Boolean,
  resolvePreviewBitmap: (String) -> Bitmap?,
  onToggleBeforeAfter: () -> Unit,
  onUpdateImageLayer: (String, (ImageLayer) -> ImageLayer) -> Unit,
) {
  val context = LocalContext.current
  val imgLayer = doc.selectedLayer as? ImageLayer
  var subTab by remember { mutableStateOf(DarkroomSubTab.LIGHT) }
  var curveChannel by remember { mutableStateOf(CurveChannel.MASTER) }
  var colorDialogTarget by remember { mutableStateOf<String?>(null) }
  var histogram by remember { mutableStateOf(HistogramData(IntArray(64), IntArray(64), IntArray(64), IntArray(64), 0f, 0f)) }

  if (imgLayer == null) {
    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
      Text("Select an image layer to enter the Optical Darkroom.", color = ArmedElegancePalette.Platinum, fontFamily = DmSansFamily)
    }
    return
  }

  val opt = imgLayer.opticalGrade

  fun updateOpt(label: String, block: (OpticalGradeState) -> OpticalGradeState) {
    onUpdateImageLayer(label) { l -> l.copy(opticalGrade = block(l.opticalGrade)) }
  }

  LaunchedEffect(imgLayer.id, imgLayer.opticalGrade, imgLayer.chromaticAuthority, imgLayer.chromaticRules, imgLayer.materialTreatment) {
    withContext(Dispatchers.Default) {
      val src = resolvePreviewBitmap(imgLayer.assetSha256)
      if (src != null && !src.isRecycled) {
        val processed = CompositionRenderer.processImageBitmap(imgLayer, src, useCache = true)
        histogram = DarkroomEngine.computeHistogram(processed)
      }
    }
  }

  val cubeLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
        val parsed = raw?.let { DarkroomEngine.parseCubeLut(it) }
        if (parsed != null) {
          val (lutSize, flatRgb) = parsed
          val lutName = uri.lastPathSegment?.substringAfterLast('/')?.take(32) ?: "3D LUT"
          onUpdateImageLayer("Load LUT $lutName") { l ->
            l.copy(
              opticalGrade =
                l.opticalGrade.copy(
                  lutName = lutName,
                  lutSize = lutSize,
                  lutDataFlatRgb = flatRgb,
                  lutMix = 100f,
                ),
            )
          }
        }
      }
    }

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
      DarkroomSubTab.entries.forEach { st ->
        ArmedActionButton(label = st.label, selected = subTab == st, onClick = { subTab = st })
      }
      ArmedActionButton(
        label = if (beforeAfterRaw) "SHOW GRADED" else "BEFORE / RAW",
        selected = beforeAfterRaw,
        accent = beforeAfterRaw,
        onClick = onToggleBeforeAfter,
        testTag = "darkroom_before_after_button",
      )
    }

    RgbHistogramCanvas(histogram = histogram)

    when (subTab) {
      DarkroomSubTab.PRESETS -> {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          DarkroomEngine.BUILT_IN_PRESETS.forEach { preset ->
            ArmedActionButton(preset.name.uppercase(), onClick = {
              updateOpt("Preset: ${preset.name}") { preset.grade }
            })
          }
          ArmedActionButton("RESET ALL", onClick = { updateOpt("Reset Darkroom") { OpticalGradeState() } })
        }
      }

      DarkroomSubTab.LIGHT -> {
        var exp by remember(imgLayer.id, opt.exposure) { mutableFloatStateOf(opt.exposure) }
        var con by remember(imgLayer.id, opt.contrast) { mutableFloatStateOf(opt.contrast) }
        var hi by remember(imgLayer.id, opt.highlights) { mutableFloatStateOf(opt.highlights) }
        var sh by remember(imgLayer.id, opt.shadows) { mutableFloatStateOf(opt.shadows) }
        var wh by remember(imgLayer.id, opt.whites) { mutableFloatStateOf(opt.whites) }
        var bl by remember(imgLayer.id, opt.blacks) { mutableFloatStateOf(opt.blacks) }
        var dehaze by remember(imgLayer.id, opt.dehaze) { mutableFloatStateOf(opt.dehaze) }

        ParameterSliderRow("EXPOSURE", exp, -200f..200f, "${exp.roundToInt()}", { exp = it }, { updateOpt("Exposure") { it.copy(exposure = exp) } }, { updateOpt("Reset Exposure") { it.copy(exposure = 0f) } })
        ParameterSliderRow("CONTRAST", con, -100f..100f, "${con.roundToInt()}", { con = it }, { updateOpt("Contrast") { it.copy(contrast = con) } }, { updateOpt("Reset Contrast") { it.copy(contrast = 0f) } })
        ParameterSliderRow("HIGHLIGHTS", hi, -100f..100f, "${hi.roundToInt()}", { hi = it }, { updateOpt("Highlights") { it.copy(highlights = hi) } })
        ParameterSliderRow("SHADOWS", sh, -100f..100f, "${sh.roundToInt()}", { sh = it }, { updateOpt("Shadows") { it.copy(shadows = sh) } })
        ParameterSliderRow("WHITES", wh, -100f..100f, "${wh.roundToInt()}", { wh = it }, { updateOpt("Whites") { it.copy(whites = wh) } })
        ParameterSliderRow("BLACKS", bl, -100f..100f, "${bl.roundToInt()}", { bl = it }, { updateOpt("Blacks") { it.copy(blacks = bl) } })
        ParameterSliderRow("DEHAZE", dehaze, -100f..100f, "${dehaze.roundToInt()}", { dehaze = it }, { updateOpt("Dehaze") { it.copy(dehaze = dehaze) } })
      }

      DarkroomSubTab.COLOR -> {
        var temp by remember(imgLayer.id, opt.temperature) { mutableFloatStateOf(opt.temperature) }
        var tint by remember(imgLayer.id, opt.tint) { mutableFloatStateOf(opt.tint) }
        var vib by remember(imgLayer.id, opt.vibrance) { mutableFloatStateOf(opt.vibrance) }
        var sat by remember(imgLayer.id, opt.saturation) { mutableFloatStateOf(opt.saturation) }
        var gMix by remember(imgLayer.id, opt.gradientMapMix) { mutableFloatStateOf(opt.gradientMapMix) }
        var ht by remember(imgLayer.id, opt.halftone) { mutableFloatStateOf(opt.halftone) }
        var thresh by remember(imgLayer.id, opt.threshold) { mutableFloatStateOf(opt.threshold) }

        ParameterSliderRow("TEMPERATURE", temp, -100f..100f, "${temp.roundToInt()}", { temp = it }, { updateOpt("Temperature") { it.copy(temperature = temp) } })
        ParameterSliderRow("TINT", tint, -100f..100f, "${tint.roundToInt()}", { tint = it }, { updateOpt("Tint") { it.copy(tint = tint) } })
        ParameterSliderRow("VIBRANCE", vib, -100f..100f, "${vib.roundToInt()}", { vib = it }, { updateOpt("Vibrance") { it.copy(vibrance = vib) } })
        ParameterSliderRow("SATURATION", sat, -100f..100f, "${sat.roundToInt()}", { sat = it }, { updateOpt("Saturation") { it.copy(saturation = sat) } })

        SectionLabel("3-INK GRADIENT MAP")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          InkSwatchButton("DARK", opt.darkArgb, { colorDialogTarget = "gradDark" })
          InkSwatchButton("MID", opt.midArgb, { colorDialogTarget = "gradMid" })
          InkSwatchButton("LIGHT", opt.lightArgb, { colorDialogTarget = "gradLight" })
        }
        ParameterSliderRow("GRADIENT MAP MIX", gMix, 0f..100f, "${gMix.roundToInt()}%", { gMix = it }, { updateOpt("Gradient Map") { it.copy(gradientMapMix = gMix) } })
        ParameterSliderRow("HALFTONE SCREEN", ht, 0f..100f, "${ht.roundToInt()}%", { ht = it }, { updateOpt("Halftone") { it.copy(halftone = ht) } })
        ParameterSliderRow("THRESHOLD MIX", thresh, 0f..100f, "${thresh.roundToInt()}%", { thresh = it }, { updateOpt("Threshold") { it.copy(threshold = thresh) } })
      }

      DarkroomSubTab.CURVES -> {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          CurveChannel.entries.forEach { ch ->
            ArmedActionButton(ch.label, selected = curveChannel == ch, onClick = { curveChannel = ch })
          }
          ArmedActionButton("RESET", onClick = {
            updateOpt("Reset ${curveChannel.label} curve") { state ->
              val def = OpticalGradeState.defaultCurve()
              when (curveChannel) {
                CurveChannel.MASTER -> state.copy(masterCurve = def)
                CurveChannel.RED -> state.copy(redCurve = def)
                CurveChannel.GREEN -> state.copy(greenCurve = def)
                CurveChannel.BLUE -> state.copy(blueCurve = def)
              }
            }
          })
        }
        val activePts =
          when (curveChannel) {
            CurveChannel.MASTER -> opt.masterCurve
            CurveChannel.RED -> opt.redCurve
            CurveChannel.GREEN -> opt.greenCurve
            CurveChannel.BLUE -> opt.blueCurve
          }
        var draftPts by remember(imgLayer.id, curveChannel, activePts) { mutableStateOf(activePts) }
        ToneCurveEditorCanvas(
          points = draftPts,
          curveColor = curveChannel.color,
          onPointsChanged = { draftPts = it },
          onChangeFinished = {
            updateOpt("Tone curve ${curveChannel.label}") { state ->
              when (curveChannel) {
                CurveChannel.MASTER -> state.copy(masterCurve = draftPts)
                CurveChannel.RED -> state.copy(redCurve = draftPts)
                CurveChannel.GREEN -> state.copy(greenCurve = draftPts)
                CurveChannel.BLUE -> state.copy(blueCurve = draftPts)
              }
            }
          },
        )
      }

      DarkroomSubTab.DETAIL -> {
        var clarity by remember(imgLayer.id, opt.clarity) { mutableFloatStateOf(opt.clarity) }
        var texture by remember(imgLayer.id, opt.texture) { mutableFloatStateOf(opt.texture) }
        var sharp by remember(imgLayer.id, opt.sharpness) { mutableFloatStateOf(opt.sharpness) }
        var nr by remember(imgLayer.id, opt.noiseReduction) { mutableFloatStateOf(opt.noiseReduction) }
        var ca by remember(imgLayer.id, opt.chromaticAberration) { mutableFloatStateOf(opt.chromaticAberration) }
        var grain by remember(imgLayer.id, opt.grainAmount) { mutableFloatStateOf(opt.grainAmount) }
        var vig by remember(imgLayer.id, opt.vignetteAmount) { mutableFloatStateOf(opt.vignetteAmount) }

        ParameterSliderRow("CLARITY", clarity, -100f..100f, "${clarity.roundToInt()}", { clarity = it }, { updateOpt("Clarity") { it.copy(clarity = clarity) } })
        ParameterSliderRow("TEXTURE", texture, -100f..100f, "${texture.roundToInt()}", { texture = it }, { updateOpt("Texture") { it.copy(texture = texture) } })
        ParameterSliderRow("SHARPNESS", sharp, 0f..100f, "${sharp.roundToInt()}", { sharp = it }, { updateOpt("Sharpness") { it.copy(sharpness = sharp) } })
        ParameterSliderRow("NOISE REDUCTION", nr, 0f..100f, "${nr.roundToInt()}", { nr = it }, { updateOpt("Noise reduction") { it.copy(noiseReduction = nr) } })
        ParameterSliderRow("CHROMATIC ABERRATION", ca, -100f..100f, "${ca.roundToInt()}", { ca = it }, { updateOpt("Chromatic aberration") { it.copy(chromaticAberration = ca) } })
        ParameterSliderRow("GRAIN", grain, 0f..100f, "${grain.roundToInt()}", { grain = it }, { updateOpt("Grain") { it.copy(grainAmount = grain) } })
        ParameterSliderRow("VIGNETTE", vig, 0f..100f, "${vig.roundToInt()}", { vig = it }, { updateOpt("Vignette") { it.copy(vignetteAmount = vig) } })
      }

      DarkroomSubTab.LUT_MASK -> {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ArmedActionButton(label = "IMPORT .CUBE LUT", accent = true, onClick = { cubeLauncher.launch(arrayOf("*/*")) })
          if (opt.lutDataFlatRgb.isNotEmpty()) {
            ArmedActionButton(label = "CLEAR LUT (${opt.lutName ?: "3D"})", onClick = {
              updateOpt("Clear LUT") { it.copy(lutName = null, lutSize = 0, lutDataFlatRgb = emptyList()) }
            })
          }
        }
        if (opt.lutDataFlatRgb.isNotEmpty()) {
          var lutMix by remember(imgLayer.id, opt.lutMix) { mutableFloatStateOf(opt.lutMix) }
          ParameterSliderRow("LUT MIX (${opt.lutName ?: "3D"})", lutMix, 0f..100f, "${lutMix.roundToInt()}%", { lutMix = it }, {
            updateOpt("LUT Mix") { it.copy(lutMix = lutMix) }
          })
        }

        SectionLabel("LOCAL GRADIENT MASKS (${opt.localMasks.size})")
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ArmedActionButton("+ LINEAR MASK", onClick = {
            updateOpt("Add linear mask") { it.copy(localMasks = it.localMasks + LocalGradientMask(isRadial = false, exposure = -35f)) }
          })
          ArmedActionButton("+ RADIAL MASK", onClick = {
            updateOpt("Add radial mask") { it.copy(localMasks = it.localMasks + LocalGradientMask(isRadial = true, exposure = 35f, invert = true)) }
          })
          if (opt.localMasks.isNotEmpty()) {
            ArmedActionButton("CLEAR MASKS", onClick = {
              updateOpt("Clear local masks") { it.copy(localMasks = emptyList()) }
            })
          }
        }
        opt.localMasks.forEachIndexed { idx, mask ->
          Text(
            text = "#${idx + 1} ${if (mask.isRadial) "Radial" else "Linear"} · Exp ${mask.exposure.roundToInt()} · Sat ${mask.saturation.roundToInt()}",
            fontFamily = DmMonoFamily,
            fontSize = 10.sp,
            color = ArmedElegancePalette.Ivory,
          )
          var mExp by remember(mask.id, mask.exposure) { mutableFloatStateOf(mask.exposure) }
          var mSat by remember(mask.id, mask.saturation) { mutableFloatStateOf(mask.saturation) }
          ParameterSliderRow("MASK #${idx + 1} EXPOSURE", mExp, -150f..150f, "${mExp.roundToInt()}", { mExp = it }, {
            updateOpt("Local mask exp") { state ->
              state.copy(localMasks = state.localMasks.mapIndexed { i, m -> if (i == idx) m.copy(exposure = mExp) else m })
            }
          })
          ParameterSliderRow("MASK #${idx + 1} SAT", mSat, -100f..100f, "${mSat.roundToInt()}", { mSat = it }, {
            updateOpt("Local mask sat") { state ->
              state.copy(localMasks = state.localMasks.mapIndexed { i, m -> if (i == idx) m.copy(saturation = mSat) else m })
            }
          })
        }
      }
    }
  }

  colorDialogTarget?.let { target ->
    val init =
      when (target) {
        "gradDark" -> opt.darkArgb
        "gradMid" -> opt.midArgb
        else -> opt.lightArgb
      }
    ArmedColorPickerDialog(
      title = "DARKROOM INK",
      initialArgb = init,
      palettes = palettes,
      onDismiss = { colorDialogTarget = null },
      onConfirm = { picked ->
        colorDialogTarget = null
        updateOpt("Gradient map ink") { state ->
          when (target) {
            "gradDark" -> state.copy(darkArgb = picked)
            "gradMid" -> state.copy(midArgb = picked)
            else -> state.copy(lightArgb = picked)
          }
        }
      },
    )
  }
}

@Composable
fun DissectionControlBay(
  doc: CompositionDocument,
  palettes: List<NamedPalette>,
  interactionMode: StageInteractionMode,
  maskBrush: MaskBrushSettings,
  pendingPolygonPoints: List<NormalizedPoint>,
  onSetInteractionMode: (StageInteractionMode) -> Unit,
  onUpdateMaskBrush: (MaskBrushSettings) -> Unit,
  onCommitPolygonMask: (keepInside: Boolean, featherPercent: Float) -> Unit,
  onClearPendingPolygon: () -> Unit,
  onInvertMask: () -> Unit,
  onUndoLastMaskOp: () -> Unit,
  onClearMask: () -> Unit,
  onSetZoom: (Float) -> Unit,
  onOpenAutoDissection: () -> Unit,
  onUpdateImageLayer: (String, (ImageLayer) -> ImageLayer) -> Unit,
) {
  val imgLayer = doc.selectedLayer as? ImageLayer
  var colorDialogTarget by remember { mutableStateOf<String?>(null) }
  var polyFeather by remember { mutableFloatStateOf(4f) }

  if (imgLayer == null) {
    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
      Text("Select an image layer for Precision Dissection & Material Alchemy.", color = ArmedElegancePalette.Platinum, fontFamily = DmSansFamily)
    }
    return
  }

  val mt = imgLayer.materialTreatment

  Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    SectionLabel("PRECISION MASKING (${imgLayer.maskOps.size} OPS)")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton(
        label = "ERASE BRUSH",
        selected = interactionMode == StageInteractionMode.MASK_BRUSH && !maskBrush.restore,
        accent = interactionMode == StageInteractionMode.MASK_BRUSH && !maskBrush.restore,
        onClick = {
          onUpdateMaskBrush(maskBrush.copy(restore = false))
          onSetInteractionMode(if (interactionMode == StageInteractionMode.MASK_BRUSH && !maskBrush.restore) StageInteractionMode.STANDARD else StageInteractionMode.MASK_BRUSH)
        },
        testTag = "dissection_erase_brush",
      )
      ArmedActionButton(
        label = "RESTORE BRUSH",
        selected = interactionMode == StageInteractionMode.MASK_BRUSH && maskBrush.restore,
        onClick = {
          onUpdateMaskBrush(maskBrush.copy(restore = true))
          onSetInteractionMode(StageInteractionMode.MASK_BRUSH)
        },
      )
      ArmedActionButton(
        label = "POLYGON (${pendingPolygonPoints.size})",
        selected = interactionMode == StageInteractionMode.MASK_POLYGON,
        onClick = {
          onSetInteractionMode(if (interactionMode == StageInteractionMode.MASK_POLYGON) StageInteractionMode.STANDARD else StageInteractionMode.MASK_POLYGON)
        },
      )
      ArmedActionButton(label = "AUTO ISOLATE", accent = true, onClick = onOpenAutoDissection)
    }

    if (interactionMode == StageInteractionMode.MASK_POLYGON) {
      ParameterSliderRow("POLYGON FEATHER", polyFeather, 0f..25f, "${polyFeather.roundToInt()}%", { polyFeather = it })
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ArmedActionButton("KEEP INSIDE", accent = true, enabled = pendingPolygonPoints.size >= 3, onClick = {
          onCommitPolygonMask(true, polyFeather)
        })
        ArmedActionButton("CUT INSIDE", enabled = pendingPolygonPoints.size >= 3, onClick = {
          onCommitPolygonMask(false, polyFeather)
        })
        ArmedActionButton("CLEAR PTS", onClick = onClearPendingPolygon)
      }
    }

    if (interactionMode == StageInteractionMode.MASK_BRUSH) {
      ParameterSliderRow("BRUSH SIZE", maskBrush.diameterPercent, 1f..45f, "${maskBrush.diameterPercent.roundToInt()}%", {
        onUpdateMaskBrush(maskBrush.copy(diameterPercent = it))
      })
      ParameterSliderRow("SOFTNESS", maskBrush.softnessPercent, 0f..100f, "${maskBrush.softnessPercent.roundToInt()}%", {
        onUpdateMaskBrush(maskBrush.copy(softnessPercent = it))
      })
      ParameterSliderRow("OPACITY", maskBrush.opacityPercent, 10f..100f, "${maskBrush.opacityPercent.roundToInt()}%", {
        onUpdateMaskBrush(maskBrush.copy(opacityPercent = it))
      })
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("INVERT MASK", onClick = onInvertMask)
      ArmedActionButton("UNDO OP", enabled = imgLayer.maskOps.isNotEmpty(), onClick = onUndoLastMaskOp)
      ArmedActionButton("CLEAR MASK", enabled = imgLayer.maskOps.isNotEmpty(), onClick = onClearMask)
      ArmedActionButton("100%", onClick = { onSetZoom(1f) })
      ArmedActionButton("400%", onClick = { onSetZoom(4f) })
      ArmedActionButton("1200%", onClick = { onSetZoom(12f) })
      ArmedActionButton("4000%", onClick = { onSetZoom(40f) })
    }

    SectionLabel("MATERIAL ALCHEMY")
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      MaterialEffectType.entries.forEach { eff ->
        ArmedActionButton(eff.label.uppercase(), selected = mt.effect == eff, onClick = {
          onUpdateImageLayer("Material ${eff.label}") { it.copy(materialTreatment = it.materialTreatment.copy(effect = eff)) }
        })
      }
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      InkSwatchButton("SHADOW INK", mt.darkArgb, { colorDialogTarget = "matDark" })
      InkSwatchButton("HIGHLIGHT INK", mt.lightArgb, { colorDialogTarget = "matLight" })
    }

    var str by remember(imgLayer.id, mt.strength) { mutableFloatStateOf(mt.strength) }
    var grain by remember(imgLayer.id, mt.grain) { mutableFloatStateOf(mt.grain) }
    var vig by remember(imgLayer.id, mt.vignette) { mutableFloatStateOf(mt.vignette) }
    ParameterSliderRow("TREATMENT STRENGTH", str, 0f..100f, "${str.roundToInt()}%", { str = it }, {
      onUpdateImageLayer("Material strength") { it.copy(materialTreatment = it.materialTreatment.copy(strength = str)) }
    })
    ParameterSliderRow("ANALOG GRAIN", grain, 0f..100f, "${grain.roundToInt()}%", { grain = it }, {
      onUpdateImageLayer("Material grain") { it.copy(materialTreatment = it.materialTreatment.copy(grain = grain)) }
    })
    ParameterSliderRow("VIGNETTE", vig, 0f..100f, "${vig.roundToInt()}%", { vig = it }, {
      onUpdateImageLayer("Material vignette") { it.copy(materialTreatment = it.materialTreatment.copy(vignette = vig)) }
    })
  }

  colorDialogTarget?.let { target ->
    ArmedColorPickerDialog(
      title = "MATERIAL ALCHEMY INK",
      initialArgb = if (target == "matDark") mt.darkArgb else mt.lightArgb,
      palettes = palettes,
      onDismiss = { colorDialogTarget = null },
      onConfirm = { picked ->
        colorDialogTarget = null
        onUpdateImageLayer("Material ink") { l ->
          l.copy(
            materialTreatment =
              if (target == "matDark") l.materialTreatment.copy(darkArgb = picked)
              else l.materialTreatment.copy(lightArgb = picked),
          )
        }
      },
    )
  }
}
