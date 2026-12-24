package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.dsp.ChromaticCompositionTools
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.model.GradientStop
import com.example.domain.model.NamedPalette
import com.example.domain.model.PaletteGradientSpec
import com.example.ui.theme.ArmedElegancePalette
import com.example.ui.theme.DmMonoFamily
import com.example.ui.theme.DmSansFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ColorInputMode(val label: String) {
  HEX("HEX"),
  RGB("RGB"),
  HSL("HSL"),
  HSV("HSV"),
}

@Composable
fun ColorWheelCanvas(
  hue: Float,
  saturation: Float,
  value: Float,
  onHueSatChange: (Float, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val hueColors =
    remember {
      listOf(
        Color.Red,
        Color(0xFFFFFF00),
        Color.Green,
        Color(0xFF00FFFF),
        Color.Blue,
        Color(0xFFFF00FF),
        Color.Red,
      )
    }

  fun updateFromOffset(pos: Offset, width: Float, height: Float) {
    val cx = width / 2f
    val cy = height / 2f
    val maxR = (minOf(width, height) / 2f - 4f).coerceAtLeast(1f)
    val dx = pos.x - cx
    val dy = pos.y - cy
    val dist = hypot(dx, dy).coerceIn(0f, maxR)
    val angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    val h = (angle + 360f) % 360f
    val s = (dist / maxR).coerceIn(0f, 1f)
    onHueSatChange(h, s)
  }

  Canvas(
    modifier =
      modifier
        .size(136.dp)
        .pointerInput(Unit) {
          detectTapGestures { offset ->
            updateFromOffset(offset, size.width.toFloat(), size.height.toFloat())
          }
        }
        .pointerInput(Unit) {
          detectDragGestures { change, _ ->
            change.consume()
            updateFromOffset(change.position, size.width.toFloat(), size.height.toFloat())
          }
        }
        .testTag("color_wheel_canvas"),
  ) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = (minOf(size.width, size.height) / 2f - 4.dp.toPx()).coerceAtLeast(1f)
    val center = Offset(cx, cy)

    drawCircle(brush = Brush.sweepGradient(colors = hueColors, center = center), radius = radius, center = center)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(Color.White, Color.Transparent),
          center = center,
          radius = radius,
        ),
      radius = radius,
      center = center,
    )
    if (value < 0.99f) {
      drawCircle(color = Color.Black.copy(alpha = (1f - value).coerceIn(0f, 0.85f)), radius = radius, center = center)
    }
    drawCircle(color = ArmedElegancePalette.Line, radius = radius, center = center, style = Stroke(1.5.dp.toPx()))

    val rad = hue * (PI / 180.0)
    val ix = cx + (cos(rad) * radius * saturation).toFloat()
    val iy = cy + (sin(rad) * radius * saturation).toFloat()
    drawCircle(color = ArmedElegancePalette.Noir, radius = 7.dp.toPx(), center = Offset(ix, iy), style = Stroke(2.5.dp.toPx()))
    drawCircle(color = ArmedElegancePalette.Ivory, radius = 5.5.dp.toPx(), center = Offset(ix, iy), style = Stroke(1.5.dp.toPx()))
  }
}

@Composable
fun SatValueFieldCanvas(
  hue: Float,
  saturation: Float,
  value: Float,
  onSatValueChange: (Float, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val pureHueColor = remember(hue) { Color(ColorLabEngine.hsvToArgb(hue, 1f, 1f, 255)) }

  Canvas(
    modifier =
      modifier
        .height(136.dp)
        .clip(RoundedCornerShape(3.dp))
        .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
        .pointerInput(Unit) {
          detectTapGestures { pos ->
            val s = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val v = (1f - pos.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            onSatValueChange(s, v)
          }
        }
        .pointerInput(Unit) {
          detectDragGestures { change, _ ->
            change.consume()
            val s = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val v = (1f - change.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            onSatValueChange(s, v)
          }
        }
        .testTag("color_sv_field_canvas"),
  ) {
    drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)))
    drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
    val ix = (saturation * size.width).coerceIn(0f, size.width)
    val iy = ((1f - value) * size.height).coerceIn(0f, size.height)
    drawCircle(color = ArmedElegancePalette.Noir, radius = 7.dp.toPx(), center = Offset(ix, iy), style = Stroke(2.5.dp.toPx()))
    drawCircle(color = ArmedElegancePalette.Ivory, radius = 5.5.dp.toPx(), center = Offset(ix, iy), style = Stroke(1.5.dp.toPx()))
  }
}

