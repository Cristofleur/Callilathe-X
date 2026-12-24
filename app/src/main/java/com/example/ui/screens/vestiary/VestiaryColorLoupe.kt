package com.example.ui.screens.vestiary

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.model.TypographyRole
import com.example.domain.vestiary.VestiaryEngine
import com.example.ui.theme.LocalActiveWardrobe
import com.example.ui.theme.LocalVestiaryTypography
import kotlin.math.roundToInt

/**
 * Pure, testable pixel sampler that maps normalized coordinates (0..1) into
 * clamped integer bitmap coordinates and returns the exact ARGB pixel value.
 */
fun sampleBitmapPixelClamped(bitmap: Bitmap, normX: Float, normY: Float): Int {
  val w = bitmap.width.coerceAtLeast(1)
  val h = bitmap.height.coerceAtLeast(1)
  val px = (normX.coerceIn(0f, 1f) * (w - 1)).roundToInt().coerceIn(0, w - 1)
  val py = (normY.coerceIn(0f, 1f) * (h - 1)).roundToInt().coerceIn(0, h - 1)
  return bitmap.getPixel(px, py)
}

/**
 * Magnified 9x9 nearest-neighbor color-selection loupe dialog for Vestiary reference images.
 * Lets the owner inspect exact pixel values before applying to any semantic color role.
 */
@Composable
fun VestiaryColorLoupeDialog(
  bitmap: Bitmap,
  targetRoleLabel: String,
  onDismiss: () -> Unit,
  onPickColor: (Int) -> Unit,
) {
  com.example.ui.components.UniversalEyedropperLoupeDialog(
    initialSource = com.example.domain.model.ColorSampleSource.VESTIARY_REFERENCE,
    overrideBitmap = bitmap,
    targetLabel = targetRoleLabel,
    onDismiss = onDismiss,
    onPickColor = onPickColor,
  )
}

@Suppress("unused")
@Composable
private fun LegacyVestiaryColorLoupeUnused(
  bitmap: Bitmap,
  targetRoleLabel: String,
  onDismiss: () -> Unit,
  onPickColor: (Int) -> Unit,
) {
  val c = LocalActiveWardrobe.current.colors
  val type = LocalVestiaryTypography.current
  var normX by remember(bitmap) { mutableFloatStateOf(0.5f) }
  var normY by remember(bitmap) { mutableFloatStateOf(0.5f) }
  var sampledArgb by remember(bitmap) { mutableIntStateOf(sampleBitmapPixelClamped(bitmap, 0.5f, 0.5f)) }

  fun updateSample(x: Float, y: Float) {
    normX = x.coerceIn(0f, 1f)
    normY = y.coerceIn(0f, 1f)
    sampledArgb = sampleBitmapPixelClamped(bitmap, normX, normY)
  }

  val centerPx = (normX * (bitmap.width - 1)).roundToInt().coerceIn(0, bitmap.width - 1)
  val centerPy = (normY * (bitmap.height - 1)).roundToInt().coerceIn(0, bitmap.height - 1)
  val r = AndroidColor.red(sampledArgb)
  val g = AndroidColor.green(sampledArgb)
  val b = AndroidColor.blue(sampledArgb)
  val aspect = (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()).coerceIn(0.65f, 1.8f)

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier.fillMaxWidth(0.94f).testTag("vestiary_color_loupe_dialog"),
    containerColor = Color(c.panelElevated),
    title = {
      Text(
        text = type.format(TypographyRole.HEADING, "PIXEL LOUPE · $targetRoleLabel"),
        style = type.style(TypographyRole.HEADING).copy(color = Color(c.textPrimary)),
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Interactive reference image with precision reticle
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .background(Color(c.background), RoundedCornerShape(3.dp))
            .border(1.dp, Color(c.line), RoundedCornerShape(3.dp))
            .pointerInput(bitmap) {
              detectTapGestures { offset ->
                updateSample(offset.x / size.width.coerceAtLeast(1), offset.y / size.height.coerceAtLeast(1))
              }
            }
            .pointerInput(bitmap) {
              detectDragGestures { change, _ ->
                change.consume()
                updateSample(change.position.x / size.width.coerceAtLeast(1), change.position.y / size.height.coerceAtLeast(1))
              }
            },
        ) {
          Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Reference image color sampling surface",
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

        // Magnified 9x9 nearest-neighbor pixel loupe + live readout
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(3.dp),
            border = BorderStroke(1.5.dp, Color(c.accentPrimary)),
            modifier = Modifier.size(96.dp),
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val grid = 9
              val half = grid / 2
              val cellW = size.width / grid
              val cellH = size.height / grid
              for (gy in -half..half) {
                for (gx in -half..half) {
                  val sx = (centerPx + gx).coerceIn(0, bitmap.width - 1)
                  val sy = (centerPy + gy).coerceIn(0, bitmap.height - 1)
                  val pxColor = bitmap.getPixel(sx, sy)
                  drawRect(
                    color = Color(pxColor),
                    topLeft = Offset((gx + half) * cellW, (gy + half) * cellH),
                    size = Size(cellW + 0.5f, cellH + 0.5f),
                  )
                }
              }
              drawRect(
                color = Color.White,
                topLeft = Offset(half * cellW, half * cellH),
                size = Size(cellW, cellH),
                style = Stroke(2.2f),
              )
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .background(Color(sampledArgb), RoundedCornerShape(3.dp))
                  .border(1.dp, Color(c.textPrimary), RoundedCornerShape(3.dp)),
              )
              Text(
                text = VestiaryEngine.formatColorHex(sampledArgb),
                fontFamily = type.family(TypographyRole.NUMERICAL),
                fontSize = 15.sp,
                color = Color(c.textPrimary),
              )
            }
            Text(
              text = "RGB $r, $g, $b",
              fontFamily = type.family(TypographyRole.NUMERICAL),
              fontSize = 11.sp,
              color = Color(c.textSecondary),
            )
            Text(
              text = "PX ($centerPx, $centerPy) of ${bitmap.width}×${bitmap.height}",
              fontFamily = type.family(TypographyRole.ANNOTATION),
              fontSize = 10.sp,
              color = Color(c.textSecondary),
            )
            Text(
              text = "Tap or drag to inspect exact pixel.",
              fontFamily = type.family(TypographyRole.ANNOTATION),
              fontSize = 10.sp,
              color = Color(c.accentSecondary),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onPickColor(sampledArgb) },
        modifier = Modifier.testTag("vestiary_loupe_apply_button"),
      ) {
        Text("APPLY TO $targetRoleLabel", fontFamily = type.family(TypographyRole.BUTTON), color = Color(c.accentPrimary))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("CANCEL", fontFamily = type.family(TypographyRole.BUTTON), color = Color(c.textSecondary))
      }
    },
  )
}
