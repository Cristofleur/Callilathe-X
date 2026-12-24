package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.dsp.DarkroomEngine
import com.example.domain.dsp.HistogramData
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import com.example.domain.model.ChamberKey
import com.example.domain.model.CurvePoint
import com.example.domain.model.NamedPalette
import com.example.domain.model.SurfaceTextureSlot
import com.example.domain.model.TypographyRole
import com.example.domain.vestiary.VestiaryEngine
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.ArmedGlyph
import com.example.ui.theme.ArmedGlyphButton
import com.example.ui.theme.LocalActiveChamberKey
import com.example.ui.theme.LocalActiveChamberOverride
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalOpenFieldManual
import com.example.ui.theme.LocalVestiaryAssetBitmap
import com.example.ui.theme.LocalVestiaryTypography
import com.example.ui.theme.VestiarySurfaceOverlay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

val ARMED_DEFAULT_INK_SWATCHES =
  listOf(
    0xFFE7D7B5.toInt(),
    0xFFF34DAD.toInt(),
    0xFFC00065.toInt(),
    0xFF4C23E6.toInt(),
    0xFFD8DC95.toInt(),
    0xFF97845B.toInt(),
    0xFF100D14.toInt(),
    0xFFFFFFFF.toInt(),
  )

@Composable
fun SectionLabel(
  text: String,
  modifier: Modifier = Modifier,
) {
  val c = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  Text(
    text = type.format(TypographyRole.NAVIGATION, text),
    fontFamily = type.family(TypographyRole.NAVIGATION),
    fontSize = type.style(TypographyRole.NAVIGATION).fontSize.takeIf { it.value > 0 } ?: 11.sp,
    letterSpacing = 1.6.sp,
    color = Color(c.textSecondary),
    modifier = modifier,
  )
}

private fun defaultHelpTopicForChamber(key: ChamberKey): String = when (key) {
  ChamberKey.THRESHOLD -> "threshold"
  ChamberKey.ARCHIVE -> "threshold"
  ChamberKey.GENESIS -> "start"
  ChamberKey.WORKSTATION -> "workstation"
  ChamberKey.DARKROOM_SUPREME -> "darkroom"
  ChamberKey.FONT_FOUNDRY -> "font"
  ChamberKey.TYPE_ATELIER -> "atelier"
  ChamberKey.MATERIAL_VAULT -> "materialvault"
  ChamberKey.MATERIAL_FOUNDRY -> "material"
  ChamberKey.FORM_PHANTOM -> "geometry"
  ChamberKey.EDITIONS_STUDIO -> "proof"
  ChamberKey.PROSCENIUM -> "proscenium"
  ChamberKey.VESTIARY -> "vestiary"
  ChamberKey.PRESERVATION -> "export"
  ChamberKey.FIELD_MANUAL -> "start"
}

