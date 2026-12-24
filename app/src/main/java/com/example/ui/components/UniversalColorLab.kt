package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.dsp.ColorLabEngine
import com.example.domain.model.ColorSampleMode
import com.example.domain.model.ColorSampleSource
import com.example.domain.model.TypographyRole
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * FP03 — Universal Color Lab provider injected at the app root so EVERY single color picker
 * across CALLILATHE (typography, fills, strokes, shadows, gradients, backgrounds, materials,
 * virtual lights, chromatic isolation, Vestiary, custom glyphs) automatically exposes:
 * - Deep magnification eyedropper
 * - Single-pixel (1x1) and averaged-region (3x3, 5x5, 9x9) sampling
 * - Source selection (Composition / Selected Layer / Reference / Vestiary)
 * - Recent colors history
 * - One-tap Save to Personal Palette
 * - Zero mutation of source bitmaps
 */
data class UniversalColorLabHost(
  val recentColorsArgb: List<Int> = listOf(
    0xFF100D14.toInt(),
    0xFF6B3156.toInt(),
    0xFFC00065.toInt(),
    0xFFC8A477.toInt(),
    0xFFE7D7B5.toInt(),
  ),
  val resolveSampleBitmap: (ColorSampleSource) -> Bitmap? = { null },
  val onRecordRecentColor: (Int) -> Unit = {},
  val onSaveToPersonalPalette: (Int) -> Unit = {},
)

val LocalUniversalColorLab = compositionLocalOf { UniversalColorLabHost() }

/**
 * Pure, non-mutating ARGB sampler supporting single-pixel (`1x1`) and averaged-region
 * (`3x3`, `5x5`, `9x9`) sampling from any [Bitmap] at normalized coordinates `(0..1, 0..1)`.
 */
fun sampleBitmapColor(
  bitmap: Bitmap,
  normX: Float,
  normY: Float,
  mode: ColorSampleMode = ColorSampleMode.SINGLE_PIXEL,
): Int {
  val w = bitmap.width.coerceAtLeast(1)
  val h = bitmap.height.coerceAtLeast(1)
  val cx = (normX.coerceIn(0f, 1f) * (w - 1)).roundToInt().coerceIn(0, w - 1)
  val cy = (normY.coerceIn(0f, 1f) * (h - 1)).roundToInt().coerceIn(0, h - 1)
  val r = mode.kernelRadius
  if (r <= 0) {
    return bitmap.getPixel(cx, cy)
  }
  var sumA = 0L
  var sumR = 0L
  var sumG = 0L
  var sumB = 0L
  var count = 0L
  val y0 = max(0, cy - r)
  val y1 = min(h - 1, cy + r)
  val x0 = max(0, cx - r)
  val x1 = min(w - 1, cx + r)
  for (y in y0..y1) {
    for (x in x0..x1) {
      val px = bitmap.getPixel(x, y)
      sumA += AndroidColor.alpha(px)
      sumR += AndroidColor.red(px)
      sumG += AndroidColor.green(px)
      sumB += AndroidColor.blue(px)
      count++
    }
  }
  if (count <= 0L) return bitmap.getPixel(cx, cy)
  return AndroidColor.argb(
    (sumA / count).toInt().coerceIn(0, 255),
    (sumR / count).toInt().coerceIn(0, 255),
    (sumG / count).toInt().coerceIn(0, 255),
    (sumB / count).toInt().coerceIn(0, 255),
  )
}

/**
 * Shared deep-magnification eyedropper loupe dialog usable from EVERY color picker in the app.
 * Preserves parent picker context when entered and exited. Never mutates source bitmaps.
 */