@Composable
fun FullColorComposerPanel(
  colorArgb: Int,
  onColorChange: (Int) -> Unit,
  backgroundReferenceArgb: Int = ArmedElegancePalette.Noir.let { 0xFF100D14.toInt() },
  showWheelAndField: Boolean = true,
  allowAlpha: Boolean = true,
) {
  var inputMode by remember { mutableStateOf(ColorInputMode.HEX) }
  val hsv = remember(colorArgb) { ColorLabEngine.rgbToHsv(colorArgb) }
  val hsl = remember(colorArgb) { ColorLabEngine.rgbToHsl(colorArgb) }
  var hue by remember(colorArgb) { mutableFloatStateOf(hsv[0]) }
  var sat by remember(colorArgb) { mutableFloatStateOf(hsv[1]) }
  var value by remember(colorArgb) { mutableFloatStateOf(hsv[2]) }
  var alpha by remember(colorArgb) { mutableIntStateOf(AndroidColor.alpha(colorArgb)) }
  var hexDraft by remember(colorArgb) { mutableStateOf(ColorLabEngine.formatHex(colorArgb, includeAlpha = AndroidColor.alpha(colorArgb) < 255)) }

  fun emitHsv(h: Float = hue, s: Float = sat, v: Float = value, a: Int = alpha) {
    hue = h.coerceIn(0f, 360f)
    sat = s.coerceIn(0f, 1f)
    value = v.coerceIn(0f, 1f)
    alpha = a.coerceIn(0, 255)
    val next = ColorLabEngine.hsvToArgb(hue, sat, value, alpha)
    hexDraft = ColorLabEngine.formatHex(next, includeAlpha = alpha < 255)
    onColorChange(next)
  }

  val contrast = remember(colorArgb, backgroundReferenceArgb) {
    ChromaticCompositionTools.inspectContrast(colorArgb, backgroundReferenceArgb)
  }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (showWheelAndField) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ColorWheelCanvas(
          hue = hue,
          saturation = sat,
          value = value,
          onHueSatChange = { h, s -> emitHsv(h = h, s = s) },
        )
        SatValueFieldCanvas(
          hue = hue,
          saturation = sat,
          value = value,
          onSatValueChange = { s, v -> emitHsv(s = s, v = v) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // Swatch preview + WCAG contrast badge + mode switch
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(width = 48.dp, height = 34.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(ArmedElegancePalette.Stage)
            .border(1.dp, ArmedElegancePalette.Ivory.copy(alpha = 0.7f), RoundedCornerShape(3.dp)),
      ) {
        Box(modifier = Modifier.matchParentSize().background(Color(colorArgb)))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = ColorLabEngine.formatHex(colorArgb, includeAlpha = alpha < 255),
          fontFamily = DmMonoFamily,
          fontSize = 11.sp,
          color = ArmedElegancePalette.Ivory,
        )
        Text(
          text = "vs BG ${"%.2f".format(contrast.ratio)}:1 ${if (contrast.aaaNormal) "AAA" else if (contrast.aaNormal) "AA" else if (contrast.aaLarge) "AA-L" else "LOW"}",
          fontFamily = DmMonoFamily,
          fontSize = 9.sp,
          color = if (contrast.aaNormal) ArmedElegancePalette.Poison else ArmedElegancePalette.Active,
        )
      }
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ColorInputMode.entries.forEach { m ->
        ArmedActionButton(label = m.label, selected = inputMode == m, onClick = { inputMode = m })
      }
    }

    when (inputMode) {
      ColorInputMode.HEX -> {
        OutlinedTextField(
          value = hexDraft,
          onValueChange = { raw ->
            hexDraft = raw
            ColorLabEngine.parseHexColor(raw, fallbackAlpha = alpha)?.let { parsed ->
              val pHsv = ColorLabEngine.rgbToHsv(parsed)
              hue = pHsv[0]
              sat = pHsv[1]
              value = pHsv[2]
              alpha = AndroidColor.alpha(parsed)
              onColorChange(parsed)
            }
          },
          singleLine = true,
          label = { Text("HEX (#RGB / #RRGGBB / #AARRGGBB)") },
          modifier = Modifier.fillMaxWidth().testTag("color_hex_input"),
        )
      }
      ColorInputMode.RGB -> {
        val r = AndroidColor.red(colorArgb)
        val g = AndroidColor.green(colorArgb)
        val b = AndroidColor.blue(colorArgb)
        ParameterSliderRow("RED", r.toFloat(), 0f..255f, "$r", {
          onColorChange(AndroidColor.argb(alpha, it.roundToInt().coerceIn(0, 255), g, b))
        })
        ParameterSliderRow("GREEN", g.toFloat(), 0f..255f, "$g", {
          onColorChange(AndroidColor.argb(alpha, r, it.roundToInt().coerceIn(0, 255), b))
        })
        ParameterSliderRow("BLUE", b.toFloat(), 0f..255f, "$b", {
          onColorChange(AndroidColor.argb(alpha, r, g, it.roundToInt().coerceIn(0, 255)))
        })
      }
      ColorInputMode.HSL -> {
        ParameterSliderRow("HUE", hsl[0], 0f..360f, "${hsl[0].roundToInt()}°", {
          onColorChange(ColorLabEngine.hslToArgb(it, hsl[1], hsl[2], alpha))
        })
        ParameterSliderRow("SATURATION", hsl[1] * 100f, 0f..100f, "${(hsl[1] * 100f).roundToInt()}%", {
          onColorChange(ColorLabEngine.hslToArgb(hsl[0], it / 100f, hsl[2], alpha))
        })
        ParameterSliderRow("LIGHTNESS", hsl[2] * 100f, 0f..100f, "${(hsl[2] * 100f).roundToInt()}%", {
          onColorChange(ColorLabEngine.hslToArgb(hsl[0], hsl[1], it / 100f, alpha))
        })
      }
      ColorInputMode.HSV -> {
        ParameterSliderRow("HUE", hue, 0f..360f, "${hue.roundToInt()}°", { emitHsv(h = it) })
        ParameterSliderRow("SATURATION", sat * 100f, 0f..100f, "${(sat * 100f).roundToInt()}%", { emitHsv(s = it / 100f) })
        ParameterSliderRow("VALUE", value * 100f, 0f..100f, "${(value * 100f).roundToInt()}%", { emitHsv(v = it / 100f) })
      }
    }

    if (allowAlpha) {
      ParameterSliderRow(
        label = "ALPHA / OPACITY",
        value = alpha.toFloat(),
        range = 0f..255f,
        valueText = "${((alpha / 255f) * 100f).roundToInt()}%",
        onValueChange = { emitHsv(a = it.roundToInt()) },
      )
    }
  }
}