@Composable
fun ChamberHeaderBar(
  chamberKey: ChamberKey,
  defaultTitle: String,
  onBack: () -> Unit,
  backContentDescription: String,
  backTestTag: String? = null,
  modifier: Modifier = Modifier,
  helpTopicId: String? = null,
  onHelp: (() -> Unit)? = null,
  trailingContent: @Composable () -> Unit = {},
) {
  val wardrobe = LocalActiveWardrobe.current
  val c = wardrobe.colors
  val type = LocalVestiaryTypography.current
  val override = LocalActiveChamberOverride.current
  val bitmapResolver = LocalVestiaryAssetBitmap.current
  val openManual = LocalOpenFieldManual.current
  val titleStyle = type.style(TypographyRole.CHAMBER_TITLE)
  val titleText =
    override?.displayTitle?.takeIf { it.isNotBlank() }
      ?: defaultTitle.takeIf { it.isNotBlank() }
      ?: VestiaryEngine.chamberDisplayTitle(wardrobe, chamberKey)
  val crestBmp = remember(override?.emblemAssetSha256) {
    override?.emblemAssetSha256?.let { bitmapResolver(it) }
  }
  val resolvedHelp: (() -> Unit)? =
    when {
      onHelp != null -> onHelp
      chamberKey != ChamberKey.FIELD_MANUAL -> { { openManual(helpTopicId ?: defaultHelpTopicForChamber(chamberKey)) } }
      else -> null
    }

  Box(modifier = modifier.fillMaxWidth().background(Color(c.background))) {
    VestiarySurfaceOverlay(slot = SurfaceTextureSlot.HEADER, modifier = Modifier.matchParentSize())
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ArmedGlyphButton(
        glyph = ArmedGlyph.BACK,
        contentDescription = backContentDescription,
        onClick = onBack,
        testTag = backTestTag,
      )
      if (crestBmp != null) {
        Image(
          bitmap = crestBmp.asImageBitmap(),
          contentDescription = null,
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(26.dp).padding(end = 6.dp),
        )
      }
      Text(
        text = type.format(TypographyRole.CHAMBER_TITLE, titleText),
        style = titleStyle.copy(color = Color(c.textPrimary)),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
      )
      trailingContent()
      if (resolvedHelp != null) {
        IconButton(
          onClick = resolvedHelp,
          modifier = Modifier.testTag("chamber_help_${chamberKey.name.lowercase()}"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
            contentDescription = "Open Field Manual help for $titleText",
            tint = Color(c.accentSecondary),
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}

@Composable
fun ArmedCard(
  modifier: Modifier = Modifier,
  borderColor: Color? = null,
  backgroundColor: Color? = null,
  contentPadding: Dp = 12.dp,
  verticalSpacing: Dp = 8.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val c = LocalActiveWardrobe.current.colors
  Surface(
    shape = RoundedCornerShape(3.dp),
    color = backgroundColor ?: Color(c.panel),
    border = BorderStroke(1.dp, borderColor ?: Color(c.line)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      VestiarySurfaceOverlay(slot = SurfaceTextureSlot.CARD, modifier = Modifier.matchParentSize())
      Column(
        modifier = Modifier.fillMaxWidth().padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        content = content,
      )
    }
  }
}

@Composable
fun ParameterSliderRow(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  valueText: String,
  onValueChange: (Float) -> Unit,
  onChangeFinished: () -> Unit = {},
  onReset: (() -> Unit)? = null,
) {
  val c = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val numFont = type.family(TypographyRole.NUMERICAL)
  val annFont = type.family(TypographyRole.ANNOTATION)
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = type.format(TypographyRole.ANNOTATION, label),
        fontFamily = annFont,
        fontSize = 10.sp,
        letterSpacing = 1.2.sp,
        color = Color(c.textSecondary),
        modifier = Modifier.weight(1f),
      )
      if (onReset != null) {
        Text(
          text = "↺ $valueText",
          fontFamily = numFont,
          fontSize = 11.sp,
          color = Color(c.warning),
          modifier =
            Modifier
              .defaultMinSize(minWidth = 48.dp, minHeight = 32.dp)
              .clickable(onClick = onReset)
              .padding(horizontal = 4.dp, vertical = 4.dp),
        )
      } else {
        Text(
          text = valueText,
          fontFamily = numFont,
          fontSize = 11.sp,
          color = Color(c.textPrimary),
        )
      }
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      onValueChangeFinished = onChangeFinished,
      valueRange = range,
      colors =
        SliderDefaults.colors(
          thumbColor = Color(c.textPrimary),
          activeTrackColor = Color(c.active),
          inactiveTrackColor = Color(c.line),
        ),
    )
  }
}

@Composable
fun ArmedActionButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  accent: Boolean = false,
  enabled: Boolean = true,
  testTag: String? = null,
  maxLabelLines: Int = 1,
) {
  val c = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val btnStyle = type.style(TypographyRole.BUTTON)
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(3.dp),
    color =
      when {
        !enabled -> Color(c.panel).copy(alpha = 0.5f)
        accent -> Color(c.aubergine).copy(alpha = 0.85f)
        selected -> Color(c.aubergine).copy(alpha = 0.45f)
        else -> Color(c.panelElevated)
      },
    border =
      BorderStroke(
        width = if (accent || selected) 1.5.dp else 1.dp,
        color =
          when {
            !enabled -> Color(c.line).copy(alpha = 0.4f)
            accent -> Color(c.accentPrimary)
            selected -> Color(c.active)
            else -> Color(c.line)
          },
      ),
    modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp).then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
  ) {
    Box(contentAlignment = Alignment.Center) {
      if (enabled) {
        VestiarySurfaceOverlay(slot = SurfaceTextureSlot.BUTTON, modifier = Modifier.matchParentSize())
      }
      Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(
          text = type.format(TypographyRole.BUTTON, label),
          fontFamily = btnStyle.fontFamily,
          fontStyle = btnStyle.fontStyle,
          fontWeight = btnStyle.fontWeight,
          fontSize = 11.sp,
          letterSpacing = 1.sp,
          color = if (enabled) Color(c.textPrimary) else Color(c.line),
          maxLines = maxLabelLines.coerceIn(1, 3),
          textAlign = TextAlign.Center,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun InkSwatchButton(
  label: String,
  colorArgb: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val numFont = type.family(TypographyRole.NUMERICAL)
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(3.dp),
    color = Color(c.panel),
    border = BorderStroke(1.dp, Color(c.line)),
    modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(20.dp)
            .background(Color(colorArgb), RoundedCornerShape(2.dp))
            .border(1.dp, Color(c.textPrimary).copy(alpha = 0.6f), RoundedCornerShape(2.dp)),
      )
      Column {
        Text(
          text = label,
          fontFamily = numFont,
          fontSize = 9.sp,
          color = Color(c.textSecondary),
        )
        Text(
          text = "#%06X".format(0xFFFFFF and colorArgb),
          fontFamily = numFont,
          fontSize = 10.sp,
          color = Color(c.textPrimary),
        )
      }
    }
  }
}