@Composable
fun UniversalEyedropperLoupeDialog(
  initialSource: ColorSampleSource = ColorSampleSource.COMPOSITION,
  overrideBitmap: Bitmap? = null,
  targetLabel: String,
  onDismiss: () -> Unit,
  onPickColor: (Int) -> Unit,
) {
  val wc = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  val host = LocalUniversalColorLab.current

  var source by remember { mutableStateOf(initialSource) }
  var sampleMode by remember { mutableStateOf(ColorSampleMode.SINGLE_PIXEL) }
  val activeBitmap = remember(source, overrideBitmap) {
    overrideBitmap ?: host.resolveSampleBitmap(source) ?: ColorSampleSource.entries.firstNotNullOfOrNull { host.resolveSampleBitmap(it) }
  }

  var normX by remember(activeBitmap) { mutableFloatStateOf(0.5f) }
  var normY by remember(activeBitmap) { mutableFloatStateOf(0.5f) }
  val sampledArgb =
    remember(activeBitmap, normX, normY, sampleMode) {
      if (activeBitmap != null && !activeBitmap.isRecycled) {
        sampleBitmapColor(activeBitmap, normX, normY, sampleMode)
      } else {
        0xFF6B3156.toInt()
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth(0.94f).testTag("universal_eyedropper_dialog"),
    containerColor = Color(wc.panelElevated),
    title = {
      Text(
        text = type.format(TypographyRole.HEADING, "EYEDROPPER · $targetLabel"),
        style = type.style(TypographyRole.HEADING).copy(color = Color(wc.textPrimary)),
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Source selector (hidden only when locked to an explicit override bitmap)
        if (overrideBitmap == null) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ColorSampleSource.entries.forEach { src ->
              ArmedActionButton(
                label = src.label.uppercase(),
                selected = source == src,
                onClick = { source = src },
                testTag = "eyedropper_src_${src.name.lowercase()}",
              )
            }
          }
        }
        // Single-pixel vs averaged-region sampling mode
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          ColorSampleMode.entries.forEach { m ->
            ArmedActionButton(
              label = m.label,
              selected = sampleMode == m,
              onClick = { sampleMode = m },
              testTag = "eyedropper_mode_${m.name.lowercase()}",
            )
          }
        }

        if (activeBitmap == null || activeBitmap.isRecycled) {
          Surface(
            color = Color(wc.stage),
            border = BorderStroke(1.dp, Color(wc.line)),
            shape = RoundedCornerShape(3.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              "No image currently available for ${source.label}. Switch source or open a composition.",
              style = type.style(TypographyRole.ANNOTATION),
              color = Color(wc.textSecondary),
              modifier = Modifier.padding(14.dp),
            )
          }
        } else {
          val aspect = (activeBitmap.width.toFloat() / activeBitmap.height.coerceAtLeast(1).toFloat()).coerceIn(0.65f, 1.85f)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(aspect)
              .background(Color(wc.stage), RoundedCornerShape(3.dp))
              .border(1.dp, Color(wc.line), RoundedCornerShape(3.dp))
              .pointerInput(activeBitmap) {
                detectTapGestures { offset ->
                  normX = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                  normY = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                }
              }
              .pointerInput(activeBitmap) {
                detectDragGestures { change, _ ->
                  change.consume()
                  normX = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                  normY = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                }
              },
          ) {
            Image(
              bitmap = activeBitmap.asImageBitmap(),
              contentDescription = "Magnified sampling surface",
              contentScale = ContentScale.FillBounds,
              modifier = Modifier.fillMaxSize(),
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
              val cx = normX * size.width
              val cy = normY * size.height
              drawLine(Color.Black.copy(alpha = 0.7f), Offset(cx - 18f, cy), Offset(cx + 18f, cy), 4f)
              drawLine(Color.Black.copy(alpha = 0.7f), Offset(cx, cy - 18f), Offset(cx, cy + 18f), 4f)
              drawLine(Color.White, Offset(cx - 16f, cy), Offset(cx + 16f, cy), 2f)
              drawLine(Color.White, Offset(cx, cy - 16f), Offset(cx, cy + 16f), 2f)
              drawCircle(Color(sampledArgb), radius = 10f, center = Offset(cx, cy))
              drawCircle(Color.White, radius = 10f, center = Offset(cx, cy), style = Stroke(2f))
            }
          }

          // Deep 9x9 nearest-neighbor pixel loupe + RGB/HEX readout
          val centerPx = (normX * (activeBitmap.width - 1)).roundToInt().coerceIn(0, activeBitmap.width - 1)
          val centerPy = (normY * (activeBitmap.height - 1)).roundToInt().coerceIn(0, activeBitmap.height - 1)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = RoundedCornerShape(3.dp),
              border = BorderStroke(1.5.dp, Color(wc.active)),
              modifier = Modifier.size(92.dp),
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val grid = 9
                val half = grid / 2
                val cellW = size.width / grid
                val cellH = size.height / grid
                for (gy in -half..half) {
                  for (gx in -half..half) {
                    val sx = (centerPx + gx).coerceIn(0, activeBitmap.width - 1)
                    val sy = (centerPy + gy).coerceIn(0, activeBitmap.height - 1)
                    drawRect(
                      color = Color(activeBitmap.getPixel(sx, sy)),
                      topLeft = Offset((gx + half) * cellW, (gy + half) * cellH),
                      size = Size(cellW + 0.5f, cellH + 0.5f),
                    )
                  }
                }
                val kr = sampleMode.kernelRadius
                val boxLeft = (half - kr) * cellW
                val boxTop = (half - kr) * cellH
                val boxSpan = (kr * 2 + 1) * cellW
                drawRect(Color.White, Offset(boxLeft, boxTop), Size(boxSpan, boxSpan), style = Stroke(2f))
              }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                  modifier = Modifier
                    .size(28.dp)
                    .background(Color(sampledArgb), RoundedCornerShape(3.dp))
                    .border(1.dp, Color(wc.textPrimary), RoundedCornerShape(3.dp)),
                )
                Text(
                  text = ColorLabEngine.formatHex(sampledArgb, includeAlpha = AndroidColor.alpha(sampledArgb) < 255),
                  style = type.style(TypographyRole.NUMERICAL).copy(color = Color(wc.textPrimary), fontSize = 13.sp),
                )
              }
              Text(
                text = "RGB ${AndroidColor.red(sampledArgb)}, ${AndroidColor.green(sampledArgb)}, ${AndroidColor.blue(sampledArgb)} · A ${((AndroidColor.alpha(sampledArgb) / 255f) * 100f).roundToInt()}%",
                style = type.style(TypographyRole.NUMERICAL).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
              )
              Text(
                text = "Mode ${sampleMode.label} · (${centerPx}, ${centerPy})",
                style = type.style(TypographyRole.ANNOTATION).copy(color = Color(wc.textSecondary), fontSize = 10.sp),
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        host.onRecordRecentColor(sampledArgb)
        onPickColor(sampledArgb)
      }) {
        Text("USE SAMPLED", color = Color(wc.active))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("BACK TO PICKER", color = Color(wc.textSecondary))
      }
    },
  )
}