@Composable
fun GradientBarCanvas(
  gradient: PaletteGradientSpec,
  selectedStopIndex: Int,
  onSelectStop: (Int) -> Unit,
  onMoveStop: (Int, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val stops = gradient.stops
  Canvas(
    modifier =
      modifier
        .fillMaxWidth()
        .height(44.dp)
        .clip(RoundedCornerShape(3.dp))
        .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp))
        .pointerInput(stops) {
          detectTapGestures { pos ->
            if (stops.isEmpty()) return@detectTapGestures
            val t = (pos.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val nearest = stops.indices.minByOrNull { kotlin.math.abs(stops[it].position - t) } ?: return@detectTapGestures
            onSelectStop(nearest)
          }
        }
        .pointerInput(stops, selectedStopIndex) {
          detectDragGestures { change, _ ->
            if (selectedStopIndex !in stops.indices) return@detectDragGestures
            change.consume()
            val t = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            onMoveStop(selectedStopIndex, t)
          }
        },
  ) {
    // Draw subtle checkerboard behind alpha gradients
    val cell = 8.dp.toPx()
    val cols = (size.width / cell).toInt() + 1
    val rows = (size.height / cell).toInt() + 1
    for (y in 0..rows) {
      for (x in 0..cols) {
        drawRect(
          color = if ((x + y) % 2 == 0) Color(0xFF2B2830) else Color(0xFF1A171E),
          topLeft = Offset(x * cell, y * cell),
          size = Size(cell, cell),
        )
      }
    }
    if (stops.size >= 2) {
      val sortedPairs = stops.sortedBy { it.position }.map { it.position.coerceIn(0f, 1f) to Color(it.colorArgb) }.toTypedArray()
      drawRect(brush = Brush.horizontalGradient(colorStops = sortedPairs))
    } else if (stops.size == 1) {
      drawRect(color = Color(stops[0].colorArgb))
    }
    stops.forEachIndexed { idx, s ->
      val sx = (s.position.coerceIn(0f, 1f) * size.width)
      val isSel = idx == selectedStopIndex
      drawLine(
        color = if (isSel) ArmedElegancePalette.Active else ArmedElegancePalette.Ivory.copy(alpha = 0.7f),
        start = Offset(sx, 0f),
        end = Offset(sx, size.height),
        strokeWidth = if (isSel) 3.dp.toPx() else 1.5.dp.toPx(),
      )
      drawCircle(
        color = Color(s.colorArgb),
        radius = if (isSel) 8.dp.toPx() else 6.dp.toPx(),
        center = Offset(sx, size.height / 2f),
      )
      drawCircle(
        color = if (isSel) ArmedElegancePalette.Ivory else ArmedElegancePalette.Noir,
        radius = if (isSel) 8.dp.toPx() else 6.dp.toPx(),
        center = Offset(sx, size.height / 2f),
        style = Stroke(2.dp.toPx()),
      )
    }
  }
}