@Composable
fun ColorSlotSelectorRow(
  slot: Int,
  onSelectSlot: (Int) -> Unit,
) {
  val c = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val numFont = type.family(TypographyRole.NUMERICAL)
  Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = "INK SLOT",
      fontFamily = numFont,
      fontSize = 10.sp,
      color = Color(c.textSecondary),
    )
    (0..6).forEach { s ->
      ArmedActionButton(
        label = if (s == 0) "NONE" else "$s",
        selected = slot == s,
        onClick = { onSelectSlot(s) },
      )
    }
  }
}

@Composable
fun ArmedColorPickerDialog(
  title: String,
  initialArgb: Int,
  palettes: List<NamedPalette> = emptyList(),
  overrideSampleBitmap: Bitmap? = null,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  var currentArgb by remember(initialArgb) { mutableStateOf(initialArgb) }
  var showEyedropper by remember { mutableStateOf(false) }
  var savedNotice by remember { mutableStateOf(false) }
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val host = LocalUniversalColorLab.current

  if (showEyedropper) {
    UniversalEyedropperLoupeDialog(
      overrideBitmap = overrideSampleBitmap,
      targetLabel = title,
      onDismiss = { showEyedropper = false },
      onPickColor = { picked ->
        currentArgb = picked
        showEyedropper = false
      },
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = Color(wc.panel),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(26.dp)
              .background(Color(currentArgb), RoundedCornerShape(3.dp))
              .border(1.dp, Color(wc.textPrimary), RoundedCornerShape(3.dp)),
        )
        Text(
          text = title,
          color = Color(wc.textPrimary),
          fontFamily = type.family(TypographyRole.HEADING),
          modifier = Modifier.weight(1f),
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ArmedActionButton(
            label = "EYEDROPPER",
            onClick = { showEyedropper = true },
            testTag = "universal_picker_eyedropper_btn",
          )
          ArmedActionButton(
            label = if (savedNotice) "SAVED ✓" else "+ PALETTE",
            onClick = {
              host.onSaveToPersonalPalette(currentArgb)
              savedNotice = true
            },
            testTag = "universal_picker_save_palette_btn",
          )
        }
        FullColorComposerPanel(
          colorArgb = currentArgb,
          onColorChange = {
            currentArgb = it
            savedNotice = false
          },
          showWheelAndField = true,
          allowAlpha = true,
        )
        // Recent colors shared across every picker in CALLILATHE
        val recentRow = host.recentColorsArgb.distinct().take(12)
        if (recentRow.isNotEmpty()) {
          Text(
            "RECENT",
            style = type.style(TypographyRole.ANNOTATION),
            color = Color(wc.textSecondary),
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            recentRow.forEach { c ->
              Box(
                modifier =
                  Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable { currentArgb = c; savedNotice = false },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(24.dp)
                      .background(Color(c), RoundedCornerShape(2.dp))
                      .border(1.dp, Color(wc.line), RoundedCornerShape(2.dp)),
                )
              }
            }
          }
        }
        if (palettes.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            palettes.flatMap { it.colorsArgb }.distinct().take(18).forEach { c ->
              Box(
                modifier =
                  Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable { currentArgb = c; savedNotice = false },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(26.dp)
                      .background(Color(c), RoundedCornerShape(2.dp))
                      .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(2.dp)),
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        host.onRecordRecentColor(currentArgb)
        onConfirm(currentArgb)
      }) {
        Text("APPLY", color = Color(wc.active))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("CANCEL", color = Color(wc.textSecondary))
      }
    },
  )
}

@Composable
fun RgbHistogramCanvas(
  histogram: HistogramData,
  modifier: Modifier = Modifier,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Canvas(
      modifier =
        modifier
          .fillMaxWidth()
          .height(68.dp)
          .background(ArmedElegancePalette.Noir, RoundedCornerShape(3.dp))
          .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp)),
    ) {
      val maxVal =
        maxOf(
          histogram.rBins.maxOrNull() ?: 1,
          histogram.gBins.maxOrNull() ?: 1,
          histogram.bBins.maxOrNull() ?: 1,
          histogram.lumaBins.maxOrNull() ?: 1,
        ).coerceAtLeast(1).toFloat()

      fun drawChannel(bins: IntArray, color: Color) {
        if (bins.isEmpty()) return
        val path = Path()
        val w = size.width
        val h = size.height
        val denom = (bins.size - 1).coerceAtLeast(1).toFloat()
        path.moveTo(0f, h)
        for (i in bins.indices) {
          val x = (i / denom) * w
          val y = h - ((bins[i] / maxVal).coerceIn(0f, 1f) * (h - 4f))
          path.lineTo(x, y)
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, color = color.copy(alpha = 0.28f))
        drawPath(path, color = color.copy(alpha = 0.85f), style = Stroke(width = 1.2f))
      }

      drawChannel(histogram.rBins, Color(0xFFE85D75))
      drawChannel(histogram.gBins, Color(0xFF66C875))
      drawChannel(histogram.bBins, Color(0xFF5A8DEE))
      drawChannel(histogram.lumaBins, ArmedElegancePalette.Ivory)
    }

    val shadowClipPct = histogram.shadowClipFraction * 100f
    val highClipPct = histogram.highlightClipFraction * 100f
    val numFont = LocalVestiaryTypography.current.family(TypographyRole.NUMERICAL)
    val wc = LocalActiveWardrobe.current.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(
        text = "SHAD CLIP ${"%.1f".format(shadowClipPct)}%",
        fontFamily = numFont,
        fontSize = 9.sp,
        color = if (shadowClipPct > 1.5f) Color(wc.active) else Color(wc.textSecondary),
      )
      Text(
        text = "HIGH CLIP ${"%.1f".format(highClipPct)}%",
        fontFamily = numFont,
        fontSize = 9.sp,
        color = if (highClipPct > 1.5f) Color(wc.danger) else Color(wc.textSecondary),
      )
    }
  }
}