@Composable
fun ContrastInspectorPanel(
  sampledColorArgb: Int,
  documentBgArgb: Int,
  palettes: List<NamedPalette>,
  onPickInk: (Int) -> Unit,
) {
  var fgArgb by remember(sampledColorArgb) { mutableIntStateOf(sampledColorArgb) }
  var bgArgb by remember(documentBgArgb) { mutableIntStateOf(documentBgArgb) }
  val report = remember(fgArgb, bgArgb) { ChromaticCompositionTools.inspectContrast(fgArgb, bgArgb) }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionLabel("WCAG 2.1 CONTRAST INSPECTOR")
    Surface(
      shape = RoundedCornerShape(3.dp),
      color = Color(bgArgb),
      border = BorderStroke(1.dp, ArmedElegancePalette.Line),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "CALLILATHE X — ARMED ELEGANCE",
          fontFamily = DmSansFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
          color = Color(fgArgb),
        )
        Text(
          text = "Small body specimen · 12pt editorial legibility audit.",
          fontFamily = DmSansFamily,
          fontSize = 12.sp,
          color = Color(fgArgb),
        )
        Text(
          text = "RATIO ${"%.2f".format(report.ratio)} : 1",
          fontFamily = DmMonoFamily,
          fontSize = 12.sp,
          color = Color(fgArgb),
        )
      }
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ContrastBadge("AA TEXT (4.5)", report.aaNormal)
      ContrastBadge("AA LARGE (3.0)", report.aaLarge)
      ContrastBadge("AAA TEXT (7.0)", report.aaaNormal)
      ContrastBadge("AAA LARGE (4.5)", report.aaaLarge)
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      ArmedActionButton("SWAP FG/BG", onClick = { val t = fgArgb; fgArgb = bgArgb; bgArgb = t })
      ArmedActionButton("FG = ACTIVE", onClick = { fgArgb = sampledColorArgb })
      ArmedActionButton("BG = ACTIVE", onClick = { bgArgb = sampledColorArgb })
      ArmedActionButton("BG = DOC", onClick = { bgArgb = documentBgArgb })
      ArmedActionButton("FG = IVORY", onClick = { fgArgb = 0xFFE7D7B5.toInt() })
      ArmedActionButton("BG = NOIR", onClick = { bgArgb = 0xFF100D14.toInt() })
    }

    val quickSwatches = remember(palettes) { palettes.flatMap { it.colorsArgb }.distinct().take(16) }
    if (quickSwatches.isNotEmpty()) {
      SectionLabel("TEST SWATCH AS FOREGROUND")
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        quickSwatches.forEach { argb ->
          Box(
            modifier =
              Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clickable { fgArgb = argb; onPickInk(argb) },
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier
                  .size(28.dp)
                  .background(Color(argb), RoundedCornerShape(3.dp))
                  .border(1.dp, ArmedElegancePalette.Line, RoundedCornerShape(3.dp)),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ContrastBadge(label: String, passed: Boolean) {
  Surface(
    shape = RoundedCornerShape(3.dp),
    color = if (passed) Color(0xFF1E3B2B) else Color(0xFF3E1C28),
    border = BorderStroke(1.dp, if (passed) ArmedElegancePalette.Poison else ArmedElegancePalette.Danger),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = if (passed) "PASS" else "FAIL",
        fontFamily = DmMonoFamily,
        fontSize = 9.sp,
        color = if (passed) ArmedElegancePalette.Poison else ArmedElegancePalette.Active,
      )
      Spacer(modifier = Modifier.width(2.dp))
      Text(
        text = label,
        fontFamily = DmMonoFamily,
        fontSize = 9.sp,
        color = ArmedElegancePalette.Ivory,
      )
    }
  }
}