@Composable
fun ToneCurveEditorCanvas(
  points: List<CurvePoint>,
  curveColor: Color,
  onPointsChanged: (List<CurvePoint>) -> Unit,
  onChangeFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var draggedIndex by remember { mutableStateOf<Int?>(null) }
  val sortedPts = remember(points) { points.sortedBy { it.x } }

  Canvas(
    modifier =
      modifier
        .fillMaxWidth()
        .height(176.dp)
        .background(ArmedElegancePalette.Noir, RoundedCornerShape(3.dp))
        .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
        .pointerInput(sortedPts) {
          detectDragGestures(
            onDragStart = { offset ->
              val w = size.width.toFloat().coerceAtLeast(1f)
              val h = size.height.toFloat().coerceAtLeast(1f)
              val tx = (offset.x / w) * 255f
              val ty = (1f - offset.y / h) * 255f
              var bestIdx = -1
              var bestDist = 36f
              sortedPts.forEachIndexed { idx, p ->
                val d = hypot(p.x - tx, p.y - ty)
                if (d < bestDist) {
                  bestDist = d
                  bestIdx = idx
                }
              }
              if (bestIdx >= 0) {
                draggedIndex = bestIdx
              } else if (sortedPts.size < 9) {
                val added = (sortedPts + CurvePoint(tx.coerceIn(1f, 254f), ty.coerceIn(0f, 255f))).sortedBy { it.x }
                draggedIndex = added.indexOfFirst { abs(it.x - tx) < 0.5f && abs(it.y - ty) < 0.5f }.takeIf { it >= 0 }
                onPointsChanged(added)
              }
            },
            onDrag = { change, _ ->
              change.consume()
              val idx = draggedIndex ?: return@detectDragGestures
              if (idx !in sortedPts.indices) return@detectDragGestures
              val w = size.width.toFloat().coerceAtLeast(1f)
              val h = size.height.toFloat().coerceAtLeast(1f)
              val nx = ((change.position.x / w) * 255f)
              val ny = ((1f - change.position.y / h) * 255f).coerceIn(0f, 255f)
              val updated =
                sortedPts.mapIndexed { i, p ->
                  if (i != idx) p
                  else {
                    val lockedX =
                      when (i) {
                        0 -> 0f
                        sortedPts.lastIndex -> 255f
                        else -> nx.coerceIn(sortedPts[i - 1].x + 4f, sortedPts[i + 1].x - 4f)
                      }
                    CurvePoint(lockedX, ny)
                  }
                }
              onPointsChanged(updated)
            },
            onDragEnd = {
              draggedIndex = null
              onChangeFinished()
            },
            onDragCancel = {
              draggedIndex = null
            },
          )
        },
  ) {
    val w = size.width
    val h = size.height
    for (g in 1..3) {
      val gx = w * (g / 4f)
      val gy = h * (g / 4f)
      drawLine(ArmedElegancePalette.Line.copy(alpha = 0.45f), Offset(gx, 0f), Offset(gx, h), 1f)
      drawLine(ArmedElegancePalette.Line.copy(alpha = 0.45f), Offset(0f, gy), Offset(w, gy), 1f)
    }
    drawLine(ArmedElegancePalette.Line.copy(alpha = 0.6f), Offset(0f, h), Offset(w, 0f), 1f)

    val lut = DarkroomEngine.buildCurveLut(sortedPts)
    val path = Path()
    for (i in 0..255 step 2) {
      val x = (i / 255f) * w
      val y = h - (lut[i] / 255f) * h
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color = curveColor, style = Stroke(width = 2.4f))

    sortedPts.forEach { pt ->
      val px = (pt.x / 255f) * w
      val py = h - (pt.y / 255f) * h
      drawCircle(ArmedElegancePalette.Noir, radius = 6.dp.toPx(), center = Offset(px, py))
      drawCircle(ArmedElegancePalette.Ivory, radius = 4.dp.toPx(), center = Offset(px, py), style = Stroke(2f))
    }
  }
}

/** Contextual help for legacy headers that do not use ChamberHeaderBar. */
@Composable
fun ContextualManualButton(topicId: String) {
  val openManual = LocalOpenFieldManual.current
  val c = LocalActiveWardrobe.current.colors
  IconButton(onClick = { openManual(topicId) }, modifier = Modifier.testTag("chamber_help_$topicId")) {
    Icon(imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
      contentDescription = "Open Field Manual help", tint = Color(c.accentSecondary),
      modifier = Modifier.size(20.dp))
  }
}
